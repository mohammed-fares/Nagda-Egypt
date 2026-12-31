const { onCall, onRequest, HttpsError } = require("firebase-functions/v2/https");
const admin = require("firebase-admin");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const {
  publishToMetaAds,
  publishToGoogleAds,
  publishToTikTokAds,
} = require("./marketingDispatcher");
const { canAssignTechnicianToTicket, shouldLockOtpAttempts, MAX_OTP_FAILED_ATTEMPTS } = require("./sosEngine");
const { createSosWorkflowHandlers } = require("./sosWorkflow");
const { isTerminalSosStatus, buildCorrelationId } = require("./platformEngine");
const { createPlatformControlHandlers } = require("./platformControl");
const { createSimulationCenterHandlers } = require("./simulationCenter");
const {
  DEFAULT_SLA_POLICY_CONFIG,
  computeArrivalDeadline,
  resolveCancelVsArrivalRace,
} = require("./slaEngine");
const { createSlaWorkflowHandlers } = require("./slaWorkflow");
const { readWhatsAppConfig } = require("./whatsappClient");
const {
  readPaymobConfig,
  verifyPaymobHmac,
  classifyPaymobTransaction,
  canApplyPaymobStatusTransition,
} = require("./paymobClient");
const { createWhatsAppAuthHandlers } = require("./whatsappAuth");

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc";
const INITIAL_ADMIN_EMAIL = "mf.z.hussein.pal@gmail.com";

const ALLOWED_ROLES = new Set([
  "CUSTOMER",
  "TECHNICIAN",
  "MERCHANT",
  "SUPPORT",
  "OPERATIONS",
  "FINANCE",
  "REVIEWER",
  "ADMIN",
  "SUPER_ADMIN",
  "OWNER",
  "EXECUTIVE_MANAGER",
  "DEPARTMENT_MANAGER",
  "EMPLOYEE",
  "AI_AGENT",
  "AUDITOR",
  "CONTENT_MANAGER",
]);

const VALID_KYC_STATUSES = new Set([
  "PENDING",
  "UNDER_REVIEW",
  "VERIFIED",
  "REJECTED",
  "SUSPENDED",
]);

const SOS_TRANSITIONS = {
  NEW: new Set(["SEARCHING", "WAITING", "CANCELLED", "EXPIRED"]),
  EMERGENCY_TRIGGERED: new Set(["SEARCHING", "SEARCHING_TECH", "WAITING", "CANCELLED", "EXPIRED"]),
  SEARCHING: new Set(["WAITING", "ASSIGNED", "CANCELLED", "EXPIRED", "REJECTED"]),
  SEARCHING_TECH: new Set(["WAITING", "ASSIGNED", "CANCELLED", "EXPIRED", "REJECTED"]),
  WAITING: new Set(["SEARCHING", "ASSIGNED", "CANCELLED", "EXPIRED"]),
  ASSIGNED: new Set(["ACCEPTED", "REJECTED", "CANCELLED", "SEARCHING", "WAITING"]),
  ACCEPTED: new Set(["ARRIVED", "CANCELLED", "SEARCHING"]),
  ARRIVED: new Set(["IN_PROGRESS", "COMPLETED", "CANCELLED"]),
  IN_PROGRESS: new Set(["COMPLETED", "CANCELLED"]),
  COMPLETED: new Set(),
  REJECTED: new Set(),
  CANCELLED: new Set(),
  EXPIRED: new Set(),
};

const OTP_REDACT_REGEX = /\b\d{4,6}\b/g;

function db() {
  return getFirestore(DATABASE_ID);
}

function assertSignedIn(request) {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  return request.auth;
}

function getCallerRole(auth) {
  const token = auth.token || {};
  if (
    token.role === "OWNER" ||
    (token.email_verified === true &&
      typeof token.email === "string" &&
      token.email.toLowerCase() === INITIAL_ADMIN_EMAIL.toLowerCase())
  ) {
    return "OWNER";
  }
  if (token.role === "SUPER_ADMIN") {
    return "SUPER_ADMIN";
  }
  if (token.admin === true || token.role === "ADMIN") {
    return "ADMIN";
  }
  return typeof token.role === "string" && ALLOWED_ROLES.has(token.role)
    ? token.role
    : "CUSTOMER";
}

function isCallerAdmin(auth) {
  const role = getCallerRole(auth);
  return (
    role === "OWNER" ||
    role === "SUPER_ADMIN" ||
    role === "EXECUTIVE_MANAGER" ||
    role === "ADMIN"
  );
}

function isCallerOps(auth) {
  const role = getCallerRole(auth);
  return (
    role === "OPERATIONS" ||
    role === "DEPARTMENT_MANAGER" ||
    role === "EXECUTIVE_MANAGER" ||
    role === "ADMIN" ||
    role === "SUPER_ADMIN" ||
    role === "OWNER"
  );
}

function isCallerReviewer(auth) {
  const role = getCallerRole(auth);
  return (
    role === "REVIEWER" ||
    role === "AUDITOR" ||
    role === "EXECUTIVE_MANAGER" ||
    role === "ADMIN" ||
    role === "SUPER_ADMIN" ||
    role === "OWNER"
  );
}

function isValidId(id) {
  return typeof id === "string" && /^[a-zA-Z0-9_-]{1,128}$/.test(id);
}

