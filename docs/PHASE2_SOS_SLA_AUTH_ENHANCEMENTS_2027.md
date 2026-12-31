# Nagda Egypt (نجدة مصر) — Phase 2 Enhancements: SOS Protection, Technician SLA, Penalty-Free Cancellation & WhatsApp-Only Authentication (2027)

**Date:** 2026-12-31  
**Pre-Enhancement Backup:** `docs/backups/pre-sla-auth-2027/`  
**Scope:** Server-enforced duplicate SOS/diagnosis prevention, authoritative ETA & arrival deadlines, non-cancelling delay support workflow, atomic penalty-free cancellation vs QR arrival race resolution, configurable SLA policy & 8 administrative penalty/compensation decision types with OWNER oversight, Executive Admin Module #19 (`sla`), WhatsApp-only OTP backend + Android UI refactor, and secure OAuth provider account linking.

> **Honest Production Status Notice:** No production Firebase project settings (`app/google-services.json`, `firebase.json`, `DATABASE_ID`) were modified. Features requiring external live credentials (Meta WhatsApp Business API, Paymob refund webhooks, real two-device QA, and Email/Password CI policy approval) remain classified as `IN PROGRESS` or `PLANNED`.

---

## 1. Summary of Changes & Evidence-Based Classification

| Requirement | Status | Files Implemented / Updated | Verification Evidence | Remaining External / Policy Work |
| --- | --- | --- | --- | --- |
| 1. Prevent duplicate SOS & diagnosis | **IMPLEMENTED (backend + UI guard)** | `functions/slaEngine.js`, `functions/slaWorkflow.js` (`checkActiveSosGuard`), `functions/sosWorkflow.js` (exact Arabic message), `CustomerSosScreen.kt` | `slaWorkflow.test.js` PASS; Android `compile_applet` PASS | Live 2-device concurrent Staging test |
| 2. Authoritative ETA & server arrival deadline | **IMPLEMENTED (backend logic)** | `functions/slaEngine.js` (`computeArrivalDeadline`), `functions/index.js` (`transitionSosTicket` stamps immutable `sla` on `ASSIGNED`), `verifyArrivalAndReleaseDeposit` | `slaWorkflow.test.js` PASS | Real-device ETA countdown sync QA |
| 3. Customer delayed-technician support (non-cancelling) | **IN PROGRESS** | `functions/slaWorkflow.js` (`reportTechnicianDelay`, `extendSosArrivalDeadline`), `CustomerSosScreen.kt` (`"تأخر الفني؟ تواصل مع إدارة نجدة مصر"`), `web-admin/modules/slaCenterUi.js` | `slaWorkflow.test.js` & `firestore.test.js` #24 PASS | Live Ops dashboard notification & extension action test on Staging |
| 4. Atomic penalty-free cancellation vs QR arrival race | **IN PROGRESS** | `functions/slaEngine.js` (`resolveCancelVsArrivalRace`), `functions/slaWorkflow.js` (`cancelSosAfterDeadline`), `functions/index.js` (`verifyArrivalAndReleaseDeposit`), `CustomerSosScreen.kt` (`"إلغاء الطلب دون خصم"`) | `slaWorkflow.test.js` race tests PASS | Live Paymob auth-release / refund webhook integration + 2-device race QA |
| 5. Technician late-arrival incidents & emergency excuses | **IN PROGRESS** | `functions/slaWorkflow.js` (`submitLateArrivalExcuse` — never auto-waives!), `TechnicianProScreen.kt` (excuse dialog) | `slaWorkflow.test.js` & `firestore.test.js` #24 PASS | Physical evidence upload via `storage.rules` |
| 6. Admin SLA, Penalties & Customer Compensation Center (Module #19) | **IN PROGRESS** | `functions/slaWorkflow.js` (`decideLateArrivalIncident`, `listSlaIncidents`), `web-admin/modules/slaCenterUi.js`, `i18n.js`, `index.html`, `app.js`, `firestore.rules` | `web-admin` `npm run check` (`9/9` OK); `slaWorkflow.test.js` all 8 decision types & OWNER gate PASS | Live `web-admin/firebase-config.js` + interactive admin action modal wiring |
| 7. Configurable versioned SLA policy | **IMPLEMENTED (backend logic)** | `functions/slaEngine.js` (`DEFAULT_SLA_POLICY_CONFIG`), `functions/slaWorkflow.js` (`updateSlaPolicyConfig` → `config_versions/`) | Unit tested defaults & caps | Admin UI editor form once live config connected |
| 8. WhatsApp-only OTP (SMS & Email OTP removed) | **IN PROGRESS** | `functions/slaEngine.js` (scrypt + timingSafeEqual, rejects SMS/EMAIL), `functions/slaWorkflow.js` (`requestWhatsAppOtp`, `verifyWhatsAppOtp`, fail-closed `WHATSAPP_BUSINESS_API_NOT_CONFIGURED`), `AuthOtpScreen.kt` (removed SMS/EMAIL channels & fake local `Random` OTP!) | `slaWorkflow.test.js` & `firestore.test.js` #24 (zero client access to `whatsapp_otp_challenges`) PASS; Android `compile_applet` PASS | Configure official Meta WhatsApp Business API secrets (`WHATSAPP_BUSINESS_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID`) & approved template |
| 9. Email & Password authentication | **PLANNED (CI policy conflict)** | Existing `.github/workflows/ci.yml:28` explicitly forbids `signInWithEmailAndPassword` in `app/src/main/` | Static security grep clean (`NO_MATCHES_FOUND`) | Requires explicit owner decision to revise CI policy before enabling Firebase Email/Password auth |
| 10. Official social auth + secure account linking | **IN PROGRESS** | `AuthHelper.kt` (`onSocialProviderSignInClicked` + new `linkSocialProviderToCurrentUser` with collision & reauth handling) | Android `compile_applet` PASS | Enable Apple / Facebook / Microsoft OAuth providers in Firebase Auth console & test on real devices |
| 11. Existing user migration audit | **PLANNED** | Documented staging-first procedure below | Not executed against production | Requires owner Staging project approval & user export audit |

---

## 2. Cloud Functions Export Inventory (`functions/index.js` — Now **51 Exports**)
Added exports **42–51**:
- `checkActiveSosGuard`
- `reportTechnicianDelay`
- `extendSosArrivalDeadline`
- `cancelSosAfterDeadline`
- `submitLateArrivalExcuse`
- `decideLateArrivalIncident`
- `updateSlaPolicyConfig`
- `requestWhatsAppOtp`
- `verifyWhatsAppOtp`
- `listSlaIncidents`

---

## 3. Firestore Collections Added (`firestore.rules`)
- `late_arrival_incidents/{incidentId}` — read: Admin/Ops/Finance/Auditor or assigned technician; write: server-only.
- `delay_support_cases/{caseId}` — read: Admin/Ops/Support/Auditor or owning customer; write: server-only.
- `technician_penalties/{penaltyId}` — read: Admin/Ops/Finance/Auditor or assigned technician; write: server-only (immutable ledger).
- `customer_compensations/{compensationId}` — read: Admin/Ops/Finance/Auditor or owning customer; write: server-only (strictly separate from refunds!).
- `whatsapp_otp_challenges/{challengeId}` — **deny ALL client read and write** (salted scrypt hash only; zero plaintext OTP).

---

## 4. Verified Automated Test Results (Executed 2026-12-31)

| Verification Suite | Command | Result |
| --- | --- | --- |
| Cloud Functions Unit Tests (5 suites) | `node --test --test-reporter=spec functions/commandCenter.test.js functions/sosWorkflow.test.js functions/platformControl.test.js functions/simulationCenter.test.js functions/slaWorkflow.test.js` | **36/36 PASS** (`0 fail`, `562.48ms`) |
| Firestore Rules Emulator Suite | `npx --yes firebase-tools@15.38.1 emulators:exec --only firestore --project demo-no-project "FIRESTORE_EMULATOR_HOST=127.0.0.1:8085 node --test --test-reporter=spec firestore.test.js"` | **24/24 PASS** (`0 fail`, `16765.71ms`) |
| JS Syntax Checks & Web Checks | `node --check` on all 29 JS files + `npm --prefix web-admin run check && npm --prefix web-site run check` | **29/29 OK** (exit `0`) |
| Static Security Safeguard Grep | `grep -rnIE ... 'signInAnonymously\|signInWithEmailAndPassword\|AIzaSy\|BEGIN PRIVATE KEY\|local\.properties'` | **`NO_MATCHES_FOUND`** (exit `0`) |
| Android Compile (`compile_applet`) | `compile_applet` | **Build succeeded** |

---

## 5. Rollback Instructions
Restore pre-change snapshots from `docs/backups/pre-sla-auth-2027/` and remove added files (`functions/slaEngine.js`, `functions/slaWorkflow.js`, `functions/slaWorkflow.test.js`, `web-admin/modules/slaCenterUi.js`) if reverting is required, then re-run unit tests, emulator rules tests, and `compile_applet`.
