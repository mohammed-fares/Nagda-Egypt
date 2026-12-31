const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  DUPLICATE_SOS_MESSAGE_AR,
  ADMIN_SLA_DECISIONS,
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
} = require("./slaEngine");

test("Duplicate SOS guard recognizes all active statuses and releases on terminal states", () => {
  for (const s of [
    "NEW",
    "SOS_CREATED",
    "SEARCHING",
    "SEARCHING_FOR_TECHNICIAN",
    "ASSIGNED",
    "TECHNICIAN_ACCEPTED",
    "TECHNICIAN_EN_ROUTE",
    "TECHNICIAN_ARRIVED",
    "WAITING_FOR_CUSTOMER",
    "SERVICE_IN_PROGRESS",
    "PAYMENT_PENDING",
    "COMPLETION_PENDING",
  ]) {
    assert.equal(isStatusActiveForGuard(s), true, `Expected ${s} to be active`);
  }
  for (const t of ["COMPLETED", "CANCELLED", "REJECTED", "EXPIRED", "DISPUTED"]) {
    assert.equal(isStatusActiveForGuard(t), false, `Expected ${t} to be terminal`);
  }
  assert.ok(DUPLICATE_SOS_MESSAGE_AR.includes("لديك طلب إغاثة قائم بالفعل"));
});

test("Server computes authoritative ETA and arrival deadline timestamps", () => {
  const base = 1_700_000_000_000;
  const d = computeArrivalDeadline({ assignedAtMs: base, etaMinutes: 25, gracePeriodMinutes: 10 });
  assert.equal(d.assignedAtMs, base);
  assert.equal(d.originalEtaMinutes, 25);
  assert.equal(d.gracePeriodMinutes, 10);
  assert.equal(d.estimatedArrivalAtMs, base + 25 * 60_000);
  assert.equal(d.arrivalDeadlineMs, base + 35 * 60_000);
});

test("Customer delay support appears after ETA; penalty-free cancellation requires expired deadline & no extension", () => {
  const base = 1_700_000_000_000;
  const sla = computeArrivalDeadline({ assignedAtMs: base, etaMinutes: 20, gracePeriodMinutes: 10 });
  const ticket = { status: "ACCEPTED", sla: { ...sla, arrivalVerified: false, activeExtension: false } };

  // Before ETA: neither support nor cancel
  const early = evaluateCustomerDelayState({ ticket, nowMs: base + 10 * 60_000 });
  assert.equal(early.supportButtonVisible, false);
  assert.equal(early.cancelEligible, false);
  assert.equal(early.cancelBlockReason, "DEADLINE_NOT_EXPIRED");

  // Past ETA, before deadline: support visible, cancel blocked
  const delayed = evaluateCustomerDelayState({ ticket, nowMs: base + 25 * 60_000 });
  assert.equal(delayed.supportButtonVisible, true);
  assert.equal(delayed.cancelEligible, false);
  assert.equal(delayed.elapsedDelaySec, 300);

  // Past deadline with active admin extension: cancel blocked
  const extendedTicket = {
    status: "ACCEPTED",
    sla: { ...sla, arrivalVerified: false, activeExtension: true, extendedUntilMs: base + 45 * 60_000 },
  };
  const extState = evaluateCustomerDelayState({ ticket: extendedTicket, nowMs: base + 32 * 60_000 });
  assert.equal(extState.cancelEligible, false);
  assert.equal(extState.cancelBlockReason, "ADMIN_EXTENSION_ACTIVE");

  // Past deadline with no extension and no QR arrival: cancel eligible!
  const overdue = evaluateCustomerDelayState({ ticket, nowMs: base + 35 * 60_000 });
  assert.equal(overdue.supportButtonVisible, true);
  assert.equal(overdue.cancelEligible, true);

  // After valid QR arrival verification: cancel blocked forever
  const arrived = evaluateCustomerDelayState({
    ticket: { status: "ARRIVED", sla: { ...sla, arrivalVerified: true } },
    nowMs: base + 40 * 60_000,
  });
  assert.equal(arrived.cancelEligible, false);
  assert.equal(arrived.cancelBlockReason, "ARRIVAL_ALREADY_VERIFIED");
});

test("Concurrent QR arrival vs cancellation resolves deterministically", () => {
  const base = 1_700_000_000_000;
  const sla = computeArrivalDeadline({ assignedAtMs: base, etaMinutes: 20, gracePeriodMinutes: 5 });

  // Arrival wins if ticket is already ARRIVED
  assert.deepEqual(
    resolveCancelVsArrivalRace({
      ticket: { status: "ARRIVED", sla: { ...sla, arrivalVerified: true } },
      action: "CANCEL",
      nowMs: base + 30 * 60_000,
    }),
    { ok: false, winner: "ARRIVAL", reason: "ARRIVAL_ALREADY_VERIFIED" }
  );

  // Cancel wins if overdue and unverified
  assert.deepEqual(
    resolveCancelVsArrivalRace({
      ticket: { status: "ASSIGNED", sla: { ...sla, arrivalVerified: false } },
      action: "CANCEL",
      nowMs: base + 30 * 60_000,
    }),
    { ok: true, winner: "CANCEL", reason: "DEADLINE_EXPIRED_NO_PENALTY" }
  );

  // Late QR scan rejected once ticket is CANCELLED
  assert.deepEqual(
    resolveCancelVsArrivalRace({
      ticket: { status: "CANCELLED", sla },
      action: "VERIFY_ARRIVAL",
      nowMs: base + 31 * 60_000,
    }),
    { ok: false, winner: "CANCELLED", reason: "TICKET_CANCELLED" }
  );
});

