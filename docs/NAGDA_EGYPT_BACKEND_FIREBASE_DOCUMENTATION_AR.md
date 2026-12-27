# توثيق البنية الخلفية وقاعدة البيانات وFirebase — نجدة مصر
# Nagda Egypt — Backend & Firebase Documentation

## 1. إعدادات Firebase الفعلية (`firebase.json`, `app/google-services.json`, `firebase_applet_config.xml`)

| المعرّف | القيمة الفعلية (بدون كشف أسرار) | ملاحظة مهمة |
|---|---|---|
| `project_id` | `gen-lang-client-0208522307` | يتعارض مع `com-nagda-egypt` المذكور في التكليفات السابقة |
| Firestore Named DB | `ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc` | مسمّاة وليست `(default)` |
| `storage_bucket` | `gen-lang-client-0208522307.firebasestorage.app` | لا يوجد ملف `storage.rules` في جذر المستودع! |
| `.firebaserc` | **غير موجود** | يلزم لتثبيت بيئات `dev / staging / prod` |
| Emulator Port | `127.0.0.1:8085` (UI disabled) | مضبوط في `firebase.json` |
| Firebase Hosting | **غير مضبوط في `firebase.json`** | — |
| `.env.example` | يشير إلى أن Firebase AI Logic يستخدم App Check ولا يحتاج `GEMINI_API_KEY` | لا توجد مفاتيح مدمجة |

---

## 2. Cloud Functions المصدَّرة فعليًا (35 دالة) في `functions/index.js`

### أ) `functions/index.js` (8 دوال أساسية)
1. `assignUserRole` (`onCall`) — تعيين Custom Claims (`role`)
2. `reviewKycDocument` (`onCall`) — مراجعة واعتماد KYC (`REVIEWER`/`AUDITOR`/`ADMIN`)
3. `transitionSosTicket` (`onCall`) — انتقالات حالة `sos_tickets` مع قفل منع التعيين المزدوج وتحرير `active_sos_locks` عند الحالات النهائية
4. `verifyArrivalAndReleaseDeposit` (`onCall`) — تحقق OTP من `secrets/arrival` داخل Transaction (قراءة قبل كتابة) وصرف العربون
5. `requestWalletWithdrawal` (`onCall`) — تسجيل سحب بحالة `PENDING_PAYOUT_PROVIDER` مع `idempotencyKey`
6. `registerDeviceToken` (`onCall`) — تسجيل FCM token في `users/{uid}/devices/{deviceId}`
7. `submitContactInquiry` (`onRequest`, CORS) — استقبال نموذج تواصل الموقع الرسمي → `contact_inquiries`
8. `dispatchMarketingCampaign` (`onCall`) — توجيه عبر `marketingDispatcher.js` (يعيد `NOT_CONFIGURED` بدون مفاتيح)

### ب) `functions/commandCenter.js` (11 دالة)
9. `bootstrapCommandCenter` • 10. `submitExecutiveCommand` • 11. `transitionWorkflowTask` • 12. `decideApprovalRequest` • 13. `upsertOrgUnit` • 14. `sendDeviceCommand` • 15. `updateRemoteConfig` • 16. `createContentDraft` • 17. `createRiskCase` • 18. `getCommandCenterMetrics` • 19. `checkSocialOAuthReadiness`

### ج) `functions/sosWorkflow.js` (7 دوال)
20. `createSosTicket` • 21. `getAvailableSosTickets` • 22. `sendTicketMessage` • 23. `submitKycSubmission` • 24. `createPaymentIntent` (يعيد `PAYMENT_PROVIDER_NOT_CONFIGURED`) • 25. `issueInvoice` • 26. `generateOperationalReport`

### د) `functions/platformControl.js` (9 دوال)
27. `reservePhoneIdentity` • 28. `updateTechnicianAvailability` • 29. `createMerchantOrderAtomic` • 30. `updateDispatchConfig` • 31. `updatePricingConfig` • 32. `updateBrandConfig` • 33. `manageVirtualAccount` • 34. `runSimulationScenario` • 35. `getPlatformHealthSummary`

