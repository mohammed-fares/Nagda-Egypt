const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { FieldValue } = require("firebase-admin/firestore");
const {
  TECHNICIAN_AVAILABILITY_STATES,
  DEFAULT_DISPATCH_CONFIG,
  DEFAULT_PRICING_CONFIG,
  DEFAULT_BRAND_CONFIG,
  buildCorrelationId,
  normalizeEgyptianPhone,
  calculateServerPrice,
  validateInventoryReservation,
} = require("./platformEngine");

function isValidId(id) {
  return typeof id === "string" && /^[a-zA-Z0-9_-]{1,128}$/.test(id);
}

function sanitizeConfigNumber(val, fallback, min, max) {
  const n = Number(val);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(n, max));
}

function createPlatformControlHandlers({
  db,
  getCallerRole,
  isCallerAdmin,
  isCallerOps,
  writeAuditLog,
}) {
  function assertSignedIn(request) {
    if (!request.auth) throw new HttpsError("unauthenticated", "Authentication required.");
    return request.auth;
  }

  function assertContentOrAdmin(auth) {
    const role = getCallerRole(auth);
    if (
      !isCallerAdmin(auth) &&
      !["CONTENT_MANAGER", "EXECUTIVE_MANAGER"].includes(role)
    ) {
      throw new HttpsError(
        "permission-denied",
        "CONTENT_MANAGER or Admin privileges required."
      );
    }
    return role;
  }

  /**
   * 27. Atomically reserve normalized Egyptian phone identity in phone_identities/{e164}.
   * Prevents the same phone from registering conflicting roles across separate accounts.
   */
  const reservePhoneIdentity = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = getCallerRole(auth);
    const correlationId = buildCorrelationId("phone");
    const { rawPhone, accountRole = callerRole, targetUid = auth.uid, adminOverride = false } =
      request.data || {};

    const normalizedPhone = normalizeEgyptianPhone(rawPhone);
    if (!normalizedPhone) {
      throw new HttpsError(
        "invalid-argument",
        "Invalid Egyptian mobile phone number. Expected format: 010/011/012/015XXXXXXXX."
      );
    }
    if (!isValidId(targetUid)) {
      throw new HttpsError("invalid-argument", "Invalid targetUid.");
    }
    if (targetUid !== auth.uid && !isCallerAdmin(auth)) {
      throw new HttpsError("permission-denied", "Cannot bind a phone to another user.");
    }
    const allowedBindingRoles = new Set(["CUSTOMER", "TECHNICIAN", "MERCHANT"]);
    const desiredRole = allowedBindingRoles.has(String(accountRole).toUpperCase())
      ? String(accountRole).toUpperCase()
      : "CUSTOMER";

    const phoneDocId = normalizedPhone.replace(/\+/g, "p");
    const phoneRef = db().collection("phone_identities").doc(phoneDocId);
    const userRef = db().collection("users").doc(targetUid);

    const txRes = await db().runTransaction(async (tx) => {
      const snap = await tx.get(phoneRef);
      if (snap.exists) {
        const existing = snap.data();
        if (existing.uid !== targetUid && !(adminOverride && isCallerAdmin(auth))) {
          throw new HttpsError(
            "already-exists",
            "This phone number is already linked to another Nagda Egypt account."
          );
        }
        if (
          existing.uid === targetUid &&
          existing.accountRole !== desiredRole &&
          !isCallerAdmin(auth)
        ) {
          throw new HttpsError(
            "permission-denied",
            "Changing account type for a bound phone number requires Admin approval."
          );
        }
      }

      tx.set(
        phoneRef,
        {
          e164: normalizedPhone,
          uid: targetUid,
          accountRole: desiredRole,
          updatedBy: auth.uid,
          correlationId,
          updatedAt: FieldValue.serverTimestamp(),
          ...(snap.exists ? {} : { createdAt: FieldValue.serverTimestamp() }),
        },
        { merge: true }
      );
      tx.set(
        userRef,
        {
          phone: normalizedPhone,
          phoneNormalized: normalizedPhone,
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

      await writeAuditLog(tx, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: snap.exists ? "UPDATE_PHONE_IDENTITY" : "RESERVE_PHONE_IDENTITY",
        targetPath: `phone_identities/${phoneDocId}`,
        metadata: { targetUid, accountRole: desiredRole, correlationId },
      });

      return { e164: normalizedPhone, uid: targetUid, accountRole: desiredRole };
    });

    return { ok: true, correlationId, ...txRes };
  });

  /**
   * 28. Heartbeat & accurate availability state for verified technicians.
   * Rejects fake AVAILABLE status if technician is not KYC-verified.
   */
  const updateTechnicianAvailability = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = getCallerRole(auth);
    const correlationId = buildCorrelationId("avail");
    const {
      availabilityState = "OFFLINE",
      districts = [],
      specialties = [],
      vehicleMode = "",
    } = request.data || {};

    const desiredState = String(availabilityState).toUpperCase();
    if (!TECHNICIAN_AVAILABILITY_STATES.has(desiredState)) {
      throw new HttpsError("invalid-argument", "Invalid technician availabilityState.");
    }

    const isVerifiedTech =
      auth.token?.role === "TECHNICIAN" && auth.token?.verified === true;
    if (!isVerifiedTech && !isCallerOps(auth)) {
      throw new HttpsError(
        "permission-denied",
        "Verified TECHNICIAN claim required to update operational availability."
      );
    }

    const safeState =
      desiredState === "AVAILABLE" && !isVerifiedTech && !isCallerOps(auth)
        ? "INELIGIBLE"
        : desiredState;

    const nowMs = Date.now();
    const profileRef = db().collection("technician_profiles").doc(auth.uid);
    await profileRef.set(
      {
        uid: auth.uid,
        displayName: String(auth.token?.name || "فني نجدة مصر").slice(0, 80),
        availability: safeState === "AVAILABLE",
        availabilityState: safeState,
        verified: isVerifiedTech,
        lastHeartbeatMs: nowMs,
        lastHeartbeatAt: FieldValue.serverTimestamp(),
        districts: Array.isArray(districts)
          ? districts.slice(0, 20).map((d) => String(d).slice(0, 60))
          : [],
        specialties: Array.isArray(specialties)
          ? specialties.slice(0, 15).map((s) => String(s).slice(0, 60))
          : [],
        vehicleMode: String(vehicleMode || "").slice(0, 40),
        correlationId,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    return { ok: true, uid: auth.uid, availabilityState: safeState, lastHeartbeatMs: nowMs, correlationId };
  });

  /**
   * 29. Atomic merchant purchase order creation with inventory protection,
   * server-locked unit prices, idempotency, optional relatedTicketId, and immutable inventory_ledger.
   */
  const createMerchantOrderAtomic = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = getCallerRole(auth);
    const correlationId = buildCorrelationId("order");
    const {
      merchantId,
      productId,
      qty = 1,
      relatedTicketId = null,
      idempotencyKey = "",
    } = request.data || {};

    if (!isValidId(merchantId) || !isValidId(productId)) {
      throw new HttpsError("invalid-argument", "Invalid merchantId or productId.");
    }
    if (relatedTicketId && !isValidId(relatedTicketId)) {
      throw new HttpsError("invalid-argument", "Invalid relatedTicketId.");
    }

    const orderId = isValidId(idempotencyKey) ? `ord_${idempotencyKey}` : `ord_${Date.now()}`;
    const productRef = db()
      .collection("merchants")
      .doc(merchantId)
      .collection("products")
      .doc(productId);
    const orderRef = db().collection("merchants").doc(merchantId).collection("orders").doc(orderId);
    const ledgerRef = db().collection("inventory_ledger").doc(`led_${orderId}`);
    const pricingRef = db().collection("system_settings").doc("pricing_config");

    const txResult = await db().runTransaction(async (tx) => {
      const [existingOrder, prodSnap, pricingSnap] = await Promise.all([
        tx.get(orderRef),
        tx.get(productRef),
        tx.get(pricingRef),
      ]);

      if (existingOrder.exists) {
        return {
          deduplicated: true,
          orderId,
          status: existingOrder.data().status,
          totalEgp: existingOrder.data().totalEgp,
        };
      }

      if (!prodSnap.exists) {
        throw new HttpsError("not-found", "Merchant product not found.");
      }
      const product = prodSnap.data();
      const check = validateInventoryReservation(product, qty);
      if (!check.ok) {
        throw new HttpsError("failed-precondition", `Inventory check failed: ${check.reason}`);
      }

      const pricingCfg = pricingSnap.exists ? pricingSnap.data() : DEFAULT_PRICING_CONFIG;
      const vatPct = Math.max(0, Math.min(Number(pricingCfg.vatPct ?? 14), 30));
      const commissionPct = Math.max(0, Math.min(Number(pricingCfg.platformCommissionPct ?? 12), 50));
      const vatEgp = Math.round((check.subtotalEgp * vatPct) / 100);
      const commissionEgp = Math.round((check.subtotalEgp * commissionPct) / 100);
      const totalEgp = check.subtotalEgp + vatEgp;

      tx.update(productRef, {
        stockQty: check.newStockQty,
        updatedAt: FieldValue.serverTimestamp(),
      });

      const orderDoc = {
        orderId,
        merchantId,
        buyerUid: auth.uid,
        buyerRole: callerRole,
        productId,
        partName: String(product.name || "قطعة غيار").slice(0, 120),
        qty: check.qty,
        unitPriceEgp: check.unitPriceEgp,
        subtotalEgp: check.subtotalEgp,
        vatPct,
        vatEgp,
        commissionPct,
        commissionEgp,
        totalEgp,
        priceLocked: true,
        pricingVersion: Number(pricingCfg.version || 1),
        relatedTicketId: relatedTicketId || null,
        status: "PENDING",
        correlationId,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      };
      tx.set(orderRef, orderDoc);

      tx.set(ledgerRef, {
        ledgerId: ledgerRef.id,
        merchantId,
        productId,
        orderId,
        relatedTicketId: relatedTicketId || null,
        deltaQty: -check.qty,
        previousStockQty: Number(product.stockQty),
        newStockQty: check.newStockQty,
        reason: "ORDER_RESERVATION",
        actorUid: auth.uid,
        actorRole: callerRole,
        correlationId,
        createdAt: FieldValue.serverTimestamp(),
      });

      await writeAuditLog(tx, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: "MERCHANT_ORDER_CREATED_ATOMIC",
        targetPath: `merchants/${merchantId}/orders/${orderId}`,
        metadata: { productId, qty: check.qty, totalEgp, relatedTicketId, correlationId },
      });

      return { deduplicated: false, orderId, status: "PENDING", totalEgp, remainingStock: check.newStockQty };
    });

    return { ok: true, correlationId, ...txResult };
  });

  async function saveVersionedConfig({ auth, callerRole, settingId, nextPayload, rollbackVersion, actionName }) {
    const correlationId = buildCorrelationId("cfg");
    const settingsRef = db().collection("system_settings").doc(settingId);
    const versionsCol = db().collection("config_versions");

    const result = await db().runTransaction(async (tx) => {
      const currentSnap = await tx.get(settingsRef);
      const currentData = currentSnap.exists ? currentSnap.data() : {};
      const nextVersion = Number(currentData.version || 0) + 1;

      let resolved = nextPayload;
      if (rollbackVersion) {
        const prevSnap = await tx.get(versionsCol.doc(`${settingId}_v${Number(rollbackVersion)}`));
        if (!prevSnap.exists) {
          throw new HttpsError("not-found", `Config version v${rollbackVersion} not found.`);
        }
        resolved = prevSnap.data().payload || {};
      }

      const finalDoc = {
        ...resolved,
        version: nextVersion,
        updatedBy: auth.uid,
        updatedByRole: callerRole,
        correlationId,
        updatedAt: FieldValue.serverTimestamp(),
      };
      tx.set(settingsRef, finalDoc);

      tx.set(versionsCol.doc(`${settingId}_v${nextVersion}`), {
        settingId,
        version: nextVersion,
        payload: resolved,
        rolledBackFromVersion: rollbackVersion ? Number(rollbackVersion) : null,
        actorUid: auth.uid,
        actorRole: callerRole,
        correlationId,
        createdAt: FieldValue.serverTimestamp(),
      });

      await writeAuditLog(tx, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: rollbackVersion ? `${actionName}_ROLLBACK` : actionName,
        targetPath: `system_settings/${settingId}`,
        metadata: { version: nextVersion, rollbackVersion: rollbackVersion || null, correlationId },
      });

      return { settingId, version: nextVersion, correlationId };
    });

    return { ok: true, ...result };
  }

  /**
   * 30. Update configurable dispatch timeouts, waitlist rules & AR/EN busy message (versioned + rollback).
   */
  const updateDispatchConfig = onCall(async (request) => {
    const auth = assertSignedIn(request);
    if (!isCallerAdmin(auth) && !isCallerOps(auth)) {
      throw new HttpsError("permission-denied", "Admin or Operations privileges required.");
    }
    const callerRole = getCallerRole(auth);
    const data = request.data || {};
    if (data.rollbackToVersion) {
      return saveVersionedConfig({
        auth,
        callerRole,
        settingId: "dispatch_config",
        rollbackVersion: data.rollbackToVersion,
        actionName: "UPDATE_DISPATCH_CONFIG",
      });
    }

    const nextPayload = {
      ...DEFAULT_DISPATCH_CONFIG,
      customerWaitTimeoutSec: sanitizeConfigNumber(data.customerWaitTimeoutSec, 300, 30, 3600),
      technicianResponseTimeoutSec: sanitizeConfigNumber(data.technicianResponseTimeoutSec, 60, 15, 600),
      acceptanceTimeoutSec: sanitizeConfigNumber(data.acceptanceTimeoutSec, 90, 15, 600),
      reassignTimeoutSec: sanitizeConfigNumber(data.reassignTimeoutSec, 180, 30, 1800),
      primaryAreaSearchSec: sanitizeConfigNumber(data.primaryAreaSearchSec, 120, 30, 1200),
      nearbyAreaSearchSec: sanitizeConfigNumber(data.nearbyAreaSearchSec, 180, 30, 1800),
      maxTotalWaitSec: sanitizeConfigNumber(data.maxTotalWaitSec, 900, 120, 7200),
      merchantResponseTimeoutSec: sanitizeConfigNumber(data.merchantResponseTimeoutSec, 120, 30, 1800),
      merchantPrepTimeoutSec: sanitizeConfigNumber(data.merchantPrepTimeoutSec, 900, 60, 14400),
      adminEscalationSec: sanitizeConfigNumber(data.adminEscalationSec, 300, 60, 3600),
      heartbeatMaxStaleSec: sanitizeConfigNumber(data.heartbeatMaxStaleSec, 180, 30, 1200),
      autoExpandToNearby: data.autoExpandToNearby !== false,
      busyMessageAr: String(data.busyMessageAr || DEFAULT_DISPATCH_CONFIG.busyMessageAr).trim().slice(0, 600),
      busyMessageEn: String(data.busyMessageEn || DEFAULT_DISPATCH_CONFIG.busyMessageEn).trim().slice(0, 600),
      effectiveFromIso: String(data.effectiveFromIso || new Date().toISOString()).slice(0, 40),
    };

    return saveVersionedConfig({
      auth,
      callerRole,
      settingId: "dispatch_config",
      nextPayload,
      actionName: "UPDATE_DISPATCH_CONFIG",
    });
  });

  /**
   * 31. Update central pricing configuration (versioned + rollback).
   */
  const updatePricingConfig = onCall(async (request) => {
    const auth = assertSignedIn(request);
    if (!isCallerAdmin(auth) && getCallerRole(auth) !== "FINANCE") {
      throw new HttpsError("permission-denied", "Admin or Finance privileges required.");
    }
    const callerRole = getCallerRole(auth);
    const data = request.data || {};
    if (data.rollbackToVersion) {
      return saveVersionedConfig({
        auth,
        callerRole,
        settingId: "pricing_config",
        rollbackVersion: data.rollbackToVersion,
        actionName: "UPDATE_PRICING_CONFIG",
      });
    }

    const nextPayload = {
      ...DEFAULT_PRICING_CONFIG,
      currency: ["EGP", "USD"].includes(String(data.currency || "EGP").toUpperCase())
        ? String(data.currency || "EGP").toUpperCase()
        : "EGP",
      baseDispatchFeeEgp: Math.round(sanitizeConfigNumber(data.baseDispatchFeeEgp, 150, 0, 50000)),
      scooterFeeEgp: Math.round(sanitizeConfigNumber(data.scooterFeeEgp, 45, 0, 10000)),
      perKmRateEgp: Math.round(sanitizeConfigNumber(data.perKmRateEgp, 12, 0, 500)),
      platformCommissionPct: sanitizeConfigNumber(data.platformCommissionPct, 12, 0, 50),
      vatPct: sanitizeConfigNumber(data.vatPct, 14, 0, 30),
      minOrderFeeEgp: Math.round(sanitizeConfigNumber(data.minOrderFeeEgp, 80, 0, 10000)),
      maxOrderFeeEgp: Math.round(sanitizeConfigNumber(data.maxOrderFeeEgp, 25000, 100, 500000)),
      cancellationFeeAfterAcceptEgp: Math.round(
        sanitizeConfigNumber(data.cancellationFeeAfterAcceptEgp, 50, 0, 5000)
      ),
      activeDiscountPct: sanitizeConfigNumber(data.activeDiscountPct, 0, 0, 50),
      effectiveFromIso: String(data.effectiveFromIso || new Date().toISOString()).slice(0, 40),
    };

    return saveVersionedConfig({
      auth,
      callerRole,
      settingId: "pricing_config",
      nextPayload,
      actionName: "UPDATE_PRICING_CONFIG",
    });
  });

  /**
   * 32. Update dynamic brand identity & bilingual content config (versioned + rollback).
   * Explicitly preserves separation between dynamic tokens vs. APK-rebuild assets.
   */
  const updateBrandConfig = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertContentOrAdmin(auth);
    const data = request.data || {};
    if (data.rollbackToVersion) {
      return saveVersionedConfig({
        auth,
        callerRole,
        settingId: "brand_config",
        rollbackVersion: data.rollbackToVersion,
        actionName: "UPDATE_BRAND_CONFIG",
      });
    }

    const dyn = data.dynamic || data;
    const hexOr = (val, fallback) =>
      typeof val === "string" && /^#[0-9a-fA-F]{6}$/.test(val.trim()) ? val.trim() : fallback;
    const safeHttps = (val) =>
      typeof val === "string" && val.trim().startsWith("https://") ? val.trim().slice(0, 500) : "";

    const nextPayload = {
      dynamic: {
        primaryColorHex: hexOr(dyn.primaryColorHex, DEFAULT_BRAND_CONFIG.dynamic.primaryColorHex),
        secondaryColorHex: hexOr(dyn.secondaryColorHex, DEFAULT_BRAND_CONFIG.dynamic.secondaryColorHex),
        surfaceDarkHex: hexOr(dyn.surfaceDarkHex, DEFAULT_BRAND_CONFIG.dynamic.surfaceDarkHex),
        wordmarkAr: String(dyn.wordmarkAr || DEFAULT_BRAND_CONFIG.dynamic.wordmarkAr).trim().slice(0, 80),
        wordmarkEn: String(dyn.wordmarkEn || DEFAULT_BRAND_CONFIG.dynamic.wordmarkEn).trim().slice(0, 80),
        taglineAr: String(dyn.taglineAr || DEFAULT_BRAND_CONFIG.dynamic.taglineAr).trim().slice(0, 120),
        taglineEn: String(dyn.taglineEn || DEFAULT_BRAND_CONFIG.dynamic.taglineEn).trim().slice(0, 120),
        logoUrl: safeHttps(dyn.logoUrl),
        splashBannerUrl: safeHttps(dyn.splashBannerUrl),
        supportPhoneDisplay: String(dyn.supportPhoneDisplay || "19123").trim().slice(0, 30),
        faqAr: String(dyn.faqAr || DEFAULT_BRAND_CONFIG.dynamic.faqAr).trim().slice(0, 2000),
        faqEn: String(dyn.faqEn || DEFAULT_BRAND_CONFIG.dynamic.faqEn).trim().slice(0, 2000),
        termsVersion: String(dyn.termsVersion || "1.0").trim().slice(0, 20),
        privacyVersion: String(dyn.privacyVersion || "1.0").trim().slice(0, 20),
      },
      rebuildRequiredAssets: DEFAULT_BRAND_CONFIG.rebuildRequiredAssets,
    };

    return saveVersionedConfig({
      auth,
      callerRole,
      settingId: "brand_config",
      nextPayload,
      actionName: "UPDATE_BRAND_CONFIG",
    });
  });

  /**
   * 33. Manage strictly isolated SANDBOX virtual accounts (CUSTOMER / TECHNICIAN / MERCHANT).
   * Writes ONLY to sandbox_accounts — never real users, real funds, real inventory, or FCM.
   */
  const manageVirtualAccount = onCall(async (request) => {
    const auth = assertSignedIn(request);
    if (!isCallerAdmin(auth) && !isCallerOps(auth)) {
      throw new HttpsError("permission-denied", "Admin or Ops privileges required.");
    }
    const callerRole = getCallerRole(auth);
    const correlationId = buildCorrelationId("sbx");
    const {
      accountId = "",
      virtualRole = "TECHNICIAN",
      displayName = "",
      district = "مدينة نصر",
      specialty = "كهرباء",
      availabilityState = "AVAILABLE",
      responseBehavior = "NORMAL",
      active = true,
    } = request.data || {};

    const safeRole = ["CUSTOMER", "TECHNICIAN", "MERCHANT"].includes(String(virtualRole).toUpperCase())
      ? String(virtualRole).toUpperCase()
      : "TECHNICIAN";
    const safeId = isValidId(accountId) ? accountId : `virt_${safeRole.toLowerCase()}_${Date.now()}`;
    const ref = db().collection("sandbox_accounts").doc(safeId);

    const payload = {
      accountId: safeId,
      isVirtual: true,
      environment: "SANDBOX",
      virtualRole: safeRole,
      displayName: String(displayName || `حساب افتراضي (${safeRole})`).trim().slice(0, 80),
      district: String(district || "مدينة نصر").trim().slice(0, 60),
      specialty: String(specialty || "كهرباء").trim().slice(0, 60),
      availabilityState: TECHNICIAN_AVAILABILITY_STATES.has(String(availabilityState).toUpperCase())
        ? String(availabilityState).toUpperCase()
        : "AVAILABLE",
      responseBehavior: ["NORMAL", "BUSY", "DELAYED", "REJECT", "OUT_OF_STOCK"].includes(
        String(responseBehavior).toUpperCase()
      )
        ? String(responseBehavior).toUpperCase()
        : "NORMAL",
      active: Boolean(active),
      createdBy: auth.uid,
      correlationId,
      updatedAt: FieldValue.serverTimestamp(),
    };
    await ref.set(payload, { merge: true });

    await writeAuditLog(null, {
      actorUid: auth.uid,
      actorRole: callerRole,
      action: "UPSERT_SANDBOX_VIRTUAL_ACCOUNT",
      targetPath: `sandbox_accounts/${safeId}`,
      metadata: { isVirtual: true, environment: "SANDBOX", virtualRole: safeRole, correlationId },
    });

    return { ok: true, correlationId, account: payload };
  });

  /**
   * 34. Execute isolated SANDBOX simulation scenario (respects global AI kill-switch).
   * Zero writes to production sos_tickets, inventory, wallets, ratings, or real FCM tokens.
   */
  const runSimulationScenario = onCall(async (request) => {
    const auth = assertSignedIn(request);
    if (!isCallerAdmin(auth) && !isCallerOps(auth)) {
      throw new HttpsError("permission-denied", "Admin or Ops privileges required.");
    }
    const callerRole = getCallerRole(auth);
    const correlationId = buildCorrelationId("sim");
    const {
      scenario = "BUSY_TECHNICIAN_WAITLIST",
      agentId = "operations_agent",
      district = "مدينة نصر",
      faultCategory = "بطارية",
      distanceKm = 6,
      aiAgentsKillSwitch = null,
    } = request.data || {};

    const settingsRef = db().collection("system_settings").doc("global_config");
    if (typeof aiAgentsKillSwitch === "boolean") {
      await settingsRef.set(
        { aiAgentsKillSwitch, updatedAt: FieldValue.serverTimestamp() },
        { merge: true }
      );
      await writeAuditLog(null, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: aiAgentsKillSwitch ? "AI_KILL_SWITCH_ENABLED" : "AI_KILL_SWITCH_DISABLED",
        targetPath: "system_settings/global_config",
        metadata: { correlationId },
      });
      return { ok: true, aiAgentsKillSwitch, correlationId };
    }

    const globalSnap = await settingsRef.get();
    if (globalSnap.exists && globalSnap.data().aiAgentsKillSwitch === true) {
      throw new HttpsError(
        "failed-precondition",
        "AI simulation agents are paused by the global kill-switch."
      );
    }

    const pricingSnap = await db().collection("system_settings").doc("pricing_config").get();
    const pricingPreview = calculateServerPrice(
      pricingSnap.exists ? pricingSnap.data() : DEFAULT_PRICING_CONFIG,
      { district, faultCategory, distanceKm }
    );

    const safeScenario = String(scenario || "BUSY_TECHNICIAN_WAITLIST").toUpperCase().slice(0, 60);
    const evRef = db().collection("sandbox_events").doc();
    const eventDoc = {
      eventId: evRef.id,
      isVirtual: true,
      environment: "SANDBOX",
      agentId: String(agentId || "operations_agent").slice(0, 60),
      scenario: safeScenario,
      outcome:
        safeScenario === "BUSY_TECHNICIAN_WAITLIST"
          ? "ROUTED_TO_WAITLIST_WITH_BUSY_MESSAGE"
          : safeScenario === "OUT_OF_STOCK_ORDER"
          ? "BLOCKED_BY_ATOMIC_INVENTORY_GUARD"
          : "SANDBOX_SCENARIO_RECORDED",
      fcmSentToRealUsers: 0,
      realFundsTouched: 0,
      estimatedPricingSnapshot: pricingPreview,
      executedBy: auth.uid,
      correlationId,
      createdAt: FieldValue.serverTimestamp(),
    };
    await evRef.set(eventDoc);

    await writeAuditLog(null, {
      actorUid: auth.uid,
      actorRole: callerRole,
      action: "RUN_SANDBOX_SIMULATION",
      targetPath: `sandbox_events/${evRef.id}`,
      metadata: { scenario: safeScenario, environment: "SANDBOX", correlationId },
    });

    return { ok: true, correlationId, event: eventDoc };
  });

  /**
   * 35. Live operational health summary from Firestore (no fake numbers).
   */
  const getPlatformHealthSummary = onCall(async (request) => {
    const auth = assertSignedIn(request);
    if (!isCallerAdmin(auth) && !isCallerOps(auth) && getCallerRole(auth) !== "AUDITOR") {
      throw new HttpsError("permission-denied", "Admin, Ops, or Auditor privileges required.");
    }
    const correlationId = buildCorrelationId("hlth");
    const safeCount = async (queryOrRef) => {
      try {
        const s = await queryOrRef.count().get();
        return s.data().count || 0;
      } catch (_) {
        return null;
      }
    };
    const [
      waitingSosCount,
      searchingSosCount,
      activeLocksCount,
      phoneIdentitiesCount,
      waitlistCount,
      inventoryLedgerCount,
      sandboxAccountsCount,
      sandboxEventsCount,
      configVersionsCount,
    ] = await Promise.all([
      safeCount(db().collection("sos_tickets").where("status", "==", "WAITING")),
      safeCount(db().collection("sos_tickets").where("status", "==", "SEARCHING")),
      safeCount(db().collection("active_sos_locks")),
      safeCount(db().collection("phone_identities")),
      safeCount(db().collection("sos_waitlist")),
      safeCount(db().collection("inventory_ledger")),
      safeCount(db().collection("sandbox_accounts")),
      safeCount(db().collection("sandbox_events")),
      safeCount(db().collection("config_versions")),
    ]);

    const globalSnap = await db().collection("system_settings").doc("global_config").get();
    return {
      ok: true,
      source: "LIVE_FIRESTORE",
      correlationId,
      capturedAtIso: new Date().toISOString(),
      aiAgentsKillSwitch: Boolean(globalSnap.exists && globalSnap.data().aiAgentsKillSwitch === true),
      counts: {
        waitingSosCount,
        searchingSosCount,
        activeLocksCount,
        phoneIdentitiesCount,
        waitlistCount,
        inventoryLedgerCount,
        sandboxAccountsCount,
        sandboxEventsCount,
        configVersionsCount,
      },
    };
  });

  return {
    reservePhoneIdentity,
    updateTechnicianAvailability,
    createMerchantOrderAtomic,
    updateDispatchConfig,
    updatePricingConfig,
    updateBrandConfig,
    manageVirtualAccount,
    runSimulationScenario,
    getPlatformHealthSummary,
  };
}

module.exports = { createPlatformControlHandlers };
