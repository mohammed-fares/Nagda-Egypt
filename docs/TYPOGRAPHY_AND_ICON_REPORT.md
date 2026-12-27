# تقرير التدقيق والتنفيذ: توحيد خط Cairo المتغير + أيقونة التطبيق المتكيفة (داكن/فاتح)

## 1. تقرير التدقيق قبل التعديل (Audit Report)

### أ) الخطوط المكتشفة قبل التعديل
| النطاق | الملف | الحالة المكتشفة قبل التعديل |
|---|---|---|
| Android Resource Font | `app/src/main/res/font/cairo.ttf` | **خط Static Regular (وزن 400 فقط) بحجم 33,672 بايت — لاتيني فقط (خالي من الحروف العربية!)** (`fvar: False`, `ا/ب/ج/ن/٠: False`)! جميع النصوص العربية كانت تسقط تلقائيًا على خط النظام. |
| Android XML Font Family | `app/src/main/res/font/cairo_family.xml` | يعرّف الأوزان `400..800` فقط (ناقص `200`, `300`, `900`) بدون `android:fontVariationSettings`. |
| Android Compose Theme | `app/src/main/java/com/example/ui/theme/Type.kt` | يربط جميع الأوزان (`Thin`..`Black`) بنفس ملف `R.font.cairo` بدون `FontVariation.Settings`. |
| Android Canvas / Sticker | `app/src/main/java/com/example/core/CarStickerExporter.kt` | يعتمد على `Typeface.create(cairoBase, Typeface.BOLD)` فوق ملف Regular لاتيني فقط. |
| Android WebView Print | `app/src/main/java/com/example/core/InvoicePrintHelper.kt` | يستخدم `body { font-family: sans-serif; }` (خط نظام متعارض). |
| Web Admin Dashboard | `web-admin/styles.css` | يستورد **Google Fonts CDN** خارجيًا (`Cairo:400,600,700,800` + `Inter:400,500,600,700`) مع fallback إلى `'Inter'`. |
| Official Website | `web-site/index.html` & `web-site/styles.css` | يستورد **Google Fonts CDN** خارجيًا (`Cairo:400,600,700,800`) مع fallback إلى `"Tajawal"`. |

### ب) أيقونة التطبيق قبل التعديل
- `res/mipmap-anydpi-v26/ic_launcher.xml` و `ic_launcher_round.xml` كانا يشيران إلى `@drawable/ic_launcher_foreground` (ملف JPEG `ic_nagda_fg.jpg` بخلفية سوداء غير شفافة) كطبقة `<monochrome>` أيضًا، ما يعيق أيقونات Material You الملونة.
- لم تكن هناك موارد `-night` لتبديل لون الأيقونة تلقائيًا بين خلفية الهاتف الداكنة والفاتحة.

---

## 2. النسخة الاحتياطية
تم حفظ نسخة احتياطية قبل أي تعديل في:
`docs/backups/pre-cairo-icon/`
(تشمل `cairo.ttf` القديم، `cairo_family.xml`، ملفات CSS/HTML للويب، وملفات الأيقونة السابقة).

---

## 3. التغييرات المنفذة لتوحيد خط Cairo

### الخط المتغير المعتمد (Local Offline Variable Font)
تم تحميل الخط الرسمي **`Cairo[slnt,wght].ttf`** من مستودع Google Fonts الرسمي:
- الحجم: **599,548 بايت**
- المحاور المتاحة: `wght` (`200.0` → `1000.0`)، `slnt` (`-11.0` → `11.0`)
- التغطية المؤكدة: الحروف اللاتينية (`A..z`) + الأرقام الغربية (`0..9`) + الحروف العربية (`ا, ب, ج, ن, ة, ى, ...`) + الأرقام العربية الشرقية (`٠..٩`).

### الملفات الجديدة والمعدلة للخطوط
1. **استبدال `app/src/main/res/font/cairo.ttf`** بالخط المتغير الكامل (عربي + لاتيني).
2. **إضافة نسخ محلية بدون إنترنت:**
   - `app/src/main/assets/fonts/cairo-variable.ttf`
   - `web-admin/fonts/cairo-variable.ttf`
   - `web-site/fonts/cairo-variable.ttf`
