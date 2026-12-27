/**
 * Nagda Egypt — Centralized Platform Controls (Dispatch/Waitlist, Pricing, Brand Identity, Sandbox Simulation & Health).
 * Strictly honest UI: displays "—" when offline, requires live Firebase & Cloud Functions for mutations.
 */
window.NAGDA_PLATFORM_UI = (function () {
  function esc(val) {
    return String(val ?? "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function render({ state, isLive, kpiVal, formatTs, statusBadge }) {
    const d = state.dispatchConfig || {
      version: "—",
      customerWaitTimeoutSec: 300,
      technicianResponseTimeoutSec: 60,
      acceptanceTimeoutSec: 90,
      reassignTimeoutSec: 180,
      primaryAreaSearchSec: 120,
      nearbyAreaSearchSec: 180,
      maxTotalWaitSec: 900,
      merchantResponseTimeoutSec: 120,
      merchantPrepTimeoutSec: 900,
      adminEscalationSec: 300,
      heartbeatMaxStaleSec: 180,
      busyMessageAr:
        "نعتذر، جميع الفنيين والصنايعية المتاحين في منطقتك مشغولون حاليًا. إدارة نجدة مصر تتابع طلبك وتهتم بتوفير الخدمة لك، ونعمل على إيجاد فني مناسب من خلال الخيارات المتاحة. سنقوم بإشعارك فور توفر الخدمة.",
      busyMessageEn:
        "We apologize, all available technicians in your area are currently busy. Nagda Egypt operations are actively tracking your request and working to assign a suitable technician. We will notify you as soon as service becomes available.",
    };
    const p = state.pricingConfig || {
      version: "—",
      currency: "EGP",
      baseDispatchFeeEgp: 150,
      scooterFeeEgp: 45,
      perKmRateEgp: 12,
      platformCommissionPct: 12,
      vatPct: 14,
      minOrderFeeEgp: 80,
      maxOrderFeeEgp: 25000,
      cancellationFeeAfterAcceptEgp: 50,
      activeDiscountPct: 0,
    };
    const b = state.brandConfig || { version: "—", dynamic: {}, rebuildRequiredAssets: [] };
    const dyn = b.dynamic || {};
    const h = state.platformHealth?.counts || {};
    const killSwitch = Boolean(state.platformHealth?.aiAgentsKillSwitch);

    return `
      <div class="grid-kpi">
        <div class="kpi-card"><div class="kpi-label">بلاغات في الانتظار (WAITING)</div><div class="kpi-value">${kpiVal(h.waitingSosCount)}</div><div class="kpi-meta">${isLive() ? "فعلي • sos_tickets" : "بانتظار الاتصال"}</div></div>
        <div class="kpi-card"><div class="kpi-label">أقفال البلاغات النشطة</div><div class="kpi-value">${kpiVal(h.activeLocksCount)}</div><div class="kpi-meta">${isLive() ? "فعلي • active_sos_locks" : "بانتظار الاتصال"}</div></div>
        <div class="kpi-card"><div class="kpi-label">الأرقام الموحدة (E.164)</div><div class="kpi-value">${kpiVal(h.phoneIdentitiesCount)}</div><div class="kpi-meta">${isLive() ? "فعلي • phone_identities" : "بانتظار الاتصال"}</div></div>
        <div class="kpi-card"><div class="kpi-label">حركات دفتر المخزون</div><div class="kpi-value">${kpiVal(h.inventoryLedgerCount)}</div><div class="kpi-meta">${isLive() ? "فعلي • inventory_ledger" : "بانتظار الاتصال"}</div></div>
        <div class="kpi-card"><div class="kpi-label">حسابات المحاكاة (SANDBOX)</div><div class="kpi-value">${kpiVal(h.sandboxAccountsCount)}</div><div class="kpi-meta">${isLive() ? "معزولة تماماً" : "بانتظار الاتصال"}</div></div>
        <div class="kpi-card"><div class="kpi-label">إصدارات الإعدادات المحفوظة</div><div class="kpi-value">${kpiVal(h.configVersionsCount)}</div><div class="kpi-meta">${isLive() ? "فعلي • config_versions" : "بانتظار الاتصال"}</div></div>
      </div>

      <div class="grid-2">
        <div class="card">
          <h3>مدد الانتظار ورسالة عدم توافر الفنيين (<code>dispatch_config</code> • v${esc(d.version)})</h3>
          <form id="dispatchConfigForm">
            <div class="form-grid">
              <div class="field"><label>انتظار العميل (ث)</label><input id="dcCustWait" type="number" min="30" max="3600" value="${esc(d.customerWaitTimeoutSec)}" /></div>
              <div class="field"><label>استجابة الفني (ث)</label><input id="dcTechResp" type="number" min="15" max="600" value="${esc(d.technicianResponseTimeoutSec)}" /></div>
              <div class="field"><label>قبول الطلب (ث)</label><input id="dcAccept" type="number" min="15" max="600" value="${esc(d.acceptanceTimeoutSec)}" /></div>
              <div class="field"><label>إعادة التوزيع (ث)</label><input id="dcReassign" type="number" min="30" max="1800" value="${esc(d.reassignTimeoutSec)}" /></div>
              <div class="field"><label>البحث الأساسي (ث)</label><input id="dcPrimary" type="number" min="30" max="1200" value="${esc(d.primaryAreaSearchSec)}" /></div>
              <div class="field"><label>المناطق المجاورة (ث)</label><input id="dcNearby" type="number" min="30" max="1800" value="${esc(d.nearbyAreaSearchSec)}" /></div>
              <div class="field"><label>الحد الأقصى للانتظار (ث)</label><input id="dcMaxWait" type="number" min="120" max="7200" value="${esc(d.maxTotalWaitSec)}" /></div>
              <div class="field"><label>استجابة التاجر (ث)</label><input id="dcMerchResp" type="number" min="30" max="1800" value="${esc(d.merchantResponseTimeoutSec)}" /></div>
              <div class="field"><label>تجهيز طلب التاجر (ث)</label><input id="dcMerchPrep" type="number" min="60" max="14400" value="${esc(d.merchantPrepTimeoutSec)}" /></div>
              <div class="field"><label>التصعيد الإداري (ث)</label><input id="dcEscalate" type="number" min="60" max="3600" value="${esc(d.adminEscalationSec)}" /></div>
            </div>
            <div class="field" style="margin-top:8px;"><label>رسالة عدم التوافر (عربي)</label><textarea id="dcMsgAr">${esc(d.busyMessageAr)}</textarea></div>
            <div class="field" style="margin-top:8px;"><label>Busy Message (English)</label><textarea id="dcMsgEn">${esc(d.busyMessageEn)}</textarea></div>
            <button class="btn btn-primary" style="margin-top:10px;" type="submit" ${isLive() ? "" : "disabled"}>حفظ إصدار جديد (updateDispatchConfig)</button>
          </form>
        </div>

        <div class="card">
          <h3>التسعير المركزي (<code>pricing_config</code> • v${esc(p.version)})</h3>
          <p class="muted">تُحتسب الأسعار على الخادم فقط وتُثبّت كلقطة غير قابلة للتعديل (<code>pricingSnapshot</code>) عند إنشاء كل بلاغ أو طلب شراء.</p>
          <form id="pricingConfigForm">
            <div class="form-grid">
              <div class="field"><label>العملة</label><select id="pcCurrency"><option value="EGP" ${p.currency === "EGP" ? "selected" : ""}>EGP</option><option value="USD" ${p.currency === "USD" ? "selected" : ""}>USD</option></select></div>
              <div class="field"><label>رسوم الاستدعاء الأساسية</label><input id="pcBaseFee" type="number" min="0" value="${esc(p.baseDispatchFeeEgp)}" /></div>
              <div class="field"><label>رسوم السكوتر/الانتقال</label><input id="pcScooter" type="number" min="0" value="${esc(p.scooterFeeEgp)}" /></div>
              <div class="field"><label>سعر الكيلومتر</label><input id="pcPerKm" type="number" min="0" value="${esc(p.perKmRateEgp)}" /></div>
              <div class="field"><label>عمولة المنصة (%)</label><input id="pcComm" type="number" step="0.5" min="0" max="50" value="${esc(p.platformCommissionPct)}" /></div>
              <div class="field"><label>ضريبة القيمة المضافة (%)</label><input id="pcVat" type="number" step="0.5" min="0" max="30" value="${esc(p.vatPct)}" /></div>
              <div class="field"><label>الحد الأدنى</label><input id="pcMin" type="number" min="0" value="${esc(p.minOrderFeeEgp)}" /></div>
              <div class="field"><label>الحد الأقصى</label><input id="pcMax" type="number" min="100" value="${esc(p.maxOrderFeeEgp)}" /></div>
              <div class="field"><label>رسوم الإلغاء بعد القبول</label><input id="pcCancel" type="number" min="0" value="${esc(p.cancellationFeeAfterAcceptEgp)}" /></div>
              <div class="field"><label>خصم نشط (%)</label><input id="pcDisc" type="number" step="0.5" min="0" max="50" value="${esc(p.activeDiscountPct)}" /></div>
            </div>
            <button class="btn btn-gold" style="margin-top:10px;" type="submit" ${isLive() ? "" : "disabled"}>حفظ إصدار التسعير (updatePricingConfig)</button>
          </form>
        </div>
      </div>

      <div class="grid-2">
        <div class="card">
          <h3>الهوية البصرية والمحتوى الديناميكي (<code>brand_config</code> • v${esc(b.version)})</h3>
          <p class="muted"><strong>موارد تتطلب إعادة بناء التطبيق APK (غير ديناميكية):</strong> <code>app_launcher_icon</code>, <code>android_app_name</code>, <code>embedded_ttf_fonts</code>, <code>notification_small_icon</code>.</p>
          <form id="brandConfigForm">
            <div class="form-grid">
              <div class="field"><label>اللون الأساسي</label><input id="bcPrimary" value="${esc(dyn.primaryColorHex || "#E62E2D")}" /></div>
              <div class="field"><label>اللون الثانوي (الذهبي)</label><input id="bcSecondary" value="${esc(dyn.secondaryColorHex || "#D4AF37")}" /></div>
              <div class="field"><label>الاسم (عربي)</label><input id="bcWordAr" value="${esc(dyn.wordmarkAr || "نجدة مصر")}" /></div>
              <div class="field"><label>Wordmark (EN)</label><input id="bcWordEn" value="${esc(dyn.wordmarkEn || "Nagda Egypt")}" /></div>
              <div class="field"><label>رابط الشعار الداخلي (HTTPS)</label><input id="bcLogoUrl" value="${esc(dyn.logoUrl || "")}" placeholder="https://..." /></div>
              <div class="field"><label>رقم الدعم المعروض</label><input id="bcPhone" value="${esc(dyn.supportPhoneDisplay || "19123")}" /></div>
            </div>
            <div class="field" style="margin-top:8px;"><label>الأسئلة الشائعة (عربي)</label><textarea id="bcFaqAr">${esc(dyn.faqAr || "")}</textarea></div>
            <button class="btn btn-primary" style="margin-top:10px;" type="submit" ${isLive() ? "" : "disabled"}>نشر الهوية الديناميكية (updateBrandConfig)</button>
          </form>
        </div>

        <div class="card">
          <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
            <h3 style="margin:0;">الحسابات الافتراضية ومحاكاة الوكلاء (SANDBOX)</h3>
            <button class="btn ${killSwitch ? "btn-green" : "btn-primary"}" type="button" id="aiKillSwitchBtn" ${isLive() ? "" : "disabled"}>
              ${killSwitch ? "إعادة تشغيل الوكلاء" : "إيقاف طارئ للوكلاء (Kill-Switch)"}
            </button>
          </div>
          <p class="muted">معزولة كلياً عن العملاء الحقيقيين والمخزون والمحافظ وإشعارات FCM.</p>
          <form id="virtualAccountForm" style="margin-bottom:12px;">
            <div class="form-grid">
              <div class="field"><label>النوع</label><select id="vaRole"><option value="TECHNICIAN">TECHNICIAN</option><option value="CUSTOMER">CUSTOMER</option><option value="MERCHANT">MERCHANT</option></select></div>
              <div class="field"><label>الاسم الافتراضي</label><input id="vaName" placeholder="فني محاكاة مدينة نصر" required /></div>
              <div class="field"><label>السلوك</label><select id="vaBehavior"><option value="BUSY">BUSY</option><option value="NORMAL">NORMAL</option><option value="DELAYED">DELAYED</option><option value="REJECT">REJECT</option><option value="OUT_OF_STOCK">OUT_OF_STOCK</option></select></div>
            </div>
            <button class="btn" style="margin-top:8px;" type="submit" ${isLive() ? "" : "disabled"}>إنشاء حساب افتراضي (isVirtual=true)</button>
          </form>
          <div class="row-actions">
            <button class="btn btn-gold" type="button" data-sim-scenario="BUSY_TECHNICIAN_WAITLIST" ${isLive() ? "" : "disabled"}>محاكاة: عدم توافر فني</button>
            <button class="btn" type="button" data-sim-scenario="OUT_OF_STOCK_ORDER" ${isLive() ? "" : "disabled"}>محاكاة: نفاد مخزون</button>
          </div>
          <div class="table-wrap" style="margin-top:10px;">
            <table>
              <thead><tr><th>السيناريو</th><th>النتيجة</th><th>Correlation ID</th><th>التاريخ</th></tr></thead>
              <tbody>
                ${(state.sandboxEvents || []).length === 0 ? `<tr><td colspan="4" class="muted">لا توجد أحداث محاكاة مسجّلة.</td></tr>` : state.sandboxEvents.slice(0, 8).map((ev) => `
                  <tr>
                    <td><code>${esc(ev.scenario)}</code></td>
                    <td>${statusBadge(ev.outcome)}</td>
                    <td><code>${esc(ev.correlationId || "—")}</code></td>
                    <td>${esc(formatTs(ev.createdAt))}</td>
                  </tr>`).join("")}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    `;
  }

  function bind({ state, showToast, refreshLiveData }) {
    const fb = window.NAGDA_FIREBASE;
    const dcForm = document.getElementById("dispatchConfigForm");
    if (dcForm) {
      dcForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
          const res = await fb.callFn("updateDispatchConfig", {
            customerWaitTimeoutSec: Number(document.getElementById("dcCustWait").value),
            technicianResponseTimeoutSec: Number(document.getElementById("dcTechResp").value),
            acceptanceTimeoutSec: Number(document.getElementById("dcAccept").value),
            reassignTimeoutSec: Number(document.getElementById("dcReassign").value),
            primaryAreaSearchSec: Number(document.getElementById("dcPrimary").value),
            nearbyAreaSearchSec: Number(document.getElementById("dcNearby").value),
            maxTotalWaitSec: Number(document.getElementById("dcMaxWait").value),
            merchantResponseTimeoutSec: Number(document.getElementById("dcMerchResp").value),
            merchantPrepTimeoutSec: Number(document.getElementById("dcMerchPrep").value),
            adminEscalationSec: Number(document.getElementById("dcEscalate").value),
            busyMessageAr: document.getElementById("dcMsgAr").value.trim(),
            busyMessageEn: document.getElementById("dcMsgEn").value.trim(),
          });
          showToast(`تم حفظ إعدادات الانتظار (v${res.version})`);
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    }

    const pcForm = document.getElementById("pricingConfigForm");
    if (pcForm) {
      pcForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
          const res = await fb.callFn("updatePricingConfig", {
            currency: document.getElementById("pcCurrency").value,
            baseDispatchFeeEgp: Number(document.getElementById("pcBaseFee").value),
            scooterFeeEgp: Number(document.getElementById("pcScooter").value),
            perKmRateEgp: Number(document.getElementById("pcPerKm").value),
            platformCommissionPct: Number(document.getElementById("pcComm").value),
            vatPct: Number(document.getElementById("pcVat").value),
            minOrderFeeEgp: Number(document.getElementById("pcMin").value),
            maxOrderFeeEgp: Number(document.getElementById("pcMax").value),
            cancellationFeeAfterAcceptEgp: Number(document.getElementById("pcCancel").value),
            activeDiscountPct: Number(document.getElementById("pcDisc").value),
          });
          showToast(`تم حفظ إعدادات التسعير (v${res.version})`);
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    }

    const bcForm = document.getElementById("brandConfigForm");
    if (bcForm) {
      bcForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
          const res = await fb.callFn("updateBrandConfig", {
            primaryColorHex: document.getElementById("bcPrimary").value.trim(),
            secondaryColorHex: document.getElementById("bcSecondary").value.trim(),
            wordmarkAr: document.getElementById("bcWordAr").value.trim(),
            wordmarkEn: document.getElementById("bcWordEn").value.trim(),
            logoUrl: document.getElementById("bcLogoUrl").value.trim(),
            supportPhoneDisplay: document.getElementById("bcPhone").value.trim(),
            faqAr: document.getElementById("bcFaqAr").value.trim(),
          });
          showToast(`تم تحديث الهوية البصرية (v${res.version})`);
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    }

    const vaForm = document.getElementById("virtualAccountForm");
    if (vaForm) {
      vaForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        try {
          await fb.callFn("manageVirtualAccount", {
            virtualRole: document.getElementById("vaRole").value,
            displayName: document.getElementById("vaName").value.trim(),
            responseBehavior: document.getElementById("vaBehavior").value,
          });
          showToast("تم إنشاء الحساب الافتراضي المعزول في SANDBOX");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    }

    document.querySelectorAll("[data-sim-scenario]").forEach((btn) => {
      btn.addEventListener("click", async () => {
        try {
          await fb.callFn("runSimulationScenario", {
            scenario: btn.getAttribute("data-sim-scenario"),
          });
          showToast("تم تنفيذ سيناريو المحاكاة في SANDBOX فقط");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    });

    const killBtn = document.getElementById("aiKillSwitchBtn");
    if (killBtn) {
      killBtn.addEventListener("click", async () => {
        try {
          const next = !Boolean(state.platformHealth?.aiAgentsKillSwitch);
          await fb.callFn("runSimulationScenario", { aiAgentsKillSwitch: next });
          showToast(next ? "تم تفعيل الإيقاف الطارئ لوكلاء المحاكاة" : "تمت إعادة تشغيل وكلاء المحاكاة");
          await refreshLiveData();
        } catch (err) {
          showToast(`خطأ: ${err.message}`, true);
        }
      });
    }
  }

  return { render, bind };
})();
