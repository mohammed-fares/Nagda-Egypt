# تقرير إتمام التكامل والتحقق النهائي — نجدة مصر (Nagda Egypt)

**تاريخ التنفيذ:** 2026-12-27  
**المستودع / بيئة العمل:** بيئة AI Studio السحابية (`/app/applet`) — *لا يوجد مجلد `.git/` محلياً (`fatal: not a git repository`)*  
**معرّف تطبيق Android:** `com.aistudio.nagdaegypt.kqrzm`  
**الالتزام بالقيود:** لم يتم نشر قواعد أو فهارس أو دوال Firebase، ولم يتم تغيير معرّف مشروع Firebase، ولم تُحذف ملفات أو مفاتيح أو مسارات قديمة (`observeSosRequests()` / `observeChatMessages()` محفوظة). تم حفظ نسخ احتياطية من 12 ملفاً قبل التعديل داخل `docs/backups/pre-final-integration/`.

> **التصنيفات المعتمدة حصراً في هذا التقرير:**  
> `IMPLEMENTED & VERIFIED` · `IMPLEMENTED BUT NOT INTEGRATED` · `PARTIALLY IMPLEMENTED` · `BLOCKED BY EXTERNAL REQUIREMENT` · `NOT EXECUTED` · `READY FOR STAGING` · `READY FOR PRODUCTION`

---

## 1. تدقيق الحالة الحالية ومطابقة التقرير

| البند | النتيجة الفعلية | الحالة |
| --- | --- | --- |
| رقم Commit المُختبر | **غير متاح** — لا يوجد مجلد `.git/` داخل مساحة العمل (`git exists: False`). | `NOT EXECUTED` |
| ربط الشاشات بمسار SOS الموحد (`sos_tickets`) | كان `NagdaViewModel` يحتوي دوال `sos_tickets`، لكن `MainActivity.kt` كان لا يزال مربوطاً بالمسار القديم `sosRequestsState` و`chatMessagesState`. **تم إصلاح ذلك بالكامل** وربط `displaySosRequestsState` و`displayChatMessagesState` عبر جميع الشاشات. | `IMPLEMENTED & VERIFIED` |
| شاشة التاجر (`MerchantPosScreen.kt`) | كانت تعرض طلبات ثابتة (`req_101..103`) بدون اتصال بـ ViewModel. **تم تعديلها** لقراءة `merchants/{uid}/orders` و`products` الفعلية في الوضع السحابي، مع إظهار شارة معاينة محلية صريحة في وضع الزائر فقط. | `IMPLEMENTED & VERIFIED` |
| تمرير OTP المقنّع عند مسح الاستيكر (`TechnicianProScreen.kt`) | كان السطر 235 يمرر `scannerTicket.arrivalOtp` مباشرةً إلى `onVerifyOtp`، وفي الوضع السحابي تكون القيمة `••••`. **تم إصلاحه** لتحويل الفني لإدخال الكود اليدوي المكون من 4 أرقام أو مسح QR الوصول الفعلي دون إرسال `••••` للخادم. | `IMPLEMENTED & VERIFIED` |
| 14 دالة نمو/تسويق في `functions/growthHub.js` و`functions/growthEngine.js` | ملفات موجودة وتجتاز `node --check` لكنها غير مُصدَّرة في `functions/index.js`. | `IMPLEMENTED BUT NOT INTEGRATED` |
| اختبارات CI (`.github/workflows/ci.yml`) | لا تشغّل `functions/*.test.js` ولا تتحقق من `web-admin/modules/*.js`. | `PARTIALLY IMPLEMENTED` |
| النسخ الاحتياطية قبل التعديل | محفوظة كاملة في `docs/backups/pre-final-integration/` (12 ملفاً). | `IMPLEMENTED & VERIFIED` |

---

## 2. حالة ترحيل شاشات Android إلى المسار الموحد