### هـ) ملفات مسودة غير مُصدَّرة (ليست نشطة في `index.js`)
- `functions/growthEngine.js` (676 سطرًا) + `functions/growthHub.js` (662 سطرًا، تضم **14 دالة** للتواصل الاجتماعي، CMS، Sitemap/Robots، SEO Audit، البحث الذكي، واهتمامات المستخدم) **غير مستوردة وغير مُصدَّرة** في `functions/index.js`، ولم تُضَف قواعدها لـ `firestore.rules` أو فهارسها لـ `firestore.indexes.json`.

---

## 3. مجموعات Firestore وقواعد الأمان (`firestore.rules` — 773 سطرًا)

| المجموعة | سياسة الأمان الفعلية |
|---|---|
| `users/{userId}` | قراءة/تحديث للمالك مع منع ترقية `role`/`kycStatus`/`walletBalanceEgp`؛ الحذف لـ `OWNER`/`SUPER_ADMIN` فقط |
| `users/{uid}/devices`, `notifications`, `vehicles` | محصورة بالمالك |
| `users/{uid}/sosRequests`, `chatMessages` | المسار القديم للتوافق أثناء الترحيل |
| `users/{uid}/walletTransactions` | قراءة للمالك/المالية/الإدارة؛ **الكتابة ممنوعة من العميل (Server-only)** |
| `users/{uid}/marketingCampaigns` | للإدارة فقط |
| `sos_tickets/{ticketId}` | **يمنع تضمين `arrivalOtp` في الوثيقة الرئيسية** |
| `sos_tickets/{id}/secrets/{secretId}` | **عزل كامل لرمز OTP عن الفنيين** (المالك والعمليات/الإدارة فقط) |
| `sos_tickets/{id}/events`, `messages` | المحادثة معزولة للمالك + الفني المعين الموثق + العمليات/الدعم ومنع انتحال `senderUid`/`senderRole` |
| `technician_profiles`, `kyc_submissions` | منع الاعتماد الذاتي؛ الإنشاء بحالة `UNDER_REVIEW` فقط |
| `payments`, `invoices` | **Server-only للكتابة**، قراءة محصورة بالمشاركين/المالية |
| `merchants/{id}/{products,orders,invoices}` | ملكية التاجر؛ الفواتير **Server-only** |
| `org_departments`, `org_staff`, `ai_agents`, `command_orders`, `workflow_tasks`, `approval_requests`, `legal_risk_cases`, `social_integrations`, `content_items` | قراءة حسب الدور (محظورة على العميل)؛ كتابة خادمية فقط |
| `device_commands` | يسمح للجهاز المستهدف فقط بتحديث `EXECUTED`/`FAILED` |
| `app_remote_config`, `system_settings` | قراءة للمسجلين، كتابة خادمية فقط |
| `config_versions`, `phone_identities`, `active_sos_locks`, `sos_waitlist`, `inventory_ledger`, `audit_logs`, `contact_inquiries` | **كتابة خادمية فقط (`allow write: if false;`)** |
| `sandbox_accounts`, `sandbox_events` | معزولة تمامًا عن `CUSTOMER`/`TECHNICIAN`/`MERCHANT` |
| `merchant_uploads` | رفع الملفات الخاصة بالتاجر |

- **الفهارس (`firestore.indexes.json`):** يحتوي على **23 فهرسًا مركبًا** تغطي `sos_tickets`, `merchant_uploads`, `command_orders`, `workflow_tasks`, `approval_requests`, `device_commands`, `legal_risk_cases`, `content_items`, `audit_logs`, `orders` (COLLECTION_GROUP), `contact_inquiries`, `kyc_submissions`, `payments`, `invoices`, `messages`, `sos_waitlist`, `inventory_ledger`, `sandbox_events`, `config_versions`.
- **مخطط ERD:** راجع `docs/diagrams/firestore_erd.mmd`.
