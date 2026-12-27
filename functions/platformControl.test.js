const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  ACTIVE_SOS_STATUSES,
  TERMINAL_SOS_STATUSES,
  DEFAULT_BUSY_MESSAGE_AR,
  DEFAULT_DISPATCH_CONFIG,
  DEFAULT_PRICING_CONFIG,
  DEFAULT_BRAND_CONFIG,
  buildCorrelationId,
  normalizeEgyptianPhone,
  isActiveSosStatus,
  isTerminalSosStatus,
  isTechnicianFreshlyAvailable,
  calculateServerPrice,
  validateInventoryReservation,
  isSandboxVirtualActor,
} = require("./platformEngine");
const { canAssignTechnicianToTicket } = require("./sosEngine");
const { COMMAND_ROLES } = require("./commandEngine");

test("normalizeEgyptianPhone converts local/intl formats to E.164 and rejects invalid inputs", () => {
  assert.equal(normalizeEgyptianPhone("01012345678"), "+201012345678");
  assert.equal(normalizeEgyptianPhone("011 2345 6789"), "+201123456789");
  assert.equal(normalizeEgyptianPhone("+20 12-3456-7890"), "+201234567890");
  assert.equal(normalizeEgyptianPhone("00201512345678"), "+201512345678");
  assert.equal(normalizeEgyptianPhone("1012345678"), "+201012345678");
  assert.equal(normalizeEgyptianPhone("01912345678"), null); // invalid Egyptian carrier prefix
  assert.equal(normalizeEgyptianPhone("12345"), null);
  assert.equal(normalizeEgyptianPhone(""), null);
});

test("SOS active vs terminal status sets include WAITING and never overlap", () => {
  assert.equal(isActiveSosStatus("WAITING"), true);
  assert.equal(isActiveSosStatus("SEARCHING"), true);
  assert.equal(isTerminalSosStatus("WAITING"), false);
  assert.equal(isTerminalSosStatus("COMPLETED"), true);
  assert.equal(isTerminalSosStatus("CANCELLED"), true);
  assert.equal(isTerminalSosStatus("REJECTED"), true);
  assert.equal(isTerminalSosStatus("EXPIRED"), true);
  for (const s of ACTIVE_SOS_STATUSES) {
    assert.equal(TERMINAL_SOS_STATUSES.has(s), false, `Overlap detected for ${s}`);
  }
});

test("canAssignTechnicianToTicket permits assigning WAITING waitlist tickets", () => {
  const res = canAssignTechnicianToTicket({ status: "WAITING", assignedTechUid: null }, "tech1", false);
  assert.equal(res.ok, true);
  const blocked = canAssignTechnicianToTicket({ status: "WAITING", assignedTechUid: "tech2" }, "tech1", false);
  assert.equal(blocked.ok, false);
  assert.equal(blocked.reason, "ALREADY_ASSIGNED");
});

test("DEFAULT_DISPATCH_CONFIG contains required Arabic and English busy messages", () => {
  assert.equal(DEFAULT_DISPATCH_CONFIG.busyMessageAr, DEFAULT_BUSY_MESSAGE_AR);
  assert.ok(DEFAULT_DISPATCH_CONFIG.busyMessageAr.includes("مشغولون حاليًا"));
  assert.ok(DEFAULT_DISPATCH_CONFIG.busyMessageEn.length > 40);
  assert.ok(DEFAULT_DISPATCH_CONFIG.maxTotalWaitSec >= DEFAULT_DISPATCH_CONFIG.customerWaitTimeoutSec);
});

test("isTechnicianFreshlyAvailable enforces verified, non-suspended, and fresh heartbeat", () => {
  const now = 1_700_000_000_000;
  assert.equal(
    isTechnicianFreshlyAvailable(
      { availabilityState: "AVAILABLE", verified: true, suspended: false, lastHeartbeatMs: now - 30_000 },
      now,
      180_000
    ),
    true
  );
  // Stale heartbeat -> NOT available
  assert.equal(
    isTechnicianFreshlyAvailable(
      { availabilityState: "AVAILABLE", verified: true, suspended: false, lastHeartbeatMs: now - 600_000 },
      now,
      180_000
    ),
    false
  );
  // Unverified -> NOT available
  assert.equal(
    isTechnicianFreshlyAvailable(
      { availabilityState: "AVAILABLE", verified: false, suspended: false, lastHeartbeatMs: now - 10_000 },
      now,
      180_000
    ),
    false
  );
  // Busy or suspended -> NOT available
  assert.equal(
    isTechnicianFreshlyAvailable(
      { availabilityState: "BUSY", verified: true, suspended: false, lastHeartbeatMs: now - 10_000 },
      now,
      180_000
    ),
    false
  );
  assert.equal(
    isTechnicianFreshlyAvailable(
      { availabilityState: "AVAILABLE", verified: true, suspended: true, lastHeartbeatMs: now - 10_000 },
      now,
      180_000
    ),
    false
  );
});

test("calculateServerPrice returns locked immutable snapshot with district multiplier & VAT", () => {
  const snap = calculateServerPrice(DEFAULT_PRICING_CONFIG, {
    district: "الطريق الدائري",
    faultCategory: "ونش",
    distanceKm: 10,
  });
  assert.equal(snap.snapshotLocked, true);
  assert.equal(snap.currency, "EGP");
  assert.equal(snap.baseDispatchFeeEgp, Math.round(450 * 1.25)); // 563
  assert.equal(snap.distanceFeeEgp, 120);
  assert.equal(snap.scooterFeeEgp, 45);
  assert.equal(snap.subtotalEgp, 563 + 120 + 45);
  assert.equal(snap.vatEgp, Math.round(snap.subtotalEgp * 0.14));
  assert.equal(snap.totalEgp, snap.subtotalEgp + snap.vatEgp);
});

test("validateInventoryReservation prevents overselling and invalid quantities", () => {
  const prod = { name: "Battery 70A", priceEgp: 2500, stockQty: 3 };
  const ok = validateInventoryReservation(prod, 2);
  assert.equal(ok.ok, true);
  assert.equal(ok.newStockQty, 1);
  assert.equal(ok.subtotalEgp, 5000);

  const oversell = validateInventoryReservation(prod, 4);
  assert.equal(oversell.ok, false);
  assert.equal(oversell.reason, "INSUFFICIENT_STOCK");

  const badQty = validateInventoryReservation(prod, 0);
  assert.equal(badQty.ok, false);
  assert.equal(badQty.reason, "INVALID_QUANTITY");
});

test("Sandbox isolation, brand asset separation, correlation IDs, and CONTENT_MANAGER role", () => {
  assert.equal(isSandboxVirtualActor({ isVirtual: true }), true);
  assert.equal(isSandboxVirtualActor({ environment: "SANDBOX" }), true);
  assert.equal(isSandboxVirtualActor({ isVirtual: false, environment: "PRODUCTION" }), false);

  assert.ok(DEFAULT_BRAND_CONFIG.rebuildRequiredAssets.some((a) => a.includes("app_launcher_icon")));
  assert.match(buildCorrelationId("sos"), /^sos_\d+_[0-9a-f]{12}$/);
  assert.equal(COMMAND_ROLES.has("CONTENT_MANAGER"), true);
});
