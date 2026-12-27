# تقرير الاختبارات والأمان والمخاطر المستقلة — منظومة نجدة مصر
## Nagda Egypt — Testing, CI/CD, Security Controls & Risk Register

**تاريخ الإعداد:** 2026-12-27  
**المعرّف:** `com.aistudio.nagdaegypt.kqrzm`  
**منهجية التدقيق:** قراءة وفحص ثابت للشفرة وملفات الاختبار والتقارير السابقة دون تعديل أي ملف برمجي ودون إعادة تشغيل أو اختلاق نتائج لم تُنفَّذ في هذه الدورة.

---

## 1. جرد الاختبارات الفعلية الموجودة على القرص (56 اختبارًا)

إجمالي حالات الاختبار الفعلية المكتشفة عبر البحث المباشر (`test(|@Test`) هو **56 اختبارًا** موزعة على 3 طبقات:

| الملف / المجموعة | العدد | آخر نتيجة موثقة | الدليل / المرجع | التاريخ | ما لم يُختبر |
|---|---:|---|---|---|---|
| `firestore.test.js` (محاكي Firestore) | **20** | **20/20 PASS** (12.4s) | `docs/MASTER_SYSTEM_INTEGRATION_REPORT.md` (أمر `firebase emulators:exec --only firestore --project demo-no-project`) | 2026-12-27 (دورة سابقة، لم يُعد تشغيله في دورة التوثيق) | لم يُختبر ضد قواعد منشورة على مشروع الإنتاج `gen-lang-client-0208522307` أو قواعد Storage (لا يوجد `storage.rules`). |
| `functions/commandCenter.test.js` (Node Unit) | **8** | **PASS** (ضمن 20/20، 253.8ms) | `docs/MASTER_SYSTEM_INTEGRATION_REPORT.md` | 2026-12-27 | لم يُختبر مع Firestore الحي أو OAuth خارجي حقيقي. |
| `functions/platformControl.test.js` (Node Unit) | **8** | **PASS** (ضمن 20/20، 253.8ms) | `docs/MASTER_SYSTEM_INTEGRATION_REPORT.md` | 2026-12-27 | لم يُختبر التزامن الفعلي تحت حمل مرتفع (Concurrency Load Test). |
| `functions/sosWorkflow.test.js` (Node Unit) | **4** | **PASS** (ضمن 20/20، 253.8ms) | `docs/MASTER_SYSTEM_INTEGRATION_REPORT.md` | 2026-12-27 | لم يُختبر مع إرسال FCM فعلي أو بوابة دفع حية. |
| `app/src/test/java/com/example/ExampleUnitTest.kt` | **1** | **PASS** (`BUILD SUCCESSFUL`) | تشغيل `./gradlew :app:testDebugUnitTest --no-daemon` في دورة توحيد خط Cairo والأيقونة | 2026-12-27 | اختبار نموذجي بسيط فقط. |
| `app/src/test/java/com/example/ExampleRobolectricTest.kt` | **1** | **PASS** (`BUILD SUCCESSFUL`) | نفس تشغيل Gradle أعلاه | 2026-12-27 | لا يغطي شاشات حقيقية. |
| `app/src/test/java/com/example/NagdaCommandCenterTest.kt` | **3** | **PASS** (`BUILD SUCCESSFUL`) | نفس تشغيل Gradle أعلاه | 2026-12-27 | لا يغطي استدعاء Cloud Functions حي. |
| `app/src/test/java/com/example/NagdaCoreUnitTest.kt` | **5** | **PASS** (`BUILD SUCCESSFUL`) | نفس تشغيل Gradle أعلاه | 2026-12-27 | لا يغطي Bluetooth OBD حقيقي أو GPS ميداني. |
| `app/src/test/java/com/example/NagdaRobolectricTest.kt` | **2** | **PASS** (`BUILD SUCCESSFUL`) | نفس تشغيل Gradle أعلاه | 2026-12-27 | لا يتحقق من رحلة المستخدم الكاملة عبر عدة شاشات على جهاز فعلي. |
| `app/src/test/java/com/example/NagdaUnifiedFlowTest.kt` | **4** | **PASS** (`BUILD SUCCESSFUL`) | نفس تشغيل Gradle أعلاه | 2026-12-27 | لا يكتشف انقسام `sosState` داخل `MainActivity.kt` أو انفصال `MerchantPosScreen.kt`. |
| **الإجمالي الموثق** | **56** | **محليًا PASS (لم يُعد تشغيله بدورة التوثيق)** | التقارير السابقة + ملفات الاختبار | 2026-12-27 | لا توجد اختبارات `androidTest/` أو اختبارات أجهزة فعلية (No Emulator/ADB). |

