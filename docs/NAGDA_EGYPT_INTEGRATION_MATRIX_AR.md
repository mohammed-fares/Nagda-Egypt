# مصفوفة التكامل والترابط الشاملة — منظومة نجدة مصر
## Nagda Egypt — End-to-End Integration Matrix

**تاريخ الإعداد:** 2026-12-27  
**المعرّف:** `com.aistudio.nagdaegypt.kqrzm`  
**المشروع النشط في `app/google-services.json`:** `gen-lang-client-0208522307`  
**قاعدة Firestore المسماة:** `ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc`  
**نطاق الوثيقة:** توثيق تدقيق قراءة فقط مبني مباشرة على ملفات المشروع الفعلية دون أي تعديل على الشيفرة أو القواعد.

---

## 1. ملخص تنفيذي لحالة التكامل

تمتلك منظومة نجدة مصر بنية خادمية موحدة (`firestore.rules` + 35 دالة مصدّرة في `functions/index.js`) وتطبيق Android واحد يبدّل بين 4 أوضاع (`AppEdition`: `CUSTOMER`, `TECHNICIAN`, `MERCHANT`, `ADMIN`) ولوحة إدارة ويب (`web-admin/`) وموقع تعريفي (`web-site/`).

**أبرز نتيجة تدقيق مستقلة:** رغم اكتمال طبقة الخادم (`Cloud Functions` + `Firestore Rules`) ودوال `NagdaRepository.kt` / `NagdaFunctionsClient.kt` على مستوى الشيفرة والاختبارات المحلية، فإن **الربط الفعلي داخل بعض شاشات Compose لا يزال منفصلًا جزئيًا**:
1. **انقسام مصدر بيانات SOS والمحادثات في `MainActivity.kt`:** `NagdaViewModel.kt:303` ينشئ البلاغات في `sos_tickets` الموحدة عبر الدالة الخادمية، لكن `MainActivity.kt:426,592,607,630,646` لا تزال تمرّر `sosState` (`users/{uid}/sosRequests`) ومحادثات `users/{uid}/chatMessages` إلى شاشات العميل والفني ولوحة التحكم بدلًا من `unifiedSosTicketsState` ومجموعة `sos_tickets/{id}/messages`.
2. **انفصال شاشة التاجر `MerchantPosScreen.kt`:** `MainActivity.kt:623-628` لا تمرّر أي `ViewModel` أو `Repository` للشاشة، وتستخدم قائمة طلبات قطع غيار محلية ثابتة (`req_101`, `req_102`, `req_103`) داخل `remember { mutableStateListOf(...) }` وتخزينًا محليًا (`AiCatalogStore` / `ExtendedProfileStore`) رغم وجود دالة `createMerchantOrderAtomic` وقواعد `merchants/{id}/*` خادميًا.
3. **غياب تهيئة الويب والخدمات الخارجية:** `web-admin/firebase-config.js` غير موجود (المتوفر فقط `firebase-config.example.js`)، ولا يوجد `.firebaserc` أو `storage.rules` أو قسم `hosting` في `firebase.json`، ومفاتيح بوابات الدفع وOAuth وSMS OTP وخادم WebRTC غير مضبوطة.

---

## 2. مصفوفة التكامل الشاملة (المكونات × الأنظمة)

