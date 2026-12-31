const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  filterChatAntiFraud,
  redactTicketForTechnician,
  generateFourDigitOtp,
  isValidOtp,
  canAssignTechnicianToTicket,
  shouldLockOtpAttempts,
  computeServerInvoice,
  resolveServerPaymentAmount,
} = require("./sosEngine");

test("Anti-fraud chat filter masks Egyptian phone numbers and external links", () => {
  const r1 = filterChatAntiFraud("كلمني واتساب على 01012345678 أو https://wa.me/201012345678");
  assert.equal(r1.flagged, true);
  assert.ok(!r1.sanitized.includes("01012345678"));
  assert.ok(!r1.sanitized.includes("wa.me"));

  const r2 = filterChatAntiFraud("أنا أمام محطة البنزين في مدينة نصر");
  assert.equal(r2.flagged, false);
  assert.equal(r2.sanitized, "أنا أمام محطة البنزين في مدينة نصر");
});

test("Pre-assignment ticket view redacts customer phone and exact GPS coordinates", () => {
  const rawTicket = {
    ticketId: "t_101",
    status: "SEARCHING",
    customer: { uid: "cust1", name: "كريم", phone: "01099887766" },
    vehicle: { brandModel: "Hyundai Elantra", plateNumber: "س ص ع 123" },
    location: { address: "مدينة نصر", lat: 30.056, lng: 31.33 },
    finance: { depositAmount: 150, depositStatus: "LOCKED" },
    assignedTechUid: null,
  };

  const unassignedView = redactTicketForTechnician(rawTicket, "tech_A");
  assert.equal(unassignedView.customer.phone, null);
  assert.equal(unassignedView.location.lat, null);
  assert.equal(unassignedView.location.lng, null);
  assert.equal(unassignedView.location.address, "مدينة نصر");

  const assignedTicket = { ...rawTicket, status: "ASSIGNED", assignedTechUid: "tech_A" };
  const assignedView = redactTicketForTechnician(assignedTicket, "tech_A");
  assert.equal(assignedView.customer.phone, "01099887766");
  assert.equal(assignedView.location.lat, 30.056);
  assert.equal(assignedView.location.lng, 31.33);
});

test("Double-assignment guard blocks second technician from claiming assigned ticket", () => {
  const openTicket = { status: "SEARCHING", assignedTechUid: null };
  assert.deepEqual(canAssignTechnicianToTicket(openTicket, "tech_1", false), {
    ok: true,
    reason: "OK",
  });

  const alreadyAssigned = { status: "ASSIGNED", assignedTechUid: "tech_1" };
  assert.deepEqual(canAssignTechnicianToTicket(alreadyAssigned, "tech_2", false), {
    ok: false,
    reason: "TICKET_NOT_OPEN",
  });

  const searchWithTech = { status: "SEARCHING", assignedTechUid: "tech_1" };
  assert.deepEqual(canAssignTechnicianToTicket(searchWithTech, "tech_2", false), {
    ok: false,
    reason: "ALREADY_ASSIGNED",
  });

  // Ops may override for emergency reassignment
  assert.deepEqual(canAssignTechnicianToTicket(alreadyAssigned, "tech_2", true), {
    ok: true,
    reason: "OK",
  });
});

test("Server OTP generator produces valid 4-digit numeric codes only", () => {
  for (let i = 0; i < 20; i++) {
    const otp = generateFourDigitOtp();
    assert.equal(isValidOtp(otp), true);
  }
  assert.equal(isValidOtp("123"), false);
  assert.equal(isValidOtp("abcd"), false);
  assert.equal(isValidOtp("12345"), false);
});

test("OTP brute-force lockout triggers at 5 failed attempts", () => {
  assert.equal(shouldLockOtpAttempts(0), false);
  assert.equal(shouldLockOtpAttempts(4), false);
  assert.equal(shouldLockOtpAttempts(5), true);
  assert.equal(shouldLockOtpAttempts(6), true);
});

test("Server invoice computation uses locked VAT rate and rejects invalid amounts", () => {
  const defaultVat = computeServerInvoice({
    repairAmountEgp: 500,
    partsAmountEgp: 350,
    depositAmountEgp: 150,
    vatPct: 14,
  });
  assert.equal(defaultVat.ok, true);
  assert.equal(defaultVat.subtotalEgp, 1000);
  assert.equal(defaultVat.vatPct, 14);
  assert.equal(defaultVat.vatEgp, 140);
  assert.equal(defaultVat.totalEgp, 1140);

  const customVat = computeServerInvoice({
    repairAmountEgp: 800,
    partsAmountEgp: 200,
    depositAmountEgp: 0,
    vatPct: 10,
  });
  assert.equal(customVat.ok, true);
  assert.equal(customVat.vatPct, 10);
  assert.equal(customVat.vatEgp, 100);
  assert.equal(customVat.totalEgp, 1100);

  assert.equal(
    computeServerInvoice({ repairAmountEgp: -10, partsAmountEgp: 0, depositAmountEgp: 150 }).ok,
    false
  );
  assert.equal(
    computeServerInvoice({ repairAmountEgp: 100.5, partsAmountEgp: 0, depositAmountEgp: 150 }).ok,
    false
  );
});

test("Server payment amount resolver prefers invoice, falls back to deposit, and denies non-owners", () => {
  const ticket = {
    ownerUid: "cust_1",
    finance: { depositAmount: 150 },
    pricingSnapshot: { baseDispatchFeeEgp: 150 },
  };
  const invoice = { invoiceId: "inv_t1", totalEgp: 1140 };

  assert.deepEqual(
    resolveServerPaymentAmount({ ticket, invoice, callerUid: "cust_1", callerIsOps: false }),
    { ok: true, amountEgp: 1140, source: "SERVER_INVOICE", invoiceId: "inv_t1" }
  );
  assert.deepEqual(
    resolveServerPaymentAmount({ ticket, invoice: null, callerUid: "cust_1", callerIsOps: false }),
    { ok: true, amountEgp: 150, source: "SERVER_DEPOSIT", invoiceId: null }
  );
  assert.deepEqual(
    resolveServerPaymentAmount({ ticket, invoice, callerUid: "cust_other", callerIsOps: false }),
    { ok: false, reason: "NOT_TICKET_OWNER" }
  );
  assert.deepEqual(
    resolveServerPaymentAmount({
      ticket: { ownerUid: "cust_1", finance: { depositAmount: 0 } },
      invoice: null,
      callerUid: "cust_1",
      callerIsOps: false,
    }),
    { ok: false, reason: "NO_BILLABLE_AMOUNT" }
  );
});

