# OPERATIONS COMMAND CENTER — Nagda Egypt (نجدة مصر)

مركز العمليات والتصعيد الذكي منفّذ في `functions/simulationCenter.js` (`manageServiceEscalation`) ومربوط بقسم **"غرفة التصعيد وفجوات الطلب"** في `web-admin/modules/simulationCenterUi.js`.

## 1. أسباب التصعيد المعتمدة (11 سبباً)
`NO_TECHNICIAN_AVAILABLE`, `NO_ACCEPTANCE`, `DISPATCH_FAILURE`, `TECHNICIAN_UNRESPONSIVE`, `LOCATION_ISSUE`, `COMMUNICATION_ISSUE`, `PRODUCT_OUT_OF_STOCK`, `CUSTOMER_COMPLAINT`, `SERVICE_COMPLETION_FAILURE`, `PAYMENT_ISSUE`, `SOS_REQUIRES_HUMAN_FOLLOWUP`.

## 2. دورة حياة التصعيد (`ESCALATION_TRANSITIONS`)
`NEW` → `ASSIGNED` → `UNDER_REVIEW` → `CONTACT_ATTEMPTED` → `CUSTOMER_REACHED` → `ACTION_REQUIRED` → `RESOLVED` / `UNRESOLVED` → `CLOSED` (ممنوع إعادة فتح `CLOSED` مباشرة).

## 3. ضوابط الخصوصية والموقع الجغرافي
- لا يُعرض اسم العميل في بطاقة التصعيد إلا عند `allowDisplayName: true`.
- كل وصول تشغيلي لموقع العميل يُسجّل إلزامياً عبر إجراء `LOG_LOCATION_ACCESS` مع ذكر الغرض التشغيلي (`purpose` ≥ 5 أحرف) في `audit_logs`.
- في بيئة المحاكاة يُستخدم موقع اصطناعي فقط.

## 4. التواصل مع العملاء وسجل الموافقات
- القنوات المدعومة في السجل: `PHONE_CALL`, `WHATSAPP_BUSINESS`, `IN_APP_NOTIFICATION`, `EMAIL`, `SMS`.
- `validateContactLogInput` يمنع أي تواصل ترويجي (`PROMOTIONAL`) دون موافقة صريحة (`OPTED_IN`)، ويمنع مراسلة `OPTED_OUT` عبر `WHATSAPP_BUSINESS`.
- **تنبيه:** لا يوجد ربط حي بعد بـ WhatsApp Business Platform الرسمي أو نظام VoIP/SIP؛ تُسجّل المحاولات فقط (`BLOCKED BY EXTERNAL CONFIGURATION`).

## 5. الحالة
- دالة الخادم + قواعد Firestore + اختبارات الوحدة والأمان + واجهة Web Admin: `IMPLEMENTED & VERIFIED`.
- الربط الفعلي بـ Web Admin الحي: `BLOCKED BY EXTERNAL CONFIGURATION` (`web-admin/firebase-config.js`).
