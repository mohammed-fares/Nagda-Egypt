/**
 * Pure, zero-dependency authentication validation & policy engine for Nagda Egypt.
 * Supports independent WhatsApp-OTP registration/sign-in with Firebase Custom Tokens,
 * strict rate limiting, replay prevention, and duplicate/account-takeover protection.
 */

const crypto = require("crypto");
const { normalizeEgyptianPhone } = require("./platformEngine");

const SUPPORTED_COUNTRY_CODES = Object.freeze([
  { dialCode: "+20", iso: "EG", labelAr: "مصر", labelEn: "Egypt", minDigits: 10, maxDigits: 11 },
  { dialCode: "+966", iso: "SA", labelAr: "السعودية", labelEn: "Saudi Arabia", minDigits: 9, maxDigits: 10 },
  { dialCode: "+971", iso: "AE", labelAr: "الإمارات", labelEn: "UAE", minDigits: 9, maxDigits: 10 },
  { dialCode: "+965", iso: "KW", labelAr: "الكويت", labelEn: "Kuwait", minDigits: 8, maxDigits: 8 },
  { dialCode: "+974", iso: "QA", labelAr: "قطر", labelEn: "Qatar", minDigits: 8, maxDigits: 8 },
  { dialCode: "+962", iso: "JO", labelAr: "الأردن", labelEn: "Jordan", minDigits: 9, maxDigits: 10 },
]);

const ALLOWED_SELF_REGISTER_ROLES = new Set(["CUSTOMER", "TECHNICIAN", "MERCHANT"]);
const ALLOWED_AUTH_MODES = new Set(["REGISTER", "SIGN_IN"]);

function normalizeDigitsOnly(raw) {
  const arabicIndic = "٠١٢٣٤٥٦٧٨٩";
  const easternArabic = "۰۱۲۳۴۵۶۷۸۹";
  return String(raw ?? "")
    .split("")
    .map((ch) => {
      const a = arabicIndic.indexOf(ch);
      if (a >= 0) return String(a);
      const e = easternArabic.indexOf(ch);
      if (e >= 0) return String(e);
      return ch;
    })
    .join("");
}

/**
 * Normalize Egyptian and supported international mobile numbers to strict E.164.
 * Returns null if invalid or unsupported.
 */
function normalizeInternationalPhone(rawPhone, countryCode = "+20") {
  const cleanedCode = String(countryCode || "+20").trim();
  const normalizedCode = cleanedCode.startsWith("+") ? cleanedCode : `+${cleanedCode.replace(/\D/g, "")}`;
  const spec = SUPPORTED_COUNTRY_CODES.find((c) => c.dialCode === normalizedCode);
  if (!spec) return null;

  const digitsRaw = normalizeDigitsOnly(rawPhone).replace(/[\s\-().]/g, "");
  if (!digitsRaw) return null;

  if (spec.dialCode === "+20") {
    const withPrefix = digitsRaw.startsWith("+") || digitsRaw.startsWith("00")
      ? digitsRaw
      : `${spec.dialCode}${digitsRaw}`;
    return normalizeEgyptianPhone(withPrefix) || normalizeEgyptianPhone(digitsRaw);
  }

  let local = digitsRaw;
  if (local.startsWith("00")) local = `+${local.slice(2)}`;
  if (local.startsWith(spec.dialCode)) {
    local = local.slice(spec.dialCode.length);
  }
  local = local.replace(/^0+/, "").replace(/\D/g, "");
  if (local.length < spec.minDigits || local.length > spec.maxDigits) return null;

  const e164 = `${spec.dialCode}${local}`;
  return /^\+\d{9,15}$/.test(e164) ? e164 : null;
}

/**
 * Canonical Firestore document ID for phone_identities (matches platformControl.js).
 */
function phoneIdentityDocId(e164) {
  return String(e164 || "").replace(/\+/g, "p");
}

/**
 * Deterministic hashed challenge/rate-limit key so raw phone numbers never appear in doc IDs.
 */
function phoneRateLimitDocId(e164) {
  return `wa_${crypto.createHash("sha256").update(String(e164 || "")).digest("hex").slice(0, 32)}`;
}

/**
 * Enforce both short resend cooldown and hourly maximum OTP requests.
 */