تم ترحيل جميع الشاشات المطلوبة مع الإبقاء على `observeSosRequests()` و`observeChatMessages()` و`LocalGuestRepository` لدعم التوافق ووضع الزائر المحلي:

| الشاشة / المكوّن | التغييرات المنفذة | الحالة |
| --- | --- | --- |
| `Models.kt` | إضافة `relatedTicketId` إلى `MerchantOrderDoc`، وإضافة `pricingSnapshot` و`waitlist` ودعم تمرير `ownerArrivalOtp` الاختياري في `UnifiedSosTicket.toDisplaySosRequest(...)` مع إخفاء OTP عن غير المالك (`••••`). | `IMPLEMENTED & VERIFIED` |
| `NagdaDataSource.kt` & `NagdaRepository.kt` | تثبيت عقد المسار الموحد (`isCloudBacked`, `currentAuthUid`, `observeUnifiedSosTickets`, `observeAvailableSosTicketsForTech`, `observeAssignedSosTicketsForTech`, `observeAllSosTicketsForOps`, `observeTicketMessages`, `observeArrivalSecretOtp`, `observeMyInvoices`, `observeMerchantProducts`, `observeMerchantOrders`, `callCreateUnifiedSosTicket` مع `idempotencyKey`, `callTransitionUnifiedTicket`, `callSendUnifiedTicketMessage`, `verifyArrivalAndReleaseDeposit`, `callIssueInvoice`, `callSubmitKycSubmission`, `callUpdateTechnicianAvailability`, `callCreateMerchantOrderAtomic`, `syncMerchantProduct`, `updateMerchantOrderStatus`). | `IMPLEMENTED & VERIFIED` |
| `NagdaViewModel.kt` | تدفق واعي بالدور (`CUSTOMER` / `TECHNICIAN` / `ADMIN`/`OPS`)، حارس قراءة `secrets/arrival` للمالك فقط، دمج `sos_tickets/{id}/messages`، منع التكرار (`idempotencyKey` يُعاد استخدامه عند إعادة المحاولة بعد فشل الشبكة) + أقفال `inFlightKeys`، وإدارة `syncErrorMessage` مع `retrySync()`. | `IMPLEMENTED & VERIFIED` |
| `MainActivity.kt` | التحويل إلى `displaySosRequestsState` و`displayChatMessagesState`، مزامنة `setActiveSessionContext(edition, verifiedRole)`، شريط خطأ مزامنة مع زر **إعادة المحاولة**، وتمرير الفواتير ومنتجات/طلبات التاجر ودوال الربط الذري لكل شاشة. | `IMPLEMENTED & VERIFIED` |
| `CustomerSosScreen.kt` | دعم حالات `WAITING` (رسالة الانتظار `busyMessageAr`) و`ACCEPTED` و`IN_PROGRESS`، عرض الفواتير الرسمية الصادرة من الخادم (`InvoiceDoc`) داخل `CompletedWarrantyCard`، وربط `onOpenChatTicket`. | `IMPLEMENTED & VERIFIED` |
| `TechnicianProScreen.kt` | دعم `WAITING` و`ACCEPTED` و`IN_PROGRESS`، منع تمرير OTP المقنّع `••••` عند مسح استيكر السيارة الدائم، تمرير `onToggleAvailability`، `onOpenChatTicket`، وربط `SparePartsLookupScreen` بالطلبات الذرية. | `IMPLEMENTED & VERIFIED` |
| `ChatInboxScreen.kt` | دعم `onOpenThread` لتفعيل مستمع `sos_tickets/{id}/messages` عند فتح أي محادثة، وتضمين `WAITING`/`ACCEPTED`/`IN_PROGRESS` ضمن البلاغات النشطة. | `IMPLEMENTED & VERIFIED` |
| `MerchantPosScreen.kt` | عرض الطلبات السحابية الفعلية من `merchants/{uid}/orders` في الوضع المسجّل مع أزرار تحديث الحالة (`ACCEPTED`, `UNAVAILABLE`, `READY`, `DISPATCHED`)، وشارة معاينة محلية صريحة في وضع الزائر فقط. | `IMPLEMENTED & VERIFIED` |
| `SparePartsLookupDialog.kt` | دعم `cloudListings` وتنفيذ الطلب الذري `onCreateAtomicOrder` المرتبط بـ `relatedTicketId = ticket.id`. | `IMPLEMENTED & VERIFIED` |
| `ProfileScreen.kt` | عرض الفواتير الرسمية الصادرة من الخادم (`InvoiceDoc`) ضمن قسم الضمانات النشطة للعميل. | `IMPLEMENTED & VERIFIED` |
| `ControlPanelScreen.kt` | استقبال `displaySosRequestsState` و`displayChatMessagesState` عبر `MainActivity.kt`؛ في وضع الإدارة الموثّق يقرأ كافة البلاغات عبر `observeAllSosTicketsForOps()`. | `IMPLEMENTED & VERIFIED` |