### اختبارات مطلوبة لم تُنفَّذ إطلاقًا (Not Executed)
- **End-to-End على جهازين حقيقيين (عميل + فني):** غير منفذ (لا يتوفر Emulator أو ADB أو أجهزة).
- **تسليم إشعارات FCM عبر الإنترنت:** غير منفذ.
- **بوابات الدفع الحقيقية (`Paymob` / `Stripe`):** غير منفذ (`PAYMENT_PROVIDER_API_KEY` غير مضبوط).
- **مكالمات الصوت `VoIP / WebRTC` بين جهازين:** غير منفذ (لا يوجد خادم إشارات).
- **اختبارات الأداء والحمل (Load / Stress / Cold Start / Battery):** غير منفذ.
- **اختبارات واجهة الويب الآلية (Playwright / Cypress لـ `web-admin/` و`web-site/`):** غير منفذ.
- **اختبارات `functions/growthHub.js` و`functions/growthEngine.js`:** لا توجد ملفات اختبار لهما على القرص.
- **فحص أمان ديناميكي (DAST / Penetration Testing):** غير منفذ.

---

## 2. فجوة خط أنابيب التكامل المستمر (`.github/workflows/ci.yml`)

بعد قراءة ملف `.github/workflows/ci.yml` كاملًا (68 سطرًا)، تبيّنت الفجوات التالية:

| البند داخل `ci.yml` | ما يفعله فعليًا | الفجوة المكتشفة |
|---|---|---|
| `android-verify` | فحص `grep` لمكافحة `signInAnonymously`, `signInWithEmailAndPassword`, مفاتيح `AIzaSy...`, `BEGIN PRIVATE KEY`، ثم `./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon`. | جيد مبدئيًا، لكنه لا يشغّل فحص Android Lint ولا يفحص `release` build أو توافر `google-services.json` لبيئات Staging/Prod. |
| `JavaScript Syntax Checks` (السطور 52–59) | يشغّل `node --check` فقط على 6 ملفات: `functions/index.js`, `functions/marketingDispatcher.js`, `firestore.test.js`, `web-admin/app.js`, `web-admin/firebase-config.example.js`, `web-site/app.js`. | **يتجاهل** ملفات حيوية عديدة: `functions/commandCenter.js`, `functions/commandEngine.js`, `functions/platformControl.js`, `functions/platformEngine.js`, `functions/sosWorkflow.js`, `functions/growthHub.js`, `functions/growthEngine.js`، وجميع وحدات `web-admin/modules/*.js`. |
| تشغيل اختبارات دوال الخادم | **غير موجود** — يشغّل فقط `firestore.test.js` ضد المحاكي. | **لا يشغّل** `node --test functions/commandCenter.test.js functions/platformControl.test.js functions/sosWorkflow.test.js`. |
| فحص التبعيات والثغرات | **غير موجود**. | لا يوجد `npm audit` أو Dependency Check. |

---

## 3. الضوابط الأمنية التي تم التحقق منها داخل الشيفرة

| الضابط الأمني | مكان التحقق | التقييم |
|---|---|---|
| **عزل رمز الوصول (arrival OTP)** | `firestore.rules` (`sos_tickets/{ticketId}/secrets/arrival`) + `sosWorkflow.js` | **قوي** — الرمز غير مخزَّن في الوثيقة الرئيسية ومحظور قراءته من الفنيين. |
| **قفل بلاغ نشط واحد للعميل** | `active_sos_locks/{uid}` داخل Transaction في `createSosTicket` | **قوي** — يمنع التكرار والتلاعب عند الإرسال المتزامن. |
| **نظام صلاحيات RBAC (16 دورًا)** | `firestore.rules` (773 سطرًا) + `functions/index.js` + `commandEngine.js` | **قوي** — يشمل `CONTENT_MANAGER` ويقفل الكتابة المباشرة للمجموعات المالية والتنظيمية (`allow write: if false;`). |
| **عزل بيئة المحاكاة `SANDBOX`** | `firestore.rules` (`sandbox_accounts`, `sandbox_events`) + `runSimulationScenario` | **قوي** — محظور على أدوار العميل والفني والتاجر، مع `fcmSentToRealUsers: 0` وزر `aiAgentsKillSwitch`. |
| **فلترة محادثة البلاغ لمنع التحايل** | `sosWorkflow.js` (`sosWorkflow.test.js`) | **جيد** — يفلتر أرقام الهواتف والروابط داخل `sos_tickets/{id}/messages`. |
| **قائمة أوامر جهاز آمنة** | `commandCenter.js` (`sendDeviceCommand`) | **جيد** — مقيد بـ 4 أوامر آمنة مسموحة فقط. |
| **منع طرق المصادقة المحظورة** | `.github/workflows/ci.yml` + فحص سابق (`CLEAN_SECURITY_SCAN`) | **قوي** — لا يوجد `signInAnonymously` ولا `signInWithEmailAndPassword` داخل الكود. |
| **تضمين خط Cairo محليًا (Offline)** | `app/src/main/assets/fonts/`, `web-admin/fonts/`, `web-site/fonts/` | **جيد** — تمت إزالة الاعتماد على Google Fonts CDN، ما يقلل تسرب metadata للشبكة ويحسن الخصوصية. |
| **حماية الأسرار داخل التوثيق** | هذه الحزمة بالكامل | **ملتزم** — لم تُعرض أي مفاتيح API أو توكنات أو قيم حساسة من `google-services.json`. |

