# توثيق تجربة وتطبيق الفني — نجدة مصر
# Nagda Egypt — Technician Experience Documentation

> **ملاحظة معمارية:** يعمل وضع الفني كأحد الأوضاع الأربعة داخل تطبيق Android الموحد (`AppEdition.TECHNICIAN`).

## 1. الملفات الرئيسية
- `app/src/main/java/com/example/ui/screens/TechnicianProScreen.kt` (1,162 سطرًا)
- `app/src/main/java/com/example/ui/components/AcceptedSosManagementScreen.kt` (726 سطرًا)
- `app/src/main/java/com/example/ui/components/QrScannerScreen.kt` (409 أسطر — `CameraX` + `zxing`)
- `app/src/main/java/com/example/ui/components/SparePartsLookupDialog.kt` (713 سطرًا)
- `app/src/main/java/com/example/ui/NagdaViewModel.kt` + `NagdaRepository.kt` + `NagdaFunctionsClient.kt`
- `functions/sosWorkflow.js` + `functions/sosEngine.js` + `functions/platformControl.js`

## 2. مصفوفة الوظائف الفعلية وحالة الربط

| الوظيفة | التنفيذ في الكود | طبقة الخادم / القواعد | الحالة الفعلية |
|---|---|---|---|
| بيانات الملف المهني والتخصصات | `TechnicianProScreen.kt`, `ExtendedProfileStore.kt` | `technician_profiles/{techUid}` | **مكتمل بالقواعد والخادم / يحتاج ربطًا كاملاً بالشاشة** |
| رفع مستندات الهوية KYC | `TechnicianProScreen.kt`, `submitKycSubmission` | `kyc_submissions/{uid}` (يجبر الحالة على `UNDER_REVIEW` ويمنع الاعتماد الذاتي) | **مكتمل ومختبر بالقواعد** (`firestore.test.js`) |
| اعتماد الفني | `reviewKycDocument` (من لوحة الإدارة) | محصور بـ `REVIEWER` / `AUDITOR` / `ADMIN` | **مكتمل ومختبر** |
| حالة التوفر (Heartbeat) | `NagdaFunctionsClient.updateTechnicianAvailability` | `platformControl.js` + `isTechnicianFreshlyAvailable` | **مكتمل ومختبر بالوحدة** (غير مُختبر ميدانيًا) |
| عرض الطلبات المتاحة مع حجب الهاتف والـ GPS الدقيق | `getAvailableSosTickets` (`redactTicketForTechnician`) | يعيد قائمة مخفية البيانات قبل التعيين | **مكتمل ومختبر بالوحدة** (`sosWorkflow.test.js`) |
| منع إسناد الطلب نفسه لأكثر من فني | `transitionSosTicket` Transaction + `canAssignTechnicianToTicket` | `functions/index.js`, `sosEngine.js` | **مكتمل ومختبر بالوحدة** |
| قبول الطلب وإدارته في الشاشة | `MainActivity.kt:605-622` → `acceptSosRequestAsTechnician` | **يستخدم `sosState` (`users/{uid}/sosRequests`) وليس `unifiedSosTicketsState`!** | **فجوة تكامل مؤكدة (تحتاج ترحيل الواجهة)** |
| الوصول إلى العميل والخريطة | `LocationHelper.openInGoogleMaps(...)` (`TechnicianProScreen.kt:279,301,760`) | فتح تطبيق Google Maps الخارجي | **منفذ بالكود** |
| المحادثة المحمية مع العميل | `sendTicketMessage` (`sos_tickets/{id}/messages`) | مقصورة على المالك + الفني المعين الموثّق + العمليات | **مكتمل بالقواعد والخادم / الشاشة القديمة تستخدم `chatMessages`** |
| تأكيد الوصول بمسح QR | `QrScannerScreen.kt` + `verifyArrivalQr` | CameraX + ZXing | **منفذ بالكود** |
| تأكيد الوصول عبر OTP وإفراج العربون | `verifyArrivalAndReleaseDeposit` (`NagdaFunctionsClient.kt`) | يتحقق من `secrets/arrival` داخل Transaction مع قراءة قبل الكتابة | **مكتمل خادميًا** (يجب توحيده في `TechnicianProScreen`) |
| طلب قطع غيار من التجار | `SparePartsLookupDialog.kt` | **غير مربوط بـ `createMerchantOrderAtomic` بعد** | **مكتمل جزئيًا (واجهة + دالة منفصلتان)** |
| باقات الاشتراك (`SILVER` 350 / `GOLD` 650 ج.م) | `Models.kt:86-90`, `selectSubscriptionTier` | بدون تحصيل بوابة دفع حية | **قواعد/واجهة فقط** |
| المحفظة والسحب المالي | `requestWalletWithdrawal` (`idempotencyKey`) | `walletTransactions` (قفل الكتابة على العميل؛ يسجّل `PENDING_PAYOUT_PROVIDER`) | **مؤمَّن خادميًا / يحتاج بوابة صرف Paymob/InstaPay** |
| إصدار الفاتورة | `NagdaFunctionsClient.issueInvoice` | `invoices/{invoiceId}` (خادمي فقط) | **مكتمل خادميًا** |

## 3. ضوابط الأمان الخاصة بالفني
- لا يمكن للفني قراءة `sos_tickets/{ticketId}/secrets/arrival` (مختبر في `firestore.test.js`).
- لا يمكن للفني تعديل `kycStatus` أو `walletBalanceEgp` أو `role` من التطبيق (مختبر في `firestore.test.js`).
- لا يمكن لفني غير معين قراءة أو الكتابة في `sos_tickets/{ticketId}/messages`.
- لا يرى الفني رقم هاتف العميل أو إحداثياته الدقيقة قبل الإسناد (`redactTicketForTechnician` مختبر في `sosWorkflow.test.js`).
