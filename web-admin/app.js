/**
 * Nagda Egypt — Executive Command Center UI Controller.
 * Honest state policy: never fabricates live KPIs, OAuth connections, or executed mutations.
 */
(function () {
  const SECTIONS = [
    "overview",
    "command",
    "org",
    "agents",
    "workflow",
    "approvals",
    "devices",
    "social",
    "content",
    "crm",
    "legal",
    "ops",
    "escalations",
    "simulation",
    "sla",
    "platform",
    "analytics",
    "rbac",
    "audit",
  ];

  const state = {
    lang: "ar",
    activeSection: "overview",
    statusFilter: "ALL",
    riskSeverityFilter: "ALL",
    metrics: null,
    platformHealth: null,
    dispatchConfig: null,
    pricingConfig: null,
    brandConfig: null,
    sandboxAccounts: [],
    sandboxEvents: [],
    envFilter: "ALL",
    simSummary: null,
    virtualUsers: [],
    simScenarios: [],
    demoOrders: [],
    demoJobs: [],
    serviceEscalations: [],
    opsContactLogs: [],
    demandGaps: [],
    commandOrders: [],
    workflowTasks: [],
    approvalRequests: [],
    orgDepartments: [],
    orgStaff: [],
    aiAgents: [],
    deviceCommands: [],
    remoteConfig: null,
    socialReadiness: [],
    contentItems: [],
    legalRiskCases: [],
    sosTickets: [],
    kycSubmissions: [],
    contactInquiries: [],
    auditLogs: [],
    lastCommandPreview: null,
  };

  function esc(val) {
    return String(val ?? "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function t() {
    return window.NAGDA_I18N[state.lang] || window.NAGDA_I18N.ar;
  }

  function showToast(msg, isError = false) {
    const el = document.getElementById("toast");
    el.textContent = msg;
    el.style.borderColor = isError ? "rgba(230,46,45,0.7)" : "rgba(16,185,129,0.6)";
    el.classList.remove("hidden");
    clearTimeout(showToast._timer);
    showToast._timer = setTimeout(() => el.classList.add("hidden"), 4200);
  }

  function formatTs(ts) {
    if (!ts) return "—";
    if (typeof ts.toDate === "function") return ts.toDate().toLocaleString("ar-EG");
    if (ts.seconds) return new Date(ts.seconds * 1000).toLocaleString("ar-EG");
    return String(ts);
  }

  function statusBadge(status) {
    const s = String(status || "").toUpperCase();
    if (["COMPLETED", "APPROVED", "VERIFIED", "READY", "READY_FOR_OAUTH", "ACKNOWLEDGED"].includes(s)) {
      return `<span class="badge green">${esc(s)}</span>`;
    }
    if (["WAITING_APPROVAL", "PENDING", "CONFIGURATION_REQUIRED", "QUEUED", "HIGH"].includes(s)) {
      return `<span class="badge gold">${esc(s)}</span>`;
    }
    if (["FAILED", "REJECTED", "CANCELLED", "CRITICAL"].includes(s)) {
      return `<span class="badge red">${esc(s)}</span>`;
    }
    if (["IN_PROGRESS", "ASSIGNED", "NEW", "SEARCHING"].includes(s)) {
      return `<span class="badge blue">${esc(s)}</span>`;
    }
    return `<span class="badge gray">${esc(s || "—")}</span>`;
  }

  function isLive() {
    return window.NAGDA_FIREBASE.isLive();
  }

  async function refreshLiveData() {
    if (!isLive()) {
      render();
      return;
    }
    try {
      const fb = window.NAGDA_FIREBASE;
      const [
        metricsRes,
        socialRes,
        orders,
        tasks,
        approvals,
        depts,
        staff,
        agents,
        devCmds,
        rCfg,
        content,
        risks,
        sos,
        kyc,
        inquiries,
        logs,
        healthRes,
        dispCfg,
        priceCfg,
        brandCfg,
        sbxAccounts,
        sbxEvents,
        simSummaryRes,
        vUsers,
        sScenarios,
        dOrders,
        dJobs,
        escalations,
        contactLogs,
        gaps,
      ] = await Promise.all([
        fb.callFn("getCommandCenterMetrics").catch(() => null),
        fb.callFn("checkSocialOAuthReadiness").catch(() => null),
        fb.fetchCollection("command_orders", 30),
        fb.fetchCollection("workflow_tasks", 50),
        fb.fetchCollection("approval_requests", 40),
        fb.fetchCollection("org_departments", 30, "id"),
        fb.fetchCollection("org_staff", 50, "updatedAt"),
        fb.fetchCollection("ai_agents", 20, "id"),
        fb.fetchCollection("device_commands", 30),
        fb.fetchDoc("app_remote_config/global").catch(() => null),
        fb.fetchCollection("content_items", 30),
        fb.fetchCollection("legal_risk_cases", 30),
        fb.fetchCollection("sos_tickets", 30),
        fb.fetchCollection("kyc_submissions", 40, "submittedAt"),
        fb.fetchCollection("contact_inquiries", 30),
        fb.fetchCollection("audit_logs", 40),
        fb.callFn("getPlatformHealthSummary").catch(() => null),
        fb.fetchDoc("system_settings/dispatch_config").catch(() => null),
        fb.fetchDoc("system_settings/pricing_config").catch(() => null),
        fb.fetchDoc("system_settings/brand_config").catch(() => null),
        fb.fetchCollection("sandbox_accounts", 30, "updatedAt").catch(() => []),
        fb.fetchCollection("sandbox_events", 30).catch(() => []),
        fb.callFn("getSimulationDashboardSummary").catch(() => null),
        fb.fetchCollection("virtual_users", 50, "updatedAt").catch(() => []),
        fb.fetchCollection("simulation_scenarios", 40, "updatedAt").catch(() => []),
        fb.fetchCollection("merchant_demo_orders", 20).catch(() => []),
        fb.fetchCollection("technician_demo_jobs", 20).catch(() => []),
        fb.fetchCollection("service_escalations", 40).catch(() => []),
        fb.fetchCollection("operations_contact_logs", 30, "attemptTimestamp").catch(() => []),
        fb.fetchCollection("demand_gaps", 30).catch(() => []),
        fb.callFn("listSlaIncidents").catch(() => null),
      ]);
      state.metrics = metricsRes || null;
      state.platformHealth = healthRes || null;
      state.dispatchConfig = dispCfg || null;
      state.pricingConfig = priceCfg || null;
      state.brandConfig = brandCfg || null;
      state.sandboxAccounts = sbxAccounts || [];
      state.sandboxEvents = sbxEvents || [];
      state.simSummary = simSummaryRes || null;
      state.virtualUsers = vUsers || [];
      state.simScenarios = sScenarios || [];
      state.demoOrders = dOrders || [];
      state.demoJobs = dJobs || [];
      state.serviceEscalations = escalations || [];
      state.opsContactLogs = contactLogs || [];
      state.demandGaps = gaps || [];
      state.slaIncidents = slaRes?.incidents || [];
      state.delaySupportCases = slaRes?.delaySupportCases || [];
      state.customerCompensations = slaRes?.compensations || [];
      state.technicianPenalties = slaRes?.penalties || [];
      state.socialReadiness = socialRes?.platforms || [];
      state.commandOrders = orders;
      state.workflowTasks = tasks;
      state.approvalRequests = approvals;
      state.orgDepartments = depts;
      state.orgStaff = staff;
      state.aiAgents = agents;
      state.deviceCommands = devCmds;
      state.remoteConfig = rCfg;
      state.contentItems = content;
      state.legalRiskCases = risks;
      state.sosTickets = sos;
      state.kycSubmissions = kyc;
      state.contactInquiries = inquiries;
      state.auditLogs = logs;
      showToast("تم تحديث البيانات الفعلية من Firestore");
    } catch (err) {
      showToast(`تعذر التحديث: ${err.message}`, true);
    }
    render();
  }

  function renderNav() {
    const dict = t();
    const navList = document.getElementById("navList");
    navList.innerHTML = SECTIONS.map(
      (id) => `
      <button type="button" class="nav-btn ${state.activeSection === id ? "active" : ""}" data-nav="${id}">
        <span>${esc(dict.nav[id])}</span>
        ${id === "approvals" && state.approvalRequests.filter((a) => a.status === "PENDING").length > 0
          ? `<span class="badge gold">${state.approvalRequests.filter((a) => a.status === "PENDING").length}</span>`
          : ""}
      </button>`
    ).join("");
    navList.querySelectorAll("[data-nav]").forEach((btn) => {
      btn.addEventListener("click", () => {
        state.activeSection = btn.getAttribute("data-nav");
        document.getElementById("sidebar").classList.remove("open");
        render();
      });
    });
  }

  function renderTopbarAndBanner() {
    const dict = t();
    const fbState = window.NAGDA_FIREBASE.getState();
    document.documentElement.lang = state.lang;
    document.documentElement.dir = state.lang === "ar" ? "rtl" : "ltr";
    document.getElementById("brandTitle").textContent = dict.brandTitle;
    document.getElementById("brandSub").textContent = dict.brandSub;
    document.getElementById("pageTitle").textContent = dict.nav[state.activeSection] || dict.brandTitle;
    document.getElementById("langToggleBtn").textContent = dict.toggleLang;
    document.getElementById("refreshBtn").textContent = dict.refreshBtn;

    const authBtn = document.getElementById("authBtn");
    const roleBadge = document.getElementById("roleBadge");
    const banner = document.getElementById("statusBanner");

    if (!fbState.configured) {
      authBtn.disabled = true;
      authBtn.textContent = dict.signInGoogle;
      roleBadge.textContent = "OFFLINE PREVIEW";
      roleBadge.className = "badge gold";
      banner.className = "banner warning";
      banner.innerHTML = `<div><strong>${esc(dict.modeOfflineTitle)}</strong><p>${esc(dict.modeOfflineDesc)}</p></div><span class="badge gold">${esc(dict.labels.configRequired)}</span>`;
    } else if (!fbState.user) {
      authBtn.disabled = false;
      authBtn.textContent = dict.signInGoogle;
      roleBadge.textContent = dict.modeSignedOut;
      roleBadge.className = "badge gray";
      banner.className = "banner warning";
      banner.innerHTML = `<div><strong>${esc(dict.modeSignedOut)}</strong><p>سجّل الدخول بحساب Google المعتمد للوصول إلى Firestore و Cloud Functions.</p></div>`;
    } else {
      authBtn.disabled = false;
      authBtn.textContent = dict.signOut;
      roleBadge.textContent = `${fbState.role || "USER"} • ${fbState.user.email || ""}`;
      roleBadge.className = "badge green";
      banner.className = "banner live";
      banner.innerHTML = `<div><strong>${esc(dict.modeLiveTitle)}</strong><p>المشروع: ${esc(fbState.config?.projectId || "")} • قاعدة البيانات: ${esc(fbState.config?.databaseId || "default")}</p></div><button class="btn btn-gold" id="bootstrapBtn" type="button">${esc(dict.bootstrapBtn)}</button>`;
      const bBtn = document.getElementById("bootstrapBtn");
      if (bBtn) {
        bBtn.addEventListener("click", async () => {
          try {
            const res = await window.NAGDA_FIREBASE.callFn("bootstrapCommandCenter");
            showToast(`تمت تهيئة ${res.departments} أقسام و ${res.agents} وكلاء بنجاح`);
            refreshLiveData();
          } catch (err) {
            showToast(`فشلت التهيئة: ${err.message}`, true);
          }
        });
      }
    }
  }

  function kpiVal(v) {
    return isLive() && v !== null && v !== undefined ? esc(v) : "—";
  }

  function renderOverview() {
    const m = state.metrics;
    return `
      <div class="grid-kpi">
        <div class="kpi-card"><div class="kpi-label">المستخدمون المسجلون</div><div class="kpi-value">${kpiVal(m?.usersCount)}</div><div class="kpi-meta">${isLive() ? "فعلي • Firestore" : "بانتظار الاتصال"}</div></div>
        <div class="kpi-card"><div class="kpi-label">بلاغات SOS الموحدة</div><div class="kpi-value">${kpiVal(m?.sosTicketsCount)}</div><div class="kpi-meta">${isLive() ? "فعلي • sos_tickets" : "بانتظار الاتصال"}</div></div>
        <div class="kpi-card"><div class="kpi-label">المهام التنفيذية</div><div class="kpi-value">${kpiVal(m?.tasksCount)}</div><div class="kpi-meta">${isLive() ? "فعلي • workflow_tasks" : "بانتظار الاتصال"}</div></div>
        <div class="kpi-card"><div class="kpi-label">الموافقات المعلقة</div><div class="kpi-value">${kpiVal(m?.pendingApprovalsCount)}</div><div class="kpi-meta">${isLive() ? "فعلي • approval_requests" : "بانتظار الاتصال"}</div></div>
        <div class="kpi-card"><div class="kpi-label">المخاطر والحالات القانونية</div><div class="kpi-value">${kpiVal(m?.openRisksCount)}</div><div class="kpi-meta">${isLive() ? "فعلي • legal_risk_cases" : "بانتظار الاتصال"}</div></div>
        <div class="kpi-card"><div class="kpi-label">عناصر المحتوى</div><div class="kpi-value">${kpiVal(m?.contentCount)}</div><div class="kpi-meta">${isLive() ? "فعلي • content_items" : "بانتظار الاتصال"}</div></div>
        <div class="kpi-card"><div class="kpi-label">استفسارات الموقع الرسمي</div><div class="kpi-value">${kpiVal(m?.inquiriesCount)}</div><div class="kpi-meta">${isLive() ? "فعلي • contact_inquiries" : "بانتظار الاتصال"}</div></div>
        <div class="kpi-card"><div class="kpi-label">سجلات التدقيق</div><div class="kpi-value">${kpiVal(m?.auditLogsCount)}</div><div class="kpi-meta">${isLive() ? "فعلي • audit_logs" : "بانتظار الاتصال"}</div></div>
      </div>

      <div class="grid-2">
        <div class="card">
          <h3>جاهزية مكونات المنظومة</h3>
          <div class="table-wrap">
            <table>
              <thead><tr><th>المكوّن</th><th>الحالة الفعلية</th><th>ملاحظة</th></tr></thead>
              <tbody>
                <tr><td>قواعد Firestore وRBAC الجديدة</td><td><span class="badge green">CODE COMPLETE</span></td><td>تغطي 15 دوراً و11 مجموعة جديدة لمركز القيادة</td></tr>
                <tr><td>Multi-Agent Cloud Functions</td><td><span class="badge green">CODE COMPLETE</span></td><td>11 دالة قابلة للاستدعاء + محرك commandEngine.js</td></tr>
                <tr><td>التحكم الآمن في أجهزة Android</td><td><span class="badge green">CODE COMPLETE</span></td><td>4 أوامر مسموحة فقط + Remote Config + Telemetry</td></tr>
                <tr><td>ربط منصات التواصل والإعلانات (7)</td><td><span class="badge gold">CONFIGURATION REQUIRED</span></td><td>يلزم OAuth / API Tokens حقيقية من المالك</td></tr>
                <tr><td>توقيع الإصدار وFirebase Prod</td><td><span class="badge gold">CONFIGURATION REQUIRED</span></td><td>مطلوب my-upload-key.jks ومطابقة project_id</td></tr>
              </tbody>
            </table>
          </div>
        </div>
        <div class="card">
          <h3>ضوابط الأمان والحوكمة النشطة</h3>
          <ul class="list-tight">
            <li>جميع العمليات الحساسة (النشر، القواعد، الصلاحيات، الإعلانات المدفوعة، الحذف، السحب المالي) تمر عبر بوابة موافقة <strong>OWNER / SUPER_ADMIN</strong>.</li>
            <li>الوكلاء الذكيون (<code>AI_AGENT</code>) لا يملكون وصولاً غير مقيد للإنتاج أو الأسرار أو الميزانيات.</li>
            <li>التحكم عن بُعد في أجهزة Android محصور في 4 أوامر تشغيلية آمنة فقط دون أي تجسس أو وصول للكاميرا/الميكروفون/الملفات.</li>
            <li>رمز الوصول (OTP) معزول في <code>sos_tickets/{id}/secrets/arrival</code> وممحوّ من الإشعارات السحابية.</li>
          </ul>
        </div>
      </div>
    `;
  }

  function renderCommandCenter() {
    const preview = state.lastCommandPreview;
    return `
      <div class="card">
        <h3>إصدار أمر تشغيلي باللغة العربية أو الإنجليزية</h3>
        <p class="muted">يحلّل المحرك النية ويُوزّع المهام على الأقسام والوكلاء المتخصصين، ويُوقف تلقائياً أي إجراء حساس بانتظار موافقة المدير العام.</p>
        <form id="commandForm">
          <div class="field">
            <label for="cmdInput">الأمر التنفيذي</label>
            <textarea id="cmdInput" placeholder="مثال: حلل أداء الفنيين والعملاء في مدينة نصر واقترح حملة تسويق مدفوعة ومحتوى ريلز"></textarea>
          </div>
          <div class="row-actions" style="margin-top:10px;">
            <button class="btn" type="button" id="previewCmdBtn">معاينة خطة التوزيع (محلياً)</button>
            <button class="btn btn-primary" type="submit" ${isLive() ? "" : "disabled"}>إرسال وتنفيذ عبر Cloud Function</button>
          </div>
        </form>
      </div>

      ${preview ? `
      <div class="card">
        <h3>خطة التنفيذ المقترحة ${preview.requiresApproval ? `<span class="badge gold">يتطلب موافقة OWNER</span>` : `<span class="badge green">داخلي آمن</span>`}</h3>
        <p><strong>القسم الأساسي:</strong> <code>${esc(preview.primaryDepartment)}</code> • <strong>الوكيل:</strong> <code>${esc(preview.primaryAgent)}</code></p>
        ${preview.approvalTypes?.length ? `<p><strong>بوابات الموافقة المطلوبة:</strong> ${preview.approvalTypes.map((a) => `<span class="badge red">${esc(a)}</span>`).join(" ")}</p>` : ""}
        <ol class="list-tight">${(preview.planSteps || []).map((s) => `<li>${esc(s)}</li>`).join("")}</ol>
      </div>` : ""}

      <div class="card">
        <h3>سجل الأوامر التنفيذية (${state.commandOrders.length})</h3>
        <div class="table-wrap">
          <table>
            <thead><tr><th>الأمر</th><th>القسم الأساسي</th><th>الحالة</th><th>الموافقة</th><th>التاريخ</th></tr></thead>
            <tbody>
              ${state.commandOrders.length === 0 ? `<tr><td colspan="5" class="muted">لا توجد أوامر مسجّلة بعد (أو غير متصل بـ Firestore).</td></tr>` : state.commandOrders.map((o) => `
                <tr>
                  <td>${esc(o.rawCommand || o.normalizedCommand)}</td>
                  <td><code>${esc(o.primaryDepartment)}</code></td>
                  <td>${statusBadge(o.status)}</td>
                  <td>${o.requiresApproval ? `<span class="badge gold">OWNER</span>` : `<span class="badge green">AUTO</span>`}</td>
                  <td>${esc(formatTs(o.createdAt))}</td>
                </tr>`).join("")}
            </tbody>
          </table>
        </div>
      </div>
    `;
  }

  function renderOrg() {
    const depts = state.orgDepartments.length ? state.orgDepartments : window.NAGDA_CATALOG.departments;
    return `
      <div class="grid-2">
        <div class="card">
          <h3>الهيكل الإداري (8 إدارات تحت إشراف OWNER → CEO)</h3>
          <div class="table-wrap">
            <table>
              <thead><tr><th>الإدارة</th><th>دور المدير</th><th>الوكيل</th><th>KPIs</th></tr></thead>
              <tbody>
                ${depts.map((d) => `
                  <tr>
                    <td><strong>${esc(d.nameAr)}</strong><div class="muted">${esc(d.id)}</div></td>
                    <td><code>${esc(d.managerRole)}</code></td>
                    <td><code>${esc(d.agentId)}</code></td>
                    <td>${(d.kpis || []).map((k) => `<span class="badge gray">${esc(k)}</span>`).join(" ")}</td>
                  </tr>`).join("")}
              </tbody>
            </table>
          </div>
        </div>
        <div class="card">
          <h3>إضافة / تحديث موظف أو وحدة</h3>
          <form id="staffForm">
            <div class="form-grid">
              <div class="field"><label>معرّف الموظف (ID)</label><input id="staffId" placeholder="emp_ops_01" required /></div>
              <div class="field"><label>الاسم</label><input id="staffName" placeholder="أحمد محمود" required /></div>
              <div class="field"><label>البريد الإلكتروني</label><input id="staffEmail" type="email" placeholder="user@example.com" /></div>
              <div class="field"><label>الدور</label><select id="staffRole">
                <option value="DEPARTMENT_MANAGER">DEPARTMENT_MANAGER</option>
                <option value="EMPLOYEE">EMPLOYEE</option>
                <option value="OPERATIONS">OPERATIONS</option>
                <option value="SUPPORT">SUPPORT</option>
                <option value="FINANCE">FINANCE</option>
                <option value="AUDITOR">AUDITOR</option>
                <option value="REVIEWER">REVIEWER</option>
              </select></div>
              <div class="field"><label>الإدارة</label><select id="staffDept">
                ${window.NAGDA_CATALOG.departments.map((d) => `<option value="${esc(d.id)}">${esc(d.nameAr)}</option>`).join("")}
              </select></div>
            </div>
            <button class="btn btn-primary" style="margin-top:10px;" type="submit" ${isLive() ? "" : "disabled"}>حفظ في Firestore (upsertOrgUnit)</button>
          </form>
          <h3 style="margin-top:18px;">الموظفون المسجّلون (${state.orgStaff.length})</h3>
          <div class="muted">${state.orgStaff.length === 0 ? "لا يوجد موظفون مسجّلون بعد." : state.orgStaff.map((s) => `<div>• <strong>${esc(s.name || s.id)}</strong> — <code>${esc(s.role)}</code> (${esc(s.departmentId)})</div>`).join("")}</div>
        </div>
      </div>
    `;
  }

  function renderAgents() {
    const agents = state.aiAgents.length ? state.aiAgents : window.NAGDA_CATALOG.aiAgents;
    return `
      <div class="grid-3">
        ${agents.map((a) => `
          <div class="card">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
              <h3>${esc(a.nameAr)}</h3>
              ${statusBadge(a.status || "READY")}
            </div>
            <div class="muted">المعرّف: <code>${esc(a.id)}</code> • القسم: <code>${esc(a.departmentId)}</code></div>
            <p class="muted" style="margin:8px 0 4px;">الأدوات المصرّح بها:</p>
            <div class="chip-row">${(a.allowedTools || []).map((t) => `<span class="badge blue">${esc(t)}</span>`).join("")}</div>
            <p class="muted" style="margin:8px 0 4px;">يتطلب موافقة OWNER لـ:</p>
            <div class="chip-row">${(a.requiresApprovalFor || []).map((r) => `<span class="badge gold">${esc(r)}</span>`).join("")}</div>
          </div>`).join("")}
      </div>
    `;
  }

  function renderWorkflow() {
    const filtered = state.statusFilter === "ALL"
      ? state.workflowTasks
      : state.workflowTasks.filter((task) => task.status === state.statusFilter);
    return `
      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;margin-bottom:10px;">
          <h3 style="margin:0;">سير العمل والمهام (${filtered.length})</h3>
          <select id="taskStatusFilter" style="width:auto;">
            <option value="ALL">كل الحالات</option>
            ${window.NAGDA_CATALOG.workflowStatuses.map((s) => `<option value="${s}" ${state.statusFilter === s ? "selected" : ""}>${s}</option>`).join("")}
          </select>
        </div>
        <div class="table-wrap">
          <table>
            <thead><tr><th>المهمة</th><th>القسم / الوكيل</th><th>الحالة</th><th>إجراءات التحويل</th></tr></thead>
            <tbody>
              ${filtered.length === 0 ? `<tr><td colspan="4" class="muted">لا توجد مهام في هذه الحالة.</td></tr>` : filtered.map((task) => {
                const nexts = window.NAGDA_CATALOG.workflowTransitions[task.status] || [];
                return `
                  <tr>
                    <td><strong>${esc(task.title || task.id)}</strong><div class="muted">${esc(task.commandId || "")}</div></td>
                    <td><code>${esc(task.departmentId)}</code> / <code>${esc(task.agentId)}</code></td>
                    <td>${statusBadge(task.status)}</td>
                    <td class="row-actions">
                      ${nexts.map((n) => `<button class="btn" type="button" data-task-id="${esc(task.id)}" data-next-status="${n}" ${isLive() ? "" : "disabled"}>→ ${n}</button>`).join("")}
                    </td>
                  </tr>`;
              }).join("")}
            </tbody>
          </table>
        </div>
      </div>
    `;
  }

  function renderApprovals() {
    return `
      <div class="card">
        <h3>بوابة موافقات المالك والمدير العام (OWNER / SUPER_ADMIN)</h3>
        <p class="muted">العمليات عالية الأثر لا تُنفّذ أبداً بشكل تلقائي. القرار يوثّق في <code>audit_logs</code> غير القابل للتعديل.</p>
        <div class="table-wrap">
          <table>
            <thead><tr><th>نوع الإجراء</th><th>الوصف</th><th>الحالة</th><th>مقدم الطلب</th><th>قرار المالك</th></tr></thead>
            <tbody>
              ${state.approvalRequests.length === 0 ? `<tr><td colspan="5" class="muted">لا توجد طلبات موافقة حالياً.</td></tr>` : state.approvalRequests.map((req) => `
                <tr>
                  <td><span class="badge red">${esc(req.actionType)}</span></td>
                  <td>${esc(req.summary || req.id)}</td>
                  <td>${statusBadge(req.status)}</td>
                  <td><code>${esc(req.requestedByRole || req.requestedBy || "—")}</code></td>
                  <td class="row-actions">
                    ${req.status === "PENDING" ? `
                      <button class="btn btn-green" type="button" data-approval-id="${esc(req.id)}" data-decision="APPROVED" ${isLive() ? "" : "disabled"}>اعتماد</button>
                      <button class="btn btn-primary" type="button" data-approval-id="${esc(req.id)}" data-decision="REJECTED" ${isLive() ? "" : "disabled"}>رفض</button>
                    ` : `<span class="muted">${esc(req.decidedBy || "تم القرار")}</span>`}
                  </td>
                </tr>`).join("")}
            </tbody>
          </table>
        </div>
      </div>
    `;
  }

  function renderDevices() {
    const r = state.remoteConfig || { maintenanceMode: false, maintenanceMessageAr: "", minSupportedVersion: "1.0", featureFlags: {} };
    return `
      <div class="grid-2">
        <div class="card">
          <h3>إرسال أمر تشغيلي آمن لجهاز Android</h3>
          <p class="muted">الأوامر المسموحة فقط: <code>SYNC_DATA</code>, <code>REFRESH_CONFIG</code>, <code>SHOW_MAINTENANCE</code>, <code>PING_STATUS</code> (لا كاميرا، لا مايكروفون، لا ملفات).</p>
          <form id="deviceCmdForm">
            <div class="form-grid">
              <div class="field"><label>Target UID</label><input id="devTargetUid" placeholder="uid المستخدم" required /></div>
              <div class="field"><label>Device ID (اختياري)</label><input id="devTargetId" placeholder="dev_xxxx" /></div>
              <div class="field"><label>نوع الأمر الآمن</label><select id="devCmdType">
                ${window.NAGDA_CATALOG.safeDeviceCommands.map((c) => `<option value="${c.id}">${c.id} — ${esc(c.labelAr)}</option>`).join("")}
              </select></div>
            </div>
            <button class="btn btn-primary" style="margin-top:10px;" type="submit" ${isLive() ? "" : "disabled"}>إرسال الأمر الآمن (FCM + Firestore)</button>
          </form>
        </div>

        <div class="card">
          <h3>Remote Config & Feature Flags (<code>app_remote_config/global</code>)</h3>
          <form id="remoteConfigForm">
            <div class="form-grid">
              <div class="field"><label>وضع الصيانة</label><select id="rcMaintenance"><option value="false" ${!r.maintenanceMode ? "selected" : ""}>معطّل (تشغيل طبيعي)</option><option value="true" ${r.maintenanceMode ? "selected" : ""}>مفعّل (تنبيه صيانة)</option></select></div>
              <div class="field"><label>أقل إصدار مدعوم</label><input id="rcMinVer" value="${esc(r.minSupportedVersion || "1.0")}" /></div>
            </div>
            <div class="field" style="margin-top:8px;"><label>رسالة الصيانة (عربي)</label><input id="rcMsg" value="${esc(r.maintenanceMessageAr || "")}" placeholder="مثال: جاري تحديث الأنظمة خلال 10 دقائق" /></div>
            <button class="btn btn-gold" style="margin-top:10px;" type="submit" ${isLive() ? "" : "disabled"}>تحديث الإعدادات عن بُعد</button>
          </form>
        </div>
      </div>

      <div class="card">
        <h3>سجل أوامر الأجهزة المرسلة (${state.deviceCommands.length})</h3>
        <div class="table-wrap">
          <table>
            <thead><tr><th>المستخدم</th><th>الأمر</th><th>الحالة</th><th>النتيجة من الجهاز</th><th>التاريخ</th></tr></thead>
            <tbody>
              ${state.deviceCommands.length === 0 ? `<tr><td colspan="5" class="muted">لا توجد أوامر أجهزة مسجّلة.</td></tr>` : state.deviceCommands.map((c) => `
                <tr>
                  <td><code>${esc(c.targetUid)}</code></td>
                  <td><code>${esc(c.commandType)}</code></td>
                  <td>${statusBadge(c.status)}</td>
                  <td>${esc(c.resultMessage || "—")}</td>
                  <td>${esc(formatTs(c.createdAt))}</td>
                </tr>`).join("")}
            </tbody>
          </table>
        </div>
      </div>
    `;
  }

  function renderSocial() {
    const list = state.socialReadiness.length ? state.socialReadiness : window.NAGDA_CATALOG.socialPlatforms.map((p) => ({
      ...p,
      missingEnvKeys: p.envKeys,
      status: "CONFIGURATION_REQUIRED",
    }));
    return `
      <div class="card">
        <h3>حالة التكامل الرسمي مع المنصات السبع</h3>
        <p class="muted">لا تُعرض أي منصة كمتصلة قبل ضبط مفاتيح OAuth / API الرسمية على الخادم واختبارها فعلياً.</p>
        <div class="table-wrap">
          <table>
            <thead><tr><th>المنصة</th><th>الحالة</th><th>الصلاحيات المطلوبة (Scopes)</th><th>متغيرات البيئة المطلوبة</th></tr></thead>
            <tbody>
              ${list.map((p) => `
                <tr>
                  <td><strong>${esc(p.displayName)}</strong><div class="muted">${esc(p.platformId)}</div></td>
                  <td>${statusBadge(p.status)}</td>
                  <td>${(p.scopesRequired || []).map((s) => `<span class="badge gray">${esc(s)}</span>`).join(" ")}</td>
                  <td>${(p.missingEnvKeys || []).length ? p.missingEnvKeys.map((k) => `<span class="badge gold">${esc(k)}</span>`).join(" ") : `<span class="badge green">مضبوطة</span>`}</td>
                </tr>`).join("")}
            </tbody>
          </table>
        </div>
      </div>
    `;
  }

  function renderContentFactory() {
    return `
      <div class="grid-2">
        <div class="card">
          <h3>إنشاء مسودة محتوى (AR / EN + Reels Script)</h3>
          <form id="contentForm">
            <div class="form-grid">
              <div class="field"><label>العنوان</label><input id="cntTitle" placeholder="نصائح تفادي ارتفاع حرارة المحرك" required /></div>
              <div class="field"><label>المنصة</label><select id="cntPlatform">
                ${window.NAGDA_CATALOG.socialPlatforms.map((p) => `<option value="${esc(p.platformId)}">${esc(p.displayName)}</option>`).join("")}
              </select></div>
              <div class="field"><label>اللغة</label><select id="cntLang"><option value="AR">العربية (AR)</option><option value="EN">English (EN)</option><option value="BILINGUAL">ثنائي اللغة</option></select></div>
            </div>
            <div class="field" style="margin-top:8px;"><label>النص التسويقي (Copy)</label><textarea id="cntCopy" placeholder="اكتب نص المنشور..." required></textarea></div>
            <div class="field" style="margin-top:8px;"><label>سيناريو Reels / Shorts (اختياري)</label><textarea id="cntReel" placeholder="المشهد 1: ..."></textarea></div>
            <button class="btn btn-primary" style="margin-top:10px;" type="submit" ${isLive() ? "" : "disabled"}>حفظ كمسودة للمراجعة (createContentDraft)</button>
          </form>
        </div>
        <div class="card">
          <h3>قائمة المحتوى والمسودات (${state.contentItems.length})</h3>
          <div class="table-wrap">
            <table>
              <thead><tr><th>العنوان</th><th>المنصة</th><th>الحالة</th><th>التاريخ</th></tr></thead>
              <tbody>
                ${state.contentItems.length === 0 ? `<tr><td colspan="4" class="muted">لا توجد مسودات محفوظة بعد.</td></tr>` : state.contentItems.map((i) => `
                  <tr><td>${esc(i.title)}</td><td><code>${esc(i.platform)}</code></td><td>${statusBadge(i.status)}</td><td>${esc(formatTs(i.createdAt))}</td></tr>`).join("")}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    `;
  }

  function renderCrm() {
    return `
      <div class="grid-3">
        ${window.NAGDA_CATALOG.crmSegments.map((seg) => `
          <div class="card">
            <h3>${esc(seg.nameAr)}</h3>
            <p class="muted">${esc(seg.descAr)}</p>
            <div class="badge gray">شريحة جاهزة • تتغذى من users و sos_tickets</div>
          </div>`).join("")}
      </div>
      <div class="card">
        <h3>استفسارات العملاء من الموقع الرسمي (${state.contactInquiries.length})</h3>
        <div class="table-wrap">
          <table>
            <thead><tr><th>الاسم</th><th>البريد</th><th>الموضوع</th><th>الرسالة</th><th>الحالة</th></tr></thead>
            <tbody>
              ${state.contactInquiries.length === 0 ? `<tr><td colspan="5" class="muted">لا توجد استفسارات محمّلة حالياً.</td></tr>` : state.contactInquiries.map((q) => `
                <tr><td>${esc(q.name)}</td><td>${esc(q.email)}</td><td>${esc(q.topic)}</td><td>${esc(q.message)}</td><td>${statusBadge(q.status)}</td></tr>`).join("")}
            </tbody>
          </table>
        </div>
      </div>
    `;
  }

  function renderLegal() {
    const filtered = state.riskSeverityFilter === "ALL"
      ? state.legalRiskCases
      : state.legalRiskCases.filter((c) => c.severity === state.riskSeverityFilter);
    return `
      <div class="grid-2">
        <div class="card">
          <h3>تسجيل حالة قانونية أو خطر تشغيلي</h3>
          <form id="riskForm">
            <div class="form-grid">
              <div class="field"><label>العنوان</label><input id="riskTitle" placeholder="محاولة دخول غير مصرح بها" required /></div>
              <div class="field"><label>درجة الخطورة</label><select id="riskSeverity"><option value="LOW">LOW</option><option value="MEDIUM" selected>MEDIUM</option><option value="HIGH">HIGH</option><option value="CRITICAL">CRITICAL</option></select></div>
              <div class="field"><label>الفئة</label><input id="riskCategory" value="OPERATIONAL_COMPLIANCE" /></div>
            </div>
            <div class="field" style="margin-top:8px;"><label>التفاصيل والأدلة</label><textarea id="riskDetails" required></textarea></div>
            <button class="btn btn-primary" style="margin-top:10px;" type="submit" ${isLive() ? "" : "disabled"}>تسجيل وتصعيد بشري (createRiskCase)</button>
          </form>
        </div>
        <div class="card">
          <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:8px;">
            <h3 style="margin:0;">سجل المخاطر والنزاعات (${filtered.length})</h3>
            <select id="riskFilter" style="width:auto;">
              <option value="ALL">الكل</option>
              <option value="CRITICAL" ${state.riskSeverityFilter === "CRITICAL" ? "selected" : ""}>CRITICAL</option>
              <option value="HIGH" ${state.riskSeverityFilter === "HIGH" ? "selected" : ""}>HIGH</option>
              <option value="MEDIUM" ${state.riskSeverityFilter === "MEDIUM" ? "selected" : ""}>MEDIUM</option>
              <option value="LOW" ${state.riskSeverityFilter === "LOW" ? "selected" : ""}>LOW</option>
            </select>
          </div>
          <div class="table-wrap">
            <table>
              <thead><tr><th>الحالة</th><th>الخطورة</th><th>المراجعة البشرية</th><th>التاريخ</th></tr></thead>
              <tbody>
                ${filtered.length === 0 ? `<tr><td colspan="4" class="muted">لا توجد حالات مسجّلة.</td></tr>` : filtered.map((c) => `
                  <tr><td>${esc(c.title)}</td><td>${statusBadge(c.severity)}</td><td>${c.humanReviewRequired ? `<span class="badge gold">إلزامي</span>` : "اختياري"}</td><td>${esc(formatTs(c.createdAt))}</td></tr>`).join("")}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    `;
  }

  function renderOps() {
    return `
      <div class="card">
        <h3>بلاغات الاستغاثة الموحدة (<code>sos_tickets</code> — ${state.sosTickets.length})</h3>
        <p class="muted">ملاحظة أمنية: رمز الوصول <code>arrivalOtp</code> معزول داخل <code>secrets/arrival</code> ولا يُعرض أبداً في لوحة العمليات العامة أو للفنيين.</p>
        <div class="table-wrap">
          <table>
            <thead><tr><th>رقم التذكرة</th><th>العميل</th><th>المركبة</th><th>الموقع</th><th>الحالة</th><th>إجراء خادمي</th></tr></thead>
            <tbody>
              ${state.sosTickets.length === 0 ? `<tr><td colspan="6" class="muted">لا توجد بلاغات في sos_tickets حالياً.</td></tr>` : state.sosTickets.map((s) => {
                const tid = s.ticketId || s.id;
                return `
                <tr>
                  <td><code>${esc(tid)}</code></td>
                  <td>${esc(s.customer?.name || "—")}</td>
                  <td>${esc(s.vehicle?.brandModel || "—")}</td>
                  <td>${esc(s.location?.address || "—")}</td>
                  <td>${statusBadge(s.status)}</td>
                  <td class="row-actions">
                    <button class="btn" type="button" data-sos-id="${esc(tid)}" data-sos-next="SEARCHING" ${isLive() ? "" : "disabled"}>بحث</button>
                    <button class="btn btn-gold" type="button" data-sos-id="${esc(tid)}" data-sos-next="WAITING" ${isLive() ? "" : "disabled"}>انتظار</button>
                    <button class="btn btn-primary" type="button" data-sos-id="${esc(tid)}" data-sos-next="CANCELLED" ${isLive() ? "" : "disabled"}>إلغاء</button>
                  </td>
                </tr>`;
              }).join("")}
            </tbody>
          </table>
        </div>
      </div>

      <div class="grid-2">
        <div class="card">
          <h3>مراجعة طلبات توثيق الفنيين والتجار (<code>kyc_submissions</code> — ${state.kycSubmissions.length})</h3>
          <div class="table-wrap">
            <table>
              <thead><tr><th>المستخدم</th><th>الهوية المهنية</th><th>الحالة</th><th>قرار المراجع</th></tr></thead>
              <tbody>
                ${state.kycSubmissions.length === 0 ? `<tr><td colspan="4" class="muted">لا توجد طلبات KYC قيد المراجعة حالياً.</td></tr>` : state.kycSubmissions.map((k) => `
                  <tr>
                    <td><code>${esc(k.uid || k.id)}</code></td>
                    <td>${esc(k.professionalId || "—")}</td>
                    <td>${statusBadge(k.status)}</td>
                    <td class="row-actions">
                      <button class="btn btn-green" type="button" data-kyc-uid="${esc(k.uid || k.id)}" data-kyc-status="VERIFIED" ${isLive() ? "" : "disabled"}>اعتماد</button>
                      <button class="btn btn-primary" type="button" data-kyc-uid="${esc(k.uid || k.id)}" data-kyc-status="REJECTED" ${isLive() ? "" : "disabled"}>رفض</button>
                    </td>
                  </tr>`).join("")}
              </tbody>
            </table>
          </div>
        </div>

        <div class="card">
          <h3>إصدار Custom Claims والصلاحيات (<code>assignUserRole</code>)</h3>
          <p class="muted">منح دور <code>TECHNICIAN</code> مع <code>verified=true</code> يتم حصرياً عبر الخادم ويوثّق في <code>audit_logs</code>.</p>
          <form id="assignRoleForm">
            <div class="form-grid">
              <div class="field"><label>User UID</label><input id="roleTargetUid" placeholder="uid المستخدم" required /></div>
              <div class="field"><label>الدور</label><select id="roleSelect">
                <option value="TECHNICIAN">TECHNICIAN</option>
                <option value="MERCHANT">MERCHANT</option>
                <option value="OPERATIONS">OPERATIONS</option>
                <option value="SUPPORT">SUPPORT</option>
                <option value="FINANCE">FINANCE</option>
                <option value="REVIEWER">REVIEWER</option>
                <option value="CONTENT_MANAGER">CONTENT_MANAGER</option>
                <option value="AUDITOR">AUDITOR</option>
                <option value="CUSTOMER">CUSTOMER</option>
              </select></div>
              <div class="field"><label>توثيق KYC</label><select id="roleVerified"><option value="true">معتمد (true)</option><option value="false">غير معتمد (false)</option></select></div>
            </div>
            <button class="btn btn-gold" style="margin-top:10px;" type="submit" ${isLive() ? "" : "disabled"}>تطبيق الصلاحية على الخادم</button>
          </form>
        </div>
      </div>
    `;
  }

  function renderAnalytics() {
    return `
      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;">
          <div>
            <h3 style="margin:0;">التقارير التنفيذية والتحليلات BI</h3>
            <p class="muted">التصدير يعمل فعلياً بصيغة CSV (UTF-8 BOM للعربية في Excel) والطباعة / PDF مباشرة.</p>
          </div>
          <div class="row-actions">
            <button class="btn btn-gold" id="exportCsvBtn" type="button">${esc(t().exportCsvBtn)}</button>
            <button class="btn" id="exportPdfBtn" type="button">${esc(t().exportPdfBtn)}</button>
          </div>
        </div>
        <div class="table-wrap" style="margin-top:12px;">
          <table>
            <thead><tr><th>المؤشر</th><th>القيمة</th><th>المصدر</th></tr></thead>
            <tbody>
              <tr><td>إجمالي المستخدمين</td><td>${kpiVal(state.metrics?.usersCount)}</td><td>Firestore Count</td></tr>
              <tr><td>إجمالي بلاغات SOS</td><td>${kpiVal(state.metrics?.sosTicketsCount)}</td><td>Firestore Count</td></tr>
              <tr><td>إجمالي المهام التنفيذية</td><td>${kpiVal(state.metrics?.tasksCount)}</td><td>Firestore Count</td></tr>
              <tr><td>طلبات الموافقة</td><td>${kpiVal(state.metrics?.pendingApprovalsCount)}</td><td>Firestore Count</td></tr>
              <tr><td>المخاطر القانونية</td><td>${kpiVal(state.metrics?.openRisksCount)}</td><td>Firestore Count</td></tr>
              <tr><td>عناصر المحتوى</td><td>${kpiVal(state.metrics?.contentCount)}</td><td>Firestore Count</td></tr>
              <tr><td>سجلات التدقيق</td><td>${kpiVal(state.metrics?.auditLogsCount)}</td><td>Firestore Count</td></tr>
            </tbody>
          </table>
        </div>
      </div>
    `;
  }

  function renderRbac() {
    return `
      <div class="card">
        <h3>مصفوفة الصلاحيات الموحدة (16 دوراً عبر Android + Functions + Admin)</h3>
        <div class="table-wrap">
          <table>
            <thead><tr><th>الدور</th><th>النطاق</th><th>Android</th><th>Cloud Functions</th><th>لوحة الإدارة</th></tr></thead>
            <tbody>
              ${window.NAGDA_CATALOG.rbacMatrix.map((r) => `
                <tr>
                  <td><code>${esc(r.role)}</code></td>
                  <td>${esc(r.scopeAr)}</td>
                  <td>${esc(r.android)}</td>
                  <td>${esc(r.functions)}</td>
                  <td>${esc(r.admin)}</td>
                </tr>`).join("")}
            </tbody>
          </table>
        </div>
      </div>
    `;
  }

  function renderAudit() {
    return `
      <div class="card">
        <h3>سجل التدقيق غير القابل للتعديل (<code>audit_logs</code> — ${state.auditLogs.length})</h3>
        <div class="table-wrap">
          <table>
            <thead><tr><th>الإجراء</th><th>الفاعل</th><th>الدور</th><th>المسار</th><th>التاريخ</th></tr></thead>
            <tbody>
              ${state.auditLogs.length === 0 ? `<tr><td colspan="5" class="muted">لا توجد سجلات محمّلة حالياً.</td></tr>` : state.auditLogs.map((l) => `
                <tr>
                  <td><code>${esc(l.action)}</code></td>
                  <td><code>${esc(l.actorUid)}</code></td>
                  <td><span class="badge gray">${esc(l.actorRole)}</span></td>
                  <td><code>${esc(l.targetPath)}</code></td>
                  <td>${esc(formatTs(l.createdAt))}</td>
                </tr>`).join("")}
            </tbody>
          </table>
        </div>
      </div>
    `;
  }

  function bindSectionEvents() {
    const previewBtn = document.getElementById("previewCmdBtn");
    if (previewBtn) {
      previewBtn.addEventListener("click", () => {
        const val = document.getElementById("cmdInput").value.trim();
        if (!val) return showToast("أدخل نص الأمر أولاً", true);
        state.lastCommandPreview = window.NAGDA_CATALOG.previewAnalyzeCommand(val);
        render();
      });
    }
    const cmdForm = document.getElementById("commandForm");
    if (cmdForm) {
      cmdForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        const val = document.getElementById("cmdInput").value.trim();
        if (!val) return showToast("أدخل نص الأمر أولاً", true);
        try {
          const res = await window.NAGDA_FIREBASE.callFn("submitExecutiveCommand", { command: val });
          state.lastCommandPreview = res.plan;
          showToast(res.requiresApproval ? "تم إرسال الأمر وإنشاء طلب موافقة للمالك" : "تم تنفيذ التخطيط وإسناد المهام بنجاح");
          await refreshLiveData();
        } catch (err) {
          showToast(`فشل إرسال الأمر: ${err.message}`, true);
        }
      });
    }

    const staffForm = document.getElementById("staffForm");
    if (staffForm) {
      staffForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
          await window.NAGDA_FIREBASE.callFn("upsertOrgUnit", {
            kind: "STAFF",
            id: document.getElementById("staffId").value.trim(),
            name: document.getElementById("staffName").value.trim(),
            email: document.getElementById("staffEmail").value.trim(),
            role: document.getElementById("staffRole").value,
            departmentId: document.getElementById("staffDept").value,
          });
          showToast("تم حفظ بيانات الموظف بنجاح");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    }

    const taskFilter = document.getElementById("taskStatusFilter");
    if (taskFilter) {
      taskFilter.addEventListener("change", (e) => {
        state.statusFilter = e.target.value;
        render();
      });
    }
    document.querySelectorAll("[data-task-id]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        try {
          await window.NAGDA_FIREBASE.callFn("transitionWorkflowTask", {
            taskId: btn.getAttribute("data-task-id"),
            nextStatus: btn.getAttribute("data-next-status"),
          });
          showToast("تم تحديث حالة المهمة");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    });

    document.querySelectorAll("[data-approval-id]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        try {
          await window.NAGDA_FIREBASE.callFn("decideApprovalRequest", {
            requestId: btn.getAttribute("data-approval-id"),
            decision: btn.getAttribute("data-decision"),
          });
          showToast("تم تسجيل قرار المالك في سجل التدقيق");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    });

    const devForm = document.getElementById("deviceCmdForm");
    if (devForm) {
      devForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
          await window.NAGDA_FIREBASE.callFn("sendDeviceCommand", {
            targetUid: document.getElementById("devTargetUid").value.trim(),
            targetDeviceId: document.getElementById("devTargetId").value.trim(),
            commandType: document.getElementById("devCmdType").value,
          });
          showToast("تم إرسال الأمر الآمن للجهاز");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    }

    const rcForm = document.getElementById("remoteConfigForm");
    if (rcForm) {
      rcForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
          await window.NAGDA_FIREBASE.callFn("updateRemoteConfig", {
            maintenanceMode: document.getElementById("rcMaintenance").value === "true",
            minSupportedVersion: document.getElementById("rcMinVer").value.trim(),
            maintenanceMessageAr: document.getElementById("rcMsg").value.trim(),
          });
          showToast("تم تحديث app_remote_config/global بنجاح");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    }

    const cntForm = document.getElementById("contentForm");
    if (cntForm) {
      cntForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
          await window.NAGDA_FIREBASE.callFn("createContentDraft", {
            title: document.getElementById("cntTitle").value.trim(),
            platform: document.getElementById("cntPlatform").value,
            language: document.getElementById("cntLang").value,
            copyText: document.getElementById("cntCopy").value.trim(),
            reelScript: document.getElementById("cntReel").value.trim(),
          });
          showToast("تم إنشاء المسودة بنجاح");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    }

    const riskForm = document.getElementById("riskForm");
    if (riskForm) {
      riskForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
          await window.NAGDA_FIREBASE.callFn("createRiskCase", {
            title: document.getElementById("riskTitle").value.trim(),
            severity: document.getElementById("riskSeverity").value,
            category: document.getElementById("riskCategory").value.trim(),
            details: document.getElementById("riskDetails").value.trim(),
          });
          showToast("تم تسجيل حالة المخاطر بنجاح");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    }

    const riskFilter = document.getElementById("riskFilter");
    if (riskFilter) {
      riskFilter.addEventListener("change", (e) => {
        state.riskSeverityFilter = e.target.value;
        render();
      });
    }

    const csvBtn = document.getElementById("exportCsvBtn");
    if (csvBtn) {
      csvBtn.addEventListener("click", () => {
        const m = state.metrics || {};
        window.NAGDA_EXPORT.downloadCsv(
          "nagda-egypt-command-report.csv",
          ["Metric", "Value", "Source"],
          [
            ["usersCount", m.usersCount ?? "N/A", isLive() ? "Firestore" : "Offline"],
            ["sosTicketsCount", m.sosTicketsCount ?? "N/A", isLive() ? "Firestore" : "Offline"],
            ["tasksCount", m.tasksCount ?? "N/A", isLive() ? "Firestore" : "Offline"],
            ["pendingApprovalsCount", m.pendingApprovalsCount ?? "N/A", isLive() ? "Firestore" : "Offline"],
            ["openRisksCount", m.openRisksCount ?? "N/A", isLive() ? "Firestore" : "Offline"],
            ["contentCount", m.contentCount ?? "N/A", isLive() ? "Firestore" : "Offline"],
            ["auditLogsCount", m.auditLogsCount ?? "N/A", isLive() ? "Firestore" : "Offline"],
          ]
        );
        showToast("تم تصدير ملف CSV بنجاح");
      });
    }

    const pdfBtn = document.getElementById("exportPdfBtn");
    if (pdfBtn) {
      pdfBtn.addEventListener("click", () => window.NAGDA_EXPORT.printReport());
    }

    document.querySelectorAll("[data-sos-id]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        try {
          await window.NAGDA_FIREBASE.callFn("transitionSosTicket", {
            ticketId: btn.getAttribute("data-sos-id"),
            nextStatus: btn.getAttribute("data-sos-next"),
            note: "Admin dashboard transition",
          });
          showToast("تم تحديث حالة بلاغ SOS عبر الخادم");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    });

    document.querySelectorAll("[data-kyc-uid]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        try {
          await window.NAGDA_FIREBASE.callFn("reviewKycDocument", {
            targetUid: btn.getAttribute("data-kyc-uid"),
            kycStatus: btn.getAttribute("data-kyc-status"),
            note: "Reviewed via Admin Command Center",
          });
          showToast("تم تحديث حالة KYC وتوثيقها في audit_logs");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    });

    const assignRoleForm = document.getElementById("assignRoleForm");
    if (assignRoleForm) {
      assignRoleForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
          const verified = document.getElementById("roleVerified").value === "true";
          await window.NAGDA_FIREBASE.callFn("assignUserRole", {
            targetUid: document.getElementById("roleTargetUid").value.trim(),
            role: document.getElementById("roleSelect").value,
            verified,
            kycStatus: verified ? "VERIFIED" : "PENDING",
          });
          showToast("تم تحديث Custom Claims في Firebase Auth");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    }
    if (window.NAGDA_PLATFORM_UI) {
      window.NAGDA_PLATFORM_UI.bind({ state, showToast, refreshLiveData });
    }
    if (window.NAGDA_SIM_UI) {
      window.NAGDA_SIM_UI.bind({ state, showToast, refreshLiveData, render });
    }
  }

  function render() {
    renderNav();
    renderTopbarAndBanner();
    const views = {
      overview: renderOverview,
      command: renderCommandCenter,
      org: renderOrg,
      agents: renderAgents,
      workflow: renderWorkflow,
      approvals: renderApprovals,
      devices: renderDevices,
      social: renderSocial,
      content: renderContentFactory,
      crm: renderCrm,
      legal: renderLegal,
      ops: renderOps,
      escalations: () => window.NAGDA_SIM_UI.renderEscalations({ state, isLive, formatTs, statusBadge }),
      simulation: () => window.NAGDA_SIM_UI.renderSimulation({ state, isLive, kpiVal, formatTs, statusBadge }),
      sla: () => window.NAGDA_SLA_UI.render({ state, isLive, kpiVal, formatTs, statusBadge }),
      platform: () => window.NAGDA_PLATFORM_UI.render({ state, isLive, kpiVal, formatTs, statusBadge }),
      analytics: renderAnalytics,
      rbac: renderRbac,
      audit: renderAudit,
    };
    const container = document.getElementById("viewContainer");
    container.innerHTML = (views[state.activeSection] || renderOverview)();
    bindSectionEvents();
    if (state.activeSection === "sla" && window.NAGDA_SLA_UI?.bindEvents) {
      window.NAGDA_SLA_UI.bindEvents({ fb: window.NAGDA_FIREBASE, showToast, refresh: refreshLiveData });
    }
  }

  document.addEventListener("DOMContentLoaded", async () => {
    document.getElementById("menuToggleBtn").addEventListener("click", () => {
      document.getElementById("sidebar").classList.toggle("open");
    });
    document.getElementById("langToggleBtn").addEventListener("click", () => {
      state.lang = state.lang === "ar" ? "en" : "ar";
      render();
    });
    document.getElementById("refreshBtn").addEventListener("click", () => refreshLiveData());
    document.getElementById("authBtn").addEventListener("click", async () => {
      const fb = window.NAGDA_FIREBASE;
      try {
        if (fb.getState().user) {
          await fb.signOut();
          showToast("تم تسجيل الخروج");
        } else {
          await fb.signInWithGoogle();
          showToast("تم تسجيل الدخول بنجاح");
        }
      } catch (err) {
        showToast(`خطأ في المصادقة: ${err.message}`, true);
      }
    });

    await window.NAGDA_FIREBASE.init(() => refreshLiveData());
    render();
  });
})();
