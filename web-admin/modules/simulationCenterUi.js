/**
 * Nagda Egypt — Virtual Users Control Center, Simulation Scenario Builder,
 * Operations Escalations & Service Recovery, and Demand Gaps UI.
 * Strictly separates REAL / PRODUCTION from SIMULATED / SANDBOX data.
 * Never fabricates live metrics when Firebase is disconnected.
 */
window.NAGDA_SIM_UI = (function () {
  const SCENARIO_TYPES = [
    "CUSTOMER_REGISTRATION",
    "SERVICE_REQUEST",
    "SOS_REQUEST",
    "TECHNICIAN_MATCHING",
    "TECHNICIAN_ACCEPTANCE",
    "TECHNICIAN_REJECTION",
    "MERCHANT_ORDER",
    "PRODUCT_OUT_OF_STOCK",
    "ORDER_CANCELLATION",
    "CHAT_TEST",
    "NOTIFICATION_TEST",
    "ESCALATION_TEST",
    "HIGH_DEMAND_TEST",
    "LOW_SUPPLY_TEST",
    "SYSTEM_FAILURE_TEST",
    "ADMIN_WORKFLOW_TEST",
  ];

  const ESCALATION_REASONS = [
    "NO_TECHNICIAN_AVAILABLE",
    "NO_ACCEPTANCE",
    "DISPATCH_FAILURE",
    "TECHNICIAN_UNRESPONSIVE",
    "LOCATION_ISSUE",
    "COMMUNICATION_ISSUE",
    "PRODUCT_OUT_OF_STOCK",
    "CUSTOMER_COMPLAINT",
    "SERVICE_COMPLETION_FAILURE",
    "PAYMENT_ISSUE",
    "SOS_REQUIRES_HUMAN_FOLLOWUP",
  ];

  function esc(val) {
    return String(val ?? "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function renderSimulation({ state, isLive, kpiVal, formatTs, statusBadge }) {
    const s = state.simSummary || {};
    const real = s.realProduction || {};
    const sbx = s.sandboxSimulation || {};
    const envFilter = state.envFilter || "ALL";
    const showReal = envFilter === "ALL" || envFilter === "REAL" || envFilter === "PRODUCTION";
    const showSandbox = envFilter === "ALL" || envFilter === "SIMULATED" || envFilter === "SANDBOX";
    const vUsers = state.virtualUsers || [];
    const scenarios = state.simScenarios || [];
    const demoOrders = state.demoOrders || [];
    const demoJobs = state.demoJobs || [];

    return `
      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;">
          <div>
            <h3 style="margin:0;">مركز التحكم بالشخصيات الافتراضية والمحاكاة (SANDBOX)</h3>
            <p class="muted">عزل صارم: كل سجل تجريبي يحمل <code>isSimulation=true</code> و <code>environment="SANDBOX"</code> و <code>realTransaction=false</code> ولا يمس المخزون أو المحافظ أو FCM الحقيقية.</p>
          </div>
          <div class="row-actions">
            <select id="simEnvFilter" aria-label="Environment Filter" style="width:auto;">
              <option value="ALL" ${envFilter === "ALL" ? "selected" : ""}>الكل (مفصول بوضوح)</option>
              <option value="REAL" ${envFilter === "REAL" ? "selected" : ""}>REAL (حقيقي فقط)</option>
              <option value="PRODUCTION" ${envFilter === "PRODUCTION" ? "selected" : ""}>PRODUCTION</option>
              <option value="SIMULATED" ${envFilter === "SIMULATED" ? "selected" : ""}>SIMULATED (محاكاة فقط)</option>
              <option value="SANDBOX" ${envFilter === "SANDBOX" ? "selected" : ""}>SANDBOX</option>
            </select>
            <button class="btn btn-primary" type="button" id="vuStopAllBtn" ${isLive() ? "" : "disabled"}>إيقاف شامل (STOP_ALL)</button>
          </div>
        </div>
      </div>

      ${showReal ? `
      <div class="grid-kpi">
        <div class="kpi-card"><div class="kpi-label">PRODUCTION • بلاغات SOS حقيقية</div><div class="kpi-value">${kpiVal(real.sosTicketsCount)}</div><div class="kpi-meta">بيانات فعلية منفصلة</div></div>
        <div class="kpi-card"><div class="kpi-label">PRODUCTION • تصعيدات العمليات</div><div class="kpi-value">${kpiVal(real.serviceEscalationsCount)}</div><div class="kpi-meta">service_escalations</div></div>
        <div class="kpi-card"><div class="kpi-label">PRODUCTION • فجوات الطلب</div><div class="kpi-value">${kpiVal(real.demandGapsCount)}</div><div class="kpi-meta">demand_gaps</div></div>
      </div>` : ""}

      ${showSandbox ? `
      <div class="grid-kpi">
        <div class="kpi-card"><div class="kpi-label">SANDBOX • شخصيات افتراضية</div><div class="kpi-value">${kpiVal(sbx.virtualUsersCount)}</div><div class="kpi-meta">virtual_users</div></div>
        <div class="kpi-card"><div class="kpi-label">SANDBOX • سيناريوهات</div><div class="kpi-value">${kpiVal(sbx.simulationScenariosCount)}</div><div class="kpi-meta">simulation_scenarios</div></div>
        <div class="kpi-card"><div class="kpi-label">SANDBOX • أحداث محاكاة</div><div class="kpi-value">${kpiVal(sbx.simulationEventsCount)}</div><div class="kpi-meta">simulation_events</div></div>
        <div class="kpi-card"><div class="kpi-label">DEMO • طلبات تجار تدريبية</div><div class="kpi-value">${kpiVal(sbx.merchantDemoOrdersCount)}</div><div class="kpi-meta">بدون خصم مخزون حقيقي</div></div>
        <div class="kpi-card"><div class="kpi-label">DEMO • مهام فنيين تدريبية</div><div class="kpi-value">${kpiVal(sbx.technicianDemoJobsCount)}</div><div class="kpi-meta">بدون إشعارات حقيقية</div></div>
        <div class="kpi-card"><div class="kpi-label">حالة Kill-Switch</div><div class="kpi-value">${isLive() ? (sbx.aiAgentsKillSwitch ? "STOPPED" : "READY") : "—"}</div><div class="kpi-meta">system_settings/global_config</div></div>
      </div>

      <div class="grid-2">
        <div class="card">
          <h3>إنشاء شخصية افتراضية (<code>CREATE_VIRTUAL_USER</code>)</h3>
          <form id="vuCreateForm">
            <div class="form-grid">
              <div class="field"><label>الاسم</label><input id="vuName" placeholder="عميل اختبار مدينة نصر" required /></div>
              <div class="field"><label>الدور</label><select id="vuRole"><option value="CUSTOMER">CUSTOMER</option><option value="TECHNICIAN">TECHNICIAN</option><option value="MERCHANT">MERCHANT</option></select></div>
              <div class="field"><label>التطبيق المستهدف</label><select id="vuApp"><option value="CUSTOMER_APP">CUSTOMER_APP</option><option value="TECHNICIAN_APP">TECHNICIAN_APP</option><option value="MERCHANT_APP">MERCHANT_APP</option><option value="ADMIN_WEB">ADMIN_WEB</option><option value="PUBLIC_WEB">PUBLIC_WEB</option></select></div>
              <div class="field"><label>السلوك</label><select id="vuProfile"><option value="NORMAL">NORMAL</option><option value="BUSY">BUSY</option><option value="DELAYED">DELAYED</option><option value="REJECT">REJECT</option><option value="OUT_OF_STOCK">OUT_OF_STOCK</option><option value="HIGH_LOAD">HIGH_LOAD</option></select></div>
              <div class="field"><label>منطقة الاختبار</label><input id="vuRegion" value="مدينة نصر" /></div>
              <div class="field"><label>التخصص/الخدمة</label><input id="vuCat" value="بطارية" /></div>
            </div>
            <button class="btn btn-gold" style="margin-top:10px;" type="submit" ${isLive() ? "" : "disabled"}>إنشاء في SANDBOX</button>
          </form>
        </div>

        <div class="card">
          <h3>منشئ السيناريوهات (16 نوعاً)</h3>
          <form id="scnCreateForm">
            <div class="form-grid">
              <div class="field"><label>اسم السيناريو</label><input id="scnName" placeholder="اختبار عدم توافر فني" required /></div>
              <div class="field"><label>النوع</label><select id="scnType">${SCENARIO_TYPES.map((t) => `<option value="${t}">${t}</option>`).join("")}</select></div>
              <div class="field"><label>الجدولة</label><select id="scnSched"><option value="INSTANT">INSTANT</option><option value="SCHEDULED_AT">SCHEDULED_AT</option><option value="PERIODIC">PERIODIC</option><option value="CONDITIONAL">CONDITIONAL</option></select></div>
              <div class="field"><label>المنطقة</label><input id="scnRegion" value="مدينة نصر" /></div>
              <div class="field"><label>حد المستخدمين</label><input id="scnMaxUsers" type="number" min="1" max="250" value="5" /></div>
              <div class="field"><label>المدة القصوى (ث)</label><input id="scnDur" type="number" min="10" max="3600" value="300" /></div>
            </div>
            <button class="btn btn-primary" style="margin-top:10px;" type="submit" ${isLive() ? "" : "disabled"}>حفظ السيناريو</button>
          </form>
        </div>
      </div>

      <div class="card">
        <h3>الشخصيات الافتراضية (${vUsers.length})</h3>
        <div class="table-wrap">
          <table>
            <thead><tr><th>المعرّف</th><th>الاسم</th><th>الدور</th><th>التطبيق</th><th>المنطقة</th><th>الحالة</th><th>التحكم</th></tr></thead>
            <tbody>
              ${vUsers.length === 0 ? `<tr><td colspan="7" class="muted">لا توجد شخصيات افتراضية مسجّلة (أو غير متصل بـ Firestore).</td></tr>` : vUsers.map((u) => `
                <tr>
                  <td><code>${esc(u.virtualUserId || u.id)}</code></td>
                  <td>${esc(u.displayName)}</td>
                  <td><span class="badge blue">${esc(u.simulationRole)}</span></td>
                  <td><code>${esc(u.targetApplication)}</code></td>
                  <td>${esc(u.testRegion || "—")}</td>
                  <td>${statusBadge(u.status)}</td>
                  <td class="row-actions">
                    <button class="btn btn-green" type="button" data-vu-id="${esc(u.id)}" data-vu-cmd="ACTIVATE_VIRTUAL_USER" ${isLive() ? "" : "disabled"}>تشغيل</button>
                    <button class="btn btn-gold" type="button" data-vu-id="${esc(u.id)}" data-vu-cmd="PAUSE_VIRTUAL_USER" ${isLive() ? "" : "disabled"}>إيقاف مؤقت</button>
                    <button class="btn btn-primary" type="button" data-vu-id="${esc(u.id)}" data-vu-cmd="STOP_VIRTUAL_USER" ${isLive() ? "" : "disabled"}>إيقاف</button>
                    <button class="btn" type="button" data-vu-id="${esc(u.id)}" data-vu-cmd="ARCHIVE_VIRTUAL_USER" ${isLive() ? "" : "disabled"}>أرشفة</button>
                  </td>
                </tr>`).join("")}
            </tbody>
          </table>
        </div>
      </div>

      <div class="grid-2">
        <div class="card">
          <h3>السيناريوهات الجاهزة (${scenarios.length})</h3>
          <div class="table-wrap">
            <table>
              <thead><tr><th>الاسم</th><th>النوع</th><th>الجدولة</th><th>الحالة</th><th>تنفيذ</th></tr></thead>
              <tbody>
                ${scenarios.length === 0 ? `<tr><td colspan="5" class="muted">لا توجد سيناريوهات بعد.</td></tr>` : scenarios.map((sc) => `
                  <tr>
                    <td>${esc(sc.name)}</td>
                    <td><code>${esc(sc.scenarioType)}</code></td>
                    <td><code>${esc(sc.scheduleMode)}</code></td>
                    <td>${statusBadge(sc.status)}</td>
                    <td class="row-actions">
                      <button class="btn btn-gold" type="button" data-scn-id="${esc(sc.id)}" data-scn-action="RUN" ${isLive() ? "" : "disabled"}>تشغيل</button>
                      <button class="btn" type="button" data-scn-id="${esc(sc.id)}" data-scn-action="STOP" ${isLive() ? "" : "disabled"}>إيقاف</button>
                    </td>
                  </tr>`).join("")}
              </tbody>
            </table>
          </div>
        </div>

        <div class="card">
          <h3>السجلات التدريبية المعزولة (DEMO / SIMULATED)</h3>
          <div class="table-wrap">
            <table>
              <thead><tr><th>الوسم</th><th>النوع</th><th>الوصف</th><th>المنطقة</th><th>التاريخ</th></tr></thead>
              <tbody>
                ${[...demoOrders, ...demoJobs].length === 0
                  ? `<tr><td colspan="5" class="muted">لا توجد سجلات DEMO حالياً.</td></tr>`
                  : [...demoOrders, ...demoJobs].slice(0, 10).map((d) => `
                    <tr>
                      <td><span class="badge gold">${esc(d.demoLabel || "DEMO")} / ${esc(d.simulationTag || "SIMULATED")}</span></td>
                      <td><code>${esc(d.demoType)}</code></td>
                      <td>${esc(d.itemName)}</td>
                      <td>${esc(d.district || "—")}</td>
                      <td>${esc(formatTs(d.createdAt))}</td>
                    </tr>`).join("")}
              </tbody>
            </table>
          </div>
        </div>
      </div>` : ""}
    `;
  }

  function renderEscalations({ state, isLive, formatTs, statusBadge }) {
    const escalations = state.serviceEscalations || [];
    const contactLogs = state.opsContactLogs || [];
    const demandGaps = state.demandGaps || [];

    return `
      <div class="grid-2">
        <div class="card">
          <h3>فتح بطاقة تصعيد في غرفة العمليات (<code>service_escalations</code>)</h3>
          <form id="escCreateForm">
            <div class="form-grid">
              <div class="field"><label>رقم التذكرة (اختياري)</label><input id="escTicketId" placeholder="SOS-..." /></div>
              <div class="field"><label>سبب التصعيد</label><select id="escReason">${ESCALATION_REASONS.map((r) => `<option value="${r}">${r}</option>`).join("")}</select></div>
              <div class="field"><label>المنطقة</label><input id="escDistrict" value="مدينة نصر" /></div>
              <div class="field"><label>الخدمة</label><input id="escCat" value="بطارية" /></div>
            </div>
            <div class="field" style="margin-top:8px;"><label>وصف الحالة</label><textarea id="escDesc" required placeholder="عدم استجابة الفنيين خلال المهلة..."></textarea></div>
            <button class="btn btn-primary" style="margin-top:10px;" type="submit" ${isLive() ? "" : "disabled"}>إنشاء بطاقة تصعيد</button>
          </form>
        </div>

        <div class="card">
          <h3>تسجيل فجوة طلب (منتج/خدمة غير متوفرة)</h3>
          <form id="gapCreateForm">
            <div class="form-grid">
              <div class="field"><label>نوع الفجوة</label><select id="gapType"><option value="PRODUCT_OUT_OF_STOCK">PRODUCT_OUT_OF_STOCK</option><option value="NO_TECHNICIAN_AVAILABLE">NO_TECHNICIAN_AVAILABLE</option><option value="SERVICE_NOT_OFFERED">SERVICE_NOT_OFFERED</option></select></div>
              <div class="field"><label>المنتج / الخدمة</label><input id="gapItem" required placeholder="دينامو تويوتا كورولا" /></div>
              <div class="field"><label>المنطقة</label><input id="gapDistrict" value="مدينة نصر" /></div>
              <div class="field"><label>عدد البدائل المقترحة</label><input id="gapAlts" type="number" min="0" value="0" /></div>
            </div>
            <button class="btn btn-gold" style="margin-top:10px;" type="submit" ${isLive() ? "" : "disabled"}>تسجيل في demand_gaps</button>
          </form>
        </div>
      </div>

      <div class="card">
        <h3>البلاغات المتصاعدة (${escalations.length})</h3>
        <div class="table-wrap">
          <table>
            <thead><tr><th>المعرّف</th><th>السبب</th><th>المنطقة</th><th>الحالة</th><th>المسؤول</th><th>إجراءات</th></tr></thead>
            <tbody>
              ${escalations.length === 0 ? `<tr><td colspan="6" class="muted">لا توجد تصعيدات مفتوحة حالياً.</td></tr>` : escalations.map((e) => `
                <tr>
                  <td><code>${esc(e.escalationId || e.id)}</code></td>
                  <td><code>${esc(e.escalationReason)}</code></td>
                  <td>${esc(e.district || "—")}</td>
                  <td>${statusBadge(e.escalationStatus)}</td>
                  <td><code>${esc(e.assignedOperationsAgent || "—")}</code></td>
                  <td class="row-actions">
                    <button class="btn" type="button" data-esc-id="${esc(e.id)}" data-esc-action="ASSIGN" ${isLive() ? "" : "disabled"}>تولي</button>
                    <button class="btn btn-green" type="button" data-esc-id="${esc(e.id)}" data-esc-action="RESOLVE" ${isLive() ? "" : "disabled"}>حل</button>
                    <button class="btn btn-gold" type="button" data-esc-id="${esc(e.id)}" data-esc-action="CLOSE" ${isLive() ? "" : "disabled"}>إغلاق</button>
                    <button class="btn" type="button" data-esc-id="${esc(e.id)}" data-esc-action="LOG_LOCATION_ACCESS" ${isLive() ? "" : "disabled"}>توثيق عرض الموقع</button>
                  </td>
                </tr>`).join("")}
            </tbody>
          </table>
        </div>
      </div>

      <div class="grid-2">
        <div class="card">
          <h3>سجل التواصل مع العملاء (<code>operations_contact_logs</code> — ${contactLogs.length})</h3>
          <div class="table-wrap">
            <table>
              <thead><tr><th>التصعيد</th><th>القناة</th><th>الموافقة</th><th>النتيجة</th><th>الوقت</th></tr></thead>
              <tbody>
                ${contactLogs.length === 0 ? `<tr><td colspan="5" class="muted">لا توجد محاولات تواصل مسجّلة.</td></tr>` : contactLogs.slice(0, 10).map((c) => `
                  <tr>
                    <td><code>${esc(c.escalationId)}</code></td>
                    <td><code>${esc(c.channel)}</code></td>
                    <td>${statusBadge(c.consentStatus)}</td>
                    <td>${esc(c.result)}</td>
                    <td>${esc(formatTs(c.attemptTimestamp))}</td>
                  </tr>`).join("")}
              </tbody>
            </table>
          </div>
        </div>

        <div class="card">
          <h3>فجوات الطلب المسجّلة (<code>demand_gaps</code> — ${demandGaps.length})</h3>
          <div class="table-wrap">
            <table>
              <thead><tr><th>النوع</th><th>المنتج / الخدمة</th><th>المنطقة</th><th>الحالة</th><th>التاريخ</th></tr></thead>
              <tbody>
                ${demandGaps.length === 0 ? `<tr><td colspan="5" class="muted">لا توجد فجوات طلب مسجّلة.</td></tr>` : demandGaps.slice(0, 10).map((g) => `
                  <tr>
                    <td><code>${esc(g.gapType)}</code></td>
                    <td>${esc(g.itemOrService)}</td>
                    <td>${esc(g.district)}</td>
                    <td>${statusBadge(g.status)}</td>
                    <td>${esc(formatTs(g.createdAt))}</td>
                  </tr>`).join("")}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    `;
  }

  function bind({ state, showToast, refreshLiveData, render }) {
    const fb = window.NAGDA_FIREBASE;

    const envSel = document.getElementById("simEnvFilter");
    if (envSel) {
      envSel.addEventListener("change", (e) => {
        state.envFilter = e.target.value;
        render();
      });
    }

    const stopAllBtn = document.getElementById("vuStopAllBtn");
    if (stopAllBtn) {
      stopAllBtn.addEventListener("click", async () => {
        try {
          const res = await fb.callFn("manageVirtualUserLifecycle", { command: "STOP_ALL_VIRTUAL_USERS" });
          showToast(`تم الإيقاف الشامل لـ ${res.stoppedCount} شخصية وتفعيل Kill-Switch`);
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    }

    const vuForm = document.getElementById("vuCreateForm");
    if (vuForm) {
      vuForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
          await fb.callFn("manageVirtualUserLifecycle", {
            command: "CREATE_VIRTUAL_USER",
            displayName: document.getElementById("vuName").value.trim(),
            simulationRole: document.getElementById("vuRole").value,
            targetApplication: document.getElementById("vuApp").value,
            simulationProfile: document.getElementById("vuProfile").value,
            testRegion: document.getElementById("vuRegion").value.trim(),
            testServiceCategory: document.getElementById("vuCat").value.trim(),
          });
          showToast("تم إنشاء الشخصية الافتراضية في SANDBOX");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    }

    document.querySelectorAll("[data-vu-id]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        try {
          await fb.callFn("manageVirtualUserLifecycle", {
            command: btn.getAttribute("data-vu-cmd"),
            virtualUserId: btn.getAttribute("data-vu-id"),
          });
          showToast("تم تنفيذ أمر التحكم على الشخصية الافتراضية");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    });

    const scnForm = document.getElementById("scnCreateForm");
    if (scnForm) {
      scnForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
          await fb.callFn("upsertSimulationScenario", {
            name: document.getElementById("scnName").value.trim(),
            scenarioType: document.getElementById("scnType").value,
            scheduleMode: document.getElementById("scnSched").value,
            region: document.getElementById("scnRegion").value.trim(),
            maxUsers: Number(document.getElementById("scnMaxUsers").value),
            durationSec: Number(document.getElementById("scnDur").value),
          });
          showToast("تم حفظ سيناريو المحاكاة بنجاح");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    }

    document.querySelectorAll("[data-scn-id]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        try {
          await fb.callFn("executeSimulationScenario", {
            scenarioId: btn.getAttribute("data-scn-id"),
            action: btn.getAttribute("data-scn-action"),
          });
          showToast("تم تنفيذ إجراء السيناريو داخل SANDBOX فقط");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    });

    const escForm = document.getElementById("escCreateForm");
    if (escForm) {
      escForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
          await fb.callFn("manageServiceEscalation", {
            action: "CREATE",
            ticketId: document.getElementById("escTicketId").value.trim() || null,
            escalationReason: document.getElementById("escReason").value,
            district: document.getElementById("escDistrict").value.trim(),
            serviceCategory: document.getElementById("escCat").value.trim(),
            issueDescription: document.getElementById("escDesc").value.trim(),
          });
          showToast("تم إنشاء بطاقة التصعيد بنجاح");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    }

    document.querySelectorAll("[data-esc-id]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        const action = btn.getAttribute("data-esc-action");
        try {
          await fb.callFn("manageServiceEscalation", {
            action,
            escalationId: btn.getAttribute("data-esc-id"),
            purpose: action === "LOG_LOCATION_ACCESS" ? "Operational dispatch recovery check" : undefined,
          });
          showToast(`تم تنفيذ الإجراء ${action} وتوثيقه في سجل التدقيق`);
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    });

    const gapForm = document.getElementById("gapCreateForm");
    if (gapForm) {
      gapForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
          await fb.callFn("recordDemandGap", {
            gapType: document.getElementById("gapType").value,
            itemOrService: document.getElementById("gapItem").value.trim(),
            district: document.getElementById("gapDistrict").value.trim(),
            alternativesSuggested: Number(document.getElementById("gapAlts").value),
          });
          showToast("تم تسجيل فجوة الطلب في demand_gaps");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    }
  }

  return { renderSimulation, renderEscalations, bind };
})();
