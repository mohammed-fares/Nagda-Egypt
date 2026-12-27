# الفهرس الشامل للتوثيق الرسمي — منظومة نجدة مصر
## Nagda Egypt — Master Documentation Index

**تاريخ الإصدار:** 2026-12-27  
**المعرّف:** `com.aistudio.nagdaegypt.kqrzm`  
**المستودع الرسمي المشار إليه:** `https://github.com/mohammed-fares/Nagda-Egypt`  
**حالة المستودع محليًا:** لا يوجد مجلد `.git/` داخل بيئة التنفيذ الحالية؛ كل المعلومات مستخرجة قراءةً فقط من الملفات المتاحة محليًا.

---

## 1. الوثائق المرجعية الرسمية باللغة العربية (15 وثيقة)

| # | الوثيقة | المحتوى الرئيسي | الرابط |
|---|---|---|---|
| 1 | **الوثيقة المرجعية الرئيسية** | الملخص التنفيذي الشامل، الهوية، البنية الفعلية، الإحصاءات، والقيود | [NAGDA_EGYPT_MASTER_DOCUMENTATION_AR.md](./NAGDA_EGYPT_MASTER_DOCUMENTATION_AR.md) |
| 2 | **التاريخ التطوري للمشروع** | التسلسل الزمني للمراحل والتطورات وما تعذّر التحقق منه بسبب غياب `.git/` | [NAGDA_EGYPT_PROJECT_HISTORY_AR.md](./NAGDA_EGYPT_PROJECT_HISTORY_AR.md) |
| 3 | **توثيق تطبيق Android** | معمارية `:app` الموحدة، التبعيات، أوضاع `AppEdition` الأربعة، الطباعة، Bluetooth، الخط، والأيقونات | [NAGDA_EGYPT_ANDROID_DOCUMENTATION_AR.md](./NAGDA_EGYPT_ANDROID_DOCUMENTATION_AR.md) |
| 4 | **توثيق تجربة العميل** | شاشات ورحلة العميل، طلب SOS، الخرائط المخصصة، OBD، الفواتير، والفجوات | [NAGDA_EGYPT_CUSTOMER_DOCUMENTATION_AR.md](./NAGDA_EGYPT_CUSTOMER_DOCUMENTATION_AR.md) |
| 5 | **توثيق تجربة الفني** | استقبال البلاغات، التوافر وHeartbeat، إخفاء البيانات، التحقق بـ OTP، والمحفظة | [NAGDA_EGYPT_TECHNICIAN_DOCUMENTATION_AR.md](./NAGDA_EGYPT_TECHNICIAN_DOCUMENTATION_AR.md) |
| 6 | **توثيق تجربة التاجر** | شاشة `MerchantPosScreen.kt`، الفصل الحالي عن الخادم، ومقارنتها بـ `createMerchantOrderAtomic` | [NAGDA_EGYPT_MERCHANT_DOCUMENTATION_AR.md](./NAGDA_EGYPT_MERCHANT_DOCUMENTATION_AR.md) |
| 7 | **توثيق لوحة الإدارة** | أقسام `web-admin/` الـ 16، `ControlPanelScreen.kt`، التكوين المفقود، وحالة `feature/admin-dashboard-web` | [NAGDA_EGYPT_ADMIN_DOCUMENTATION_AR.md](./NAGDA_EGYPT_ADMIN_DOCUMENTATION_AR.md) |
| 8 | **توثيق الموقع الرسمي** | بنية `web-site/`، اللغة العربية/الإنجليزية، نموذج التواصل، ونواقص SEO وCMS | [NAGDA_EGYPT_WEBSITE_DOCUMENTATION_AR.md](./NAGDA_EGYPT_WEBSITE_DOCUMENTATION_AR.md) |
| 9 | **توثيق الخادم وFirebase** | `firestore.rules` (773 سطرًا)، الفهارس (23)، 35 دالة مصدّرة + 14 مسودة، وموضوع `Project ID` | [NAGDA_EGYPT_BACKEND_FIREBASE_DOCUMENTATION_AR.md](./NAGDA_EGYPT_BACKEND_FIREBASE_DOCUMENTATION_AR.md) |
| 10 | **توثيق الذكاء الاصطناعي ومركز القيادة** | التمييز بين `Firebase AI Logic` الحقيقي والوكلاء الثمانية المبنيين بقواعد حتمية | [NAGDA_EGYPT_AI_COMMAND_CENTER_DOCUMENTATION_AR.md](./NAGDA_EGYPT_AI_COMMAND_CENTER_DOCUMENTATION_AR.md) |
| 11 | **مصفوفة التكامل والترابط** | مصفوفة المكونات × الأنظمة، تدفقات SOS والتاجر، مخطط التسلسل، وقائمة الروابط المقطوعة | [NAGDA_EGYPT_INTEGRATION_MATRIX_AR.md](./NAGDA_EGYPT_INTEGRATION_MATRIX_AR.md) |
| 12 | **تقرير الاختبارات والأمان والمخاطر** | جرد الـ 56 اختبارًا، فجوة `ci.yml`، الضوابط الأمنية، وسجل المخاطر المصنف (`Critical/High/Medium/Low`) | [NAGDA_EGYPT_TESTING_SECURITY_REPORT_AR.md](./NAGDA_EGYPT_TESTING_SECURITY_REPORT_AR.md) |
| 13 | **تقييم الجاهزية التجارية** | تقييم المكونات الخمسة بالحالات الخمس القياسية وموانع الإطلاق التجاري | [NAGDA_EGYPT_COMMERCIAL_READINESS_AR.md](./NAGDA_EGYPT_COMMERCIAL_READINESS_AR.md) |
| 14 | **خارطة الطريق التنفيذية** | خطة من 18 خطوة مرتبة بالأولويات والاعتماديات ومعايير القبول والاختبارات | [NAGDA_EGYPT_ROADMAP_AR.md](./NAGDA_EGYPT_ROADMAP_AR.md) |
| 15 | **فهرس التوثيق الشامل** | هذه الوثيقة — نقطة الدخول الموحدة لجميع ملفات التوثيق والمخططات والأصول | [NAGDA_EGYPT_DOCUMENTATION_INDEX_AR.md](./NAGDA_EGYPT_DOCUMENTATION_INDEX_AR.md) |