| المكوّن | Backend / Cloud Functions | Firestore (قاعدة موحدة) | المصادقة (Auth / RBAC) | الإشعارات (FCM) | الذكاء الاصطناعي (AI) | المدفوعات (Paymob/Stripe) | المكالمات (VoIP/WebRTC) | التواصل الاجتماعي / التسويق |
|---|---|---|---|---|---|---|---|---|
| **وضع العميل (`CUSTOMER`)** | **مرتبط جزئيًا** — `createSosTicket`, `transitionSosTicket`, `sendTicketMessage`, `reservePhoneIdentity` جاهزة ومستدعاة من `NagdaViewModel.kt`، لكن `SparePartsLookupDialog` لا يستدعي `createMerchantOrderAtomic`. | **انقسام مصدر البيانات** — يكتب في `sos_tickets` عبر الدوال، لكن الشاشات ما زالت تقرأ من `users/{uid}/sosRequests` و`users/{uid}/chatMessages`. | **منفذ** — Google Sign-In عبر `CredentialManager`؛ `AuthOtpScreen.kt:829` يوضّح أن SMS/WhatsApp OTP في وضع معاينة محلي؛ لا يوجد `signInAnonymously` أو `signInWithEmailAndPassword`. | **منفذ وغير مختبر ميدانيًا** — تسجيل رمز الجهاز عبر `registerDeviceToken`، ولم يُختبر التسليم على أجهزة حقيقية. | **حقيقي** — `AiService.kt` يستخدم Firebase AI Logic (`gemini-4-hydrogen` مع fallback إلى `gemini-3.5-flash-lite`). | **يحتاج إعدادًا خارجيًا** — `createPaymentIntent` تعيد `PAYMENT_PROVIDER_NOT_CONFIGURED` عند غياب `PAYMENT_PROVIDER_API_KEY`. | **غير منفذ خادميًا** — `PublicCarContactScreen.kt:735` يصرّح بالحاجة إلى خادم إشارات WebRTC نشط. | **غير مباشر** — لا توجد مشاركة API مباشرة من وضع العميل. |
| **وضع الفني (`TECHNICIAN`)** | **منفذ جزئيًا** — `getAvailableSosTickets`, `updateTechnicianAvailability`, `verifyArrivalAndReleaseDeposit`, `issueInvoice`, `submitKycSubmission` موجودة خادميًا وضمن المستودع، لكن الربط داخل `MainActivity.kt` ما زال يمرّر `sosState` القديم. | **انقسام مصدر البيانات** — قواعد `sos_tickets` و`secrets/arrival` و`messages` جاهزة ومختبرة بالمحاكي، لكن الواجهة لم تُرحَّل بالكامل إلى `unifiedSosTicketsState`. | **منفذ** — يخضع لقفل RBAC والتحقق من `kycStatus` عبر `firestore.rules` و`reservePhoneIdentity`. | **منفذ وغير مختبر ميدانيًا** — يعتمد على `registerDeviceToken` ونشر الدوال. | **مساعد تشخيص فقط** — عبر `AiService.kt` المشترك وOBD-II Bluetooth SPP حقيقي (`ObdBluetoothHelper.kt`). | **منفذ خادميًا فقط** — `issueInvoice` و`requestWalletWithdrawal` خادميّتان، دون بوابة تحويل حقيقية. | **غير منفذ خادميًا** — واجهة عرض/تنبيه فقط دون signaling. | **غير مرتبط** — لا يوجد وصول للتسويق من وضع الفني. |
| **وضع التاجر (`MERCHANT`)** | **غير مربوط بالواجهة** — `createMerchantOrderAtomic` و`inventory_ledger` جاهزتان في `platformControl.js`، لكن `MerchantPosScreen.kt` لا تستدعيهما. | **غير مربوط بالواجهة** — قواعد `merchants/{id}/products` و`orders` موجودة ومختبرة بالمحاكي، بينما الشاشة تقرأ/تكتب محليًا (`AiCatalogStore`, `ExtendedProfileStore`, `req_101..103`). | **منفذ خادميًا** — دور `MERCHANT` معرّف في RBAC، لكن الواجهة لا تفرض تدفق مصادقة/طلب حي مع الخادم. | **غير مختبر** — يعتمد على `registerDeviceToken` وعدم ربط إنشاء الطلب بالواجهة. | **محلي/مشترك** — `AiCatalogStore` محلي للكتالوج. | **غير مربوط بالواجهة** — لا يوجد دفع إلكتروني فعلي لطلبات التاجر. | **غير منفذ** — لا يوجد خادم WebRTC. | **غير مرتبط** — غير متصل بمسودات التسويق. |
| **لوحة الإدارة (`web-admin/` + `ControlPanelScreen.kt`)** | **منفذ وجاهز للربط (`web-admin`) / جزئي (`ControlPanelScreen`)** — `web-admin` (16 قسمًا) تستهدف 35 دالة مصدّرة عبر `firebaseBridge.js` (Web SDK v12.1.0). `growthHub.js` و`growthEngine.js` (14 دالة إضافية) **غير مصدّرة وغير مربوطة**. | **يحتاج إعدادًا خارجيًا (`web-admin`)** — `web-admin/firebase-config.js` مفقود (يُعرض `CONFIGURATION REQUIRED` و`—` دون بيانات وهمية). `ControlPanelScreen.kt` ما زالت تتلقى `sosState` القديم. | **منفذ** — 16 دور RBAC (`CONTENT_MANAGER` ضمنها)، كتابة حساسة خادمية فقط. | **مراقبة وإدارة فقط** — عبر `sendDeviceCommand` بقائمة أوامر آمنة (4 أوامر)؛ إشعارات المحاكاة معزولة (`fcmSentToRealUsers: 0`). | **قواعد حتمية وليس LLM** — الوكلاء الثمانية في `commandEngine.js` يعملون بقواعد توجيه كلمات مفتاحية وآلة حالات، وليست نماذج AI مستقلة. | **مراقبة وإعداد فقط** — لا توجد تسوية بوابة دفع حقيقية. | **واجهة عرض فقط** — `ControlPanelScreen.kt:1108` تعرض حوار `"غرفة عمليات نجدة مصر (WebRTC)"` بدون خادم إشارات. | **يحتاج إعدادًا خارجيًا** — `checkSocialOAuthReadiness` و`dispatchMarketingCampaign` تعيدان `CONFIGURATION_REQUIRED` عند غياب OAuth Tokens. |
| **الموقع الرسمي (`web-site/`)** | **ربط HTTP واحد فقط** — نموذج التواصل يستهدف `submitContactInquiry` عبر `window.NAGDA_CONTACT_ENDPOINT`. | **لا يتصل مباشرة** — لا يستخدم Firebase Web SDK؛ الإدخال عبر Endpoint فقط. | **لا يوجد** — لا يحتوي تسجيل دخول أو حسابات أو تتبع بلاغ SOS. | **لا يوجد** — موقع تعريفي ثابت. | **لا يوجد** — لا يحتوي محرك بحث ذكي أو مساعد AI. | **لا يوجد** — لا يدعم الدفع أو الاشتراكات. | **لا يوجد** — لا يدعم مكالمات. | **غير مكتمل تقنيًا** — يفتقر إلى `robots.txt`, `sitemap.xml`, JSON-LD, `canonical`, `hreflang`, مقالات ومدونة CMS. |

