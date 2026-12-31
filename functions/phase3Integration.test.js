/**
 * Phase 3 Integration Unit & Parity Tests for Nagda Egypt.
 * Validates:
 * 1) Meta WhatsApp Business Cloud API adapter (fail-closed, template payload, retry/outage handling, zero secret/OTP leaks).
 * 2) Paymob Sandbox/Production adapter (HMAC-SHA512 timing-safe verification, classification, idempotent transitions).
 * 3) Source-of-truth parity across Admin Dashboard (19 modules) and RBAC (16 roles).
 */

const test = require("node:test");
const assert = require("node:assert/strict");
const crypto = require("node:crypto");
const fs = require("node:fs");
const path = require("node:path");

const {
  readWhatsAppConfig,
  buildWhatsAppOtpPayload,
  sendWhatsAppOtpTemplate,
} = require("./whatsappClient");
const {
  PAYMOB_HMAC_FIELDS,
  readPaymobConfig,
  buildPaymobHmacString,
  verifyPaymobHmac,
  classifyPaymobTransaction,
  canApplyPaymobStatusTransition,
} = require("./paymobClient");

const ROOT = path.resolve(__dirname, "..");

function signPaymobTx(txObj, secret) {
  const canonical = buildPaymobHmacString(txObj);
  return crypto.createHmac("sha512", secret).update(canonical).digest("hex");
}

function makeSamplePaymobTx(overrides = {}) {
  return {
    amount_cents: 15000,
    created_at: "2026-12-31T10:00:00.000000",
    currency: "EGP",
    error_occured: false,
    has_parent_transaction: false,
    id: 987654321,
    integration_id: 123456,
    is_3d_secure: true,
    is_auth: false,
    is_capture: false,
    is_refunded: false,
    is_standalone_payment: true,
    is_voided: false,
    order: { id: 555666, merchant_order_id: "pay_order_1" },
    owner: 42,
    pending: false,
    source_data: { pan: "2346", sub_type: "MasterCard", type: "card" },
    success: true,
    ...overrides,
  };
}

// ---------------------------------------------------------------------------
// 1. Meta WhatsApp Business Cloud API Adapter
// ---------------------------------------------------------------------------

test("WhatsApp adapter fails closed when secrets are missing", async () => {
  const cfg = readWhatsAppConfig({});
  assert.equal(cfg.configured, false);
  const res = await sendWhatsAppOtpTemplate({
    recipientE164: "+201001234567",
    otpCode: "123456",
    env: {},
  });
  assert.equal(res.ok, false);
  assert.equal(res.status, "WHATSAPP_BUSINESS_API_NOT_CONFIGURED");
  assert.equal(res.retryable, false);
  assert.equal(res.fallbackAllowed, false);
});

test("WhatsApp payload follows official authentication template schema", () => {
  const payload = buildWhatsAppOtpPayload({
    recipientE164: "+201001234567",
    otpCode: "482910",
    templateName: "nagda_otp_auth",
    templateLang: "ar",
  });
  assert.equal(payload.messaging_product, "whatsapp");
  assert.equal(payload.to, "201001234567");
  assert.equal(payload.type, "template");
  assert.equal(payload.template.name, "nagda_otp_auth");
  assert.equal(payload.template.language.code, "ar");
  assert.equal(payload.template.components[0].parameters[0].text, "482910");
  assert.equal(payload.template.components[1].sub_type, "url");
});

test("WhatsApp adapter sends template and does not leak token or OTP code", async () => {
  const env = {
    WHATSAPP_BUSINESS_TOKEN: "super-secret-token-xyz",
    WHATSAPP_PHONE_NUMBER_ID: "100200300400",
    WHATSAPP_OTP_TEMPLATE_NAME: "nagda_otp_auth",
    WHATSAPP_OTP_TEMPLATE_LANG: "ar",
  };
  let seenUrl = "";
  let seenAuth = "";
  const res = await sendWhatsAppOtpTemplate({
    recipientE164: "+201001234567",
    otpCode: "778899",
    env,
    fetchFn: async (url, init) => {
      seenUrl = url;
      seenAuth = init.headers.Authorization;
      return {
        ok: true,
        status: 200,
        json: async () => ({ messages: [{ id: "wamid.test123" }] }),
      };
    },
  });
  assert.match(seenUrl, /^https:\/\/graph\.facebook\.com\/v21\.0\/100200300400\/messages$/);
  assert.equal(seenAuth, "Bearer super-secret-token-xyz");
  assert.equal(res.ok, true);
  assert.equal(res.status, "WHATSAPP_OTP_SENT");
  assert.equal(res.providerMessageId, "wamid.test123");
  assert.equal(res.fallbackAllowed, false);
  const serialized = JSON.stringify(res);
  assert.equal(serialized.includes("super-secret-token-xyz"), false);
  assert.equal(serialized.includes("778899"), false);
});