---

## 3. خريطة التكامل الفعلي للمكونات الخمسة

`UI ← Repository/API ← Cloud Function ← Firestore ← Displayed Result`

| المكوّن | المسار الكامل المربوط في الكود | الحالة |
| --- | --- | --- |
| **1. العميل (Customer)** | `CustomerSosScreen` ← `NagdaViewModel.createSosTicket(idempotencyKey)` / `NagdaRepository.callCreateUnifiedSosTicket` ← Cloud Function `createSosTicket` ← `sos_tickets/{id}` + `secrets/arrival` + `active_sos_locks` + `sos_waitlist` ← عرض التذكرة بحالتها (`SEARCHING`/`WAITING`) ورمز OTP الخاص بالمالك فقط والفواتير الرسمية `invoices`. | `IMPLEMENTED & VERIFIED` |
| **2. الفني (Technician)** | `TechnicianProScreen` ← `acceptSosRequestAsTechnician` / `verifyArrivalOtp` / `completeSosJob` / `updateTechnicianAvailability` ← Cloud Functions `transitionSosTicket` / `verifyArrivalOtp` / `issueInvoice` / `updateTechnicianAvailability` ← `sos_tickets/{id}` + `invoices/{id}` + `technician_presence` ← عرض حالة البلاغ محدثة، إخفاء OTP دائماً (`••••`)، وطلب قطع غيار ذري مربوط بالبلاغ عبر `createMerchantOrderAtomic`. | `IMPLEMENTED & VERIFIED` |
| **3. التاجر (Merchant)** | `MerchantPosScreen` / `SparePartsLookupScreen` ← `NagdaRepository.observeMerchantProducts` & `observeMerchantOrders` & `callCreateMerchantOrderAtomic` & `updateMerchantOrderStatus` ← Cloud Function `createMerchantOrderAtomic` ← `merchants/{uid}/products` + `merchants/{uid}/orders` + `inventory_ledger` ← عرض الطلبات الحقيقية المرتبطة بالبلاغات دون بيانات وهمية في الوضع المسجّل. | `IMPLEMENTED & VERIFIED` |
| **4. لوحة الإدارة (Web Admin & Android Ops)** | `web-admin/modules/firebaseBridge.js` & `ControlPanelScreen` ← `observeAllSosTicketsForOps()` / Callables (`commandCenter.js`, `platformControl.js`) ← `sos_tickets` + `system_settings` + `command_tasks` + `audit_logs` ← عرض البلاغات والإعدادات الحقيقية للمسؤولين الموثّقين عبر Custom Claims فقط. | `PARTIALLY IMPLEMENTED` *(لوحة Android مربوطة ومُختبرة؛ لوحة الويب `firebase-config.js` غير موجودة بعد)* |
| **5. الموقع الرسمي (Official Website)** | `web-site/index.html` + `web-site/app.js` ← يجتاز `node --check` لكن لا توجد تهيئة Firebase حية/نشر Hosting (`.firebaserc` و`hosting` غير موجودين في `firebase.json`). | `BLOCKED BY EXTERNAL REQUIREMENT` |

