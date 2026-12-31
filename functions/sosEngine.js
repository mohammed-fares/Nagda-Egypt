/**
 * Pure, zero-dependency helpers for unified Nagda Egypt SOS workflow,
 * shared ticket chat anti-fraud filtering, privacy redaction, server-side
 * pricing/invoice validation, and OTP brute-force lockout.
 */

const PHONE_REGEX = /(\+?2?0?1[0125]\d{8}|\b0\d{9,10}\b)/g;
const URL_REGEX = /(https?:\/\/[^\s]+|www\.[^\s]+|wa\.me\/[^\s]+|t\.me\/[^\s]+)/gi;
const OTP_MASK_REGEX = /\b\d{4}\b/;
const MAX_OTP_FAILED_ATTEMPTS = 5;
const INVOICEABLE_SOS_STATUSES = Object.freeze(["ARRIVED", "IN_PROGRESS", "COMPLETED"]);

function filterChatAntiFraud(rawText) {
  const original = String(rawText || "").trim().slice(0, 1000);
  if (!original) return { sanitized: "", flagged: false };
  let flagged = false;
  let sanitized = original.replace(PHONE_REGEX, () => {
    flagged = true;
    return "[رقم محجوب لحمايتك]";
  });
  sanitized = sanitized.replace(URL_REGEX, () => {
    flagged = true;
    return "[رابط محجوب]";
  });
  return { sanitized, flagged };
}

function redactTicketForTechnician(ticket, callerUid) {
  const isAssignedToCaller = Boolean(ticket.assignedTechUid && ticket.assignedTechUid === callerUid);
  const customer = ticket.customer || {};
  return {
    ticketId: ticket.ticketId || ticket.id,
    status: ticket.status,
    vehicle: ticket.vehicle || {},
    location: {
      address: ticket.location?.address || "",
      // Reveal exact GPS coordinates only once assigned to this technician
      lat: isAssignedToCaller ? ticket.location?.lat ?? null : null,
      lng: isAssignedToCaller ? ticket.location?.lng ?? null : null,
    },
    diagnosis: ticket.diagnosis || {},
    customer: {
      name: customer.name || "عميل نجدة مصر",
      // Never expose customer phone before assignment!
      phone: isAssignedToCaller ? customer.phone || "" : null,
    },
    finance: {
      depositAmount: ticket.finance?.depositAmount ?? 150,
      depositStatus: ticket.finance?.depositStatus ?? "LOCKED",
    },
    assignedTechUid: ticket.assignedTechUid || null,
    createdAt: ticket.createdAt || null,
    updatedAt: ticket.updatedAt || null,
  };
}

function generateFourDigitOtp() {
  const crypto = require("crypto");
  return String(crypto.randomInt(1000, 10000));
}

function isValidOtp(otp) {
  return typeof otp === "string" && OTP_MASK_REGEX.test(otp.trim()) && otp.trim().length === 4;
}

function canAssignTechnicianToTicket(ticket, callerUid, callerIsOps) {
  if (!ticket) return { ok: false, reason: "TICKET_NOT_FOUND" };
  const assignableStatuses = new Set(["SEARCHING", "SEARCHING_TECH", "WAITING", "NEW"]);
  if (!assignableStatuses.has(ticket.status) && !callerIsOps) {
    return { ok: false, reason: "TICKET_NOT_OPEN" };
  }
  if (ticket.assignedTechUid && ticket.assignedTechUid !== callerUid && !callerIsOps) {
    return { ok: false, reason: "ALREADY_ASSIGNED" };
  }
  return { ok: true, reason: "OK" };
}

function shouldLockOtpAttempts(failedAttempts, maxAttempts = MAX_OTP_FAILED_ATTEMPTS) {
  const count = Number(failedAttempts || 0);
  return Number.isFinite(count) && count >= maxAttempts;
}

/**
 * Compute authoritative server-side invoice amounts using the locked ticket VAT rate.
 */
function computeServerInvoice({
  repairAmountEgp,
  partsAmountEgp = 0,
  depositAmountEgp = 0,
  vatPct = 14,
}) {
  const repair = Number(repairAmountEgp);
  const parts = Number(partsAmountEgp);
  const deposit = Number(depositAmountEgp);
  const vatRatePct = Number(vatPct);

  if (!Number.isInteger(repair) || repair < 0 || repair > 500000) {
    return { ok: false, error: "Invalid repair amount." };
  }
  if (!Number.isInteger(parts) || parts < 0 || parts > 500000) {
    return { ok: false, error: "Invalid parts amount." };
  }
  if (!Number.isFinite(deposit) || deposit < 0 || deposit > 50000) {
    return { ok: false, error: "Invalid deposit amount." };
  }
  const safeVatPct = Number.isFinite(vatRatePct) && vatRatePct >= 0 && vatRatePct <= 30 ? vatRatePct : 14;
  const subtotalEgp = repair + parts + Math.round(deposit);
  const vatEgp = Math.round((subtotalEgp * safeVatPct) / 100);
  const totalEgp = subtotalEgp + vatEgp;
  return {
    ok: true,
    depositAmountEgp: Math.round(deposit),
    repairAmountEgp: repair,
    partsAmountEgp: parts,
    vatPct: safeVatPct,
    subtotalEgp,
    vatEgp,
    totalEgp,
  };
}

/**
 * Resolve authoritative payment amount from server documents only — never trust client amountEgp.
 */
function resolveServerPaymentAmount({ ticket, invoice, callerUid, callerIsOps = false }) {
  if (!ticket) return { ok: false, reason: "TICKET_NOT_FOUND" };
  if (ticket.ownerUid !== callerUid && !callerIsOps) {
    return { ok: false, reason: "NOT_TICKET_OWNER" };
  }
  if (invoice && Number.isInteger(invoice.totalEgp) && invoice.totalEgp > 0) {
    return {
      ok: true,
      amountEgp: invoice.totalEgp,
      source: "SERVER_INVOICE",
      invoiceId: invoice.invoiceId || null,
    };
  }
  const deposit = Number(ticket.finance?.depositAmount || ticket.pricingSnapshot?.baseDispatchFeeEgp || 0);
  if (Number.isFinite(deposit) && deposit >= 10) {
    return {
      ok: true,
      amountEgp: Math.round(deposit),
      source: "SERVER_DEPOSIT",
      invoiceId: null,
    };
  }
  return { ok: false, reason: "NO_BILLABLE_AMOUNT" };
}

module.exports = {
  MAX_OTP_FAILED_ATTEMPTS,
  INVOICEABLE_SOS_STATUSES,
  filterChatAntiFraud,
  redactTicketForTechnician,
  generateFourDigitOtp,
  isValidOtp,
  canAssignTechnicianToTicket,
  shouldLockOtpAttempts,
  computeServerInvoice,
  resolveServerPaymentAmount,
};
