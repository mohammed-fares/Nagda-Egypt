# توثيق تجربة وتطبيق التاجر — نجدة مصر
# Nagda Egypt — Merchant Experience Documentation

> **تنبيه معماري وحقيقة حرجة:** يعمل وضع التاجر كأحد الأوضاع الأربعة داخل تطبيق Android الموحد (`AppEdition.MERCHANT`). ورغم اكتمال البنية الخلفية وقواعد Firestore للتجار، **فإن شاشة `MerchantPosScreen.kt` الحالية غير موصولة بـ `NagdaRepository` أو `Cloud Functions`** وتعمل على بيانات أولية محلية في الذاكرة + `AiCatalogStore`.

## 1. الفرق الوظيفي بين التاجر والفني
| البُعد | الفني (`TECHNICIAN`) | التاجر (`MERCHANT`) |
|---|---|---|
| الدور التجاري | تنفيذ الصيانة والإنقاذ الميداني على الطريق | بيع قطع الغيار (جديد/استيراد) وإصدار عروض أسعار وفواتير POS |
| المستندات المطلوبة | هوية مهنية وتخصصات ومناطق تغطية | اسم المتجر، السجل التجاري، الرقم الضريبي (`ExtendedProfileStore`) |
| نقطة الاتصال في الخادم | `technician_profiles`, `sos_tickets`, `kyc_submissions` | `merchants/{id}/{products,orders,invoices}`, `inventory_ledger`, `merchant_uploads` |
| علاقة البيع | يستقبل بلاغات SOS ويطلب قطعًا من التجار | يستقبل طلبات بث القطع (`PartBroadcastRequest`) ويبيع عبر POS |

## 2. الملفات المفحوصة
- `app/src/main/java/com/example/ui/screens/MerchantPosScreen.kt` (533 سطرًا)
- `app/src/main/java/com/example/ui/components/MerchantTabs.kt` (1,385 سطرًا — يضم 4 تبويبات داخلية: الطلبات `0`، نقطة البيع `POS` `1`، المخزن الذكي `AI` `2`، المحفظة `3`)
- `app/src/main/java/com/example/data/AiCatalogStore.kt` (200 سطر — تخزين محلي)
- `app/src/main/java/com/example/data/ExtendedProfileStore.kt` (189 سطرًا — بيانات المتجر والسجل التجاري والرقم الضريبي محليًا)
- `app/src/main/java/com/example/core/InvoicePrintHelper.kt` (236 سطرًا — طباعة فاتورة ضريبية/كاشير عبر WebView بخط Cairo)
- `app/src/main/java/com/example/data/NagdaFunctionsClient.kt` (يحتوي على `createMerchantOrderAtomic`)
- `functions/platformControl.js` (`createMerchantOrderAtomic` + `inventory_ledger`)
- `firestore.rules:571-612, 717-745` (`merchants/{merchantId}`, `products`, `orders`, `invoices`, `inventory_ledger`, `merchant_uploads`)

## 3. مصفوفة الوظائف الفعلية (واجهة محلية مقابل Backend)

| الوظيفة | حالة الواجهة (`MerchantPosScreen`/`MerchantTabs`) | حالة الخادم (`functions/` + `firestore.rules`) | التقييم الصادق |
|---|---|---|---|
| تسجيل التاجر وملف المتجر (السجل/الضريبي) | محلي عبر `ExtendedProfileStore` | `merchants/{merchantId}` + `phone_identities` | **مكتمل جزئيًا (غير متزامن سحابيًا بالكامل)** |
| إدارة الكتالوج والمنتجات | محلي عبر `AiCatalogStore` | `merchants/{id}/products` (مختبر في `firestore.test.js`) | **منفصل: واجهة محلية + قواعد سحابية** |
| استيراد الكتالوج بالذكاء الاصطناعي والرد الذكي | يستدعي `NagdaAiService` (`gemini-4-hydrogen`) + منتقي الصور/الملفات (`PickVisualMedia`/Document Picker) | `merchant_uploads` في القواعد | **منفذ للتحليل بالذكاء الاصطناعي (التخزين محلي)** |
| استقبال طلبات القطع والرد بالسعر/الحالة | **بيانات ثابتة داخل `remember { mutableStateListOf(...) }`** (`req_101`, `req_102`, `req_103`) في `MerchantPosScreen.kt:109-139`! | `merchants/{id}/orders` + `createMerchantOrderAtomic` | **غير مربوط بين الواجهة والخادم (فجوة عالية الأولوية)** |
| حماية المخزون الذرية ودفتر `inventory_ledger` | لا يُستدعى من الشاشة | `createMerchantOrderAtomic` + `validateInventoryReservation` + `idempotencyKey` | **مكتمل ومختبر خادميًا فقط** |
| نقطة البيع POS وسلة البيع | تعمل محليًا في `MerchantTabs.kt` (`cart = mutableStateMapOf`) | لا تُرحَّل الفواتير تلقائيًا لـ `merchants/{id}/invoices` | **واجهة محلية + طباعة PDF/كاشير** |
| طباعة ومشاركة الفواتير الضريبية | `InvoicePrintHelper.kt` عبر Android `PrintManager` وخط Cairo Variable المحلي | `merchants/{id}/invoices` محمية للخادم فقط | **الطباعة منفذة / الحفظ السحابي غير مربوط بالواجهة** |
| محفظة التاجر والسحب | قراءة رصيد محلي `catalogStore.merchantBalanceEgp` | `walletTransactions` خادمي فقط (`PENDING_PAYOUT_PROVIDER`) | **منفصل (محلي في الشاشة / مؤمَّن على الخادم)** |
| تبديل العملة (`EGP` / `USD`) | يعمل عبر `currencyCode` و`formatMerchantMoney` | — | **منفذ بالكود** |
| تنبيهات الطلبات الحرجة (3 ثوانٍ فوق شاشة القفل) | موصوفة في `Models.kt:142-147` | غير مفعّل كـ Full-Screen Intent في `AndroidManifest.xml` | **غير منفذ فعليًا** |
| تقارير المبيعات الدورية | إحصائيات سريعة محلية | لا توجد شاشة تقارير سحابية للتاجر | **مكتمل جزئيًا** |

## 4. ما يلزم لإغلاق فجوة التاجر
1. تمرير `NagdaViewModel` / `NagdaRepository` إلى `MerchantPosScreen` في `MainActivity.kt:623-628`.
2. استبدال `requests` الثابتة (`req_101..103`) ببث Firestore حقيقي من `merchants/{uid}/orders` وطلبات القطع المرتبطة بـ `relatedTicketId`.
3. ربط زر تأكيد البيع/الخصم بدالة `NagdaFunctionsClient.createMerchantOrderAtomic` لضمان عدم البيع الزائد وتسجيل الحركة في `inventory_ledger`.
4. ربط إصدار الفواتير السحابي بمجموعة `merchants/{uid}/invoices` مع الاحتفاظ بالطباعة عبر `InvoicePrintHelper.kt`.
