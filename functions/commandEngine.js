/**
 * Pure Multi-Agent orchestration engine for Nagda Egypt Command Center.
 * Testable without network or emulator dependencies.
 */

const COMMAND_ROLES = new Set([
  "OWNER",
  "SUPER_ADMIN",
  "EXECUTIVE_MANAGER",
  "DEPARTMENT_MANAGER",
  "EMPLOYEE",
  "AI_AGENT",
  "AUDITOR",
  "SUPPORT",
  "OPERATIONS",
  "FINANCE",
  "REVIEWER",
  "CONTENT_MANAGER",
  "ADMIN",
]);

const WORKFLOW_STATUSES = [
  "NEW",
  "ASSIGNED",
  "IN_PROGRESS",
  "WAITING_APPROVAL",
  "COMPLETED",
  "FAILED",
  "CANCELLED",
];

const WORKFLOW_TRANSITIONS = {
  NEW: new Set(["ASSIGNED", "IN_PROGRESS", "WAITING_APPROVAL", "CANCELLED"]),
  ASSIGNED: new Set(["IN_PROGRESS", "WAITING_APPROVAL", "CANCELLED", "FAILED"]),
  IN_PROGRESS: new Set(["WAITING_APPROVAL", "COMPLETED", "FAILED", "CANCELLED"]),
  WAITING_APPROVAL: new Set(["IN_PROGRESS", "COMPLETED", "CANCELLED", "FAILED"]),
  COMPLETED: new Set([]),
  FAILED: new Set(["ASSIGNED", "CANCELLED"]),
  CANCELLED: new Set([]),
};

const SAFE_DEVICE_COMMANDS = new Set([
  "SYNC_DATA",
  "REFRESH_CONFIG",
  "SHOW_MAINTENANCE",
  "PING_STATUS",
]);

const HIGH_IMPACT_ACTION_TYPES = new Set([
  "DEPLOY_PRODUCTION",
  "MODIFY_PRODUCTION_CODE",
  "CHANGE_FIRESTORE_RULES",
  "CHANGE_SYSTEM_PERMISSIONS",
  "DELETE_DATA",
  "BULK_PUSH_CAMPAIGN",
  "PAID_ADS_LAUNCH",
  "CHANGE_BUDGET",
  "FINANCIAL_EXECUTION",
  "CHANGE_FIREBASE_PROD",
]);

const DEFAULT_DEPARTMENTS = [
  { id: "executive", nameAr: "الإدارة التنفيذية (CEO)", nameEn: "Executive Office (CEO)", managerRole: "EXECUTIVE_MANAGER", agentId: "ceo_agent", kpis: ["معدل إنجاز المهام", "وقت الاستجابة للأوامر", "الامتثال"] },
  { id: "cto_tech", nameAr: "الإدارة التقنية والتطوير (CTO)", nameEn: "Engineering & CTO", managerRole: "DEPARTMENT_MANAGER", agentId: "cto_agent", kpis: ["استقرار التطبيق", "زمن إصلاح الأخطاء", "جاهزية CI/CD"] },
  { id: "customer_intel", nameAr: "تحليل العملاء والسوق", nameEn: "Customer & Market Intelligence", managerRole: "DEPARTMENT_MANAGER", agentId: "crm_analyst_agent", kpis: ["معدل الاحتفاظ", "المناطق المغطاة", "دقة الشرائح"] },
  { id: "legal_risk", nameAr: "الإدارة القانونية والرقابية", nameEn: "Legal & Risk Control", managerRole: "AUDITOR", agentId: "legal_risk_agent", kpis: ["زمن تصعيد المخاطر", "النزاعات المغلقة", "الامتثال"] },
  { id: "marketing", nameAr: "إدارة التسويق والإعلانات", nameEn: "Marketing & Growth", managerRole: "DEPARTMENT_MANAGER", agentId: "marketing_agent", kpis: ["تكلفة اكتساب العميل CAC", "العائد الإعلاني ROAS", "المحتوى المعتمد"] },
  { id: "design_creative", nameAr: "التصميم والإبداع والمحتوى", nameEn: "Design & Creative", managerRole: "DEPARTMENT_MANAGER", agentId: "design_agent", kpis: ["الالتزام بالهوية", "سرعة الإنتاج", "قبول المحتوى"] },
  { id: "customer_service", nameAr: "خدمة العملاء والدعم", nameEn: "Customer Service & Support", managerRole: "SUPPORT", agentId: "support_agent", kpis: ["زمن الرد الأول", "رضا العملاء CSAT", "إغلاق الشكاوى"] },
  { id: "operations", nameAr: "إدارة العمليات والتشغيل", nameEn: "Operations & Dispatch", managerRole: "OPERATIONS", agentId: "operations_agent", kpis: ["زمن قبول SOS", "زمن الوصول", "أداء الفنيين والتجار"] },
];