test("WhatsApp adapter classifies 429/500 retryable, 400 non-retryable, and timeout retryable", async () => {
  const env = {
    WHATSAPP_BUSINESS_TOKEN: "tok",
    WHATSAPP_PHONE_NUMBER_ID: "999",
  };
  const r429 = await sendWhatsAppOtpTemplate({
    recipientE164: "+201001234567",
    otpCode: "112233",
    env,
    fetchFn: async () => ({ ok: false, status: 429 }),
  });
  assert.equal(r429.ok, false);
  assert.equal(r429.retryable, true);
  assert.equal(r429.status, "WHATSAPP_PROVIDER_TEMPORARY_ERROR");
  assert.equal(r429.fallbackAllowed, false);

  const r500 = await sendWhatsAppOtpTemplate({
    recipientE164: "+201001234567",
    otpCode: "112233",
    env,
    fetchFn: async () => ({ ok: false, status: 503 }),
  });
  assert.equal(r500.retryable, true);

  const r400 = await sendWhatsAppOtpTemplate({
    recipientE164: "+201001234567",
    otpCode: "112233",
    env,
    fetchFn: async () => ({ ok: false, status: 400 }),
  });
  assert.equal(r400.ok, false);
  assert.equal(r400.retryable, false);
  assert.equal(r400.status, "WHATSAPP_PROVIDER_REJECTED");
  assert.equal(r400.fallbackAllowed, false);

  const rTimeout = await sendWhatsAppOtpTemplate({
    recipientE164: "+201001234567",
    otpCode: "112233",
    env,
    fetchFn: async () => {
      const err = new Error("Aborted");
      err.name = "AbortError";
      throw err;
    },
  });
  assert.equal(rTimeout.ok, false);
  assert.equal(rTimeout.retryable, true);
  assert.equal(rTimeout.status, "WHATSAPP_PROVIDER_TIMEOUT");
  assert.equal(rTimeout.fallbackAllowed, false);
});

// ---------------------------------------------------------------------------
// 2. Paymob Sandbox/Production Adapter
// ---------------------------------------------------------------------------

test("Paymob config defaults to sandbox and fails closed when secrets missing", () => {
  const cfg = readPaymobConfig({});
  assert.equal(cfg.configured, false);
  assert.equal(cfg.mode, "sandbox");
  const prodCfg = readPaymobConfig({
    PAYMOB_ENV: "production",
    PAYMOB_API_KEY: "k",
    PAYMOB_HMAC_SECRET: "s",
    PAYMOB_INTEGRATION_ID: "123",
  });
  assert.equal(prodCfg.configured, true);
  assert.equal(prodCfg.mode, "production");
});

test("Paymob HMAC-SHA512 verification accepts valid canonical signature and rejects tampering", () => {
  assert.equal(PAYMOB_HMAC_FIELDS.length, 20);
  const secret = "test_paymob_hmac_secret_value";
  const tx = makeSamplePaymobTx();
  const validHmac = signPaymobTx(tx, secret);

  assert.equal(verifyPaymobHmac({ txObj: tx, receivedHmac: validHmac, hmacSecret: secret }), true);

  // Tampered amount must fail HMAC
  const tamperedAmount = { ...tx, amount_cents: 100 };
  assert.equal(verifyPaymobHmac({ txObj: tamperedAmount, receivedHmac: validHmac, hmacSecret: secret }), false);

  // Wrong signature / missing secret must fail closed
  assert.equal(verifyPaymobHmac({ txObj: tx, receivedHmac: "deadbeef", hmacSecret: secret }), false);
  assert.equal(verifyPaymobHmac({ txObj: tx, receivedHmac: validHmac, hmacSecret: "" }), false);
});

test("Paymob transaction classification covers all lifecycle states", () => {
  assert.equal(classifyPaymobTransaction(makeSamplePaymobTx({ success: true, is_auth: true, is_capture: false })).status, "AUTHORIZED");
  assert.equal(classifyPaymobTransaction(makeSamplePaymobTx({ success: true })).status, "CAPTURED");
  assert.equal(classifyPaymobTransaction(makeSamplePaymobTx({ success: true })).amountEgp, 150);
  assert.equal(classifyPaymobTransaction(makeSamplePaymobTx({ success: false })).status, "FAILED");
  assert.equal(classifyPaymobTransaction(makeSamplePaymobTx({ is_voided: true })).status, "VOIDED");
  assert.equal(classifyPaymobTransaction(makeSamplePaymobTx({ is_refunded: true })).status, "REFUNDED");
  assert.equal(classifyPaymobTransaction(makeSamplePaymobTx({ pending: true })).status, "PENDING_PROVIDER");
});

