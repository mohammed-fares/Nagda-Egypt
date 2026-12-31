# Nagda Egypt (نجدة مصر) — Phase 1 Technical Audit & Phase 2 Hardening Report (2027)

**Date:** 2026-12-31  
**Mission:** Master Engineering, Integration & Commercial Development Mission — 2027  
**Repository:** `https://github.com/mohammed-fares/Nagda-Egypt`  
**Android `applicationId`:** `com.aistudio.nagdaegypt.kqrzm`  
**Document Purpose:** Official Section 18 Phase 1 Deliverables (1–8), Phase 2 Hardening Changelog, Verified Automated Test Evidence, Staging-First Firebase Migration Plan, and Rollback Instructions.

> **Important Security Notice:** No raw API keys, private keys, or secrets from `app/google-services.json` are printed in this document. All production Firebase project re-bindings remain intentionally untouched pending explicit owner approval and real `com-nagda-egypt` credentials.

---

## 1. Complete Repository Inventory (Verified from Disk)

| Area | Path | Verified Count / Size | Notes |
| --- | --- | --- | --- |
| Android Main Kotlin | `app/src/main/**/*.kt` | **57 files** | Jetpack Compose + Material 3 unified app (Customer, Technician, Merchant roles) |
| Android JVM/Robolectric Tests | `app/src/test/**/*.kt` | **7 suites** | 21/21 passing in prior Android baseline (unchanged in Phase 2) |
| Cloud Functions JS | `functions/*.js` | **16 files** | **41 exported functions** in `functions/index.js` (`exports.*`) |
| Firestore Security Rules | `firestore.rules` | **853 lines** | Zero-trust RBAC + server-only financial/audit/simulation collections |
| Firestore Rules Tests | `firestore.test.js` | **23 tests** | Verified against local Firestore Emulator (`demo-no-project`) |
| Web Admin Dashboard | `web-admin/` | `app.js` + **6 modules** | `catalog.js`, `exportUtils.js`, `firebaseBridge.js`, `i18n.js`, `platformControls.js`, `simulationCenterUi.js` |
| Official Website | `web-site/` | `index.html`, `app.js`, `robots.txt`, `sitemap.xml` | Static site with SEO meta & JSON-LD; live inquiry URL pending deploy |
| CI Workflow | `.github/workflows/ci.yml` | 1 workflow | Upgraded in Phase 2 to check all 26 JS files & run all 4 Node unit test suites |
| Existing Docs | `docs/*.md` | **38 files** (pre-this report) | Blueprint, Arabic master documentation, and readiness reports |
| Safety Backups | `docs/backups/` | `pre-master-blueprint/`, `pre-final-integration/`, `pre-phase2-2027/` | Full rollback snapshots preserved |

### Cloud Functions Export Inventory (`functions/index.js`, 41 exports)
- **Core / Identity / Legacy SOS (8):** `assignUserRole`, `reviewKycDocument`, `transitionSosTicket`, `verifyArrivalAndReleaseDeposit`, `requestWalletWithdrawal`, `registerDeviceToken`, `submitContactInquiry`, `dispatchMarketingCampaign`
- **Command Center (11):** `bootstrapCommandCenter`, `submitExecutiveCommand`, `transitionWorkflowTask`, `decideApprovalRequest`, `upsertOrgUnit`, `sendDeviceCommand`, `updateRemoteConfig`, `createContentDraft`, `createRiskCase`, `getCommandCenterMetrics`, `checkSocialOAuthReadiness`
- **Unified SOS & Billing (7):** `createSosTicket`, `getAvailableSosTickets`, `sendTicketMessage`, `submitKycSubmission`, `createPaymentIntent`, `issueInvoice`, `generateOperationalReport`
- **Platform Control & Atomic Commerce (9):** `reservePhoneIdentity`, `updateTechnicianAvailability`, `createMerchantOrderAtomic`, `updateDispatchConfig`, `updatePricingConfig`, `updateBrandConfig`, `manageVirtualAccount`, `runSimulationScenario`, `getPlatformHealthSummary`
- **Simulation & Escalation Center (6):** `manageVirtualUserLifecycle`, `upsertSimulationScenario`, `executeSimulationScenario`, `manageServiceEscalation`, `recordDemandGap`, `getSimulationDashboardSummary`
- **Unexported Modules on Disk (2):** `functions/growthEngine.js`, `functions/growthHub.js` (syntax-checked, not yet wired into `functions/index.js`).

