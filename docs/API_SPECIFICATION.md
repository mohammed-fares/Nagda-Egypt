# API SPECIFICATION — Nagda Egypt (نجدة مصر)

جميع واجهات الخادم منفذة كـ **Firebase Cloud Functions v2 (`onCall` / `onRequest`)** في المنطقة `us-central1` على قاعدة البيانات `ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc`.

## 1. الدوال الأساسية (#1–8 — `functions/index.js`)
- `assignUserRole` (Admin/Super Admin): إصدار Custom Claims وتسجيل `audit_logs`.
- `reviewKycDocument` (Reviewer/Admin): اعتماد/رفض KYC.
- `transitionSosTicket`: انتقالات حالة `sos_tickets` مع منع التعيين المزدوج.
- `verifyArrivalAndReleaseDeposit`: التحقق من `secrets/arrival` OTP وتحرير العربون.
- `requestWalletWithdrawal`: تسجيل طلب سحب بحالة `PENDING_PAYOUT_PROVIDER`.
- `submitContactInquiry` (`onRequest`): استقبال رسائل الموقع الرسمي في `contact_inquiries`.
- `dispatchMarketingCampaign`: فحص جاهزية مزوّدي الإعلانات (Meta / Google / TikTok).

## 2. مركز القيادة والوكلاء (#9–19 — `functions/commandCenter.js`)
`bootstrapCommandCenter`, `submitExecutiveCommand`, `transitionWorkflowTask`, `decideApprovalRequest`, `upsertOrgUnit`, `sendDeviceCommand`, `updateRemoteConfig`, `createContentDraft`, `createRiskCase`, `getCommandCenterMetrics`, `checkSocialOAuthReadiness`.

## 3. دورة SOS والشات والمالية (#20–26 — `functions/sosWorkflow.js`)
`createSosTicket`, `getAvailableSosTickets`, `sendTicketMessage`, `submitKycSubmission`, `createPaymentIntent`, `issueInvoice`, `generateOperationalReport`.

## 4. التحكم المركزي بالمنصة (#27–35 — `functions/platformControl.js`)
`reservePhoneIdentity`, `updateTechnicianAvailability`, `createMerchantOrderAtomic`, `updateDispatchConfig`, `updatePricingConfig`, `updateBrandConfig`, `manageVirtualAccount`, `runSimulationScenario`, `getPlatformHealthSummary`.

## 5. مركز المحاكاة والتصعيد وفجوات الطلب (#36–41 — `functions/simulationCenter.js` — جديدة)
| الدالة | الصلاحية | المدخلات الرئيسية | المخرجات / الأثر |
|---|---|---|---|
| `manageVirtualUserLifecycle` | Ops / Admin | `command`, `virtualUserId`/`virtualUserIds`/`filter`, `displayName`, `simulationRole`, `targetApplication`, `simulationProfile`, `testRegion` | تدير دورة حياة `virtual_users` وتدعم `STOP_ALL_VIRTUAL_USERS` (تفعيل Kill-Switch) |
| `upsertSimulationScenario` | Ops / Admin | `name`, `scenarioType` (16 نوعاً), `scheduleMode`, `region`, `maxUsers`, `durationSec`, `steps` | تحفظ السيناريو في `simulation_scenarios` والجدولة في `simulation_schedules` |
| `executeSimulationScenario` | Ops / Admin | `scenarioId`, `action` (`RUN`/`STOP`) | تنفّذ داخل `SANDBOX` فقط وتحترم Kill-Switch وتولّد سجلات `DEMO` معزولة |
| `manageServiceEscalation` | Ops / Admin | `action` (`CREATE`/`ASSIGN`/`UPDATE_STATUS`/`LOG_CONTACT`/`ADD_NOTE`/`LOG_LOCATION_ACCESS`/`RESOLVE`/`CLOSE`) | تدير `service_escalations` وسجلات التواصل بموافقة وتدقيق الموقع |
| `recordDemandGap` | Signed-in | `gapType`, `itemOrService`, `district`, `alternativesSuggested`, `consentStatus` | تسجّل فجوة الطلب في `demand_gaps` دون اختلاق طلبات حقيقية |
| `getSimulationDashboardSummary` | Ops / Admin | — | تعيد `realProduction` منفصلة تماماً عن `sandboxSimulation` و `historicalAggregated` |

## ملاحظة حول مسارات REST التصميمية
المسارات المقترحة في Blueprint (`/api/v1/...`) ممثّلة حالياً مباشرة عبر `httpsCallable` Cloud Functions لتفادي تكرار الطبقات وضمان تحقق Firebase Auth Token تلقائياً.
