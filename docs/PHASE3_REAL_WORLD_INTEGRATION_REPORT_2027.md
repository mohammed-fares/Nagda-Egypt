# Nagda Egypt (نجدة مصر) — Phase 3 Real-World Integration & Commercial Operations Report (2027)

**Date:** 2026-12-31  
**Repository:** `https://github.com/mohammed-fares/Nagda-Egypt`  
**Android `applicationId`:** `com.aistudio.nagdaegypt.kqrzm`  
**Initial Owner Email:** `mf.z.hussein.pal@gmail.com`  
**Overall Commercial Readiness Decision:** **NOT COMMERCIALLY READY** *(code, security rules, adapters, and automated tests are verified; blocked on Firebase project/database alignment, live WhatsApp Business & Paymob Sandbox secrets, OWNER decision on `.github/workflows/ci.yml:28`, `web-admin/firebase-config.js`, release signing key `my-upload-key.jks`, and physical two-device Android SOS QA).*

**Pre-Phase-3 Backup Snapshot:** `docs/backups/pre-phase3-2027/` (`functions/index.js`, `functions/slaWorkflow.js`, `web-admin/modules/slaCenterUi.js`, `web-admin/app.js`, `.github/workflows/ci.yml`).

---

## Executive Summary of Automated Verification (Phase 3)

| Verification Suite | Command / Scope | Result |
| --- | --- | --- |
| Cloud Functions Unit & Parity Tests (6 suites) | `commandCenter`, `sosWorkflow`, `platformControl`, `simulationCenter`, `slaWorkflow`, **`phase3Integration`** | **46/46 PASS** (`1684.15ms`, 0 failed, 0 skipped) |
| Firestore Security Rules Emulator Tests | `firestore.test.js` (`demo-no-project`, local emulator) | **24/24 PASS** (`22910.04ms`, 0 failed, 0 skipped) |
| JavaScript Syntax & Portal Checks | `functions/*.js`, `firestore.test.js`, `web-admin/`, `web-site/` | **33/33 OK**, `web-admin` (`9/9`) & `web-site` exit `0` |
| Static Security & Forbidden-Auth Scan | `signInAnonymously`, `signInWithEmailAndPassword`, `AIzaSy`, `BEGIN PRIVATE KEY`, `local.properties` | **`NO_MATCHES_FOUND`** (exit `0`) |
| Cloud Functions Export Inventory | `grep -c '^exports\.' functions/index.js` | **53 exported functions** *(+2 unexported modules: `growthEngine.js`, `growthHub.js`)* |
| Admin Dashboard Modules & RBAC Parity | Automated source check in `phase3Integration.test.js` | **19/19 modules** (`app.js` ↔ `i18n.js` AR/EN) & **16/16 roles** (`firestore.rules` ↔ `functions/index.js` ↔ `catalog.js`) |
| Android Build & Debug Unit Tests | Last run in Phase 2 (`compile_applet` + `:app:testDebugUnitTest`; zero Android files modified in Phase 3) | **BUILD SUCCESSFUL** (Phase 2 baseline preserved) |
| Two-Device Real Android SOS QA | Physical hardware / ADB | **UNTESTED** *(no physical devices or ADB in cloud environment)* |

---

## Priority 1 — Firebase Reconciliation & Non-Destructive Migration Plan

> **Governance Gate:** No production Firebase project, database, IAM role, or live data was modified. `app/google-services.json`, `firebase.json`, and `DATABASE_ID` in `functions/index.js` remain untouched pending explicit **OWNER** approval.

### 1.1 Configuration Comparison (Verified from Disk)

