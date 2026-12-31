const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { FieldValue } = require("firebase-admin/firestore");
const {
  DUPLICATE_SOS_MESSAGE_AR,
  DUPLICATE_SOS_MESSAGE_EN,
  EXCUSE_REASONS,
  COMPENSATION_TYPES,
  DEFAULT_SLA_POLICY_CONFIG,
  isStatusActiveForGuard,
  evaluateCustomerDelayState,
  resolveCancelVsArrivalRace,
  validateSlaDecision,
  generateSixDigitOtp,
  hashOtpCode,
  verifyOtpTimingSafe,
  validateWhatsAppOtpChannel,
  checkWhatsAppOtpRateLimit,
} = require("./slaEngine");
const { normalizeEgyptianPhone, buildCorrelationId } = require("./platformEngine");
const { isOwnerRole } = require("./commandEngine");
const { readWhatsAppConfig, sendWhatsAppOtpTemplate } = require("./whatsappClient");

function isValidId(id) {
  return typeof id === "string" && /^[a-zA-Z0-9_-]{1,128}$/.test(id);
}

function createSlaWorkflowHandlers({
  db,
  getCallerRole,
  isCallerOps,
  isCallerAdmin,
  writeAuditLog,
  sendSafeNotification,
}) {
  function assertSignedIn(request) {
    if (!request.auth) throw new HttpsError("unauthenticated", "Authentication required.");
    return request.auth;
  }

  function isVerifiedTech(auth) {
    return auth.token?.role === "TECHNICIAN" && auth.token?.verified === true;
  }

  async function loadSlaPolicy() {
    const snap = await db().collection("system_settings").doc("sla_policy_config").get();
    return snap.exists ? { ...DEFAULT_SLA_POLICY_CONFIG, ...snap.data() } : { ...DEFAULT_SLA_POLICY_CONFIG };
  }

  /**
   * 1. Server-side guard checked before starting a new diagnosis OR creating a new SOS ticket.
   */
  const checkActiveSosGuard = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const lockSnap = await db().collection("active_sos_locks").doc(auth.uid).get();
    if (!lockSnap.exists) {
      return { ok: true, allowed: true, activeTicketId: null, activeStatus: null };
    }
    const lockData = lockSnap.data() || {};
    const activeTicketId = lockData.activeTicketId || null;
    if (!activeTicketId) {
      return { ok: true, allowed: true, activeTicketId: null, activeStatus: null };
    }
    const ticketSnap = await db().collection("sos_tickets").doc(activeTicketId).get();
    if (!ticketSnap.exists) {
      // Stale lock cleanup happens only through authoritative server state
      await db().collection("active_sos_locks").doc(auth.uid).delete();
      return { ok: true, allowed: true, activeTicketId: null, activeStatus: null };
    }
    const ticket = ticketSnap.data() || {};
    if (!isStatusActiveForGuard(ticket.status)) {
      await db().collection("active_sos_locks").doc(auth.uid).delete();
      return { ok: true, allowed: true, activeTicketId: null, activeStatus: null };
    }
    return {
      ok: true,
      allowed: false,
      activeTicketId,
      activeStatus: ticket.status,
      messageAr: DUPLICATE_SOS_MESSAGE_AR,
      messageEn: DUPLICATE_SOS_MESSAGE_EN,
    };
  });

  /**
   * 2. Customer delay support button ("تأخر الفني؟ تواصل مع إدارة نجدة مصر").
   *    CRITICAL: Never cancels the original SOS ticket.
   */
  const reportTechnicianDelay = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = getCallerRole(auth);
    const { ticketId, problemDescription = "" } = request.data || {};
    if (!isValidId(ticketId)) {
      throw new HttpsError("invalid-argument", "Invalid ticketId.");
    }
    const safeDesc = String(problemDescription || "تأخر الفني عن الموعد المتوقع للوصول").trim().slice(0, 1000);
    const nowMs = Date.now();
    const policy = await loadSlaPolicy();

    const ticketRef = db().collection("sos_tickets").doc(ticketId);
    const caseRef = db().collection("delay_support_cases").doc(`delay_${ticketId}`);
    const escalationRef = db().collection("service_escalations").doc(`esc_delay_${ticketId}`);

    const outcome = await db().runTransaction(async (tx) => {
      const ticketSnap = await tx.get(ticketRef);
      if (!ticketSnap.exists) throw new HttpsError("not-found", "SOS ticket not found.");
      const ticket = ticketSnap.data() || {};
      if (ticket.ownerUid !== auth.uid && !isCallerOps(auth)) {
        throw new HttpsError("permission-denied", "Only the ticket owner or Ops may open a delay support case.");
      }

      const delayState = evaluateCustomerDelayState({ ticket, nowMs, slaPolicy: policy });
      const correlationId = buildCorrelationId("delay");

      // Keep SOS ticket strictly active — only stamp supportRequested flag
      tx.set(
        caseRef,
        {
          caseId: caseRef.id,
          ticketId,
          customerUid: ticket.ownerUid,
          technicianUid: ticket.assignedTechUid || null,
          technicianStatus: ticket.status,
          originalEtaMinutes: ticket.sla?.originalEtaMinutes ?? policy.defaultEtaMinutes,
          estimatedArrivalAtMs: ticket.sla?.estimatedArrivalAtMs ?? null,
          arrivalDeadlineMs: ticket.sla?.arrivalDeadlineMs ?? null,
          elapsedDelaySec: delayState.elapsedDelaySec,
          problemDescription: safeDesc,
          status: "OPEN",
          correlationId,
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

      tx.set(
        escalationRef,
        {
          escalationId: escalationRef.id,
          ticketId,
          escalationType: "TECHNICIAN_DELAY",
          escalationStatus: "NEW",
          customerUid: ticket.ownerUid,
          technicianUid: ticket.assignedTechUid || null,
          elapsedDelaySec: delayState.elapsedDelaySec,
          note: safeDesc,
          correlationId,
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

      tx.update(ticketRef, {
        "sla.delaySupportRequested": true,
        "sla.delaySupportCaseId": caseRef.id,
        updatedAt: FieldValue.serverTimestamp(),
      });

      await writeAuditLog(tx, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: "CUSTOMER_REPORTED_TECH_DELAY",
        targetPath: `sos_tickets/${ticketId}`,
        metadata: {
          caseId: caseRef.id,
          elapsedDelaySec: delayState.elapsedDelaySec,
          ticketRemainsActive: true,
        },
      });

      return {
        caseId: caseRef.id,
        escalationId: escalationRef.id,
        ticketStatus: ticket.status,
        elapsedDelaySec: delayState.elapsedDelaySec,
        technicianUid: ticket.assignedTechUid || null,
      };
    });

    if (outcome.technicianUid) {
      await sendSafeNotification({
        targetUid: outcome.technicianUid,
        title: "تنبيه متابعة من غرفة العمليات",
        body: "أبلغ العميل عن تأخر في الوصول. يرجى التواصل مع الإدارة أو تقديم عذر طارئ عند الحاجة.",
        category: "SLA",
        ticketId,
      }).catch(() => null);
    }

    return { ok: true, ticketCancelled: false, ...outcome };
  });

  /**
   * 3. Authorized administrator extends an individual SOS arrival deadline (audited & preserved).
   */
  const extendSosArrivalDeadline = onCall(async (request) => {
    const auth = assertSignedIn(request);
    if (!isCallerOps(auth) && !isCallerAdmin(auth)) {
      throw new HttpsError("permission-denied", "Ops or Admin required to extend arrival deadlines.");
    }
    const { ticketId, extendMinutes, reason = "" } = request.data || {};
    if (!isValidId(ticketId)) throw new HttpsError("invalid-argument", "Invalid ticketId.");
    const mins = Math.round(Number(extendMinutes));
    if (!Number.isFinite(mins) || mins < 5 || mins > 120) {
      throw new HttpsError("invalid-argument", "extendMinutes must be between 5 and 120.");
    }
    const safeReason = String(reason || "").trim();
    if (safeReason.length < 5) {
      throw new HttpsError("invalid-argument", "Mandatory reason (min 5 chars) required for deadline extension.");
    }

    const ticketRef = db().collection("sos_tickets").doc(ticketId);
    const nowMs = Date.now();
    const res = await db().runTransaction(async (tx) => {
      const snap = await tx.get(ticketRef);
      if (!snap.exists) throw new HttpsError("not-found", "Ticket not found.");
      const ticket = snap.data() || {};
      const currentDeadlineMs = Math.max(nowMs, Number(ticket.sla?.arrivalDeadlineMs || nowMs));
      const newDeadlineMs = currentDeadlineMs + mins * 60_000;
      const extEntry = {
        extendedByUid: auth.uid,
        extendedByRole: getCallerRole(auth),
        addedMinutes: mins,
        previousDeadlineMs: currentDeadlineMs,
        newDeadlineMs,
        reason: safeReason.slice(0, 300),
        extendedAtIso: new Date(nowMs).toISOString(),
      };

      tx.update(ticketRef, {
        "sla.arrivalDeadlineMs": newDeadlineMs,
        "sla.arrivalDeadlineIso": new Date(newDeadlineMs).toISOString(),
        "sla.activeExtension": true,
        "sla.extendedUntilMs": newDeadlineMs,
        "sla.extensions": FieldValue.arrayUnion(extEntry),
        updatedAt: FieldValue.serverTimestamp(),
      });

      await writeAuditLog(tx, {
        actorUid: auth.uid,
        actorRole: getCallerRole(auth),
        action: "EXTEND_SOS_ARRIVAL_DEADLINE",
        targetPath: `sos_tickets/${ticketId}`,
        metadata: { addedMinutes: mins, newDeadlineMs, reason: safeReason.slice(0, 200) },
      });

      return { ownerUid: ticket.ownerUid, newDeadlineMs, newDeadlineIso: new Date(newDeadlineMs).toISOString() };
    });

    await sendSafeNotification({
      targetUid: res.ownerUid,
      title: "تحديث موعد وصول الفني",
      body: `تم تمديد المهلة الرسمية للوصول بموافقة الإدارة حتى ${res.newDeadlineIso.slice(11, 16)} UTC.`,
      category: "SLA",
      ticketId,
    }).catch(() => null);

    return { ok: true, ticketId, ...res };
  });

  /**
   * 3b. Customer grants the assigned technician 5 extra minutes (max 3 times) after contact.
   *     Does NOT cancel the ticket or apply penalties automatically.
   */
  const MAX_CUSTOMER_EXTENSIONS = 3;
  const CUSTOMER_EXTENSION_MS = 5 * 60_000;
  const CUSTOMER_EXTENDABLE_STATUSES = new Set([
    "ASSIGNED",
    "ACCEPTED",
    "TECHNICIAN_ASSIGNED",
    "TECHNICIAN_ACCEPTED",
    "TECHNICIAN_EN_ROUTE",
    "WAITING_FOR_CUSTOMER",
  ]);

  const customerExtendArrivalBy5Min = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const { ticketId, reason = "منح العميل 5 دقائق إضافية بناءً على تواصل الفني" } = request.data || {};
    if (!isValidId(ticketId)) throw new HttpsError("invalid-argument", "Invalid ticketId.");

    const ticketRef = db().collection("sos_tickets").doc(ticketId);
    const nowMs = Date.now();
    const safeReason = String(reason || "منح العميل 5 دقائق إضافية").trim().slice(0, 200);

    const res = await db().runTransaction(async (tx) => {
      const snap = await tx.get(ticketRef);
      if (!snap.exists) throw new HttpsError("not-found", "SOS ticket not found.");
      const ticket = snap.data() || {};
      if (ticket.ownerUid !== auth.uid) {
        throw new HttpsError("permission-denied", "Only the customer who owns this ticket may grant extra arrival time.");
      }
      if (ticket.sla?.arrivalVerified === true) {
        throw new HttpsError("failed-precondition", "Arrival already verified; cannot extend arrival time.");
      }
      const status = String(ticket.status || "").toUpperCase();
      if (!CUSTOMER_EXTENDABLE_STATUSES.has(status)) {
        throw new HttpsError("failed-precondition", `Cannot extend arrival time while ticket status is ${status}.`);
      }
      const usedCount = Number(ticket.sla?.customerExtensionCount || 0);
      if (usedCount >= MAX_CUSTOMER_EXTENSIONS) {
        throw new HttpsError("resource-exhausted", "تم استخدام الحد الأقصى للتمديد من العميل (3 مرات).");
      }

      const previousDeadlineMs = Math.max(nowMs, Number(ticket.sla?.arrivalDeadlineMs || ticket.sla?.estimatedArrivalAtMs || nowMs));
      const newDeadlineMs = previousDeadlineMs + CUSTOMER_EXTENSION_MS;
      const newCount = usedCount + 1;
      const extEntry = {
        extendedByUid: auth.uid,
        extendedByRole: "CUSTOMER",
        addedMinutes: 5,
        previousDeadlineMs,
        newDeadlineMs,
        reason: safeReason,
        extendedAtIso: new Date(nowMs).toISOString(),
      };

      tx.update(ticketRef, {
        "sla.arrivalDeadlineMs": newDeadlineMs,
        "sla.estimatedArrivalAtMs": newDeadlineMs,
        "sla.arrivalDeadlineIso": new Date(newDeadlineMs).toISOString(),
        "sla.customerExtensionCount": newCount,
        "sla.activeExtension": true,
        "sla.extendedUntilMs": newDeadlineMs,
        "sla.extensions": FieldValue.arrayUnion(extEntry),
        updatedAt: FieldValue.serverTimestamp(),
      });

      await writeAuditLog(tx, {
        actorUid: auth.uid,
        actorRole: getCallerRole(auth),
        action: "CUSTOMER_GRANTED_5MIN_EXTENSION",
        targetPath: `sos_tickets/${ticketId}`,
        metadata: { addedMinutes: 5, newCount, maxAllowed: MAX_CUSTOMER_EXTENSIONS, newDeadlineMs },
      });

      return {
        technicianUid: ticket.assignedTechUid || null,
        newDeadlineMs,
        newDeadlineIso: new Date(newDeadlineMs).toISOString(),
        customerExtensionCount: newCount,
        remainingExtensions: MAX_CUSTOMER_EXTENSIONS - newCount,
      };
    });

    if (res.technicianUid) {
      await sendSafeNotification({
        targetUid: res.technicianUid,
        title: "العميل منحك 5 دقائق إضافية",
        body: "تم تمديد وقت الوصول 5 دقائق بموافقة العميل. يرجى التوجه للموقع بأمان وسرعة.",
        category: "SLA",
        ticketId,
      }).catch(() => null);
    }

    return { ok: true, ticketId, addedMinutes: 5, ...res };
  });

  /**
   * 4. Atomic penalty-free customer cancellation after deadline expires.
   *    Resolves race conditions with QR arrival verification inside a single Firestore transaction.
   */
  const cancelSosAfterDeadline = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = getCallerRole(auth);
    const { ticketId, reason = "TECHNICIAN_DEADLINE_EXPIRED" } = request.data || {};
    if (!isValidId(ticketId)) throw new HttpsError("invalid-argument", "Invalid ticketId.");
    const nowMs = Date.now();
    const policy = await loadSlaPolicy();

    const ticketRef = db().collection("sos_tickets").doc(ticketId);
    const lockRef = db().collection("active_sos_locks").doc(auth.uid);
    const incidentRef = db().collection("late_arrival_incidents").doc(`inc_${ticketId}`);

    const txRes = await db().runTransaction(async (tx) => {
      const [ticketSnap, incidentSnap] = await Promise.all([tx.get(ticketRef), tx.get(incidentRef)]);
      if (!ticketSnap.exists) throw new HttpsError("not-found", "Ticket not found.");
      const ticket = ticketSnap.data() || {};
      if (ticket.ownerUid !== auth.uid && !isCallerOps(auth)) {
        throw new HttpsError("permission-denied", "Only the ticket owner or Ops may cancel this ticket.");
      }

      const race = resolveCancelVsArrivalRace({ ticket, action: "CANCEL", nowMs, slaPolicy: policy });
      if (!race.ok) {
        throw new HttpsError("failed-precondition", `Cannot cancel without penalty: ${race.reason}`, {
          winner: race.winner,
          reason: race.reason,
        });
      }

      const depositAmount = Number(ticket.finance?.depositAmount || 0);
      const depositStatus = String(ticket.finance?.depositStatus || "LOCKED");
      const financialOutcome =
        depositStatus === "CAPTURED" ? "REFUND_PENDING_PROVIDER" : "DEPOSIT_RELEASED_NO_PENALTY";

      tx.update(ticketRef, {
        status: "CANCELLED",
        cancellationReason: String(reason || "TECHNICIAN_DEADLINE_EXPIRED").slice(0, 120),
        cancelledWithoutPenalty: true,
        cancellationFeeEgp: 0,
        "finance.depositStatus": financialOutcome,
        "sla.cancelledAtDeadlineExpired": true,
        updatedAt: FieldValue.serverTimestamp(),
      });

      // Atomic release of customer active-SOS lock
      tx.delete(db().collection("active_sos_locks").doc(ticket.ownerUid));
      tx.delete(db().collection("sos_waitlist").doc(ticketId));

      // Create late-arrival incident automatically for SLA review
      if (!incidentSnap.exists && ticket.assignedTechUid) {
        tx.set(incidentRef, {
          incidentId: incidentRef.id,
          ticketId,
          customerUid: ticket.ownerUid,
          technicianUid: ticket.assignedTechUid,
          originalEtaMinutes: ticket.sla?.originalEtaMinutes ?? policy.defaultEtaMinutes,
          estimatedArrivalAtMs: ticket.sla?.estimatedArrivalAtMs ?? null,
          arrivalDeadlineMs: ticket.sla?.arrivalDeadlineMs ?? null,
          actualVerifiedArrivalAtMs: null,
          extensions: ticket.sla?.extensions || [],
          cancellationFinancialOutcome: financialOutcome,
          releasedDepositEgp: depositAmount,
          excuseStatus: "NONE",
          penaltyStatus: "PENDING_REVIEW",
          recommendedPenaltyEgp: policy.standardPenaltyEgp,
          appliedPenaltyEgp: 0,
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        });
      }

      tx.set(ticketRef.collection("events").doc(), {
        fromStatus: ticket.status,
        toStatus: "CANCELLED",
        actorUid: auth.uid,
        actorRole: callerRole,
        note: `Penalty-free cancellation after deadline expired (${financialOutcome})`,
        createdAt: FieldValue.serverTimestamp(),
      });

      await writeAuditLog(tx, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: "SOS_CANCELLED_AFTER_DEADLINE_NO_PENALTY",
        targetPath: `sos_tickets/${ticketId}`,
        metadata: { financialOutcome, depositAmount, cancellationFeeEgp: 0, incidentId: incidentRef.id },
      });

      return {
        ownerUid: ticket.ownerUid,
        technicianUid: ticket.assignedTechUid || null,
        financialOutcome,
        cancellationFeeEgp: 0,
        incidentId: incidentRef.id,
      };
    });

    await Promise.all([
      sendSafeNotification({
        targetUid: txRes.ownerUid,
        title: "تم إلغاء الطلب بدون أي خصم",
        body: "تم إلغاء طلب الإغاثة لتجاوز المهلة الرسمية دون خصم أي رسوم.",
        category: "SOS",
        ticketId,
      }).catch(() => null),
      txRes.technicianUid
        ? sendSafeNotification({
            targetUid: txRes.technicianUid,
            title: "إلغاء مهمة لتجاوز المهلة",
            body: "تم إلغاء الطلب لتجاوز موعد الوصول وتم فتح سجل مراجعة SLA. يمكنك تقديم عذر طارئ من التطبيق.",
            category: "SLA",
            ticketId,
          }).catch(() => null)
        : Promise.resolve(),
    ]);

    return { ok: true, status: "CANCELLED", ...txRes };
  });

  /**
   * 5. Technician emergency excuse submission. Never automatically waives penalties!
   */
  const submitLateArrivalExcuse = onCall(async (request) => {
    const auth = assertSignedIn(request);
    if (!isVerifiedTech(auth) && !isCallerOps(auth)) {
      throw new HttpsError("permission-denied", "Verified technician required to submit an emergency excuse.");
    }
    const {
      ticketId,
      reasonCode = "OTHER_EXCEPTIONAL",
      description = "",
      evidenceRef = "",
      lat = null,
      lng = null,
    } = request.data || {};
    if (!isValidId(ticketId)) throw new HttpsError("invalid-argument", "Invalid ticketId.");
    const safeCode = String(reasonCode).toUpperCase();
    if (!EXCUSE_REASONS.includes(safeCode)) {
      throw new HttpsError("invalid-argument", "Invalid excuse reasonCode.");
    }
    const safeDesc = String(description || "").trim();
    if (safeDesc.length < 10) {
      throw new HttpsError("invalid-argument", "Detailed emergency description (min 10 chars) is required.");
    }

    const incidentRef = db().collection("late_arrival_incidents").doc(`inc_${ticketId}`);
    const ticketRef = db().collection("sos_tickets").doc(ticketId);

    const res = await db().runTransaction(async (tx) => {
      const [ticketSnap, incSnap] = await Promise.all([tx.get(ticketRef), tx.get(incidentRef)]);
      if (!ticketSnap.exists) throw new HttpsError("not-found", "Ticket not found.");
      const ticket = ticketSnap.data() || {};
      if (!isCallerOps(auth) && ticket.assignedTechUid !== auth.uid) {
        throw new HttpsError("permission-denied", "Only the assigned technician may submit an excuse for this ticket.");
      }

      const excuse = {
        reasonCode: safeCode,
        description: safeDesc.slice(0, 1000),
        evidenceRef: String(evidenceRef || "").slice(0, 300),
        lat: Number.isFinite(Number(lat)) ? Number(lat) : null,
        lng: Number.isFinite(Number(lng)) ? Number(lng) : null,
        submittedByUid: auth.uid,
        submittedAtIso: new Date().toISOString(),
      };

      if (incSnap.exists) {
        tx.update(incidentRef, {
          excuse,
          excuseStatus: "PENDING_REVIEW",
          updatedAt: FieldValue.serverTimestamp(),
        });
      } else {
        tx.set(incidentRef, {
          incidentId: incidentRef.id,
          ticketId,
          customerUid: ticket.ownerUid,
          technicianUid: ticket.assignedTechUid || auth.uid,
          originalEtaMinutes: ticket.sla?.originalEtaMinutes ?? DEFAULT_SLA_POLICY_CONFIG.defaultEtaMinutes,
          arrivalDeadlineMs: ticket.sla?.arrivalDeadlineMs ?? null,
          excuse,
          excuseStatus: "PENDING_REVIEW",
          penaltyStatus: "PENDING_REVIEW",
          appliedPenaltyEgp: 0,
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        });
      }

      await writeAuditLog(tx, {
        actorUid: auth.uid,
        actorRole: getCallerRole(auth),
        action: "TECH_SUBMITTED_LATE_EXCUSE",
        targetPath: `late_arrival_incidents/${incidentRef.id}`,
        metadata: { reasonCode: safeCode, autoWaived: false },
      });

      return { incidentId: incidentRef.id, excuseStatus: "PENDING_REVIEW", autoWaived: false };
    });

    return { ok: true, ...res };
  });

  /**
   * 6. Admin SLA Penalty, Excuse & Separate Customer Compensation Decision Center.
   *    Handles all 8 decision types with strict server caps, OWNER oversight, and immutable records.
   */
  const decideLateArrivalIncident = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = getCallerRole(auth);
    if (!isCallerOps(auth) && !isCallerAdmin(auth) && callerRole !== "FINANCE") {
      throw new HttpsError("permission-denied", "Ops, Finance, Admin, or Owner required.");
    }
    const callerIsOwner = isOwnerRole(callerRole);
    const {
      incidentId,
      decisionType,
      amountEgp = 0,
      multiplier = 1,
      compensationType = "WALLET_CREDIT",
      reason = "",
      evidenceNote = "",
    } = request.data || {};
    if (!isValidId(incidentId)) throw new HttpsError("invalid-argument", "Invalid incidentId.");

    const policy = await loadSlaPolicy();
    const check = validateSlaDecision({
      decisionType,
      amountEgp,
      multiplier,
      policy,
      callerIsOwner,
      reason,
    });
    if (!check.ok) {
      throw new HttpsError(check.requiresOwnerApproval ? "permission-denied" : "invalid-argument", check.error);
    }

    const safeCompType = COMPENSATION_TYPES.includes(String(compensationType).toUpperCase())
      ? String(compensationType).toUpperCase()
      : "WALLET_CREDIT";

    const incRef = db().collection("late_arrival_incidents").doc(incidentId);
    const result = await db().runTransaction(async (tx) => {
      const snap = await tx.get(incRef);
      if (!snap.exists) throw new HttpsError("not-found", "Incident not found.");
      const inc = snap.data() || {};

      const decisionRecord = {
        decisionType: check.decision,
        actorUid: auth.uid,
        actorRole: callerRole,
        reason: check.reason,
        evidenceNote: String(evidenceNote || "").slice(0, 500),
        computedPenaltyEgp: check.computedPenaltyEgp,
        computedCompEgp: check.computedCompEgp,
        decidedAtIso: new Date().toISOString(),
      };

      const updates = {
        decisionHistory: FieldValue.arrayUnion(decisionRecord),
        lastDecisionType: check.decision,
        updatedAt: FieldValue.serverTimestamp(),
      };

      if (check.decision === "EXCUSE_APPROVED") updates.excuseStatus = "APPROVED";
      if (check.decision === "EXCUSE_REJECTED") updates.excuseStatus = "REJECTED";
      if (check.decision === "PENALTY_WAIVED") {
        updates.penaltyStatus = "WAIVED";
        updates.appliedPenaltyEgp = 0;
      }
      if (check.decision === "PENALTY_REDUCED") {
        updates.penaltyStatus = "REDUCED";
        updates.appliedPenaltyEgp = check.computedPenaltyEgp;
      }
      if (check.decision === "PENALTY_APPLIED" || check.decision === "PENALTY_MULTIPLIED") {
        updates.penaltyStatus = check.decision === "PENALTY_MULTIPLIED" ? "MULTIPLIED" : "APPLIED";
        updates.appliedPenaltyEgp = check.computedPenaltyEgp;
        const penRef = db().collection("technician_penalties").doc();
        tx.set(penRef, {
          penaltyId: penRef.id,
          incidentId,
          ticketId: inc.ticketId,
          technicianUid: inc.technicianUid,
          amountEgp: check.computedPenaltyEgp,
          decisionType: check.decision,
          reason: check.reason,
          issuedByUid: auth.uid,
          issuedByRole: callerRole,
          status: "RECORDED",
          createdAt: FieldValue.serverTimestamp(),
        });
      }
      if (check.decision === "CUSTOMER_COMPENSATION_ISSUED") {
        const compRef = db().collection("customer_compensations").doc();
        tx.set(compRef, {
          compensationId: compRef.id,
          incidentId,
          ticketId: inc.ticketId,
          customerUid: inc.customerUid,
          compensationType: safeCompType,
          amountEgp: check.computedCompEgp,
          separateFromRefund: true,
          reason: check.reason,
          issuedByUid: auth.uid,
          issuedByRole: callerRole,
          status: "ISSUED",
          createdAt: FieldValue.serverTimestamp(),
        });
        updates.lastCompensationId = compRef.id;
      }
      if (check.decision === "CASE_ESCALATED") {
        updates.penaltyStatus = "ESCALATED";
      }

      tx.update(incRef, updates);

      await writeAuditLog(tx, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: `SLA_${check.decision}`,
        targetPath: `late_arrival_incidents/${incidentId}`,
        metadata: {
          ticketId: inc.ticketId,
          computedPenaltyEgp: check.computedPenaltyEgp,
          computedCompEgp: check.computedCompEgp,
          compensationType: safeCompType,
        },
      });

      return {
        incidentId,
        decision: check.decision,
        technicianUid: inc.technicianUid,
        customerUid: inc.customerUid,
        computedPenaltyEgp: check.computedPenaltyEgp,
        computedCompEgp: check.computedCompEgp,
      };
    });

    return { ok: true, ...result };
  });

  /**
   * 7. Versioned, audited SLA policy configuration update.
   */
  const updateSlaPolicyConfig = onCall(async (request) => {
    const auth = assertSignedIn(request);
    if (!isCallerAdmin(auth) && !isOwnerRole(getCallerRole(auth))) {
      throw new HttpsError("permission-denied", "Admin or Owner required to update SLA policy.");
    }
    const patch = request.data || {};
    const cfgRef = db().collection("system_settings").doc("sla_policy_config");
    const res = await db().runTransaction(async (tx) => {
      const snap = await tx.get(cfgRef);
      const current = snap.exists ? { ...DEFAULT_SLA_POLICY_CONFIG, ...snap.data() } : { ...DEFAULT_SLA_POLICY_CONFIG };
      const nextVersion = Number(current.version || 1) + 1;
      const next = {
        ...current,
        defaultEtaMinutes: Math.max(5, Math.min(180, Math.round(Number(patch.defaultEtaMinutes ?? current.defaultEtaMinutes)))),
        gracePeriodMinutes: Math.max(0, Math.min(90, Math.round(Number(patch.gracePeriodMinutes ?? current.gracePeriodMinutes)))),
        delaySupportThresholdMinutes: Math.max(1, Math.min(180, Math.round(Number(patch.delaySupportThresholdMinutes ?? current.delaySupportThresholdMinutes)))),
        standardPenaltyEgp: Math.max(0, Math.min(500, Math.round(Number(patch.standardPenaltyEgp ?? current.standardPenaltyEgp)))),
        maxPenaltyEgp: Math.max(0, Math.min(2000, Math.round(Number(patch.maxPenaltyEgp ?? current.maxPenaltyEgp)))),
        maxPenaltyMultiplier: Math.max(1, Math.min(5, Number(patch.maxPenaltyMultiplier ?? current.maxPenaltyMultiplier))),
        maxCustomerCompensationEgp: Math.max(0, Math.min(2000, Math.round(Number(patch.maxCustomerCompensationEgp ?? current.maxCustomerCompensationEgp)))),
        highValueApprovalThresholdEgp: Math.max(50, Math.min(2000, Math.round(Number(patch.highValueApprovalThresholdEgp ?? current.highValueApprovalThresholdEgp)))),
        version: nextVersion,
        updatedByUid: auth.uid,
        updatedAt: FieldValue.serverTimestamp(),
      };
      tx.set(cfgRef, next);
      tx.set(db().collection("config_versions").doc(`sla_policy_config_v${nextVersion}`), {
        settingId: "sla_policy_config",
        version: nextVersion,
        snapshot: next,
        updatedByUid: auth.uid,
        createdAt: FieldValue.serverTimestamp(),
      });
      await writeAuditLog(tx, {
        actorUid: auth.uid,
        actorRole: getCallerRole(auth),
        action: "UPDATE_SLA_POLICY_CONFIG",
        targetPath: "system_settings/sla_policy_config",
        metadata: { version: nextVersion },
      });
      return { version: nextVersion, config: next };
    });
    return { ok: true, ...res };
  });

  /**
   * 8. WhatsApp-ONLY OTP Request (NO SMS fallback, NO Email OTP fallback).
   *    Fails closed with WHATSAPP_BUSINESS_API_NOT_CONFIGURED when env secrets are absent.
   */
  const requestWhatsAppOtp = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const { rawPhone, purpose = "PHONE_VERIFICATION", channel = "WHATSAPP" } = request.data || {};
    const chanCheck = validateWhatsAppOtpChannel(channel);
    if (!chanCheck.ok) {
      throw new HttpsError("invalid-argument", chanCheck.error);
    }
    const e164 = normalizeEgyptianPhone(rawPhone);
    if (!e164) {
      throw new HttpsError("invalid-argument", "Invalid Egyptian mobile number.");
    }
    const safePurpose = ["PHONE_VERIFICATION", "ACCOUNT_LINKING"].includes(String(purpose).toUpperCase())
      ? String(purpose).toUpperCase()
      : "PHONE_VERIFICATION";

    const waCfg = readWhatsAppConfig();
    if (!waCfg.configured) {
      return {
        ok: false,
        status: "WHATSAPP_BUSINESS_API_NOT_CONFIGURED",
        channel: "WHATSAPP",
        fallbackAllowed: false,
        messageAr: "خدمة التحقق عبر واتساب الرسمي غير مفعّلة حالياً. يرجى المحاولة لاحقاً (لا يوجد إرسال عبر SMS أو البريد).",
        messageEn: "Official WhatsApp OTP delivery is not configured right now. Please try again later (no SMS or email fallback).",
      };
    }

    const policy = await loadSlaPolicy();
    const challengeRef = db().collection("whatsapp_otp_challenges").doc(`${auth.uid}_${safePurpose}`);
    const nowMs = Date.now();
    const snap = await challengeRef.get();
    if (snap.exists) {
      const rate = checkWhatsAppOtpRateLimit({
        lastSentAtMs: Number(snap.data().lastSentAtMs || 0),
        cooldownSec: Number(policy.whatsappOtpResendCooldownSec || 60),
        nowMs,
      });
      if (!rate.ok) {
        throw new HttpsError("resource-exhausted", `Please wait ${rate.retryAfterSec}s before requesting a new WhatsApp OTP.`);
      }
    }

    const otp = generateSixDigitOtp();
    const { salt, hash } = hashOtpCode(otp);
    const expiresAtMs = nowMs + Number(policy.whatsappOtpExpirySec || 300) * 1000;

    await challengeRef.set({
      uid: auth.uid,
      e164,
      purpose: safePurpose,
      channel: "WHATSAPP",
      otpSalt: salt,
      otpHash: hash,
      attempts: 0,
      maxAttempts: Number(policy.whatsappOtpMaxAttempts || 5),
      used: false,
      lastSentAtMs: nowMs,
      expiresAtMs,
      createdAt: FieldValue.serverTimestamp(),
    });

    const auditBatch = db().batch();
    await writeAuditLog(auditBatch, {
      actorUid: auth.uid,
      actorRole: getCallerRole(auth),
      action: "WHATSAPP_OTP_REQUESTED",
      targetPath: `whatsapp_otp_challenges/${challengeRef.id}`,
      metadata: { purpose: safePurpose, channel: "WHATSAPP", plaintextStored: false },
    });
    await auditBatch.commit().catch(() => null);

    const delivery = await sendWhatsAppOtpTemplate({
      recipientE164: e164,
      otpCode: otp,
    });
    if (!delivery.ok) {
      await challengeRef.update({ deliveryStatus: delivery.status, used: true }).catch(() => null);
      return {
        ok: false,
        status: delivery.status,
        retryable: Boolean(delivery.retryable),
        channel: "WHATSAPP",
        fallbackAllowed: false,
        messageAr: delivery.retryable
          ? "تعذر الإرسال عبر واتساب حالياً بسبب عطل مؤقت لدى المزوّد. يرجى المحاولة بعد قليل (لا يوجد SMS بديل)."
          : "تعذر إرسال رمز التحقق عبر واتساب الرسمي. تحقق من الرقم وحاول لاحقاً.",
      };
    }

    await challengeRef.update({
      deliveryStatus: "SENT",
      providerMessageId: delivery.providerMessageId || null,
    }).catch(() => null);

    return {
      ok: true,
      status: "WHATSAPP_OTP_SENT",
      channel: "WHATSAPP",
      expiresAtMs,
      fallbackAllowed: false,
    };
  });

  /**
   * 9. WhatsApp-ONLY OTP Verification (timing-safe salted hash check, expiry, lockout, single-use).
   */
  const verifyWhatsAppOtp = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const { code, purpose = "PHONE_VERIFICATION" } = request.data || {};
    const safeCode = String(code || "").trim();
    if (!/^[0-9]{6}$/.test(safeCode)) {
      throw new HttpsError("invalid-argument", "Invalid 6-digit OTP format.");
    }
    const safePurpose = ["PHONE_VERIFICATION", "ACCOUNT_LINKING"].includes(String(purpose).toUpperCase())
      ? String(purpose).toUpperCase()
      : "PHONE_VERIFICATION";

    const challengeRef = db().collection("whatsapp_otp_challenges").doc(`${auth.uid}_${safePurpose}`);
    const nowMs = Date.now();
    const res = await db().runTransaction(async (tx) => {
      const snap = await tx.get(challengeRef);
      if (!snap.exists) throw new HttpsError("not-found", "No active WhatsApp OTP challenge found.");
      const data = snap.data() || {};
      if (data.used === true) throw new HttpsError("failed-precondition", "OTP already used.");
      if (nowMs > Number(data.expiresAtMs || 0)) throw new HttpsError("deadline-exceeded", "OTP expired.");
      const attempts = Number(data.attempts || 0);
      const maxAttempts = Number(data.maxAttempts || 5);
      if (attempts >= maxAttempts) throw new HttpsError("failed-precondition", "OTP locked due to too many attempts.");

      const ok = verifyOtpTimingSafe(safeCode, data.otpSalt, data.otpHash);
      if (!ok) {
        tx.update(challengeRef, { attempts: attempts + 1 });
        return { verified: false, remainingAttempts: Math.max(0, maxAttempts - attempts - 1) };
      }

      tx.update(challengeRef, { used: true, verifiedAt: FieldValue.serverTimestamp() });
      tx.set(
        db().collection("users").doc(auth.uid),
        {
          phoneVerifiedViaWhatsApp: true,
          verifiedPhoneE164: data.e164,
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
      await writeAuditLog(tx, {
        actorUid: auth.uid,
        actorRole: getCallerRole(auth),
        action: "WHATSAPP_OTP_VERIFIED",
        targetPath: `users/${auth.uid}`,
        metadata: { purpose: safePurpose, channel: "WHATSAPP" },
      });
      return { verified: true, remainingAttempts: maxAttempts - attempts };
    });

    return { ok: res.verified, ...res };
  });

  /**
   * 10. Read-only Admin SLA dashboard summary (overdue tickets, open delay cases, incidents).
   */
  const listSlaIncidents = onCall(async (request) => {
    const auth = assertSignedIn(request);
    if (!isCallerOps(auth) && !isCallerAdmin(auth) && getCallerRole(auth) !== "FINANCE") {
      throw new HttpsError("permission-denied", "Ops, Finance, or Admin required.");
    }
    const [incSnap, delaySnap, compSnap, penSnap] = await Promise.all([
      db().collection("late_arrival_incidents").limit(50).get(),
      db().collection("delay_support_cases").limit(50).get(),
      db().collection("customer_compensations").limit(50).get(),
      db().collection("technician_penalties").limit(50).get(),
    ]);
    return {
      ok: true,
      incidents: incSnap.docs.map((d) => ({ id: d.id, ...d.data() })),
      delaySupportCases: delaySnap.docs.map((d) => ({ id: d.id, ...d.data() })),
      compensations: compSnap.docs.map((d) => ({ id: d.id, ...d.data() })),
      penalties: penSnap.docs.map((d) => ({ id: d.id, ...d.data() })),
    };
  });

  return {
    checkActiveSosGuard,
    reportTechnicianDelay,
    extendSosArrivalDeadline,
    customerExtendArrivalBy5Min,
    cancelSosAfterDeadline,
    submitLateArrivalExcuse,
    decideLateArrivalIncident,
    updateSlaPolicyConfig,
    requestWhatsAppOtp,
    verifyWhatsAppOtp,
    listSlaIncidents,
  };
}

module.exports = { createSlaWorkflowHandlers };