---

## 2. Existing vs. Missing Feature Matrix

| Component / Capability | Status | Evidence / Gap |
| --- | --- | --- |
| **Customer Android App** | Implemented (partial hardware gap) | SOS creation, chat, wallet/invoice view, KYC-gated flows, brand config. **Gap:** `LocationHelper.kt` uses `getLastKnownLocation` only (no continuous live GPS tracking because `play.services.location` is commented out at `app/build.gradle.kts:126`). |
| **Technician Android App** | Implemented (unverified on 2 real devices) | Availability toggle, unified SOS inbox (`getAvailableSosTickets` redacted pre-assignment), OTP arrival verification, chat. **Gap:** Live continuous GPS tracking & real two-device FCM end-to-end test still required. |
| **Merchant Android App** | Implemented (basic commercial scope) | Catalog, `MerchantPosScreen.kt`, `MerchantTabs.kt`, `SparePartsLookupDialog.kt`, atomic orders (`createMerchantOrderAtomic`), `inventory_ledger`. **Missing:** Multi-branch inventory, supplier registry, purchase orders, returns/warranty workflow, net profit reports. |
| **Web Admin Dashboard** | Implemented (config file pending) | Command Center, RBAC approvals, remote config, dynamic brand/pricing/dispatch config, Simulation Center UI (`simulationCenterUi.js`), reports. **Missing:** Live `web-admin/firebase-config.js` (only `firebase-config.example.js` exists). |
| **Official Website** | Implemented (backend URL pending) | SEO meta, JSON-LD, `robots.txt`, `sitemap.xml`, contact form JS. **Missing:** Live deployed `submitContactInquiry` endpoint URL & production domain hosting verification. |
| **Unified 20-Step SOS Lifecycle** | Implemented & Phase 2 hardened | Server-derived deposit, atomic ticket creation, waitlist routing, tech FCM fan-out, redacted pre-assignment view, double-assignment guard, anti-fraud chat filter, isolated `secrets/arrival` OTP, OTP brute-force lockout (5 attempts), server VAT invoice, server-derived payment intent. **Missing:** Real payment gateway webhooks (Paymob/InstaPay). |
| **Security & Zero-Trust Rules** | Verified (23/23 emulator tests) | `operational_reports` rule added in Phase 2; sandbox/simulation collections strictly isolated from real users; server-only writes on ledgers/invoices/payments/audit logs. |
| **AI & Growth Hub** | Partial | Command Center AI routing & approval gates implemented; `growthEngine.js` & `growthHub.js` exist on disk but are **not exported** in `functions/index.js`. |
| **Payments & Payouts** | Server scaffold only (no live PSP) | Server-authoritative `createPaymentIntent` and `issueInvoice` hardened with idempotency & ownership checks. **Missing:** Live Paymob API keys, HMAC webhook receiver, real InstaPay/Vodafone Cash settlement. |
| **Communications (FCM / WhatsApp / VoIP)** | FCM coded; external pending | `createSosTicket` now sends safe best-effort FCM push alerts (no phone/OTP/exact GPS) to up to 10 `AVAILABLE` technicians. **Missing:** Live FCM token test on real devices, WhatsApp Business API, masked VoIP calling. |
| **Storage & Media Security** | Missing config | `storage.rules` does **not** exist in repository root. |
| **Release & Signing Readiness** | Incomplete | `app/build.gradle.kts:46` has `isMinifyEnabled = false` for release; `my-upload-key.jks` is missing; `.firebaserc` is missing. |

---

## 3. Architecture & Integration Diagrams

