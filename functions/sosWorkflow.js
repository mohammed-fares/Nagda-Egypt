const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { FieldValue } = require("firebase-admin/firestore");
const {
  INVOICEABLE_SOS_STATUSES,
  filterChatAntiFraud,
  redactTicketForTechnician,
  generateFourDigitOtp,
  computeServerInvoice,
  resolveServerPaymentAmount,
} = require("./sosEngine");
const {
  DEFAULT_PRICING_CONFIG,
  DEFAULT_DISPATCH_CONFIG,
  buildCorrelationId,
  calculateServerPrice,
} = require("./platformEngine");

function isValidId(id) {
  return typeof id === "string" && /^[a-zA-Z0-9_-]{1,128}$/.test(id);
}

function createSosWorkflowHandlers({ db, getCallerRole, isCallerOps, isCallerAdmin, writeAuditLog, sendSafeNotification }) {
  function assertSignedIn(request) {
    if (!request.auth) throw new HttpsError("unauthenticated", "Authentication required.");
    return request.auth;
  }

  function isVerifiedTech(auth) {
    return auth.token?.role === "TECHNICIAN" && auth.token?.verified === true;
  }

  /**
   * Create a unified SOS ticket in sos_tickets/{ticketId} with isolated OTP in secrets/arrival.
   * Supports optional idempotencyKey to prevent duplicate SOS tickets on retries.
   */
  const createSosTicket = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = getCallerRole(auth);
    const data = request.data || {};
    const {
      customerName = "",
      customerPhone = "",
      brandModel = "",
      plateNumber = "",
      lat = 30.05,
      lng = 31.34,
      address = "",
      category = "عطل عام",
      quickTags = [],
      aiSummary = "",
      audioUrl = "",
      photoUrl = "",
      depositAmount = 150,
      idempotencyKey = "",
    } = data;

    const safeLat = Number(lat);
    const safeLng = Number(lng);
    if (!Number.isFinite(safeLat) || safeLat < -90 || safeLat > 90 || !Number.isFinite(safeLng) || safeLng < -180 || safeLng > 180) {
      throw new HttpsError("invalid-argument", "Invalid GPS coordinates.");
    }
    // Note: Client-supplied depositAmount is intentionally ignored; server pricing_config is authoritative.

    const ticketRef = isValidId(idempotencyKey)
      ? db().collection("sos_tickets").doc(`sos_${idempotencyKey}`)
      : db().collection("sos_tickets").doc();
    const ticketId = ticketRef.id;
    const lockRef = db().collection("active_sos_locks").doc(auth.uid);
    const pricingRef = db().collection("system_settings").doc("pricing_config");
    const dispatchRef = db().collection("system_settings").doc("dispatch_config");
    const secretRef = ticketRef.collection("secrets").doc("arrival");
    const eventRef = ticketRef.collection("events").doc();
    const otp = generateFourDigitOtp();
    const correlationId = buildCorrelationId("sos");
    const distanceKm = Number(data.distanceKm ?? 0);
    const routeToWaitlist = data.noTechnicianAvailable === true;
    const initialStatus = routeToWaitlist ? "WAITING" : "SEARCHING";

    const created = await db().runTransaction(async (tx) => {
      const [existing, lockSnap, pricingSnap, dispatchSnap] = await Promise.all([
        tx.get(ticketRef),
        tx.get(lockRef),
        tx.get(pricingRef),
        tx.get(dispatchRef),
      ]);
      if (existing.exists) {
        return {
          deduplicated: true,
          status: existing.data().status,
          pricingSnapshot: existing.data().pricingSnapshot || null,
        };
      }
      if (lockSnap.exists && lockSnap.data().activeTicketId && lockSnap.data().activeTicketId !== ticketId) {
        throw new HttpsError(
          "already-exists",
          "لديك طلب إغاثة قائم بالفعل. يمكنك متابعة حالة الطلب الحالي، ولن تتمكن من إنشاء تشخيص أو طلب إغاثة جديد حتى انتهاء العملية الحالية.",
          { activeTicketId: lockSnap.data().activeTicketId }
        );
      }

      const pricingCfg = pricingSnap.exists ? pricingSnap.data() : DEFAULT_PRICING_CONFIG;
      const dispatchCfg = dispatchSnap.exists ? dispatchSnap.data() : DEFAULT_DISPATCH_CONFIG;
      const pricingSnapshot = calculateServerPrice(pricingCfg, {
        district: address,
        faultCategory: category,
        distanceKm,
      });

      const resolvedDeposit = Math.max(0, Math.round(Number(pricingSnapshot.baseDispatchFeeEgp || DEFAULT_PRICING_CONFIG.baseDispatchFeeEgp)));
      const busyMessageAr = dispatchCfg.busyMessageAr || DEFAULT_DISPATCH_CONFIG.busyMessageAr;
      const busyMessageEn = dispatchCfg.busyMessageEn || DEFAULT_DISPATCH_CONFIG.busyMessageEn;

      tx.set(ticketRef, {
        ticketId,
        ownerUid: auth.uid,
        status: initialStatus,
        assignedTechUid: null,
        correlationId,
        customer: {
          uid: auth.uid,
          name: String(customerName || auth.token?.name || "عميل نجدة مصر").trim().slice(0, 80),
          phone: String(customerPhone || "").trim().slice(0, 30),
        },
        vehicle: {
          brandModel: String(brandModel || "سيارة خاصة").trim().slice(0, 120),
          plateNumber: String(plateNumber || "غير محدد").trim().slice(0, 30),
        },
        location: {
          lat: safeLat,
          lng: safeLng,
          address: String(address || "القاهرة الكبرى").trim().slice(0, 200),
        },
        finance: {
          depositAmount: resolvedDeposit,
          depositStatus: "LOCKED",
        },
        pricingSnapshot,
        ...(routeToWaitlist
          ? {
              waitlist: {
                startedAtIso: new Date().toISOString(),
                busyMessageAr,
                busyMessageEn,
                maxTotalWaitSec: Number(dispatchCfg.maxTotalWaitSec || 900),
              },
            }
          : {}),
        diagnosis: {
          category: String(category || "عطل عام").trim().slice(0, 60),
          quickTags: Array.isArray(quickTags) ? quickTags.slice(0, 15).map((t) => String(t).slice(0, 40)) : [],
          audioUrl: String(audioUrl || "").slice(0, 500),
          photoUrl: String(photoUrl || "").slice(0, 500),
          aiSummary: String(aiSummary || "").trim().slice(0, 1500),
        },
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });

      // Atomic single-active-SOS lock per customer
      tx.set(lockRef, {
        ownerUid: auth.uid,
        activeTicketId: ticketId,
        status: initialStatus,
        correlationId,
        lockedAt: FieldValue.serverTimestamp(),
      });

      if (routeToWaitlist) {
        tx.set(db().collection("sos_waitlist").doc(ticketId), {
          ticketId,
          ownerUid: auth.uid,
          district: String(address || "القاهرة الكبرى").trim().slice(0, 200),
          category: String(category || "عطل عام").trim().slice(0, 60),
          status: "WAITING",
          maxTotalWaitSec: Number(dispatchCfg.maxTotalWaitSec || 900),
          adminEscalationSec: Number(dispatchCfg.adminEscalationSec || 300),
          busyMessageAr,
          busyMessageEn,
          correlationId,
          createdAt: FieldValue.serverTimestamp(),
        });
      }

      // Strict OTP isolation: never stored on public sos_tickets document
      tx.set(secretRef, {
        ownerUid: auth.uid,
        arrivalOtp: otp,
        createdAt: FieldValue.serverTimestamp(),
      });

      tx.set(eventRef, {
        fromStatus: "NEW",
        toStatus: initialStatus,
        actorUid: auth.uid,
        actorRole: callerRole,
        note: routeToWaitlist
          ? "No technician available; routed to central waitlist"
          : "SOS ticket created via unified backend API",
        correlationId,
        createdAt: FieldValue.serverTimestamp(),
      });

      await writeAuditLog(tx, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: "CREATE_SOS_TICKET",
        targetPath: `sos_tickets/${ticketId}`,
        metadata: {
          category: String(category).slice(0, 60),
          depositAmount: resolvedDeposit,
          status: initialStatus,
          pricingVersion: pricingSnapshot.pricingVersion,
          correlationId,
        },
      });

      return {
        deduplicated: false,
        status: initialStatus,
        pricingSnapshot,
        busyMessageAr: routeToWaitlist ? busyMessageAr : null,
        busyMessageEn: routeToWaitlist ? busyMessageEn : null,
      };
    });

    let notifiedTechniciansCount = 0;
    if (!created.deduplicated) {
      await sendSafeNotification({
        targetUid: auth.uid,
        title: routeToWaitlist ? "طلبك في قائمة الانتظار" : "تم استلام بلاغ النجدة",
        body: routeToWaitlist
          ? "نعمل على إيجاد فني مناسب في منطقتك وسنخطرك فور التوافر."
          : "جاري البحث عن أقرب فني موثّق في منطقتك الآن.",
        category: "SOS",
        ticketId,
      });

      // Notify eligible available technicians without exposing phone, OTP, or exact GPS
      if (!routeToWaitlist) {
        try {
          const techSnap = await db()
            .collection("technician_profiles")
            .where("availabilityState", "==", "AVAILABLE")
            .limit(10)
            .get();
          const dispatchTargets = [];
          techSnap.forEach((doc) => {
            const techUid = doc.id;
            const d = doc.data() || {};
            if (techUid !== auth.uid && d.availability !== false) {
              dispatchTargets.push(techUid);
            }
          });
          await Promise.all(
            dispatchTargets.map((techUid) =>
              sendSafeNotification({
                targetUid: techUid,
                title: "بلاغ نجدة جديد قريب منك",
                body: `عطل: ${String(category).slice(0, 40)} • المنطقة: ${String(address || "القاهرة الكبرى").slice(0, 40)}`,
                category: "SOS",
                ticketId,
              }).catch(() => null)
            )
          );
          notifiedTechniciansCount = dispatchTargets.length;
        } catch (_) {
          // Best-effort dispatch fan-out; ticket remains searchable in sos_tickets
        }
      }
    }

    return {
      ok: true,
      ticketId,
      status: created.status,
      deduplicated: created.deduplicated,
      notifiedTechniciansCount,
      correlationId,
      pricingSnapshot: created.pricingSnapshot,
      busyMessageAr: created.busyMessageAr || null,
      busyMessageEn: created.busyMessageEn || null,
    };
  });

  /**
   * Fetch open SOS tickets strictly for verified technicians or Ops/Admin.
   * Strips private customer phone & exact GPS before assignment.
   */
  const getAvailableSosTickets = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const ops = isCallerOps(auth);
    if (!isVerifiedTech(auth) && !ops) {
      throw new HttpsError(
        "permission-denied",
        "Verified TECHNICIAN custom claim (KYC approved) required to view open SOS tickets."
      );
    }

    const snap = await db()
      .collection("sos_tickets")
      .where("status", "in", ["NEW", "SEARCHING", "SEARCHING_TECH"])
      .limit(30)
      .get();

    const tickets = [];
    snap.forEach((doc) => {
      const data = doc.data();
      if (!data.assignedTechUid || data.assignedTechUid === auth.uid || ops) {
        tickets.push(redactTicketForTechnician({ id: doc.id, ...data }, auth.uid));
      }
    });

    return { ok: true, count: tickets.length, tickets };
  });

  /**
   * Send a shared ticket chat message into sos_tickets/{ticketId}/messages/{messageId}.
   * Enforces ownerUid OR assignedTechUid OR Ops/Support + anti-fraud masking + safe FCM push.
   */
  const sendTicketMessage = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = getCallerRole(auth);
    const { ticketId, text, messageType = "TEXT", attachmentUrl = "" } = request.data || {};
    if (!isValidId(ticketId)) {
      throw new HttpsError("invalid-argument", "Invalid ticketId.");
    }
    const { sanitized, flagged } = filterChatAntiFraud(text);
    if (!sanitized) {
      throw new HttpsError("invalid-argument", "Message text cannot be empty.");
    }
    const safeType = ["TEXT", "IMAGE", "SYSTEM"].includes(String(messageType).toUpperCase())
      ? String(messageType).toUpperCase()
      : "TEXT";

    const ticketRef = db().collection("sos_tickets").doc(ticketId);
    const ticketSnap = await ticketRef.get();
    if (!ticketSnap.exists) {
      throw new HttpsError("not-found", "Ticket not found.");
    }
    const ticket = ticketSnap.data();

    const isOwner = ticket.ownerUid === auth.uid;
    const isAssigned = isVerifiedTech(auth) && ticket.assignedTechUid === auth.uid;
    const isStaff = isCallerOps(auth) || callerRole === "SUPPORT";
    if (!isOwner && !isAssigned && !isStaff) {
      throw new HttpsError(
        "permission-denied",
        "Only the ticket owner, assigned verified technician, or authorized support may chat."
      );
    }

    const senderRole = isOwner ? "CUSTOMER" : isAssigned ? "TECHNICIAN" : callerRole;
    const msgRef = ticketRef.collection("messages").doc();
    const payload = {
      messageId: msgRef.id,
      ticketId,
      senderUid: auth.uid,
      senderRole,
      text: sanitized,
      messageType: safeType,
      flaggedFraud: flagged,
      createdAt: FieldValue.serverTimestamp(),
    };
    if (attachmentUrl && typeof attachmentUrl === "string" && attachmentUrl.startsWith("https://")) {
      payload.attachmentUrl = attachmentUrl.slice(0, 500);
    }

    await msgRef.set(payload);

    // Notify counterparty without leaking raw sensitive details
    const targetUid = isOwner ? ticket.assignedTechUid : ticket.ownerUid;
    if (targetUid && targetUid !== auth.uid) {
      await sendSafeNotification({
        targetUid,
        title: "رسالة جديدة في بلاغ النجدة",
        body: flagged ? "وصلت رسالة جديدة (تم حجب بيانات اتصال تلقائياً)." : "لديك رسالة جديدة بخصوص البلاغ.",
        category: "CHAT",
        ticketId,
        eventId: msgRef.id,
      });
    }

    return { ok: true, messageId: msgRef.id, flaggedFraud: flagged, sanitizedText: sanitized };
  });

  /**
   * Submit Technician/Merchant KYC documentation for server-side human review.
   * Never grants TECHNICIAN or verified claims automatically.
   */
  const submitKycSubmission = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const {
      displayName = "",
      professionalId = "",
      specialties = [],
      districts = [],
      documentRefs = [],
    } = request.data || {};
    const safeProfId = String(professionalId || "").trim().slice(0, 80);
    if (safeProfId.length < 3) {
      throw new HttpsError("invalid-argument", "Valid professional ID is required.");
    }

    const subRef = db().collection("kyc_submissions").doc(auth.uid);
    const userRef = db().collection("users").doc(auth.uid);

    const batch = db().batch();
    batch.set(subRef, {
      uid: auth.uid,
      displayName: String(displayName || auth.token?.name || "").trim().slice(0, 80),
      professionalId: safeProfId,
      specialties: Array.isArray(specialties) ? specialties.slice(0, 15).map((s) => String(s).slice(0, 60)) : [],
      districts: Array.isArray(districts) ? districts.slice(0, 20).map((d) => String(d).slice(0, 60)) : [],
      documentRefs: Array.isArray(documentRefs) ? documentRefs.slice(0, 10).map((r) => String(r).slice(0, 300)) : [],
      status: "UNDER_REVIEW",
      submittedAt: FieldValue.serverTimestamp(),
    });
    batch.set(userRef, { kycStatus: "UNDER_REVIEW", updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    await writeAuditLog(batch, {
      actorUid: auth.uid,
      actorRole: getCallerRole(auth),
      action: "SUBMIT_KYC",
      targetPath: `kyc_submissions/${auth.uid}`,
      metadata: { specialtiesCount: Array.isArray(specialties) ? specialties.length : 0 },
    });
    await batch.commit();

    return { ok: true, uid: auth.uid, status: "UNDER_REVIEW" };
  });

  /**
   * Honest payment gateway boundary: never marks payment as succeeded without a real provider webhook.
   */
  const createPaymentIntent = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const { ticketId, idempotencyKey = "" } = request.data || {};
    if (!isValidId(ticketId)) {
      throw new HttpsError("invalid-argument", "Invalid ticketId.");
    }

    const [ticketSnap, invSnap] = await Promise.all([
      db().collection("sos_tickets").doc(ticketId).get(),
      db().collection("invoices").doc(`inv_${ticketId}`).get(),
    ]);
    if (!ticketSnap.exists) {
      throw new HttpsError("not-found", "Ticket not found.");
    }

    const resolved = resolveServerPaymentAmount({
      ticket: ticketSnap.data(),
      invoice: invSnap.exists ? invSnap.data() : null,
      callerUid: auth.uid,
      callerIsOps: isCallerOps(auth),
    });
    if (!resolved.ok) {
      const code = resolved.reason === "NOT_TICKET_OWNER" ? "permission-denied" : "failed-precondition";
      throw new HttpsError(code, `Cannot create payment intent: ${resolved.reason}`);
    }

    const providerConfigured = Boolean(process.env.PAYMENT_PROVIDER_API_KEY);
    if (!providerConfigured) {
      return {
        ok: false,
        status: "PAYMENT_PROVIDER_NOT_CONFIGURED",
        authoritativeAmountEgp: resolved.amountEgp,
        amountSource: resolved.source,
        message: "Payment gateway credentials (Paymob/Stripe) are not configured on this environment.",
      };
    }

    const payId = isValidId(idempotencyKey) ? `pay_${idempotencyKey}` : db().collection("payments").doc().id;
    const payRef = db().collection("payments").doc(payId);
    const existingPay = await payRef.get();
    if (existingPay.exists) {
      return {
        ok: true,
        paymentId: payRef.id,
        status: existingPay.data().status,
        amountEgp: existingPay.data().amountEgp,
        deduplicated: true,
      };
    }

    await payRef.set({
      paymentId: payRef.id,
      ticketId,
      invoiceId: resolved.invoiceId,
      payerUid: auth.uid,
      amountEgp: resolved.amountEgp,
      amountSource: resolved.source,
      status: "PENDING_PROVIDER",
      createdAt: FieldValue.serverTimestamp(),
    });
    return {
      ok: true,
      paymentId: payRef.id,
      amountEgp: resolved.amountEgp,
      amountSource: resolved.source,
      status: "PENDING_PROVIDER",
      deduplicated: false,
    };
  });

  /**
   * Issue a server-verified invoice record linked to an SOS ticket.
   * Uses locked ticket pricingSnapshot VAT%, validates billable status, and prevents silent overwrite.
   */
  const issueInvoice = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = getCallerRole(auth);
    const { ticketId, repairAmountEgp, partsAmountEgp = 0, note = "" } = request.data || {};
    if (!isValidId(ticketId)) {
      throw new HttpsError("invalid-argument", "Invalid ticketId.");
    }

    const ticketRef = db().collection("sos_tickets").doc(ticketId);
    const invRef = db().collection("invoices").doc(`inv_${ticketId}`);
    const pricingRef = db().collection("system_settings").doc("pricing_config");

    const invResult = await db().runTransaction(async (tx) => {
      const [ticketSnap, existingInvSnap, pricingSnap] = await Promise.all([
        tx.get(ticketRef),
        tx.get(invRef),
        tx.get(pricingRef),
      ]);
      if (!ticketSnap.exists) {
        throw new HttpsError("not-found", "Ticket not found.");
      }
      const ticket = ticketSnap.data();
      const allowed =
        isCallerOps(auth) ||
        isCallerAdmin(auth) ||
        (isVerifiedTech(auth) && ticket.assignedTechUid === auth.uid);
      if (!allowed) {
        throw new HttpsError("permission-denied", "Only assigned verified technician or Ops/Admin may issue invoices.");
      }
      if (!INVOICEABLE_SOS_STATUSES.includes(ticket.status) && !isCallerOps(auth)) {
        throw new HttpsError("failed-precondition", `Cannot issue invoice while ticket status is ${ticket.status}.`);
      }
      if (existingInvSnap.exists) {
        const cur = existingInvSnap.data();
        return {
          deduplicated: true,
          invoiceId: cur.invoiceId || invRef.id,
          totalEgp: cur.totalEgp,
          vatEgp: cur.vatEgp,
          vatPct: cur.vatPct ?? 14,
        };
      }

      const vatPct =
        ticket.pricingSnapshot?.vatPct ??
        (pricingSnap.exists ? pricingSnap.data().vatPct : DEFAULT_PRICING_CONFIG.vatPct);
      const calc = computeServerInvoice({
        repairAmountEgp,
        partsAmountEgp,
        depositAmountEgp: Number(ticket.finance?.depositAmount || 0),
        vatPct,
      });
      if (!calc.ok) {
        throw new HttpsError("invalid-argument", calc.error);
      }

      tx.set(invRef, {
        invoiceId: invRef.id,
        ticketId,
        customerUid: ticket.ownerUid,
        technicianUid: ticket.assignedTechUid || auth.uid,
        depositAmountEgp: calc.depositAmountEgp,
        repairAmountEgp: calc.repairAmountEgp,
        partsAmountEgp: calc.partsAmountEgp,
        subtotalEgp: calc.subtotalEgp,
        vatPct: calc.vatPct,
        vatEgp: calc.vatEgp,
        totalEgp: calc.totalEgp,
        status: "ISSUED",
        note: String(note || "").slice(0, 300),
        createdAt: FieldValue.serverTimestamp(),
      });

      await writeAuditLog(tx, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: "ISSUE_INVOICE",
        targetPath: `invoices/${invRef.id}`,
        metadata: { ticketId, totalEgp: calc.totalEgp, vatPct: calc.vatPct },
      });

      return {
        deduplicated: false,
        invoiceId: invRef.id,
        totalEgp: calc.totalEgp,
        vatEgp: calc.vatEgp,
        vatPct: calc.vatPct,
      };
    });

    return { ok: true, ...invResult };
  });

  /**
   * Generate real Firestore-backed operational report snapshot.
   */
  const generateOperationalReport = onCall(async (request) => {
    const auth = assertSignedIn(request);
    if (!isCallerOps(auth) && !isCallerAdmin(auth)) {
      throw new HttpsError("permission-denied", "Ops or Admin privileges required.");
    }
    const countCol = async (name) => {
      try {
        const s = await db().collection(name).count().get();
        return s.data().count || 0;
      } catch (_) {
        return null;
      }
    };
    const [users, tickets, kycSubmissions, invoices, payments, auditLogs] = await Promise.all([
      countCol("users"),
      countCol("sos_tickets"),
      countCol("kyc_submissions"),
      countCol("invoices"),
      countCol("payments"),
      countCol("audit_logs"),
    ]);
    const report = {
      source: "LIVE_FIRESTORE",
      generatedAt: new Date().toISOString(),
      users,
      sosTickets: tickets,
      kycSubmissions,
      invoices,
      payments,
      auditLogs,
    };
    await db().collection("operational_reports").add({
      ...report,
      generatedBy: auth.uid,
      createdAt: FieldValue.serverTimestamp(),
    });
    return { ok: true, report };
  });

  return {
    createSosTicket,
    getAvailableSosTickets,
    sendTicketMessage,
    submitKycSubmission,
    createPaymentIntent,
    issueInvoice,
    generateOperationalReport,
  };
}

module.exports = { createSosWorkflowHandlers };
