/**
 * Pure, zero-dependency SLA, duplicate-SOS guard, penalty/compensation policy,
 * and WhatsApp-only OTP security engine for Nagda Egypt (2027 Enhancements).
 */

const crypto = require("crypto");

const DUPLICATE_SOS_MESSAGE_AR =
  "لديك طلب إغاثة قائم بالفعل. يمكنك متابعة حالة الطلب الحالي، ولن تتمكن من إنشاء تشخيص أو طلب إغاثة جديد حتى انتهاء العملية الحالية.";

const DUPLICATE_SOS_MESSAGE_EN =
  "You already have an active roadside assistance request. You can track your current request, and you cannot start a new diagnosis or SOS request until the current operation finishes.";

/**
 * Reconciled active statuses combining canonical backend values and business spec aliases.
 */
const ACTIVE_SOS_STATUSES_RECONCILED = Object.freeze([
  "NEW",
  "SOS_CREATED",
  "EMERGENCY_TRIGGERED",
  "SEARCHING",
  "SEARCHING_TECH",
  "SEARCHING_FOR_TECHNICIAN",
  "WAITING",
  "WAITING_FOR_CUSTOMER",
  "ASSIGNED",
  "TECHNICIAN_ASSIGNED",
  "ACCEPTED",
  "TECHNICIAN_ACCEPTED",
  "TECHNICIAN_EN_ROUTE",
  "ARRIVED",
  "TECHNICIAN_ARRIVED",
  "IN_PROGRESS",
  "SERVICE_IN_PROGRESS",
  "PAYMENT_PENDING",
  "COMPLETION_PENDING",
]);

const TERMINAL_SOS_STATUSES_RECONCILED = Object.freeze([
  "COMPLETED",
  "REJECTED",
  "CANCELLED",
  "EXPIRED",
  "DISPUTED",
]);

const CANCELLABLE_OVERDUE_STATUSES = Object.freeze([
  "ASSIGNED",
  "TECHNICIAN_ASSIGNED",
  "ACCEPTED",
  "TECHNICIAN_ACCEPTED",
  "TECHNICIAN_EN_ROUTE",
]);

const ADMIN_SLA_DECISIONS = Object.freeze([
  "EXCUSE_APPROVED",
  "EXCUSE_REJECTED",
  "PENALTY_WAIVED",
  "PENALTY_REDUCED",
  "PENALTY_APPLIED",
  "PENALTY_MULTIPLIED",
  "CUSTOMER_COMPENSATION_ISSUED",
  "CASE_ESCALATED",
]);

const EXCUSE_REASONS = Object.freeze([
  "VEHICLE_BREAKDOWN",
  "ROAD_CLOSURE",
  "SERIOUS_TRAFFIC_INCIDENT",
  "MEDICAL_EMERGENCY",
  "OTHER_EXCEPTIONAL",
]);

const COMPENSATION_TYPES = Object.freeze([
  "WALLET_CREDIT",
  "DISCOUNT_VOUCHER",
  "SERVICE_CREDIT",
  "GOODWILL_COMPENSATION",
]);

const DEFAULT_SLA_POLICY_CONFIG = Object.freeze({
  version: 1,
  defaultEtaMinutes: 25,
  gracePeriodMinutes: 10,
  delaySupportThresholdMinutes: 25,
  allowCustomerSupportOnDelay: true,
  cancelEligibilityAfterDeadline: true,
  standardPenaltyEgp: 50,
  maxPenaltyEgp: 500,
  maxPenaltyMultiplier: 3,
  repeatedViolationThreshold: 3,
  maxCustomerCompensationEgp: 500,
  highValueApprovalThresholdEgp: 200,
  allowEmergencyExcuse: true,
  whatsappOtpExpirySec: 300,
  whatsappOtpMaxAttempts: 5,
  whatsappOtpResendCooldownSec: 60,
});

function isStatusActiveForGuard(status) {
  return ACTIVE_SOS_STATUSES_RECONCILED.includes(String(status || "").toUpperCase());
}