---

## 4. سجل المشاكل والمخاطر المستقل (Issues & Risks Register)

### أ. مخاطر حرجة (`Critical`)
| الرمز | الوصف | الدليل | الأثر المحتمل | الإجراء المطلوب |
|---|---|---|---|---|
| **CRIT-01** | **عدم التحقق من نشر الإنتاج وتضارب Project ID** (`gen-lang-client-0208522307` في `app/google-services.json` مقابل `com-nagda-egypt` كهدف قديم في التوجيهات) وغياب `.firebaserc`. | `app/google-services.json`, `docs/MASTER_SYSTEM_INTEGRATION_REPORT.md` | نشر القواعد أو الدوال على مشروع خاطئ أو بقاء الإنتاج بدون قواعد/فهارس/دوال محدثة. | توحيد مشروع Firebase المستهدف وإنشاء `.firebaserc` ثم النشر إلى Staging أولًا بموافقة المالك. |
| **CRIT-02** | **غياب `storage.rules` وإعدادات Storage/Hosting في `firebase.json`**. | قراءة `firebase.json` | ملفات KYC والفواتير والصور قد تفتقر إلى قواعد حماية موثّقة أو لا يمكن نشرها بشكل منضبط. | كتابة `storage.rules` صارمة واختبارها بالمحاكي وإضافة `hosting` عند اعتماد النشر. |
| **CRIT-03** | **غياب مفتاح توقيع الإصدار `my-upload-key.jks`**. | التقارير السابقة وبيئة الحاوية | استحالة رفع حزمة إنتاج موقّعة إلى Google Play. | إنشاء/توفير Upload Keystore خارج المستودع عبر أسرار CI/Play App Signing. |
| **CRIT-04** | **انعدام اختبارات E2E على أجهزة Android فعلية**. | غياب Emulator/ADB | وجود أخطاء تشغيلية أو صلاحيات/إشعارات/خرائط/كاميرا لن تظهر في Robolectric. | تنفيذ اختبار ميداني إلزامي على جهازين فعليين (عميل + فني) في Staging. |

### ب. مخاطر عالية (`High`)
| الرمز | الوصف | الدليل | الأثر المحتمل | الإجراء المطلوب |
|---|---|---|---|---|
| **HIGH-01** | **انقسام مصدر بيانات SOS والمحادثات في `MainActivity.kt`**. | `MainActivity.kt:426,592,607,630,646` مقابل `NagdaViewModel.kt:303` | قد تُنشأ بلاغات في `sos_tickets` بينما تعرض الواجهة `users/{uid}/sosRequests` و`chatMessages`. | ترحيل جميع شاشات Compose لقراءة `unifiedSosTicketsState` و`sos_tickets/{id}/messages`. |
| **HIGH-02** | **انفصال شاشة التاجر `MerchantPosScreen.kt` عن الخادم**. | `MainActivity.kt:623-628` (`req_101..103` محلية) | التاجر لا يستقبل طلبات حقيقية ولا يخصم مخزون Firestore فعليًا. | تمرير `ViewModel/Repository` وربط `createMerchantOrderAtomic` و`SparePartsLookupDialog`. |
| **HIGH-03** | **غياب إعدادات الدفع (`Paymob/Stripe`) وSMS OTP وOAuth**. | `sosWorkflow.js`, `commandCenter.js`, `AuthOtpScreen.kt:829` | تعطّل الدفع الإلكتروني، المصادقة بالرسائل، والنشر التسويقي الآلي. | توفير الحسابات والمفاتيح الرسمية في Secret Manager وإلغاء وضع المعاينة المحلي للـ OTP. |
| **HIGH-04** | **غياب `web-admin/firebase-config.js`**. | مجلد `web-admin/` | لوحة الإدارة غير قادرة على الاتصال بقاعدة البيانات أو عرض بيانات حقيقية. | إنشاء ملف التكوين للبيئة (Staging ثم Production) عبر إعدادات النشر الآمنة. |
| **HIGH-05** | **عدم القدرة على فحص فرع `feature/admin-dashboard-web` والمستودع البعيد**. | غياب `.git/` محليًا | احتمال وجود تعديلات أو لوحة React/TS/Vite أحدث في GitHub غير مدمجة أو غير موثّقة. | مراجعة الفرع على GitHub مباشرة والمقارنة مع `web-admin/` قبل توحيد لوحة الإدارة. |

