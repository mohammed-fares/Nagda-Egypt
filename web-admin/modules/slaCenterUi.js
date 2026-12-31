/**
 * Module 19 — Technician SLA, Penalties & Customer Compensation Center
 * Arabic: إدارة التأخير والغرامات وتعويض العملاء
 * Strictly zero fake KPIs in offline preview mode; real Firestore & Cloud Function wiring when live.
 */
(function () {
  function esc(str) {
    return String(str ?? "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  const DECISIONS = [
    { id: "EXCUSE_APPROVED", ar: "قبول العذر الطارئ", en: "Approve Excuse" },
    { id: "EXCUSE_REJECTED", ar: "رفض العذر الطارئ", en: "Reject Excuse" },
    { id: "PENALTY_WAIVED", ar: "إلغاء الغرامة", en: "Waive Penalty" },
    { id: "PENALTY_REDUCED", ar: "تخفيض الغرامة", en: "Reduce Penalty" },
    { id: "PENALTY_APPLIED", ar: "تطبيق الغرامة القياسية", en: "Apply Penalty" },
    { id: "PENALTY_MULTIPLIED", ar: "مضاعفة الغرامة (اعتماد OWNER)", en: "Multiply Penalty (OWNER)" },
    { id: "CUSTOMER_COMPENSATION_ISSUED", ar: "إصدار تعويض عميل منفصل", en: "Issue Customer Compensation" },
    { id: "CASE_ESCALATED", ar: "تصعيد الحالة للمراجعة", en: "Escalate Case" },
  ];

  function render({ state, isLive, kpiVal, formatTs, statusBadge }) {
    const ar = state.lang === "ar";
    const incidents = state.slaIncidents || [];
    const delayCases = state.delaySupportCases || [];
    const comps = state.customerCompensations || [];
    const pens = state.technicianPenalties || [];

    const incRows = incidents.length
      ? incidents
          .map(
            (i) => `
          <tr>
            <td><code>${esc(i.ticketId || i.id)}</code></td>
            <td>${esc(i.technicianUid || "—")}</td>
            <td>${esc(i.originalEtaMinutes ?? "—")}m</td>
            <td>${statusBadge(i.excuseStatus || "NONE")}</td>
            <td>${statusBadge(i.penaltyStatus || "PENDING_REVIEW")}</td>
            <td>${esc(i.appliedPenaltyEgp ?? 0)} EGP</td>
            <td>${esc(formatTs(i.updatedAt || i.createdAt))}</td>
          </tr>`
          )
          .join("")
      : `<tr><td colspan="7" class="muted">${ar ? "لا توجد حوادث تأخير مسجلة حالياً." : "No late-arrival incidents recorded yet."}</td></tr>`;

    const delayRows = delayCases.length
      ? delayCases
          .map(
            (c) => `
          <tr>
            <td><code>${esc(c.ticketId)}</code></td>
            <td>${esc(c.technicianStatus || "—")}</td>
            <td>${esc(c.elapsedDelaySec ?? 0)}s</td>
            <td>${esc(c.problemDescription || "—")}</td>
            <td>${statusBadge(c.status || "OPEN")}</td>
          </tr>`
          )
          .join("")
      : `<tr><td colspan="5" class="muted">${ar ? "لا توجد بلاغات دعم تأخير مفتوحة." : "No open delay support cases."}</td></tr>`;

    return `
      <div class="kpi-grid">
        <div class="kpi-card">
          <div class="kpi-label">${ar ? "حوادث التأخير (SLA)" : "SLA Incidents"}</div>
          <div class="kpi-value">${kpiVal(isLive ? incidents.length : null)}</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">${ar ? "بلاغات دعم التأخير" : "Delay Support Cases"}</div>
          <div class="kpi-value">${kpiVal(isLive ? delayCases.length : null)}</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">${ar ? "سجلات الغرامات" : "Technician Penalties"}</div>
          <div class="kpi-value">${kpiVal(isLive ? pens.length : null)}</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">${ar ? "تعويضات العملاء المنفصلة" : "Customer Compensations"}</div>
          <div class="kpi-value">${kpiVal(isLive ? comps.length : null)}</div>
        </div>
      </div>

      <div class="card">
        <h3>${ar ? "إدارة التأخير والغرامات وتعويض العملاء" : "Technician SLA, Penalties & Customer Compensation"}</h3>
        <p class="muted">
          ${
            ar
              ? "جميع القرارات المالية تخضع لحدود السياسة المعتمدة وموافقة المالك (OWNER) عند تجاوز الحد. تعويضات العملاء منفصلة تماماً عن رد العربون، ولا يُخصم أي مبلغ من الفني تلقائياً."
              : "All financial decisions enforce configurable policy caps and OWNER oversight for high-value actions. Customer compensation is tracked separately from refunds, and technician earnings are never silently deducted."
          }
        </p>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>${ar ? "رقم البلاغ" : "Ticket"}</th>
                <th>${ar ? "الفني" : "Technician"}</th>
                <th>${ar ? "ETA الأصلي" : "Original ETA"}</th>
                <th>${ar ? "حالة العذر" : "Excuse"}</th>
                <th>${ar ? "حالة الغرامة" : "Penalty Status"}</th>
                <th>${ar ? "القيمة" : "Amount"}</th>
                <th>${ar ? "آخر تحديث" : "Updated"}</th>
              </tr>
            </thead>
            <tbody>${incRows}</tbody>
          </table>
        </div>
      </div>

      <div class="card">
        <h3>${ar ? "بلاغات دعم تأخر الفني (دون إلغاء الطلب)" : "Customer Delay Support Cases (Non-Cancelling)"}</h3>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>${ar ? "البلاغ" : "Ticket"}</th>
                <th>${ar ? "حالة الفني" : "Tech Status"}</th>
                <th>${ar ? "التأخير المنقضي" : "Elapsed Delay"}</th>
                <th>${ar ? "وصف العميل" : "Problem"}</th>
                <th>${ar ? "الحالة" : "Status"}</th>
              </tr>
            </thead>
            <tbody>${delayRows}</tbody>
          </table>
        </div>
      </div>

      <div class="card">
        <h3>${ar ? "القرارات الإدارية المعتمدة (8 أنواع)" : "Supported Administrative Decisions (8 Types)"}</h3>
        <div class="pill-grid">
          ${DECISIONS.map((d) => `<span class="badge gray"><code>${esc(d.id)}</code> — ${esc(ar ? d.ar : d.en)}</span>`).join(" ")}
        </div>
        ${
          isLive
            ? `
          <div class="form-grid" style="margin-top:14px;">
            <input id="slaIncidentId" type="text" placeholder="${ar ? "معرّف الحادثة (inc_...)" : "Incident ID (inc_...)"}" />
            <select id="slaDecisionType">
              ${DECISIONS.map((d) => `<option value="${esc(d.id)}">${esc(d.id)} — ${esc(ar ? d.ar : d.en)}</option>`).join("")}
            </select>
            <input id="slaAmountEgp" type="number" min="0" max="500" placeholder="${ar ? "القيمة (EGP)" : "Amount (EGP)"}" />
            <input id="slaReason" type="text" placeholder="${ar ? "سبب القرار (إلزامي 5 أحرف على الأقل)" : "Mandatory reason (min 5 chars)"}" />
            <button id="slaSubmitDecisionBtn" class="btn btn-primary" type="button">${ar ? "تنفيذ القرار وتوثيقه" : "Submit Audited Decision"}</button>
          </div>`
            : `<p class="muted" style="margin-top:10px;">${ar ? "فعّل firebase-config.js لتنفيذ القرارات مباشرة على الخادم." : "Connect firebase-config.js to execute decisions live on the backend."}</p>`
        }
      </div>
    `;
  }

  function bindEvents({ fb, showToast, refresh }) {
    const btn = document.getElementById("slaSubmitDecisionBtn");
    if (!btn) return;
    btn.addEventListener("click", async () => {
      const incidentId = String(document.getElementById("slaIncidentId")?.value || "").trim();
      const decisionType = String(document.getElementById("slaDecisionType")?.value || "");
      const amountEgp = Number(document.getElementById("slaAmountEgp")?.value || 0);
      const reason = String(document.getElementById("slaReason")?.value || "").trim();
      if (!incidentId || reason.length < 5) {
        showToast("أدخل معرّف الحادثة وسبباً لا يقل عن 5 أحرف", true);
        return;
      }
      try {
        await fb.callFn("decideLateArrivalIncident", { incidentId, decisionType, amountEgp, reason });
        showToast("تم تنفيذ القرار وتوثيقه في سجل التدقيق");
        await refresh();
      } catch (err) {
        showToast(`فشل تنفيذ القرار: ${err.message}`, true);
      }
    });
  }

  window.NAGDA_SLA_UI = { render, bindEvents };
})();