| Setting | Target Mission Spec | Actual On Disk | Source File(s) |
| --- | --- | --- | --- |
| Firebase `project_id` | `com-nagda-egypt` | `gen-lang-client-0208522307` | `app/google-services.json:4` |
| `project_number` | *(to be supplied by OWNER)* | `1054902837237` | `app/google-services.json:3` |
| `storage_bucket` | `com-nagda-egypt.firebasestorage.app` | `gen-lang-client-0208522307.firebasestorage.app` | `app/google-services.json:5` |
| Firestore Database ID | `(default)` | `ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc` | `firebase.json:4`, `functions/index.js:30` |
| Android App Client #1 (Active) | `com.aistudio.nagdaegypt.kqrzm` | `1:1054902837237:android:dad9789fc6d99122b8cabc` | `app/google-services.json:47-57` |
| Android App Client #2 (**Legacy**) | *(should not exist in prod)* | `com.aistudio.gatewaymetaverse.qrxkvn` (`1:1054902837237:android:8deaf106a39ce55fb8cabc`) | `app/google-services.json:10-20` |
| `.firebaserc` | Configured aliases | Missing live file; added non-destructive **`.firebaserc.example`** | `/.firebaserc.example` |
| `storage.rules` | Zero-trust Storage rules | **Added in Phase 3** (default-deny, KYC/merchant/SOS/brand paths) | `/storage.rules` |
| `web-admin/firebase-config.js` | Live Firebase Web SDK config | Missing live file (template exists: `web-admin/firebase-config.example.js`) | `web-admin/` |

### 1.2 Resource Inventory (to Reconcile in Target Project)

- **Firestore Collections:** `users`, `devices`, `sos_tickets` (+ `secrets/arrival`, `messages`), `active_sos_locks`, `sos_waitlist`, `kyc_submissions`, `merchants/{id}/products`, `inventory_ledger`, `payments`, `invoices`, `walletTransactions`, `contact_inquiries`, `audit_logs`, `operational_reports`, `late_arrival_incidents`, `delay_support_cases`, `technician_penalties`, `customer_compensations`, `sla_policy_config`, `whatsapp_otp_challenges` (zero client access), `command_orders`, `workflow_tasks`, `approval_requests`, `org_departments`, `org_staff`, `ai_agents`, `device_commands`, `brand_config`, `pricing_config`, `dispatch_config`, `virtual_users`, `sim_scenarios`, `demo_orders`, `demo_jobs`, `service_escalations`, `ops_contact_logs`, `demand_gaps`, `phone_identities`.
- **Cloud Functions:** 53 exports in `functions/index.js` (including Phase 3 exports `#52 paymobWebhook` and `#53 getIntegrationReadinessStatus`).
- **Storage Buckets/Paths (`storage.rules`):** `kyc_documents/{userId}`, `merchant_products/{merchantId}`, `sos_media/{ticketId}/{userId}`, `brand_assets/`.
- **Firebase Auth Providers:** Google Sign-In (Android Credential Manager + Web), Apple Sign-In (pending config); WhatsApp OTP handled exclusively server-side via Meta Cloud API.
- **Firebase App Check:** Android debug uses `DebugAppCheckProviderFactory`; release currently uses `RecaptchaAppCheckProviderFactory` (Play Integrity still required prior to Play launch).

### 1.3 Migration, Data Preservation, Staging Validation & Rollback Plan

1. **Freeze & Export:** Run `gcloud firestore export gs://<backup-bucket>/pre-migration-YYYYMMDD` on the source database before any change. Verify exported collection counts match live counts.
2. **Provision Staging First:** Create a dedicated staging alias in `.firebaserc` (copied from `.firebaserc.example`). Never point unverified deploys directly at `com-nagda-egypt`.
3. **Deploy Rules & Indexes to Staging:** Deploy `firestore.rules`, `firestore.indexes.json`, and `storage.rules` (`firebase deploy --only firestore,storage --project staging`).
4. **Parameterize `DATABASE_ID`:** Replace hardcoded `DATABASE_ID` in `functions/index.js:30` and `firebase.json:4` only after OWNER sign-off, using environment-driven database targeting (`(default)` for `com-nagda-egypt`).
5. **Replace `app/google-services.json`:** Download clean `google-services.json` from `com-nagda-egypt` containing **only** `com.aistudio.nagdaegypt.kqrzm` (remove legacy `com.aistudio.gatewaymetaverse.qrxkvn`).
6. **Staging Validation Gate:** Execute smoke tests for Google Sign-In, `reservePhoneIdentity`, `createSosTicket`, `getIntegrationReadinessStatus`, `paymobWebhook` (sandbox HMAC), and `web-admin` live login before scheduling production cutover.
7. **Rollback Plan:** Retain source project `gen-lang-client-0208522307` in read-only standby for 14 days; keep `.firebaserc` alias switchable back to `ai_studio`; restore code/config from `docs/backups/pre-phase3-2027/` if any regression occurs.

