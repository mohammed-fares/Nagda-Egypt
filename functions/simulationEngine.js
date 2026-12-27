/**
 * Nagda Egypt — Pure Simulation, Virtual Users, Operations Escalation & Demand Recovery Engine.
 * Zero external dependencies so every invariant can be verified directly via `node --test`.
 * Enforces strict SANDBOX isolation: every virtual/demo entity carries
 * { isSimulation: true, environment: "SANDBOX", realTransaction: false }.
 */

const VIRTUAL_USER_ROLES = Object.freeze(["CUSTOMER", "TECHNICIAN", "MERCHANT"]);

const VIRTUAL_USER_STATUSES = Object.freeze([
  "CREATED",
  "ACTIVE",
  "PAUSED",
  "STOPPED",
  "FAILED",
  "COMPLETED",
  "ARCHIVED",
]);

const VIRTUAL_USER_COMMANDS = Object.freeze([
  "CREATE_VIRTUAL_USER",
  "UPDATE_VIRTUAL_USER",
  "ACTIVATE_VIRTUAL_USER",
  "PAUSE_VIRTUAL_USER",
  "RESUME_VIRTUAL_USER",
  "STOP_VIRTUAL_USER",
  "STOP_ALL_VIRTUAL_USERS",
  "ARCHIVE_VIRTUAL_USER",
]);

const VIRTUAL_USER_TRANSITIONS = Object.freeze({
  CREATED: ["ACTIVE", "STOPPED", "ARCHIVED"],
  ACTIVE: ["PAUSED", "STOPPED", "FAILED", "COMPLETED", "ARCHIVED"],
  PAUSED: ["ACTIVE", "STOPPED", "ARCHIVED"],
  STOPPED: ["ACTIVE", "ARCHIVED"],
  FAILED: ["ACTIVE", "STOPPED", "ARCHIVED"],
  COMPLETED: ["ACTIVE", "ARCHIVED"],
  ARCHIVED: [],
});

const TARGET_APPLICATIONS = Object.freeze([
  "CUSTOMER_APP",
  "TECHNICIAN_APP",
  "MERCHANT_APP",
  "ADMIN_WEB",
  "PUBLIC_WEB",
]);

const SIMULATION_PROFILES = Object.freeze([
  "NORMAL",
  "BUSY",
  "DELAYED",
  "REJECT",
  "OUT_OF_STOCK",
  "HIGH_LOAD",
  "OFFLINE",
]);

const SCENARIO_TYPES = Object.freeze([
  "CUSTOMER_REGISTRATION",
  "SERVICE_REQUEST",
  "SOS_REQUEST",
  "TECHNICIAN_MATCHING",
  "TECHNICIAN_ACCEPTANCE",
  "TECHNICIAN_REJECTION",
  "MERCHANT_ORDER",
  "PRODUCT_OUT_OF_STOCK",
  "ORDER_CANCELLATION",
  "CHAT_TEST",
  "NOTIFICATION_TEST",
  "ESCALATION_TEST",
  "HIGH_DEMAND_TEST",
  "LOW_SUPPLY_TEST",
  "SYSTEM_FAILURE_TEST",
  "ADMIN_WORKFLOW_TEST",
]);

const SCHEDULE_MODES = Object.freeze(["INSTANT", "SCHEDULED_AT", "PERIODIC", "CONDITIONAL"]);

const SANDBOX_LIMITS = Object.freeze({
  maxVirtualUsers: 250,
  maxConcurrentSessions: 50,
  maxDurationSec: 3600,
  maxEventsPerRun: 500,
  minIntervalMs: 100,
  maxIntervalMs: 60000,
});

const ESCALATION_REASONS = Object.freeze([
  "NO_TECHNICIAN_AVAILABLE",
  "NO_ACCEPTANCE",
  "DISPATCH_FAILURE",
  "TECHNICIAN_UNRESPONSIVE",
  "LOCATION_ISSUE",
  "COMMUNICATION_ISSUE",
  "PRODUCT_OUT_OF_STOCK",
  "CUSTOMER_COMPLAINT",
  "SERVICE_COMPLETION_FAILURE",
  "PAYMENT_ISSUE",
  "SOS_REQUIRES_HUMAN_FOLLOWUP",
]);

