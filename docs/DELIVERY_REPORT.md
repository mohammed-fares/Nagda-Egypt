# تقرير التسليم الهندسي الشامل — منظومة نجدة مصر (Nagda Egypt)

تاريخ التقرير: 2026-12-26  
معرّف تطبيق Android: `com.aistudio.nagdaegypt.kqrzm`  
المستودع: `https://github.com/mohammed-fares/Nagda-Egypt`  
النطاقات المستهدفة: `nagda-egypt.com` (الموقع الرسمي) • `admin.nagda-egypt.com` (لوحة التحكم)

---

## 1. تنبيه مهم بخصوص تعارض معرّف مشروع Firebase
- ورد في التعليمات معرّف `com-nagda-egypt`.
- ملف `app/google-services.json` النشط حالياً مرتبط بالمشروع: **`gen-lang-client-0208522307`** وقاعدة البيانات المسماة: **`ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc`**.
- **الإجراء المتخذ:** تم الحفاظ على الإعدادات الحالية وعدم استبدال `google-services.json` لتجنب تعطيل البيئة القائمة أو فقدان البيانات. يجب تأكيد المشروع الإنتاجي قبل فصل بيئات `dev / staging / prod`.

---

## 2. تصنيف الحالة الفعلية للوظائف (الشفافية الهندسية)

| المحور | الحالة | التفاصيل |
|---|---|---|
| عزل رمز OTP عن الفنيين | مُنفَّذ ومختبر في المحاكي | نُقل الرمز إلى `sos_tickets/{id}/secrets/arrival` (يقرأه المالك وOPS/ADMIN فقط؛ مرفوض للفنيين). |
| نظام الصلاحيات (9 أدوار RBAC) | مُنفَّذ ومختبر في المحاكي | `CUSTOMER`, `TECHNICIAN`, `MERCHANT`, `SUPPORT`, `OPERATIONS`, `FINANCE`, `REVIEWER`, `ADMIN`, `SUPER_ADMIN`. |
| إصلاح خطأ الذكاء الاصطناعي (`AiService.kt`) | مُنفَّذ | إصلاح `ThinkingLevel.MINIMAL` ← `ThinkingLevel.LOW` مع نموذج `gemini-4-hydrogen` (كان يسبب خطأ HTTP 400). |
| إشعارات الدفع (FCM) | جاهز بالكود + الدوال | أُضيفت `firebase-messaging` و`NagdaMessagingService` (4 قنوات + حجب OTP + صلاحية Android 13+)، ويتطلب نشر Cloud Functions لإرسال فعلي. |
| مزامنة التاجر السحابية | جاهز بالكود والقواعد | `merchants/{id}/products`, `orders`, `invoices` (الفواتير للخادم فقط). |
| المحفظة والسحب المالي | مؤمَّن للخادم | `walletTransactions` غير قابل للتعديل من العميل. طلبات السحب تُسجَّل بحالة `PENDING_PAYOUT_PROVIDER` حتى ربط Paymob/InstaPay. |
| لوحة التحكم (`web-admin/`) | هيكل مستقل جاهز للربط | 20 قسماً ثنائي اللغة AR/EN RTL بدون أي أرقام وهمية. يتطلب `firebase-config.js` وتفعيل Hosting/DNS. |
| الموقع الرسمي (`web-site/`) | هيكل مستقل جاهز للنشر | ثنائي اللغة AR/EN RTL + نموذج تواصل مربوط بـ `submitContactInquiry`. يتطلب DNS وتفعيل دالة الخادم. |
| التحقق بالرسائل القصيرة SMS/WhatsApp | معاينة محلية فقط | شاشة OTP موضّحة بصراحة كوضع معاينة محلية لحين تفعيل مزوّد SMS/WhatsApp على الخادم. |
| اختبارات الأجهزة الفعلية (3 أجهزة) | **لم يُنفَّذ** | لا يوجد Android Emulator أو ADB أو أجهزة فعلية في هذه البيئة. |
| النشر للإنتاج ورفع Play Store / PR | **يتطلب تدخل المالك** | يتطلب Upload Keystore، مراجعة Play Console، مفاتيح الإعلانات/الدفع، ودمج GitHub PR. |