### 3.1 Five-Component Ecosystem Architecture
```mermaid
flowchart LR
    subgraph Android["Unified Android App (com.aistudio.nagdaegypt.kqrzm)"]
        C[Customer Mode]
        T[Technician Mode]
        M[Merchant Mode]
    end

    subgraph Web["Web Surfaces"]
        A[Web Admin Dashboard\nweb-admin/]
        W[Official Website\nweb-site/]
    end

    subgraph Firebase["Firebase Backend (gen-lang-client-0208522307 -> target: com-nagda-egypt)"]
        Auth[Firebase Auth\nGoogle Sign-In / Custom Claims]
        AC[App Check\nreCAPTCHA / Play Integrity]
        CF[Cloud Functions\n41 exports in index.js]
        FS[(Firestore DB\n853-line Zero-Trust Rules)]
        FCM[FCM Push Fan-Out]
    end

    subgraph External["Pending External Integrations"]
        PSP[Paymob / InstaPay Webhooks]
        WA[WhatsApp Business / VoIP]
        STG[Cloud Storage + storage.rules]
    end

    C & T & M --> Auth & AC
    C & T & M --> CF
    C & T & M <--> FS
    A --> Auth & CF & FS
    W -->|HTTPS onRequest| CF
    CF --> FS
    CF --> FCM --> T & C
    CF -.-> PSP
    CF -.-> WA
    Android -.-> STG
```

### 3.2 Hardened SOS, Arrival OTP & Billing Flow
```mermaid
sequenceDiagram
    actor Cust as Customer
    participant CF as Cloud Functions
    participant FS as Firestore
    participant FCM as FCM Push
    actor Tech as Technician

    Cust->>CF: createSosTicket (client deposit ignored)
    CF->>FS: Read pricing_config & create ticket with server baseDispatchFeeEgp
    CF->>FS: Store OTP in sos_tickets/{id}/secrets/arrival (isolated)
    CF->>FS: Query up to 10 AVAILABLE technicians
    CF->>FCM: Send safe alert (no phone / OTP / exact GPS)
    Tech->>CF: getAvailableSosTickets (redacted view)
    Tech->>CF: transitionSosTicket -> ASSIGNED (double-assignment guard)
    Cust->>CF: sendTicketMessage (anti-fraud masks phones/URLs)
    Tech->>CF: verifyArrivalAndReleaseDeposit(otp)
    alt otpFailedAttempts >= 5
        CF->>FS: Lock OTP & log ARRIVAL_OTP_LOCKED
        CF-->>Tech: failed-precondition
    else Valid OTP
        CF->>FS: Release deposit & audit log
    end
    Tech->>CF: issueInvoice (txn, status guard, locked VAT)
    Cust->>CF: createPaymentIntent (owner check, server amount, idempotencyKey)
```

---

## 4. Critical Bug & Security Report

| # | Severity | Issue & Location | Status |
| --- | --- | --- | --- |
| 1 | **Critical** | Client-trusted `depositAmount` in `createSosTicket` (`functions/sosWorkflow.js`) | **FIXED (Phase 2)** — now strictly derives `pricingSnapshot.baseDispatchFeeEgp` on server. |
| 2 | **Critical** | Client-trusted `amountEgp` & missing ticket-ownership check in `createPaymentIntent` (`functions/sosWorkflow.js`) | **FIXED (Phase 2)** — enforces `resolveServerPaymentAmount()`, checks owner/Ops, derives amount from server invoice or deposit, supports `idempotencyKey`. |
| 3 | **High** | Hardcoded `0.14` VAT, missing status guard, and silent invoice overwrite in `issueInvoice` (`functions/sosWorkflow.js`) | **FIXED (Phase 2)** — transactional, validates `INVOICEABLE_SOS_STATUSES`, reads locked ticket/config `vatPct`, returns `deduplicated: true` if already issued. |
| 4 | **High** | Missing OTP brute-force lockout in `verifyArrivalAndReleaseDeposit` (`functions/index.js`) | **FIXED (Phase 2)** — locks after 5 failed attempts (`MAX_OTP_FAILED_ATTEMPTS = 5`), logs `ARRIVAL_OTP_LOCKED` / `ARRIVAL_OTP_FAILED`. |
| 5 | **High** | Missing technician push notification fan-out in `createSosTicket` (`functions/sosWorkflow.js`) | **FIXED (Phase 2)** — queries up to 10 `AVAILABLE` technicians and sends best-effort safe FCM notifications (no PII/OTP/GPS). |
| 6 | **Medium** | Missing `operational_reports` security rule (`firestore.rules`) | **FIXED (Phase 2)** — allows `ADMIN`/`OPS`/`AUDITOR` reads only, denies Customer reads, blocks all client writes. Verified in emulator test #23. |
| 7 | **Medium** | Outdated CI & `web-admin/package.json` check script (missed `simulationCenterUi.js`, unit tests, and 14+ JS files) | **FIXED (Phase 2)** — upgraded `.github/workflows/ci.yml` and `web-admin/package.json` `scripts.check`. |
| 8 | **Critical (Config)** | Firebase Project & Database ID mismatch (`com-nagda-egypt` / `(default)` requested vs `gen-lang-client-0208522307` / `ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc` on disk) + leftover client `com.aistudio.gatewaymetaverse.qrxkvn` in `app/google-services.json` | **OPEN (Blocked on owner approval & real config)** — do not blindly overwrite. |
| 9 | **High** | Missing infrastructure files: `.firebaserc`, `storage.rules`, `web-admin/firebase-config.js`, `my-upload-key.jks` | **OPEN** — required before staging/production deployment and Play Store release. |
| 10 | **Medium** | `LocationHelper.kt` relies on `getLastKnownLocation` (`play.services.location` commented out at `app/build.gradle.kts:126`) | **OPEN** — blocks real-time technician tracking & dynamic ETA. |
| 11 | **Medium** | Release hardening items: `isMinifyEnabled = false` (`app/build.gradle.kts:46`), `READ_CONTACTS` declared (`AndroidManifest.xml:14`), `android:allowBackup="true"` (`AndroidManifest.xml:59`, though backup/data-extraction XML exclude session/guest/profile prefs) | **OPEN** — audit `READ_CONTACTS` for Play Policy justification before store submission. |
| 12 | **Low** | Legacy fallback to `finance.arrivalOtp` if `secrets/arrival` absent (`functions/index.js:546`); unexported `functions/growthEngine.js` & `functions/growthHub.js` | **OPEN** — retire legacy OTP fallback once all historical tickets migrate; wire or archive growth modules. |