---

## 2. المخططات المعمارية (`docs/diagrams/`)

| المخطط | الوصف | الرابط |
|---|---|---|
| **المعمارية العامة** | يوضّح العلاقة بين تطبيق Android، `web-admin/`, `web-site/`, Firebase, وCloud Functions | [diagrams/architecture_overview.mmd](./diagrams/architecture_overview.mmd) |
| **مخطط قاعدة البيانات (ERD)** | المجموعات والعلاقات الأساسية في Firestore | [diagrams/firestore_erd.mmd](./diagrams/firestore_erd.mmd) |
| **دورة حياة SOS** | حالات البلاغ والانتظار والإسناد والتحقق بـ OTP وتحرير القفل | [diagrams/sos_lifecycle.mmd](./diagrams/sos_lifecycle.mmd) |

---

## 3. جرد اللقطات والأصول البصرية (`docs/screenshots/`)

| الملف | الوصف | الرابط |
|---|---|---|
| **دليل اللقطات والأصول** | تصنيف الأصول الفعلية والمراجع البصرية مقابل اللقطات التشغيلية العشر التي تتطلب جهازًا/محاكيًا | [screenshots/README.md](./screenshots/README.md) |

---

## 4. التقارير الهندسية السابقة المحفوظة في `docs/` (5 تقارير)

| # | التقرير | ملاحظة تدقيق | الرابط |
|---|---|---|---|
| 1 | `DELIVERY_REPORT.md` | تقرير تسليم سابق (أشار إلى 20 قسمًا و9 أدوار — تحوّلا حاليًا إلى 16 قسمًا و16 دورًا) | [DELIVERY_REPORT.md](./DELIVERY_REPORT.md) |
| 2 | `COMMAND_CENTER_DELIVERY_REPORT.md` | تقرير مركز القيادة (أشار إلى 15 قسمًا و15 دورًا ونشر قواعد لا يمكن التحقق منه محليًا) | [COMMAND_CENTER_DELIVERY_REPORT.md](./COMMAND_CENTER_DELIVERY_REPORT.md) |
| 3 | `MASTER_READINESS_REPORT.md` | تقرير جاهزية سابق قبل التوحيد الأخير | [MASTER_READINESS_REPORT.md](./MASTER_READINESS_REPORT.md) |
| 4 | `MASTER_SYSTEM_INTEGRATION_REPORT.md` | أحدث تقرير تكامل (20/20 وحدة + 20/20 محاكي؛ لم يوضّح انفصال واجهة `MerchantPosScreen.kt`) | [MASTER_SYSTEM_INTEGRATION_REPORT.md](./MASTER_SYSTEM_INTEGRATION_REPORT.md) |
| 5 | `TYPOGRAPHY_AND_ICON_REPORT.md` | تقرير توحيد خط `Cairo[slnt,wght].ttf` المتغير والأيقونة التكيفية (فاتح/داكن) | [TYPOGRAPHY_AND_ICON_REPORT.md](./TYPOGRAPHY_AND_ICON_REPORT.md) |

---

## 5. النسخ الاحتياطية المحفوظة (`docs/backups/`)

- **`docs/backups/pre-cairo-icon/`** — نسخ احتياطية من ملفات الخط والأيقونات قبل استبدال الخط الثابت بخط Cairo المتغير والأيقونات التكيفية.

---

## 6. قواعد القراءة والاستخدام
- **الأولوية للمرجع المحدّث:** عند أي تعارض بين تقرير سابق في القسم 4 والوثائق الـ 15 في القسم 1، يُعتد بما ورد في الوثائق الـ 15 لأنها موثّقة بقراءة مباشرة للشيفرة الفعلية على القرص.
- **للمطورين الجدد:** ابدأ بـ `MASTER` ← `INTEGRATION_MATRIX` ← `BACKEND_FIREBASE` ← `ROADMAP`.
- **للإدارة والمستثمرين:** ابدأ بـ `MASTER` ← `COMMERCIAL_READINESS` ← `TESTING_SECURITY_REPORT` ← `ROADMAP`.
