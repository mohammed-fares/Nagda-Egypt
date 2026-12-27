# توثيق تجربة وتطبيق العميل — نجدة مصر
# Nagda Egypt — Customer Experience Documentation

> **ملاحظة معمارية:** يعمل وضع العميل كأحد الأوضاع الأربعة داخل تطبيق Android الموحد (`AppEdition.CUSTOMER`).

## 1. الملفات الرئيسية للعميل
- `app/src/main/java/com/example/ui/screens/CustomerSosScreen.kt` (1,643 سطرًا)
- `app/src/main/java/com/example/ui/screens/ProfileScreen.kt` (1,301 سطر)
- `app/src/main/java/com/example/ui/screens/GarageHubScreen.kt` (436 سطرًا)
- `app/src/main/java/com/example/ui/screens/ChatInboxScreen.kt` (507 أسطر)
- `app/src/main/java/com/example/ui/components/SmartDiagnosisScreen.kt` (612 سطرًا)
- `app/src/main/java/com/example/ui/components/SosDispatchCountdown.kt` (1,365 سطرًا)
- `app/src/main/java/com/example/ui/components/CarStickerComponents.kt` (422 سطرًا)
- `app/src/main/java/com/example/ui/components/PublicCarContactScreen.kt` (802 سطر)
- `app/src/main/java/com/example/ui/components/ObdAndSearchComponents.kt` (532 سطرًا)
- `app/src/main/java/com/example/ui/components/CairoMapBackdrop.kt` (367 سطرًا — **خريطة مرسومة بـ Compose Canvas وليست Google Maps SDK**)

## 2. مصفوفة الوظائف الفعلية وحالة الربط

| الوظيفة | الملفات / الدوال | قاعدة البيانات / الخادم | الحالة الفعلية |
|---|---|---|---|
| التسجيل والدخول عبر Google | `AuthHelper.kt`, `AuthOtpScreen.kt` | Firebase Auth + CredentialManager | **منفذ ويعمل بالكود** (يحتاج اختبار جهاز فعلي) |
| دخول Apple / Facebook | `AuthHelper.kt`, `AuthOtpScreen.kt` | Firebase Auth OAuth | **مجهّز بالكود** (يتطلب تفعيل المزودات في Firebase Console) |
| التحقق بالهاتف OTP (SMS/WhatsApp) | `AuthOtpScreen.kt` | لا يوجد مزود SMS/WhatsApp مربوط | **معاينة محلية فقط** |
| الملف الشخصي والسيارات (CRUD) | `ProfileScreen.kt`, `NagdaViewModel.kt`, `NagdaRepository.kt` | `users/{uid}`, `users/{uid}/vehicles` | **مكتمل ومربوط بـ Firestore** |
| تطبيع رقم الهاتف ومنع التكرار | `NagdaFunctionsClient.reservePhoneIdentity` | `phone_identities/{e164}` | **مكتمل خادميًا ومختبر** (غير مستدعى إجباريًا من كل نماذج الواجهة بعد) |
| استيكر السيارة الذكي QR (PNG/PDF) | `CarStickerComponents.kt`, `CarStickerExporter.kt`, `QrCodeUtils.kt` | محلي + توليد QR عبر `zxing` | **منفذ بالكود** (بخط Cairo Variable) |
| التواصل العام عبر مسح الاستيكر | `PublicCarContactScreen.kt`, `IncomingStickerCallModal.kt` | بدون خادم WebRTC/VoIP | **نموذج أولي UI للمكالمة الصوتية** (يُعلن بوضوح داخل الشاشة) |
| التشخيص الذكي للأعطال (AI) | `SmartDiagnosisScreen.kt`, `AiService.kt` | Firebase AI Logic (`gemini-4-hydrogen`) | **منفذ بالكود** (يتطلب App Check واتصال حي) |
| قراءة أعطال OBD2 عبر Bluetooth | `ObdBluetoothHelper.kt`, `ObdAndSearchComponents.kt` | Bluetooth SPP مباشر | **منفذ بالكود** (يتطلب قارئ OBD2 فعلي للاختبار) |
| إنشاء طلب الاستغاثة (SOS) | `CustomerSosScreen.kt` → `NagdaViewModel.createSosTicket()` | **دالة `createSosTicket` → `sos_tickets` + `secrets/arrival` + `active_sos_locks`** | **انظر الفجوة أدناه!** |
| عرض ومتابعة حالة الطلبات | `MainActivity.kt:426,592` | يمرّر **`sosState` (`users/{uid}/sosRequests`)** بدل `unifiedSosTicketsState` | **فجوة تكامل مؤكدة (مكتمل جزئيًا)** |
| اختيار فني/إلغاء البحث/تقييم | `NagdaViewModel.kt` (`assignMatchedTechnician`, `cancelSearchingRequest`, `rateTicket`) | `users/{uid}/sosRequests` | **يعمل على المسار القديم** |
| الخريطة والتوجيه الجغرافي | `CairoMapBackdrop.kt`, `LocationHelper.kt` | Canvas داخلي + `LocationManager` + فتح Google Maps خارجيًا | **منفذ بدون Google Maps SDK** |
| المحادثة المحمية من الاحتيال | `ChatComponents.kt`, `AntiFraudUtils.kt`, `sendTicketMessage` | المسار الموحد: `sos_tickets/{id}/messages`؛ الواجهة القديمة: `users/{uid}/chatMessages` | **مكتمل خادميًا / يحتاج توحيد العرض في الواجهة** |
| الإشعارات الفورية (FCM) | `NagdaMessagingService.kt` | `users/{uid}/devices/{deviceId}` | **منفذ بالكود** (يحتاج نشر Cloud Functions واختبار أجهزة) |
| الفواتير والدفع الإلكتروني | `NagdaFunctionsClient.issueInvoice`, `createPaymentIntent` | `payments`, `invoices` | **الدفع يعيد `PAYMENT_PROVIDER_NOT_CONFIGURED`** |

## 3. أهم فجوة تؤثر على العميل
في `NagdaViewModel.kt:303` يكتب زر إنشاء الاستغاثة إلى **`sos_tickets` الموحدة عبر Cloud Function** (`callCreateUnifiedSosTicket`)، بينما لا يزال `MainActivity.kt:426,592` يمرّر قائمة **`sosRequests` القديمة** (`users/{uid}/sosRequests`) إلى `CustomerSosScreen.kt` و`ChatInboxScreen.kt`. **نتيجة لذلك:** قد لا يرى العميل البلاغ الموحد الذي أنشأه لتوه في قائمة الشاشة إلا بعد ربط `CustomerSosScreen` مباشرةً بـ `unifiedSosTicketsState` و`observeUnifiedMessages()`.
