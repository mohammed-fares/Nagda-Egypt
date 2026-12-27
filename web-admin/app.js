// Nagda Egypt Standalone Admin Dashboard (admin.nagda-egypt.com)
// Honest status reporting: displays live data only after Firebase Web config + verified RBAC claim.

const SECTIONS = [
  { id: "overview", ar: "نظرة عامة", en: "Overview", roles: ["ALL_STAFF"], status: "LIVE_READY", descAr: "مؤشرات التشغيل اللحظية بعد الاتصال بقاعدة البيانات.", descEn: "Live operational metrics once connected to Firestore." },
  { id: "sos_live", ar: "بلاغات SOS المباشرة", en: "Live SOS Monitoring", roles: ["OPERATIONS", "SUPPORT", "ADMIN", "SUPER_ADMIN"], status: "LIVE_READY", descAr: "متابعة دورة حياة البلاغ (NEW → SEARCHING → ASSIGNED → ACCEPTED → ARRIVED → IN_PROGRESS → COMPLETED) مع عزل رمز OTP عن الفنيين.", descEn: "Tracks unified SOS lifecycle with secret OTP isolated from technicians." },
  { id: "customers", ar: "العملاء", en: "Customers", roles: ["SUPPORT", "OPERATIONS", "ADMIN", "SUPER_ADMIN"], status: "LIVE_READY", descAr: "سجلات العملاء وتاريخ البلاغات والتقييمات.", descEn: "Customer records, ticket history, and ratings." },
  { id: "technicians", ar: "الفنيون والورش", en: "Technicians", roles: ["OPERATIONS", "REVIEWER", "ADMIN", "SUPER_ADMIN"], status: "LIVE_READY", descAr: "حالة التوثيق والتخصصات ونطاق العمل.", descEn: "Verification status, specialties, and coverage." },
  { id: "merchants", ar: "التجار والمتاجر", en: "Merchants", roles: ["OPERATIONS", "REVIEWER", "ADMIN", "SUPER_ADMIN"], status: "LIVE_READY", descAr: "إدارة المتاجر والمخزون والطلبات السحابية (merchants/{id}/products).", descEn: "Cloud-synced stores, inventory, and orders." },
  { id: "staff", ar: "فريق العمل", en: "Staff Directory", roles: ["ADMIN", "SUPER_ADMIN"], status: "LIVE_READY", descAr: "إدارة حسابات الموظفين وصلاحياتهم عبر دالة الخادم assignUserRole.", descEn: "Manage staff accounts via server callable assignUserRole." },
  { id: "rbac", ar: "الأدوار والصلاحيات (RBAC)", en: "Roles & RBAC Matrix", roles: ["SUPER_ADMIN", "ADMIN"], status: "LIVE_READY", descAr: "9 أدوار رسمية: CUSTOMER, TECHNICIAN, MERCHANT, SUPPORT, OPERATIONS, FINANCE, REVIEWER, ADMIN, SUPER_ADMIN.", descEn: "9 enforced custom-claim roles across Firestore rules and Cloud Functions." },
  { id: "kyc", ar: "مراجعة المستندات (KYC)", en: "KYC Review", roles: ["REVIEWER", "ADMIN", "SUPER_ADMIN"], status: "LIVE_READY", descAr: "موافقة أو رفض أو تعليق عبر reviewKycDocument مع تسجيل Audit Log.", descEn: "Approve/reject/suspend via reviewKycDocument with audit logging." },
  { id: "vehicles", ar: "المركبات المسجلة", en: "Vehicles", roles: ["OPERATIONS", "SUPPORT", "ADMIN", "SUPER_ADMIN"], status: "LIVE_READY", descAr: "ملفات السيارات المرتبطة بالعملاء واستيكر QR الذكي.", descEn: "Customer vehicles linked to smart QR stickers." },
  { id: "orders", ar: "طلبات قطع الغيار", en: "Parts Orders", roles: ["OPERATIONS", "FINANCE", "SUPPORT", "ADMIN", "SUPER_ADMIN"], status: "LIVE_READY", descAr: "مراقبة الطلبات والفواتير الصادرة من الخادم.", descEn: "Monitor parts orders and server-issued invoices." },
  { id: "chats", ar: "المحادثات والشكاوى", en: "Chats & Complaints", roles: ["SUPPORT", "ADMIN", "SUPER_ADMIN"], status: "LIVE_READY", descAr: "سجلات المحادثة المحمية ضد التسرب والروابط.", descEn: "Anti-fraud monitored chat logs and escalations." },
  { id: "wallet", ar: "المحافظ والأرصدة", en: "Wallets & Ledger", roles: ["FINANCE", "ADMIN", "SUPER_ADMIN"], status: "LIVE_READY", descAr: "دفتر أستاذ غير قابل للتعديل من العميل (walletTransactions).", descEn: "Immutable server-only ledger records." },
  { id: "withdrawals", ar: "طلبات السحب", en: "Withdrawals", roles: ["FINANCE", "ADMIN", "SUPER_ADMIN"], status: "PROVIDER_PENDING", descAr: "طلبات السحب تبقى PENDING_PAYOUT_PROVIDER حتى ربط بوابة صرف حية (Paymob/InstaPay).", descEn: "Requests remain PENDING_PAYOUT_PROVIDER until live payout gateway webhook is linked." },
  { id: "commissions", ar: "العمولات والرسوم", en: "Commissions & Fees", roles: ["FINANCE", "ADMIN", "SUPER_ADMIN"], status: "LIVE_READY", descAr: "إعدادات عربون الانتقال ورسوم السكوتر في system_settings/global_config.", descEn: "Dispatch deposit & scooter fees managed server-side." },
  { id: "marketing", ar: "الحملات والتسويق", en: "Marketing Campaigns", roles: ["ADMIN", "SUPER_ADMIN"], status: "PROVIDER_PENDING", descAr: "مرتبط بدالة dispatchMarketingCampaign؛ يتطلب مفاتيح Meta/Google/TikTok Ads للنشر الفعلي.", descEn: "Returns honest NOT_CONFIGURED until ad API tokens are supplied." },
  { id: "notifications", ar: "الإشعارات (FCM)", en: "Push Notifications", roles: ["OPERATIONS", "SUPPORT", "ADMIN", "SUPER_ADMIN"], status: "LIVE_READY", descAr: "إدارة إرسال تنبيهات آمنة بدون OTP أو بيانات مالية حساسة.", descEn: "Safe FCM notification dispatch excluding OTP/PII/financial values." },
  { id: "settings", ar: "الإعدادات العامة", en: "General Settings", roles: ["SUPER_ADMIN", "ADMIN"], status: "LIVE_READY", descAr: "ضبط العملات، SLA، ووضع الصيانة عبر الخادم.", descEn: "Currency, SLA, and maintenance configuration." },
  { id: "reports", ar: "التقارير والتحليلات", en: "Reports & Analytics", roles: ["FINANCE", "OPERATIONS", "ADMIN", "SUPER_ADMIN"], status: "LIVE_READY", descAr: "تقارير دورية تُبنى من البيانات الفعلية فور التفعيل.", descEn: "Periodic reports computed from live Firestore collections." },
  { id: "audit_logs", ar: "سجل التدقيق (Audit Logs)", en: "Audit Logs", roles: ["OPERATIONS", "FINANCE", "REVIEWER", "SUPPORT", "ADMIN", "SUPER_ADMIN"], status: "LIVE_READY", descAr: "سجل غير قابل للتعديل لكل عمليات الصلاحيات وKYC وOTP والسحب.", descEn: "Immutable trail of RBAC, KYC, OTP, and withdrawal events." },
  { id: "system_access", ar: "حالة النظام والنشر", en: "System Access & Hosting", roles: ["SUPER_ADMIN", "ADMIN"], status: "PROVIDER_PENDING", descAr: "يتطلب ربط الدومين admin.nagda-egypt.com وتأكيد Firebase Project ID الإنتاجي.", descEn: "Requires DNS binding for admin.nagda-egypt.com and production project confirmation." },
];

