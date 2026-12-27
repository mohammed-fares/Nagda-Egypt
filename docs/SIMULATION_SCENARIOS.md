# SIMULATION SCENARIOS — Nagda Egypt (نجدة مصر)

منفّذ في `functions/simulationEngine.js` (`validateScenarioSpec`) + `functions/simulationCenter.js` (`upsertSimulationScenario`, `executeSimulationScenario`).

## 1. أنواع السيناريوهات المدعومة (16/16)
1. `CUSTOMER_REGISTRATION`
2. `SERVICE_REQUEST`
3. `SOS_REQUEST`
4. `TECHNICIAN_MATCHING`
5. `TECHNICIAN_ACCEPTANCE`
6. `TECHNICIAN_REJECTION`
7. `MERCHANT_ORDER`
8. `PRODUCT_OUT_OF_STOCK`
9. `ORDER_CANCELLATION`
10. `CHAT_TEST`
11. `NOTIFICATION_TEST`
12. `ESCALATION_TEST`
13. `HIGH_DEMAND_TEST`
14. `LOW_SUPPLY_TEST`
15. `SYSTEM_FAILURE_TEST`
16. `ADMIN_WORKFLOW_TEST`

## 2. الجدولة وضوابط الأمان
- أنماط الجدولة المخزّنة في `simulation_schedules`: `INSTANT`, `SCHEDULED_AT`, `PERIODIC`, `CONDITIONAL`.
- كل سيناريو يحمل: `steps`, `limits` (مقيدة بـ `SANDBOX_LIMITS`), `autoStopOnLimitExceeded: true`, `autoStopOnSafetyFailure: true`.
- قبل تنفيذ أي سيناريو (`RUN`)، تفحص الدالة `system_settings/global_config.aiAgentsKillSwitch` وترفض التشغيل فوراً (`failed-precondition`) عند تفعيل الإيقاف الشامل.
- تُكتب النتائج **حصرياً** في `simulation_events`, `sandbox_events`, `simulation_audit_logs`، والسجلات التدريبية `merchant_demo_orders`, `technician_demo_jobs`, `customer_demo_requests`.

## 3. حدود التشغيل المجدول التلقائي
تخزين جداول `SCHEDULED_AT` و `PERIODIC` منفّذ في Firestore (`IMPLEMENTED & VERIFIED`)، بينما مشغّل Cron الخلفي (Cloud Scheduler) يتطلب تفعيل ونشر Functions على المشروع (`BLOCKED BY EXTERNAL CONFIGURATION`).