function sanitizePushText(text) {
  return String(text || "").replace(OTP_REDACT_REGEX, "••••").trim().slice(0, 180);
}

async function writeAuditLog(writer, { actorUid, actorRole, action, targetPath, metadata = {} }) {
  const ref = db().collection("audit_logs").doc();
  const payload = {
    actorUid: String(actorUid || "system"),
    actorRole: String(actorRole || "SYSTEM"),
    action: String(action || "UNKNOWN").slice(0, 80),
    targetPath: String(targetPath || "").slice(0, 200),
    metadata,
    createdAt: FieldValue.serverTimestamp(),
  };
  if (writer && typeof writer.set === "function") {
    writer.set(ref, payload);
  } else {
    await ref.set(payload);
  }
  return ref.id;
}

async function sendSafeNotification({
  targetUid,
  title,
  body,
  category = "ORDER",
  ticketId = "",
  eventId = "",
  commandType = "",
  commandId = "",
}) {
  if (!isValidId(targetUid)) return { sent: 0 };
  const safeTitle = sanitizePushText(title);
  const safeBody = sanitizePushText(body);

  // Persist in-app notification inbox record
  await db()
    .collection("users")
    .doc(targetUid)
    .collection("notifications")
    .add({
      title: safeTitle,
      body: safeBody,
      category: String(category).toUpperCase().slice(0, 20),
      ticketId: ticketId ? String(ticketId).slice(0, 128) : null,
      read: false,
      createdAt: FieldValue.serverTimestamp(),
    });

  // Load FCM tokens for user
  const devSnap = await db()
    .collection("users")
    .doc(targetUid)
    .collection("devices")
    .get();
  if (devSnap.empty) return { sent: 0 };

  const tokenDocs = [];
  devSnap.forEach((doc) => {
    const token = doc.data()?.token;
    if (typeof token === "string" && token.length >= 16) {
      tokenDocs.push({ id: doc.id, token });
    }
  });
  if (tokenDocs.length === 0) return { sent: 0 };

  const dataPayload = {
    category: String(category).toUpperCase().slice(0, 20),
    ticketId: String(ticketId || "").slice(0, 128),
    eventId: String(eventId || "").slice(0, 128),
  };
  if (commandType) dataPayload.commandType = String(commandType).toUpperCase().slice(0, 40);
  if (commandId) dataPayload.commandId = String(commandId).slice(0, 128);

  const resp = await admin.messaging().sendEachForMulticast({
    tokens: tokenDocs.map((d) => d.token),
    notification: { title: safeTitle, body: safeBody },
    data: dataPayload,
    android: {
      priority: category === "SOS" || category === "URGENT" || category === "COMMAND" ? "high" : "normal",
    },
  });

  // Clean up invalid/unregistered tokens
  const cleanup = [];
  resp.responses.forEach((r, idx) => {
    if (!r.success) {
      const code = r.error?.code || "";
      if (
        code === "messaging/registration-token-not-registered" ||
        code === "messaging/invalid-registration-token"
      ) {
        cleanup.push(
          db()
            .collection("users")
            .doc(targetUid)
            .collection("devices")
            .doc(tokenDocs[idx].id)
            .delete()
        );
      }
    }
  });
  if (cleanup.length > 0) await Promise.allSettled(cleanup);

  return { sent: resp.successCount, failed: resp.failureCount };
}

/**
 * 1. Assign verified RBAC role claims across all 9 platform roles.
 *    Only ADMIN/SUPER_ADMIN (or verified owner email) may assign roles;
 *    only SUPER_ADMIN may grant ADMIN or SUPER_ADMIN.
 */
exports.assignUserRole = onCall(async (request) => {
  const auth = assertSignedIn(request);
  const callerRole = getCallerRole(auth);
  if (!isCallerAdmin(auth)) {
    throw new HttpsError("permission-denied", "Admin privileges required.");
  }

  const { targetUid, role, verified = false, kycStatus } = request.data || {};
  if (!isValidId(targetUid)) {
    throw new HttpsError("invalid-argument", "Invalid targetUid.");
  }
  if (!ALLOWED_ROLES.has(role)) {
    throw new HttpsError("invalid-argument", "Invalid role.");
  }
  const highPrivilegeRoles = new Set(["OWNER", "SUPER_ADMIN", "EXECUTIVE_MANAGER", "ADMIN"]);
  if (highPrivilegeRoles.has(role) && callerRole !== "OWNER" && callerRole !== "SUPER_ADMIN") {
    throw new HttpsError(
      "permission-denied",
      "Only OWNER or SUPER_ADMIN may grant executive or admin roles."
    );
  }

  const claims = {
    role,
    admin: role === "OWNER" || role === "SUPER_ADMIN" || role === "ADMIN",
    verified: Boolean(verified),
  };
  await admin.auth().setCustomUserClaims(targetUid, claims);

  const updates = {
    preferredRole: role,
    updatedAt: FieldValue.serverTimestamp(),
  };
  if (VALID_KYC_STATUSES.has(kycStatus)) {
    updates.kycStatus = kycStatus;
  }
  await db().collection("users").doc(targetUid).set(updates, { merge: true });

  await writeAuditLog(null, {
    actorUid: auth.uid,
    actorRole: callerRole,
    action: "ASSIGN_USER_ROLE",
    targetPath: `users/${targetUid}`,
    metadata: { role, verified: Boolean(verified), kycStatus: kycStatus || null },
  });

  return { ok: true, targetUid, role, verified: Boolean(verified) };
});

