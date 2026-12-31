/**
 * Independent WhatsApp-Only OTP Registration & Sign-In Handlers (Custom Token Auth).
 * Allows completely new users to register and authenticate with ONLY a phone number
 * + Meta WhatsApp Business OTP — zero Google or Apple prerequisite, zero SMS/Email OTP.
 */

const crypto = require("crypto");
const admin = require("firebase-admin");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { FieldValue } = require("firebase-admin/firestore");

const {
  normalizeInternationalPhone,
  phoneIdentityDocId,
  phoneRateLimitDocId,
  checkAuthOtpRateLimit,
  validateRegistrationIntent,
  resolveWhatsAppAccountAction,
} = require("./authEngine");
const {
  generateSixDigitOtp,
  hashOtpCode,
  verifyOtpTimingSafe,
  validateWhatsAppOtpChannel,
  DEFAULT_SLA_POLICY_CONFIG,
} = require("./slaEngine");
const { readWhatsAppConfig, sendWhatsAppOtpTemplate } = require("./whatsappClient");

function createWhatsAppAuthHandlers({ db, getCallerRole, writeAuditLog }) {
  /**
   * 54. Request WhatsApp OTP for independent REGISTER or SIGN_IN (no prior Google/Apple sign-in required).
   * Strictly rate-limited by phone hash (60s cooldown + 5/hour max), salted scrypt hash only.
   */
  const requestWhatsAppAuthOtp = onCall(async (request) => {
    const {
      rawPhone,
      countryCode = "+20",
      mode = "REGISTER",
      fullName = "",
      requestedRole = "CUSTOMER",
      channel = "WHATSAPP",
    } = request.data || {};

    const chanCheck = validateWhatsAppOtpChannel(channel);
    if (!chanCheck.ok) {
      throw new HttpsError("invalid-argument", chanCheck.error);
    }

    const e164 = normalizeInternationalPhone(rawPhone, countryCode);
    if (!e164) {
      throw new HttpsError(
        "invalid-argument",
        "Invalid mobile phone number for the selected country code."
      );
    }

    const intent = validateRegistrationIntent({ mode, fullName, requestedRole });
    if (!intent.ok) {
      throw new HttpsError("invalid-argument", intent.error);
    }

    // Fail early on duplicate registration or missing account before sending an OTP message
    const phoneRef = db().collection("phone_identities").doc(phoneIdentityDocId(e164));
    const phoneSnap = await phoneRef.get();
    if (intent.mode === "REGISTER" && phoneSnap.exists) {
      throw new HttpsError(
        "already-exists",
        "هذا الرقم مسجّل بالفعل. يرجى استخدام خيار تسجيل الدخول."
      );
    }
    if (intent.mode === "SIGN_IN" && !phoneSnap.exists) {
      throw new HttpsError(
        "not-found",
        "لا يوجد حساب مسجّل بهذا الرقم. يرجى إنشاء حساب جديد."
      );
    }

    const waCfg = readWhatsAppConfig();
    if (!waCfg.configured) {
      return {
        ok: false,
        status: "WHATSAPP_BUSINESS_API_NOT_CONFIGURED",
        channel: "WHATSAPP",
        fallbackAllowed: false,
        messageAr:
          "خدمة التحقق عبر واتساب الرسمي غير مفعّلة حالياً (بانتظار إعداد بيانات Meta WhatsApp Business على الخادم). يمكنك المتابعة عبر البريد الإلكتروني أو Google أو Apple.",
        messageEn:
          "Official WhatsApp OTP delivery is not configured on the server yet. You can register using Email/Password, Google, or Apple.",
      };
    }

    const nowMs = Date.now();
    const rateRef = db().collection("whatsapp_otp_challenges").doc(`rate_${phoneRateLimitDocId(e164)}`);
    const challengeId = `auth_${crypto.randomBytes(16).toString("hex")}`;
    const challengeRef = db().collection("whatsapp_otp_challenges").doc(challengeId);

    const otp = generateSixDigitOtp();
    const { salt, hash } = hashOtpCode(otp);
    const expiresAtMs = nowMs + DEFAULT_SLA_POLICY_CONFIG.whatsappOtpExpirySec * 1000;

    await db().runTransaction(async (tx) => {
      const rateSnap = await tx.get(rateRef);
      const rateData = rateSnap.exists ? rateSnap.data() || {} : {};
      const limitCheck = checkAuthOtpRateLimit({
        lastSentAtMs: Number(rateData.lastSentAtMs || 0),
        cooldownSec: DEFAULT_SLA_POLICY_CONFIG.whatsappOtpResendCooldownSec,
        hourlyCount: Number(rateData.hourlyCount || 0),
        hourlyWindowStartMs: Number(rateData.hourlyWindowStartMs || 0),
        maxPerHour: 5,
        nowMs,
      });
      if (!limitCheck.ok) {
        const msg =
          limitCheck.reason === "HOURLY_LIMIT"
            ? `تم تجاوز الحد الأقصى للطلبات. يرجى الانتظار ${Math.ceil(limitCheck.retryAfterSec / 60)} دقيقة.`
            : `يرجى الانتظار ${limitCheck.retryAfterSec} ثانية قبل طلب رمز جديد.`;
        throw new HttpsError("resource-exhausted", msg);
      }

      tx.set(
        rateRef,
        {
          lastSentAtMs: nowMs,
          hourlyCount: limitCheck.nextHourlyCount,
          hourlyWindowStartMs: limitCheck.nextWindowStartMs,
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

      tx.set(challengeRef, {
        challengeId,
        e164,
        mode: intent.mode,
        fullName: intent.fullName,
        requestedRole: intent.accountRole,
        purpose: "STANDALONE_AUTH",
        channel: "WHATSAPP",
        otpSalt: salt,
        otpHash: hash,
        attempts: 0,
        maxAttempts: DEFAULT_SLA_POLICY_CONFIG.whatsappOtpMaxAttempts,
        used: false,
        expiresAtMs,
        createdAt: FieldValue.serverTimestamp(),
      });
    });

    const delivery = await sendWhatsAppOtpTemplate({
      recipientE164: e164,
      otpCode: otp,
    });

    if (!delivery.ok) {
      await challengeRef.update({ used: true, deliveryStatus: delivery.status }).catch(() => null);
      return {
        ok: false,
        status: delivery.status,
        retryable: Boolean(delivery.retryable),
        channel: "WHATSAPP",
        fallbackAllowed: false,
        messageAr: delivery.retryable
          ? "تعذر إرسال رمز التحقق عبر واتساب حالياً بسبب عطل مؤقت لدى المزوّد. حاول بعد قليل."
          : "تعذر إرسال رمز التحقق عبر واتساب الرسمي. تحقق من صحة الرقم وحاول لاحقاً.",
        messageEn: delivery.retryable
          ? "Temporary WhatsApp provider outage. Please retry shortly (no SMS/Email OTP fallback)."
          : "Could not deliver the WhatsApp OTP. Verify the number and try again.",
      };
    }

    await challengeRef
      .update({
        deliveryStatus: "SENT",
        providerMessageId: delivery.providerMessageId || null,
      })
      .catch(() => null);

    return {
      ok: true,
      status: "WHATSAPP_OTP_SENT",
      channel: "WHATSAPP",
      challengeId,
      e164,
      mode: intent.mode,
      expiresAtMs,
      resendCooldownSec: DEFAULT_SLA_POLICY_CONFIG.whatsappOtpResendCooldownSec,
      fallbackAllowed: false,
    };
  });

  /**
   * 55. Verify standalone WhatsApp OTP and mint a Firebase Custom Token.
   * Creates a real Firebase Auth account on REGISTER (without Google or Apple),
   * or signs into the existing mapped UID on SIGN_IN without overwriting data.
   */
  const verifyWhatsAppAuthOtp = onCall(async (request) => {
    const {
      challengeId,
      code,
      storeName = "",
      commercialReg = "",
      taxNumber = "",
    } = request.data || {};

    const safeChallengeId = String(challengeId || "").trim();
    const safeCode = String(code || "").trim();
    if (!/^auth_[0-9a-f]{32}$/.test(safeChallengeId)) {
      throw new HttpsError("invalid-argument", "Invalid OTP challenge identifier.");
    }
    if (!/^[0-9]{6}$/.test(safeCode)) {
      throw new HttpsError("invalid-argument", "Invalid 6-digit OTP code format.");
    }

    const challengeRef = db().collection("whatsapp_otp_challenges").doc(safeChallengeId);
    const nowMs = Date.now();

    // Step 1: Atomically verify challenge, prevent replay, enforce lockout
    const verifiedChallenge = await db().runTransaction(async (tx) => {
      const snap = await tx.get(challengeRef);
      if (!snap.exists) {
        throw new HttpsError("not-found", "رمز التحقق غير موجود أو منتهي الصلاحية.");
      }
      const data = snap.data() || {};
      if (data.purpose !== "STANDALONE_AUTH") {
        throw new HttpsError("failed-precondition", "Invalid challenge type.");
      }
      if (data.used === true) {
        throw new HttpsError("failed-precondition", "تم استخدام هذا الرمز بالفعل. يرجى طلب رمز جديد.");
      }
      if (nowMs > Number(data.expiresAtMs || 0)) {
        tx.update(challengeRef, { used: true, expiredAtMs: nowMs });
        throw new HttpsError("deadline-exceeded", "انتهت صلاحية رمز التحقق. يرجى طلب رمز جديد.");
      }
      const attempts = Number(data.attempts || 0);
      const maxAttempts = Number(data.maxAttempts || 5);
      if (attempts >= maxAttempts) {
        throw new HttpsError("failed-precondition", "تم إيقاف الرمز لتجاوز الحد الأقصى للمحاولات.");
      }

      const match = verifyOtpTimingSafe(safeCode, data.otpSalt, data.otpHash);
      if (!match) {
        const nextAttempts = attempts + 1;
        tx.update(challengeRef, {
          attempts: nextAttempts,
          ...(nextAttempts >= maxAttempts ? { used: true, lockedAtMs: nowMs } : {}),
        });
        return {
          ok: false,
          remainingAttempts: Math.max(0, maxAttempts - nextAttempts),
        };
      }

      tx.update(challengeRef, {
        used: true,
        verifiedAt: FieldValue.serverTimestamp(),
      });
      return {
        ok: true,
        e164: data.e164,
        mode: data.mode,
        fullName: data.fullName || "",
        requestedRole: data.requestedRole || "CUSTOMER",
      };
    });

    if (!verifiedChallenge.ok) {
      return {
        ok: false,
        verified: false,
        remainingAttempts: verifiedChallenge.remainingAttempts,
        messageAr:
          verifiedChallenge.remainingAttempts > 0
            ? `رمز التحقق غير صحيح. المحاولات المتبقية: ${verifiedChallenge.remainingAttempts}`
            : "تم إيقاف رمز التحقق لتجاوز الحد الأقصى للمحاولات. يرجى طلب رمز جديد.",
        messageEn:
          verifiedChallenge.remainingAttempts > 0
            ? `Incorrect OTP code. Remaining attempts: ${verifiedChallenge.remainingAttempts}`
            : "OTP locked due to too many attempts. Please request a new code.",
      };
    }

    const { e164, mode, fullName, requestedRole } = verifiedChallenge;
    const phoneRef = db().collection("phone_identities").doc(phoneIdentityDocId(e164));
    const phoneSnap = await phoneRef.get();

    let existingAuthUser = null;
    try {
      existingAuthUser = await admin.auth().getUserByPhoneNumber(e164);
    } catch (err) {
      if (err?.code !== "auth/user-not-found") {
        throw new HttpsError("internal", "Could not verify phone identity in Firebase Auth.");
      }
    }

    const resolution = resolveWhatsAppAccountAction({
      mode,
      phoneIdentityExists: phoneSnap.exists,
      authUserExists: Boolean(existingAuthUser),
    });

    if (!resolution.ok) {
      const msgMap = {
        PHONE_ALREADY_REGISTERED: "هذا الرقم مسجّل بالفعل بحساب قائم. يرجى تسجيل الدخول بدلاً من إنشاء حساب جديد.",
        PHONE_ALREADY_IN_USE_CONFLICT: "هذا الرقم مستخدم بالفعل في نظام المصادقة. يرجى تسجيل الدخول أو التواصل مع الدعم لمنع تكرار الحسابات.",
        ACCOUNT_NOT_FOUND: "لا يوجد حساب مرتبط بهذا الرقم. يرجى إنشاء حساب جديد.",
      };
      throw new HttpsError(resolution.code, msgMap[resolution.reason] || "Account conflict.");
    }

    let uid = "";
    let isNewUser = false;

    if (resolution.action === "CREATE_NEW_ACCOUNT") {
      isNewUser = true;
      const created = await admin.auth().createUser({
        phoneNumber: e164,
        displayName: fullName || "عميل نجدة مصر",
      });
      uid = created.uid;

      try {
        await db().runTransaction(async (tx) => {
          const checkSnap = await tx.get(phoneRef);
          if (checkSnap.exists) {
            throw new HttpsError("already-exists", "Phone number was registered concurrently.");
          }
          tx.set(phoneRef, {
            e164,
            uid,
            accountRole: requestedRole,
            verifiedViaWhatsApp: true,
            createdAt: FieldValue.serverTimestamp(),
            updatedAt: FieldValue.serverTimestamp(),
          });

          const safeProfile = {
            userId: uid,
            displayName: (fullName || "عميل نجدة مصر").slice(0, 80),
            phone: e164,
            phoneNormalized: e164,
            verifiedPhoneE164: e164,
            phoneVerifiedViaWhatsApp: true,
            district: "مدينة نصر",
            preferredRole: requestedRole,
            rating: 0,
            cancellationCount: 0,
            kycStatus: "PENDING",
            subscriptionTier: "NONE",
            walletBalanceEgp: 0,
            authMethods: ["whatsapp_otp"],
            createdAt: FieldValue.serverTimestamp(),
            updatedAt: FieldValue.serverTimestamp(),
          };
          if (requestedRole === "MERCHANT" && String(storeName || "").trim()) {
            safeProfile.storeName = String(storeName).trim().slice(0, 80);
            if (String(commercialReg || "").trim()) {
              safeProfile.commercialReg = String(commercialReg).trim().slice(0, 30);
            }
            if (String(taxNumber || "").trim()) {
              safeProfile.taxNumber = String(taxNumber).trim().slice(0, 30);
            }
          }
          tx.set(db().collection("users").doc(uid), safeProfile);

          await writeAuditLog(tx, {
            actorUid: uid,
            actorRole: requestedRole,
            action: "WHATSAPP_STANDALONE_REGISTER",
            targetPath: `users/${uid}`,
            metadata: { channel: "WHATSAPP", plaintextOtpStored: false },
          });
        });
      } catch (err) {
        // Roll back newly created Auth user to avoid orphaned records
        await admin.auth().deleteUser(uid).catch(() => null);
        throw err;
      }
    } else {
      uid = phoneSnap.data().uid;
      await db()
        .collection("users")
        .doc(uid)
        .set(
          {
            lastLoginAt: FieldValue.serverTimestamp(),
            phoneVerifiedViaWhatsApp: true,
            updatedAt: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
      const auditBatch = db().batch();
      await writeAuditLog(auditBatch, {
        actorUid: uid,
        actorRole: phoneSnap.data().accountRole || "CUSTOMER",
        action: "WHATSAPP_STANDALONE_SIGN_IN",
        targetPath: `users/${uid}`,
        metadata: { channel: "WHATSAPP" },
      });
      await auditBatch.commit().catch(() => null);
    }

    const customToken = await admin.auth().createCustomToken(uid, {
      authMethod: "whatsapp_otp",
      phoneVerified: true,
    });

    return {
      ok: true,
      verified: true,
      isNewUser,
      uid,
      e164,
      customToken,
    };
  });

  /**
   * 56. Safely create or complete a user's non-privileged profile fields after
   * Email/Password, Google, Apple, or WhatsApp sign-in without overwriting existing
   * roles, ratings, KYC status, wallet balance, or historical records.
   */
  const completeAccountProfileAfterAuth = onCall(async (request) => {
    if (!request.auth || !request.auth.uid) {
      throw new HttpsError("unauthenticated", "Authentication required.");
    }
    const uid = request.auth.uid;
    const callerRole = getCallerRole(request.auth);
    const {
      displayName = "",
      district = "مدينة نصر",
      requestedRole = "CUSTOMER",
      storeName = "",
      commercialReg = "",
      taxNumber = "",
      providerLabel = "",
    } = request.data || {};

    const cleanName = String(displayName || "").trim().slice(0, 80);
    const cleanDistrict = String(district || "مدينة نصر").trim().slice(0, 80);
    const safeRole = ["CUSTOMER", "TECHNICIAN", "MERCHANT"].includes(String(requestedRole).toUpperCase())
      ? String(requestedRole).toUpperCase()
      : "CUSTOMER";

    const userRef = db().collection("users").doc(uid);
    const result = await db().runTransaction(async (tx) => {
      const snap = await tx.get(userRef);
      if (!snap.exists) {
        const doc = {
          userId: uid,
          displayName: cleanName || request.auth.token?.name || "عميل نجدة مصر",
          district: cleanDistrict,
          preferredRole: safeRole,
          rating: 0,
          cancellationCount: 0,
          kycStatus: "PENDING",
          subscriptionTier: "NONE",
          walletBalanceEgp: 0,
          authMethods: providerLabel ? [String(providerLabel).slice(0, 32)] : [],
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        };
        if (request.auth.token?.email) {
          doc.email = String(request.auth.token.email).slice(0, 120);
        }
        if (safeRole === "MERCHANT" && String(storeName).trim()) {
          doc.storeName = String(storeName).trim().slice(0, 80);
          if (String(commercialReg).trim()) doc.commercialReg = String(commercialReg).trim().slice(0, 30);
          if (String(taxNumber).trim()) doc.taxNumber = String(taxNumber).trim().slice(0, 30);
        }
        tx.set(userRef, doc);
        return { created: true, preservedExisting: false };
      }

      const existing = snap.data() || {};
      const updates = {
        updatedAt: FieldValue.serverTimestamp(),
        lastLoginAt: FieldValue.serverTimestamp(),
      };
      if (!existing.displayName && cleanName) updates.displayName = cleanName;
      if (providerLabel) {
        updates.authMethods = FieldValue.arrayUnion(String(providerLabel).slice(0, 32));
      }
      if (!existing.email && request.auth.token?.email) {
        updates.email = String(request.auth.token.email).slice(0, 120);
      }
      tx.update(userRef, updates);
      return { created: false, preservedExisting: true, existingRole: existing.preferredRole || callerRole };
    });

    return { ok: true, uid, ...result };
  });

  return {
    requestWhatsAppAuthOtp,
    verifyWhatsAppAuthOtp,
    completeAccountProfileAfterAuth,
  };
}

module.exports = { createWhatsAppAuthHandlers };