---

## 5. Firebase Configuration Report & Staging-First Migration Plan

### 5.1 Current Disk vs. Requested Production Targets

| Setting | Requested by Owner (2027 Mission) | Currently on Disk | Risk |
| --- | --- | --- | --- |
| Firebase `project_id` | `com-nagda-egypt` | `gen-lang-client-0208522307` (`project_number`: `1054902837237`) | Deploying blindly would break AI Studio preview or point to wrong project |
| Storage Bucket | `com-nagda-egypt` bucket | `gen-lang-client-0208522307.firebasestorage.app` | Missing `storage.rules` |
| Firestore Database ID | `(default)` | `ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc` (`firebase.json`, `firebase_applet_config.xml`, `functions/index.js`) | Code/rules/app must match database ID atomically |
| Android `applicationId` | `com.aistudio.nagdaegypt.kqrzm` | `com.aistudio.nagdaegypt.kqrzm` (matches!) — *but* `app/google-services.json` also lists leftover `com.aistudio.gatewaymetaverse.qrxkvn` | Remove stale OAuth client entry when generating clean `google-services.json` |
| `.firebaserc` | Configured for staging/prod aliases | **Missing** | Needed for safe CLI targets (`staging`, `prod`) |
| `storage.rules` | Configured | **Missing** | Unprotected/undefined Cloud Storage policy |
| `web-admin/firebase-config.js` | Live config | **Missing** (only `.example.js` present) | Web Admin cannot connect to live project until created |
| `my-upload-key.jks` | Release signing keystore | **Missing** | Cannot build signed Play Store AAB yet |

### 5.2 Safe Staging-First Migration Steps (Requires Owner Approval)
1. Provision or select a **Staging** project (or confirm `com-nagda-egypt` Staging vs. Production database topology).
2. Add `.firebaserc` with explicit aliases (`ai_studio`, `staging`, `production`) instead of overwriting the current default blindly.
3. Export a clean `app/google-services.json` for `com.aistudio.nagdaegypt.kqrzm` only (removing legacy `com.aistudio.gatewaymetaverse.qrxkvn`).
4. Author and test `storage.rules` in emulator before enabling KYC/media uploads.
5. Deploy `firestore.rules`, `firestore.indexes.json`, and `functions` to Staging first; verify `DATABASE_ID` matches `(default)` (or named DB via env config).
6. Run the two-device Android SOS acceptance test against Staging before switching Production pointers.

---

## 6. Five-Component Integration Report