/**
 * 2. Review & approve/reject/suspend KYC for technicians and merchants.
 */
exports.reviewKycDocument = onCall(async (request) => {
  const auth = assertSignedIn(request);
  if (!isCallerReviewer(auth)) {
    throw new HttpsError("permission-denied", "Reviewer or Admin privileges required.");
  }
  const { targetUid, kycStatus, note = "" } = request.data || {};
  if (!isValidId(targetUid) || !VALID_KYC_STATUSES.has(kycStatus)) {
    throw new HttpsError("invalid-argument", "Invalid targetUid or kycStatus.");
  }

  const userRecord = await admin.auth().getUser(targetUid);
  const currentClaims = userRecord.customClaims || {};
  const nextClaims = {
    ...currentClaims,
    verified: kycStatus === "VERIFIED",
  };
  await admin.auth().setCustomUserClaims(targetUid, nextClaims);

  await db().collection("users").doc(targetUid).set(
    {
      kycStatus,
      updatedAt: FieldValue.serverTimestamp(),
    },
    { merge: true }
  );

  await writeAuditLog(null, {
    actorUid: auth.uid,
    actorRole: getCallerRole(auth),
    action: "REVIEW_KYC",
    targetPath: `users/${targetUid}`,
    metadata: { kycStatus, note: String(note || "").slice(0, 200) },
  });

  await sendSafeNotification({
    targetUid,
    title: "تحديث حالة التوثيق",
    body:
      kycStatus === "VERIFIED"
        ? "تم توثيق حسابك بنجاح ويمكنك الآن استقبال الطلبات."
        : "تم تحديث حالة مراجعة مستنداتك داخل نجدة مصر.",
    category: "ORDER",
  });

  return { ok: true, targetUid, kycStatus };
});

/**
 * 3. Unified SOS Ticket state machine transition with audit trail & FCM push notifications.
 */
