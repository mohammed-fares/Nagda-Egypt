# الوثيقة المرجعية الشاملة لمنظومة نجدة مصر
# Nagda Egypt — Master Project Documentation

> **نطاق الحقيقة الهندسية:** توثّق هذه الوثيقة **الواقع البرمجي والتشغيلي الفعلي** الموجود في مساحة العمل الحالية بتاريخ **2026-12-27**، استنادًا إلى فحص مباشر للملفات والكود وقواعد البيانات والاختبارات والتقارير السابقة. لم يُفحص مستودع GitHub عن بُعد أو فروعه المنفصلة لعدم وجود مجلد `.git/` محلي داخل حاوية التطوير.

---

## 1. بطاقة التعريف الرسمية

| البند | القيمة الفعلية المؤكدة |
|---|---|
| اسم المشروع | نجدة مصر — Nagda Egypt |
| معرّف تطبيق Android (`applicationId`) | `com.aistudio.nagdaegypt.kqrzm` |
| مستودع GitHub المعلن | `https://github.com/mohammed-fares/Nagda-Egypt` (غير متاح محليًا بدون `.git/`) |
| مشروع Firebase النشط (`app/google-services.json`) | `gen-lang-client-0208522307` *(ملاحظة: ورد `com-nagda-egypt` في التكليفات السابقة كهدف مقترح، ولم يُنقل إليه)* |
| عميلان داخل `app/google-services.json` | `com.aistudio.gatewaymetaverse.qrxkvn` (بقايا قالب سابق) + `com.aistudio.nagdaegypt.kqrzm` |
| قاعدة بيانات Firestore المسمّاة | `ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc` |
| حزمة التخزين (`storage_bucket`) | `gen-lang-client-0208522307.firebasestorage.app` |
| إجمالي سطور الكود المصدرية المفحوصة | **35,258 سطرًا** (Kotlin + JS + Rules + Tests) |
| النشر إلى الإنتاج | **لم يُنفّذ بعد** (قواعد Firestore وCloud Functions بانتظار موافقة المالك الصريحة) |

---

## 2. الشكل المعماري الحقيقي (المكونات الخمسة مقابل التطبيقات الفعلية)

تُعامل نجدة مصر وظيفيًا كمنظومة من **خمسة مكونات**، لكن معماريًا في الكود الفعلي تتكون من **3 وحدات تشغيلية + طبقة Backend موحدة**:

1. **تطبيق Android واحد متعدد الأدوار (Single APK / Single `applicationId`، بدون `productFlavors`)** يحتوي على 4 أوضاع واجهة تُبدَّل عبر `AppEdition` ودالة `tabsForEdition()` في `MainActivity.kt`:
   - **العميل (`AppEdition.CUSTOMER`)** → `CustomerSosScreen.kt`
   - **الفني (`AppEdition.TECHNICIAN`)** → `TechnicianProScreen.kt`
   - **التاجر (`AppEdition.MERCHANT`)** → `MerchantPosScreen.kt` *(ملاحظة حرجة: غير موصول بـ `NagdaRepository` أو `Cloud Functions` بعد)*
   - **لوحة العمليات الداخلية (`AppEdition.ADMIN`)** → `ControlPanelScreen.kt`
2. **لوحة التحكم والإدارة للويب (`web-admin/`)** — تطبيق HTML/CSS/Vanilla JS معياري (16 قسمًا، ثنائي اللغة AR/EN RTL)، يتصل ديناميكيًا بـ **Firebase Web SDK v12** عند توفير `firebase-config.js` (غير موجود حاليًا).
3. **الموقع الإلكتروني الرسمي (`web-site/`)** — موقع تعريفي ثابت (HTML/CSS/JS)، يضم نموذج تواصل مربوطًا بنقطة `submitContactInquiry` عند ضبط `window.NAGDA_CONTACT_ENDPOINT`.
4. **البنية الخلفية (`functions/` + `firestore.rules` + `firestore.indexes.json`)**:
   - **35 دالة Cloud Functions مُصدَّرة فعليًا** في `functions/index.js` (`index.js` + `commandCenter.js` + `sosWorkflow.js` + `platformControl.js`).
   - **14 دالة إضافية مسودة على القرص فقط** في `functions/growthHub.js` + `functions/growthEngine.js` **غير مستوردة وغير مُصدَّرة** في `functions/index.js`.
   - **773 سطرًا** من قواعد `firestore.rules` تغطي أكثر من 30 مجموعة و16 دورًا RBAC.