---

## 3. الملفات الأساسية التي تم إنشاؤها أو تحديثها
- **قواعد البيانات والخادم:** `firestore.rules`, `firestore.indexes.json`, `firebase-blueprint.json`, `firestore.test.js`, `functions/index.js`, `functions/marketingDispatcher.js`
- **تطبيق Android:** `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/example/core/NagdaMessagingService.kt`, `app/src/main/java/com/example/core/AntiFraudUtils.kt`, `app/src/main/java/com/example/data/AiService.kt`, `app/src/main/java/com/example/data/Models.kt`, `app/src/main/java/com/example/data/NagdaRepository.kt`, `app/src/main/java/com/example/auth/AuthOtpScreen.kt`, `app/src/main/java/com/example/MainActivity.kt`
- **المنصات المستقلة:** `web-admin/` (`index.html`, `styles.css`, `app.js`, `firebase-config.example.js`, `package.json`, `README.md`)، `web-site/` (`index.html`, `styles.css`, `app.js`, `package.json`, `README.md`)
- **الأتمتة والاختبارات:** `.github/workflows/ci.yml`, `app/src/test/java/com/example/NagdaCoreUnitTest.kt`, `app/src/test/java/com/example/NagdaRobolectricTest.kt`

---

## 4. الأخطاء المكتشفة والمصلَّحة
1. **خطأ حرج (HTTP 400):** `AiService.kt:378` كان يضبط `ThinkingLevel.MINIMAL` على `gemini-4-hydrogen`؛ تم تصحيحه إلى `ThinkingLevel.LOW`.
2. **ثغرة كشف رمز OTP:** كان `arrivalOtp` داخل مستند `sos_tickets` القابل للقراءة من الفنيين؛ تم عزله داخل `sos_tickets/{id}/secrets/arrival` ورفض تضمينه في المستند الرئيسي.
3. **خلل ترتيب معاملات Firestore:** في `verifyArrivalAndReleaseDeposit` داخل `functions/index.js` كانت قراءة `tx.get(ledgerRef)` بعد `tx.update`؛ تم نقل جميع القراءات قبل أي كتابة.
4. **ثغرة تعديل الدور والرصيد وعدم التحقق من الفني المعين:** تم التحقق من `assignedTechUid === auth.uid` وإضافة `idempotencyKey` للسحب وسجل `audit_logs`.
5. **خطأ مطبعي في رابط FareScooter:** `AntiFraudUtils.kt:127` تم تنظيفه إلى `https://www.farescooter.eg/ride?...` بدون `.replace(" ", "")`.

---

## 5. المعمارية ودورة حياة البلاغ (SOS Lifecycle)
```text
[Customer Android App] ──(Batch Write)──▶ sos_tickets/{id} (status: NEW, NO arrivalOtp)
                                       └─▶ sos_tickets/{id}/secrets/arrival (4-digit OTP)

NEW ──▶ SEARCHING ──▶ ASSIGNED ──▶ ACCEPTED ──▶ ARRIVED (via verifyArrivalAndReleaseDeposit)
                                                    │
                                                    ▼
                                              IN_PROGRESS ──▶ COMPLETED
(Terminal states: COMPLETED, REJECTED, CANCELLED, EXPIRED)
```
كل انتقال عبر `transitionSosTicket` يكتب سجلاً غير قابل للتعديل في:
- `sos_tickets/{id}/events/{eventId}`
- `audit_logs/{logId}`
- ويرسل إشعار FCM آمن عبر `sendSafeNotification` (خالي من OTP والبيانات الحساسة).

---

