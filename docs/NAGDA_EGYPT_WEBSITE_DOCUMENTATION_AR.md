# توثيق الموقع الإلكتروني الرسمي — نجدة مصر
# Nagda Egypt — Official Website Documentation

## 1. جرد الملفات الفعلية (`web-site/`)
- `web-site/index.html` (165 سطرًا بعد إزالة روابط Google Fonts وإضافة `preload` للخط المحلي)
- `web-site/styles.css` (68 سطرًا بعد إضافة `@font-face` لـ Cairo Variable المحلي)
- `web-site/app.js` (58 سطرًا)
- `web-site/fonts/cairo-variable.ttf` (599,548 بايت — عربي+لاتيني 200–900)
- `web-site/package.json` (`npm run check` → `node --check app.js`)
- `web-site/README.md` (6 أسطر)

## 2. طبيعة الموقع الحالية: **موقع تعريفي ثابت (Static Brochure Site) + نموذج تواصل**

| الميزة | الحالة الفعلية في `web-site/` |
|---|---|
| الصفحة الرئيسية والهوية البصرية (AR/EN RTL/LTR) | **منفذة** (زر تبديل اللغة `#lang-btn`) |
| قسم الخدمات الرئيسية (SOS، فنيون، سوق قطع الغيار) | **منفذ** (محتوى تعريفي ثابت) |
| قسم «كيف يعمل» (4 خطوات) | **منفذ** |
| قسم الانضمام كفني أو تاجر | **منفذ** (يوجه إلى نموذج `#contact`) |
| قسم تحميل التطبيق | **صادق**: يعرض شارة `Google Play — قريباً` + رابط بوابة الإدارة `https://admin.nagda-egypt.com` |
| قسم الأسئلة الشائعة (FAQ) | **منفذ** (`<details>` ثابتة: عنصران فقط حول OTP والسحب) |
| نموذج التواصل (`#contact-form`) | **مربوط بالكود** بنقطة `window.NAGDA_CONTACT_ENDPOINT` (`submitContactInquiry`)، وعند غيابها يعرض رسالة توضيحية صريحة |
| الخط الموحد Cairo Variable (بدون CDN) | **منفذ** (`./fonts/cairo-variable.ttf`) |
| الاستجابة للهواتف | **منفذة** (`@media (max-width: 820px)`) |
| Open Graph (`og:title`, `og:description`, `og:type`) | **منفذة** |
| تسجيل الدخول أو حساب المستخدم | **غير منفذ** |
| تتبع طلبات SOS أو عرض الفنيين/التجار الحقيقي | **غير منفذ** |
| المقالات / نظام CMS | **غير منفذ في `web-site/`** |
| محرك البحث الذكي AR/EN | **غير منفذ في `web-site/`** |
| `robots.txt` و`sitemap.xml` | **غير موجودين داخل `web-site/`** |
| البيانات المنظمة Schema.org JSON-LD و`canonical` و`hreflang` | **غير موجودة في `web-site/index.html`** |
| إعداد Firebase Hosting / Rewrite / DNS | **غير موجود** (لا يوجد قسم `hosting` في `firebase.json`) |

## 3. ما يلزم لتشغيل الموقع رسميًا
1. إضافة قسم `hosting` إلى `firebase.json` (أو نشره عبر Cloudflare Pages/Vercel) وربط النطاق `nagda-egypt.com`.
2. نشر دالة `submitContactInquiry` وتعيين `window.NAGDA_CONTACT_ENDPOINT`.
3. إضافة `robots.txt` و`sitemap.xml` و`canonical`/`hreflang`/JSON-LD وربط المقالات والبحث الذكي (`growthHub.js` بعد تصديره واختباره).
4. استبدال شارة `Google Play — قريباً` بالرابط الفعلي بعد اجتياز مراجعة المتجر وتوقيع الإصدار.