---

## 3. تدفق دورة حياة الاستغاثة (Customer → Technician SOS)

### أ. التدفق الخادمي الموحد (منفذ ومختبر بالوحدات/المحاكي)
1. **حجز رقم الهاتف ومنع تعارض الأدوار:** يستدعي التطبيق `reservePhoneIdentity` → تطبيع E.164 المصري → معاملة ذرية في `phone_identities/{e164}`.
2. **إنشاء البلاغ الموحد:** يستدعي `NagdaViewModel.kt:303` دالة `createSosTicket` → تحقق من قفل `active_sos_locks/{uid}` (طلب نشط واحد لكل عميل) → حساب لقطة سعر مقفلة `pricingSnapshot` من `system_settings/pricing_config` → كتابة الوثيقة في `sos_tickets/{ticketId}` بدون `arrivalOtp` → حفظ رمز الوصول منفصلًا في `sos_tickets/{ticketId}/secrets/arrival`.
3. **التوجيه أو قائمة الانتظار:** عند غياب فني موثّق بتوافر حديث (`isTechnicianFreshlyAvailable`) ينتقل البلاغ لحالة `WAITING` مع قيد في `sos_waitlist/{ticketId}` ورسالة الانتظار AR/EN من `system_settings/dispatch_config`.
4. **إخفاء البيانات الحساسة قبل الإسناد:** `getAvailableSosTickets` تُخفي هاتف العميل والإحداثيات الدقيقة عن الفنيين غير المسندين.
5. **الإسناد والوصول:** يستدعي الفني `transitionSosTicket` (معامل ذري يمنع تعيين فني ثانٍ) → يواصل المحادثة عبر `sendTicketMessage` مع فلترة أرقام الهواتف والروابط داخل `sos_tickets/{ticketId}/messages`.
6. **التحقق وإغلاق البلاغ:** عند الوصول يُستدعى `verifyArrivalAndReleaseDeposit` (مقارنة OTP معزول في `secrets/arrival`) → تحديث الحالة إلى نهائية (`COMPLETED`, `REJECTED`, `CANCELLED`, `EXPIRED`) → تحرير `active_sos_locks/{uid}` → إتاحة `issueInvoice`.