const ESCALATION_STATUSES = Object.freeze([
  "NEW",
  "ASSIGNED",
  "UNDER_REVIEW",
  "CONTACT_ATTEMPTED",
  "CUSTOMER_REACHED",
  "ACTION_REQUIRED",
  "RESOLVED",
  "UNRESOLVED",
  "CLOSED",
]);

const ESCALATION_TRANSITIONS = Object.freeze({
  NEW: ["ASSIGNED", "UNDER_REVIEW", "CLOSED"],
  ASSIGNED: ["UNDER_REVIEW", "CONTACT_ATTEMPTED", "ACTION_REQUIRED", "RESOLVED", "UNRESOLVED", "CLOSED"],
  UNDER_REVIEW: ["ASSIGNED", "CONTACT_ATTEMPTED", "ACTION_REQUIRED", "RESOLVED", "UNRESOLVED", "CLOSED"],
  CONTACT_ATTEMPTED: ["CUSTOMER_REACHED", "CONTACT_ATTEMPTED", "ACTION_REQUIRED", "UNRESOLVED", "RESOLVED"],
  CUSTOMER_REACHED: ["ACTION_REQUIRED", "RESOLVED", "UNRESOLVED", "CLOSED"],
  ACTION_REQUIRED: ["CONTACT_ATTEMPTED", "CUSTOMER_REACHED", "RESOLVED", "UNRESOLVED"],
  RESOLVED: ["CLOSED", "UNDER_REVIEW"],
  UNRESOLVED: ["ASSIGNED", "ACTION_REQUIRED", "CLOSED"],
  CLOSED: [],
});

const CONTACT_CHANNELS = Object.freeze([
  "PHONE_CALL",
  "WHATSAPP_BUSINESS",
  "IN_APP_NOTIFICATION",
  "EMAIL",
  "SMS",
]);

const CONSENT_STATUSES = Object.freeze([
  "OPTED_IN",
  "TRANSACTIONAL_ONLY",
  "OPTED_OUT",
  "UNKNOWN",
]);

function clampInt(val, fallback, min, max) {
  const n = Number(val);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(Math.round(n), max));
}

function safeStr(val, maxLen = 160) {
  return String(val ?? "").trim().slice(0, maxLen);
}

/**
 * Mandatory isolation stamp applied to every virtual user, scenario event, and demo order.
 */
function stampSandboxMeta({
  simulationType = "VIRTUAL_USER",
  simulationSessionId = "sess_none",
  scenarioId = "scn_none",
} = {}) {
  return {
    isSimulation: true,
    environment: "SANDBOX",
    realTransaction: false,
    simulationType: safeStr(simulationType, 60) || "VIRTUAL_USER",
    simulationSessionId: safeStr(simulationSessionId, 80) || "sess_none",
    scenarioId: safeStr(scenarioId, 80) || "scn_none",
  };
}

function assertNoProductionLeak(record) {
  if (!record || record.isSimulation !== true || record.environment !== "SANDBOX" || record.realTransaction !== false) {
    throw new Error("SANDBOX_ISOLATION_VIOLATION: Simulation records must carry isSimulation=true, environment=SANDBOX, realTransaction=false.");
  }
  return true;
}

function canTransitionVirtualUser(currentStatus, nextStatus) {
  const allowed = VIRTUAL_USER_TRANSITIONS[String(currentStatus || "").toUpperCase()] || [];
  return allowed.includes(String(nextStatus || "").toUpperCase());
}