const DEFAULT_AI_AGENTS = [
  { id: "ceo_agent", nameAr: "وكيل المدير التنفيذي (المنسق)", departmentId: "executive", role: "AI_AGENT", allowedTools: ["parse_command", "delegate_task", "aggregate_reports", "request_approval"], requiresApprovalFor: ["ALL_HIGH_IMPACT"] },
  { id: "cto_agent", nameAr: "وكيل المدير التقني (CTO)", departmentId: "cto_tech", role: "AI_AGENT", allowedTools: ["read_app_metrics", "draft_issue", "propose_patch", "check_ci"], requiresApprovalFor: ["DEPLOY_PRODUCTION", "MODIFY_PRODUCTION_CODE", "CHANGE_FIRESTORE_RULES"] },
  { id: "crm_analyst_agent", nameAr: "وكيل محلل العملاء والسوق", departmentId: "customer_intel", role: "AI_AGENT", allowedTools: ["read_customer_segments", "analyze_coverage", "generate_insights"], requiresApprovalFor: ["BULK_PUSH_CAMPAIGN"] },
  { id: "legal_risk_agent", nameAr: "وكيل الرقابة القانونية والمخاطر", departmentId: "legal_risk", role: "AI_AGENT", allowedTools: ["read_audit_logs", "flag_risk", "escalate_dispute"], requiresApprovalFor: ["DELETE_DATA", "CHANGE_SYSTEM_PERMISSIONS"] },
  { id: "marketing_agent", nameAr: "وكيل مدير التسويق", departmentId: "marketing", role: "AI_AGENT", allowedTools: ["draft_campaign", "analyze_competitors", "propose_budget"], requiresApprovalFor: ["PAID_ADS_LAUNCH", "CHANGE_BUDGET", "BULK_PUSH_CAMPAIGN"] },
  { id: "design_agent", nameAr: "وكيل التصميم والإبداع", departmentId: "design_creative", role: "AI_AGENT", allowedTools: ["draft_social_post", "draft_reel_script", "review_brand_identity"], requiresApprovalFor: ["BULK_PUSH_CAMPAIGN"] },
  { id: "support_agent", nameAr: "وكيل خدمة العملاء", departmentId: "customer_service", role: "AI_AGENT", allowedTools: ["read_inquiries", "classify_complaint", "draft_reply"], requiresApprovalFor: ["FINANCIAL_EXECUTION"] },
  { id: "operations_agent", nameAr: "وكيل مدير العمليات", departmentId: "operations", role: "AI_AGENT", allowedTools: ["read_sos_metrics", "monitor_sla", "read_device_status", "queue_safe_sync"], requiresApprovalFor: ["CHANGE_FIREBASE_PROD"] },
];