### ب. مخطط تسلسل التدفق الفعلي والفجوات الحالية

```mermaid
sequenceDiagram
    participant C as تطبيق العميل (Android)
    participant M as MainActivity.kt (انقسام حالي)
    participant CF as Cloud Functions (35 دالة)
    participant DB as Firestore (ai-studio-android-...)
    participant T as تطبيق الفني (Android)
    participant O as لوحة الإدارة (web-admin)

    C->>CF: createSosTicket(location, category)
    CF->>DB: Transaction: active_sos_locks/{uid} + pricingSnapshot
    CF->>DB: Write sos_tickets/{id} (بدون OTP)
    CF->>DB: Write sos_tickets/{id}/secrets/arrival (OTP معزول)
    Note over M,DB: فجوة حالية: MainActivity تمرّر sosState (users/{uid}/sosRequests) بدلاً من unifiedSosTicketsState
    T->>CF: updateTechnicianAvailability(heartbeat)
    T->>CF: getAvailableSosTickets() (بيانات مموّهة قبل الإسناد)
    T->>CF: transitionSosTicket(ASSIGNED)
    CF->>DB: منع إسناد فني ثانٍ + تسجيل correlationId
    C->>CF: sendTicketMessage() -> فلترة الهاتف/الروابط
    CF->>DB: sos_tickets/{id}/messages
    Note over C,T: فجوة حالية: الشاشات القديمة ما زالت تقرأ users/{uid}/chatMessages
    T->>CF: verifyArrivalAndReleaseDeposit(arrivalOtp)
    CF->>DB: التحقق من secrets/arrival + تحرير active_sos_locks/{uid}
    O-->>CF: getCommandCenterMetrics / getPlatformHealthSummary
    Note over O: فجوة حالية: web-admin/firebase-config.js مفقود
```

---

## 4. تدفق طلب التاجر وقطع الغيار (Merchant Order Flow)

### أ. التدفق الخادمي الموحد (جاهز في `platformControl.js` و`firestore.rules`)
1. التحقق من وجود المنتج وكميته في `merchants/{merchantId}/products/{productId}`.
2. استدعاء `createMerchantOrderAtomic` مع `idempotencyKey` و`relatedTicketId` (اختياري لربطه ببلاغ SOS).
3. داخل Transaction: التحقق من `stockQty > 0` وكفاية الكمية → رفض الكمية الصفرية/السالبة/الزائدة → خصم المخزون ذريًا → إنشاء الطلب في `merchants/{merchantId}/orders/{orderId}` → كتابة قيد غير قابل للتعديل في `inventory_ledger/{ledgerId}`.
4. منع العميل أو التاجر من تعديل `inventory_ledger` أو إعادة الخصم بنفس `idempotencyKey`.

### ب. فجوات التكامل الحالية في تدفق التاجر
- **واجهة التاجر غير مربوطة:** `MerchantPosScreen.kt` تعمل بدون `ViewModel` أو `Repository`، وتعتمد على `req_101`, `req_102`, `req_103` محليًا.
- **حوار البحث عن القطع عند العميل:** `SparePartsLookupDialog` لا يستدعي `createMerchantOrderAtomic`.
- **نتيجة التقييم:** تدفق التاجر **مكتمل على مستوى الخادم والقواعد والاختبارات المحلية، لكنه غير متصل فعليًا بالواجهة (End-to-End Disconnected)**.

---

## 5. قائمة الروابط المقطوعة أو غير المربوطة (Confirmed Broken / Unwired Links)