const RBAC_MATRIX = [
  { role: "CUSTOMER", readOwn: "✓", writeSos: "✓ (NEW/CANCEL)", finance: "✗", kyc: "✗", admin: "✗" },
  { role: "TECHNICIAN", readOwn: "✓", writeSos: "ASSIGNED/ACCEPT/WORK", finance: "✗", kyc: "✗", admin: "✗" },
  { role: "MERCHANT", readOwn: "✓", writeSos: "✗", finance: "✗", kyc: "✗", admin: "✗" },
  { role: "SUPPORT", readOwn: "✓ + Support", writeSos: "View", finance: "✗", kyc: "✗", admin: "✗" },
  { role: "OPERATIONS", readOwn: "✓ + Ops", writeSos: "✓ Dispatch", finance: "✗", kyc: "✗", admin: "✗" },
  { role: "FINANCE", readOwn: "✓ + Ledger", writeSos: "View", finance: "✓ Review", kyc: "✗", admin: "✗" },
  { role: "REVIEWER", readOwn: "✓ + KYC", writeSos: "✗", finance: "✗", kyc: "✓ Decide", admin: "✗" },
  { role: "ADMIN", readOwn: "✓ All", writeSos: "✓ All", finance: "✓ Review", kyc: "✓ Decide", admin: "✓ Staff" },
  { role: "SUPER_ADMIN", readOwn: "✓ All", writeSos: "✓ All", finance: "✓ All", kyc: "✓ All", admin: "✓ Full" },
];