exports.transitionSosTicket = onCall(async (request) => {
  const auth = assertSignedIn(request);
  const callerRole = getCallerRole(auth);
  const { ticketId, nextStatus, assignedTechUid, note = "" } = request.data || {};

  if (!isValidId(ticketId)) {
    throw new HttpsError("invalid-argument", "Invalid ticketId.");
  }
  const targetStatus = String(nextStatus || "").toUpperCase();
  if (!SOS_TRANSITIONS[targetStatus]) {
    throw new HttpsError("invalid-argument", "Unsupported SOS status.");
  }

  const isTech = auth.token?.role === "TECHNICIAN" && auth.token?.verified === true;
  const ticketRef = db().collection("sos_tickets").doc(ticketId);

  const txResult = await db().runTransaction(async (tx) => {
    const snap = await tx.get(ticketRef);
    if (!snap.exists) throw new HttpsError("not-found", "Ticket not found.");
    const ticket = snap.data();
    const fromStatus = ticket.status;

    const allowedNext = SOS_TRANSITIONS[fromStatus] || new Set();
    if (!allowedNext.has(targetStatus)) {
      throw new HttpsError(
        "failed-precondition",
        `Transition from ${fromStatus} to ${targetStatus} is not permitted.`
      );
    }

    const isOwner = ticket.ownerUid === auth.uid;
    const isAssignedTech = isTech && ticket.assignedTechUid === auth.uid;
    const correlationId = buildCorrelationId("sos_tr");

    // Authorization matrix per transition
    let permitted = false;
    if (isCallerOps(auth)) permitted = true;
    else if (isOwner && targetStatus === "CANCELLED" && ["NEW", "SEARCHING", "WAITING", "EMERGENCY_TRIGGERED", "SEARCHING_TECH"].includes(fromStatus)) permitted = true;
    else if (isTech && targetStatus === "ASSIGNED" && ["SEARCHING", "SEARCHING_TECH", "WAITING"].includes(fromStatus)) permitted = true;
    else if (isAssignedTech && ["ACCEPTED", "REJECTED", "IN_PROGRESS", "COMPLETED"].includes(targetStatus)) permitted = true;

    if (!permitted) {
      throw new HttpsError("permission-denied", "You are not authorized for this ticket transition.");
    }

    const updates = {
      status: targetStatus,
      updatedAt: FieldValue.serverTimestamp(),
    };
    if (targetStatus === "ASSIGNED") {
      const assignCheck = canAssignTechnicianToTicket(ticket, auth.uid, isCallerOps(auth));
      if (!assignCheck.ok) {
        throw new HttpsError(
          "failed-precondition",
          `Cannot assign ticket: ${assignCheck.reason}`
        );
      }
      updates.assignedTechUid = isCallerOps(auth) && isValidId(assignedTechUid) ? assignedTechUid : auth.uid;
      if (!ticket.sla?.arrivalDeadlineMs) {
        const slaSnap = await tx.get(db().collection("system_settings").doc("sla_policy_config"));
        const slaPolicy = slaSnap.exists
          ? { ...DEFAULT_SLA_POLICY_CONFIG, ...slaSnap.data() }
          : DEFAULT_SLA_POLICY_CONFIG;
        const deadline = computeArrivalDeadline({
          assignedAtMs: Date.now(),
          etaMinutes: slaPolicy.defaultEtaMinutes,
          gracePeriodMinutes: slaPolicy.gracePeriodMinutes,
        });
        updates.sla = {
          ...deadline,
          policyVersion: Number(slaPolicy.version || 1),
          arrivalVerified: false,
          activeExtension: false,
          extensions: [],
        };
      }
    }
    if (targetStatus === "REJECTED" && fromStatus === "ASSIGNED") {
      updates.assignedTechUid = null;
    }

    tx.update(ticketRef, updates);

    // Sync central waitlist and release single-active-SOS lock on terminal states
    const lockRef = db().collection("active_sos_locks").doc(ticket.ownerUid);
    const waitlistRef = db().collection("sos_waitlist").doc(ticketId);
    if (isTerminalSosStatus(targetStatus)) {
      tx.delete(lockRef);
      tx.delete(waitlistRef);
    } else if (targetStatus === "WAITING") {
      tx.set(
        waitlistRef,
        {
          ticketId,
          ownerUid: ticket.ownerUid,
          district: ticket.location?.address || "القاهرة الكبرى",
          category: ticket.diagnosis?.category || "عطل عام",
          status: "WAITING",
          correlationId,
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
      tx.set(lockRef, { activeTicketId: ticketId, status: "WAITING", ownerUid: ticket.ownerUid, correlationId }, { merge: true });
    } else if (fromStatus === "WAITING" && targetStatus === "ASSIGNED") {
      tx.delete(waitlistRef);
      tx.set(lockRef, { activeTicketId: ticketId, status: "ASSIGNED", ownerUid: ticket.ownerUid, correlationId }, { merge: true });
    }

    const eventRef = ticketRef.collection("events").doc();
    tx.set(eventRef, {
      fromStatus,
      toStatus: targetStatus,
      actorUid: auth.uid,
      actorRole: callerRole,
      note: String(note || "").slice(0, 200),
      correlationId,
      createdAt: FieldValue.serverTimestamp(),
    });

    await writeAuditLog(tx, {
      actorUid: auth.uid,
      actorRole: callerRole,
      action: "SOS_TRANSITION",
      targetPath: `sos_tickets/${ticketId}`,
      metadata: { fromStatus, toStatus: targetStatus, assignedTechUid: updates.assignedTechUid ?? ticket.assignedTechUid ?? null, correlationId },
    });

    return {
      eventId: eventRef.id,
      ownerUid: ticket.ownerUid,
      assignedTechUid: updates.assignedTechUid ?? ticket.assignedTechUid ?? null,
      fromStatus,
      toStatus: targetStatus,
      correlationId,
    };
  });

  // Notify customer safely (never send OTP/PII/financial data in push text)
  await sendSafeNotification({
    targetUid: txResult.ownerUid,
    title: "تحديث بلاغ الاستغاثة",
    body: `تم تحديث حالة طلبك إلى: ${txResult.toStatus}`,
    category: "SOS",
    ticketId,
    eventId: txResult.eventId,
  });

  if (txResult.assignedTechUid && txResult.assignedTechUid !== auth.uid) {
    await sendSafeNotification({
      targetUid: txResult.assignedTechUid,
      title: "مهمة استغاثة محدثة",
      body: `حالة المهمة الآن: ${txResult.toStatus}`,
      category: "SOS",
      ticketId,
      eventId: txResult.eventId,
    });
  }

  return { ok: true, ...txResult };
});

/**
 * 4. Verify arrival OTP read ONLY from isolated secrets/arrival subcollection,
 *    verify assignedTechUid match, enforce idempotency, release deposit & write audit log.
 */
exports.verifyArrivalAndReleaseDeposit = onCall(async (request) => {
  const auth = assertSignedIn(request);
  const callerRole = getCallerRole(auth);
  const { ticketId, enteredOtp } = request.data || {};
  if (!isValidId(ticketId)) {
    throw new HttpsError("invalid-argument", "Invalid ticketId.");
  }
  if (typeof enteredOtp !== "string" || !/^[0-9]{4}$/.test(enteredOtp.trim())) {
    throw new HttpsError("invalid-argument", "Invalid 4-digit OTP.");
  }

  const callerIsAdmin = isCallerAdmin(auth);
  const callerIsVerifiedTech =
    auth.token?.role === "TECHNICIAN" && auth.token?.verified === true;
  if (!callerIsAdmin && !callerIsVerifiedTech) {
    throw new HttpsError("permission-denied", "Verified technician or admin required.");
  }

  const ticketRef = db().collection("sos_tickets").doc(ticketId);
  const secretRef = ticketRef.collection("secrets").doc("arrival");

  const result = await db().runTransaction(async (tx) => {
    const [ticketSnap, secretSnap] = await Promise.all([tx.get(ticketRef), tx.get(secretRef)]);
    if (!ticketSnap.exists) {
      throw new HttpsError("not-found", "Ticket not found.");
    }
    const ticket = ticketSnap.data();
    if (!callerIsAdmin && ticket.assignedTechUid !== auth.uid) {
      throw new HttpsError("permission-denied", "Only the assigned technician may confirm arrival.");
    }

    const finance = ticket.finance || {};
    if (finance.depositStatus !== "LOCKED") {
      throw new HttpsError("failed-precondition", "Deposit is already processed.");
    }
    if (!["ASSIGNED", "ACCEPTED", "SEARCHING_TECH"].includes(ticket.status)) {
      throw new HttpsError("failed-precondition", "Ticket is not awaiting arrival.");
    }

    const secretData = secretSnap.exists ? secretSnap.data() : {};
    const failedAttempts = Number(secretData.otpFailedAttempts || 0);
    if (shouldLockOtpAttempts(failedAttempts)) {
      throw new HttpsError(
        "failed-precondition",
        `Arrival OTP locked after ${MAX_OTP_FAILED_ATTEMPTS} failed attempts. Escalate to operations.`
      );
    }

    const storedOtp = secretSnap.exists ? secretData.arrivalOtp : finance.arrivalOtp;
    if (!storedOtp || String(storedOtp) !== enteredOtp.trim()) {
      const nextFailed = failedAttempts + 1;
      if (secretSnap.exists) {
        tx.update(secretRef, {
          otpFailedAttempts: nextFailed,
          lastFailedOtpAt: FieldValue.serverTimestamp(),
        });
      }
      await writeAuditLog(tx, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: shouldLockOtpAttempts(nextFailed) ? "ARRIVAL_OTP_LOCKED" : "ARRIVAL_OTP_FAILED",
        targetPath: `sos_tickets/${ticketId}`,
        metadata: { failedAttempts: nextFailed },
      });
      return { verified: false, locked: shouldLockOtpAttempts(nextFailed) };
    }

    const depositAmount = Number.isInteger(finance.depositAmount) ? finance.depositAmount : 0;
    const targetTechUid = ticket.assignedTechUid || auth.uid;
    const userRef = depositAmount > 0 && isValidId(targetTechUid) ? db().collection("users").doc(targetTechUid) : null;
    const ledgerRef = userRef ? userRef.collection("walletTransactions").doc(`escrow_${ticketId}`) : null;
    const existingLedger = ledgerRef ? await tx.get(ledgerRef) : null;

    const race = resolveCancelVsArrivalRace({ ticket, action: "VERIFY_ARRIVAL" });
    if (!race.ok) {
      throw new HttpsError("failed-precondition", `Cannot verify arrival: ${race.reason}`, {
        winner: race.winner,
      });
    }

    tx.update(ticketRef, {
      status: "ARRIVED",
      "finance.depositStatus": "RELEASED",
      "sla.arrivalVerified": true,
      "sla.actualVerifiedArrivalAtMs": Date.now(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    if (userRef && ledgerRef && existingLedger && !existingLedger.exists) {
      tx.set(ledgerRef, {
        title: `تحرير عربون وصول البلاغ #${ticketId.slice(-6)}`,
        amountEgp: depositAmount,
        txType: "ESCROW_RELEASE",
        referenceId: ticketId,
        createdAt: FieldValue.serverTimestamp(),
      });
      tx.set(
        userRef,
        {
          walletBalanceEgp: FieldValue.increment(depositAmount),
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    }

    const eventRef = ticketRef.collection("events").doc();
    tx.set(eventRef, {
      fromStatus: ticket.status,
      toStatus: "ARRIVED",
      actorUid: auth.uid,
      actorRole: callerRole,
      note: "Arrival OTP verified server-side",
      createdAt: FieldValue.serverTimestamp(),
    });

    await writeAuditLog(tx, {
      actorUid: auth.uid,
      actorRole: callerRole,
      action: "ARRIVAL_OTP_VERIFIED_RELEASE",
      targetPath: `sos_tickets/${ticketId}`,
      metadata: { releasedEgp: depositAmount, targetTechUid },
    });

    return { verified: true, releasedEgp: depositAmount, ownerUid: ticket.ownerUid };
  });

  if (result.verified && result.ownerUid) {
    await sendSafeNotification({
      targetUid: result.ownerUid,
      title: "تم تأكيد وصول الفني",
      body: "تم التحقق من وصول الفني بنجاح وبدء خدمة الإنقاذ.",
      category: "SOS",
      ticketId,
    });
  }

  return { verified: result.verified, releasedEgp: result.releasedEgp || 0 };
});

/**
 * 5. Idempotent server-validated withdrawal request.
 *    Always remains PENDING_PAYOUT_PROVIDER until a live gateway webhook settles transfer.
 */
exports.requestWalletWithdrawal = onCall(async (request) => {
  const auth = assertSignedIn(request);
  const { amountEgp, methodLabel, idempotencyKey } = request.data || {};
  const amount = Number(amountEgp);
  if (!Number.isInteger(amount) || amount < 50 || amount > 100000) {
    throw new HttpsError("invalid-argument", "Withdrawal amount must be an integer between 50 and 100000 EGP.");
  }
  const safeMethod = String(methodLabel || "").trim().slice(0, 60);
  if (!safeMethod) {
    throw new HttpsError("invalid-argument", "Valid payout method is required.");
  }
  const safeKey = isValidId(idempotencyKey) ? idempotencyKey : `wd_${Date.now()}`;

  const userRef = db().collection("users").doc(auth.uid);
  const ledgerRef = userRef.collection("walletTransactions").doc(safeKey);

  const txResult = await db().runTransaction(async (tx) => {
    const [userSnap, existingTxSnap] = await Promise.all([tx.get(userRef), tx.get(ledgerRef)]);
    if (existingTxSnap.exists) {
      return { ok: true, referenceId: safeKey, status: "PENDING_PAYOUT_PROVIDER", deduplicated: true };
    }
    if (!userSnap.exists) {
      throw new HttpsError("not-found", "User profile not found.");
    }
    const balance = Number(userSnap.data().walletBalanceEgp || 0);
    if (balance < amount) {
      throw new HttpsError("failed-precondition", "Insufficient wallet balance.");
    }
    tx.update(userRef, {
      walletBalanceEgp: FieldValue.increment(-amount),
      updatedAt: FieldValue.serverTimestamp(),
    });
    tx.set(ledgerRef, {
      title: `طلب سحب إلى ${safeMethod} (بانتظار بوابة الصرف)`,
      amountEgp: -amount,
      txType: "WITHDRAW",
      referenceId: safeKey,
      payoutStatus: "PENDING_PAYOUT_PROVIDER",
      createdAt: FieldValue.serverTimestamp(),
    });

    await writeAuditLog(tx, {
      actorUid: auth.uid,
      actorRole: getCallerRole(auth),
      action: "REQUEST_WALLET_WITHDRAWAL",
      targetPath: `users/${auth.uid}/walletTransactions/${safeKey}`,
      metadata: { amountEgp: amount, methodLabel: safeMethod, status: "PENDING_PAYOUT_PROVIDER" },
    });

    return { ok: true, referenceId: safeKey, status: "PENDING_PAYOUT_PROVIDER", deduplicated: false };
  });

  await sendSafeNotification({
    targetUid: auth.uid,
    title: "تم استلام طلب السحب",
    body: "طلب السحب قيد المراجعة بانتظار تأكيد مزوّد الدفع الإلكتروني.",
    category: "WALLET",
  });

  return txResult;
});

/**
 * 6. Register or refresh FCM device token via callable function (for Web Admin / clients).
 */
exports.registerDeviceToken = onCall(async (request) => {
  const auth = assertSignedIn(request);
  const { deviceId, token, platform = "WEB" } = request.data || {};
  if (!isValidId(deviceId) || typeof token !== "string" || token.length < 16 || token.length > 4096) {
    throw new HttpsError("invalid-argument", "Invalid deviceId or FCM token.");
  }
  const safePlatform = ["ANDROID", "IOS", "WEB"].includes(String(platform).toUpperCase())
    ? String(platform).toUpperCase()
    : "WEB";

  await db()
    .collection("users")
    .doc(auth.uid)
    .collection("devices")
    .doc(deviceId)
    .set({
      token,
      platform: safePlatform,
      role: getCallerRole(auth),
      updatedAt: FieldValue.serverTimestamp(),
    });

  return { ok: true, deviceId, platform: safePlatform };
});

/**
 * 7. Public Website Contact Inquiry ingestion endpoint (no direct public Firestore writes).
 */
exports.submitContactInquiry = onRequest({ cors: true }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ ok: false, error: "Method not allowed" });
    return;
  }
  try {
    const body = req.body || {};
    const name = String(body.name || "").trim().slice(0, 100);
    const email = String(body.email || "").trim().slice(0, 120);
    const phone = String(body.phone || "").trim().slice(0, 30);
    const topic = String(body.topic || "GENERAL").trim().slice(0, 60);
    const message = String(body.message || "").trim().slice(0, 2000);

    if (name.length < 2 || !email.includes("@") || message.length < 10) {
      res.status(400).json({ ok: false, error: "Please provide valid name, email, and message." });
      return;
    }

    const ref = await db().collection("contact_inquiries").add({
      name,
      email,
      phone,
      topic,
      message,
      status: "NEW",
      createdAt: FieldValue.serverTimestamp(),
    });
    res.status(201).json({ ok: true, inquiryId: ref.id });
  } catch (err) {
    res.status(500).json({ ok: false, error: "Unable to record inquiry right now." });
  }
});

/**
 * 8. Admin-only marketing campaign dispatcher returning honest provider readiness status.
 */
exports.dispatchMarketingCampaign = onCall(async (request) => {
  const auth = assertSignedIn(request);
  if (!isCallerAdmin(auth)) {
    throw new HttpsError("permission-denied", "Admin privileges required.");
  }
  const { platform, topic, targetSegment } = request.data || {};
  const payload = { topic: String(topic || ""), targetSegment: String(targetSegment || "CAIRO") };

  await writeAuditLog(null, {
    actorUid: auth.uid,
    actorRole: getCallerRole(auth),
    action: "DISPATCH_MARKETING_CAMPAIGN",
    targetPath: `marketing/${String(platform || "").toUpperCase()}`,
    metadata: payload,
  });

  switch (String(platform || "").toUpperCase()) {
    case "META":
      return publishToMetaAds(payload);
    case "GOOGLE":
      return publishToGoogleAds(payload);
    case "TIKTOK":
      return publishToTikTokAds(payload);
    default:
      throw new HttpsError("invalid-argument", "Unsupported platform. Use META, GOOGLE, or TIKTOK.");
  }
});

// 9–19. Executive Command Center & Multi-Agent Orchestration Handlers
const { createCommandCenterHandlers } = require("./commandCenter");
const commandCenterHandlers = createCommandCenterHandlers({
  db,
  getCallerRole,
  writeAuditLog,
  sendSafeNotification,
});

exports.bootstrapCommandCenter = commandCenterHandlers.bootstrapCommandCenter;
exports.submitExecutiveCommand = commandCenterHandlers.submitExecutiveCommand;
exports.transitionWorkflowTask = commandCenterHandlers.transitionWorkflowTask;
exports.decideApprovalRequest = commandCenterHandlers.decideApprovalRequest;
exports.upsertOrgUnit = commandCenterHandlers.upsertOrgUnit;
exports.sendDeviceCommand = commandCenterHandlers.sendDeviceCommand;
exports.updateRemoteConfig = commandCenterHandlers.updateRemoteConfig;
exports.createContentDraft = commandCenterHandlers.createContentDraft;
exports.createRiskCase = commandCenterHandlers.createRiskCase;
exports.getCommandCenterMetrics = commandCenterHandlers.getCommandCenterMetrics;
exports.checkSocialOAuthReadiness = commandCenterHandlers.checkSocialOAuthReadiness;

// 20–26. Unified SOS, Shared Ticket Chat, KYC Submission, Payments & Operational Reports
const sosWorkflowHandlers = createSosWorkflowHandlers({
  db,
  getCallerRole,
  isCallerOps,
  isCallerAdmin,
  writeAuditLog,
  sendSafeNotification,
});

exports.createSosTicket = sosWorkflowHandlers.createSosTicket;
exports.getAvailableSosTickets = sosWorkflowHandlers.getAvailableSosTickets;
exports.sendTicketMessage = sosWorkflowHandlers.sendTicketMessage;
exports.submitKycSubmission = sosWorkflowHandlers.submitKycSubmission;
exports.createPaymentIntent = sosWorkflowHandlers.createPaymentIntent;
exports.issueInvoice = sosWorkflowHandlers.issueInvoice;
exports.generateOperationalReport = sosWorkflowHandlers.generateOperationalReport;

// 27–35. Centralized Platform Control, Phone Identity, Waitlist, Pricing, Inventory, Brand & Sandbox
const platformControlHandlers = createPlatformControlHandlers({
  db,
  getCallerRole,
  isCallerAdmin,
  isCallerOps,
  writeAuditLog,
});

exports.reservePhoneIdentity = platformControlHandlers.reservePhoneIdentity;
exports.updateTechnicianAvailability = platformControlHandlers.updateTechnicianAvailability;
exports.createMerchantOrderAtomic = platformControlHandlers.createMerchantOrderAtomic;
exports.updateDispatchConfig = platformControlHandlers.updateDispatchConfig;
exports.updatePricingConfig = platformControlHandlers.updatePricingConfig;
exports.updateBrandConfig = platformControlHandlers.updateBrandConfig;
exports.manageVirtualAccount = platformControlHandlers.manageVirtualAccount;
exports.runSimulationScenario = platformControlHandlers.runSimulationScenario;
exports.getPlatformHealthSummary = platformControlHandlers.getPlatformHealthSummary;

// 36–41. Central Virtual Users Control Center, Simulation Scenarios, Operations Escalations & Demand Gaps
const simulationCenterHandlers = createSimulationCenterHandlers({
  db,
  getCallerRole,
  isCallerAdmin,
  isCallerOps,
  writeAuditLog,
});

exports.manageVirtualUserLifecycle = simulationCenterHandlers.manageVirtualUserLifecycle;
exports.upsertSimulationScenario = simulationCenterHandlers.upsertSimulationScenario;
exports.executeSimulationScenario = simulationCenterHandlers.executeSimulationScenario;
exports.manageServiceEscalation = simulationCenterHandlers.manageServiceEscalation;
exports.recordDemandGap = simulationCenterHandlers.recordDemandGap;
exports.getSimulationDashboardSummary = simulationCenterHandlers.getSimulationDashboardSummary;

// 42–51. SOS Duplicate Guard, SLA Deadlines, Delay Support, Penalty-Free Cancel, Penalties, Compensations & WhatsApp-Only OTP
const slaWorkflowHandlers = createSlaWorkflowHandlers({
  db,
  getCallerRole,
  isCallerOps,
  isCallerAdmin,
  writeAuditLog,
  sendSafeNotification,
});

exports.checkActiveSosGuard = slaWorkflowHandlers.checkActiveSosGuard;
exports.reportTechnicianDelay = slaWorkflowHandlers.reportTechnicianDelay;
exports.extendSosArrivalDeadline = slaWorkflowHandlers.extendSosArrivalDeadline;
exports.customerExtendArrivalBy5Min = slaWorkflowHandlers.customerExtendArrivalBy5Min;
exports.cancelSosAfterDeadline = slaWorkflowHandlers.cancelSosAfterDeadline;
exports.submitLateArrivalExcuse = slaWorkflowHandlers.submitLateArrivalExcuse;
exports.decideLateArrivalIncident = slaWorkflowHandlers.decideLateArrivalIncident;
exports.updateSlaPolicyConfig = slaWorkflowHandlers.updateSlaPolicyConfig;
exports.requestWhatsAppOtp = slaWorkflowHandlers.requestWhatsAppOtp;
exports.verifyWhatsAppOtp = slaWorkflowHandlers.verifyWhatsAppOtp;
exports.listSlaIncidents = slaWorkflowHandlers.listSlaIncidents;

// 52. Paymob Sandbox/Production HMAC-Verified Webhook (idempotent, fail-closed)
exports.paymobWebhook = onRequest({ cors: false }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ ok: false, error: "Method not allowed" });
    return;
  }
  const cfg = readPaymobConfig();
  if (!cfg.configured) {
    res.status(503).json({ ok: false, status: "PAYMOB_NOT_CONFIGURED", mode: cfg.mode });
    return;
  }

  const receivedHmac = String(req.query?.hmac || req.headers["x-paymob-hmac"] || "").trim();
  const txObj = req.body?.obj || req.body;
  if (!verifyPaymobHmac({ txObj, receivedHmac, hmacSecret: cfg.hmacSecret })) {
    res.status(401).json({ ok: false, error: "INVALID_HMAC_SIGNATURE" });
    return;
  }

  const event = classifyPaymobTransaction(txObj);
  if (!event.merchantOrderId || !isValidId(event.merchantOrderId)) {
    res.status(400).json({ ok: false, error: "MISSING_OR_INVALID_MERCHANT_ORDER_ID" });
    return;
  }

  const payRef = db().collection("payments").doc(event.merchantOrderId);
  try {
    const result = await db().runTransaction(async (tx) => {
      const snap = await tx.get(payRef);
      if (!snap.exists) {
        return { ok: false, statusCode: 404, error: "PAYMENT_NOT_FOUND" };
      }
      const pay = snap.data() || {};
      if (Number.isInteger(pay.amountEgp) && event.amountEgp > 0 && pay.amountEgp !== event.amountEgp) {
        return { ok: false, statusCode: 409, error: "AMOUNT_MISMATCH" };
      }

      const tr = canApplyPaymobStatusTransition(pay.status || "PENDING_PROVIDER", event.status);
      if (!tr.ok) {
        return { ok: false, statusCode: 409, error: tr.reason };
      }
      if (tr.deduplicated) {
        return { ok: true, statusCode: 200, deduplicated: true, status: tr.nextStatus };
      }

      tx.update(payRef, {
        status: tr.nextStatus,
        providerMode: cfg.mode,
        providerTransactionId: event.transactionId,
        webhookVerifiedAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });

      if (pay.ticketId && isValidId(pay.ticketId)) {
        const ticketRef = db().collection("sos_tickets").doc(pay.ticketId);
        if (tr.nextStatus === "CAPTURED") {
          tx.update(ticketRef, { "finance.depositStatus": "CAPTURED", updatedAt: FieldValue.serverTimestamp() });
        } else if (tr.nextStatus === "REFUNDED" || tr.nextStatus === "VOIDED") {
          tx.update(ticketRef, {
            "finance.depositStatus": tr.nextStatus === "REFUNDED" ? "REFUNDED" : "VOIDED",
            updatedAt: FieldValue.serverTimestamp(),
          });
        }
      }

      await writeAuditLog(tx, {
        actorUid: "paymob_webhook",
        actorRole: "SYSTEM",
        action: `PAYMOB_WEBHOOK_${tr.nextStatus}`,
        targetPath: `payments/${payRef.id}`,
        metadata: {
          mode: cfg.mode,
          transactionId: event.transactionId,
          amountEgp: event.amountEgp,
        },
      });

      return { ok: true, statusCode: 200, deduplicated: false, status: tr.nextStatus };
    });

    res.status(result.statusCode).json(result);
  } catch (_) {
    res.status(500).json({ ok: false, error: "WEBHOOK_PROCESSING_FAILED" });
  }
});

