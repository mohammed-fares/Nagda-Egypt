/**
 * Pure, zero-dependency helpers for unified Nagda Egypt SOS workflow,
 * shared ticket chat anti-fraud filtering, and privacy redaction.
 */

const PHONE_REGEX = /(\+?2?0?1[0125]\d{8}|\b0\d{9,10}\b)/g;
const URL_REGEX = /(https?:\/\/[^\s]+|www\.[^\s]+|wa\.me\/[^\s]+|t\.me\/[^\s]+)/gi;
const OTP_MASK_REGEX = /\b\d{4}\b/;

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

module.exports = {
  filterChatAntiFraud,
  redactTicketForTechnician,
  generateFourDigitOtp,
  isValidOtp,
  canAssignTechnicianToTicket,
};
