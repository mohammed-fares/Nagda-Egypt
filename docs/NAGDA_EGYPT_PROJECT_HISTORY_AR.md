# التاريخ البرمجي والمعماري لمشروع نجدة مصر
# Nagda Egypt — Project History & Branch Audit

> **تنبيه منهجي حاسم (Git Repository Absence):**
> عند تنفيذ `git status` و`git branch -a` و`git log` في بيئة التطوير الحالية، كانت النتيجة:
> `fatal: not a git repository (or any of the parent directories): .git`
> لذلك **لا يحتوي هذا التقرير على تواريخ Commits أو Hashes أو أسماء PRs مختلقة**، ويوضح بشفافية ما يمكن تأكيده من الملفات والتقارير الموجودة على القرص مقابل ما يتطلب الوصول المباشر لمستودع GitHub (`mohammed-fares/Nagda-Egypt`).

---

## 1. جدول حالة الفروع المطلوب فحصها

| الفرع | أحدث Commit | الملفات أو الوظائف المميزة | ما يختلف عن `main` | حالة الدمج |
|---|---|---|---|---|
| `main` | غير متاح (لا يوجد `.git/`) | النسخة المفحوصة محليًا (تُفترض أحدث لقطة عمل) | المرجع الأساسي المتاح محليًا | — |
| `feature/admin-dashboard-web` | غير متاح محليًا | يُشار إلى وجود مشروع `admin-dashboard` (React/TS/Vite) في التكليف | غير قابل للفحص من داخل الحاوية لغياب `.git/` | غير مؤكد |
| `ci/android-build-and-test` | غير متاح محليًا | لم يُفحص | غير قابل للفحص محليًا | غير مؤكد |
| `ci/github-actions-android-apk` | غير متاح محليًا | يوجد `.github/workflows/ci.yml` محليًا يبني Debug APK ويشغّل الاختبارات | غير مؤكد إن كان مدمجًا من هذا الفرع | غير مؤكد |
| `fix/production-readiness-firebase-default` | غير متاح محليًا | لم يُفحص | غير قابل للفحص محليًا | غير مؤكد |
| `setup/kali-firebase-storage` | غير متاح محليًا | لا توجد قواعد `storage.rules` في الجذر المحلي | غير قابل للفحص محليًا | غير مؤكد |

> **ما يلزم لإكمال مقارنة الفروع الحقيقية:** تشغيل `git fetch --all && git log --all --graph --oneline` و`git diff main..feature/admin-dashboard-web --stat` من جهاز يملك صلاحية الوصول إلى GitHub.

---

## 2. التسلسل الزمني المستنتج من التقارير والملفات الموجودة على القرص

> ملاحظة: يبدأ التسلسل المؤكد محليًا من التقارير المحفوظة في `docs/` ولا يزعم تغطية تاريخ أقدم غير موثق في مساحة العمل.

| المرحلة | التاريخ الموثق | المخرجات الفعلية الموجودة في المستودع | الدليل |
|---|---|---|---|
| **1. التهيئة الأولية وبقايا القالب** | قبل 2026-12-26 | تأسيس مشروع Android/Compose وربطه بـ `gen-lang-client-0208522307` (مع بقاء حزمة `com.aistudio.gatewaymetaverse.qrxkvn` القديمة داخل `google-services.json` بجانب `com.aistudio.nagdaegypt.kqrzm`). | `app/google-services.json`, `app/build.gradle.kts` |
| **2. بناء الواجهات متعددة الأدوار والأدوات الأساسية** | قبل 2026-12-26 | `MainActivity.kt` (`AppEdition`), `AuthOtpScreen.kt`, `CustomerSosScreen.kt`, `TechnicianProScreen.kt`, `MerchantPosScreen.kt`, `ControlPanelScreen.kt`, `ProfileScreen.kt`, `GarageHubScreen.kt`, `ChatInboxScreen.kt`, `AiService.kt`, `LocationHelper.kt`, `ObdBluetoothHelper.kt`, `QrCodeUtils.kt`, `CarStickerExporter.kt`, `InvoicePrintHelper.kt`. | جرد الملفات في `app/src/main/java/` |
| **3. تدقيق الجاهزية والإصلاحات الأمنية الأولى (`DELIVERY_REPORT`)** | 2026-12-26 | عزل `arrivalOtp` في `secrets/arrival`، تأسيس 9 أدوار RBAC، إصلاح `ThinkingLevel.LOW` في `AiService.kt`، إصلاح رابط `farescooter.eg`، إضافة `NagdaMessagingService.kt` و`web-admin/` و`web-site/` و`.github/workflows/ci.yml`. | `docs/DELIVERY_REPORT.md` |
| **4. مركز القيادة والإدارة الذكية (`COMMAND_CENTER_DELIVERY_REPORT`)** | 2026-12-26 | إضافة `commandEngine.js` و`commandCenter.js` (11 دالة)، توسيع `firestore.rules` إلى 15 دورًا و11 مجموعة جديدة، إضافة أوامر الأجهزة الآمنة الـ4، وإعادة هيكلة `web-admin/modules/` (15 قسمًا معياريًا). | `docs/COMMAND_CENTER_DELIVERY_REPORT.md` |
| **5. توحيد البلاغات والتقارير (`MASTER_READINESS_REPORT`)** | 2026-12-26 | إضافة `sosEngine.js` و`sosWorkflow.js` (7 دوال)، `NagdaFunctionsClient.kt`، `NagdaUnifiedFlowTest.kt`، المحادثة المشتركة `sos_tickets/{id}/messages`، وربط `kyc_submissions` و`payments` و`invoices`. | `docs/MASTER_READINESS_REPORT.md` |
| **6. التكامل المركزي والتحكم بالمنصة (`MASTER_SYSTEM_INTEGRATION_REPORT`)** | 2026-12-27 | إضافة `platformEngine.js` و`platformControl.js` (9 دوال → الإجمالي 35 دالة مُصدَّرة)، دور `CONTENT_MANAGER` (16 دورًا)، `phone_identities`, `active_sos_locks`, حالة `WAITING`, `sos_waitlist`, `inventory_ledger`, `sandbox_accounts`, `config_versions`، وقسم `platformControls.js` في `web-admin/` (16 قسمًا). | `docs/MASTER_SYSTEM_INTEGRATION_REPORT.md` |
| **7. مسودة منظومة النمو/التواصل/CMS/SEO/البحث (غير مكتملة الربط)** | 2026-12-27 | إنشاء `functions/growthEngine.js` (676 سطرًا) و`functions/growthHub.js` (662 سطرًا، 14 دالة **غير مُصدَّرة في `index.js`**) دون دمج في القواعد أو لوحة الإدارة أو الاختبارات. | فحص `functions/` و`functions/index.js` |
| **8. توحيد خط Cairo المتغير وأيقونة الوضع الداكن/الفاتح (`TYPOGRAPHY_AND_ICON_REPORT`)** | 2026-12-27 | استبدال `cairo.ttf` القديم (33 KB لاتيني فقط) بالخط المتغير الرسمي `Cairo[slnt,wght].ttf` (599 KB عربي+لاتيني 200–900)، إضافة `res/font-v26/cairo_family.xml` ونسخ محلية للويب وطباعة الفواتير، وإنشاء أيقونات `-night` المتكيفة (بيضاء على الداكن، سوداء على الفاتح) و`<monochrome>` شفاف، وتكييف `NagdaLogo.kt`. | `docs/TYPOGRAPHY_AND_ICON_REPORT.md`, `docs/backups/pre-cairo-icon/` |