| # | الرابط المقطوع / غير المربوط | الموقع الدقيق | الأثر | الأولوية |
|---|---|---|---|---|
| 1 | قراءة `sosState` (`users/{uid}/sosRequests`) بدلًا من `unifiedSosTicketsState` | `MainActivity.kt:426,592,607,630,646` | قد لا يرى العميل/الفني/غرفة العمليات التحديثات الموحدة من `sos_tickets` | **عالية (High)** |
| 2 | قراءة محادثات `users/{uid}/chatMessages` بدلًا من `sos_tickets/{id}/messages` | الشاشات القديمة في `MainActivity.kt` | انفصال رسائل البلاغ الموحدة والمفلترة عن واجهة الدردشة | **عالية (High)** |
| 3 | عدم تمرير `ViewModel` / `Repository` إلى `MerchantPosScreen.kt` | `MainActivity.kt:623-628` | طلبات تجريبية محلية ثابتة (`req_101..103`) بدلًا من بيانات حية | **عالية (High)** |
| 4 | `SparePartsLookupDialog` لا تستدعي `createMerchantOrderAtomic` | شاشات العميل / التاجر | لا يُسجَّل طلب شراء ذري أو قيد `inventory_ledger` من واجهة العميل | **عالية (High)** |
| 5 | عدم تصدير `functions/growthHub.js` (662 سطرًا) و`functions/growthEngine.js` (676 سطرًا) | `functions/index.js` | 14 دالة نمو وتسويق مكتوبة لكنها غير مصدّرة وغير مربوطة باللوحة أو القواعد | **متوسطة (Medium)** |
| 6 | غياب `web-admin/firebase-config.js` | مجلد `web-admin/` | لوحة الإدارة تعرض `CONFIGURATION REQUIRED` ولا تتصل بقاعدة البيانات | **عالية (High)** |
| 7 | غياب `window.NAGDA_CONTACT_ENDPOINT` / `hosting` | `web-site/` و`firebase.json` | نموذج الموقع الرسمي لا يستطيع الإرسال في الإنتاج قبل الإعداد والاستضافة | **متوسطة (Medium)** |
| 8 | SMS/WhatsApp OTP في وضع معاينة محلي | `AuthOtpScreen.kt:829` | التحقق بالرسائل النصية غير مربوط بمزود حقيقي | **عالية (High)** |
| 9 | غياب خادم إشارات WebRTC / VoIP | `PublicCarContactScreen.kt:735`, `ControlPanelScreen.kt:1108` | زر/حوار المكالمة لا يجري اتصالًا صوتيًا فعليًا بين جهازين | **متوسطة (Medium)** |
| 10 | غياب `PAYMENT_PROVIDER_API_KEY` ومفاتيح OAuth لمنصات التواصل | `functions/sosWorkflow.js`, `commandCenter.js` | الدفع الإلكتروني ونشر الحملات الإعلانية يعيدان `CONFIGURATION_REQUIRED` | **عالية (High)** |
| 11 | غياب اختبار FCM حقيقي على أجهزة Android فعلية | خارج بيئة الحاوية | لم يُتحقق من وصول إشعارات الدفع في الخلفية أو المقدمة | **عالية (High)** |
| 12 | عدم إمكانية فحص فرع `feature/admin-dashboard-web` والمشروع React/Vite المنفصل | غياب مجلد `.git/` محليًا | لا يمكن الجزم بحالة التكامل أو التطابق بينه وبين `web-admin/` | **عالية (High)** |

---

## 6. خلاصة المواءمة المعمارية
التصميم المرجعي للخادم (`firestore.rules` + 35 دالة مصدّرة) سليم ومتماسك، والمطلوب قبل الانتقال إلى اختبار الأجهزة الفعلية (Staging E2E) هو **إغلاق فجوتي الربط في `MainActivity.kt` و`MerchantPosScreen.kt`** ثم استكمال إعدادات Firebase/Web/الأسرار الخارجية والمفاتيح الموثقة في تقرير الجاهزية التجارية وخارطة الطريق.
