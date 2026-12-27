const test = require("node:test");
const assert = require("node:assert/strict");
const {
  SCENARIO_TYPES,
  ESCALATION_REASONS,
  SANDBOX_LIMITS,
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
} = require("./simulationEngine");

test("stampSandboxMeta & assertNoProductionLeak enforce strict isolation flags", () => {
  const meta = stampSandboxMeta({
    simulationType: "SOS_REQUEST",
    simulationSessionId: "sess_1",
    scenarioId: "scn_1",
  });
  assert.equal(meta.isSimulation, true);
  assert.equal(meta.environment, "SANDBOX");
  assert.equal(meta.realTransaction, false);
  assert.equal(assertNoProductionLeak(meta), true);

  assert.throws(() => assertNoProductionLeak({ isSimulation: false, environment: "SANDBOX", realTransaction: false }));
  assert.throws(() => assertNoProductionLeak({ isSimulation: true, environment: "PRODUCTION", realTransaction: false }));
  assert.throws(() => assertNoProductionLeak({ isSimulation: true, environment: "SANDBOX", realTransaction: true }));
});

test("validateVirtualUserSpec enforces role, profile, app, and maxVirtualUsers cap", () => {
  const okRes = validateVirtualUserSpec({
    displayName: "عميل اختبار المعادي",
    simulationRole: "CUSTOMER",
    targetApplication: "CUSTOMER_APP",
    simulationProfile: "NORMAL",
    testRegion: "المعادي",
  }, 5);
  assert.equal(okRes.ok, true);
  assert.equal(okRes.value.isSimulation, true);
  assert.equal(okRes.value.environment, "SANDBOX");
  assert.equal(okRes.value.realTransaction, false);
  assert.equal(okRes.value.status, "CREATED");

  const capRes = validateVirtualUserSpec({
    displayName: "Over Limit",
    simulationRole: "TECHNICIAN",
  }, SANDBOX_LIMITS.maxVirtualUsers);
  assert.equal(capRes.ok, false);
  assert.match(capRes.error, /RESOURCE_LIMIT_EXCEEDED/);

  const badRole = validateVirtualUserSpec({ displayName: "Bad", simulationRole: "SUPER_ADMIN" }, 0);
  assert.equal(badRole.ok, false);
});

test("Virtual user lifecycle transitions allow valid steps and block archived resurrection", () => {
  assert.equal(canTransitionVirtualUser("CREATED", "ACTIVE"), true);
  assert.equal(canTransitionVirtualUser("ACTIVE", "PAUSED"), true);
  assert.equal(canTransitionVirtualUser("PAUSED", "ACTIVE"), true);
  assert.equal(canTransitionVirtualUser("ACTIVE", "STOPPED"), true);
  assert.equal(canTransitionVirtualUser("STOPPED", "ARCHIVED"), true);
  assert.equal(canTransitionVirtualUser("ARCHIVED", "ACTIVE"), false);
  assert.equal(canTransitionVirtualUser("CREATED", "COMPLETED"), false);
});

test("validateScenarioSpec covers all 16 blueprint scenario types and clamps resource limits", () => {
  assert.equal(SCENARIO_TYPES.length, 16);
  for (const sType of SCENARIO_TYPES) {
    const res = validateScenarioSpec({
      name: `Test ${sType}`,
      scenarioType: sType,
      scheduleMode: "INSTANT",
      maxUsers: 99999,
      maxEvents: 99999,
      durationSec: 99999,
    });
    assert.equal(res.ok, true, `Scenario ${sType} should validate`);
    assert.equal(res.value.limits.maxUsers, SANDBOX_LIMITS.maxVirtualUsers);
    assert.equal(res.value.limits.maxEvents, SANDBOX_LIMITS.maxEventsPerRun);
    assert.equal(res.value.limits.durationSec, SANDBOX_LIMITS.maxDurationSec);
    assert.equal(res.value.environment, "SANDBOX");
  }
});

test("Operations escalation state machine and consent-checked contact logs", () => {
  assert.equal(ESCALATION_REASONS.length, 11);
  assert.equal(canTransitionEscalation("NEW", "ASSIGNED"), true);
  assert.equal(canTransitionEscalation("ASSIGNED", "CONTACT_ATTEMPTED"), true);
  assert.equal(canTransitionEscalation("CONTACT_ATTEMPTED", "CUSTOMER_REACHED"), true);
  assert.equal(canTransitionEscalation("CUSTOMER_REACHED", "RESOLVED"), true);
  assert.equal(canTransitionEscalation("RESOLVED", "CLOSED"), true);
  assert.equal(canTransitionEscalation("CLOSED", "ASSIGNED"), false);

  const promoBlocked = validateContactLogInput({
    channel: "WHATSAPP_BUSINESS",
    consentStatus: "UNKNOWN",
    purpose: "PROMOTIONAL",
    result: "Attempted",
  });
  assert.equal(promoBlocked.ok, false);
  assert.match(promoBlocked.error, /CONSENT_REQUIRED/);

  const optOutBlocked = validateContactLogInput({
    channel: "WHATSAPP_BUSINESS",
    consentStatus: "OPTED_OUT",
    purpose: "SERVICE_RECOVERY",
    result: "Attempted",
  });
  assert.equal(optOutBlocked.ok, false);

  const allowed = validateContactLogInput({
    channel: "PHONE_CALL",
    consentStatus: "TRANSACTIONAL_ONLY",
    purpose: "SERVICE_RECOVERY",
    result: "تم التواصل مع العميل وتأكيد الموعد",
  });
  assert.equal(allowed.ok, true);
});

test("Demo order record and demand gap builder never affect real stock/finance", () => {
  const demo = buildDemoOrderRecord({
    demoType: "MERCHANT_ORDER",
    targetRole: "MERCHANT",
    itemName: "بطارية 70 أمبير (تجريبي)",
  });
  assert.equal(demo.demoLabel, "DEMO");
  assert.equal(demo.simulationTag, "SIMULATED");
  assert.equal(demo.isSimulation, true);
  assert.equal(demo.environment, "SANDBOX");
  assert.equal(demo.realTransaction, false);
  assert.equal(demo.deductsRealInventory, false);
  assert.equal(demo.issuesRealInvoice, false);
  assert.equal(demo.accruesRealCommission, false);
  assert.equal(demo.sendsRealFcm, false);

  const gap = buildDemandGapRecord({
    gapType: "PRODUCT_OUT_OF_STOCK",
    itemOrService: "دينامو تويوتا كورولا 2022",
    district: "مدينة نصر",
  });
  assert.equal(gap.ok, true);
  assert.equal(gap.value.isSimulation, false);
  assert.equal(gap.value.environment, "PRODUCTION");
});

test("summarizeHistoricalStats excludes SANDBOX records and strips PII", () => {
  const summary = summarizeHistoricalStats([
    { district: "مدينة نصر", faultCategory: "بطارية", status: "COMPLETED", customer: { phone: "01000000000" } },
    { district: "مدينة نصر", faultCategory: "كهرباء", status: "WAITING" },
    { district: "المعادي", faultCategory: "بطارية", status: "COMPLETED", isSimulation: true, environment: "SANDBOX" },
  ]);
  assert.equal(summary.containsLiveOrders, false);
  assert.equal(summary.realTotalSampled, 2);
  assert.equal(summary.completedCount, 1);
  assert.equal(summary.topDistricts[0].district, "مدينة نصر");
  assert.equal(JSON.stringify(summary).includes("01000000000"), false);
});