> **تنبيه حول فرع `feature/admin-dashboard-web` ومشروع `admin-dashboard/`:** لم يتمكن هذا الفحص من الوصول إلى هذا الفرع أو إلى أي مجلد `admin-dashboard/` مبني بـ React/TypeScript/Vite لأن مساحة العمل لا تحتوي على `.git/` ولا توجد نسخة منه على القرص. انظر `NAGDA_EGYPT_ADMIN_DOCUMENTATION_AR.md`.

```mermaid
flowchart LR
    A["Android واحد متعدد الأدوار\nCUSTOMER / TECHNICIAN / MERCHANT / ADMIN"] --> B["Firebase Auth + App Check + AI Logic + FCM"]
    A --> C["Cloud Functions (35 مُصدَّرة)"]
    W1["web-admin/ (16 قسماً)"] -. "يحتاج firebase-config.js" .-> C
    W2["web-site/ (تعريفي + نموذج تواصل)"] -. "يحتاج CONTACT_ENDPOINT" .-> C
    C --> D[("Firestore Named DB\n773 سطر قواعد RBAC")]
```

---

## 3. ملخص صادق لما يعمل، وما هو جزئي، وما لم يكتمل

### مكتمل ومختبر محليًا (على المحاكي / Unit / Robolectric)
- نظام الصلاحيات **16 دورًا RBAC** (`OWNER`, `SUPER_ADMIN`, `EXECUTIVE_MANAGER`, `DEPARTMENT_MANAGER`, `EMPLOYEE`, `AI_AGENT`, `AUDITOR`, `OPERATIONS`, `SUPPORT`, `FINANCE`, `REVIEWER`, `CONTENT_MANAGER`, `ADMIN`, `CUSTOMER`, `TECHNICIAN`, `MERCHANT`).
- **عزل رمز الوصول OTP** في `sos_tickets/{ticketId}/secrets/arrival` ومنعه في الوثيقة الرئيسية والإشعارات.
- **منع تعدد بلاغات SOS النشطة للعميل** عبر `active_sos_locks/{uid}` ومنع التعيين المزدوج للفني داخل Transaction.
- **تطبيع الهاتف المصري E.164** وحجز الهوية عبر `phone_identities/{e164}`.
- **حالة الانتظار `WAITING`** وقائمة الانتظار `sos_waitlist` ورسائل الانشغال AR/EN.
- **التسعير المركزي** (`pricing_config`) وحجز المخزون الذري (`createMerchantOrderAtomic`) ودفتر `inventory_ledger`.
- **عزل بيئة المحاكاة `SANDBOX`** وزر إيقاف الوكلاء `aiAgentsKillSwitch` والإعدادات ذات الإصدارات وRollback.
- **توحيد خط Cairo المتغير الحقيقي** (`200–900` عربي + إنجليزي + أرقام) في Android و`web-admin` و`web-site` وطباعة الفواتير والاستيكر بدون CDN خارجي.
- **أيقونة التطبيق المتكيفة (داكن/فاتح)** + طبقة `<monochrome>` شفافة + تكيّف `NagdaLogo` داخل التطبيق.
- **الذكاء الاصطناعي الفعلي داخل Android (`AiService.kt`)** عبر Firebase AI Logic (`gemini-4-hydrogen` مع fallback إلى `gemini-3.5-flash-lite`).

