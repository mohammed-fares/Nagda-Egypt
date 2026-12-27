# DEPLOYMENT AND ROLLBACK PLAN — Nagda Egypt (نجدة مصر)

> **حالة النشر الحالية:** لم يُنفّذ أي نشر إلى Production في هذه الجلسة التزاماً بقواعد حماية المشروع. يتطلب الأمر `REQUIRES PRODUCTION APPROVAL`.

## 1. المتطلبات المسبقة قبل النشر (Blockers)
1. حسم `project_id` الرسمي (`gen-lang-client-0208522307` الموجود في `app/google-services.json` مقابل `com-nagda-egypt` المذكور في وثائق قديمة) وإنشاء `.firebaserc`.
2. إنشاء `storage.rules` واختبارها بالمحاكي قبل رفع أي مرفقات.
3. إعداد `web-admin/firebase-config.js` على بيئة الاستضافة (دون رفع مفاتيح سرية لمستودع عام).
4. ضبط متغيرات البيئة الرسمية لـ Cloud Functions (أسرار الدفع، OAuth التواصل الاجتماعي، WhatsApp Business إن لزم).
5. توفير مفتاح التوقيع الإنتاجي `my-upload-key.jks` لتطبيق Android (عدم إنشاء مفتاح بديل إذا كان هناك إصدار منشور سابقاً على Google Play).

## 2. خطوات النشر الآمنة (بعد الموافقة الصريحة)
1. Staging أولاً:
   - `firebase deploy --only firestore:rules,firestore:indexes --project <PROJECT_ID>`
   - `firebase deploy --only functions --project <PROJECT_ID>`
   - التحقق من `getPlatformHealthSummary` و `getSimulationDashboardSummary` وتنفيذ اختبار `STOP_ALL_VIRTUAL_USERS`.
2. نشر `web-admin/` و `web-site/` وضبط `window.NAGDA_CONTACT_ENDPOINT`.
3. اختبار 3 أجهزة فعلية (عميل/فني/تاجر) على نسخة داخلية (Internal Testing).

## 3. خطة التراجع (Rollback)
- **نسخ احتياطية محفوظة محلياً قبل هذه الدفعة:** `docs/backups/pre-master-blueprint/` (`firestore.rules`, `firestore.indexes.json`, `functions/index.js`, `web-admin/app.js`, `web-admin/modules/platformControls.js`, `web-admin/modules/i18n.js`, `web-site/index.html`).
- **نسخ احتياطية سابقة لتكامل Android:** `docs/backups/pre-final-integration/`.
- **إيقاف طارئ فوري للمحاكاة:** استدعاء `manageVirtualUserLifecycle({ command: "STOP_ALL_VIRTUAL_USERS" })` لتفعيل `system_settings/global_config.aiAgentsKillSwitch = true`.
- **تراجع قواعد Firestore:** إعادة نشر النسخة الاحتياطية السابقة فوراً.
