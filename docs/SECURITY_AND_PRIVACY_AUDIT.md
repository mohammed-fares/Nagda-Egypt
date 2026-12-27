# SECURITY AND PRIVACY AUDIT — Nagda Egypt (نجدة مصر)

**تاريخ التدقيق:** 2026-12-27

## 1. نتائج الفحص الآلي السريع (`grep`)
الأمر المنفّذ على `app/src`, `functions`, `web-admin`, `web-site` (باستبعاد `node_modules`, `build`, `.gradle`, `backups`, `firestore.test.js`):
```
pattern: signInAnonymously|signInWithEmailAndPassword|AIzaSy|BEGIN PRIVATE KEY|local\.properties
result:  NO_MATCHES_FOUND (exit code 0)
```

## 2. ضوابط الأمان المثبتة في الكود والاختبارات (`firestore.test.js` — 22/22 PASS)
1. **Default Deny:** `match /{document=**} { allow read, write: if false; }` في `firestore.rules`.
2. **عزل رمز الوصول OTP:** يُحظر تخزين `arrivalOtp` داخل مستند `sos_tickets`؛ يُعزل داخل `secrets/arrival` (ممنوع على الفنيين و `AI_AGENT`).
3. **فصل الإنتاج عن المحاكاة:** جميع المجموعات الـ 11 الخاصة بالمحاكاة و `DEMO` محجوبة عن العملاء والفنيين والتجار الحقيقيين، والكتابة خادمية فقط حتى على `OWNER`.
4. **حماية العمليات المالية والمخزون:** `walletTransactions`, `payments`, `invoices`, `inventory_ledger`, `phone_identities`, `active_sos_locks` للكتابة الخادمية فقط.
5. **أمن أوامر الأجهزة:** `device_commands` يسمح فقط بـ `SYNC_DATA`, `REFRESH_CONFIG`, `SHOW_MAINTENANCE`, `PING_STATUS`؛ لا وصول للكاميرا أو الميكروفون أو الملفات.
6. **أمن غرفة العمليات والخصوصية:**
   - التحقق من موافقة العميل (`OPTED_IN` / `OPTED_OUT`) قبل تسجيل التواصل عبر `validateContactLogInput`.
   - تسجيل الغرض التشغيلي عند الاطلاع على الموقع (`LOG_LOCATION_ACCESS`) في `audit_logs` غير القابل للتعديل.
7. **حماية واجهة الإدارة (`web-admin`):** استخدام دالة `esc()` لتعقيم جميع المخرجات قبل الحقن في DOM.

## 3. المخاطر المفتوحة والمعلّقات (`BLOCKED BY EXTERNAL CONFIGURATION` / `REQUIRES PRODUCTION APPROVAL`)
- لا توجد قواعد `storage.rules` على القرص لحماية مرفقات الصور/الصوت عند تفعيل Cloud Storage.
- تباين `project_id` الموثق: `gen-lang-client-0208522307` في `app/google-services.json` مقابل `com-nagda-egypt` المذكور في متطلبات قديمة (يجب حسمه من المالك قبل أي نشر).
- غياب `.firebaserc` و `web-admin/firebase-config.js` و `my-upload-key.jks`.
- لا يوجد ربط حي بـ App Check أو بوابة دفع موقّعة بـ Webhook HMAC أو مزود VoIP/SIP بعد.