---

## 4. التحقق من إعدادات Firebase والتعارض القائم

> **تحذير:** لم يتم تغيير أي Project ID أو نشر أي إعدادات التزاماً بالتعليمات.

| الإعداد | القيمة الفعلية داخل الملفات | الملاحظة |
| --- | --- | --- |
| `app/google-services.json` `project_id` | `gen-lang-client-0208522307` | يتعارض مع اسم المشروع المذكور في بعض المطالبات السابقة (`com-nagda-egypt`). |
| `app/google-services.json` `storage_bucket` | `gen-lang-client-0208522307.firebasestorage.app` | متوافق مع `project_id` الحالي. |
| Android Clients داخل `google-services.json` | `com.aistudio.nagdaegypt.kqrzm` **و** `com.aistudio.gatewaymetaverse.qrxkvn` | يوجد client قديم من القالب بجانب معرّف التطبيق الحالي؛ يُنصح بمراجعته قبل الإطلاق التجاري. |
| Firestore Named Database (`firebase.json`) | `ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc` | مطابق بين `firebase.json` و`firebase_applet_config.xml` و`functions/index.js` و`web-admin/firebase-config.example.js`. |
| Cloud Functions Region | `us-central1` | مطابق عبر Android وWeb Admin وCloud Functions. |
| ملفات مفقودة مطلوبة للتشغيل السحابي الكامل | `.firebaserc` · `storage.rules` · `web-admin/firebase-config.js` · `my-upload-key.jks` · `.git/` | يجب توفيرها في بيئة Staging/Production قبل النشر. |
| قواعد وفهارس Firestore | `firestore.rules` و`firestore.indexes.json` موجودتان | لم تُنشَر على السحابة التزاماً بقيود المهمة؛ تم التحقق منها محلياً في المحاكي (`20/20 PASS`). |

---

## 5. نتائج الاختبارات الفعلية وسجلات التنفيذ

جميع النتائج أدناه مستخرجة من **تشغيل فعلي** بتاريخ `2026-12-27`:

| الفحص / الاختبار | الأمر الفعلي | النتيجة الفعلية | الحالة |
| --- | --- | --- | --- |
| **Android Build** | `compile_applet` | `Build succeeded - the applet is compiled` | `IMPLEMENTED & VERIFIED` |
| **Android Unit + Robolectric + Integration** | `./gradlew :app:testDebugUnitTest --no-daemon --console=plain` | `BUILD SUCCESSFUL in 30s` — **7 Suites / 21 Tests / 0 Failures / 0 Errors / 0 Skipped** | `IMPLEMENTED & VERIFIED` |
| **Backend Unit Tests** | `node --test functions/commandCenter.test.js functions/sosWorkflow.test.js functions/platformControl.test.js` | **20/20 PASS** (`fail 0`, `duration_ms 192.75`) | `IMPLEMENTED & VERIFIED` |
| **Firestore Emulator Security Tests** | `npx --yes firebase-tools@15.38.1 emulators:exec --only firestore --project demo-no-project "FIRESTORE_EMULATOR_HOST=127.0.0.1:8085 node --test --test-reporter=spec firestore.test.js"` | **20/20 PASS** (`fail 0`, `skipped 0`, `duration_ms 15051.91`) | `IMPLEMENTED & VERIFIED` |
| **Web Admin + Website + Functions Syntax** | `node --check` على 20 ملفاً + `npm --prefix web-admin run check && npm --prefix web-site run check` | **20/20 OK** (`exit 0`) | `IMPLEMENTED & VERIFIED` |
| **فحص الأنماط الأمنية الساكن** | `grep -rnIE 'signInAnonymously\|signInWithEmailAndPassword\|AIzaSy\|BEGIN PRIVATE KEY\|local\.properties' app/src/main/ functions/ web-admin/ web-site/ --exclude-dir=node_modules` | `NO_MATCHES_FOUND` | `IMPLEMENTED & VERIFIED` |
| **Android Instrumented Tests (`androidTest/`)** | غير متوفر (لا يوجد Android Emulator / ADB في هذه البيئة) | لم يُنفذ | `NOT EXECUTED` |