---

## Priority 2 — Meta WhatsApp Business Platform Integration

- **Status:** **IN PROGRESS** *(code adapter, backend wiring, `.env.example`, and automated unit tests complete; live Meta credentials & approved template pending).*
- **Files Delivered:**
  - `/functions/whatsappClient.js` — Official Meta Graph API `v21.0` authentication template dispatcher with `10s` `AbortController` timeout, E.164 recipient normalization, fail-closed config validation (`WHATSAPP_BUSINESS_API_NOT_CONFIGURED`), retryable (`429`, `>=500`, `AbortError`, network) vs non-retryable (`400`/`401`/`403`) classification, `fallbackAllowed: false`, and zero logging of bearer tokens or plaintext OTP codes.
  - `/functions/.env.example` — Secret placeholders (`WHATSAPP_BUSINESS_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID`, `WHATSAPP_OTP_TEMPLATE_NAME=nagda_otp_auth`, `WHATSAPP_OTP_TEMPLATE_LANG=ar`).
  - `/functions/slaWorkflow.js` — `requestWhatsAppOtp` now invokes `sendWhatsAppOtpTemplate`; on delivery failure, the stored scrypt-hashed challenge is immediately marked `used: true` so dead codes cannot be verified, and honest Arabic/English outage/retry status is returned with **zero SMS or Email OTP fallback**.
  - `/functions/index.js` — Export `#53 getIntegrationReadinessStatus` exposes read-only boolean readiness flags to Ops/Admin without ever returning secret values.
- **Verification:** `phase3Integration.test.js` verifies fail-closed missing-secret handling, template payload schema, 200 OK (`WHATSAPP_OTP_SENT` + `providerMessageId`), 429/503 retryable, 400 non-retryable, timeout (`AbortError`), and token/OTP non-leakage.
- **Remaining Work:** Provision real `WHATSAPP_BUSINESS_TOKEN` & `WHATSAPP_PHONE_NUMBER_ID` in Firebase Functions Secret Manager, obtain Meta approval for `nagda_otp_auth` (`ar`), and execute live delivery test to an Egyptian `+20` test number.

---

## Priority 3 — Authentication Policy & CI Safeguard Conflict

- **Status:** **IN PROGRESS** *(requires explicit OWNER decision — CI safeguard preserved intact).*
- **Verified Conflict:** `.github/workflows/ci.yml:28` runs:
  ```bash
  if grep -rnIE 'signInAnonymously|signInWithEmailAndPassword|AIzaSy[0-9A-Za-z_-]{20,}|BEGIN PRIVATE KEY' app/src/main/ functions/ web-admin/ web-site/; then
    exit 1
  fi
  ```
  - This intentionally blocks `signInWithEmailAndPassword` in CI.
  - **Phase 3 Action:** Did **NOT** modify or weaken line 28 of `.github/workflows/ci.yml`.
- **Policy Enforcement Verified:**
  - Google Sign-In (`AuthHelper.kt` / Credential Manager) retained.
  - Apple Sign-In linkage supported via `linkSocialProviderToCurrentUser`.
  - WhatsApp-only OTP enforced server-side (`slaWorkflow.test.js` confirms SMS/Email OTP rejected).
  - Zero anonymous auth (`signInAnonymously`) or hardcoded email/password logins exist in codebase (`NO_MATCHES_FOUND`).
- **Proposed OWNER Decision Options:**
  - **Option A (Recommended):** Keep `ci.yml:28` blocking `signInWithEmailAndPassword` permanently and operate strictly with Google Sign-In, Apple Sign-In, and WhatsApp Business OTP.
  - **Option B (Explicit OWNER Sign-Off Only):** Amend `ci.yml:28` to remove `signInWithEmailAndPassword` while retaining `signInAnonymously` and secret scans, then implement Firebase Email/Password with mandatory email verification and brute-force rate limiting.

---

## Priority 4 — Real Two-Device Android SOS Testing Checklist

> **Honest Execution Status:** **UNTESTED — NO PHYSICAL ANDROID DEVICES OR ADB AVAILABLE IN THIS CLOUD ENVIRONMENT.**  
> Do **not** mark any item below as passed until executed on two physical Android phones against Staging (`com-nagda-egypt` staging).