### منفذ جزئيًا / فجوات ربط مؤكدة في الكود
1. **ازدواجية مصدر بيانات SOS في واجهات Android:** رغم وجود `unifiedSosTicketsState` (`sos_tickets`) في `NagdaViewModel.kt` وتوجيه `createSosTicket()` للخادم، لا يزال `MainActivity.kt` يمرر `sosState` (المجموعة القديمة `users/{uid}/sosRequests`) إلى `CustomerSosScreen` و`TechnicianProScreen` و`ChatInboxScreen` و`ControlPanelScreen`.
2. **واجهة التاجر (`MerchantPosScreen.kt`) غير مربوطة بـ Firestore/Cloud Functions:** تعتمد على بيانات أولية ثابتة (`req_101`, `req_102`, `req_103`) ومتجر محلي `AiCatalogStore` بدل استدعاء `createMerchantOrderAtomic` وقراءة `merchants/{id}/orders`.
3. **منظومة التسويق والنمو والبحث الذكي (`growthEngine.js` / `growthHub.js`):** مكتوبة على القرص (676 + 662 سطرًا) **لكن غير مُصدَّرة في `functions/index.js`** ولا توجد لها اختبارات أو واجهة مدمجة في `web-admin` أو `web-site`.
4. **وكلاء مركز القيادة (`commandEngine.js`):** **محركات قواعد ثابتة (Deterministic keyword routers)** وليست نماذج LLM مستقلة.
5. **الموقع الرسمي (`web-site/`):** تعريفي فقط حاليًا مع نموذج تواصل ينتظر عنوان الدالة؛ لا يضم مقالات أو بحثًا ذكيًا أو `sitemap.xml` أو `robots.txt` أو تتبع SOS أو تسجيل دخول.
6. **بوابة CI (`.github/workflows/ci.yml`):** لا تفحص سوى `functions/index.js` و`marketingDispatcher.js` ولا تشغّل اختبارات `functions/*.test.js` ولا بقية ملفات `web-admin/modules/`.

### غير منفذ / محجوب باعتماديات خارجية
- **اختبارات الأجهزة الفعلية (2–3 أجهزة Android)** وإشعارات FCM الحية (لا يتوفر Emulator/ADB هنا).
- **الدفع والصرف الحي** (`Paymob / Stripe / InstaPay`) — يعيد `PAYMENT_PROVIDER_NOT_CONFIGURED` / `PENDING_PAYOUT_PROVIDER`.
- **SMS / WhatsApp OTP الحقيقي** — شاشة OTP تعمل بوضع معاينة محلية.
- **المكالمات الصوتية المجهولة (VoIP / WebRTC)** — واجهة أولية بلا خادم إشارات.
- **منصات التواصل والإعلانات الرسمية (Meta / IG / WA / TikTok / YouTube / Google Ads / GBP)** — تعيد `CONFIGURATION_REQUIRED` لغياب مفاتيح OAuth.
- **توقيع الإصدار التجاري** (`my-upload-key.jks`)، وملف `.firebaserc`، ونشر الاستضافة والنطاقات (`nagda-egypt.com` و`admin.nagda-egypt.com`).

---

## 4. فهرس المخططات والوثائق التخصصية
- `docs/NAGDA_EGYPT_DOCUMENTATION_INDEX_AR.md` — الفهرس الكامل لجميع الوثائق الـ15.
- `docs/diagrams/architecture_overview.mmd` — مخطط المعمارية الشاملة.
- `docs/diagrams/firestore_erd.mmd` — مخطط علاقات قاعدة البيانات ERD.
- `docs/diagrams/sos_lifecycle.mmd` — مخطط دورة حياة طلب الاستغاثة.
- `docs/screenshots/README.md` — جرد الأصول البصرية الحقيقية وقائمة اللقطات المطلوبة على جهاز فعلي.