---

## 3. مراجعة ادعاءات التقارير السابقة مقابل الكود الفعلي

| التقرير السابق | الادعاء | نتيجة التحقق | الدليل البرمجي | الملاحظات |
|---|---|---|---|---|
| `DELIVERY_REPORT.md` | وجود 20 قسمًا في `web-admin/` | **غير دقيق حاليًا** | `web-admin/app.js:6-23` | تم إعادة الهيكلة لاحقًا؛ يوجد حاليًا **16 قسمًا** فقط. |
| `DELIVERY_REPORT.md` | 9 أدوار RBAC | **تحديث لاحق** | `functions/commandEngine.js:6-20`, `web-admin/modules/catalog.js` | ارتفعت إلى **16 دورًا** حاليًا. |
| `COMMAND_CENTER_DELIVERY_REPORT.md` | 15 قسماً في `web-admin/` و15 دوراً | **تحديث لاحق** | `web-admin/app.js:6-23` | أُضيف `platform` و`CONTENT_MANAGER` → 16 قسمًا و16 دورًا. |
| `COMMAND_CENTER_DELIVERY_REPORT.md` | 8 وكلاء AI متخصصة | **توضيح مطلوب** | `functions/commandEngine.js` | هي محركات قواعد ثابتة (Keyword routing) وليست وكلاء LLM مستقلة. |
| `COMMAND_CENTER_DELIVERY_REPORT.md` | إرسال `firestore.rules` للنشر (`fax.DeployRules`) | **غير قابل للتأكيد محليًا** | عدم وجود سجل نشر أو `.firebaserc` | بينما يؤكد `MASTER_SYSTEM_INTEGRATION_REPORT.md` أن النسخة الأحدث لم تُنشر للإنتاج بعد. |
| `MASTER_READINESS_REPORT.md` | ترحيل الشاشات القديمة لـ `sos_tickets` لم يكتمل | **مؤكد ✓** | `MainActivity.kt:426,592,607` | الشاشات ما زالت تقرأ `sosState` (`users/{uid}/sosRequests`). |
| `MASTER_SYSTEM_INTEGRATION_REPORT.md` | 35 دالة Cloud Functions مُصدَّرة | **مؤكد ✓** | `functions/index.js:1-829` | 8 + 11 + 7 + 9 = **35** دالة مُصدَّرة (و14 غير مُصدَّرة في `growthHub.js`). |
| `MASTER_SYSTEM_INTEGRATION_REPORT.md` | تطبيق التاجر مرتبط بـ `createMerchantOrderAtomic` | **دقيق جزئيًا (Backend فقط)** | `MainActivity.kt:623-628`, `MerchantPosScreen.kt:109` | الدالة والعميل `NagdaFunctionsClient.kt` موجودان، لكن `MerchantPosScreen.kt` **لا يستدعيهما** ويستخدم قائمة ثابتة في الذاكرة. |
| `TYPOGRAPHY_AND_ICON_REPORT.md` | استبدال `cairo.ttf` بخط متغير 599 KB وتفعيل `-night` | **مؤكد ✓** | `app/src/main/res/font/cairo.ttf`, `res/drawable-night/`, `web-admin/fonts/`, `web-site/fonts/` | متطابق تمامًا مع الملفات الحالية. |