| Component | Integration Path | Current Verification Level | Remaining Blockers |
| --- | --- | --- | --- |
| **Customer Android** | Auth → `createSosTicket` → `sos_tickets` listener → `sendTicketMessage` → `createPaymentIntent` | Code integrated; JVM baseline 21/21 | Live GPS (`play.services.location`), real Paymob PSP, live 2-device test |
| **Technician Android** | Auth/KYC → `updateTechnicianAvailability` → FCM push → `getAvailableSosTickets` → `transitionSosTicket` → `verifyArrivalAndReleaseDeposit` → `issueInvoice` | Code integrated + Phase 2 server hardening | Live FCM delivery test on 2 real Android devices, live GPS updates |
| **Merchant Android** | Auth/KYC → `merchants/{id}/products` → `createMerchantOrderAtomic` → `inventory_ledger` | Core POS & atomic stock flow implemented | Multi-branch, suppliers, POs, returns/warranties, profit analytics |
| **Web Admin Dashboard** | Auth (Owner/Admin/Ops/Finance/Auditor) → 11 Command Center + 6 Simulation + Platform Control callables | Syntax & module checks pass (`8/8`) | Live `web-admin/firebase-config.js` + deployed Cloud Functions URLs |
| **Official Website** | Static HTML/JS → HTTPS `submitContactInquiry` (`onRequest` CORS) | Syntax check passes (`web-site/app.js`) | Live deployed `submitContactInquiry` URL + custom domain SSL/DNS |

---

## 7. Prioritized Development Backlog (Phases 1–10)

1. **Phase 1 — Audit & Baseline Verification** *(Complete — this report)*
2. **Phase 2 — SOS, OTP, Billing & Security Rules Hardening** *(Complete & verified)*
3. **Phase 3 — Firebase Config Unification & `storage.rules`** *(Blocked on owner `com-nagda-egypt` credentials)*: add `.firebaserc`, remove legacy `gatewaymetaverse` client, create `storage.rules`, add `web-admin/firebase-config.js`.
4. **Phase 4 — Android Live Tracking & Release Hardening**: uncomment/enable `play.services.location` with foreground location service consent, audit `READ_CONTACTS`, enable ProGuard/R8 (`isMinifyEnabled = true`) with keep rules, test APK with `my-upload-key.jks`.
5. **Phase 5 — Real Two-Device SOS & FCM Acceptance Test**: run live Customer + Technician Android test covering all 20 SOS steps, waitlist fallback, OTP lockout, and anti-fraud chat.
6. **Phase 6 — Payment Gateway Integration**: integrate Paymob (or approved Egyptian PSP) with HMAC-verified webhook callback, idempotency, refunds, and payout reconciliation.
7. **Phase 7 — Growth & AI Hub Wiring**: decide whether to export and secure `growthEngine.js`/`growthHub.js` in `functions/index.js` or archive them.
8. **Phase 8 — Commercial Merchant Expansion**: multi-branch inventory, suppliers, purchase orders, returns/warranties, and profit reporting.
9. **Phase 9 — Communications & Scheduled Automation**: WhatsApp Business API, masked VoIP, and Cloud Scheduler for automated simulation/health sweeps.
10. **Phase 10 — Official Website Launch & Store Submission**: bind live `submitContactInquiry` URL, deploy `web-site/`, verify Arabic/English store listings, privacy policy URL, and Play Policy declaration.

---

## 8. Testing, Acceptance Criteria, Phase 2 Changelog & Rollback

### 8.1 Phase 2 Files Changed
- `functions/sosEngine.js` — Added `MAX_OTP_FAILED_ATTEMPTS = 5`, `INVOICEABLE_SOS_STATUSES`, `shouldLockOtpAttempts()`, `computeServerInvoice()`, `resolveServerPaymentAmount()`.
- `functions/sosWorkflow.js` — Hardened `createSosTicket` (server-derived deposit + best-effort FCM fan-out to up to 10 `AVAILABLE` technicians), `createPaymentIntent` (owner check + server amount + idempotencyKey), and `issueInvoice` (transaction + status guard + locked VAT + deduplication).
- `functions/index.js` — Added OTP brute-force lockout (`>= 5` failed attempts → `failed-precondition`, logs `ARRIVAL_OTP_LOCKED` / `ARRIVAL_OTP_FAILED`) in `verifyArrivalAndReleaseDeposit`.
- `firestore.rules` — Added `match /operational_reports/{reportId}` (Admin/Ops/Auditor read-only; all client writes denied).
- `web-admin/package.json` — Added `modules/simulationCenterUi.js` to `scripts.check`.
- `.github/workflows/ci.yml` — Upgraded CI to syntax-check all 26 JS files, run `web-admin`/`web-site` check scripts, and execute all 4 Node unit test suites.
- `functions/sosWorkflow.test.js` — Added 3 new tests for `shouldLockOtpAttempts`, `computeServerInvoice`, and `resolveServerPaymentAmount`.
- `firestore.test.js` — Added test #23 covering `operational_reports` RBAC read & write denial.