### تفصيل حزم اختبارات Android (`app/build/test-results/testDebugUnitTest/`)

- `com.example.ExampleRobolectricTest`: `tests=1, failures=0, errors=0, skipped=0, time=7.051s`
- `com.example.ExampleUnitTest`: `tests=1, failures=0, errors=0, skipped=0, time=0.0s`
- `com.example.NagdaCommandCenterTest`: `tests=3, failures=0, errors=0, skipped=0, time=0.188s`
- `com.example.NagdaCoreUnitTest`: `tests=5, failures=0, errors=0, skipped=0, time=0.027s`
- `com.example.NagdaIntegrationFlowTest` *(جديد)*: `tests=5, failures=0, errors=0, skipped=0, time=0.609s`
  - إعادة استخدام `idempotencyKey` بعد فشل الشبكة ومنع التكرار + إظهار OTP للمالك فقط.
  - إخفاء OTP عن الفني دائماً (`••••`) + قبول البلاغ + رفض `••••` محلياً + التحقق عبر الخادم + إصدار الفاتورة (`callIssueInvoice`).
  - تعامل آمن مع خطأ `PERMISSION_DENIED` للفني غير الموثّق وإظهار رسالة واضحة للمستخدم.
  - حجب أرقام الهواتف في المحادثة المشتركة + ربط طلب التاجر الذري بـ `relatedTicketId` + تحديث حالة الطلب.
  - قراءة كافة البلاغات عبر `observeAllSosTicketsForOps()` لدور الإدارة (`ADMIN`/`OPS`).
- `com.example.NagdaRobolectricTest`: `tests=2, failures=0, errors=0, skipped=0, time=0.205s`
- `com.example.NagdaUnifiedFlowTest`: `tests=4, failures=0, errors=0, skipped=0, time=0.16s`

### تفصيل اختبارات قواعد Firestore (20/20 PASS)

1. `Unauthenticated users cannot read or write profiles`
2. `Owner can create neutral profile but cannot self-elevate role/KYC/balance`
3. `Reviewer can update kycStatus only; cannot alter role or wallet`
4. `SUPER_ADMIN can delete user; regular ADMIN cannot`
5. `Wallet ledger is strictly server-only for writes`
6. `SOS ticket blocks plaintext arrivalOtp on main doc and isolates secrets/arrival from technicians`
7. `FCM device tokens and notifications inbox enforce owner scoping`
8. `Merchant cloud products/orders/invoices enforce merchant ownership and server-only invoices`
9. `Audit logs and contact inquiries are strictly server-only for writes`
10. `Marketing campaigns remain Admin-only`
11. `Command Center collections allow employee/auditor read, deny customer read and all client writes`
12. `device_commands allows only target device EXECUTED/FAILED ack and blocks payload tampering`
13. `app_remote_config/global allows signed-in read and blocks all client writes`
14. `AI_AGENT cannot delete users, read private OTP secrets, or elevate privileges`
15. `Shared sos_tickets/{ticketId}/messages isolates chat to owner + assigned verified tech + ops and blocks spoofing`
16. `kyc_submissions enforces UNDER_REVIEW creation only and blocks self-approval`
17. `payments and invoices are strictly server-only writes and scoped to participants`
18. `phone_identities, active_sos_locks, and sos_waitlist enforce server-only writes and scoped reads`
19. `inventory_ledger and sandbox collections are strictly isolated and server-written`
20. `system_settings configs readable by signed-in users, config_versions accessible to CONTENT_MANAGER, zero client writes`