test("Paymob idempotency transition guard allows forward steps and blocks terminal reversals", () => {
  assert.deepEqual(canApplyPaymobStatusTransition("PENDING_PROVIDER", "AUTHORIZED"), {
    ok: true,
    deduplicated: false,
    nextStatus: "AUTHORIZED",
  });
  assert.deepEqual(canApplyPaymobStatusTransition("AUTHORIZED", "CAPTURED"), {
    ok: true,
    deduplicated: false,
    nextStatus: "CAPTURED",
  });
  assert.deepEqual(canApplyPaymobStatusTransition("CAPTURED", "CAPTURED"), {
    ok: true,
    deduplicated: true,
    nextStatus: "CAPTURED",
  });
  assert.deepEqual(canApplyPaymobStatusTransition("CAPTURED", "REFUNDED"), {
    ok: true,
    deduplicated: false,
    nextStatus: "REFUNDED",
  });
  assert.equal(canApplyPaymobStatusTransition("CAPTURED", "FAILED").ok, false);
  assert.equal(canApplyPaymobStatusTransition("REFUNDED", "CAPTURED").ok, false);
  assert.equal(canApplyPaymobStatusTransition("VOIDED", "CAPTURED").ok, false);
  assert.equal(canApplyPaymobStatusTransition("FAILED", "CAPTURED").ok, false);
});

// ---------------------------------------------------------------------------
// 3. Admin Dashboard (19 Modules) & RBAC (16 Roles) Source Parity
// ---------------------------------------------------------------------------

test("Admin Dashboard exposes exact 19 matching modules across app.js and i18n (ar/en)", () => {
  const appSrc = fs.readFileSync(path.join(ROOT, "web-admin/app.js"), "utf8");
  const i18nSrc = fs.readFileSync(path.join(ROOT, "web-admin/modules/i18n.js"), "utf8");

  const sectionsMatch = appSrc.match(/const SECTIONS = \[([\s\S]*?)\];/);
  assert.ok(sectionsMatch, "SECTIONS array must exist in web-admin/app.js");
  const sections = [...sectionsMatch[1].matchAll(/"([a-z_]+)"/g)].map((m) => m[1]);
  assert.equal(sections.length, 19, `Expected 19 admin modules, found ${sections.length}`);

  const navMatches = [...i18nSrc.matchAll(/nav:\s*\{([\s\S]*?)\}/g)];
  assert.equal(navMatches.length, 2, "Expected both ar and en nav maps in i18n.js");
  const arNavKeys = [...navMatches[0][1].matchAll(/^\s*([a-z_]+):/gm)].map((m) => m[1]);
  const enNavKeys = [...navMatches[1][1].matchAll(/^\s*([a-z_]+):/gm)].map((m) => m[1]);

  assert.deepEqual(arNavKeys.sort(), [...sections].sort(), "AR nav keys must match SECTIONS exactly");
  assert.deepEqual(enNavKeys.sort(), [...sections].sort(), "EN nav keys must match SECTIONS exactly");
});

test("RBAC defines identical 16 roles across firestore.rules, functions/index.js, and catalog.js", () => {
  const rulesSrc = fs.readFileSync(path.join(ROOT, "firestore.rules"), "utf8");
  const fnSrc = fs.readFileSync(path.join(ROOT, "functions/index.js"), "utf8");
  const catalogSrc = fs.readFileSync(path.join(ROOT, "web-admin/modules/catalog.js"), "utf8");

  const rulesMatch = rulesSrc.match(/function isAllowedStaffRole\(r\)\s*\{\s*return r in \[([\s\S]*?)\];/);
  assert.ok(rulesMatch, "isAllowedStaffRole must exist in firestore.rules");
  const rulesRoles = [...rulesMatch[1].matchAll(/'([A-Z_]+)'/g)].map((m) => m[1]).sort();

  const fnMatch = fnSrc.match(/const ALLOWED_ROLES = new Set\(\[([\s\S]*?)\]\);/);
  assert.ok(fnMatch, "ALLOWED_ROLES must exist in functions/index.js");
  const fnRoles = [...fnMatch[1].matchAll(/"([A-Z_]+)"/g)].map((m) => m[1]).sort();

  const catalogMatch = catalogSrc.match(/rbacMatrix:\s*\[([\s\S]*?)\],/);
  assert.ok(catalogMatch, "rbacMatrix must exist in web-admin/modules/catalog.js");
  const catalogRoles = [...catalogMatch[1].matchAll(/role:\s*"([A-Z_]+)"/g)].map((m) => m[1]).sort();

  assert.equal(rulesRoles.length, 16, `Expected 16 RBAC roles, found ${rulesRoles.length}`);
  assert.deepEqual(fnRoles, rulesRoles, "functions/index.js ALLOWED_ROLES must match firestore.rules");
  assert.deepEqual(catalogRoles, rulesRoles, "web-admin/modules/catalog.js rbacMatrix must match firestore.rules");
});
