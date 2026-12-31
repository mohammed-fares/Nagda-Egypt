/**
 * Official Meta WhatsApp Business Cloud API client for Nagda Egypt.
 * Enforces WhatsApp-ONLY OTP delivery: never falls back to SMS or Email,
 * never logs bearer tokens or plaintext OTP codes, and fails closed if unconfigured.
 */

const GRAPH_API_VERSION = "v21.0";
const DEFAULT_TEMPLATE_NAME = "nagda_otp_auth";
const DEFAULT_TEMPLATE_LANG = "ar";
const REQUEST_TIMEOUT_MS = 10_000;

function readWhatsAppConfig(env = process.env) {
  const token = String(env.WHATSAPP_BUSINESS_TOKEN || "").trim();
  const phoneNumberId = String(env.WHATSAPP_PHONE_NUMBER_ID || "").trim();
  const templateName = String(env.WHATSAPP_OTP_TEMPLATE_NAME || DEFAULT_TEMPLATE_NAME).trim();
  const templateLang = String(env.WHATSAPP_OTP_TEMPLATE_LANG || DEFAULT_TEMPLATE_LANG).trim();
  return {
    configured: Boolean(token && phoneNumberId),
    token,
    phoneNumberId,
    templateName,
    templateLang,
  };
}

function buildWhatsAppOtpPayload({ recipientE164, otpCode, templateName, templateLang }) {
  const toDigits = String(recipientE164 || "").replace(/^\+/, "").replace(/\D/g, "");
  return {
    messaging_product: "whatsapp",
    recipient_type: "individual",
    to: toDigits,
    type: "template",
    template: {
      name: templateName || DEFAULT_TEMPLATE_NAME,
      language: { code: templateLang || DEFAULT_TEMPLATE_LANG },
      components: [
        {
          type: "body",
          parameters: [{ type: "text", text: String(otpCode) }],
        },
        {
          type: "button",
          sub_type: "url",
          index: "0",
          parameters: [{ type: "text", text: String(otpCode) }],
        },
      ],
    },
  };
}

/**
 * Send approved WhatsApp authentication template via Meta Graph API.
 * Accepts optional fetchFn for deterministic unit testing.
 */
async function sendWhatsAppOtpTemplate({
  recipientE164,
  otpCode,
  env = process.env,
  fetchFn = globalThis.fetch,
}) {
  const cfg = readWhatsAppConfig(env);
  if (!cfg.configured) {
    return {
      ok: false,
      status: "WHATSAPP_BUSINESS_API_NOT_CONFIGURED",
      retryable: false,
      fallbackAllowed: false,
    };
  }
  if (!recipientE164 || !/^[0-9]{6}$/.test(String(otpCode || ""))) {
    return {
      ok: false,
      status: "INVALID_OTP_OR_RECIPIENT",
      retryable: false,
      fallbackAllowed: false,
    };
  }
  if (typeof fetchFn !== "function") {
    return {
      ok: false,
      status: "HTTP_CLIENT_UNAVAILABLE",
      retryable: true,
      fallbackAllowed: false,
    };
  }

  const endpoint = `https://graph.facebook.com/${GRAPH_API_VERSION}/${encodeURIComponent(cfg.phoneNumberId)}/messages`;
  const payload = buildWhatsAppOtpPayload({
    recipientE164,
    otpCode,
    templateName: cfg.templateName,
    templateLang: cfg.templateLang,
  });

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);
  try {
    const response = await fetchFn(endpoint, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${cfg.token}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify(payload),
      signal: controller.signal,
    });
    clearTimeout(timer);

    if (response.ok) {
      let messageId = null;
      try {
        const json = await response.json();
        messageId = json?.messages?.[0]?.id || null;
      } catch (_) {
        messageId = null;
      }
      return {
        ok: true,
        status: "WHATSAPP_OTP_SENT",
        providerMessageId: messageId,
        retryable: false,
        fallbackAllowed: false,
      };
    }

    const httpStatus = Number(response.status || 0);
    const retryable = httpStatus === 429 || httpStatus >= 500;
    return {
      ok: false,
      status: retryable ? "WHATSAPP_PROVIDER_TEMPORARY_ERROR" : "WHATSAPP_PROVIDER_REJECTED",
      httpStatus,
      retryable,
      fallbackAllowed: false,
    };
  } catch (err) {
    clearTimeout(timer);
    return {
      ok: false,
      status: err?.name === "AbortError" ? "WHATSAPP_PROVIDER_TIMEOUT" : "WHATSAPP_NETWORK_ERROR",
      retryable: true,
      fallbackAllowed: false,
    };
  }
}

module.exports = {
  GRAPH_API_VERSION,
  readWhatsAppConfig,
  buildWhatsAppOtpPayload,
  sendWhatsAppOtpTemplate,
};
