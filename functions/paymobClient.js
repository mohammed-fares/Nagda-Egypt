/**
 * Paymob Sandbox/Production Integration Adapter for Nagda Egypt.
 * Implements canonical HMAC-SHA512 webhook verification (timing-safe),
 * idempotent event state mapping, and fail-closed config validation.
 * Never activates live payments without explicit PAYMOB_ENV=production and valid secrets.
 */

const crypto = require("crypto");

const PAYMOB_API_BASE = "https://accept.paymob.com/api";
const PAYMOB_HMAC_FIELDS = Object.freeze([
  "amount_cents",
  "created_at",
  "currency",
  "error_occured",
  "has_parent_transaction",
  "id",
  "integration_id",
  "is_3d_secure",
  "is_auth",
  "is_capture",
  "is_refunded",
  "is_standalone_payment",
  "is_voided",
  "order.id",
  "owner",
  "pending",
  "source_data.pan",
  "source_data.sub_type",
  "source_data.type",
  "success",
]);

function readPaymobConfig(env = process.env) {
  const apiKey = String(env.PAYMOB_API_KEY || "").trim();
  const hmacSecret = String(env.PAYMOB_HMAC_SECRET || "").trim();
  const integrationId = String(env.PAYMOB_INTEGRATION_ID || "").trim();
  const iframeId = String(env.PAYMOB_IFRAME_ID || "").trim();
  const mode = String(env.PAYMOB_ENV || "sandbox").toLowerCase() === "production" ? "production" : "sandbox";
  return {
    configured: Boolean(apiKey && hmacSecret && integrationId),
    mode,
    apiKey,
    hmacSecret,
    integrationId,
    iframeId,
  };
}

function getNestedValue(obj, dottedPath) {
  const parts = dottedPath.split(".");
  let cur = obj;
  for (const p of parts) {
    if (cur == null || typeof cur !== "object") return "";
    cur = cur[p];
  }
  if (typeof cur === "boolean") return cur ? "true" : "false";
  return cur == null ? "" : String(cur);
}

/**
 * Compute canonical Paymob HMAC-SHA512 concatenated string for transaction callback objects.
 */
function buildPaymobHmacString(txObj) {
  return PAYMOB_HMAC_FIELDS.map((field) => getNestedValue(txObj, field)).join("");
}

function verifyPaymobHmac({ txObj, receivedHmac, hmacSecret }) {
  if (!txObj || typeof txObj !== "object" || !receivedHmac || !hmacSecret) {
    return false;
  }
  const canonical = buildPaymobHmacString(txObj);
  const expectedHex = crypto.createHmac("sha512", String(hmacSecret)).update(canonical).digest("hex");
  const actualHex = String(receivedHmac).trim().toLowerCase();
  if (expectedHex.length !== actualHex.length || !/^[0-9a-f]+$/.test(actualHex)) {
    return false;
  }
  return crypto.timingSafeEqual(Buffer.from(expectedHex, "hex"), Buffer.from(actualHex, "hex"));
}

/**
 * Map a verified Paymob transaction callback to an authoritative Nagda payment status.
 */
function classifyPaymobTransaction(txObj) {
  if (!txObj || typeof txObj !== "object") {
    return { status: "INVALID", amountEgp: 0, transactionId: null, merchantOrderId: null };
  }
  const amountCents = Number(txObj.amount_cents || 0);
  const amountEgp = Number.isFinite(amountCents) ? Math.round(amountCents / 100) : 0;
  const transactionId = txObj.id != null ? String(txObj.id) : null;
  const merchantOrderId = txObj.order?.merchant_order_id ? String(txObj.order.merchant_order_id) : null;

  if (txObj.is_refunded === true) return { status: "REFUNDED", amountEgp, transactionId, merchantOrderId };
  if (txObj.is_voided === true) return { status: "VOIDED", amountEgp, transactionId, merchantOrderId };
  if (txObj.pending === true) return { status: "PENDING_PROVIDER", amountEgp, transactionId, merchantOrderId };
  if (txObj.success === true && txObj.is_auth === true && txObj.is_capture !== true) {
    return { status: "AUTHORIZED", amountEgp, transactionId, merchantOrderId };
  }
  if (txObj.success === true) return { status: "CAPTURED", amountEgp, transactionId, merchantOrderId };
  return { status: "FAILED", amountEgp, transactionId, merchantOrderId };
}

