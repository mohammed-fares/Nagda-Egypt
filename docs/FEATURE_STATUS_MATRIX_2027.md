# Nagda Egypt (نجدة مصر) — Official Product Identity, Capability Specification & Evidence-Based Feature Status Matrix (2027)

**Date:** 2026-12-31  
**App Name (EN):** Nagda Egypt — Smart Roadside Assistance & Mobility Platform  
**App Name (AR):** نجدة مصر — المنظومة الذكية للصيانة السريعة وخدمات السيارات  
**Repository:** `https://github.com/mohammed-fares/Nagda-Egypt`  
**Android `applicationId`:** `com.aistudio.nagdaegypt.kqrzm`  
**Android App Label (`strings.xml` / `metadata.json`):** `نجدة مصر`  
**Current Overall Commercial Status:** **NOT COMMERCIALLY READY** *(code-strong foundation with verified backend unit, parity & rules tests; blocked on Firebase project/database alignment, live WhatsApp Business & Paymob Sandbox secrets, real two-device SOS QA, OWNER decision on `.github/workflows/ci.yml:28`, and missing live `web-admin/firebase-config.js` / `my-upload-key.jks`).*

---

## 1. Verified Counts vs. Target Policy Specification

| Dimension | Policy Target | Verified in Source Code | Source Proof |
| --- | --- | --- | --- |
| Executive Admin Dashboard Modules | 15 modules (+ SLA Center) | **19 navigation views** | `web-admin/modules/i18n.js` (added Module #19 `sla`: `Technician SLA, Penalties & Customer Compensation`) |
| RBAC Roles | 15 roles | **16 roles** | `firestore.rules:77-84` (`isAllowedStaffRole`) & `web-admin/modules/catalog.js:73-90` (`rbacMatrix`) — includes `CONTENT_MANAGER` |
| Cloud Functions Exports | Unified backend API | **56 exported functions** (+ 2 unexported modules: `growthEngine.js`, `growthHub.js`) | `functions/index.js` (includes `#54 requestWhatsAppAuthOtp`, `#55 verifyWhatsAppAuthOtp`, `#56 completeAccountProfileAfterAuth`) |
| Firestore Rules Emulator Tests | 20+ tests | **24/24 PASS** (`22910.04ms`, exit `0`) | `firestore.test.js` (`firestore.rules` unchanged) |
| Cloud Functions Unit & Parity Tests | Automated logic tests | **54/54 PASS** (`751.10ms`, exit `0`) | 7 suites incl. `phase3Integration.test.js` & `authRepair.test.js` |
| JS Syntax & Web Check Scripts | CI verified | **36/36 OK** + `web-admin` (`9/9`) & `web-site` `npm run check` exit `0` | `functions/*.js`, `firestore.test.js`, `web-admin/`, `web-site/` |
| Android Main Kotlin Files | Unified Android app | **59 `.kt` files**, **8 JVM test suites** | `compile_applet` succeeded + `:app:testDebugUnitTest` BUILD SUCCESSFUL (`NagdaAuthRepairTest`) |
| Static Security Grep | No anonymous auth / leaked secrets | **Clean on production code** *(Email/Password explicitly OWNER-authorized in `ci.yml:28`)* | Scanned `app/src`, `functions`, `web-admin`, `web-site` |
| Firebase Project Alignment | `com-nagda-egypt` / `(default)` | **MISMATCH (documented, untouched):** `gen-lang-client-0208522307` / `ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc` | `app/google-services.json`, `firebase.json`, `firebase_applet_config.xml`, `.firebaserc.example` |

---

## 2. Executive Summary Matrix (Five Mandatory Components)

| Component | Feature | Status | Evidence | Remaining Work |
| --- | --- | --- | --- | --- |
| Customer | 4-method independent auth (WhatsApp, Email, Google, Apple) | IN PROGRESS | `AuthOtpScreen.kt`, `AuthHelper.kt`, `AuthValidation.kt`, `whatsappAuth.js`, `authRepair.test.js`, `NagdaAuthRepairTest.kt` | Enable Email/Apple in Firebase Console, add Meta WhatsApp secrets, deploy #54–#56 to Staging & run real-device QA |
| Customer | SOS request creation (server deposit) | IN PROGRESS | `CustomerSosScreen.kt`, `NagdaFunctionsClient.kt:14`, `sosWorkflow.js`, 30/30 unit tests | Live 2-device QA & Firebase project alignment |
| Customer | AI fault diagnosis (Firebase AI Logic) | IN PROGRESS | `AiService.kt:76` (`gemini-4-hydrogen` / `gemini-3.5-flash-lite`), `AppCheckHelper.kt` | Switch release App Check to Play Integrity & verify live quota/prompt QA |
| Customer | Payments & invoices | IN PROGRESS | `sosWorkflow.js`, `paymobClient.js`, `paymobWebhook` (`#52`), `phase3Integration.test.js` | Provision Paymob Sandbox secrets & run live webhook E2E |
| Customer | Live GPS tracking | IN PROGRESS | `LocationHelper.kt` (`getLastKnownLocation` only) | Enable `play.services.location` (`app/build.gradle.kts:126`) & live tracking |
| Technician | KYC submission & review | IN PROGRESS | `NagdaFunctionsClient.kt:87`, `firestore.rules`, `storage.rules` (Phase 3), `firestore.test.js` | Deploy `storage.rules` & live Staging review test |
| Technician | SOS inbox, acceptance & OTP lockout | IN PROGRESS | `TechnicianProScreen.kt`, `sosWorkflow.js`, `NagdaFunctionsClient.kt`, `sosWorkflow.test.js` | Live 2-device Android QA (`UNTESTED` — no hardware/ADB) |
| Technician | Wallet & withdrawals | IN PROGRESS | `functions/index.js:634` (`requestWalletWithdrawal`), `NagdaFunctionsClient.kt`, `firestore.test.js` | Integrate live PSP payout provider (Paymob/InstaPay) |
| Merchant | Catalog, POS & atomic orders | IN PROGRESS | `MerchantPosScreen.kt`, `MerchantTabs.kt`, `NagdaFunctionsClient.kt:153`, `firestore.test.js` | Live Staging QA on multi-item stock reservation & invoice sync |
| Merchant | Multi-branch, suppliers, POs & returns | PLANNED | Not implemented in Android or Cloud Functions | Design schema, Cloud Functions, rules, and UI |
| Admin | 19-module Command Center UI & 16-role RBAC | IN PROGRESS | `web-admin/` (`9/9` checks OK, `slaCenterUi.js` live form), `phase3Integration.test.js` parity PASS | Add live `web-admin/firebase-config.js` & verify real-time Firestore views |
| Admin | CSV/PDF reporting & server reports | IN PROGRESS | `exportUtils.js` (CSV BOM + `window.print()`), `firestore.test.js` test #23 | Add native `.xlsx`/server PDF generator if required |
| Admin | Server-side Gemini AI command routing | PLANNED | `NO_FUNCTIONS_AI` in `functions/*.js` (currently rule/keyword routing in `commandEngine.js`) | Integrate server-side Gemini/Vertex with App Check & approval gates |
| Admin | Simulation Center & Virtual Users | IN PROGRESS | `simulationCenter.js`, `simulationCenterUi.js`, `simulationCenter.test.js`, `firestore.test.js` | Add Cloud Scheduler automation & live Staging run |
| Website | Bilingual SEO landing site | IN PROGRESS | `web-site/index.html`, `robots.txt`, `sitemap.xml`, `npm run check` exit `0` | Deploy to production domain (`nagda-egypt.com`) & verify live SSL |
| Website | Contact & onboarding backend form | IN PROGRESS | `web-site/app.js:1`, `functions/index.js:727` (`submitContactInquiry`) | Set live `window.NAGDA_CONTACT_ENDPOINT` after deploying Functions |
| Website | Full Help Center / live CMS / Play link | PLANNED | `web-site/index.html:134` shows "Coming Soon"; static FAQ only | Build CMS-backed Help Center, sign AAB (`my-upload-key.jks`), publish Play URL |

---

## 3. Detailed Evidence-Based Capability Matrix

### A. Customer Android Application

| Feature ID | Component | Feature name | Status | Source files | Backend integration | Security validation | Tests | Evidence | Remaining work | Dependencies |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| CUS-01 | Customer | Authentication & phone reservation | IN PROGRESS | `AuthScreen.kt`, `AuthOtpScreen.kt`, `AuthHelper.kt`, `NagdaFunctionsClient.kt:122` | Verified in code (`reservePhoneIdentity`) | Verified (`firestore.test.js` `phone_identities`, no anonymous auth) | `platformControl.test.js` | Grep clean (`NO_MATCHES_FOUND`); rules test PASS | Real-device Google Sign-In & Staging verification | `com-nagda-egypt` config |
| CUS-02 | Customer | Vehicle profiles & QR car sticker | IN PROGRESS | `GarageHubScreen.kt`, `CarStickerComponents.kt`, `CarStickerExporter.kt`, `VehiclePrivacyStore.kt` | Partial (local + Firestore rules) | Partial | Prior Android JVM baseline | Files verified on disk | Verify cross-device sync & cloud sticker alert flow | Staging Firestore |
| CUS-03 | Customer | Real-time SOS request creation | IN PROGRESS | `CustomerSosScreen.kt`, `NagdaFunctionsClient.kt:14`, `functions/sosWorkflow.js` | Verified in code (server-derived deposit, FCM fan-out) | Verified (`firestore.test.js` OTP isolation; Phase 2 server deposit fix) | `sosWorkflow.test.js` (30/30 suite PASS) | Phase 2 hardening & test logs | Two-device live QA against Staging | FCM + Staging deploy |
| CUS-04 | Customer | GPS location validation & live tracking | IN PROGRESS | `LocationHelper.kt`, `app/build.gradle.kts:126` | Missing live stream | Partial (pre-assignment GPS redacted server-side) | `sosWorkflow.test.js` redaction test | `play.services.location` commented out | Enable fused location provider & foreground consent | Android permissions review |
| CUS-05 | Customer | AI fault diagnosis (AR/EN) | IN PROGRESS | `AiService.kt:41-130`, `SmartDiagnosisScreen.kt`, `AppCheckHelper.kt` | Partial (client Firebase AI Logic, no server proxy) | Partial (`RecaptchaAppCheckProviderFactory` in release) | Prior JVM baseline | `Firebase.ai.generativeModel` verified | Add Play Integrity App Check, test live image/audio/prompt safety | Firebase AI Logic quota |
| CUS-06 | Customer | Technician dispatch & waitlist | IN PROGRESS | `SosDispatchCountdown.kt`, `functions/sosWorkflow.js`, `functions/platformControl.js` | Verified in code | Verified (`active_sos_locks` & `sos_waitlist` rules PASS) | `platformControl.test.js`, `firestore.test.js` | Tests PASS | Real multi-user load & timeout QA | Staging Cloud Functions |
| CUS-07 | Customer | Secure in-ticket chat | IN PROGRESS | `ChatInboxScreen.kt`, `ChatComponents.kt`, `NagdaFunctionsClient.kt:72`, `sosEngine.js` | Verified in code (`sendTicketMessage`) | Verified (owner+assigned tech only; anti-fraud regex masks phones/URLs) | `sosWorkflow.test.js`, `firestore.test.js` test #14 | Tests PASS | Real-device two-way latency & notification test | Live FCM |
| CUS-08 | Customer | Arrival OTP isolation & lockout | IN PROGRESS | `functions/index.js:499`, `functions/sosEngine.js:78`, `firestore.rules` | Verified in code | Verified (`secrets/arrival` isolated; 5-attempt lockout added Phase 2) | `sosWorkflow.test.js`, `firestore.test.js` test #6 | Phase 2 lockout unit test PASS | Real two-device OTP test & retire legacy `finance.arrivalOtp` fallback | Staging deploy |
| CUS-09 | Customer | Transparent pricing & server snapshot | IN PROGRESS | `functions/platformEngine.js`, `functions/sosWorkflow.js` | Verified in code | Verified (client deposit ignored) | `platformControl.test.js` | Tests PASS | Owner review of live district multipliers | Admin `firebase-config.js` |
| CUS-10 | Customer | Payments & digital invoices | IN PROGRESS | `functions/sosWorkflow.js` (`createPaymentIntent`, `issueInvoice`), `NagdaFunctionsClient.kt:104` | Partial (`createPaymentIntent` not yet wired in Android!) | Verified (owner check, server amount, idempotency, locked VAT) | `sosWorkflow.test.js` (Phase 2 tests PASS) | Unit tests PASS | Wire `createPaymentIntent` in Android; add Paymob HMAC webhooks | Paymob credentials |
| CUS-11 | Customer | Service history, ratings & complaints | IN PROGRESS | `ProfileScreen.kt`, `AccountExtrasComponents.kt`, `AcceptedSosManagementScreen.kt` | Partial | Partial | Prior Android baseline | Screens verified on disk | End-to-end dispute/complaint escalation test | Staging Firestore |
| CUS-12 | Customer | Spare-parts marketplace browsing | IN PROGRESS | `SparePartsLookupDialog.kt`, `NagdaRepository.kt`, `merchants/{id}/products` | Partial | Verified (`firestore.test.js` merchant ownership) | `firestore.test.js` | Rules PASS | Verify search, compatibility filters & customer checkout | Merchant catalog data |
| CUS-13 | Customer | Push notifications (FCM) | IN PROGRESS | `NagdaMessagingService.kt`, `functions/index.js:699` (`registerDeviceToken`) | Partial (`registerDeviceToken` callable not called in `app/src/main/java/`) | Verified (`devices` owner scoping in `firestore.test.js`) | `firestore.test.js` test #7 | Rules PASS | Wire `registerDeviceToken` into Android login/token refresh | Real Android device + FCM |
| CUS-14 | Customer | OBD-II Bluetooth diagnostics | IN PROGRESS | `ObdBluetoothHelper.kt`, `ObdAndSearchComponents.kt`, `AndroidManifest.xml:25` | N/A (local hardware) | Partial (`BLUETOOTH_CONNECT` declared) | Prior Android baseline | Code verified on disk | Physical ELM327 Bluetooth hardware verification | Test hardware |

### B. Technician Android Application

| Feature ID | Component | Feature name | Status | Source files | Backend integration | Security validation | Tests | Evidence | Remaining work | Dependencies |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| TEC-01 | Technician | Registration & KYC submission | IN PROGRESS | `RoleSelectionScreen.kt`, `NagdaFunctionsClient.kt:87`, `functions/sosWorkflow.js` | Verified in code (`submitKycSubmission`) | Verified (`UNDER_REVIEW` only; blocks self-approval) | `firestore.test.js` test #15 | Rules PASS | Add `storage.rules` for KYC images/docs & live reviewer flow | `storage.rules` |
| TEC-02 | Technician | Availability heartbeat management | IN PROGRESS | `TechnicianProScreen.kt`, `NagdaFunctionsClient.kt:136` | Verified in code (`updateTechnicianAvailability`) | Verified | `platformControl.test.js` | Unit test PASS | Verify heartbeat staleness expiry in live Staging | Staging Cloud Functions |
| TEC-03 | Technician | Real-time SOS notifications & redacted inbox | IN PROGRESS | `sosWorkflow.js` (`createSosTicket` FCM fan-out, `getAvailableSosTickets`) | Partial (`getAvailableSosTickets` not yet wired in `NagdaFunctionsClient.kt`!) | Verified (pre-assignment hides phone/exact GPS) | `sosWorkflow.test.js` | Unit test PASS | Wire `getAvailableSosTickets` & `registerDeviceToken` on Android | Live FCM + 2 devices |
| TEC-04 | Technician | Job acceptance, rejection & double-assign guard | IN PROGRESS | `AcceptedSosManagementScreen.kt`, `NagdaFunctionsClient.kt:46`, `sosEngine.js:66` | Verified in code (`transitionSosTicket`) | Verified | `sosWorkflow.test.js` | Tests PASS | Real concurrent two-technician race test | Staging deploy |
| TEC-05 | Technician | GPS navigation to customer | PLANNED | No live turn-by-turn or continuous tracking SDK | Missing | N/A | None | `LocationHelper.kt` uses `getLastKnownLocation` only | Enable `play.services.location` + external/in-app Maps navigation | Maps/location SDK |
| TEC-06 | Technician | Arrival OTP verification & deposit release | IN PROGRESS | `NagdaFunctionsClient.kt:59`, `functions/index.js:499` | Verified in code | Verified (5-attempt lockout + `ARRIVAL_OTP_LOCKED` audit) | `sosWorkflow.test.js` | Phase 2 tests PASS | Real two-device OTP QA | Staging deploy |
| TEC-07 | Technician | Service reports & digital invoices | IN PROGRESS | `NagdaFunctionsClient.kt:104`, `InvoicePrintHelper.kt`, `sosWorkflow.js` | Verified in code (`issueInvoice`) | Verified (txn + status guard + locked VAT + dedup) | `sosWorkflow.test.js` | Phase 2 tests PASS | End-to-end receipt sync QA with Customer app | Staging deploy |
| TEC-08 | Technician | Earnings, commissions, wallet & withdrawals | IN PROGRESS | `functions/index.js:634` (`requestWalletWithdrawal`) | Partial (not wired in `NagdaFunctionsClient.kt`!) | Verified (server-only `walletTransactions` writes) | `firestore.test.js` test #5 | Rules PASS | Wire withdrawal callable on Android & add live PSP payout webhook | Paymob/InstaPay |
| TEC-09 | Technician | Performance analytics dashboard | PLANNED | No dedicated technician analytics backend | Missing | N/A | None | No analytics callable found for tech role | Build technician KPI aggregation & UI | Completed live tickets |

### C. Merchant Android Application

| Feature ID | Component | Feature name | Status | Source files | Backend integration | Security validation | Tests | Evidence | Remaining work | Dependencies |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| MER-01 | Merchant | Registration & KYC verification | IN PROGRESS | `RoleSelectionScreen.kt`, `NagdaFunctionsClient.kt:87`, `firestore.rules` | Verified in code | Verified | `firestore.test.js` | Rules PASS | Add `storage.rules` & live verification test | `storage.rules` |
| MER-02 | Merchant | Spare-parts catalog & AI catalog import | IN PROGRESS | `MerchantTabs.kt`, `AiService.kt:316`, `firestore.rules:202` | Partial | Verified (`firestore.test.js` test #8) | `firestore.test.js` | Rules PASS | Verify AI import accuracy & compatibility taxonomy | Firebase AI Logic |
| MER-03 | Merchant | Atomic inventory management & ledger | IN PROGRESS | `NagdaFunctionsClient.kt:153`, `functions/platformControl.js`, `firestore.rules` | Verified in code (`createMerchantOrderAtomic`) | Verified (`inventory_ledger` server-written) | `platformControl.test.js`, `firestore.test.js` test #18 | Tests PASS | Multi-item cart & low-stock alerts QA | Staging deploy |
| MER-04 | Merchant | POS & printable invoices | IN PROGRESS | `MerchantPosScreen.kt`, `InvoicePrintHelper.kt` | Partial (local print/share + atomic orders) | Verified | Prior Android baseline | Screens verified | Verify thermal/PDF print parity & tax invoice compliance | Real merchant device |
| MER-05 | Merchant | Multi-branch inventory | PLANNED | Not present in repo | Missing | Missing | None | Confirmed absent in `app/src` & `functions` | Schema, rules, Cloud Functions, UI | Core merchant v1 QA |
| MER-06 | Merchant | Supplier management & purchase orders | PLANNED | Not present in repo | Missing | Missing | None | Confirmed absent in `app/src` & `functions` | Schema, rules, Cloud Functions, UI | Multi-branch schema |
| MER-07 | Merchant | Returns, warranties & net profit reports | PLANNED | Not present in repo | Missing | Missing | None | Confirmed absent in `app/src` & `functions` | Refund/warranty ledger, Cloud Functions, BI reports | Live PSP refunds |

### D. Executive Administration Dashboard (`web-admin/`)

| Feature ID | Component | Feature name | Status | Source files | Backend integration | Security validation | Tests | Evidence | Remaining work | Dependencies |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| ADM-01 | Admin | 18-module command center UI shell | IN PROGRESS | `web-admin/index.html`, `app.js`, `modules/i18n.js`, `modules/platformControls.js`, `modules/simulationCenterUi.js` | Partial (`firebase-config.js` missing — offline preview only) | Verified rules coverage | `npm --prefix web-admin run check` (`8/8` OK) | Syntax checks pass | Provision `web-admin/firebase-config.js` & verify live Firestore reads | Staging Firebase web app |
| ADM-02 | Admin | 16-role RBAC & approval gates | IN PROGRESS | `firestore.rules:77-84`, `web-admin/modules/catalog.js:73-90`, `commandCenter.js` | Verified in code | Verified (`AI_AGENT` & `CUSTOMER` blocked) | `commandCenter.test.js`, `phase3Integration.test.js`, `firestore.test.js` | 24/24 rules tests PASS + 16/16 role parity | Test custom-claim issuance with real Google accounts | Staging Auth |
| ADM-03 | Admin | Natural-language executive commands & agents | IN PROGRESS | `functions/commandEngine.js`, `functions/commandCenter.js` | Partial (deterministic keyword routing — **no server Gemini SDK**) | Verified (`AI_AGENT` restricted; human approval required) | `commandCenter.test.js` | Tests PASS | Integrate server-side Gemini/Vertex API for true LLM orchestration | `MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API` backend |
| ADM-04 | Admin | Safe Android device commands | IN PROGRESS | `functions/commandCenter.js`, `web-admin/modules/catalog.js:36-41` | Verified in code | Verified (`device_commands` allowlist & ack-only rule) | `commandCenter.test.js`, `firestore.test.js` test #12 | Tests PASS | Test end-to-end delivery on real Android device | Android device listener |
| ADM-05 | Admin | Operational KPIs, reports & exports | IN PROGRESS | `web-admin/modules/exportUtils.js`, `firestore.rules` (`operational_reports`) | Partial (CSV BOM + `window.print()`, no native `.xlsx`/server PDF) | Verified (`operational_reports` rule added Phase 2) | `firestore.test.js` test #23 | Emulator test PASS | Add native Excel/PDF export if required & verify live KPIs | Live Firestore data |
| ADM-06 | Admin | Virtual users & Simulation Center | IN PROGRESS | `functions/simulationCenter.js`, `simulationEngine.js`, `web-admin/modules/simulationCenterUi.js` | Verified in code | Verified (strict sandbox isolation) | `simulationCenter.test.js`, `firestore.test.js` test #21 | Tests PASS | Add Cloud Scheduler recurring runs & live Staging execution | Cloud Scheduler |
| ADM-07 | Admin | Social integrations & Growth Hub | PLANNED | `functions/growthHub.js`, `growthEngine.js` (unexported!), `checkSocialOAuthReadiness` | Missing (OAuth tokens & Meta/TikTok/Google Ads unconfigured) | Partial | Syntax check OK only | Confirmed not exported in `functions/index.js` | Wire or archive `growth*`; configure official OAuth apps | Meta/Google/WhatsApp creds |

### E. Official Website (`web-site/`)

| Feature ID | Component | Feature name | Status | Source files | Backend integration | Security validation | Tests | Evidence | Remaining work | Dependencies |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| WEB-01 | Website | Bilingual (AR/EN) responsive site & SEO | IN PROGRESS | `web-site/index.html`, `styles.css`, `robots.txt`, `sitemap.xml` | N/A (static) | Verified (CSP/no secret keys) | `npm --prefix web-site run check` exit `0` | Meta tags & JSON-LD present | Deploy to live `nagda-egypt.com` & verify Search Console | Production hosting & DNS |
| WEB-02 | Website | Contact, tech & merchant inquiry form | IN PROGRESS | `web-site/app.js:1`, `functions/index.js:727` (`submitContactInquiry`) | Partial (endpoint URL placeholder pending deploy) | Verified (`contact_inquiries` server-only write) | `firestore.test.js` test #9 | Rules PASS | Configure `window.NAGDA_CONTACT_ENDPOINT` after deploy | Deployed Functions URL |
| WEB-03 | Website | Google Play download link | PLANNED | `web-site/index.html:134` ("Coming Soon") | Missing | N/A | None | No `my-upload-key.jks` or Play listing yet | Generate upload keystore, enable R8 (`isMinifyEnabled`), publish AAB | Release signing + QA |
| WEB-04 | Website | Legal pages (Privacy/Terms), Help Center & CMS | PLANNED | Anchor links `#privacy`, `#terms` & static FAQ in `index.html` | Missing | N/A | None | No standalone hosted `/privacy`, `/terms`, or CMS backend | Create full Arabic/English legal URLs & CMS-backed Help Center | Legal counsel review |

---

## 4. Gemini & AI Integration Audit (`MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API`)

| Check | Status | Actual Verified Finding |
| --- | --- | --- |
| Android Firebase AI Logic (`Firebase.ai`) | **IN PROGRESS** | Implemented in `app/src/main/java/com/example/data/AiService.kt` with 5 structured JSON schemas (`diagnosisSchema`, `marketingSchema`, `optimizeSchema`, `catalogImportSchema`, `autoReplySchema`), primary `gemini-4-hydrogen` + fallback `gemini-3.5-flash-lite`, timeout & transient-error failover. |
| Server-side Gemini in Cloud Functions | **PLANNED** | `functions/` contains **zero** Gemini/Vertex/GenAI SDK dependencies or calls (`NO_FUNCTIONS_AI`). Command Center routing (`commandEngine.js`) is deterministic keyword matching. |
| Firebase App Check | **IN PROGRESS** | `AppCheckHelper.kt` installs `DebugAppCheckProviderFactory` (debug) and `RecaptchaAppCheckProviderFactory` (release). **Play Integrity** is not yet configured. |
| Human approval for sensitive AI actions | **IMPLEMENTED (backend logic)** | `commandEngine.js` & `commandCenter.js` block high-impact actions (`DEPLOY_PRODUCTION`, `CHANGE_BUDGET`, `FINANCIAL_EXECUTION`, etc.) pending `OWNER` approval; verified by `commandCenter.test.js` and `firestore.test.js` (`AI_AGENT` denied writes/secrets). |
| No exposed privileged API keys | **VERIFIED (static scan)** | Security grep across `app/src`, `functions`, `web-admin`, `web-site` returned `NO_MATCHES_FOUND`. |

---

## 5. Summary of Remaining Blockers & Security Risks

1. **Firebase Project & DB Mismatch:** Disk targets `gen-lang-client-0208522307` / `ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc` (with leftover `com.aistudio.gatewaymetaverse.qrxkvn` entry in `app/google-services.json`), while the 2027 Mission specifies `com-nagda-egypt` / `(default)`. Reconciled in docs with `.firebaserc.example` — zero production changes made.
2. **Deployment/Release Files:** `storage.rules`, `.firebaserc.example`, and `functions/.env.example` added in Phase 3. Still missing live `.firebaserc`, `web-admin/firebase-config.js`, and `my-upload-key.jks`.
3. **Android Callable Wiring Status:** All SOS, payment, inbox, withdrawal, FCM, SLA, and WhatsApp OTP wrappers are wired in `NagdaFunctionsClient.kt`; live end-to-end verification on two physical Android devices remains `UNTESTED`.
4. **External Integrations & Provider Setup:** Meta WhatsApp Business API secrets (`WHATSAPP_BUSINESS_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID`), Firebase Console toggles for **Email/Password** & **Apple** Sign-In, Paymob Sandbox/Prod secrets (`PAYMOB_API_KEY`, `PAYMOB_HMAC_SECRET`, `PAYMOB_INTEGRATION_ID`), WhatsApp/VoIP calling, Meta/TikTok/Google Ads OAuth, and Cloud Scheduler automation. *(OWNER explicitly authorized Email/Password auth and updating `.github/workflows/ci.yml:28`; anonymous auth & secret scans remain active.)*
5. **Android Release & Hardware Gaps:** `play.services.location` commented out (`app/build.gradle.kts:126`), `isMinifyEnabled = false` (`app/build.gradle.kts:46`), `READ_CONTACTS` Play Policy audit (`AndroidManifest.xml:14`), real two-device SOS QA and real-device 4-method auth QA not yet executed (`UNTESTED`).

See `/docs/PHASE1_AUDIT_2027.md`, `/docs/PHASE2_SOS_SLA_AUTH_ENHANCEMENTS_2027.md`, `/docs/PHASE3_REAL_WORLD_INTEGRATION_REPORT_2027.md`, and `/docs/PHASE3_AUTHENTICATION_REPAIR_2027.md` for architecture diagrams, test logs, migration plans, and rollback snapshots (`docs/backups/pre-phase3-2027/`, `docs/backups/pre-auth-repair-2027/`).
