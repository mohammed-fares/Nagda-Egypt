/**
 * Canonical catalog mirroring functions/commandEngine.js for offline preview & UI metadata.
 * Note: Server-side enforcement in functions/commandCenter.js & firestore.rules is authoritative.
 */
window.NAGDA_CATALOG = {
  departments: [
    { id: "executive", nameAr: "الإدارة التنفيذية (CEO)", nameEn: "Executive Office (CEO)", managerRole: "EXECUTIVE_MANAGER", agentId: "ceo_agent", kpis: ["معدل إنجاز المهام", "وقت الاستجابة للأوامر", "الامتثال"] },
    { id: "cto_tech", nameAr: "الإدارة التقنية والتطوير (CTO)", nameEn: "Engineering & CTO", managerRole: "DEPARTMENT_MANAGER", agentId: "cto_agent", kpis: ["استقرار التطبيق", "زمن إصلاح الأخطاء", "جاهزية CI/CD"] },
    { id: "customer_intel", nameAr: "تحليل العملاء والسوق", nameEn: "Customer & Market Intel", managerRole: "DEPARTMENT_MANAGER", agentId: "crm_analyst_agent", kpis: ["معدل الاحتفاظ", "المناطق المغطاة", "دقة الشرائح"] },
    { id: "legal_risk", nameAr: "الإدارة القانونية والرقابية", nameEn: "Legal & Risk Control", managerRole: "AUDITOR", agentId: "legal_risk_agent", kpis: ["زمن تصعيد المخاطر", "النزاعات المغلقة", "الامتثال"] },
    { id: "marketing", nameAr: "إدارة التسويق والإعلانات", nameEn: "Marketing & Growth", managerRole: "DEPARTMENT_MANAGER", agentId: "marketing_agent", kpis: ["تكلفة اكتساب العميل CAC", "العائد الإعلاني ROAS", "المحتوى المعتمد"] },
    { id: "design_creative", nameAr: "التصميم والإبداع والمحتوى", nameEn: "Design & Creative", managerRole: "DEPARTMENT_MANAGER", agentId: "design_agent", kpis: ["الالتزام بالهوية", "سرعة الإنتاج", "قبول المحتوى"] },
    { id: "customer_service", nameAr: "خدمة العملاء والدعم", nameEn: "Customer Service & Support", managerRole: "SUPPORT", agentId: "support_agent", kpis: ["زمن الرد الأول", "رضا العملاء CSAT", "إغلاق الشكاوى"] },
    { id: "operations", nameAr: "إدارة العمليات والتشغيل", nameEn: "Operations & Dispatch", managerRole: "OPERATIONS", agentId: "operations_agent", kpis: ["زمن قبول SOS", "زمن الوصول", "أداء الفنيين والتجار"] },
  ],
  aiAgents: [
    { id: "ceo_agent", nameAr: "وكيل المدير التنفيذي (المنسق)", departmentId: "executive", allowedTools: ["parse_command", "delegate_task", "aggregate_reports", "request_approval"], requiresApprovalFor: ["ALL_HIGH_IMPACT"] },
    { id: "cto_agent", nameAr: "وكيل المدير التقني (CTO)", departmentId: "cto_tech", allowedTools: ["read_app_metrics", "draft_issue", "propose_patch", "check_ci"], requiresApprovalFor: ["DEPLOY_PRODUCTION", "MODIFY_PRODUCTION_CODE", "CHANGE_FIRESTORE_RULES"] },
    { id: "crm_analyst_agent", nameAr: "وكيل محلل العملاء والسوق", departmentId: "customer_intel", allowedTools: ["read_customer_segments", "analyze_coverage", "generate_insights"], requiresApprovalFor: ["BULK_PUSH_CAMPAIGN"] },
    { id: "legal_risk_agent", nameAr: "وكيل الرقابة القانونية والمخاطر", departmentId: "legal_risk", allowedTools: ["read_audit_logs", "flag_risk", "escalate_dispute"], requiresApprovalFor: ["DELETE_DATA", "CHANGE_SYSTEM_PERMISSIONS"] },
    { id: "marketing_agent", nameAr: "وكيل مدير التسويق", departmentId: "marketing", allowedTools: ["draft_campaign", "analyze_competitors", "propose_budget"], requiresApprovalFor: ["PAID_ADS_LAUNCH", "CHANGE_BUDGET", "BULK_PUSH_CAMPAIGN"] },
    { id: "design_agent", nameAr: "وكيل التصميم والإبداع", departmentId: "design_creative", allowedTools: ["draft_social_post", "draft_reel_script", "review_brand_identity"], requiresApprovalFor: ["BULK_PUSH_CAMPAIGN"] },
    { id: "support_agent", nameAr: "وكيل خدمة العملاء", departmentId: "customer_service", allowedTools: ["read_inquiries", "classify_complaint", "draft_reply"], requiresApprovalFor: ["FINANCIAL_EXECUTION"] },
    { id: "operations_agent", nameAr: "وكيل مدير العمليات", departmentId: "operations", allowedTools: ["read_sos_metrics", "monitor_sla", "read_device_status", "queue_safe_sync"], requiresApprovalFor: ["CHANGE_FIREBASE_PROD"] },
  ],
  workflowStatuses: ["NEW", "ASSIGNED", "IN_PROGRESS", "WAITING_APPROVAL", "COMPLETED", "FAILED", "CANCELLED"],
  workflowTransitions: {
    NEW: ["ASSIGNED", "IN_PROGRESS", "WAITING_APPROVAL", "CANCELLED"],
    ASSIGNED: ["IN_PROGRESS", "WAITING_APPROVAL", "CANCELLED", "FAILED"],
    IN_PROGRESS: ["WAITING_APPROVAL", "COMPLETED", "FAILED", "CANCELLED"],
    WAITING_APPROVAL: ["IN_PROGRESS", "COMPLETED", "CANCELLED", "FAILED"],
    COMPLETED: [],
    FAILED: ["ASSIGNED", "CANCELLED"],
    CANCELLED: [],
  },
  safeDeviceCommands: [
    { id: "SYNC_DATA", labelAr: "مزامنة البيانات غير الحساسة", labelEn: "Sync Non-Sensitive Data" },
    { id: "REFRESH_CONFIG", labelAr: "تحديث إعدادات Remote Config", labelEn: "Refresh Remote Config" },
    { id: "SHOW_MAINTENANCE", labelAr: "عرض إشعار صيانة مجدولة", labelEn: "Show Maintenance Notice" },
    { id: "PING_STATUS", labelAr: "فحص جاهزية الاتصال وFCM", labelEn: "Ping Connectivity & FCM" },
  ],
  highImpactActionTypes: [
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
  ],
  socialPlatforms: [
    { platformId: "facebook_pages", displayName: "Facebook Pages", envKeys: ["META_ADS_ACCESS_TOKEN", "META_PAGE_ID"], scopesRequired: ["pages_manage_posts", "pages_read_engagement"] },
    { platformId: "instagram_pro", displayName: "Instagram Professional", envKeys: ["META_ADS_ACCESS_TOKEN", "IG_BUSINESS_ACCOUNT_ID"], scopesRequired: ["instagram_basic", "instagram_content_publish"] },
    { platformId: "whatsapp_business", displayName: "WhatsApp Business", envKeys: ["WHATSAPP_BUSINESS_TOKEN", "WHATSAPP_PHONE_NUMBER_ID"], scopesRequired: ["whatsapp_business_messaging"] },
    { platformId: "tiktok_business", displayName: "TikTok for Business", envKeys: ["TIKTOK_ACCESS_TOKEN", "TIKTOK_ADVERTISER_ID"], scopesRequired: ["ad.read", "ad.write"] },
    { platformId: "youtube", displayName: "YouTube Data API", envKeys: ["YOUTUBE_OAUTH_CLIENT_ID", "YOUTUBE_OAUTH_CLIENT_SECRET"], scopesRequired: ["youtube.upload", "youtube.readonly"] },
    { platformId: "google_ads", displayName: "Google Ads", envKeys: ["GOOGLE_ADS_DEVELOPER_TOKEN", "GOOGLE_ADS_CUSTOMER_ID"], scopesRequired: ["adwords"] },
    { platformId: "google_business", displayName: "Google Business Profile", envKeys: ["GBP_OAUTH_CLIENT_ID", "GBP_LOCATION_ID"], scopesRequired: ["business.manage"] },
  ],
  crmSegments: [
    { id: "vip", nameAr: "عملاء VIP", descAr: "أكثر من 3 بلاغات مكتملة أو اشتراك ذهبي" },
    { id: "new_users", nameAr: "عملاء جدد", descAr: "تسجيل خلال آخر 14 يوماً" },
    { id: "repeat", nameAr: "عملاء متكررون", descAr: "استخدام متكرر خلال آخر 90 يوماً" },
    { id: "at_risk", nameAr: "عملاء معرضون للمغادرة", descAr: "توقف التفاعل لأكثر من 60 يوماً" },
    { id: "high_value", nameAr: "مناطق عالية الطلب", descAr: "مدينة نصر، التجمع، المعادي، الدائري" },
    { id: "low_coverage", nameAr: "مناطق ضعيفة التغطية", descAr: "زمن قبول SOS يتجاوز المستهدف" },
    { id: "complaint", nameAr: "عملاء لديهم شكاوى", descAr: "تقييم أقل من 3.5 أو نزاع مفتوح" },
    { id: "merchants_techs", nameAr: "شركاء الورش والتجار", descAr: "حسابات TECHNICIAN و MERCHANT الموثقة" },
  ],
  rbacMatrix: [
    { role: "OWNER", scopeAr: "السلطة الكاملة واعتماد القرارات الحساسة", android: "محدود/مراقبة", functions: "كاملة + الموافقات", admin: "كاملة" },
    { role: "SUPER_ADMIN", scopeAr: "إدارة عليا وموافقة العمليات الحرجة", android: "محدود", functions: "كاملة + الموافقات", admin: "كاملة" },
    { role: "EXECUTIVE_MANAGER", scopeAr: "إصدار أوامر ومتابعة كل الأقسام", android: "لا", functions: "تنفيذية (دون اعتماد حرج)", admin: "قيادية" },
    { role: "DEPARTMENT_MANAGER", scopeAr: "إدارة مهام القسم وتحديث سير العمل", android: "لا", functions: "إدارة مهام القسم", admin: "قسم محدد" },
    { role: "EMPLOYEE", scopeAr: "عرض وتنفيذ المهام المسندة", android: "لا", functions: "قراءة + تحديث مهامه", admin: "محدود" },
    { role: "AI_AGENT", scopeAr: "تحليل ومسودات فقط ضمن الأدوات المصرحة", android: "لا", functions: "مقيّد (دون صلاحية المالك)", admin: "غير مباشر" },
    { role: "AUDITOR", scopeAr: "قراءة سجل التدقيق والمخاطر فقط", android: "لا", functions: "قراءة + تسجيل خطر", admin: "رقابة فقط" },
    { role: "OPERATIONS", scopeAr: "إدارة بلاغات SOS والفنيين والتجار", android: "ميداني", functions: "إسناد SOS + أجهزة", admin: "عمليات" },
    { role: "SUPPORT", scopeAr: "متابعة الشكاوى واستفسارات العملاء", android: "لا", functions: "قراءة استفسارات", admin: "دعم" },
    { role: "FINANCE", scopeAr: "مراجعة المحافظ والسحوبات والفواتير", android: "لا", functions: "تدقيق مالي", admin: "مالية" },
    { role: "REVIEWER", scopeAr: "مراجعة مستندات KYC للفنيين والتجار", android: "لا", functions: "توثيق KYC", admin: "مراجعة" },
    { role: "CONTENT_MANAGER", scopeAr: "إدارة الهوية الديناميكية والمحتوى والأسئلة الشائعة", android: "لا", functions: "تحديث brand_config والمحتوى", admin: "محتوى" },
    { role: "ADMIN", scopeAr: "إدارة تشغيلية عامة دون منح صلاحية OWNER", android: "مراقبة", functions: "إدارية", admin: "واسعة" },
    { role: "CUSTOMER", scopeAr: "الاستغاثة، السيارات، المحفظة الشخصية", android: "كامل (خاص)", functions: "محدود بحسابه", admin: "محظور" },
    { role: "TECHNICIAN", scopeAr: "استقبال بلاغات وطلب قطع غيار", android: "كامل (فني)", functions: "تحديث ميداني", admin: "محظور" },
    { role: "MERCHANT", scopeAr: "إدارة الكتالوج والأسعار والطلبات", android: "كامل (تاجر)", functions: "إدارة متجره", admin: "محظور" },
  ],
  previewAnalyzeCommand(rawCommand) {
    const text = String(rawCommand || "").trim();
    const lower = text.toLowerCase();
    const rules = [
      { dept: "marketing", agent: "marketing_agent", kws: ["تسويق", "حملة", "إعلان", "اعلان", "ترويج", "ميزانية", "سوشيال", "منافسين", "marketing", "campaign", "ads"], trigger: { kws: ["مدفوع", "ميزانية", "اطلاق", "إطلاق", "paid", "budget", "launch"], type: "PAID_ADS_LAUNCH" } },
      { dept: "design_creative", agent: "design_agent", kws: ["منشور", "منشورات", "تصميم", "فيديو", "ريلز", "شورتس", "محتوى", "هوية", "شعار", "post", "reel", "short", "content"], trigger: { kws: ["نشر جماعي", "broadcast", "bulk"], type: "BULK_PUSH_CAMPAIGN" } },
      { dept: "cto_tech", agent: "cto_agent", kws: ["تقني", "برمج", "خطأ", "أخطاء", "تحديث", "أندرويد", "تطبيق", "قواعد", "firebase", "android", "bug", "deploy", "rules"], trigger: { kws: ["نشر", "إنتاج", "deploy", "production", "قواعد", "rules"], type: "DEPLOY_PRODUCTION" } },
      { dept: "customer_intel", agent: "crm_analyst_agent", kws: ["عملاء", "عميل", "شرائح", "مناطق", "سوق", "ترك", "انخفاض", "customer", "crm", "segment"], trigger: null },
      { dept: "legal_risk", agent: "legal_risk_agent", kws: ["قانون", "قانوني", "رقاب", "مخاطر", "نزاع", "مخالف", "احتيال", "حذف", "legal", "risk", "audit", "delete"], trigger: { kws: ["حذف", "امسح", "delete", "purge"], type: "DELETE_DATA" } },
      { dept: "customer_service", agent: "support_agent", kws: ["شكوى", "شكاوى", "دعم", "رضا", "خدمة العملاء", "support", "complaint", "csat"], trigger: null },
      { dept: "operations", agent: "operations_agent", kws: ["بلاغ", "بلاغات", "فني", "فنيين", "تاجر", "تجار", "تشغيل", "أداء", "زمن الوصول", "sos", "device", "أجهزة"], trigger: { kws: ["إشعار جماعي", "اشعار جماعي", "bulk push"], type: "BULK_PUSH_CAMPAIGN" } },
      { dept: "executive", agent: "ceo_agent", kws: ["الشركة", "مالي", "مالية", "إيرادات", "تقرير", "سحب", "أرباح", "finance", "revenue", "withdraw"], trigger: { kws: ["سحب", "تحويل مالي", "صرف", "payout"], type: "FINANCIAL_EXECUTION" } },
    ];
    const delegated = [];
    const approvalTypes = [];
    rules.forEach((r) => {
      if (r.kws.some((k) => lower.includes(k))) {
        delegated.push({ departmentId: r.dept, agentId: r.agent });
        if (r.trigger && r.trigger.kws.some((k) => lower.includes(k))) {
          approvalTypes.push(r.trigger.type);
        }
      }
    });
    if (delegated.length === 0) {
      delegated.push({ departmentId: "executive", agentId: "ceo_agent" }, { departmentId: "operations", agentId: "operations_agent" });
    }
    return {
      normalizedCommand: text,
      primaryDepartment: delegated[0].departmentId,
      primaryAgent: delegated[0].agentId,
      delegatedUnits: delegated,
      requiresApproval: approvalTypes.length > 0,
      approvalTypes,
      planSteps: [
        "استلام الأمر وتوثيقه في سجل الأوامر",
        `تحليل النية وتحديد القسم الأساسي: ${delegated[0].departmentId}`,
        ...delegated.map((d) => `إسناد مهمة تنفيذية إلى ${d.agentId} (${d.departmentId})`),
        approvalTypes.length > 0
          ? `إيقاف التنفيذ الحساس ورفع طلب موافقة للمدير العام (${approvalTypes.join(", ")})`
          : "تنفيذ التحليل الداخلي وتجميع التقرير النهائي",
      ],
    };
  },
};
