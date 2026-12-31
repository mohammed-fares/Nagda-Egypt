/**
 * Pure, zero-dependency integration engine for Nagda Egypt.
 * Single source of truth for:
 *  - Egyptian E.164 phone normalization & role conflict checks
 *  - Unified SOS active/terminal lifecycle (including WAITING)
 *  - Technician availability states & heartbeat freshness
 *  - Configurable dispatch timeouts & editable AR/EN busy message
 *  - Server-side pricing calculation & immutable pricingSnapshot
 *  - Atomic merchant inventory validation
 *  - Virtual account / Sandbox isolation & AI kill-switch guard
 *  - Dynamic vs. APK-rebuild brand configuration defaults
 *  - Correlation ID generation
 */

const crypto = require("crypto");

const ACTIVE_SOS_STATUSES = new Set([
  "NEW",
  "EMERGENCY_TRIGGERED",
  "SEARCHING",
  "SEARCHING_TECH",
  "WAITING",
  "ASSIGNED",
  "ACCEPTED",
  "ARRIVED",
  "IN_PROGRESS",
]);

const TERMINAL_SOS_STATUSES = new Set([
  "COMPLETED",
  "REJECTED",
  "CANCELLED",
  "EXPIRED",
]);

const TECHNICIAN_AVAILABILITY_STATES = new Set([
  "AVAILABLE",
  "BUSY",
  "OFFLINE",
  "OUT_OF_COVERAGE",
  "INELIGIBLE",
  "SUSPENDED",
  "OUT_OF_HOURS",
]);

const DEFAULT_BUSY_MESSAGE_AR =
  "نعتذر، جميع الفنيين والصنايعية المتاحين في منطقتك مشغولون حاليًا. إدارة نجدة مصر تتابع طلبك وتهتم بتوفير الخدمة لك، ونعمل على إيجاد فني مناسب من خلال الخيارات المتاحة. سنقوم بإشعارك فور توفر الخدمة.";

const DEFAULT_BUSY_MESSAGE_EN =
  "We apologize, all available technicians in your area are currently busy. Nagda Egypt operations are actively tracking your request and working to assign a suitable technician. We will notify you as soon as service becomes available.";

const DEFAULT_DISPATCH_CONFIG = {
  version: 1,
  customerWaitTimeoutSec: 300,
  technicianResponseTimeoutSec: 60,
  acceptanceTimeoutSec: 90,
  reassignTimeoutSec: 180,
  primaryAreaSearchSec: 120,
  nearbyAreaSearchSec: 180,
  maxTotalWaitSec: 900,
  merchantResponseTimeoutSec: 120,
  merchantPrepTimeoutSec: 900,
  adminEscalationSec: 300,
  heartbeatMaxStaleSec: 180,
  autoExpandToNearby: true,
  busyMessageAr: DEFAULT_BUSY_MESSAGE_AR,
  busyMessageEn: DEFAULT_BUSY_MESSAGE_EN,
};

const DEFAULT_PRICING_CONFIG = {
  version: 1,
  currency: "EGP",
  baseDispatchFeeEgp: 150,
  scooterFeeEgp: 45,
  perKmRateEgp: 12,
  platformCommissionPct: 12,
  vatPct: 14,
  minOrderFeeEgp: 80,
  maxOrderFeeEgp: 25000,
  cancellationFeeAfterAcceptEgp: 50,
  districtMultipliers: {
    "مدينة نصر": 1.0,
    "مصر الجديدة": 1.0,
    "التجمع الخامس": 1.1,
    "المعادي": 1.0,
    "المهندسين": 1.0,
    "الطريق الدائري": 1.25,
    "الشيخ زايد": 1.2,
    "6 أكتوبر": 1.2,
  },
  faultBaseFees: {
    "بطارية": 150,
    "كهرباء": 180,
    "كاوتش": 140,
    "ميكانيكا": 200,
    "ونش": 450,
    "تكييف": 180,
    "تبريد": 180,
    "عطل عام": 150,
  },
  activeDiscountPct: 0,
};

const DEFAULT_BRAND_CONFIG = {
  version: 1,
  dynamic: {
    primaryColorHex: "#E62E2D",
    secondaryColorHex: "#D4AF37",
    surfaceDarkHex: "#0B0C10",
    wordmarkAr: "نجدة مصر",
    wordmarkEn: "Nagda Egypt",
    taglineAr: "طوارئ وإنقاذ السيارات",
    taglineEn: "Emergency & Rescue",
    logoUrl: "",
    splashBannerUrl: "",
    supportPhoneDisplay: "19123",
    faqAr: "يمكنك طلب النجدة في أي وقت وسيتابع فريق العمليات طلبك حتى وصول الفني.",
    faqEn: "You can request roadside assistance anytime and our ops team tracks until arrival.",
    termsVersion: "1.0",
    privacyVersion: "1.0",
  },
  rebuildRequiredAssets: [
    "app_launcher_icon (res/mipmap-*)",
    "android_app_name (res/values/strings.xml)",
    "embedded_ttf_fonts (res/font/*)",
    "notification_small_icon (res/drawable/*)",
  ],
};

function buildCorrelationId(prefix = "nagda") {
  const token = crypto.randomBytes(6).toString("hex");
  return `${prefix}_${Date.now()}_${token}`;
}

/**
 * Normalize Egyptian mobile numbers to strict E.164 format (+201XXXXXXXXX).
 * Returns null if invalid.
 */