function checkAuthOtpRateLimit({
  lastSentAtMs = 0,
  cooldownSec = 60,
  hourlyCount = 0,
  hourlyWindowStartMs = 0,
  maxPerHour = 5,
  nowMs = Date.now(),
}) {
  const safeLast = Number(lastSentAtMs || 0);
  const safeCooldown = Math.max(10, Number(cooldownSec || 60));
  const elapsedSec = safeLast > 0 ? Math.floor((nowMs - safeLast) / 1000) : safeCooldown + 1;
  if (elapsedSec < safeCooldown) {
    return {
      ok: false,
      reason: "COOLDOWN",
      retryAfterSec: safeCooldown - elapsedSec,
      nextHourlyCount: Number(hourlyCount || 0),
      nextWindowStartMs: Number(hourlyWindowStartMs || nowMs),
    };
  }

  const ONE_HOUR_MS = 60 * 60 * 1000;
  const windowActive = hourlyWindowStartMs > 0 && nowMs - hourlyWindowStartMs < ONE_HOUR_MS;
  const currentCount = windowActive ? Number(hourlyCount || 0) : 0;
  const safeMax = Math.max(1, Number(maxPerHour || 5));

  if (currentCount >= safeMax) {
    const retryAfterSec = Math.max(1, Math.ceil((hourlyWindowStartMs + ONE_HOUR_MS - nowMs) / 1000));
    return {
      ok: false,
      reason: "HOURLY_LIMIT",
      retryAfterSec,
      nextHourlyCount: currentCount,
      nextWindowStartMs: hourlyWindowStartMs,
    };
  }

  return {
    ok: true,
    reason: "OK",
    retryAfterSec: 0,
    nextHourlyCount: currentCount + 1,
    nextWindowStartMs: windowActive ? hourlyWindowStartMs : nowMs,
  };
}

function validateRegistrationIntent({ mode = "REGISTER", fullName = "", requestedRole = "CUSTOMER" }) {
  const safeMode = String(mode || "REGISTER").toUpperCase();
  if (!ALLOWED_AUTH_MODES.has(safeMode)) {
    return { ok: false, error: "Invalid auth mode. Expected REGISTER or SIGN_IN." };
  }
  const cleanName = String(fullName || "").trim().replace(/\s+/g, " ");
  if (safeMode === "REGISTER" && cleanName.length < 2) {
    return { ok: false, error: "Full name (at least 2 characters) is required for registration." };
  }
  const rawRole = String(requestedRole || "CUSTOMER").toUpperCase();
  const safeRole = ALLOWED_SELF_REGISTER_ROLES.has(rawRole) ? rawRole : "CUSTOMER";
  return {
    ok: true,
    mode: safeMode,
    fullName: cleanName.slice(0, 80),
    accountRole: safeRole,
  };
}

/**
 * Deterministic account resolution policy preventing duplicates & account takeover.
 * Never merges accounts silently.
 */
function resolveWhatsAppAccountAction({ mode, phoneIdentityExists, authUserExists }) {
  const safeMode = String(mode || "").toUpperCase();
  if (safeMode === "REGISTER") {
    if (phoneIdentityExists) {
      return { ok: false, code: "already-exists", reason: "PHONE_ALREADY_REGISTERED" };
    }
    if (authUserExists) {
      // Never hijack or silently merge an unlinked Auth account
      return { ok: false, code: "already-exists", reason: "PHONE_ALREADY_IN_USE_CONFLICT" };
    }
    return { ok: true, action: "CREATE_NEW_ACCOUNT" };
  }

  if (safeMode === "SIGN_IN") {
    if (!phoneIdentityExists) {
      return { ok: false, code: "not-found", reason: "ACCOUNT_NOT_FOUND" };
    }
    return { ok: true, action: "SIGN_IN_EXISTING" };
  }

  return { ok: false, code: "invalid-argument", reason: "INVALID_MODE" };
}

function validatePasswordPolicy(password) {
  const p = String(password || "");
  if (p.length < 8) return { ok: false, reason: "MIN_LENGTH" };
  if (p.length > 128) return { ok: false, reason: "MAX_LENGTH" };
  if (!/[A-Z]/.test(p)) return { ok: false, reason: "MISSING_UPPERCASE" };
  if (!/[a-z]/.test(p)) return { ok: false, reason: "MISSING_LOWERCASE" };
  if (!/[0-9]/.test(p)) return { ok: false, reason: "MISSING_DIGIT" };
  return { ok: true, reason: "OK" };
}

module.exports = {
  SUPPORTED_COUNTRY_CODES,
  ALLOWED_SELF_REGISTER_ROLES,
  ALLOWED_AUTH_MODES,
  normalizeDigitsOnly,
  normalizeInternationalPhone,
  phoneIdentityDocId,
  phoneRateLimitDocId,
  checkAuthOtpRateLimit,
  validateRegistrationIntent,
  resolveWhatsAppAccountAction,
  validatePasswordPolicy,
};