| # | Test Scenario | Devices | Expected Result | Status |
| --- | --- | --- | --- | --- |
| 1 | Google Sign-In & `registerDeviceToken` | Customer + Tech | Both receive distinct UIDs & FCM tokens written to `devices/{id}` | UNTESTED |
| 2 | Active SOS duplicate guard | Customer | Creating a second diagnosis or SOS while active returns exact Arabic guard message | UNTESTED |
| 3 | Live GPS capture accuracy | Customer | Valid Cairo coordinates captured (requires re-enabling `play.services.location`) | UNTESTED |
| 4 | SOS creation & server deposit | Customer | Ticket created with server-computed deposit & authoritative ETA/deadline | UNTESTED |
| 5 | FCM dispatch fan-out | Tech | Available verified tech receives push alert within 5 seconds | UNTESTED |
| 6 | Pre-assignment redaction | Tech | Inbox hides customer phone & exact GPS coordinates until accepted | UNTESTED |
| 7 | Concurrent double-assignment race | 2 Techs | Only first tech wins; second receives conflict error | UNTESTED |
| 8 | In-ticket chat anti-fraud masking | Customer + Tech | Phone numbers & URLs masked server-side; notifications arrive | UNTESTED |
| 9 | Late arrival delay support (non-cancelling) | Customer | After ETA, `"تأخر الفني؟ تواصل مع إدارة نجدة مصر"` logs case without cancelling | UNTESTED |
| 10 | Atomic cancel vs QR/OTP arrival race | Customer + Tech | Server resolves deterministically (no simultaneous cancel + arrival) | UNTESTED |
| 11 | Penalty-free cancel after expired deadline | Customer | `"إلغاء الطلب دون خصم"` succeeds only after deadline with no active extension | UNTESTED |
| 12 | Emergency excuse non-auto-waive | Tech + Admin | Excuse logs incident for human review; never auto-waives penalty | UNTESTED |
| 13 | Arrival OTP 5-attempt lockout | Customer + Tech | 4-digit OTP verifies arrival; 5 wrong guesses lock challenge & write audit log | UNTESTED |
| 14 | Invoice issuance & Paymob Sandbox capture | Customer + Tech | VAT-locked invoice issued; Paymob HMAC webhook marks `depositStatus` captured | UNTESTED |

---

## Priority 5 — Paymob Sandbox Integration & Webhook Security

- **Status:** **IN PROGRESS** *(adapter, webhook export, HMAC verification, idempotency guard, and unit tests complete; live Sandbox credentials & end-to-end payment test pending).*
- **Files Delivered:**
  - `/functions/paymobClient.js` — Defaults strictly to `PAYMOB_ENV=sandbox`; canonical 20-field `PAYMOB_HMAC_FIELDS` HMAC-SHA512 verification using `crypto.timingSafeEqual`; transaction state classifier (`AUTHORIZED`, `CAPTURED`, `FAILED`, `VOIDED`, `REFUNDED`, `PENDING_PROVIDER`); strict idempotency & transition guard (`canApplyPaymobStatusTransition`) preventing terminal reversals (`CAPTURED`→`FAILED`, `REFUNDED`→`CAPTURED`, `VOIDED`→`CAPTURED`); and `createPaymobPaymentKey` API boundary (never marks paid client-side).
  - `/functions/index.js` — Export **`#52 exports.paymobWebhook`** (`onRequest`, `cors: false`): verifies `hmac` query/header parameter with timing-safe HMAC-SHA512, rejects unconfigured/invalid signatures (`503`/`403`), cross-checks transaction amount against server payment record, executes atomic Firestore transaction updating `payments/{id}` and `sos_tickets/{ticketId}.finance.depositStatus`, skips duplicate events idempotently, and appends audit logs.
  - `/functions/.env.example` — Added `PAYMOB_ENV=sandbox`, `PAYMOB_API_KEY`, `PAYMOB_HMAC_SECRET`, `PAYMOB_INTEGRATION_ID`, `PAYMOB_IFRAME_ID`.