/**
 * Compute authoritative server ETA and arrival deadline timestamps.
 */
function computeArrivalDeadline({ assignedAtMs, etaMinutes, gracePeriodMinutes }) {
  const baseMs = Number(assignedAtMs);
  const safeBase = Number.isFinite(baseMs) && baseMs > 0 ? Math.floor(baseMs) : Date.now();
  const safeEta = Math.max(5, Math.min(240, Math.round(Number(etaMinutes ?? DEFAULT_SLA_POLICY_CONFIG.defaultEtaMinutes))));
  const safeGrace = Math.max(0, Math.min(120, Math.round(Number(gracePeriodMinutes ?? DEFAULT_SLA_POLICY_CONFIG.gracePeriodMinutes))));
  const estimatedArrivalAtMs = safeBase + safeEta * 60_000;
  const arrivalDeadlineMs = estimatedArrivalAtMs + safeGrace * 60_000;
  return {
    assignedAtMs: safeBase,
    originalEtaMinutes: safeEta,
    gracePeriodMinutes: safeGrace,
    estimatedArrivalAtMs,
    arrivalDeadlineMs,
    estimatedArrivalIso: new Date(estimatedArrivalAtMs).toISOString(),
    arrivalDeadlineIso: new Date(arrivalDeadlineMs).toISOString(),
  };
}

/**
 * Evaluate whether the delayed-technician support button and penalty-free cancellation
 * button should be enabled on the server.
 */
function evaluateCustomerDelayState({ ticket, nowMs = Date.now(), slaPolicy = DEFAULT_SLA_POLICY_CONFIG }) {
  if (!ticket || typeof ticket !== "object") {
    return {
      supportButtonVisible: false,
      cancelEligible: false,
      cancelBlockReason: "TICKET_NOT_FOUND",
      elapsedDelaySec: 0,
      deadlineExpired: false,
      extensionActive: false,
    };
  }
  const sla = ticket.sla || {};
  const status = String(ticket.status || "").toUpperCase();
  const estimatedArrivalAtMs = Number(sla.estimatedArrivalAtMs || 0);
  const effectiveDeadlineMs = Number(sla.arrivalDeadlineMs || 0);
  const arrivalVerified = sla.arrivalVerified === true || status === "ARRIVED" || status === "IN_PROGRESS" || status === "COMPLETED";
  const extensionActive = sla.activeExtension === true && Number(sla.extendedUntilMs || 0) > nowMs;
  const compatibleStatus = CANCELLABLE_OVERDUE_STATUSES.includes(status);

  const elapsedDelaySec =
    estimatedArrivalAtMs > 0 && nowMs > estimatedArrivalAtMs
      ? Math.floor((nowMs - estimatedArrivalAtMs) / 1000)
      : 0;
  const deadlineExpired = effectiveDeadlineMs > 0 && nowMs >= effectiveDeadlineMs;

  const supportButtonVisible =
    Boolean(slaPolicy.allowCustomerSupportOnDelay !== false) &&
    compatibleStatus &&
    !arrivalVerified &&
    estimatedArrivalAtMs > 0 &&
    nowMs > estimatedArrivalAtMs;

  let cancelEligible = false;
  let cancelBlockReason = "OK";
  if (arrivalVerified) {
    cancelBlockReason = "ARRIVAL_ALREADY_VERIFIED";
  } else if (!compatibleStatus) {
    cancelBlockReason = "INCOMPATIBLE_STATUS";
  } else if (!slaPolicy.cancelEligibilityAfterDeadline) {
    cancelBlockReason = "POLICY_DISABLED";
  } else if (extensionActive) {
    cancelBlockReason = "ADMIN_EXTENSION_ACTIVE";
  } else if (!effectiveDeadlineMs || !deadlineExpired) {
    cancelBlockReason = "DEADLINE_NOT_EXPIRED";
  } else {
    cancelEligible = true;
  }

  return {
    supportButtonVisible,
    cancelEligible,
    cancelBlockReason,
    elapsedDelaySec,
    deadlineExpired,
    extensionActive,
  };
}