function validateVirtualUserSpec(input = {}, existingTotalCount = 0) {
  const simulationRole = String(input.simulationRole || "").toUpperCase();
  const targetApplication = String(input.targetApplication || "CUSTOMER_APP").toUpperCase();
  const simulationProfile = String(input.simulationProfile || "NORMAL").toUpperCase();
  const displayName = safeStr(input.displayName, 80);
  const testRegion = safeStr(input.testRegion || "مدينة نصر", 80);
  const testServiceCategory = safeStr(input.testServiceCategory || "بطارية", 60);
  const scenarioId = safeStr(input.scenarioId || "scn_default", 80);

  if (existingTotalCount >= SANDBOX_LIMITS.maxVirtualUsers) {
    return {
      ok: false,
      error: `RESOURCE_LIMIT_EXCEEDED: maxVirtualUsers (${SANDBOX_LIMITS.maxVirtualUsers}) reached.`,
    };
  }
  if (!VIRTUAL_USER_ROLES.includes(simulationRole)) {
    return { ok: false, error: `Invalid simulationRole. Use ${VIRTUAL_USER_ROLES.join(", ")}.` };
  }
  if (!TARGET_APPLICATIONS.includes(targetApplication)) {
    return { ok: false, error: `Invalid targetApplication. Use ${TARGET_APPLICATIONS.join(", ")}.` };
  }
  if (!SIMULATION_PROFILES.includes(simulationProfile)) {
    return { ok: false, error: `Invalid simulationProfile. Use ${SIMULATION_PROFILES.join(", ")}.` };
  }
  if (displayName.length < 2) {
    return { ok: false, error: "displayName must be at least 2 characters." };
  }

  return {
    ok: true,
    value: {
      displayName,
      simulationRole,
      simulationProfile,
      targetApplication,
      testRegion,
      testServiceCategory,
      scenarioId,
      status: "CREATED",
      ...stampSandboxMeta({
        simulationType: "VIRTUAL_USER",
        simulationSessionId: input.simulationSessionId || "sess_idle",
        scenarioId,
      }),
    },
  };
}

function validateScenarioSpec(input = {}) {
  const name = safeStr(input.name, 120);
  const scenarioType = String(input.scenarioType || "").toUpperCase();
  const scheduleMode = String(input.scheduleMode || "INSTANT").toUpperCase();
  const targetApplication = String(input.targetApplication || "CUSTOMER_APP").toUpperCase();
  const goal = safeStr(input.goal, 400);
  const region = safeStr(input.region || "مدينة نصر", 80);
  const requiredRoles = Array.isArray(input.requiredRoles)
    ? [...new Set(input.requiredRoles.map((r) => String(r).toUpperCase()).filter((r) => VIRTUAL_USER_ROLES.includes(r)))]
    : ["CUSTOMER", "TECHNICIAN"];
  const steps = Array.isArray(input.steps)
    ? input.steps.map((s) => safeStr(s, 200)).filter(Boolean).slice(0, 20)
    : [];

  if (name.length < 3) return { ok: false, error: "Scenario name must be at least 3 characters." };
  if (!SCENARIO_TYPES.includes(scenarioType)) {
    return { ok: false, error: `Unsupported scenarioType: ${scenarioType}` };
  }
  if (!SCHEDULE_MODES.includes(scheduleMode)) {
    return { ok: false, error: `Unsupported scheduleMode: ${scheduleMode}` };
  }
  if (!TARGET_APPLICATIONS.includes(targetApplication)) {
    return { ok: false, error: `Unsupported targetApplication: ${targetApplication}` };
  }

  const maxUsers = clampInt(input.maxUsers, 5, 1, SANDBOX_LIMITS.maxVirtualUsers);
  const maxSessions = clampInt(input.maxSessions, 2, 1, SANDBOX_LIMITS.maxConcurrentSessions);
  const durationSec = clampInt(input.durationSec, 300, 10, SANDBOX_LIMITS.maxDurationSec);
  const intervalMs = clampInt(input.intervalMs, 1000, SANDBOX_LIMITS.minIntervalMs, SANDBOX_LIMITS.maxIntervalMs);
  const maxEvents = clampInt(input.maxEvents, 20, 1, SANDBOX_LIMITS.maxEventsPerRun);
  const allowedErrorRatePct = clampInt(input.allowedErrorRatePct, 10, 0, 100);
  const scheduledForIso = scheduleMode === "SCHEDULED_AT" ? safeStr(input.scheduledForIso, 40) : null;
  const cronExpression = scheduleMode === "PERIODIC" ? safeStr(input.cronExpression, 60) : null;

  return {
    ok: true,
    value: {
      name,
      goal: goal || `Validate ${scenarioType} end-to-end inside isolated SANDBOX.`,
      scenarioType,
      scheduleMode,
      scheduledForIso,
      cronExpression,
      targetApplication,
      region,
      requiredRoles: requiredRoles.length ? requiredRoles : ["CUSTOMER"],
      steps: steps.length ? steps : [`INITIALIZE_${scenarioType}`, "VERIFY_ISOLATION_FLAGS", "RECORD_OUTCOME"],
      limits: {
        maxUsers,
        maxSessions,
        durationSec,
        intervalMs,
        maxEvents,
        allowedErrorRatePct,
      },
      autoStopOnLimitExceeded: true,
      autoStopOnSafetyFailure: true,
      ...stampSandboxMeta({
        simulationType: scenarioType,
        simulationSessionId: "sess_template",
        scenarioId: safeStr(input.scenarioId || "scn_pending", 80),
      }),
    },
  };
}

