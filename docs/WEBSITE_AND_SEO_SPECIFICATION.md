# WEBSITE AND SEO SPECIFICATION — Nagda Egypt (نجدة مصر)

**المسار:** `web-site/`  
**الخط المعتمد:** Cairo (`web-site/fonts/cairo-variable.ttf`).

## 1. ما تم تنفيذه والتحقق منه محلياً
- `web-site/index.html`:
  - لغة عربية (`dir="rtl"`) مع تبديل فوري إلى الإنجليزية (`EN`).
  - أقسام: الرئيسية، الخدمات، كيف يعمل، انضم إلينا، التحميل، الأسئلة الشائعة، التواصل، الخصوصية والشروط.
  - وسوم SEO محسّنة: `<meta name="description">`, `<meta name="robots" content="index, follow">`, `<link rel="canonical" href="https://nagda-egypt.com/">`, Open Graph (`og:title`, `og:description`, `og:type`, `og:locale`, `og:url`), Twitter Card.
  - بيانات منظمة JSON-LD (`@type: EmergencyService`) بدون أي تقييمات أو عناوين وهمية.
- `web-site/robots.txt`: يسمح بالفهرسة ويحجب `/admin/` و `/sandbox/` ويربط خريطة الموقع.
- `web-site/sitemap.xml`: يشمل جميع الروابط الأساسية في الصفحة الحالية.
- `web-site/app.js`: نموذج التواصل يتصل بنقطة `window.NAGDA_CONTACT_ENDPOINT` (`submitContactInquiry`) ويعرض رسالة صادقة عند عدم تفعيل النقطة بعد.

## 2. الفجوات والمتطلبات الخارجية
- **صفحات مستقلة لكل خدمة/منطقة/مقال (CMS العام):** `NOT IMPLEMENTED` (حالياً صفحة رئيسية موحدة متعددة الأقسام).
- **نشر Hosting وربط النطاق `nagda-egypt.com` و `submitContactInquiry`:** `BLOCKED BY EXTERNAL CONFIGURATION`.
- **Google Search Console وقياس أداء البحث:** `BLOCKED BY EXTERNAL CONFIGURATION`.