### 8.2 Verified Automated Test Results (Executed 2026-12-31)

| Check | Exact Command | Result |
| --- | --- | --- |
| Cloud Functions Unit Tests | `node --test --test-reporter=spec functions/commandCenter.test.js functions/sosWorkflow.test.js functions/platformControl.test.js functions/simulationCenter.test.js` | **30/30 PASS** (`0 fail`, `363.53ms`) |
| JS Syntax & Web Package Checks | `for f in functions/*.js firestore.test.js web-admin/app.js web-admin/firebase-config.example.js web-admin/modules/*.js web-site/app.js; do node --check "$f" && echo "OK: $f"; done && npm --prefix web-admin run check && npm --prefix web-site run check` | **26/26 OK**, both `npm run check` exit `0` |
| Static Security Pattern Grep | `grep -rnIE --exclude-dir=node_modules --exclude-dir=build --exclude-dir=.gradle --exclude-dir=backups --exclude=firestore.test.js 'signInAnonymously|signInWithEmailAndPassword|AIzaSy|BEGIN PRIVATE KEY|local\.properties' app/src functions web-admin web-site` | **`NO_MATCHES_FOUND`** (exit `0`) |
| Firestore Rules Emulator Suite | `npx --yes firebase-tools@15.38.1 emulators:exec --only firestore --project demo-no-project "FIRESTORE_EMULATOR_HOST=127.0.0.1:8085 node --test --test-reporter=spec firestore.test.js"` | **23/23 PASS** (`0 fail`, `9143.16ms`, exit `0`) |
| Android Baseline *(unchanged since prior turn)* | `compile_applet` + `./gradlew :app:testDebugUnitTest --no-daemon --console=plain` | **21/21 PASS** (7 suites; no Android source modified in Phase 2) |

### 8.3 Two-Device Real Android SOS Acceptance Checklist (Pending External Devices)
- [ ] Customer creates SOS → verify Firestore stores server `depositAmount` and isolated `secrets/arrival` OTP.
- [ ] Technician receives FCM push notification without customer phone, OTP, or exact GPS.
- [ ] Pre-assignment ticket view hides customer phone & exact GPS; post-assignment reveals both only to assigned tech.
- [ ] Second technician attempt to claim assigned ticket fails with `ALREADY_ASSIGNED` / `TICKET_NOT_OPEN`.
- [ ] Chat masks Egyptian phone numbers and `wa.me` / `t.me` / `https://` links.
- [ ] 5 wrong arrival OTP guesses lock the ticket (`ARRIVAL_OTP_LOCKED`).
- [ ] Valid OTP releases deposit, issues transactional VAT invoice, and blocks duplicate silent overwrite.
- [ ] `createPaymentIntent` ignores tampered client `amountEgp` and rejects non-owner callers.

### 8.4 Rollback Instructions
Pre-Phase-2 backups exist verbatim under `docs/backups/pre-phase2-2027/`:
- `sosEngine.js` → `functions/sosEngine.js`
- `sosWorkflow.js` → `functions/sosWorkflow.js`
- `sosWorkflow.test.js` → `functions/sosWorkflow.test.js`
- `index.js` → `functions/index.js`
- `firestore.rules` → `firestore.rules`
- `firestore.test.js` → `firestore.test.js`
- `package.json` → `web-admin/package.json`
- `ci.yml` → `.github/workflows/ci.yml`

To revert Phase 2 changes, copy the target file(s) from `docs/backups/pre-phase2-2027/` back to their original paths and re-run the Node unit tests and Firestore Emulator rules suite before deploying.