/**
 * Resolve concurrent cancellation vs QR arrival verification deterministically inside a transaction.
 */
function resolveCancelVsArrivalRace({ ticket, action, nowMs = Date.now(), slaPolicy = DEFAULT_SLA_POLICY_CONFIG }) {
  const status = String(ticket?.status || "").toUpperCase();
  if (action === "CANCEL") {
    if (status === "ARRIVED" || ticket?.sla?.arrivalVerified === true) {
      return { ok: false, winner: "ARRIVAL", reason: "ARRIVAL_ALREADY_VERIFIED" };
    }
    if (status === "CANCELLED") {
      return { ok: false, winner: "CANCEL", reason: "ALREADY_CANCELLED" };
    }
    const check = evaluateCustomerDelayState({ ticket, nowMs, slaPolicy });
    if (!check.cancelEligible) {
      return { ok: false, winner: "ACTIVE", reason: check.cancelBlockReason };
    }
    return { ok: true, winner: "CANCEL", reason: "DEADLINE_EXPIRED_NO_PENALTY" };
  }
  if (action === "VERIFY_ARRIVAL") {
    if (status === "CANCELLED" || status === "EXPIRED" || status === "COMPLETED") {
      return { ok: false, winner: status, reason: `TICKET_${status}` };
    }
    return { ok: true, winner: "ARRIVAL", reason: "OK" };
  }
  return { ok: false, winner: "NONE", reason: "UNKNOWN_ACTION" };
}

/**
 * Validate administrative SLA decision amounts, policy caps, and OWNER oversight gates.
 */
function validateSlaDecision({
  decisionType,
  amountEgp = 0,
  multiplier = 1,
  policy = DEFAULT_SLA_POLICY_CONFIG,
  callerIsOwner = false,
  reason = "",
}) {
  const decision = String(decisionType || "").toUpperCase();
  if (!ADMIN_SLA_DECISIONS.includes(decision)) {
    return { ok: false, error: "Unsupported SLA decision type." };
  }
  const safeReason = String(reason || "").trim();
  if (safeReason.length < 5) {
    return { ok: false, error: "Decision reason (at least 5 characters) is mandatory." };
  }

  const maxPenalty = Math.max(0, Number(policy.maxPenaltyEgp ?? DEFAULT_SLA_POLICY_CONFIG.maxPenaltyEgp));
  const maxMult = Math.max(1, Number(policy.maxPenaltyMultiplier ?? DEFAULT_SLA_POLICY_CONFIG.maxPenaltyMultiplier));
  const maxComp = Math.max(0, Number(policy.maxCustomerCompensationEgp ?? DEFAULT_SLA_POLICY_CONFIG.maxCustomerCompensationEgp));
  const highValueThreshold = Math.max(
    0,
    Number(policy.highValueApprovalThresholdEgp ?? DEFAULT_SLA_POLICY_CONFIG.highValueApprovalThresholdEgp)
  );
  const standardPenalty = Math.max(0, Number(policy.standardPenaltyEgp ?? DEFAULT_SLA_POLICY_CONFIG.standardPenaltyEgp));

  let computedPenaltyEgp = 0;
  let computedCompEgp = 0;
  let requiresOwnerApproval = false;

  if (decision === "PENALTY_APPLIED") {
    const raw = amountEgp ? Number(amountEgp) : standardPenalty;
    if (!Number.isFinite(raw) || raw <= 0 || raw > maxPenalty) {
      return { ok: false, error: `Penalty amount must be between 1 and ${maxPenalty} EGP.` };
    }
    computedPenaltyEgp = Math.round(raw);
    requiresOwnerApproval = computedPenaltyEgp >= highValueThreshold;
  } else if (decision === "PENALTY_REDUCED") {
    const raw = Number(amountEgp);
    if (!Number.isFinite(raw) || raw < 0 || raw > maxPenalty) {
      return { ok: false, error: `Reduced penalty must be between 0 and ${maxPenalty} EGP.` };
    }
    computedPenaltyEgp = Math.round(raw);
  } else if (decision === "PENALTY_MULTIPLIED") {
    const m = Number(multiplier);
    if (!Number.isFinite(m) || m < 1.5 || m > maxMult) {
      return { ok: false, error: `Penalty multiplier must be between 1.5 and ${maxMult}.` };
    }
    computedPenaltyEgp = Math.min(maxPenalty, Math.round(standardPenalty * m));
    requiresOwnerApproval = true;
  } else if (decision === "CUSTOMER_COMPENSATION_ISSUED") {
    const raw = Number(amountEgp);
    if (!Number.isFinite(raw) || raw <= 0 || raw > maxComp) {
      return { ok: false, error: `Compensation must be between 1 and ${maxComp} EGP.` };
    }
    computedCompEgp = Math.round(raw);
    requiresOwnerApproval = computedCompEgp >= highValueThreshold;
  }

  if (requiresOwnerApproval && !callerIsOwner) {
    return {
      ok: false,
      error: "OWNER approval is required for high-value penalties, multipliers, or compensations.",
      requiresOwnerApproval: true,
    };
  }

  return {
    ok: true,
    decision,
    reason: safeReason.slice(0, 500),
    computedPenaltyEgp,
    computedCompEgp,
    requiresOwnerApproval,
  };
}