function canTransitionEscalation(currentStatus, nextStatus) {
  const allowed = ESCALATION_TRANSITIONS[String(currentStatus || "").toUpperCase()] || [];
  return allowed.includes(String(nextStatus || "").toUpperCase());
}

function validateContactLogInput(input = {}) {
  const channel = String(input.channel || "").toUpperCase();
  const consentStatus = String(input.consentStatus || "UNKNOWN").toUpperCase();
  const purpose = String(input.purpose || "SERVICE_RECOVERY").toUpperCase();
  const result = safeStr(input.result, 240);
  const nextAction = safeStr(input.nextAction, 240);
  const messageTemplateId = safeStr(input.messageTemplateId, 80) || null;

  if (!CONTACT_CHANNELS.includes(channel)) {
    return { ok: false, error: `Invalid contact channel. Use ${CONTACT_CHANNELS.join(", ")}.` };
  }
  if (!CONSENT_STATUSES.includes(consentStatus)) {
    return { ok: false, error: `Invalid consentStatus. Use ${CONSENT_STATUSES.join(", ")}.` };
  }
  if (purpose === "PROMOTIONAL" && consentStatus !== "OPTED_IN") {
    return {
      ok: false,
      error: "CONSENT_REQUIRED: Promotional outreach requires explicit OPTED_IN consent.",
    };
  }
  if (consentStatus === "OPTED_OUT" && channel === "WHATSAPP_BUSINESS") {
    return {
      ok: false,
      error: "CONSENT_REQUIRED: Cannot send WhatsApp Business message to OPTED_OUT user.",
    };
  }
  if (result.length < 2) {
    return { ok: false, error: "Contact attempt result is required." };
  }

  return {
    ok: true,
    value: {
      channel,
      consentStatus,
      purpose,
      result,
      nextAction: nextAction || "MONITOR",
      messageTemplateId,
      followUpAtIso: safeStr(input.followUpAtIso, 40) || null,
    },
  };
}

function buildDemoOrderRecord({
  demoType = "MERCHANT_DEMO_ORDER",
  targetRole = "MERCHANT",
  itemName = "قطعة تجريبية للتدريب",
  category = "كهرباء",
  district = "مدينة نصر",
  qty = 1,
  simulationSessionId = "sess_demo",
  scenarioId = "scn_demo",
  correlationId = "corr_demo",
} = {}) {
  const record = {
    demoLabel: "DEMO",
    simulationTag: "SIMULATED",
    demoType: safeStr(demoType, 60),
    targetRole: safeStr(targetRole, 30),
    itemName: safeStr(itemName, 120),
    category: safeStr(category, 60),
    district: safeStr(district, 80),
    qty: clampInt(qty, 1, 1, 100),
    deductsRealInventory: false,
    issuesRealInvoice: false,
    accruesRealCommission: false,
    sendsRealFcm: false,
    status: "DEMO_OPEN",
    correlationId: safeStr(correlationId, 80),
    ...stampSandboxMeta({
      simulationType: demoType,
      simulationSessionId,
      scenarioId,
    }),
  };
  assertNoProductionLeak(record);
  return record;
}

