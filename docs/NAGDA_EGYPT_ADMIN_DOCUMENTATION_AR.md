# توثيق لوحة التحكم والإدارة ومقارنة المشاريع — نجدة مصر
# Nagda Egypt — Admin Dashboard Documentation

## 1. لوحة الإدارة الموجودة فعليًا في مساحة العمل: `web-admin/`

- **التقنيات:** HTML5 + CSS3 + Vanilla JavaScript المعياري (بدون React/Vite/Build Step) + **خط Cairo Variable محلي (`./fonts/cairo-variable.ttf`)** + دعم **AR/EN RTL/LTR**.
- **الربط السحابي:** جسر ديناميكي `web-admin/modules/firebaseBridge.js` يحمّل **Firebase Web SDK v12.1.0** (`app`, `auth`, `firestore`, `functions`) **فقط** عند وجود `firebase-config.js` يحتوي على `apiKey` و`appId` و`projectId`.
- **الحالة الحالية للربط:** يوجد `firebase-config.example.js` فقط (لا يوجد `firebase-config.js`)؛ عند الفتح تعرض اللوحة **وضع Offline Preview صادقًا** وعلامة `—` بدل أي أرقام KPI وهمية.

### الملفات المفحوصة
- `web-admin/index.html` (69 سطرًا)
- `web-admin/styles.css` (534 سطرًا بعد إضافة `@font-face` المحلي لـ Cairo Variable)
- `web-admin/app.js` (1,130 سطرًا)
- `web-admin/modules/i18n.js` (91 سطرًا)
- `web-admin/modules/catalog.js` (134 سطرًا)
- `web-admin/modules/exportUtils.js` (27 سطرًا — تصدير CSV بترميز UTF-8 BOM + `window.print()` PDF)
- `web-admin/modules/firebaseBridge.js` (119 سطرًا)
- `web-admin/modules/platformControls.js` (286 سطرًا)
- `web-admin/package.json` (`npm run check` يفحص جميع ملفات JS السبعة)

### الأقسام الـ 16 الفعلية (`web-admin/app.js:6-23`)
1. `overview` — النظرة التنفيذية (تقرأ `getCommandCenterMetrics` عند الاتصال).
2. `command` — مركز الأوامر الذكي (`submitExecutiveCommand`).
3. `org` — الإدارات والموظفون (`org_departments`, `org_staff`, `upsertOrgUnit`).
4. `agents` — الوكلاء المتخصصون الـ 8 (`ai_agents` — قواعد توجيه ثابتة، لا نماذج LLM مستقلة).
5. `workflow` — المهام وسير العمل (`workflow_tasks`, `transitionWorkflowTask`).
6. `approvals` — مركز موافقات المالك (`approval_requests`, `decideApprovalRequest`).
7. `devices` — إدارة الأجهزة والأوامر الآمنة الـ 4 + `app_remote_config/global` (`sendDeviceCommand`, `updateRemoteConfig`).
8. `social` — منصات التواصل والإعلانات الـ 7 (`checkSocialOAuthReadiness` → تعيد `CONFIGURATION_REQUIRED`).
9. `content` — مصنع المحتوى (`content_items`, `createContentDraft`).
10. `crm` — تحليل العملاء والسوق واستفسارات الموقع (`contact_inquiries`).
11. `legal` — الإدارة القانونية والرقابة والمخاطر (`legal_risk_cases`, `createRiskCase`).
12. `ops` — عمليات SOS الموحدة + مراجعة KYC + تعيين الأدوار (`transitionSosTicket`, `reviewKycDocument`, `assignUserRole`).
13. `platform` — التحكم المركزي بالمنصة (`platformControls.js`: إعدادات الانتظار `dispatch_config`، التسعير `pricing_config`، الهوية `brand_config`، الإصدارات/Rollback، حسابات `SANDBOX`، `aiAgentsKillSwitch`، ومراقبة `getPlatformHealthSummary`).
14. `analytics` — التقارير والتحليلات + تصدير CSV/Excel/PDF (`exportUtils.js`).
15. `rbac` — مصفوفة الصلاحيات (16 دورًا).
16. `audit` — سجل التدقيق غير القابل للتعديل (`audit_logs`).

> **ملاحظة:** لا يوجد داخل `web-admin/` قسم مدمج بعد لـ `growthHub.js` (المقالات CMS / SEO / محرك البحث الذكي / الموصلات الـ 10).

---

## 2. لوحة العمليات الداخلية داخل تطبيق Android (`ControlPanelScreen.kt`)
- ملف: `app/src/main/java/com/example/ui/screens/ControlPanelScreen.kt` (1,211 سطرًا)، تُفتح عبر `AppEdition.ADMIN` أو عبر Deep Link `https://admin.nagda-egypt.com/dashboard`.
- تتطلب تحقق `verifiedIsAdmin` عبر Custom Claims عند تسجيل الدخول.
- تحتوي على نافذة حوار بعنوان `"غرفة عمليات نجدة مصر (WebRTC)"` (`ControlPanelScreen.kt:1108`) لكنها واجهة أولية بلا خادم WebRTC فعلي.

---

## 3. مقارنة `web-admin/` مع مشروع `admin-dashboard/` في فرع `feature/admin-dashboard-web`

> **إقرار صريح:** تم البحث في كامل مساحة العمل (`find . -iname '*admin*' -o -iname '*dashboard*'`) فكان الناتج **`./web-admin` فقط**. ونظرًا لعدم وجود مجلد `.git/` محلي داخل حاوية التطوير، **لا يمكن الوصول إلى فرع `feature/admin-dashboard-web` أو فحص مشروع `admin-dashboard/` (React/TypeScript/Vite) من هنا**.

| المعيار | `web-admin/` (موجود محليًا) | `admin-dashboard/` (`feature/admin-dashboard-web`) |
|---|---|---|
| التوفر في مساحة العمل | **متوفر ومفحوص بالكامل** | **غير متوفر محليًا (لا يوجد `.git/`)** |
| التقنية | HTML + CSS + Vanilla JS معياري | يُذكر أنه React + TypeScript + Vite (غير متحقق محليًا) |
| التكامل مع `functions/` الحالية | متوافق ومربوط بـ 35 دالة في `index.js` + `platformControl.js` + `commandCenter.js` | غير مؤكد محليًا |
| الخط الموحد Cairo Variable | مدمج محليًا (`web-admin/fonts/cairo-variable.ttf`) | غير مؤكد محليًا |
| الأقسام والوظائف | 16 قسمًا موثقًا بدون KPIs وهمية | يحتاج فحصًا مباشرًا على GitHub قبل التقييم |

**توصية قبل أي توحيد:** يجب استنساخ المستودع من GitHub محليًا وتشغيل مقارنة فعلية لملفات `feature/admin-dashboard-web:admin-dashboard/` مع `web-admin/` وتحديد أيهما يحتوي على خرائط/اختبارات/تكاملات أحدث قبل اتخاذ قرار الدمج أو الإلغاء.