3. **تحديث `app/src/main/res/font/cairo_family.xml`** ليشمل جميع الأوزان (`200, 300, 400, 500, 600, 700, 800, 900`).
4. **إضافة `app/src/main/res/font-v26/cairo_family.xml`** مع `android:fontVariationSettings="'wght' 200"` .. `"'wght' 900"`.
5. **تحديث `app/src/main/java/com/example/ui/theme/Type.kt`** لتمرير `FontVariation.Settings(FontVariation.weight(w))` على API 26+ لجميع الأوزان الحقيقية مع Fallback آمن لـ API 24–25، ومع الحفاظ الكامل على الأحجام وارتفاعات الأسطر والمسافات الحالية.
6. **تحديث `app/src/main/java/com/example/core/CarStickerExporter.kt`** بإضافة `loadCairoTypeface()` لتحميل الأوزان الحقيقية (`500`, `700`, `800`) عبر `android.graphics.fonts.Font.Builder` على API 29+ مع Fallback آمن للأقدم.
7. **تحديث `app/src/main/java/com/example/core/InvoicePrintHelper.kt`** لتضمين `@font-face` من `file:///android_asset/fonts/cairo-variable.ttf` وإزالة `sans-serif`.
8. **تحديث `web-admin/styles.css`** بإزالة Google Fonts CDN و`'Inter'` وتعريف `@font-face` محلي و`--app-font-family: "Cairo", sans-serif` على `html, body, button, input, textarea, select, table, th, td`.
9. **تحديث `web-site/index.html` و `web-site/styles.css`** بإزالة روابط Google Fonts الخارجية و`"Tajawal"` واستبدالها بـ `preload` وتعريف `@font-face` محلي.

### الأوزان المفعّلة
| الوزن | القيمة |
|---|---:|
| ExtraLight | 200 |
| Light | 300 |
| Regular | 400 |
| Medium | 500 |
| SemiBold | 600 |
| Bold | 700 |
| ExtraBold | 800 |
| Black | 900 |

### مكونات تستخدم خطوطًا خاصة؟
- **لا توجد أي تعريفات خطوط نصية متعارضة** بعد التعديل (نتيجة الفحص الشامل: `0` مخالفات).
- أيقونات Material Icons تبقى بخطها المتخصص للأيقونات فقط كما هو مطلوب.

---

## 4. الأيقونة المتكيفة مع خلفية الهاتف (داكن/فاتح)

| الوضع | خلفية الهاتف | شكل أيقونة التطبيق | الملفات |
|---|---|---|---|
| **الوضع الفاتح (Default)** | بيضاء / فاتحة | **أيقونة سوداء** (`#0B0C10`) بقوس «ن» أبيض وصليب طوارئ أحمر (`#F42126`) | `res/drawable/ic_launcher_{background,foreground}.xml` + `res/mipmap-{mdpi..xxxhdpi}/ic_launcher{,_round}.png` |
| **الوضع الداكن (`-night`)** | سوداء / داكنة | **أيقونة بيضاء** (`#FFFFFF`) بقوس «ن» أسود وصليب طوارئ أحمر (`#F42126`) | `res/drawable-night/ic_launcher_{background,foreground}.xml` + `res/mipmap-night-{mdpi..xxxhdpi}/ic_launcher{,_round}.png` |
| **Material You (`<monochrome>`)** | تلقائي (Android 13+) | مسار Vector شفاف نقي يتلون تلقائيًا أبيض على الداكن وأسود على الفاتح | `res/drawable/ic_launcher_monochrome.xml` |
| **الشعار داخل التطبيق (`NagdaLogo.kt`)** | يتكيف تلقائيًا مع سمة الشاشة | أبيض على الواجهة الداكنة وأسود على الواجهة الفاتحة (رسم Vector حاد) | `app/src/main/java/com/example/ui/components/NagdaLogo.kt` |

- جميع ملفات `ic_launcher_round.png` مقصوصة دائريًا فعليًا بخلفية شفافة (`PNG32`) عبر جميع الكثافات الخمس.
- لا توجد ملفات `.webp` مكررة أو متعارضة.

---

## 5. نتائج البناء والاختبارات
- **فحص الخطوط المتعارضة (`grep`)**: لا توجد أي مراجع متبقية لـ Google Fonts CDN أو `Inter` أو `Tajawal` أو `sans-serif` أو `FontFamily.Default/SansSerif`.
- **`npm --prefix web-admin run check && npm --prefix web-site run check`**: **PASS**
- **`./gradlew :app:testDebugUnitTest --no-daemon`**: **BUILD SUCCESSFUL**
- **`compile_applet`**: **Build succeeded - the applet is compiled**
- **فحص بصري لملفات الأيقونة المولّدة (`xxxhdpi`)**: تم فحص الأيقونة السوداء والبيضاء والدائرية بصريًا وتأكيد نقائها وتماثلها مع الهوية المعتمدة.

---

## 6. شاشات يُوصى بمراجعتها بصريًا على جهاز فعلي
- شاشة تسجيل الدخول وOTP (`AuthOtpScreen`) والأرقام العربية/الإنجليزية داخل المربعات.
- استيكر السيارة المطبوع PDF/PNG (`CarStickerExporter`) والفاتورة المطبوعة عبر WebView (`InvoicePrintHelper`).
- شاشة اختيار الدور والشريط العلوي في الوضعين الداكن والفاتح للتأكد من تباين شعار `NagdaLogo`.
- أيقونة التطبيق على لانشر Android في الوضع الداكن والوضع الفاتح ووضع Themed Icons (Android 13+).
- لوحة الإدارة والموقع الرسمي للتحقق من تناسق الأوزان الحقيقية (200–900) بعد إزالة CDN.
