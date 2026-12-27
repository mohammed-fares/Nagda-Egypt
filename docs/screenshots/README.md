# جرد الصور والأصول البصرية — نجدة مصر

> **إقرار شفافية إلزامي:** لا تتوفر بيئة Android Emulator أو ADB أو أجهزة حقيقية أو متصفح تفاعلي لالتقاط Screenshots حية داخل حاوية التطوير الحالية. لذلك **لا يحتوي هذا المجلد على صور شاشة تخيلية أو مصطنعة**، وإنما يوثّق الأصول البصرية الحقيقية الموجودة فعليًا داخل المستودع وما يلزم لالتقاط صور الشاشة الفعلية لاحقًا.

## 1. الأصول البصرية الحقيقية الموجودة في المستودع

| المسار | النوع | الوصف الصادق |
|---|---|---|
| `app/src/main/res/drawable/ic_nagda_fg.jpg` | أصل شعار مرجعي (48 KB) | الشعار الأسود القديم بقوس «ن» أبيض وصليب طوارئ أحمر (JPEG). |
| `app/src/main/res/drawable/ic_launcher_foreground.xml` | Vector Drawable | أيقونة التطبيق في الوضع الفاتح (قوس أبيض + صليب أحمر على خلفية سوداء). |
| `app/src/main/res/drawable/ic_launcher_background.xml` | Vector Drawable | خلفية أيقونة التطبيق في الوضع الفاتح (`#0B0C10`). |
| `app/src/main/res/drawable-night/ic_launcher_foreground.xml` | Vector Drawable | أيقونة التطبيق في الوضع الداكن (قوس أسود + صليب أحمر على خلفية بيضاء). |
| `app/src/main/res/drawable-night/ic_launcher_background.xml` | Vector Drawable | خلفية أيقونة التطبيق في الوضع الداكن (`#FFFFFF`). |
| `app/src/main/res/drawable/ic_launcher_monochrome.xml` | Vector Drawable | أيقونة Material You الأحادية الشفافة لـ Android 13+. |
| `app/src/main/res/mipmap-{mdpi..xxxhdpi}/ic_launcher{,_round}.png` | PNG فعلي مولّد | الأيقونة السوداء لجميع الكثافات الخمس (المربعة والدائرية). |
| `app/src/main/res/mipmap-night-{mdpi..xxxhdpi}/ic_launcher{,_round}.png` | PNG فعلي مولّد | الأيقونة البيضاء لجميع الكثافات الخمس (المربعة والدائرية). |
| `app/src/main/res/drawable/img_cairo_hero.jpg` | صورة توضيحية مدمجة (736 KB) | خلفية/صورة بطولية للقاهرة داخل التطبيق. |
| `app/src/main/res/drawable/img_partner_garage.jpg` | صورة توضيحية مدمجة (790 KB) | صورة توضيحية لورشة/شريك صيانة. |
| `app/src/main/res/drawable/img_scooter_tech.jpg` | صورة توضيحية مدمجة (914 KB) | صورة توضيحية لفني إنقاذ متنقل. |
| `public/assets/aistudio/*.jpg` | صور مرفقات ومراجع تصميم (24+ صورة) | صور مرفقة من المالك أثناء مراحل التصميم واقتراحات الشعار والواجهات — **ليست Screenshots تشغيلية**. |
| `public/assets/aistudio/Auto_Parts_Master_Architecture_Blueprint-v5_e9b0f444.pdf` | مستند مرجعي (485 KB) | مخطط معماري مرجعي لقطع الغيار. |

## 2. لقطات الشاشة (Screenshots) المطلوب التقاطها على جهاز فعلي / متصفح

عند تشغيل التطبيق على جهازين Android فعليين واستضافة لوحة الإدارة والموقع، يجب التقاط الصور التالية وحفظها في هذا المجلد:
1. `01_onboarding_role_selection.png` — شاشة اختيار الوضع (`CUSTOMER / TECHNICIAN / MERCHANT / ADMIN`).
2. `02_auth_otp_social.png` — شاشة تسجيل الدخول وOTP والوضع المعاين.
3. `03_customer_sos_light_dark.png` — شاشة الاستغاثة (`CustomerSosScreen`) بالوضعين الفاتح والداكن.
4. `04_customer_smart_diagnosis_qr.png` — التشخيص الذكي واستيكر السيارة QR.
5. `05_technician_jobs_kyc.png` — شاشة الفني (`TechnicianProScreen`) وإدارة الطلبات وKYC والمحفظة.
6. `06_merchant_pos_catalog.png` — شاشة التاجر (`MerchantPosScreen`) ونقطة البيع POS والفاتورة الضريبية.
7. `07_in_app_control_panel.png` — لوحة العمليات الداخلية (`ControlPanelScreen`).
8. `08_web_admin_command_center.png` — لوحة الإدارة `web-admin/` (مع وضع Offline ووضع Live).
9. `09_web_site_desktop_mobile.png` — الموقع الرسمي `web-site/` على سطح المكتب والهاتف.
10. `10_launcher_icon_light_dark.png` — أيقونة التطبيق على شاشة الهاتف الرئيسية بالوضعين الفاتح والداكن.