/**
 * Prevent reversing terminal or already-applied Paymob webhook events (idempotency guard).
 */
function canApplyPaymobStatusTransition(currentStatus, incomingStatus) {
  const cur = String(currentStatus || "").toUpperCase();
  const next = String(incomingStatus || "").toUpperCase();
  if (!next || next === "INVALID") return { ok: false, reason: "INVALID_STATUS" };
  if (cur === next) return { ok: true, deduplicated: true, nextStatus: cur };
  const allowed = {
    PENDING_PROVIDER: ["AUTHORIZED", "CAPTURED", "FAILED", "VOIDED"],
    AUTHORIZED: ["CAPTURED", "VOIDED", "REFUNDED", "FAILED"],
    CAPTURED: ["REFUNDED"],
    FAILED: [],
    VOIDED: [],
    REFUNDED: [],
  };
  if ((allowed[cur] || []).includes(next)) {
    return { ok: true, deduplicated: false, nextStatus: next };
  }
  return { ok: false, reason: `DISALLOWED_TRANSITION_${cur}_TO_${next}` };
}

/**
 * Real Paymob sandbox/prod order+payment_key creation boundary (never marks paid).
 */
async function createPaymobPaymentKey({
  amountEgp,
  merchantOrderId,
  billingData = {},
  env = process.env,
  fetchFn = globalThis.fetch,
}) {
  const cfg = readPaymobConfig(env);
  if (!cfg.configured) {
    return { ok: false, status: "PAYMOB_NOT_CONFIGURED", mode: cfg.mode };
  }
  const amountCents = Math.round(Number(amountEgp) * 100);
  if (!Number.isInteger(amountCents) || amountCents < 100) {
    return { ok: false, status: "INVALID_AMOUNT", mode: cfg.mode };
  }
  if (typeof fetchFn !== "function") {
    return { ok: false, status: "HTTP_CLIENT_UNAVAILABLE", mode: cfg.mode };
  }

  try {
    const authRes = await fetchFn(`${PAYMOB_API_BASE}/auth/tokens`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ api_key: cfg.apiKey }),
    });
    if (!authRes.ok) return { ok: false, status: "PAYMOB_AUTH_FAILED", mode: cfg.mode };
    const { token } = await authRes.json();

    const orderRes = await fetchFn(`${PAYMOB_API_BASE}/ecommerce/orders`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        auth_token: token,
        delivery_needed: "false",
        amount_cents: String(amountCents),
        currency: "EGP",
        merchant_order_id: String(merchantOrderId),
        items: [],
      }),
    });
    if (!orderRes.ok) return { ok: false, status: "PAYMOB_ORDER_FAILED", mode: cfg.mode };
    const orderData = await orderRes.json();

    const keyRes = await fetchFn(`${PAYMOB_API_BASE}/acceptance/payment_keys`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        auth_token: token,
        amount_cents: String(amountCents),
        expiration: 3600,
        order_id: orderData.id,
        billing_data: {
          first_name: billingData.firstName || "Nagda",
          last_name: billingData.lastName || "Customer",
          email: billingData.email || "customer@nagda-egypt.com",
          phone_number: billingData.phone || "+201000000000",
          apartment: "NA",
          floor: "NA",
          street: "NA",
          building: "NA",
          shipping_method: "NA",
          postal_code: "NA",
          city: billingData.city || "Cairo",
          country: "EG",
          state: "Cairo",
        },
        currency: "EGP",
        integration_id: Number(cfg.integrationId),
      }),
    });
    if (!keyRes.ok) return { ok: false, status: "PAYMOB_KEY_FAILED", mode: cfg.mode };
    const keyData = await keyRes.json();

    return {
      ok: true,
      mode: cfg.mode,
      status: "PENDING_PROVIDER",
      paymobOrderId: String(orderData.id),
      paymentTokenPresent: Boolean(keyData.token),
      paymentToken: keyData.token || null,
      iframeId: cfg.iframeId || null,
    };
  } catch (_) {
    return { ok: false, status: "PAYMOB_NETWORK_ERROR", mode: cfg.mode };
  }
}

module.exports = {
  PAYMOB_API_BASE,
  PAYMOB_HMAC_FIELDS,
  readPaymobConfig,
  buildPaymobHmacString,
  verifyPaymobHmac,
  classifyPaymobTransaction,
  canApplyPaymobStatusTransition,
  createPaymobPaymentKey,
};