const SOCIAL_PLATFORMS = [
  { platformId: "facebook_pages", displayName: "Facebook Pages", envKeys: ["META_ADS_ACCESS_TOKEN", "META_PAGE_ID"], scopesRequired: ["pages_manage_posts", "pages_read_engagement"] },
  { platformId: "instagram_pro", displayName: "Instagram Professional", envKeys: ["META_ADS_ACCESS_TOKEN", "IG_BUSINESS_ACCOUNT_ID"], scopesRequired: ["instagram_basic", "instagram_content_publish"] },
  { platformId: "whatsapp_business", displayName: "WhatsApp Business", envKeys: ["WHATSAPP_BUSINESS_TOKEN", "WHATSAPP_PHONE_NUMBER_ID"], scopesRequired: ["whatsapp_business_messaging"] },
  { platformId: "tiktok_business", displayName: "TikTok for Business", envKeys: ["TIKTOK_ACCESS_TOKEN", "TIKTOK_ADVERTISER_ID"], scopesRequired: ["ad.read", "ad.write"] },
  { platformId: "youtube", displayName: "YouTube Data API", envKeys: ["YOUTUBE_OAUTH_CLIENT_ID", "YOUTUBE_OAUTH_CLIENT_SECRET"], scopesRequired: ["youtube.upload", "youtube.readonly"] },
  { platformId: "google_ads", displayName: "Google Ads", envKeys: ["GOOGLE_ADS_DEVELOPER_TOKEN", "GOOGLE_ADS_CUSTOMER_ID"], scopesRequired: ["adwords"] },
  { platformId: "google_business", displayName: "Google Business Profile", envKeys: ["GBP_OAUTH_CLIENT_ID", "GBP_LOCATION_ID"], scopesRequired: ["business.manage"] },
];

const ROUTING_RULES = [
  {
    dept: "marketing",
    agent: "marketing_agent",
    keywords: ["تسويق", "حملة", "إعلان", "اعلان", "ترويج", "ميزانية", "سوشيال", "منافسين", "marketing", "campaign", "ad", "ads", "budget", "promo"],
    highImpactIf: [{ kw: ["مدفوع", "ميزانية", "اطلاق", "إطلاق", "paid", "budget", "launch"], actionType: "PAID_ADS_LAUNCH" }],
  },
  {
    dept: "design_creative",
    agent: "design_agent",
    keywords: ["منشور", "منشورات", "تصميم", "فيديو", "ريلز", "شورتس", "محتوى", "هوية", "شعار", "post", "design", "reel", "short", "content", "logo"],
    highImpactIf: [{ kw: ["نشر جماعي", "بث للجميع", "broadcast", "bulk"], actionType: "BULK_PUSH_CAMPAIGN" }],
  },
  {
    dept: "cto_tech",
    agent: "cto_agent",
    keywords: ["تقني", "برمج", "خطأ", "أخطاء", "تحديث", "أندرويد", "تطبيق", "قاعدة", "قواعد", "سيرفر", "firebase", "android", "bug", "deploy", "ci", "rules", "api", "kotlin"],
    highImpactIf: [
      { kw: ["نشر", "إنتاج", "deploy", "production"], actionType: "DEPLOY_PRODUCTION" },
      { kw: ["قواعد", "rules", "firestore.rules"], actionType: "CHANGE_FIRESTORE_RULES" },
      { kw: ["صلاحيات", "permissions", "rbac"], actionType: "CHANGE_SYSTEM_PERMISSIONS" },
    ],
  },
  {
    dept: "customer_intel",
    agent: "crm_analyst_agent",
    keywords: ["عملاء", "عميل", "شرائح", "مناطق", "سوق", "ترك", "انخفاض", "customer", "crm", "segment", "churn", "district", "coverage"],
    highImpactIf: [],
  },
  {
    dept: "legal_risk",
    agent: "legal_risk_agent",
    keywords: ["قانون", "قانوني", "رقاب", "مخاطر", "نزاع", "مخالف", "احتيال", "دخول غير مصرح", "حذف", "legal", "risk", "dispute", "fraud", "audit", "delete"],
    highImpactIf: [{ kw: ["حذف", "امسح", "delete", "purge"], actionType: "DELETE_DATA" }],
  },
  {
    dept: "customer_service",
    agent: "support_agent",
    keywords: ["شكوى", "شكاوى", "دعم", "رضا", "خدمة العملاء", "support", "complaint", "csat", "ticket"],
    highImpactIf: [],
  },
  {
    dept: "operations",
    agent: "operations_agent",
    keywords: ["بلاغ", "بلاغات", "فني", "فنيين", "تاجر", "تجار", "تشغيل", "أداء", "زمن الوصول", "sos", "technician", "merchant", "sla", "dispatch", "device", "أجهزة"],
    highImpactIf: [{ kw: ["إشعار جماعي", "اشعار جماعي", "bulk push"], actionType: "BULK_PUSH_CAMPAIGN" }],
  },
  {
    dept: "executive",
    agent: "ceo_agent",
    keywords: ["الشركة", "مالي", "مالية", "إيرادات", "تقرير", "سحب", "أرباح", "finance", "financial", "revenue", "withdraw", "overview", "monthly"],
    highImpactIf: [{ kw: ["سحب", "تحويل مالي", "صرف", "payout", "transfer"], actionType: "FINANCIAL_EXECUTION" }],
  },
];