---

## 6. سيناريو اختبار Staging الشامل (E2E — 10 خطوات)

*(تتطلب هذه الخطوات بيئة Staging حقيقية وحسابات Google وأجهزة فعلية؛ لذا تُصنّف جميع خطوات التشغيل الفعلي على الأجهزة بـ `NOT EXECUTED` حالياً)*

| # | الخطوة | النتيجة المتوقعة | الحالة الحالية |
| --- | --- | --- | --- |
| 1 | تسجيل دخول العميل عبر Google (Credential Manager) | إنشاء ملف محايد بدون صلاحيات إدارية أو رصيد ذاتي. | `NOT EXECUTED` |
| 2 | إنشاء بلاغ SOS من هاتف العميل ثم قطع الشبكة وإعادة المحاولة | حفظ تذكرة واحدة فقط داخل `sos_tickets` بنفس `idempotencyKey` مع عرض `OTP` للعميل فقط. | `NOT EXECUTED` |
| 3 | اختبار إنشاء بلاغ عند انشغال جميع الفنيين | تحويل الحالة إلى `WAITING` وإظهار `busyMessageAr` مع حفظ البلاغ في `sos_waitlist`. | `NOT EXECUTED` |
| 4 | تسجيل دخول فني موثّق (KYC) واستلام البلاغ | ظهور إشعار FCM وعدم ظهور رقم هاتف العميل أو `OTP` (`••••`). | `NOT EXECUTED` |
| 5 | محاولة قبول نفس البلاغ من فنيين متزامنين | ينجح الأول فقط ويُرفض الثاني بحماية المنع المزدوج. | `NOT EXECUTED` |
| 6 | محادثة مشتركة مع إرسال رقم هاتف مصري (`010...`) | حفظ الرسالة في `sos_tickets/{id}/messages` وحجب الرقم تلقائياً ووسمها `flaggedFraud = true`. | `NOT EXECUTED` |
| 7 | مسح استيكر السيارة الدائم أو إدخال OTP خاطئ ثم صحيح | رفض `••••` أو الرقم الخاطئ، وقبول الكود الصحيح عبر الخادم وتحديث الحالة إلى `ARRIVED`. | `NOT EXECUTED` |
| 8 | طلب قطعة غيار من `SparePartsLookupScreen` مرتبطة بالتذكرة | خصم المخزون ذرياً وإنشاء `merchants/{uid}/orders` بحقل `relatedTicketId` وظهوره فوراً في شاشة التاجر. | `NOT EXECUTED` |
| 9 | إغلاق الفني للبلاغ وإصدار الفاتورة | تحول التذكرة إلى `COMPLETED` وإنشاء `invoices/{id}` server-only وظهورها للعميل في `CompletedWarrantyCard` و`ProfileScreen`. | `NOT EXECUTED` |
| 10 | مراجعة البلاغ وسجلات التدقيق من لوحة الإدارة | ظهور البلاغ والفاتورة وسجلات `audit_logs` بدقة مع منع الوصول لأي حساب غير مخوّل. | `NOT EXECUTED` |

---

## 7. التدقيق الأمني

