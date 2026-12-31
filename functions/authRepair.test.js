/**
 * Automated Unit Tests for Complete Authentication System Repair (Phase 3).
 * Covers:
 * - Independent WhatsApp phone normalization (Egypt + supported country codes)
 * - OTP rate limiting (cooldown + hourly cap)
 * - Duplicate prevention & account takeover protection (REGISTER vs SIGN_IN)
 * - Role isolation (prevents self-registering privileged staff/admin roles)
 * - Password policy enforcement
 * - CI policy check confirming Email/Password authorized while anonymous auth stays blocked
 */

const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const {
  SUPPORTED_COUNTRY_CODES,
  normalizeInternationalPhone,
  phoneIdentityDocId,
  phoneRateLimitDocId,
  checkAuthOtpRateLimit,
  validateRegistrationIntent,
  resolveWhatsAppAccountAction,
  validatePasswordPolicy,
} = require("./authEngine");

const ROOT = path.resolve(__dirname, "..");

test("International & Egyptian phone normalization supports all configured country codes", () => {
  assert.ok(SUPPORTED_COUNTRY_CODES.length >= 6);
  assert.equal(normalizeInternationalPhone("01012345678", "+20"), "+201012345678");
  assert.equal(normalizeInternationalPhone("1012345678", "+20"), "+201012345678");
  assert.equal(normalizeInternationalPhone("٠١٠١٢٣٤٥٦٧٨", "+20"), "+201012345678");
  assert.equal(normalizeInternationalPhone("01912345678", "+20"), null); // invalid EG prefix
  assert.equal(normalizeInternationalPhone("0501234567", "+966"), "+966501234567");
  assert.equal(normalizeInternationalPhone("0501234567", "+971"), "+971501234567");
  assert.equal(normalizeInternationalPhone("91234567", "+965"), "+96591234567");
  assert.equal(normalizeInternationalPhone("55123456", "+974"), "+97455123456");
  assert.equal(normalizeInternationalPhone("0791234567", "+962"), "+962791234567");
  assert.equal(normalizeInternationalPhone("12345", "+999"), null); // unsupported country code
});

test("Phone doc ID matches platformControl convention and rate-limit key hashes raw phone", () => {
  assert.equal(phoneIdentityDocId("+201012345678"), "p201012345678");
  const key = phoneRateLimitDocId("+201012345678");
  assert.match(key, /^wa_[0-9a-f]{32}$/);
  assert.equal(key.includes("201012345678"), false);
  assert.equal(key, phoneRateLimitDocId("+201012345678"));
});

test("OTP rate limiter enforces both 60s cooldown and 5/hour cap", () => {
  const t0 = 1_700_000_000_000;
  const first = checkAuthOtpRateLimit({ nowMs: t0 });
  assert.equal(first.ok, true);
  assert.equal(first.nextHourlyCount, 1);

  const tooSoon = checkAuthOtpRateLimit({
    lastSentAtMs: t0,
    hourlyCount: 1,
    hourlyWindowStartMs: t0,
    nowMs: t0 + 25_000,
  });
  assert.equal(tooSoon.ok, false);
  assert.equal(tooSoon.reason, "COOLDOWN");
  assert.equal(tooSoon.retryAfterSec, 35);

  const hourlyHit = checkAuthOtpRateLimit({
    lastSentAtMs: t0 + 300_000,
    hourlyCount: 5,
    hourlyWindowStartMs: t0,
    nowMs: t0 + 400_000,
  });
  assert.equal(hourlyHit.ok, false);
  assert.equal(hourlyHit.reason, "HOURLY_LIMIT");

  // Window resets after 1 hour
  const afterWindow = checkAuthOtpRateLimit({
    lastSentAtMs: t0 + 300_000,
    hourlyCount: 5,
    hourlyWindowStartMs: t0,
    nowMs: t0 + 3_700_000,
  });
  assert.equal(afterWindow.ok, true);
  assert.equal(afterWindow.nextHourlyCount, 1);
});