let currentLang = "ar";
let activeSectionId = "overview";
const cfg = window.NAGDA_FIREBASE_CONFIG || {};
const isConfigured = Boolean(cfg.apiKey && cfg.appId && cfg.projectId);

function t(ar, en) {
  return currentLang === "ar" ? ar : en;
}

function applyLanguage() {
  document.documentElement.lang = currentLang;
  document.documentElement.dir = currentLang === "ar" ? "rtl" : "ltr";
  document.querySelectorAll("[data-ar][data-en]").forEach((el) => {
    el.textContent = t(el.dataset.ar, el.dataset.en);
  });
  const envPill = document.getElementById("connection-status");
  if (envPill) {
    envPill.textContent = isConfigured
      ? t(`مهيأ للمشروع: ${cfg.projectId}`, `Configured: ${cfg.projectId}`)
      : t("بانتظار تعبئة firebase-config.js", "Awaiting firebase-config.js");
  }
  renderNav();
  renderSection();
}

function renderNav() {
  const nav = document.getElementById("sidebar-nav");
  nav.innerHTML = "";
  SECTIONS.forEach((sec) => {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "nav-item" + (sec.id === activeSectionId ? " active" : "");
    const tag = sec.status === "PROVIDER_PENDING" ? "!" : "•";
    btn.innerHTML = `<span>${t(sec.ar, sec.en)}</span><small>${tag}</small>`;
    btn.addEventListener("click", () => {
      activeSectionId = sec.id;
      renderNav();
      renderSection();
    });
    nav.appendChild(btn);
  });
}