## 6. خطة التشغيل على Kali Linux وبناء APK
```bash
# 1. المتطلبات
sudo apt update && sudo apt install -y openjdk-17-jdk nodejs npm git

# 2. التحقق من قواعد Firestore محلياً
npm install
npx firebase-tools@15.38.1 emulators:exec --only firestore --project demo-no-project \
  "FIRESTORE_EMULATOR_HOST=127.0.0.1:8085 node --test firestore.test.js"

# 3. التحقق من شيفرة الخادم والويب
node --check functions/index.js && node --check functions/marketingDispatcher.js
node --check web-admin/app.js && node --check web-site/app.js

# 4. اختبارات Android المحلية وبناء Debug APK
./gradlew :app:testDebugUnitTest :app:assembleDebug
```
> لبناء Release AAB/APK للإنتاج، استخدم `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD` عبر متغيرات بيئة آمنة ولا تُضمّن ملف `.jks` أبداً في Git.

---

## 7. خطة اختبار 3 أجهزة فعلية (Template)
| السيناريو | الجهاز 1 (عميل) | الجهاز 2 (فني موثّق) | الجهاز 3 (إدارة/تاجر) | الحالة |
|---|---|---|---|---|
| إطلاق SOS وعزل OTP | يرى الرمز في `secrets/arrival` | لا يستطيع قراءة الرمز | يرى البلاغ في لوحة التحكم | NOT EXECUTED — NO DEVICES CONNECTED |
| التحقق من الوصول وإفراج العربون | يستقبل إشعار الوصول | يدخل الرمز فتفرج الدالة عن العربون مرة واحدة فقط | يظهر الحدث في `audit_logs` | NOT EXECUTED — NO DEVICES CONNECTED |
| طلب سحب بدون تكرار | — | يرسل نفس `idempotencyKey` مرتين | يُسجّل خصم واحد فقط بحالة `PENDING_PAYOUT_PROVIDER` | NOT EXECUTED — NO DEVICES CONNECTED |
| إشعارات Android 13+ | يمنح/يرفض `POST_NOTIFICATIONS` | يستقبل تنبيه SOS عالي الأولوية | يراقب التسليم | NOT EXECUTED — NO DEVICES CONNECTED |

---

## 8. النسخ الاحتياطي والاستعادة (Backup / Restore)
```bash
# تصدير Firestore (يُنفّذ من بيئة GCP معتمدة)
gcloud firestore export gs://<BACKUP_BUCKET>/nagda-$(date +%F) \
  --database=ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc

# الاستعادة إلى بيئة Staging للتحقق قبل الإنتاج
gcloud firestore import gs://<BACKUP_BUCKET>/nagda-YYYY-MM-DD \
  --database=<STAGING_DB_ID>
```

---

## 9. قائمة المهام المطلوبة من المالك (Owner Action Checklist)
1. تأكيد معرّف مشروع Firebase الإنتاجي (`gen-lang-client-0208522307` أم `com-nagda-egypt`) وفصل بيئات `dev/staging/prod`.
2. تعيين `SUPER_ADMIN` للحساب الأساسي (`mf.z.hussein.pal@gmail.com`) عبر Firebase Admin SDK ونشر `functions/` (`firebase deploy --only functions,firestore:indexes`).
3. تعبئة `web-admin/firebase-config.js` وتفعيل `admin.nagda-egypt.com` و`nagda-egypt.com` في DNS وFirebase Authorized Domains.
4. ربط مزوّدات الخدمة الحية عند الجاهزية: SMS/WhatsApp OTP، بوابة الدفع والصرف (Paymob/InstaPay)، مفاتيح Meta/Google/TikTok Ads.
5. إنشاء Upload Keystore إنتاجي وتنفيذ اختبارات الـ 3 أجهزة الفعلية قبل النشر على Google Play.
6. مراجعة التغييرات ودمج PR يدوياً على مستودع GitHub.
