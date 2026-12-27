# MASTER DATABASE SCHEMA — Nagda Egypt (نجدة مصر)

**قاعدة البيانات:** Cloud Firestore Named DB `ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc`  
**السياسة:** Global default-deny في `firestore.rules`. جميع الكتابات الحساسة عبر Cloud Functions فقط.

## 1. الهوية والمستخدمون
- `users/{userId}`: الملف الشخصي، الدور المفضل، التقييم، الرصيد (تُحظر ترقية الصلاحيات ذاتياً).
  - `devices/{deviceId}`: رموز FCM وبيانات الجهاز غير الحساسة.
  - `notifications/{notifId}`: صندوق إشعارات داخلي (إنشاء خادمي فقط).
  - `vehicles/{vehicleId}`: سيارات العميل.
  - `sosRequests/{requestId}` & `chatMessages/{messageId}`: توافق خلفي مع المسار القديم.
  - `walletTransactions/{txId}`: دفتر أستاذ مالي غير قابل للتعديل من العميل.
  - `marketingCampaigns/{campaignId}`: حملات الإدارة فقط.
- `phone_identities/{phoneKey}`: سجل فرادة رقم الهاتف بصيغة E.164 (كتابة خادمية فقط).
- `technician_profiles/{techUid}` & `kyc_submissions/{uid}`: التخصصات والتوافر وطلبات التوثيق.

## 2. الطلبات الموحدة والخدمات
- `sos_tickets/{ticketId}`: التذكرة الموحدة (يُمنع تخزين `arrivalOtp` بداخلها).
  - `secrets/arrival`: رمز OTP معزول للمالك والإدارة والعمليات فقط (ممنوع على الفنيين).
  - `events/{eventId}`: سجل أحداث التذكرة (كتابة خادمية).
  - `messages/{messageId}`: شات موحد محصور في المالك + الفني المعيّن الموثق + العمليات/الدعم.
- `active_sos_locks/{uid}`: قفل بلاغ نشط واحد لكل عميل.
- `sos_waitlist/{ticketId}`: قائمة الانتظار عند انشغال جميع الفنيين.

## 3. التجار والمخزون والمالية
- `merchants/{merchantId}`: بيانات المتجر.
  - `products/{productId}`, `orders/{orderId}`, `invoices/{invoiceId}`.
- `inventory_ledger/{ledgerId}`: دفتر حركات المخزون غير القابل للتعديل.
- `merchant_uploads/{uploadId}`: ملفات الكتالوج المرفوعة للتحليل.
- `payments/{paymentId}` & `invoices/{invoiceId}`: كتابة خادمية فقط.

## 4. مركز القيادة والنظام
- `org_departments`, `org_staff`, `ai_agents`, `command_orders`, `workflow_tasks`, `approval_requests`, `device_commands`, `app_remote_config/global`, `social_integrations`, `content_items`, `legal_risk_cases`.
- `system_settings/{global_config|dispatch_config|pricing_config|brand_config}` & `config_versions/{versionId}`.
- `audit_logs/{logId}` & `contact_inquiries/{inquiryId}`.

## 5. المجموعات الجديدة المضافة لتغطية Blueprint (كتابة خادمية فقط)
| المجموعة | الغرض | قراءة مسموحة | الكتابة |
|---|---|---|---|
| `virtual_users/{id}` | الشخصيات الافتراضية (`isSimulation: true`) | Admin/Ops/Auditor | خادم فقط |
| `virtual_user_sessions/{id}` | جلسات تشغيل الشخصيات | Admin/Ops/Auditor | خادم فقط |
| `simulation_scenarios/{id}` | تعريفات السيناريوهات (16 نوعاً) | Admin/Ops/Auditor | خادم فقط |
| `simulation_schedules/{id}` | جداول التشغيل الدورية/المؤجلة | Admin/Ops/Auditor | خادم فقط |
| `simulation_events/{id}` | أحداث المحاكاة المنفذة | Admin/Ops/Auditor | خادم فقط |
| `simulation_audit_logs/{id}` | تدقيق عمليات المحاكاة | Admin/Ops/Auditor | خادم فقط |
| `merchant_demo_orders/{id}` | طلبات تجار تدريبية (`DEMO`) | Admin/Ops/Auditor | خادم فقط |
| `technician_demo_jobs/{id}` | مهام فنيين تدريبية (`DEMO`) | Admin/Ops/Auditor | خادم فقط |
| `customer_demo_requests/{id}` | طلبات عملاء تدريبية (`DEMO`) | Admin/Ops/Auditor | خادم فقط |
| `service_escalations/{id}` | بطاقات التصعيد في غرفة العمليات | Admin/Ops/Support/Auditor | خادم فقط |
| `operations_assignments/{id}` | إسناد البلاغات للموظفين | Admin/Ops/Support/Auditor | خادم فقط |
| `operations_contact_logs/{id}` | سجل محاولات التواصل بموافقة | Admin/Ops/Support/Auditor | خادم فقط |
| `operations_notes/{id}` | ملاحظات غرفة العمليات | Admin/Ops/Support/Auditor | خادم فقط |
| `demand_gaps/{id}` | فجوات الطلب (منتج/فني غير متاح) | Admin/Ops/Finance/Auditor | خادم فقط |
| `sandbox_accounts`, `sandbox_events` | مجموعات المحاكاة السابقة (محتفظ بها) | Admin/Ops/Auditor | خادم فقط |

## 6. الفهارس المركبة (`firestore.indexes.json`)
أُضيفت 6 فهارس جديدة لـ `virtual_users`, `simulation_events`, `service_escalations`, `operations_contact_logs`, و `demand_gaps`.
