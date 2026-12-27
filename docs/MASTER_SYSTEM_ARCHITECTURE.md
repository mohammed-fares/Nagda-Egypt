# MASTER SYSTEM ARCHITECTURE — Nagda Egypt (نجدة مصر)

**تاريخ التحديث:** 2026-12-27  
**المعرّفات المعتمدة (دون تعديل):**
- Android `applicationId`: `com.aistudio.nagdaegypt.kqrzm`
- Active `app/google-services.json` `project_id`: `gen-lang-client-0208522307`
- Firestore Named Database ID: `ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc`
- Cloud Functions Region: `us-central1`

## 1. المكونات الخمسة الرئيسية
| المكوّن | المسار الفعلي | الحالة (Section 27) |
|---|---|---|
| تطبيق العميل (Android Compose) | `app/src/main/java/com/example/ui/screens/CustomerSosScreen.kt` | `IMPLEMENTED & VERIFIED` (محلياً / Robolectric) — `REQUIRES REAL DEVICE TEST` |
| تطبيق الفني (Android Compose) | `app/src/main/java/com/example/ui/screens/TechnicianProScreen.kt` | `IMPLEMENTED & VERIFIED` (محلياً / Robolectric) — `REQUIRES REAL DEVICE TEST` |
| تطبيق التاجر (Android Compose) | `app/src/main/java/com/example/ui/screens/MerchantPosScreen.kt` | `IMPLEMENTED & VERIFIED` (محلياً / Robolectric) — `REQUIRES REAL DEVICE TEST` |
| لوحة الإدارة ومركز القيادة (Web Admin) | `web-admin/` (18 قسماً تشمل التصعيد والمحاكاة) | `PARTIALLY IMPLEMENTED` — `BLOCKED BY EXTERNAL CONFIGURATION` (`web-admin/firebase-config.js`) |
| الموقع الرسمي وSEO (Web Site) | `web-site/` (`index.html`, `robots.txt`, `sitemap.xml`) | `PARTIALLY IMPLEMENTED` — `BLOCKED BY EXTERNAL CONFIGURATION` (`submitContactInquiry` URL) |

## 2. طبقة الخادم والأمان الموحدة
- **Authentication:** Google Sign-In عبر Jetpack `CredentialManager` (ممنوع `signInAnonymously()`).
- **Cloud Functions (`functions/index.js`):** 41 دالة مصدّرة موزعة على وحدات متخصصة:
  - `index.js` (#1–8): الأدوار، KYC، انتقال SOS، التحقق من OTP، المحفظة، التواصل، التسويق.
  - `commandCenter.js` + `commandEngine.js` (#9–19): مركز القيادة والوكلاء المتخصصين والموافقات وأجهزة Android.
  - `sosWorkflow.js` + `sosEngine.js` (#20–26): إنشاء التذكرة الموحدة، الشات المعزول، KYC، المدفوعات والفواتير.
  - `platformControl.js` + `platformEngine.js` (#27–35): الهوية الموحدة للهاتف، التوافر، المخزون الذري، الإعدادات، الهوية البصرية.
  - `simulationCenter.js` + `simulationEngine.js` (#36–41): الشخصيات الافتراضية، منشئ السيناريوهات، التصعيد، فجوات الطلب.
- **ملاحظة:** الملفان `functions/growthHub.js` و `functions/growthEngine.js` موجودان على القرص لكن غير مصدّرين في `functions/index.js` (`IMPLEMENTED BUT NOT VERIFIED`).

## 3. الفصل المعماري بين الإنتاج والمحاكاة
- كل كيان محاكاة يكتب حصرياً في مجموعات معزولة (`virtual_users`, `virtual_user_sessions`, `simulation_scenarios`, `simulation_schedules`, `simulation_events`, `simulation_audit_logs`, `merchant_demo_orders`, `technician_demo_jobs`, `customer_demo_requests`, `sandbox_accounts`, `sandbox_events`).
- كل مستند محاكاة يحمل إلزامياً: `isSimulation: true`, `environment: "SANDBOX"`, `realTransaction: false`.
- `firestore.rules` يمنع العملاء والفنيين والتجار الحقيقيين من قراءة أو كتابة أي مجموعة محاكاة.

## 4. المراجع المرتبطة
- `docs/NAGDA_EGYPT_MASTER_DOCUMENTATION_AR.md`
- `docs/FINAL_INTEGRATION_VERIFICATION_REPORT_AR.md`
- `docs/MASTER_DATABASE_SCHEMA.md`
