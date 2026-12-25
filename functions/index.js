const { onCall, HttpsError } = require("firebase-functions/v2/https");
const admin = require("firebase-admin");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const {
  publishToMetaAds,
  publishToGoogleAds,
  publishToTikTokAds,
} = require("./marketingDispatcher");

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc";
const INITIAL_ADMIN_EMAIL = "mf.z.hussein.pal@gmail.com";
const ALLOWED_ROLES = new Set(["CUSTOMER", "TECHNICIAN", "MERCHANT", "ADMIN"]);

function db() {
  return getFirestore(DATABASE_ID);
}

function assertSignedIn(request) {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Authentication is required.");
  }
  return request.auth;
}

function isCallerAdmin(auth) {
  const token = auth.token || {};
  return (
    token.admin === true ||
    token.role === "ADMIN" ||
    (token.email_verified === true &&
      typeof token.email === "string" &&
      token.email.toLowerCase() === INITIAL_ADMIN_EMAIL.toLowerCase())
  );
}

/**
 * Assign verified role claims (CUSTOMER, TECHNICIAN, MERCHANT, ADMIN).
 * Caller must already hold verified ADMIN privileges or be the verified initial owner email.
 */
exports.assignUserRole = onCall(async (request) => {
  const auth = assertSignedIn(request);
  if (!isCallerAdmin(auth)) {
    throw new HttpsError("permission-denied", "Admin privileges required.");
  }

  const { targetUid, role, verified = false, kycStatus } = request.data || {};
  if (typeof targetUid !== "string" || targetUid.length < 1 || targetUid.length > 128) {
    throw new HttpsError("invalid-argument", "Invalid targetUid.");
  }
  if (!ALLOWED_ROLES.has(role)) {
    throw new HttpsError("invalid-argument", "Invalid role.");
  }

  const claims = {
    role,
    admin: role === "ADMIN",
    verified: Boolean(verified),
  };
  await admin.auth().setCustomUserClaims(targetUid, claims);

  const updates = {
    preferredRole: role,
    updatedAt: FieldValue.serverTimestamp(),
  };
  if (kycStatus === "PENDING" || kycStatus === "UNDER_REVIEW" || kycStatus === "VERIFIED") {
    updates.kycStatus = kycStatus;
  }
  await db().collection("users").doc(targetUid).set(updates, { merge: true });

  return { ok: true, targetUid, role, verified: Boolean(verified) };
});

/**
 * Verify technician arrival OTP server-side and atomically release the ticket deposit
 * plus record an immutable ledger entry.
 */
exports.verifyArrivalAndReleaseDeposit = onCall(async (request) => {
  const auth = assertSignedIn(request);
  const { ticketId, enteredOtp } = request.data || {};
  if (typeof ticketId !== "string" || !/^[a-zA-Z0-9_-]{1,128}$/.test(ticketId)) {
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
  const result = await db().runTransaction(async (tx) => {
    const snap = await tx.get(ticketRef);
    if (!snap.exists) {
      throw new HttpsError("not-found", "Ticket not found.");
    }
    const ticket = snap.data();
    const finance = ticket.finance || {};
    if (finance.depositStatus !== "LOCKED") {
      throw new HttpsError("failed-precondition", "Deposit is already processed.");
    }
    if (ticket.status !== "ASSIGNED" && ticket.status !== "SEARCHING_TECH") {
      throw new HttpsError("failed-precondition", "Ticket is not awaiting arrival.");
    }
    if (String(finance.arrivalOtp) !== enteredOtp.trim()) {
      return { verified: false };
    }

    const depositAmount = Number.isInteger(finance.depositAmount) ? finance.depositAmount : 0;
    tx.update(ticketRef, {
      status: "ARRIVED",
      "finance.depositStatus": "RELEASED",
      updatedAt: FieldValue.serverTimestamp(),
    });

    if (depositAmount > 0) {
      const userRef = db().collection("users").doc(auth.uid);
      const ledgerRef = userRef.collection("walletTransactions").doc();
      tx.set(ledgerRef, {
        title: `تحرير عربون وصول البلاغ #${ticketId.slice(-6)}`,
        amountEgp: depositAmount,
        txType: "ESCROW_RELEASE",
        referenceId: ticketId,
        createdAt: FieldValue.serverTimestamp(),
      });
      tx.update(userRef, {
        walletBalanceEgp: FieldValue.increment(depositAmount),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    return { verified: true, releasedEgp: depositAmount };
  });

  return result;
});

/**
 * Record a server-validated withdrawal request inside a transaction.
 * Funds stay marked PENDING_PAYOUT_PROVIDER until a live payment gateway webhook confirms transfer.
 */
exports.requestWalletWithdrawal = onCall(async (request) => {
  const auth = assertSignedIn(request);
  const { amountEgp, methodLabel } = request.data || {};
  const amount = Number(amountEgp);
  if (!Number.isInteger(amount) || amount < 50 || amount > 100000) {
    throw new HttpsError("invalid-argument", "Withdrawal amount must be an integer between 50 and 100000 EGP.");
  }
  const safeMethod = String(methodLabel || "").trim().slice(0, 60);
  if (!safeMethod) {
    throw new HttpsError("invalid-argument", "Valid payout method is required.");
  }

  const userRef = db().collection("users").doc(auth.uid);
  const txId = `wd_${Date.now()}`;
  await db().runTransaction(async (tx) => {
    const snap = await tx.get(userRef);
    if (!snap.exists) {
      throw new HttpsError("not-found", "User profile not found.");
    }
    const balance = Number(snap.data().walletBalanceEgp || 0);
    if (balance < amount) {
      throw new HttpsError("failed-precondition", "Insufficient wallet balance.");
    }
    tx.update(userRef, {
      walletBalanceEgp: FieldValue.increment(-amount),
      updatedAt: FieldValue.serverTimestamp(),
    });
    const ledgerRef = userRef.collection("walletTransactions").doc(txId);
    tx.set(ledgerRef, {
      title: `طلب سحب إلى ${safeMethod} (بانتظار بوابة الصرف)`,
      amountEgp: -amount,
      txType: "WITHDRAW",
      referenceId: txId,
      createdAt: FieldValue.serverTimestamp(),
    });
  });

  return { ok: true, referenceId: txId, status: "PENDING_PAYOUT_PROVIDER" };
});

/**
 * Admin-only marketing campaign dispatcher returning honest provider readiness status.
 */
exports.dispatchMarketingCampaign = onCall(async (request) => {
  const auth = assertSignedIn(request);
  if (!isCallerAdmin(auth)) {
    throw new HttpsError("permission-denied", "Admin privileges required.");
  }
  const { platform, topic, targetSegment } = request.data || {};
  const payload = { topic: String(topic || ""), targetSegment: String(targetSegment || "CAIRO") };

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
