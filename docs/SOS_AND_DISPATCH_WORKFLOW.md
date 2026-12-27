# SOS AND DISPATCH WORKFLOW — Nagda Egypt (نجدة مصر)

## 1. حالات التذكرة الموحدة (`firestore.rules` و `platformEngine.js`)
`NEW`, `SEARCHING`, `WAITING`, `ASSIGNED`, `ACCEPTED`, `ARRIVED`, `IN_PROGRESS`, `COMPLETED`, `REJECTED`, `CANCELLED`, `EXPIRED` (مع دعم خلفي لـ `EMERGENCY_TRIGGERED`, `SEARCHING_TECH`).

## 2. إنشاء الطلب ومنع التضارب
- تفرض `active_sos_locks/{uid}` قفلاً ذرياً يمنع وجود أكثر من بلاغ نشط لكل عميل في اللحظة نفسها.
- يُعزل رمز الوصول `arrivalOtp` داخل `sos_tickets/{ticketId}/secrets/arrival` ولا يظهر أبداً في المستند الرئيسي أو في إشعارات FCM أو في شاشة الفني.
- تستخدم تطبيقات Android `pendingSosIdempotencyKey` لمنع تكرار إنشاء الطلب عند انقطاع الشبكة وإعادة المحاولة (`NagdaIntegrationFlowTest.kt`).

## 3. التوزيع وقائمة الانتظار (`WAITING`)
- `isTechnicianFreshlyAvailable` يتحقق من: التوثيق (`verified`), عدم الإيقاف، وحداثة `heartbeatMaxStaleSec`.
- عند عدم توفر فني متاح، ينتقل الطلب إلى `WAITING` ويُسجّل في `sos_waitlist/{ticketId}` مع عرض الرسالة المعتمدة من `dispatch_config` (`busyMessageAr` / `busyMessageEn`).
- يُمنع التعيين المزدوج لفنيين اثنين عبر التحقق الذري في `transitionSosTicket` و `sosEngine.canAssignTechnicianToTicket`.

## 4. التحقق من الوصول والشات
- يتم تحرير العربون وإغلاق الخطوة المالية فقط عبر `verifyArrivalAndReleaseDeposit` بعد مطابقة OTP على الخادم.
- الشات الموحد (`sos_tickets/{ticketId}/messages`) محصور في: مالك التذكرة + الفني المعيّن الموثق + العمليات/الدعم، مع فلتر حجب أرقام الهواتف والروابط الخارجية لمنع الاحتيال.

## 5. الحالة الفعلية
- المنطق البرمجي وتكامل شاشات Android والاختبارات المحلية: `IMPLEMENTED & VERIFIED`.
- اختبار GPS/FCM/انتقال الحالة بين أجهزة حقيقية مستقلة: `REQUIRES REAL DEVICE TEST`.