### ج. مخاطر متوسطة (`Medium`)
| الرمز | الوصف | الدليل | الأثر المحتمل | الإجراء المطلوب |
|---|---|---|---|---|
| **MED-01** | **وجود 14 دالة مسودة غير مصدّرة وغير مختبرة** في `functions/growthHub.js` و`functions/growthEngine.js`. | `functions/index.js` لا يستوردهما | شيفرة ميتة/غير مترابطة بدون قواعد Firestore أو اختبارات أو واجهة إدارة. | إما مراجعتها وكتابة قواعدها واختباراتها وتصديرها أو أرشفتها في فرع مستقل. |
| **MED-02** | **فجوة تغطية `.github/workflows/ci.yml`**. | `.github/workflows/ci.yml:52-67` | أخطاء syntax أو منطق في `platformControl.js`/`commandCenter.js`/`sosWorkflow.js`/`web-admin/modules/*.js` تمر دون كشف. | توسيع `node --check` وإضافة `node --test` لملفات اختبار الدوال الثلاثة. |
| **MED-03** | **وجود معرّف حزمة قديم `com.aistudio.gatewaymetaverse.qrxkvn` داخل `app/google-services.json`**. | قراءة `app/google-services.json` | ارتباك إعدادات OAuth / SHA-1 / Firebase Analytics. | التحقق من حاجته أو استصدار `google-services.json` نظيف لـ `com.aistudio.nagdaegypt.kqrzm` فقط عند تهيئة الإنتاج. |
| **MED-04** | **أزرار وحوارات WebRTC/VoIP غير متصلة بخادم إشارات**. | `PublicCarContactScreen.kt:735`, `ControlPanelScreen.kt:1108` | إرباك المستخدم في حال إطلاقها كأنها مكالمة فعلية. | إما ربط خادم إشارات VoIP/WebRTC حقيقي أو إخفاء/وسم الميزة كـ"قريبًا" في الإصدار الأول. |
| **MED-05** | **نقص SEO الفني في `web-site/`** (`robots.txt`, `sitemap.xml`, JSON-LD, `canonical`, `hreflang`, CMS، بحث). | فحص مجلد `web-site/` | ضعف الفهرسة والأداء التسويقي عند إطلاق النطاق الرسمي. | إضافة ملفات SEO الأساسية وCMS وربط النطاق. |

### د. مخاطر وملاحظات منخفضة (`Low`)
| الرمز | الوصف | الدليل | الأثر | الإجراء المقترح |
|---|---|---|---|---|
| **LOW-01** | وجود 3 تبعيات معلّقة (commented-out) في `app/build.gradle.kts`. | فحص `app/build.gradle.kts` | تشويش صيانة طفيف فقط. | تنظيفها بعد تثبيت خطة الإصدار. |
| **LOW-02** | تحذير استخدام `Locale(String, String)` القديم في `InvoicePrintHelper.kt:59`. | فحص سابق للطباعة | تحذير ترجمة/Deprecation دون تعطل حالي. | الاستبدال بـ `Locale.forLanguageTag("ar-EG")`. |
| **LOW-03** | بقاء الأصل القديم `ic_nagda_fg.jpg` غير المستخدم بعد تحديث الأيقونات المتجهة. | `docs/TYPOGRAPHY_AND_ICON_REPORT.md` | زيادة بسيطة غير لازمة في حجم الأصول. | حذفه فقط عند تنظيف الإصدار وبموافقة المالك. |
