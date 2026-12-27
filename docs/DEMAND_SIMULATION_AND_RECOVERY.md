# DEMAND SIMULATION AND RECOVERY — Nagda Egypt (نجدة مصر)

## 1. الطلبات والمهام التدريبية (`DEMO` / `SIMULATED`)
منفّذة عبر `buildDemoOrderRecord` في `functions/simulationEngine.js` و `executeSimulationScenario` في `functions/simulationCenter.js`.
- **للتجار (`merchant_demo_orders`):** وسم إلزامي `demoLabel: "DEMO"`, `simulationTag: "SIMULATED"`.
- **للفنيين (`technician_demo_jobs`):** مهام تدريبية معزولة عن طلبات `sos_tickets` الحقيقية.
- **للعملاء الافتراضيين (`customer_demo_requests`):** طلبات اختبار معزولة تماماً.
- **ضمانات صارمة في الكود:**
  - `deductsRealInventory: false`
  - `issuesRealInvoice: false`
  - `accruesRealCommission: false`
  - `sendsRealFcm: false`
  - `isSimulation: true`, `environment: "SANDBOX"`, `realTransaction: false`.

## 2. الإحصاءات التاريخية المجمعة والمجهولة (`summarizeHistoricalStats`)
- تستثني تلقائياً أي سجل يحمل `isSimulation: true` أو `environment: "SANDBOX"`.
- تجرّد جميع البيانات الشخصية (لا أرقام هواتف أو أسماء أو إحداثيات دقيقة).
- تعيد `sourceType: "AGGREGATED_ANONYMIZED_HISTORICAL"` و `containsLiveOrders: false`.

## 3. تسجيل فجوات الطلب (`demand_gaps`)
- عند عدم توفر منتج أو فني، تُسجّل الحالة عبر Cloud Function `recordDemandGap` بالأنواع:
  - `PRODUCT_OUT_OF_STOCK`
  - `NO_TECHNICIAN_AVAILABLE`
  - `SERVICE_NOT_OFFERED`
- تحترم حالة موافقة العميل (`consentStatus`) عند طلب الإشعار عند عودة المنتج.

## 4. الحالة الفعلية
- محرك العزل + Cloud Functions + قواعد Firestore + واجهة Web Admin + اختبارات الوحدة والأمان: `IMPLEMENTED & VERIFIED`.
- عرض شاشة التدريب التفاعلية (DEMO) داخل تطبيقي الفني والتاجر على Android: `NOT IMPLEMENTED` (مؤجلة لمرحلة لاحقة لمنع أي لبس للمستخدم الحقيقي قبل مراجعة المنتج).
