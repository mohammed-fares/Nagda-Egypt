# TESTING AND ACCEPTANCE PLAN — Nagda Egypt (نجدة مصر)

## 1. نتائج الاختبارات الفعلية المنفّذة في هذه الجلسة (2026-12-27)

### أ) اختبارات الوحدة للخادم (Node.js Test Runner) — **27/27 PASS**
الأمر:
```bash
node --test --test-reporter=spec functions/commandCenter.test.js functions/sosWorkflow.test.js functions/platformControl.test.js functions/simulationCenter.test.js
```
النتيجة: `tests 27 | pass 27 | fail 0 | skipped 0 | duration_ms 202.820326` (exit code 0).

- `commandCenter.test.js` (8): الكتالوج، التوجيه العربي، بوابات موافقة `OWNER`، آلة حالة المهام، منع أوامر التجسس.
- `platformControl.test.js` (8): تطبيع E.164، حالات SOS وقائمة الانتظار `WAITING`، التسعير الخادمي المجمّد، منع بيع المخزون بالسالب، عزل Sandbox.
- `simulationCenter.test.js` (7 — **جديد**): أختام عزل `SANDBOX`، حد `maxVirtualUsers`، آلة حالة الشخصيات الافتراضية، تغطية الـ 16 سيناريو، آلة حالة التصعيد والموافقات، عدم مساس `DEMO` بالمخزون/المالية، الإحصاءات المجهولة بدون PII.
- `sosWorkflow.test.js` (4): فلتر حجب الهواتف والروابط، إخفاء البيانات قبل التعيين، منع التعيين المزدوج، توليد OTP من 4 أرقام.

### ب) اختبارات قواعد أمان Firestore (Emulator على القاعدة المسمّاة) — **22/22 PASS**
الأمر:
```bash
npx --yes firebase-tools@15.38.1 emulators:exec --only firestore --project demo-no-project "FIRESTORE_EMULATOR_HOST=127.0.0.1:8085 node --test --test-reporter=spec firestore.test.js"
```
النتيجة: `tests 22 | pass 22 | fail 0 | skipped 0 | duration_ms 6668.625707` (exit code 0).  
شملت 20 اختباراً سابقاً + اختبارين جديدين يغطيان الـ 14 مجموعة الجديدة (`virtual_users`, `virtual_user_sessions`, `simulation_scenarios`, `simulation_schedules`, `simulation_events`, `simulation_audit_logs`, `merchant_demo_orders`, `technician_demo_jobs`, `customer_demo_requests`, `service_escalations`, `operations_assignments`, `operations_contact_logs`, `operations_notes`, `demand_gaps`).

### ج) فحص الصياغة والأمن الساكن — **PASS**
- `node --check` على جميع ملفات JS (23/23 OK).
- `npm --prefix web-admin run check && npm --prefix web-site run check` → exit code 0.
- `grep` الأمني → `NO_MATCHES_FOUND`.

### د) خط الأساس الموثّق لتطبيق Android (لم تُعدَّل ملفات Android في هذه الدفعة)
من جلسة التحقق السابقة الموثقة في `docs/FINAL_INTEGRATION_VERIFICATION_REPORT_AR.md`:
- `compile_applet` → `Build succeeded - the applet is compiled`.
- `./gradlew :app:testDebugUnitTest --no-daemon --console=plain` → **21/21 PASS** (7 suites: `ExampleRobolectricTest`, `ExampleUnitTest`, `NagdaCommandCenterTest`, `NagdaCoreUnitTest`, `NagdaIntegrationFlowTest`, `NagdaRobolectricTest`, `NagdaUnifiedFlowTest`).

## 2. اختبارات لم تُنفّذ بعد (غير مدّعى بنجاحها)
- `REQUIRES REAL DEVICE TEST`: دورة SOS حقيقية بين 3 أجهزة Android مستقلة (عميل، فني، تاجر) مع GPS وFCM حقيقيين.
- `BLOCKED BY EXTERNAL CONFIGURATION`: اختبارات تكامل Web Admin و Website مع خادم حي ومشروع Firebase منشور، واختبارات Webhooks الدفع (Paymob/InstaPay)، وOAuth لمنصات التواصل، ومرفقات Storage، والاتصال الصوتي VoIP.
- اختبارات الضغط والأداء على السحابة (`NOT IMPLEMENTED`).
