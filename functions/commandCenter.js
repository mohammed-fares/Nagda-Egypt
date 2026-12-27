const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { FieldValue } = require("firebase-admin/firestore");
const {
  DEFAULT_DEPARTMENTS,
  DEFAULT_AI_AGENTS,
  SOCIAL_PLATFORMS,
  analyzeArabicCommand,
  canTransitionWorkflow,
  approvalGateAllowsTransition,
  isSafeDeviceCommand,
  isOwnerRole,
} = require("./commandEngine");

function isValidId(id) {
  return typeof id === "string" && /^[a-zA-Z0-9_-]{1,128}$/.test(id);
}

function createCommandCenterHandlers({ db, getCallerRole, writeAuditLog, sendSafeNotification }) {
  function assertSignedIn(request) {
    if (!request.auth) throw new HttpsError("unauthenticated", "Authentication required.");
    return request.auth;
  }

  function assertExecutiveOrOwner(auth) {
    const role = getCallerRole(auth);
    if (!["OWNER", "SUPER_ADMIN", "EXECUTIVE_MANAGER", "ADMIN"].includes(role)) {
      throw new HttpsError("permission-denied", "Executive or Owner privileges required.");
    }
    return role;
  }

  function assertOwner(auth) {
    const role = getCallerRole(auth);
    if (!isOwnerRole(role)) {
      throw new HttpsError("permission-denied", "OWNER or SUPER_ADMIN approval required.");
    }
    return role;
  }

  async function safeCount(collectionName) {
    try {
      const snap = await db().collection(collectionName).count().get();
      return snap.data().count || 0;
    } catch (_) {
      return null;
    }
  }

  async function gatherRealMetrics() {
    const [
      usersCount,
      sosTicketsCount,
      inquiriesCount,
      auditLogsCount,
      tasksCount,
      pendingApprovalsCount,
      openRisksCount,
      contentCount,
    ] = await Promise.all([
      safeCount("users"),
      safeCount("sos_tickets"),
      safeCount("contact_inquiries"),
      safeCount("audit_logs"),
      safeCount("workflow_tasks"),
      safeCount("approval_requests"),
      safeCount("legal_risk_cases"),
      safeCount("content_items"),
    ]);

    return {
      source: "LIVE_FIRESTORE",
      capturedAt: new Date().toISOString(),
      usersCount,
      sosTicketsCount,
      inquiriesCount,
      auditLogsCount,
      tasksCount,
      pendingApprovalsCount,
      openRisksCount,
      contentCount,
    };
  }

  /** Seed default executive hierarchy & AI agents safely (idempotent). */
  const bootstrapCommandCenter = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertExecutiveOrOwner(auth);

    const batch = db().batch();
    DEFAULT_DEPARTMENTS.forEach((dept) => {
      batch.set(
        db().collection("org_departments").doc(dept.id),
        { ...dept, active: true, updatedAt: FieldValue.serverTimestamp(), createdAt: FieldValue.serverTimestamp() },
        { merge: true }
      );
    });
    DEFAULT_AI_AGENTS.forEach((agent) => {
      batch.set(
        db().collection("ai_agents").doc(agent.id),
        { ...agent, status: "READY", updatedAt: FieldValue.serverTimestamp() },
        { merge: true }
      );
    });
    SOCIAL_PLATFORMS.forEach((plat) => {
      const configured = plat.envKeys.every((k) => Boolean(process.env[k]));
      batch.set(
        db().collection("social_integrations").doc(plat.platformId),
        {
          platformId: plat.platformId,
          displayName: plat.displayName,
          scopesRequired: plat.scopesRequired,
          missingEnvKeys: plat.envKeys.filter((k) => !process.env[k]),
          status: configured ? "READY_FOR_OAUTH" : "CONFIGURATION_REQUIRED",
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    });
    await batch.commit();

    await writeAuditLog(null, {
      actorUid: auth.uid,
      actorRole: callerRole,
      action: "BOOTSTRAP_COMMAND_CENTER",
      targetPath: "org_departments,ai_agents,social_integrations",
    });

    return {
      ok: true,
      departments: DEFAULT_DEPARTMENTS.length,
      agents: DEFAULT_AI_AGENTS.length,
      platforms: SOCIAL_PLATFORMS.length,
    };
  });

  /** Natural-language Arabic/English Executive Command → Plan → Tasks → Optional Approval Gate → Real Report. */
  const submitExecutiveCommand = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertExecutiveOrOwner(auth);
    const { rawCommand, priority = "HIGH" } = request.data || {};
    if (typeof rawCommand !== "string" || rawCommand.trim().length < 3) {
      throw new HttpsError("invalid-argument", "Command text must be at least 3 characters.");
    }

    const analysis = analyzeArabicCommand(rawCommand);
    const realMetrics = await gatherRealMetrics();

    const orderRef = db().collection("command_orders").doc();
    const orderStatus = analysis.requiresApproval ? "WAITING_APPROVAL" : "COMPLETED";
    const taskIds = [];
    const approvalIds = [];

    const batch = db().batch();

    for (const unit of analysis.delegatedUnits) {
      const taskRef = db().collection("workflow_tasks").doc();
      taskIds.push(taskRef.id);
      batch.set(taskRef, {
        taskId: taskRef.id,
        orderId: orderRef.id,
        title: analysis.normalizedCommand.slice(0, 120),
        description: `أمر موجه من القيادة عبر المنسق (ceo_agent) إلى ${unit.agentId}`,
        departmentId: unit.departmentId,
        assignedAgentId: unit.agentId,
        priority: ["LOW", "NORMAL", "HIGH", "CRITICAL"].includes(priority) ? priority : "HIGH",
        status: analysis.requiresApproval ? "WAITING_APPROVAL" : "COMPLETED",
        resultSummary: analysis.requiresApproval
          ? "بانتظار موافقة المالك / المدير العام قبل تنفيذ إجراء عالي الأثر."
          : `تم تحليل البيانات الفعلية من Firestore: ${realMetrics.usersCount ?? 0} مستخدم، ${realMetrics.sosTicketsCount ?? 0} بلاغ SOS، ${realMetrics.inquiriesCount ?? 0} استفسار.`,
        createdByUid: auth.uid,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    if (analysis.requiresApproval) {
      for (const actionType of analysis.approvalTypes) {
        const apprRef = db().collection("approval_requests").doc();
        approvalIds.push(apprRef.id);
        batch.set(apprRef, {
          approvalId: apprRef.id,
          orderId: orderRef.id,
          actionType,
          requestedByUid: auth.uid,
          requestedByRole: callerRole,
          summary: analysis.normalizedCommand.slice(0, 240),
          status: "PENDING",
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
    }

    batch.set(orderRef, {
      orderId: orderRef.id,
      issuerUid: auth.uid,
      issuerRole: callerRole,
      rawCommand: analysis.normalizedCommand,
      primaryDepartment: analysis.primaryDepartment,
      primaryAgent: analysis.primaryAgent,
      delegatedUnits: analysis.delegatedUnits,
      planSteps: analysis.planSteps,
      taskIds,
      approvalIds,
      requiresApproval: analysis.requiresApproval,
      status: orderStatus,
      executionReport: {
        realMetrics,
        note: analysis.requiresApproval
          ? "توقف التنفيذ عند بوابة الموافقة الإلزامية لحماية الإنتاج والميزانية."
          : "اكتمل التحليل وتوزيع المهام بناءً على البيانات الحقيقية دون تنفيذ عمليات خارجية أو مالية.",
      },
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    await batch.commit();

    await writeAuditLog(null, {
      actorUid: auth.uid,
      actorRole: callerRole,
      action: "SUBMIT_EXECUTIVE_COMMAND",
      targetPath: `command_orders/${orderRef.id}`,
      metadata: { primaryDepartment: analysis.primaryDepartment, requiresApproval: analysis.requiresApproval, approvalTypes: analysis.approvalTypes },
    });

    return { ok: true, orderId: orderRef.id, status: orderStatus, analysis, taskIds, approvalIds, realMetrics };
  });

  /** Enforce strict Workflow task transitions. */
  const transitionWorkflowTask = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertExecutiveOrOwner(auth);
    const { taskId, nextStatus, comment = "" } = request.data || {};
    if (!isValidId(taskId)) throw new HttpsError("invalid-argument", "Invalid taskId.");
    const target = String(nextStatus || "").toUpperCase();

    const ref = db().collection("workflow_tasks").doc(taskId);
    const result = await db().runTransaction(async (tx) => {
      const snap = await tx.get(ref);
      if (!snap.exists) throw new HttpsError("not-found", "Task not found.");
      const current = snap.data().status;
      if (!canTransitionWorkflow(current, target)) {
        throw new HttpsError("failed-precondition", `Cannot transition task from ${current} to ${target}.`);
      }

      // Fail closed: a task waiting for owner approval cannot be started or completed
      // until every approval attached to its command order is explicitly APPROVED.
      if (String(current).toUpperCase() === "WAITING_APPROVAL" && target !== "CANCELLED") {
        const orderId = snap.data().orderId;
        if (!isValidId(orderId)) {
          throw new HttpsError("failed-precondition", "Approval-gated task is missing its command order.");
        }
        const orderSnap = await tx.get(db().collection("command_orders").doc(orderId));
        if (!orderSnap.exists) {
          throw new HttpsError("failed-precondition", "Approval-gated command order was not found.");
        }
        const approvalIds = orderSnap.data().approvalIds;
        if (!Array.isArray(approvalIds) || approvalIds.length === 0 || approvalIds.some((id) => !isValidId(id))) {
          throw new HttpsError("failed-precondition", "Command order has no valid owner approval records.");
        }
        const approvalSnaps = await Promise.all(
          approvalIds.map((id) => tx.get(db().collection("approval_requests").doc(id)))
        );
        const approvalStatuses = approvalSnaps.map((approval) =>
          approval.exists ? approval.data().status : "MISSING"
        );
        if (!approvalGateAllowsTransition(current, target, approvalStatuses)) {
          throw new HttpsError("permission-denied", "Owner approval is required before this task can proceed.");
        }
      }

      tx.update(ref, {
        status: target,
        lastComment: String(comment || "").slice(0, 300),
        updatedAt: FieldValue.serverTimestamp(),
      });
      await writeAuditLog(tx, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: "TRANSITION_WORKFLOW_TASK",
        targetPath: `workflow_tasks/${taskId}`,
        metadata: { from: current, to: target },
      });
      return { from: current, to: target };
    });

    return { ok: true, taskId, ...result };
  });

  /** Owner / SUPER_ADMIN approval gate decision. */
  const decideApprovalRequest = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertOwner(auth);
    const { approvalId, decision, note = "" } = request.data || {};
    if (!isValidId(approvalId) || !["APPROVED", "REJECTED"].includes(String(decision || "").toUpperCase())) {
      throw new HttpsError("invalid-argument", "Invalid approvalId or decision.");
    }
    const finalDecision = String(decision).toUpperCase();
    const ref = db().collection("approval_requests").doc(approvalId);

    const out = await db().runTransaction(async (tx) => {
      const snap = await tx.get(ref);
      if (!snap.exists) throw new HttpsError("not-found", "Approval request not found.");
      if (snap.data().status !== "PENDING") {
        throw new HttpsError("failed-precondition", "Approval already decided.");
      }
      tx.update(ref, {
        status: finalDecision,
        decidedByUid: auth.uid,
        decisionNote: String(note || "").slice(0, 300),
        decidedAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
      await writeAuditLog(tx, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: `APPROVAL_${finalDecision}`,
        targetPath: `approval_requests/${approvalId}`,
        metadata: { actionType: snap.data().actionType, note: String(note || "").slice(0, 200) },
      });
      return { actionType: snap.data().actionType };
    });

    return { ok: true, approvalId, status: finalDecision, ...out };
  });

  /** Create or update departments/staff/agents from Command Center. */
  const upsertOrgUnit = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertExecutiveOrOwner(auth);
    const { unitType, id, payload = {} } = request.data || {};
    const collectionMap = {
      DEPARTMENT: "org_departments",
      STAFF: "org_staff",
      AGENT: "ai_agents",
    };
    const collection = collectionMap[String(unitType || "").toUpperCase()];
    if (!collection || !isValidId(id)) {
      throw new HttpsError("invalid-argument", "Invalid unitType or id.");
    }

    const docData = {
      id,
      ...payload,
      updatedByUid: auth.uid,
      updatedAt: FieldValue.serverTimestamp(),
    };
    await db().collection(collection).doc(id).set(docData, { merge: true });

    await writeAuditLog(null, {
      actorUid: auth.uid,
      actorRole: callerRole,
      action: `UPSERT_${String(unitType).toUpperCase()}`,
      targetPath: `${collection}/${id}`,
    });

    return { ok: true, collection, id };
  });

  /** Send safe, allowlisted server-to-Android device command (zero covert surveillance). */
  const sendDeviceCommand = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertExecutiveOrOwner(auth);
    const { targetUid, commandType, message = "" } = request.data || {};
    if (!isValidId(targetUid) || !isSafeDeviceCommand(commandType)) {
      throw new HttpsError(
        "invalid-argument",
        "Only safe commands allowed: SYNC_DATA, REFRESH_CONFIG, SHOW_MAINTENANCE, PING_STATUS."
      );
    }

    const cmdRef = db().collection("device_commands").doc();
    await cmdRef.set({
      cmdId: cmdRef.id,
      targetUid,
      commandType: String(commandType).toUpperCase(),
      message: String(message || "").slice(0, 200),
      status: "QUEUED",
      issuedByUid: auth.uid,
      createdAt: FieldValue.serverTimestamp(),
    });

    await sendSafeNotification({
      targetUid,
      title: "تحديث من النظام",
      body: commandType === "SHOW_MAINTENANCE" ? "تنبيه صيانة مجدولة في نجدة مصر." : "تم إرسال أمر مزامنة آمن للتطبيق.",
      category: "ORDER",
      eventId: cmdRef.id,
    });

    await writeAuditLog(null, {
      actorUid: auth.uid,
      actorRole: callerRole,
      action: "SEND_DEVICE_COMMAND",
      targetPath: `device_commands/${cmdRef.id}`,
      metadata: { targetUid, commandType },
    });

    return { ok: true, cmdId: cmdRef.id, status: "QUEUED" };
  });

  /** Update remote feature flags / maintenance banner (OWNER/SUPER_ADMIN or EXECUTIVE). */
  const updateRemoteConfig = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertOwner(auth);
    const { maintenanceMode = false, maintenanceMessage = "", minAppVersion = "1.0", featureFlags = {} } = request.data || {};
    await db().collection("app_remote_config").doc("global").set({
      maintenanceMode: Boolean(maintenanceMode),
      maintenanceMessage: String(maintenanceMessage || "").slice(0, 300),
      minAppVersion: String(minAppVersion || "1.0").slice(0, 20),
      featureFlags: typeof featureFlags === "object" && featureFlags ? featureFlags : {},
      updatedByUid: auth.uid,
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });

    await writeAuditLog(null, {
      actorUid: auth.uid,
      actorRole: callerRole,
      action: "UPDATE_REMOTE_CONFIG",
      targetPath: "app_remote_config/global",
      metadata: { maintenanceMode: Boolean(maintenanceMode), minAppVersion },
    });
    return { ok: true };
  });

  /** Create draft content item in AI Content Factory (always DRAFT until reviewed/approved). */
  const createContentDraft = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertExecutiveOrOwner(auth);
    const { type = "POST", titleAr, copyAr, copyEn = "", reelScript = "", platform = "ALL", complianceChecked = false } = request.data || {};
    if (!titleAr || !copyAr) throw new HttpsError("invalid-argument", "titleAr and copyAr are required.");
    const ref = db().collection("content_items").doc();
    await ref.set({
      contentId: ref.id,
      type: String(type).toUpperCase().slice(0, 30),
      titleAr: String(titleAr).slice(0, 140),
      copyAr: String(copyAr).slice(0, 2000),
      copyEn: String(copyEn).slice(0, 2000),
      reelScript: String(reelScript).slice(0, 2500),
      platform: String(platform).slice(0, 40),
      complianceChecked: Boolean(complianceChecked),
      status: "DRAFT",
      createdByUid: auth.uid,
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });
    await writeAuditLog(null, {
      actorUid: auth.uid,
      actorRole: callerRole,
      action: "CREATE_CONTENT_DRAFT",
      targetPath: `content_items/${ref.id}`,
    });
    return { ok: true, contentId: ref.id, status: "DRAFT" };
  });

  /** Create immutable legal/risk case record. */
  const createRiskCase = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertExecutiveOrOwner(auth);
    const { category = "DISPUTE", severity = "MEDIUM", summary, evidencePath = "" } = request.data || {};
    if (!summary || String(summary).trim().length < 5) {
      throw new HttpsError("invalid-argument", "Risk summary is required.");
    }
    const ref = db().collection("legal_risk_cases").doc();
    await ref.set({
      caseId: ref.id,
      category: String(category).toUpperCase().slice(0, 40),
      severity: ["LOW", "MEDIUM", "HIGH", "CRITICAL"].includes(String(severity).toUpperCase())
        ? String(severity).toUpperCase()
        : "MEDIUM",
      summary: String(summary).slice(0, 1000),
      evidencePath: String(evidencePath || "").slice(0, 200),
      status: "OPEN",
      humanReviewRequired: true,
      reportedByUid: auth.uid,
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });
    await writeAuditLog(null, {
      actorUid: auth.uid,
      actorRole: callerRole,
      action: "CREATE_RISK_CASE",
      targetPath: `legal_risk_cases/${ref.id}`,
      metadata: { severity, category },
    });
    return { ok: true, caseId: ref.id };
  });

  /** Return real Firestore aggregate metrics (zero fabricated stats). */
  const getCommandCenterMetrics = onCall(async (request) => {
    const auth = assertSignedIn(request);
    assertExecutiveOrOwner(auth);
    return gatherRealMetrics();
  });

  /** Honest social OAuth readiness check across all 7 official platforms. */
  const checkSocialOAuthReadiness = onCall(async (request) => {
    const auth = assertSignedIn(request);
    assertExecutiveOrOwner(auth);
    return {
      platforms: SOCIAL_PLATFORMS.map((p) => {
        const missingEnvKeys = p.envKeys.filter((k) => !process.env[k]);
        return {
          platformId: p.platformId,
          displayName: p.displayName,
          scopesRequired: p.scopesRequired,
          missingEnvKeys,
          status: missingEnvKeys.length === 0 ? "READY_FOR_OAUTH" : "CONFIGURATION_REQUIRED",
        };
      }),
    };
  });

  return {
    bootstrapCommandCenter,
    submitExecutiveCommand,
    transitionWorkflowTask,
    decideApprovalRequest,
    upsertOrgUnit,
    sendDeviceCommand,
    updateRemoteConfig,
    createContentDraft,
    createRiskCase,
    getCommandCenterMetrics,
    checkSocialOAuthReadiness,
  };
}

module.exports = { createCommandCenterHandlers };