function analyzeArabicCommand(rawCommand) {
  const text = String(rawCommand || "").trim();
  const lower = text.toLowerCase();
  if (!text) {
    throw new Error("Command text cannot be empty.");
  }

  const matchedDepartments = [];
  const approvalTriggers = [];

  for (const rule of ROUTING_RULES) {
    const matched = rule.keywords.some((kw) => lower.includes(kw.toLowerCase()));
    if (matched) {
      matchedDepartments.push({ departmentId: rule.dept, agentId: rule.agent });
      for (const trigger of rule.highImpactIf) {
        if (trigger.kw.some((k) => lower.includes(k.toLowerCase()))) {
          if (!approvalTriggers.includes(trigger.actionType)) {
            approvalTriggers.push(trigger.actionType);
          }
        }
      }
    }
  }

  // Always include CEO Coordinator; default to operations + customer_intel when broad
  if (matchedDepartments.length === 0) {
    matchedDepartments.push(
      { departmentId: "executive", agentId: "ceo_agent" },
      { departmentId: "operations", agentId: "operations_agent" }
    );
  }

  const primary = matchedDepartments[0];
  const requiresApproval = approvalTriggers.length > 0;
  const planSteps = [
    "استلام الأمر وتوثيقه في سجل الأوامر",
    `تحليل النية وتحديد القسم الأساسي: ${primary.departmentId}`,
    ...matchedDepartments.map((d) => `إسناد مهمة تنفيذية إلى ${d.agentId} (${d.departmentId})`),
    requiresApproval
      ? `إيقاف التنفيذ الحساس ورفع طلب موافقة للمدير العام (${approvalTriggers.join(", ")})`
      : "تنفيذ القراءة والتحليل الداخلي وتجميع التقرير النهائي",
  ];

  return {
    normalizedCommand: text.slice(0, 1000),
    primaryDepartment: primary.departmentId,
    primaryAgent: primary.agentId,
    delegatedUnits: matchedDepartments,
    requiresApproval,
    approvalTypes: approvalTriggers,
    planSteps,
  };
}

function canTransitionWorkflow(fromStatus, toStatus) {
  const from = String(fromStatus || "").toUpperCase();
  const to = String(toStatus || "").toUpperCase();
  const allowed = WORKFLOW_TRANSITIONS[from];
  return Boolean(allowed && allowed.has(to));
}

function approvalGateAllowsTransition(currentStatus, nextStatus, approvalStatuses) {
  if (String(currentStatus || "").toUpperCase() !== "WAITING_APPROVAL") return true;
  if (String(nextStatus || "").toUpperCase() === "CANCELLED") return true;
  return Array.isArray(approvalStatuses) &&
    approvalStatuses.length > 0 &&
    approvalStatuses.every((status) => String(status || "").toUpperCase() === "APPROVED");
}

function isSafeDeviceCommand(commandType) {
  return SAFE_DEVICE_COMMANDS.has(String(commandType || "").toUpperCase());
}

function isOwnerRole(role) {
  return role === "OWNER" || role === "SUPER_ADMIN";
}

module.exports = {
  COMMAND_ROLES,
  WORKFLOW_STATUSES,
  WORKFLOW_TRANSITIONS,
  SAFE_DEVICE_COMMANDS,
  HIGH_IMPACT_ACTION_TYPES,
  DEFAULT_DEPARTMENTS,
  DEFAULT_AI_AGENTS,
  SOCIAL_PLATFORMS,
  analyzeArabicCommand,
  canTransitionWorkflow,
  approvalGateAllowsTransition,
  isSafeDeviceCommand,
  isOwnerRole,
};
