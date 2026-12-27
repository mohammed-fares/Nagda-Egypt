const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  filterChatAntiFraud,
  redactTicketForTechnician,
  generateFourDigitOtp,
  isValidOtp,
  canAssignTechnicianToTicket,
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