function renderSection() {
  const sec = SECTIONS.find((s) => s.id === activeSectionId) || SECTIONS[0];
  document.getElementById("page-title").textContent = t(sec.ar, sec.en);
  document.getElementById("page-subtitle").textContent = t(sec.descAr, sec.descEn);

  const area = document.getElementById("content-area");
  const statusBadge =
    sec.status === "PROVIDER_PENDING"
      ? `<span class="status-badge badge-pending">${t("بانتظار مزوّد خارجي", "External Provider Pending")}</span>`
      : `<span class="status-badge badge-ready">${t("جاهز للربط بالخادم", "Backend Ready")}</span>`;

  const configNotice = !isConfigured
    ? `<div class="notice"><strong>${t("تنبيه شفافية:", "Honesty Notice:")}</strong> ${t(
        "لم يتم بعد إدخال apiKey و appId في ملف firebase-config.js أو تسجيل الدخول بصلاحية Admin. لذلك لا يتم عرض أي أرقام وهمية أو بيانات تجريبية.",
        "Firebase Web apiKey/appId are not configured yet and no verified Admin session is active. No placeholder/mock metrics are displayed."
      )}</div>`
    : "";

  let bodyHtml = `${configNotice}<div class="card"><h3>${t("الحالة الهندسية", "Engineering Status")} ${statusBadge}</h3><p>${t(sec.descAr, sec.descEn)}</p></div>`;

  if (sec.id === "overview") {
    bodyHtml += `
      <div class="grid">
        <div class="card"><div class="kpi-label">${t("بلاغات SOS النشطة", "Active SOS Tickets")}</div><div class="kpi">—</div><small>${t("يتطلب جلسة Firestore مصرحة", "Requires authorized Firestore session")}</small></div>
        <div class="card"><div class="kpi-label">${t("طلبات KYC المعلقة", "Pending KYC Reviews")}</div><div class="kpi">—</div><small>${t("يتطلب دور REVIEWER أو ADMIN", "Requires REVIEWER or ADMIN claim")}</small></div>
        <div class="card"><div class="kpi-label">${t("طلبات السحب قيد المراجعة", "Pending Withdrawals")}</div><div class="kpi">—</div><small>${t("حالة PENDING_PAYOUT_PROVIDER", "PENDING_PAYOUT_PROVIDER")}</small></div>
        <div class="card"><div class="kpi-label">${t("المشروع المرتبط حالياً", "Bound Firebase Project")}</div><div class="kpi" style="font-size:15px">${cfg.projectId || "—"}</div><small>${t("قاعدة البيانات المسماة", "Named Database")}: ${cfg.databaseId ? "ai-studio-..." : "—"}</small></div>
      </div>
    `;
  } else if (sec.id === "rbac") {
    const rows = RBAC_MATRIX.map(
      (r) => `<tr><td><strong>${r.role}</strong></td><td>${r.readOwn}</td><td>${r.writeSos}</td><td>${r.finance}</td><td>${r.kyc}</td><td>${r.admin}</td></tr>`
    ).join("");
    bodyHtml += `<div class="card" style="overflow-x:auto"><h3>${t("مصفوفة الصلاحيات المطبقة على الخادم", "Server-Enforced RBAC Matrix")}</h3><table><thead><tr><th>Role</th><th>Read</th><th>SOS</th><th>Finance</th><th>KYC</th><th>Admin</th></tr></thead><tbody>${rows}</tbody></table></div>`;
  }

  area.innerHTML = bodyHtml;
}

document.getElementById("lang-toggle").addEventListener("click", () => {
  currentLang = currentLang === "ar" ? "en" : "ar";
  applyLanguage();
});

document.getElementById("auth-btn").addEventListener("click", () => {
  const area = document.getElementById("content-area");
  const msg = isConfigured
    ? t(
        "لإتمام الدخول الفعلي، اربط حزمة Firebase Web Auth SDK (signInWithPopup + GoogleAuthProvider) بعد نشر لوحة التحكم على Firebase Hosting.",
        "To complete live sign-in, load Firebase Web Auth SDK with GoogleAuthProvider after deploying to Firebase Hosting."
      )
    : t(
        "قم أولاً بنسخ firebase-config.example.js إلى firebase-config.js وإضافة apiKey و appId ثم أضف النطاق admin.nagda-egypt.com في Authorized Domains.",
        "Copy firebase-config.example.js to firebase-config.js, populate apiKey/appId, and authorize admin.nagda-egypt.com in Firebase Auth."
      );
  const banner = document.createElement("div");
  banner.className = "notice";
  banner.textContent = msg;
  area.prepend(banner);
});

applyLanguage();