test("SLA decision validator covers all 8 types, enforces policy caps, and requires OWNER oversight for high-value actions", () => {
  assert.equal(ADMIN_SLA_DECISIONS.length, 8);

  // Standard penalty permitted for non-OWNER below threshold
  const okStd = validateSlaDecision({
    decisionType: "PENALTY_APPLIED",
    amountEgp: 50,
    policy: DEFAULT_SLA_POLICY_CONFIG,
    callerIsOwner: false,
    reason: "Technician arrived 45 minutes late without excuse",
  });
  assert.equal(okStd.ok, true);
  assert.equal(okStd.computedPenaltyEgp, 50);

  // Multiplied penalty strictly requires OWNER
  const blockedMult = validateSlaDecision({
    decisionType: "PENALTY_MULTIPLIED",
    multiplier: 2,
    policy: DEFAULT_SLA_POLICY_CONFIG,
    callerIsOwner: false,
    reason: "Repeated SLA breach on highway",
  });
  assert.equal(blockedMult.ok, false);
  assert.equal(blockedMult.requiresOwnerApproval, true);

  const okMult = validateSlaDecision({
    decisionType: "PENALTY_MULTIPLIED",
    multiplier: 2,
    policy: DEFAULT_SLA_POLICY_CONFIG,
    callerIsOwner: true,
    reason: "Third late breach approved by owner",
  });
  assert.equal(okMult.ok, true);
  assert.equal(okMult.computedPenaltyEgp, 100);

  // High-value customer compensation requires OWNER
  const blockedComp = validateSlaDecision({
    decisionType: "CUSTOMER_COMPENSATION_ISSUED",
    amountEgp: 250,
    policy: DEFAULT_SLA_POLICY_CONFIG,
    callerIsOwner: false,
    reason: "Goodwill credit for extended delay",
  });
  assert.equal(blockedComp.ok, false);
  assert.equal(blockedComp.requiresOwnerApproval, true);

  // Missing reason rejected
  assert.equal(
    validateSlaDecision({ decisionType: "EXCUSE_APPROVED", reason: "ok" }).ok,
    false
  );
});

test("WhatsApp-only OTP rejects SMS/Email channels, hashes codes with scrypt, and enforces cooldown", () => {
  assert.equal(validateWhatsAppOtpChannel("WHATSAPP").ok, true);
  assert.equal(validateWhatsAppOtpChannel("SMS").ok, false);
  assert.equal(validateWhatsAppOtpChannel("EMAIL").ok, false);

  const code = generateSixDigitOtp();
  assert.match(code, /^[0-9]{6}$/);
  const { salt, hash } = hashOtpCode(code);
  assert.notEqual(hash, code);
  assert.equal(verifyOtpTimingSafe(code, salt, hash), true);
  assert.equal(verifyOtpTimingSafe("000000" === code ? "111111" : "000000", salt, hash), false);

  const now = 1_700_000_000_000;
  assert.equal(checkWhatsAppOtpRateLimit({ lastSentAtMs: now - 30_000, cooldownSec: 60, nowMs: now }).ok, false);
  assert.equal(checkWhatsAppOtpRateLimit({ lastSentAtMs: now - 65_000, cooldownSec: 60, nowMs: now }).ok, true);
});

test("Customer +5 minute grace extension shifts arrival deadline deterministically and blocks cancel during extension", () => {
  const base = 1_700_000_000_000;
  const sla = computeArrivalDeadline({ assignedAtMs: base, etaMinutes: 15, gracePeriodMinutes: 0 });
  // After initial 15 minutes expire, customer grants +5 minutes
  const extendedDeadlineMs = sla.arrivalDeadlineMs + 5 * 60_000;
  const extendedTicket = {
    status: "ACCEPTED",
    sla: {
      ...sla,
      arrivalDeadlineMs: extendedDeadlineMs,
      estimatedArrivalAtMs: extendedDeadlineMs,
      customerExtensionCount: 1,
      activeExtension: true,
      extendedUntilMs: extendedDeadlineMs,
      arrivalVerified: false,
    },
  };
  const duringExtension = evaluateCustomerDelayState({
    ticket: extendedTicket,
    nowMs: base + 18 * 60_000,
  });
  assert.equal(duringExtension.cancelEligible, false);
  assert.equal(duringExtension.cancelBlockReason, "ADMIN_EXTENSION_ACTIVE");

  const afterExtension = evaluateCustomerDelayState({
    ticket: { ...extendedTicket, sla: { ...extendedTicket.sla, activeExtension: false } },
    nowMs: base + 21 * 60_000,
  });
  assert.equal(afterExtension.cancelEligible, true);
});