test("Registration intent enforces full name and blocks self-assigning ADMIN/OWNER roles", () => {
  assert.equal(validateRegistrationIntent({ mode: "REGISTER", fullName: "A" }).ok, false);
  const cust = validateRegistrationIntent({ mode: "REGISTER", fullName: "Mohamed Fares", requestedRole: "CUSTOMER" });
  assert.equal(cust.ok, true);
  assert.equal(cust.accountRole, "CUSTOMER");

  const tech = validateRegistrationIntent({ mode: "REGISTER", fullName: "Ahmed Tech", requestedRole: "TECHNICIAN" });
  assert.equal(tech.accountRole, "TECHNICIAN");

  const merch = validateRegistrationIntent({ mode: "REGISTER", fullName: "Tarek Store", requestedRole: "MERCHANT" });
  assert.equal(merch.accountRole, "MERCHANT");

  // Privileged escalation attempt MUST downgrade safely to CUSTOMER
  const attack = validateRegistrationIntent({ mode: "REGISTER", fullName: "Bad Actor", requestedRole: "OWNER" });
  assert.equal(attack.ok, true);
  assert.equal(attack.accountRole, "CUSTOMER");

  // Sign-in does not require full name
  assert.equal(validateRegistrationIntent({ mode: "SIGN_IN", fullName: "" }).ok, true);
});

test("Duplicate prevention and takeover protection never merge accounts silently", () => {
  assert.deepEqual(
    resolveWhatsAppAccountAction({ mode: "REGISTER", phoneIdentityExists: false, authUserExists: false }),
    { ok: true, action: "CREATE_NEW_ACCOUNT" }
  );
  assert.equal(
    resolveWhatsAppAccountAction({ mode: "REGISTER", phoneIdentityExists: true, authUserExists: true }).reason,
    "PHONE_ALREADY_REGISTERED"
  );
  assert.equal(
    resolveWhatsAppAccountAction({ mode: "REGISTER", phoneIdentityExists: false, authUserExists: true }).reason,
    "PHONE_ALREADY_IN_USE_CONFLICT"
  );
  assert.deepEqual(
    resolveWhatsAppAccountAction({ mode: "SIGN_IN", phoneIdentityExists: true, authUserExists: true }),
    { ok: true, action: "SIGN_IN_EXISTING" }
  );
  assert.equal(
    resolveWhatsAppAccountAction({ mode: "SIGN_IN", phoneIdentityExists: false, authUserExists: false }).reason,
    "ACCOUNT_NOT_FOUND"
  );
});

test("Password policy enforces length, uppercase, lowercase, and digit", () => {
  assert.equal(validatePasswordPolicy("short1A").ok, false);
  assert.equal(validatePasswordPolicy("alllowercase1").ok, false);
  assert.equal(validatePasswordPolicy("ALLUPPERCASE1").ok, false);
  assert.equal(validatePasswordPolicy("NoDigitsHere").ok, false);
  assert.equal(validatePasswordPolicy("Nagda2027!").ok, true);
});

test("CI policy permits owner-authorized email/password while still blocking signInAnonymously and secrets", () => {
  const ci = fs.readFileSync(path.join(ROOT, ".github/workflows/ci.yml"), "utf8");
  assert.equal(ci.includes("signInAnonymously"), true, "signInAnonymously must remain blocked in CI");
  assert.equal(ci.includes("BEGIN PRIVATE KEY"), true, "private key scan must remain blocked in CI");
  assert.equal(
    /grep -rnIE '[^']*signInWithEmailAndPassword/.test(ci),
    false,
    "signInWithEmailAndPassword should be permitted per explicit OWNER authorization"
  );
});

test("AuthOtpScreen no longer contains the incorrect Google/Apple prerequisite message", () => {
  const screen = fs.readFileSync(
    path.join(ROOT, "app/src/main/java/com/example/auth/AuthOtpScreen.kt"),
    "utf8"
  );
  assert.equal(screen.includes("يجب تسجيل الدخول أولاً عبر Google أو Apple"), false);
  assert.equal(screen.includes("You must sign in with Google or Apple before verification"), false);
  assert.equal(screen.includes("requestWhatsAppAuthOtp"), true);
  assert.equal(screen.includes("verifyWhatsAppAuthOtp"), true);
  assert.equal(screen.includes("signInWithWhatsAppCustomToken"), true);
  assert.equal(screen.includes("registerWithEmailPassword"), true);
  assert.equal(screen.includes("signInWithEmailPassword"), true);
  assert.equal(screen.includes("SocialAuthProvider.GOOGLE"), true);
  assert.equal(screen.includes("SocialAuthProvider.APPLE"), true);
});
