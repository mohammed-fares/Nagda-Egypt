const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { FieldValue } = require("firebase-admin/firestore");
const { buildCorrelationId } = require("./platformEngine");
const {
  VIRTUAL_USER_COMMANDS,
  ESCALATION_REASONS,
  SANDBOX_LIMITS,
  stampSandboxMeta,
  assertNoProductionLeak,
  canTransitionVirtualUser,
  validateVirtualUserSpec,
  validateScenarioSpec,
  canTransitionEscalation,
  validateContactLogInput,
  buildDemoOrderRecord,
  buildDemandGapRecord,
  summarizeHistoricalStats,
} = require("./simulationEngine");

function isValidId(id) {
  return typeof id === "string" && /^[a-zA-Z0-9_-]{1,128}$/.test(id);
}

function createSimulationCenterHandlers({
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

  function assertOpsOrAdmin(auth) {
    if (!isCallerAdmin(auth) && !isCallerOps(auth)) {
      throw new HttpsError("permission-denied", "Operations or Admin privileges required.");
    }
    return getCallerRole(auth);
  }

  async function writeSimulationAudit(actorUid, actorRole, action, targetPath, metadata = {}) {
    await db().collection("simulation_audit_logs").add({
      actorUid,
      actorRole,
      action,
      targetPath,
      metadata,
      ...stampSandboxMeta({
        simulationType: "SIMULATION_AUDIT",
        simulationSessionId: metadata.simulationSessionId || "sess_admin",
        scenarioId: metadata.scenarioId || "scn_admin",
      }),
      createdAt: FieldValue.serverTimestamp(),
    });
  }

  /**
   * 36. Central Virtual Users Control Center (CRUD + single/bulk/role/app/region + STOP_ALL kill-switch).
   * Strictly writes only to virtual_users, virtual_user_sessions, simulation_audit_logs, system_settings/global_config.
   */
  const manageVirtualUserLifecycle = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertOpsOrAdmin(auth);
    const correlationId = buildCorrelationId("vuser");
    const data = request.data || {};
    const command = String(data.command || "").toUpperCase();

    if (!VIRTUAL_USER_COMMANDS.includes(command)) {
      throw new HttpsError("invalid-argument", `Unsupported command. Use ${VIRTUAL_USER_COMMANDS.join(", ")}.`);
    }

    const col = db().collection("virtual_users");

    if (command === "CREATE_VIRTUAL_USER") {
      const countSnap = await col.count().get();
      const existingCount = countSnap.data().count || 0;
      const spec = validateVirtualUserSpec(data, existingCount);
      if (!spec.ok) {
        throw new HttpsError("invalid-argument", spec.error);
      }
      const virtualUserId = isValidId(data.virtualUserId)
        ? data.virtualUserId
        : `vu_${spec.value.simulationRole.toLowerCase()}_${Date.now()}`;
      const record = {
        virtualUserId,
        ...spec.value,
        createdBy: auth.uid,
        correlationId,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      };
      assertNoProductionLeak(record);
      await col.doc(virtualUserId).set(record);
      await writeSimulationAudit(auth.uid, callerRole, command, `virtual_users/${virtualUserId}`, {
        correlationId,
        simulationRole: record.simulationRole,
        targetApplication: record.targetApplication,
      });
      await writeAuditLog(null, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: command,
        targetPath: `virtual_users/${virtualUserId}`,
        metadata: { correlationId, environment: "SANDBOX" },
      });
      return { ok: true, virtualUserId, status: record.status, environment: "SANDBOX", correlationId };
    }

    if (command === "STOP_ALL_VIRTUAL_USERS") {
      const snap = await col.where("status", "in", ["ACTIVE", "PAUSED", "CREATED"]).limit(SANDBOX_LIMITS.maxVirtualUsers).get();
      const batch = db().batch();
      let stoppedCount = 0;
      snap.forEach((doc) => {
        batch.update(doc.ref, {
          status: "STOPPED",
          stoppedReason: "GLOBAL_STOP_ALL_KILL_SWITCH",
          updatedAt: FieldValue.serverTimestamp(),
        });
        stoppedCount += 1;
      });
      batch.set(
        db().collection("system_settings").doc("global_config"),
        {
          aiAgentsKillSwitch: true,
          simulationStoppedAt: FieldValue.serverTimestamp(),
          updatedBy: auth.uid,
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
      await batch.commit();
      await writeSimulationAudit(auth.uid, callerRole, command, "virtual_users/*", {
        correlationId,
        stoppedCount,
      });
      await writeAuditLog(null, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: command,
        targetPath: "system_settings/global_config",
        metadata: { correlationId, stoppedCount, aiAgentsKillSwitch: true },
      });
      return { ok: true, stoppedCount, aiAgentsKillSwitch: true, correlationId };
    }

    // Resolve target set: single ID, explicit list, or filtered bulk selector (by role / app / region / scenario)
    const targetDocs = [];
    if (isValidId(data.virtualUserId)) {
      const snap = await col.doc(data.virtualUserId).get();
      if (!snap.exists) throw new HttpsError("not-found", "Virtual user not found.");
      targetDocs.push(snap);
    } else if (Array.isArray(data.virtualUserIds) && data.virtualUserIds.length > 0) {
      for (const vid of data.virtualUserIds.slice(0, 50)) {
        if (!isValidId(vid)) continue;
        const snap = await col.doc(vid).get();
        if (snap.exists) targetDocs.push(snap);
      }
    } else if (data.filter && typeof data.filter === "object") {
      let query = col;
      if (data.filter.simulationRole) query = query.where("simulationRole", "==", String(data.filter.simulationRole).toUpperCase());
      if (data.filter.targetApplication) query = query.where("targetApplication", "==", String(data.filter.targetApplication).toUpperCase());
      if (data.filter.testRegion) query = query.where("testRegion", "==", String(data.filter.testRegion).trim());
      if (data.filter.scenarioId) query = query.where("scenarioId", "==", String(data.filter.scenarioId).trim());
      const snap = await query.limit(100).get();
      snap.forEach((doc) => targetDocs.push(doc));
    } else {
      throw new HttpsError("invalid-argument", "Provide virtualUserId, virtualUserIds, or filter.");
    }

    if (targetDocs.length === 0) {
      return { ok: true, affectedCount: 0, correlationId };
    }

    if (command === "UPDATE_VIRTUAL_USER") {
      const batch = db().batch();
      for (const docSnap of targetDocs) {
        const patch = { updatedAt: FieldValue.serverTimestamp(), correlationId };
        if (data.displayName) patch.displayName = String(data.displayName).trim().slice(0, 80);
        if (data.simulationProfile) patch.simulationProfile = String(data.simulationProfile).toUpperCase();
        if (data.testRegion) patch.testRegion = String(data.testRegion).trim().slice(0, 80);
        if (data.testServiceCategory) patch.testServiceCategory = String(data.testServiceCategory).trim().slice(0, 60);
        if (data.scenarioId) patch.scenarioId = String(data.scenarioId).trim().slice(0, 80);
        batch.update(docSnap.ref, patch);
      }
      await batch.commit();
      await writeSimulationAudit(auth.uid, callerRole, command, "virtual_users/bulk", {
        correlationId,
        affectedCount: targetDocs.length,
      });
      return { ok: true, affectedCount: targetDocs.length, correlationId };
    }

    const commandToStatus = {
      ACTIVATE_VIRTUAL_USER: "ACTIVE",
      PAUSE_VIRTUAL_USER: "PAUSED",
      RESUME_VIRTUAL_USER: "ACTIVE",
      STOP_VIRTUAL_USER: "STOPPED",
      ARCHIVE_VIRTUAL_USER: "ARCHIVED",
    };
    const nextStatus = commandToStatus[command];
    const batch = db().batch();
    let affectedCount = 0;
    const skipped = [];

    for (const docSnap of targetDocs) {
      const cur = docSnap.data() || {};
      if (!canTransitionVirtualUser(cur.status, nextStatus)) {
        skipped.push({ id: docSnap.id, from: cur.status, to: nextStatus });
        continue;
      }
      const sessionId = nextStatus === "ACTIVE" ? buildCorrelationId("vsess") : cur.simulationSessionId || "sess_idle";
      batch.update(docSnap.ref, {
        status: nextStatus,
        simulationSessionId: sessionId,
        updatedAt: FieldValue.serverTimestamp(),
        correlationId,
      });
      if (nextStatus === "ACTIVE") {
        batch.set(db().collection("virtual_user_sessions").doc(sessionId), {
          simulationSessionId: sessionId,
          virtualUserId: docSnap.id,
          startedBy: auth.uid,
          status: "ACTIVE",
          ...stampSandboxMeta({
            simulationType: "VIRTUAL_USER_SESSION",
            simulationSessionId: sessionId,
            scenarioId: cur.scenarioId || "scn_none",
          }),
          startedAt: FieldValue.serverTimestamp(),
        });
      }
      affectedCount += 1;
    }

    if (affectedCount > 0) await batch.commit();
    await writeSimulationAudit(auth.uid, callerRole, command, "virtual_users/lifecycle", {
      correlationId,
      nextStatus,
      affectedCount,
      skippedCount: skipped.length,
    });
    return { ok: true, nextStatus, affectedCount, skipped, correlationId };
  });

  /**
   * 37. Create or update a Simulation Scenario + optional schedule metadata (never touches production).
   */
  const upsertSimulationScenario = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertOpsOrAdmin(auth);
    const correlationId = buildCorrelationId("scn");
    const data = request.data || {};
    const parsed = validateScenarioSpec(data);
    if (!parsed.ok) {
      throw new HttpsError("invalid-argument", parsed.error);
    }

    const scenarioId = isValidId(data.scenarioId) ? data.scenarioId : `scn_${parsed.value.scenarioType.toLowerCase()}_${Date.now()}`;
    const scenarioDoc = {
      ...parsed.value,
      scenarioId,
      status: "READY",
      createdBy: auth.uid,
      correlationId,
      updatedAt: FieldValue.serverTimestamp(),
      createdAt: FieldValue.serverTimestamp(),
    };
    assertNoProductionLeak(scenarioDoc);
    await db().collection("simulation_scenarios").doc(scenarioId).set(scenarioDoc, { merge: true });

    if (parsed.value.scheduleMode !== "INSTANT") {
      await db().collection("simulation_schedules").doc(`sched_${scenarioId}`).set({
        scheduleId: `sched_${scenarioId}`,
        scenarioId,
        scheduleMode: parsed.value.scheduleMode,
        scheduledForIso: parsed.value.scheduledForIso,
        cronExpression: parsed.value.cronExpression,
        enabled: true,
        lastStatus: "SCHEDULED",
        ...stampSandboxMeta({
          simulationType: parsed.value.scenarioType,
          simulationSessionId: "sess_schedule",
          scenarioId,
        }),
        updatedAt: FieldValue.serverTimestamp(),
      }, { merge: true });
    }

    await writeSimulationAudit(auth.uid, callerRole, "UPSERT_SIMULATION_SCENARIO", `simulation_scenarios/${scenarioId}`, {
      correlationId,
      scenarioType: parsed.value.scenarioType,
      scheduleMode: parsed.value.scheduleMode,
    });
    return { ok: true, scenarioId, status: "READY", environment: "SANDBOX", correlationId };
  });

  /**
   * 38. Execute (or stop) a Simulation Scenario exclusively inside SANDBOX collections.
   * Respects global kill-switch (`aiAgentsKillSwitch`), resource limits, and NEVER touches real orders/inventory/wallets/FCM.
   */
  const executeSimulationScenario = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertOpsOrAdmin(auth);
    const correlationId = buildCorrelationId("simrun");
    const data = request.data || {};
    const action = String(data.action || "RUN").toUpperCase();
    const scenarioId = isValidId(data.scenarioId) ? data.scenarioId : null;

    if (!scenarioId) {
      throw new HttpsError("invalid-argument", "Valid scenarioId is required.");
    }

    const scenarioRef = db().collection("simulation_scenarios").doc(scenarioId);
    const scenarioSnap = await scenarioRef.get();
    if (!scenarioSnap.exists) {
      throw new HttpsError("not-found", "Simulation scenario not found.");
    }
    const scenario = scenarioSnap.data();

    if (action === "STOP") {
      await scenarioRef.update({ status: "STOPPED", updatedAt: FieldValue.serverTimestamp(), correlationId });
      await writeSimulationAudit(auth.uid, callerRole, "STOP_SCENARIO", `simulation_scenarios/${scenarioId}`, {
        correlationId,
        scenarioId,
      });
      return { ok: true, scenarioId, status: "STOPPED", correlationId };
    }

    // Enforce global Stop-All kill-switch
    const globalCfgSnap = await db().collection("system_settings").doc("global_config").get();
    if (globalCfgSnap.exists && globalCfgSnap.data().aiAgentsKillSwitch === true) {
      throw new HttpsError("failed-precondition", "Global AI/Simulation kill-switch is active. Re-enable before running scenarios.");
    }

    const sessionId = buildCorrelationId("sess");
    const meta = stampSandboxMeta({
      simulationType: scenario.scenarioType || "SCENARIO_RUN",
      simulationSessionId: sessionId,
      scenarioId,
    });
    const batch = db().batch();

    // Isolated simulation event record (both simulation_events & legacy sandbox_events for backward UI compatibility)
    const eventRef = db().collection("simulation_events").doc();
    batch.set(eventRef, {
      eventId: eventRef.id,
      scenarioType: scenario.scenarioType,
      outcome: "SANDBOX_EXECUTED",
      region: scenario.region || "مدينة نصر",
      stepsExecuted: scenario.steps || [],
      realInventoryTouched: false,
      realWalletTouched: false,
      realFcmSent: false,
      correlationId,
      triggeredBy: auth.uid,
      ...meta,
      createdAt: FieldValue.serverTimestamp(),
    });

    const legacyEventRef = db().collection("sandbox_events").doc();
    batch.set(legacyEventRef, {
      scenario: scenario.scenarioType,
      outcome: "SANDBOX_EXECUTED",
      isVirtual: true,
      realDataTouched: false,
      correlationId,
      triggeredBy: auth.uid,
      ...meta,
      createdAt: FieldValue.serverTimestamp(),
    });

    // Optional DEMO/SIMULATED training records (strictly isolated collections!)
    if (["MERCHANT_ORDER", "PRODUCT_OUT_OF_STOCK"].includes(scenario.scenarioType)) {
      const demoOrder = buildDemoOrderRecord({
        demoType: scenario.scenarioType,
        targetRole: "MERCHANT",
        itemName: data.itemName || "قطعة تدريبية (DEMO)",
        category: data.category || "بطاريات",
        district: scenario.region || "مدينة نصر",
        simulationSessionId: sessionId,
        scenarioId,
        correlationId,
      });
      const dRef = db().collection("merchant_demo_orders").doc();
      batch.set(dRef, { demoOrderId: dRef.id, ...demoOrder, createdAt: FieldValue.serverTimestamp() });
    } else if (["TECHNICIAN_MATCHING", "TECHNICIAN_ACCEPTANCE", "TECHNICIAN_REJECTION", "LOW_SUPPLY_TEST"].includes(scenario.scenarioType)) {
      const demoJob = buildDemoOrderRecord({
        demoType: scenario.scenarioType,
        targetRole: "TECHNICIAN",
        itemName: data.itemName || "مهمة تدريبية لفني (DEMO)",
        category: data.category || "كهرباء",
        district: scenario.region || "مدينة نصر",
        simulationSessionId: sessionId,
        scenarioId,
        correlationId,
      });
      const jRef = db().collection("technician_demo_jobs").doc();
      batch.set(jRef, { demoJobId: jRef.id, ...demoJob, createdAt: FieldValue.serverTimestamp() });
    } else if (["CUSTOMER_REGISTRATION", "SERVICE_REQUEST", "SOS_REQUEST", "HIGH_DEMAND_TEST"].includes(scenario.scenarioType)) {
      const demoReq = buildDemoOrderRecord({
        demoType: scenario.scenarioType,
        targetRole: "CUSTOMER",
        itemName: data.itemName || "طلب تدريب عميل افتراضي (DEMO)",
        category: data.category || "إنقاذ طريق",
        district: scenario.region || "مدينة نصر",
        simulationSessionId: sessionId,
        scenarioId,
        correlationId,
      });
      const rRef = db().collection("customer_demo_requests").doc();
      batch.set(rRef, { demoRequestId: rRef.id, ...demoReq, createdAt: FieldValue.serverTimestamp() });
    }

    batch.update(scenarioRef, {
      status: "COMPLETED",
      lastRunSessionId: sessionId,
      lastRunAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });
    await batch.commit();

    await writeSimulationAudit(auth.uid, callerRole, "RUN_SCENARIO", `simulation_scenarios/${scenarioId}`, {
      correlationId,
      simulationSessionId: sessionId,
      scenarioType: scenario.scenarioType,
    });
    return { ok: true, scenarioId, simulationSessionId: sessionId, outcome: "SANDBOX_EXECUTED", environment: "SANDBOX", correlationId };
  });

  /**
   * 39. Operations Command & Service Recovery Center (Escalations, Assignments, Consent-checked Contact Logs & Location Access Audit).
   */
  const manageServiceEscalation = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = assertOpsOrAdmin(auth);
    const data = request.data || {};
    const action = String(data.action || "").toUpperCase();
    const correlationId = buildCorrelationId("esc");

    if (action === "CREATE") {
      const reason = String(data.escalationReason || "SOS_REQUIRES_HUMAN_FOLLOWUP").toUpperCase();
      if (!ESCALATION_REASONS.includes(reason)) {
        throw new HttpsError("invalid-argument", `Invalid escalationReason. Use ${ESCALATION_REASONS.join(", ")}.`);
      }
      const escId = isValidId(data.escalationId) ? data.escalationId : `esc_${Date.now()}`;
      const docData = {
        escalationId: escId,
        ticketId: isValidId(data.ticketId) ? data.ticketId : null,
        customerUid: isValidId(data.customerUid) ? data.customerUid : null,
        customerDisplayName: data.allowDisplayName ? String(data.customerDisplayName || "").trim().slice(0, 80) : null,
        serviceCategory: String(data.serviceCategory || "عام").trim().slice(0, 60),
        issueDescription: String(data.issueDescription || "").trim().slice(0, 600),
        district: String(data.district || "غير محدد").trim().slice(0, 80),
        escalationReason: reason,
        escalationStatus: "NEW",
        availableTechnicianCount: Number.isFinite(Number(data.availableTechnicianCount)) ? Math.max(0, Number(data.availableTechnicianCount)) : 0,
        busyTechnicianCount: Number.isFinite(Number(data.busyTechnicianCount)) ? Math.max(0, Number(data.busyTechnicianCount)) : 0,
        searchAttempts: Number.isFinite(Number(data.searchAttempts)) ? Math.max(0, Number(data.searchAttempts)) : 0,
        assignedOperationsAgent: null,
        correlationId,
        isSimulation: false,
        environment: "PRODUCTION",
        requestTimestamp: FieldValue.serverTimestamp(),
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      };
      await db().collection("service_escalations").doc(escId).set(docData);
      await writeAuditLog(null, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: "CREATE_ESCALATION",
        targetPath: `service_escalations/${escId}`,
        metadata: { correlationId, reason, ticketId: docData.ticketId },
      });
      return { ok: true, escalationId: escId, escalationStatus: "NEW", correlationId };
    }

    const escalationId = isValidId(data.escalationId) ? data.escalationId : null;
    if (!escalationId) throw new HttpsError("invalid-argument", "Valid escalationId is required.");
    const escRef = db().collection("service_escalations").doc(escalationId);
    const escSnap = await escRef.get();
    if (!escSnap.exists) throw new HttpsError("not-found", "Escalation record not found.");
    const cur = escSnap.data();

    if (action === "ASSIGN") {
      const agentUid = isValidId(data.agentUid) ? data.agentUid : auth.uid;
      await db().collection("operations_assignments").add({
        escalationId,
        ticketId: cur.ticketId || null,
        assignedAgentUid: agentUid,
        assignedByUid: auth.uid,
        correlationId,
        assignedAt: FieldValue.serverTimestamp(),
      });
      await escRef.update({
        assignedOperationsAgent: agentUid,
        escalationStatus: cur.escalationStatus === "NEW" ? "ASSIGNED" : cur.escalationStatus,
        updatedAt: FieldValue.serverTimestamp(),
      });
      await writeAuditLog(null, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: "ASSIGN_ESCALATION",
        targetPath: `service_escalations/${escalationId}`,
        metadata: { correlationId, agentUid },
      });
      return { ok: true, escalationId, assignedOperationsAgent: agentUid, correlationId };
    }

    if (action === "UPDATE_STATUS" || action === "RESOLVE" || action === "CLOSE") {
      const nextStatus = action === "RESOLVE" ? "RESOLVED" : action === "CLOSE" ? "CLOSED" : String(data.nextStatus || "").toUpperCase();
      if (!canTransitionEscalation(cur.escalationStatus, nextStatus)) {
        throw new HttpsError("failed-precondition", `Cannot transition escalation from ${cur.escalationStatus} to ${nextStatus}.`);
      }
      await escRef.update({
        escalationStatus: nextStatus,
        resolutionNote: data.note ? String(data.note).trim().slice(0, 500) : cur.resolutionNote || null,
        updatedAt: FieldValue.serverTimestamp(),
      });
      await writeAuditLog(null, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: `ESCALATION_${nextStatus}`,
        targetPath: `service_escalations/${escalationId}`,
        metadata: { correlationId, from: cur.escalationStatus, to: nextStatus },
      });
      return { ok: true, escalationId, escalationStatus: nextStatus, correlationId };
    }

    if (action === "LOG_CONTACT") {
      const parsed = validateContactLogInput(data);
      if (!parsed.ok) throw new HttpsError("invalid-argument", parsed.error);
      const logRef = db().collection("operations_contact_logs").doc();
      await logRef.set({
        contactLogId: logRef.id,
        escalationId,
        ticketId: cur.ticketId || null,
        operationsAgentId: auth.uid,
        attemptTimestamp: FieldValue.serverTimestamp(),
        correlationId,
        ...parsed.value,
      });
      if (canTransitionEscalation(cur.escalationStatus, "CONTACT_ATTEMPTED")) {
        await escRef.update({ escalationStatus: "CONTACT_ATTEMPTED", updatedAt: FieldValue.serverTimestamp() });
      }
      await writeAuditLog(null, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: "OPS_LOG_CONTACT",
        targetPath: `operations_contact_logs/${logRef.id}`,
        metadata: { correlationId, escalationId, channel: parsed.value.channel, consentStatus: parsed.value.consentStatus },
      });
      return { ok: true, contactLogId: logRef.id, correlationId };
    }

    if (action === "ADD_NOTE") {
      const noteText = String(data.note || "").trim().slice(0, 1000);
      if (noteText.length < 2) throw new HttpsError("invalid-argument", "Note text is required.");
      const noteRef = db().collection("operations_notes").doc();
      await noteRef.set({
        noteId: noteRef.id,
        escalationId,
        authorUid: auth.uid,
        authorRole: callerRole,
        noteText,
        correlationId,
        createdAt: FieldValue.serverTimestamp(),
      });
      return { ok: true, noteId: noteRef.id, correlationId };
    }

    if (action === "LOG_LOCATION_ACCESS") {
      const purpose = String(data.purpose || "").trim().slice(0, 200);
      if (purpose.length < 5) throw new HttpsError("invalid-argument", "Operational purpose is required to access location.");
      await writeAuditLog(null, {
        actorUid: auth.uid,
        actorRole: callerRole,
        action: "OPS_LOCATION_ACCESS",
        targetPath: `service_escalations/${escalationId}`,
        metadata: { correlationId, ticketId: cur.ticketId || null, purpose },
      });
      return { ok: true, logged: true, correlationId };
    }

    throw new HttpsError("invalid-argument", `Unsupported escalation action: ${action}`);
  });

  /**
   * 40. Record an unavailable product or service demand gap (never fabricates real orders).
   */
  const recordDemandGap = onCall(async (request) => {
    const auth = assertSignedIn(request);
    const callerRole = getCallerRole(auth);
    const correlationId = buildCorrelationId("gap");
    const parsed = buildDemandGapRecord(request.data || {});
    if (!parsed.ok) throw new HttpsError("invalid-argument", parsed.error);

    const ref = db().collection("demand_gaps").doc();
    await ref.set({
      gapId: ref.id,
      reportedByUid: auth.uid,
      reportedByRole: callerRole,
      correlationId,
      ...parsed.value,
      createdAt: FieldValue.serverTimestamp(),
    });
    return { ok: true, gapId: ref.id, correlationId };
  });

  /**
   * 41. Separated REAL vs SANDBOX summary + anonymized historical demand insights.
   */
  const getSimulationDashboardSummary = onCall(async (request) => {
    const auth = assertSignedIn(request);
    assertOpsOrAdmin(auth);

    const [
      realSosSnap,
      escalationsSnap,
      demandGapsSnap,
      virtualUsersSnap,
      scenariosSnap,
      simEventsSnap,
      demoOrdersSnap,
      demoJobsSnap,
      recentTicketsSnap,
      globalCfgSnap,
    ] = await Promise.all([
      db().collection("sos_tickets").count().get(),
      db().collection("service_escalations").count().get(),
      db().collection("demand_gaps").count().get(),
      db().collection("virtual_users").count().get(),
      db().collection("simulation_scenarios").count().get(),
      db().collection("simulation_events").count().get(),
      db().collection("merchant_demo_orders").count().get(),
      db().collection("technician_demo_jobs").count().get(),
      db().collection("sos_tickets").orderBy("createdAt", "desc").limit(100).get().catch(() => null),
      db().collection("system_settings").doc("global_config").get(),
    ]);

    const sampledTickets = [];
    if (recentTicketsSnap) {
      recentTicketsSnap.forEach((d) => sampledTickets.push(d.data()));
    }

    return {
      ok: true,
      realProduction: {
        environment: "PRODUCTION",
        sosTicketsCount: realSosSnap.data().count || 0,
        serviceEscalationsCount: escalationsSnap.data().count || 0,
        demandGapsCount: demandGapsSnap.data().count || 0,
      },
      sandboxSimulation: {
        environment: "SANDBOX",
        isSimulation: true,
        virtualUsersCount: virtualUsersSnap.data().count || 0,
        simulationScenariosCount: scenariosSnap.data().count || 0,
        simulationEventsCount: simEventsSnap.data().count || 0,
        merchantDemoOrdersCount: demoOrdersSnap.data().count || 0,
        technicianDemoJobsCount: demoJobsSnap.data().count || 0,
        aiAgentsKillSwitch: globalCfgSnap.exists ? Boolean(globalCfgSnap.data().aiAgentsKillSwitch) : false,
      },
      historicalAggregated: summarizeHistoricalStats(sampledTickets),
    };
  });

  return {
    manageVirtualUserLifecycle,
    upsertSimulationScenario,
    executeSimulationScenario,
    manageServiceEscalation,
    recordDemandGap,
    getSimulationDashboardSummary,
  };
}

module.exports = { createSimulationCenterHandlers };