function buildDemandGapRecord(input = {}) {
  const itemOrService = safeStr(input.itemOrService, 140);
  const category = safeStr(input.category || "SPARE_PART", 40).toUpperCase();
  const district = safeStr(input.district || "غير محدد", 80);
  const gapType = String(input.gapType || "PRODUCT_OUT_OF_STOCK").toUpperCase();
  const allowedGapTypes = ["PRODUCT_OUT_OF_STOCK", "NO_TECHNICIAN_AVAILABLE", "SERVICE_NOT_OFFERED"];

  if (itemOrService.length < 2) {
    return { ok: false, error: "itemOrService must be at least 2 characters." };
  }
  if (!allowedGapTypes.includes(gapType)) {
    return { ok: false, error: `Invalid gapType. Use ${allowedGapTypes.join(", ")}.` };
  }

  return {
    ok: true,
    value: {
      gapType,
      itemOrService,
      category,
      district,
      relatedTicketId: safeStr(input.relatedTicketId, 128) || null,
      merchantId: safeStr(input.merchantId, 128) || null,
      alternativesSuggested: clampInt(input.alternativesSuggested, 0, 0, 50),
      notifyCustomerOnRestock: Boolean(input.notifyCustomerOnRestock),
      consentStatus: CONSENT_STATUSES.includes(String(input.consentStatus || "").toUpperCase())
        ? String(input.consentStatus).toUpperCase()
        : "UNKNOWN",
      status: "OPEN",
      isSimulation: false,
      environment: "PRODUCTION",
    },
  };
}

/**
 * Pure anonymized historical aggregation helper (zero PII emitted).
 */
function summarizeHistoricalStats(rows = []) {
  const byDistrict = {};
  const byCategory = {};
  let completedCount = 0;

  for (const row of rows) {
    if (!row || row.isSimulation === true || row.environment === "SANDBOX") continue;
    const dist = safeStr(row.district || row.location?.address || "غير محدد", 60);
    const cat = safeStr(row.faultCategory || row.diagnosis?.category || row.category || "عام", 60);
    byDistrict[dist] = (byDistrict[dist] || 0) + 1;
    byCategory[cat] = (byCategory[cat] || 0) + 1;
    if (String(row.status || "").toUpperCase() === "COMPLETED") completedCount += 1;
  }

  const realTotal = Object.values(byDistrict).reduce((a, b) => a + b, 0);
  return {
    sourceType: "AGGREGATED_ANONYMIZED_HISTORICAL",
    containsLiveOrders: false,
    realTotalSampled: realTotal,
    completedCount,
    topDistricts: Object.entries(byDistrict)
      .sort((a, b) => b[1] - a[1])
      .slice(0, 5)
      .map(([district, count]) => ({ district, count })),
    topCategories: Object.entries(byCategory)
      .sort((a, b) => b[1] - a[1])
      .slice(0, 5)
      .map(([category, count]) => ({ category, count })),
  };
}

module.exports = {
  VIRTUAL_USER_ROLES,
  VIRTUAL_USER_STATUSES,
  VIRTUAL_USER_COMMANDS,
  VIRTUAL_USER_TRANSITIONS,
  TARGET_APPLICATIONS,
  SIMULATION_PROFILES,
  SCENARIO_TYPES,
  SCHEDULE_MODES,
  SANDBOX_LIMITS,
  ESCALATION_REASONS,
  ESCALATION_STATUSES,
  ESCALATION_TRANSITIONS,
  CONTACT_CHANNELS,
  CONSENT_STATUSES,
  stampSandboxMeta,
  assertNoProductionLeak,
  canTransitionVirtualUser,
  validateVirtualUserSpec,
  validateScenarioSpec,
  canTransitionEscalation,
  validateContactLogInput,
  buildDemoOrderRecord,
  buildDemandGapRecord,
  summarizeHistoricalStats,
};