- **Verification:** `phase3Integration.test.js` passes all 4 Paymob suites (sandbox default & fail-closed config, valid/tampered/missing HMAC-SHA512, all 6 lifecycle classifications, forward + deduplicated + blocked terminal transitions).
- **Remaining Work:** Configure Paymob Sandbox credentials in Secret Manager, register the deployed `paymobWebhook` HTTPS URL in the Paymob Sandbox dashboard, run end-to-end test card (`AUTHORIZE`, `CAPTURE`, `VOID`, `REFUND`, and duplicate replay), and verify ledger consistency. Live production activation (`PAYMOB_ENV=production`) strictly blocked pending OWNER approval.

---

## Priority 6 — Five-Component Integration Summary

| Component | Path | Integration Status | Verified Evidence | Key Remaining Gate |
| --- | --- | --- | --- | --- |
| 1. Customer Android | `app/src/main/` | IN PROGRESS | `NagdaFunctionsClient.kt` wired; duplicate guard, delay support, WhatsApp-only OTP UI; Phase 2 build/tests green | `play.services.location`, real device QA, Play Integrity App Check, release signing |
| 2. Technician Android | `app/src/main/` | IN PROGRESS | Emergency excuse dialog, redacted inbox/OTP/invoice wrappers wired | Live FCM 2-device QA, live GPS navigation, `storage.rules` deploy |
| 3. Merchant Android | `app/src/main/` | IN PROGRESS | Atomic order/inventory ledger & POS screens verified in Firestore rules | `storage.rules` deploy, multi-branch/PO/returns (`PLANNED`) |
| 4. Executive Admin Dashboard | `web-admin/` | IN PROGRESS | **19/19 modules** (`sla` live decision form wired to `decideLateArrivalIncident`), `9/9` JS checks OK | Live `web-admin/firebase-config.js`, Staging Auth claim verification |
| 5. Official Website | `web-site/` | IN PROGRESS | Bilingual SEO site, `npm run check` exit `0` | Production domain deploy, `window.NAGDA_CONTACT_ENDPOINT` URL, Play Store link |

---

## Priority 7 — Administration Validation (19 Modules & 16 RBAC Roles)

Automated parity assertions executed in `functions/phase3Integration.test.js` confirmed:
- **19 Admin Modules** (`overview`, `command`, `org`, `agents`, `workflow`, `approvals`, `devices`, `social`, `content`, `crm`, `legal`, `ops`, `escalations`, `simulation`, `sla`, `platform`, `analytics`, `rbac`, `audit`) match identically across `web-admin/app.js` (`SECTIONS`), `web-admin/modules/i18n.js` (`ar.nav`), and `web-admin/modules/i18n.js` (`en.nav`).
- **16 RBAC Roles** (`CUSTOMER`, `TECHNICIAN`, `MERCHANT`, `SUPPORT`, `OPERATIONS`, `FINANCE`, `REVIEWER`, `ADMIN`, `SUPER_ADMIN`, `OWNER`, `EXECUTIVE_MANAGER`, `DEPARTMENT_MANAGER`, `EMPLOYEE`, `AI_AGENT`, `AUDITOR`, `CONTENT_MANAGER`) match identically across `firestore.rules` (`isAllowedStaffRole`), `functions/index.js` (`ALLOWED_ROLES`), and `web-admin/modules/catalog.js` (`rbacMatrix`).
- **SLA Center (`web-admin/modules/slaCenterUi.js`)** now includes live-only decision submission (`decideLateArrivalIncident`) for all 8 SLA decision types with OWNER oversight enforced server-side.

---

## Rollback Instructions (Phase 3)

To revert all Phase 3 edits cleanly without touching Phase 1 or Phase 2 work:
1. Restore backed-up files from `docs/backups/pre-phase3-2027/` (`functions/index.js`, `functions/slaWorkflow.js`, `web-admin/modules/slaCenterUi.js`, `web-admin/app.js`, `.github/workflows/ci.yml`).
2. Remove newly added Phase 3 files if reverting fully: `functions/whatsappClient.js`, `functions/paymobClient.js`, `functions/phase3Integration.test.js`, `functions/.env.example`, `storage.rules`, `.firebaserc.example`.
3. Re-run `npm` syntax checks, Node unit tests, and Firestore Emulator tests to confirm Phase 2 baseline.