// 53. Read-only Ops/Admin external integration readiness check (booleans only; never returns secrets)
exports.getIntegrationReadinessStatus = onCall(async (request) => {
  const auth = assertSignedIn(request);
  if (!isCallerOps(auth) && !isCallerAdmin(auth)) {
    throw new HttpsError("permission-denied", "Ops or Admin privileges required.");
  }
  const wa = readWhatsAppConfig();
  const pm = readPaymobConfig();
  return {
    ok: true,
    checkedAtIso: new Date().toISOString(),
    databaseId: DATABASE_ID,
    whatsappBusiness: {
      configured: wa.configured,
      templateName: wa.templateName,
      templateLang: wa.templateLang,
    },
    paymob: {
      configured: pm.configured,
      mode: pm.mode,
    },
    legacyPaymentFlagPresent: Boolean(process.env.PAYMENT_PROVIDER_API_KEY),
  };
});

// 54–56. Standalone WhatsApp-OTP Auth (Custom Token, zero Google/Apple prerequisite) & Safe Profile Completion
const whatsappAuthHandlers = createWhatsAppAuthHandlers({
  db,
  getCallerRole,
  writeAuditLog,
});

exports.requestWhatsAppAuthOtp = whatsappAuthHandlers.requestWhatsAppAuthOtp;
exports.verifyWhatsAppAuthOtp = whatsappAuthHandlers.verifyWhatsAppAuthOtp;
exports.completeAccountProfileAfterAuth = whatsappAuthHandlers.completeAccountProfileAfterAuth;
