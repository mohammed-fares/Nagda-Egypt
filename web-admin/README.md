# Nagda Egypt — Executive Command Center (`web-admin/`)

لوحة قيادة وتشغيل وإدارة ذكية متكاملة لمشروع **نجدة مصر (Nagda Egypt)**، مبنية بهيكل معياري خفيف دون أطر ثقيلة، وتدعم العربية RTL والإنجليزية LTR، مع ربط فعلي بـ **Firebase Web SDK v12** (Auth + Firestore + Cloud Functions).

## الأقسام الـ 15
1. النظرة التنفيذية (KPIs حقيقية من Firestore فقط — لا أرقام وهمية عند عدم الاتصال)
2. مركز الأوامر الذكي (توزيع الأوامر العربية/الإنجليزية على الأقسام والوكلاء + بوابات موافقة `OWNER`)
3. الهيكل الإداري والأقسام والموظفون (`org_departments` / `org_staff`)
4. الوكلاء المتخصصون (`ai_agents`: CEO + 7 وكلاء متخصصين)
5. إدارة المهام وسير العمل (`workflow_tasks`: `NEW` .. `CANCELLED`)
6. مركز الموافقات (`approval_requests` — قرار المالك يوثّق في `audit_logs`)
7. التحكم الآمن في أجهزة Android (`device_commands` المسموحة فقط + `app_remote_config/global`)
8. منصات التواصل والإعلانات الرسمية (7 منصات مع حالة `CONFIGURATION_REQUIRED` الصادقة)
9. مصنع المحتوى الذكي (`content_items` — مسودات AR/EN وReels/Shorts)
10. تحليل العملاء والسوق واستفسارات الموقع الرسمي (`contact_inquiries`)
11. الإدارة القانونية والرقابة والمخاطر (`legal_risk_cases`)
12. العمليات وبلاغات SOS الموحدة (`sos_tickets` مع عزل OTP)
13. التحليلات والتقارير BI (تصدير فعلي **CSV / Excel** بترميز UTF-8 BOM + طباعة **PDF**)
14. مصفوفة الصلاحيات الموحدة (`RBAC` — 15 دوراً)
15. سجل التدقيق غير القابل للتعديل (`audit_logs`)

## التشغيل والربط الفعلي
1. انسخ `firebase-config.example.js` إلى `firebase-config.js` وأضف `apiKey` و `appId` الحقيقيين من Firebase Console لتطبيق الويب.
2. لا تضع أي مفاتيح سرية أو Service Account Private Keys داخل `web-admin/`.
3. شغّل فحص السلامة البرمجية:
   ```bash
   npm run check
   ```
4. انشر المجلد عبر Firebase Hosting أو أي استضافة HTTPS مع تفعيل النطاق في Firebase Auth Authorized Domains.