/**
 * Generate a 6-digit OTP and store only salted scrypt hash (never plaintext).
 */
function generateSixDigitOtp() {
  return String(crypto.randomInt(100000, 1000000));
}

function hashOtpCode(otp, saltHex) {
  const salt = saltHex || crypto.randomBytes(16).toString("hex");
  const hash = crypto.scryptSync(String(otp), salt, 32).toString("hex");
  return { salt, hash };
}

function verifyOtpTimingSafe(enteredOtp, salt, storedHash) {
  if (typeof enteredOtp !== "string" || !salt || !storedHash) return false;
  const candidate = crypto.scryptSync(enteredOtp.trim(), salt, 32);
  const expected = Buffer.from(storedHash, "hex");
  if (candidate.length !== expected.length) return false;
  return crypto.timingSafeEqual(candidate, expected);
}

/**
 * Enforce WhatsApp-only OTP channel policy — strictly rejects SMS or Email OTP channels.
 */
function validateWhatsAppOtpChannel(channel) {
  const c = String(channel || "WHATSAPP").toUpperCase();
  if (c !== "WHATSAPP") {
    return {
      ok: false,
      error: "WhatsApp is the only permitted OTP delivery channel. SMS and email OTP are disabled.",
    };
  }
  return { ok: true, channel: "WHATSAPP" };
}

function checkWhatsAppOtpRateLimit({ lastSentAtMs = 0, cooldownSec = 60, nowMs = Date.now() }) {
  const elapsedSec = lastSentAtMs > 0 ? Math.floor((nowMs - lastSentAtMs) / 1000) : cooldownSec + 1;
  if (elapsedSec < cooldownSec) {
    return { ok: false, retryAfterSec: cooldownSec - elapsedSec };
  }
  return { ok: true, retryAfterSec: 0 };
}

module.exports = {
  DUPLICATE_SOS_MESSAGE_AR,
  DUPLICATE_SOS_MESSAGE_EN,
  ACTIVE_SOS_STATUSES_RECONCILED,
  TERMINAL_SOS_STATUSES_RECONCILED,
  CANCELLABLE_OVERDUE_STATUSES,
  ADMIN_SLA_DECISIONS,
  EXCUSE_REASONS,
  COMPENSATION_TYPES,
  DEFAULT_SLA_POLICY_CONFIG,
  isStatusActiveForGuard,
  computeArrivalDeadline,
  evaluateCustomerDelayState,
  resolveCancelVsArrivalRace,
  validateSlaDecision,
  generateSixDigitOtp,
  hashOtpCode,
  verifyOtpTimingSafe,
  validateWhatsAppOtpChannel,
  checkWhatsAppOtpRateLimit,
};
