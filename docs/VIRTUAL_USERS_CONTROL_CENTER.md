# VIRTUAL USERS CONTROL CENTER — Nagda Egypt (نجدة مصر)

منفّذ في `functions/simulationEngine.js` + `functions/simulationCenter.js` (`manageVirtualUserLifecycle`) + `web-admin/modules/simulationCenterUi.js`.

## 1. أنواع الشخصيات الافتراضية
- `CUSTOMER`, `TECHNICIAN`, `MERCHANT` مع سلوكيات: `NORMAL`, `BUSY`, `DELAYED`, `REJECT`, `OUT_OF_STOCK`, `HIGH_LOAD`, `OFFLINE`.
- التطبيقات المستهدفة: `CUSTOMER_APP`, `TECHNICIAN_APP`, `MERCHANT_APP`, `ADMIN_WEB`, `PUBLIC_WEB`.

## 2. الخصائص الإلزامية للعزل
كل شخصية افتراضية تحمل:
- `isSimulation: true`
- `environment: "SANDBOX"`
- `realTransaction: false`
- `simulationType`, `simulationSessionId`, `scenarioId`, `createdBy`, `correlationId`.

## 3. حالات الشخصية والأوامر المدعومة
- الحالات: `CREATED`, `ACTIVE`, `PAUSED`, `STOPPED`, `FAILED`, `COMPLETED`, `ARCHIVED` (ممنوع إعادة تفعيل `ARCHIVED`).
- الأوامر: `CREATE_VIRTUAL_USER`, `UPDATE_VIRTUAL_USER`, `ACTIVATE_VIRTUAL_USER`, `PAUSE_VIRTUAL_USER`, `RESUME_VIRTUAL_USER`, `STOP_VIRTUAL_USER`, `STOP_ALL_VIRTUAL_USERS`, `ARCHIVE_VIRTUAL_USER`.
- مستويات التحكم: فردي (`virtualUserId`)، جماعي (`virtualUserIds`)، حسب الدور/التطبيق/المنطقة/السيناريو (`filter`)، وإيقاف شامل مركزي (`STOP_ALL_VIRTUAL_USERS`) يفعّل `aiAgentsKillSwitch: true` في `system_settings/global_config`.

## 4. حدود الموارد (`SANDBOX_LIMITS`)
- `maxVirtualUsers`: 250
- `maxConcurrentSessions`: 50
- `maxDurationSec`: 3600
- `maxEventsPerRun`: 500
- `minIntervalMs`: 100 / `maxIntervalMs`: 60000

## 5. الحالة
- المحرك + Cloud Function + قواعد Firestore + اختبارات الوحدة والأمان + واجهة Web Admin: `IMPLEMENTED & VERIFIED`.
- التشغيل داخل تطبيقات Android لأغراض التدريب على أجهزة فعلية: `NOT IMPLEMENTED` (معزول عن الإنتاج بالكامل حالياً).