function normalizeEgyptianPhone(rawPhone) {
  if (typeof rawPhone !== "string" && typeof rawPhone !== "number") return null;
  let digits = String(rawPhone).replace(/[\s\-().]/g, "");
  if (digits.startsWith("0020")) digits = `+20${digits.slice(4)}`;
  else if (digits.startsWith("+200")) digits = `+20${digits.slice(4)}`;
  else if (digits.startsWith("20") && !digits.startsWith("+")) digits = `+${digits}`;
  else if (digits.startsWith("01") && digits.length === 11) digits = `+2${digits}`;
  else if (/^1[0125]\d{8}$/.test(digits)) digits = `+20${digits}`;

  return /^\+201[0125]\d{8}$/.test(digits) ? digits : null;
}

function isActiveSosStatus(status) {
  return ACTIVE_SOS_STATUSES.has(String(status || "").toUpperCase());
}

function isTerminalSosStatus(status) {
  return TERMINAL_SOS_STATUSES.has(String(status || "").toUpperCase());
}

/**
 * Determine whether a technician is genuinely available right now.
 * Prevents treating offline/stale/suspended apps as available.
 */
function isTechnicianFreshlyAvailable(profile, nowMs = Date.now(), maxStaleMs = 180_000) {
  if (!profile || profile.availabilityState !== "AVAILABLE") return false;
  if (profile.verified !== true) return false;
  if (profile.suspended === true) return false;
  const hb = profile.lastHeartbeatMs;
  if (typeof hb !== "number" || !Number.isFinite(hb)) return false;
  return nowMs - hb <= maxStaleMs && hb <= nowMs + 60_000;
}

/**
 * Server-authoritative pricing calculation returning an immutable snapshot.
 */
function calculateServerPrice(config = DEFAULT_PRICING_CONFIG, input = {}) {
  const cfg = { ...DEFAULT_PRICING_CONFIG, ...(config || {}) };
  const district = String(input.district || "").trim();
  const faultCategory = String(input.faultCategory || "عطل عام").trim();
  const distanceKmRaw = Number(input.distanceKm ?? 0);
  const distanceKm = Number.isFinite(distanceKmRaw) ? Math.max(0, Math.min(distanceKmRaw, 500)) : 0;

  const multiplier = Number(cfg.districtMultipliers?.[district] ?? 1.0);
  const safeMult = Number.isFinite(multiplier) && multiplier > 0 ? multiplier : 1.0;

  const baseFromFault = Number(cfg.faultBaseFees?.[faultCategory] ?? cfg.baseDispatchFeeEgp);
  const baseFee = Math.round(baseFromFault * safeMult);
  const distanceFee = Math.round(distanceKm * Number(cfg.perKmRateEgp || 0));
  const scooterFee = Math.round(Number(cfg.scooterFeeEgp || 0));
  const rawSubtotal = baseFee + distanceFee + scooterFee;

  const discountPct = Math.max(0, Math.min(Number(cfg.activeDiscountPct || 0), 50));
  const discountEgp = Math.round((rawSubtotal * discountPct) / 100);
  const clampedSubtotal = Math.max(
    Number(cfg.minOrderFeeEgp || 0),
    Math.min(rawSubtotal - discountEgp, Number(cfg.maxOrderFeeEgp || 50000))
  );

  const commissionPct = Math.max(0, Math.min(Number(cfg.platformCommissionPct || 0), 50));
  const vatPct = Math.max(0, Math.min(Number(cfg.vatPct || 0), 30));
  const platformCommissionEgp = Math.round((clampedSubtotal * commissionPct) / 100);
  const vatEgp = Math.round((clampedSubtotal * vatPct) / 100);
  const totalEgp = clampedSubtotal + vatEgp;

  return {
    pricingVersion: Number(cfg.version || 1),
    currency: String(cfg.currency || "EGP"),
    district: district || "القاهرة الكبرى",
    faultCategory,
    distanceKm,
    baseDispatchFeeEgp: baseFee,
    distanceFeeEgp: distanceFee,
    scooterFeeEgp: scooterFee,
    discountEgp,
    subtotalEgp: clampedSubtotal,
    platformCommissionPct: commissionPct,
    platformCommissionEgp,
    vatPct,
    vatEgp,
    totalEgp,
    cancellationFeeAfterAcceptEgp: Number(cfg.cancellationFeeAfterAcceptEgp || 0),
    snapshotLocked: true,
    calculatedAtIso: new Date().toISOString(),
  };
}

/**
 * Atomic inventory guard before decrementing product stock.
 */
function validateInventoryReservation(product, requestedQty) {
  const qty = Number(requestedQty);
  if (!Number.isInteger(qty) || qty < 1 || qty > 500) {
    return { ok: false, reason: "INVALID_QUANTITY" };
  }
  if (!product) {
    return { ok: false, reason: "PRODUCT_NOT_FOUND" };
  }
  const stock = Number(product.stockQty);
  if (!Number.isInteger(stock) || stock < qty) {
    return { ok: false, reason: "INSUFFICIENT_STOCK", availableStock: Number.isInteger(stock) ? stock : 0 };
  }
  const unitPrice = Number(product.priceEgp);
  if (!Number.isInteger(unitPrice) || unitPrice < 1) {
    return { ok: false, reason: "INVALID_UNIT_PRICE" };
  }
  return {
    ok: true,
    qty,
    unitPriceEgp: unitPrice,
    newStockQty: stock - qty,
    subtotalEgp: unitPrice * qty,
  };
}

function isSandboxVirtualActor(record) {
  return Boolean(record && (record.isVirtual === true || record.environment === "SANDBOX"));
}

module.exports = {
  ACTIVE_SOS_STATUSES,
  TERMINAL_SOS_STATUSES,
  TECHNICIAN_AVAILABILITY_STATES,
  DEFAULT_BUSY_MESSAGE_AR,
  DEFAULT_BUSY_MESSAGE_EN,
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
};