| المحور الأمني | التقييم الفعلي | الحالة |
| --- | --- | --- |
| **Authentication** | Google Sign-In عبر Jetpack `CredentialManager` فقط؛ لا يوجد `signInAnonymously()` أو `signInWithEmailAndPassword()`. | `IMPLEMENTED & VERIFIED` |
| **RBAC / الصلاحيات** | تعتمد على Custom Claims الموثّقة على الخادم (`role`, `admin`)؛ تم التحقق في `firestore.test.js` (حظر رفع الصلاحيات/KYC/المحفظة ذاتياً). | `IMPLEMENTED & VERIFIED` |
| **OTP وعزل الأسرار** | يُحظر تخزين `arrivalOtp` على المستند الرئيسي لـ `sos_tickets`؛ معزول في `secrets/arrival` للمالك فقط، وتم إصلاح منع إرسال `••••` من `TechnicianProScreen`. | `IMPLEMENTED & VERIFIED` |
| **Firestore Rules** | مغطاة بـ 20 اختبار محاكي ناجح بدون أخطاء؛ لم تُنشَر على السحابة بعد. | `IMPLEMENTED & VERIFIED` |
| **Cloud Functions** | 20/20 اختبار وحدة ناجح؛ `growthHub.js`/`growthEngine.js` غير مُصدَّرة في `index.js` ولا يجب تفعيلها قبل مراجعتها واختبارها. | `PARTIALLY IMPLEMENTED` |
| **FCM** | إشعارات الدفع مهيأة في التطبيق والخادم لكن اختبار الوصول الفعلي على أجهزة حقيقية لم يُنفّذ. | `NOT EXECUTED` |
| **المدفوعات الإلكترونية (Paymob / Fawry / InstaPay)** | **غير مدمجة فعلياً**؛ شحن/سحب المحفظة في الوضع المحلي معاينة فقط ومقيّد على الخادم. لا يُدّعى اكتمال المدفوعات. | `BLOCKED BY EXTERNAL REQUIREMENT` |
| **Webhooks / VoIP / WebRTC** | **غير مدمجة فعلياً** (لا توجد مفاتيح مزود اتصالات/دفع). | `BLOCKED BY EXTERNAL REQUIREMENT` |

---

## 8. متطلبات الانتقال إلى Staging وProduction

1. حسم تعارض مشروع Firebase (`gen-lang-client-0208522307` مقابل `com-nagda-egypt`) وإزالة الـ client القديم `com.aistudio.gatewaymetaverse.qrxkvn` من `google-services.json` عند التهيئة الرسمية.
2. إنشاء ملفات التكوين المفقودة: `.firebaserc`، `storage.rules`، `web-admin/firebase-config.js`، ومفتاح التوقيع `my-upload-key.jks` (مع حفظ المفاتيح في بيئة الأسرار/Secret Manager وعدم رفعها للكود).
3. تحديث `.github/workflows/ci.yml` لتشغيل `functions/*.test.js` وفحص جميع ملفات `web-admin/modules/*.js` واختبارات Firestore Emulator و`./gradlew :app:testDebugUnitTest`.
4. ربط بوابة دفع مصرية رسمية (Paymob / Fawry) ومزود Webhook موقّع، وربط خدمة مكالمات مقنّعة (VoIP/WebRTC) إذا طُلبت تجارياً.
5. تنفيذ سيناريو Staging E2E (الخطوات 1–10) على أجهزة Android فعلية مع حسابات Google حقيقية بعد نشر القواعد والفهارس والدوال على بيئة Staging منفصلة.

---

## 9. القرار النهائي للجاهزية التجارية

| المرحلة | القرار | المبرّر |
| --- | --- | --- |
| **Staging Readiness** | `READY FOR STAGING` *(بشروط)* | الكود موحّد، البناء الأخضر (`compile_applet`)، 21/21 اختبار Android/Robolectric، 20/20 اختبار Backend، و20/20 اختبار Firestore Emulator كلها ناجحة. يلزم فقط توفير `.firebaserc` و`web-admin/firebase-config.js` وحسم مشروع Firebase المستهدف قبل النشر على Staging. |
| **Production / Commercial Launch** | `BLOCKED BY EXTERNAL REQUIREMENT` *(غير مصنف كـ `READY FOR PRODUCTION`)* | لا يمكن اعتماده للإطلاق التجاري قبل: (1) تنفيذ E2E على أجهزة فعلية وFCM، (2) ربط بوابة دفع حقيقية وWebhooks، (3) حسم مشروع Firebase ومراجعة `storage.rules`، (4) إضافة مفتاح التوقيع الرسمي للإصدار (`my-upload-key.jks`). |
