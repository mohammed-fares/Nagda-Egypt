# Nagda Egypt (نجدة مصر) — Complete Authentication System Repair Report (2027)

**Date:** 2026-12-31  
**Repository:** `https://github.com/mohammed-fares/Nagda-Egypt`  
**Status:** **IN PROGRESS** *(code, backend Custom Token auth, redesigned 4-method UI, CI policy update, and automated JVM/Node tests completed and verified; live provider activation in Firebase Console, Meta WhatsApp secrets, Staging deploy, and real-device QA pending).*  
**Pre-Repair Backup Snapshot:** `docs/backups/pre-auth-repair-2027/`

---

## 1. Root Cause Fixed

Previously:
- `AuthOtpScreen.kt:757` blocked phone registration with the incorrect message: *"يجب تسجيل الدخول أولاً عبر Google أو Apple قبل توثيق رقم الهاتف عبر واتساب الرسمي."*
- `requestWhatsAppOtp` and `verifyWhatsAppOtp` required an existing Google/Apple Firebase session.
- Completing OTP dropped users into `isGuestMode = true` instead of creating a real Firebase Authentication account.
- `MainActivity.kt:171` mistakenly entered guest mode on restart whenever `onboarding_completed` was `true` (affecting logout → subsequent login).
- `.github/workflows/ci.yml:28` blocked `signInWithEmailAndPassword` prior to explicit OWNER authorization.

---

## 2. Four Independent Authentication Methods Implemented

| # | Method | Registration & Sign-In Flow | Backend / Provider Mechanism | Google/Apple Prerequisite? |
| --- | --- | --- | --- | --- |
| 1 | **Mobile Phone + WhatsApp OTP** | Full name (Register) + country code (`+20`, `+966`, `+971`, `+965`, `+974`, `+962`) + mobile number → 6-digit WhatsApp OTP → real Firebase session | `requestWhatsAppAuthOtp` (#54) → `verifyWhatsAppAuthOtp` (#55) → `admin.auth().createCustomToken` → `signInWithCustomToken` | **NO** |
| 2 | **Email & Password** | Name (Register), email, password + confirm password, password reset recovery | Firebase `createUserWithEmailAndPassword`, `signInWithEmailAndPassword`, `sendPasswordResetEmail` *(explicitly OWNER-authorized)* | **NO** |
| 3 | **Google** | Independent sign-up and sign-in with automatic profile completion | Jetpack `CredentialManager` + `GetSignInWithGoogleOption` + `GoogleAuthProvider` | **NO** |
| 4 | **Apple** | Independent sign-up and sign-in with automatic profile completion | Firebase `OAuthProvider.newBuilder("apple.com")` | **NO** |

### Account Linking, Duplicate Prevention & Profile Preservation
- **Safe linking helpers** added in `AuthHelper.kt`: `linkEmailPasswordToCurrentUser`, `linkGoogleAccountToCurrentUser`, and existing `linkSocialProviderToCurrentUser` (Apple/others), plus existing signed-in `requestWhatsAppOtp` / `verifyWhatsAppOtp` (`ACCOUNT_LINKING`).
- **Never merges unverified accounts:** `resolveWhatsAppAccountAction` rejects `REGISTER` when `phone_identities` or Firebase Auth already holds the phone number (`PHONE_ALREADY_REGISTERED` / `PHONE_ALREADY_IN_USE_CONFLICT`).
- **Role isolation:** `validateRegistrationIntent` strictly allows `CUSTOMER`, `TECHNICIAN`, and `MERCHANT` for self-registration; privileged values (`ADMIN`, `OWNER`, etc.) are downgraded safely to `CUSTOMER`.
- **Non-destructive profile sync:** `completeAccountProfileAfterAuth` (#56) preserves existing UIDs, roles, ratings, KYC statuses, wallet balances, and histories.
- **Session & logout fix:** `MainActivity.kt` no longer forces signed-out real-auth users into `isGuestMode` on restart.

---

## 3. Files Created / Modified

- **New Backend Modules:**
  - `/functions/authEngine.js` (country codes, phone normalization, hashed rate-limit IDs, 60s cooldown + 5/hour cap, duplicate/takeover policy, password policy)
  - `/functions/whatsappAuth.js` (`#54 requestWhatsAppAuthOtp`, `#55 verifyWhatsAppAuthOtp`, `#56 completeAccountProfileAfterAuth`)
  - `/functions/authRepair.test.js` (8 automated unit & guardrail tests)
- **Updated Backend & CI:**
  - `/functions/index.js` (now **56** exported Cloud Functions)
  - `/.github/workflows/ci.yml` *(OWNER-authorized update: permitted Firebase email/password APIs while keeping `signInAnonymously`, `AIzaSy...`, and `BEGIN PRIVATE KEY` strictly blocked; added `functions/authRepair.test.js`)*
- **New & Updated Android Files:**
  - `/app/src/main/java/com/example/auth/AuthValidation.kt` (pure Kotlin validation + AR/EN error mapper)
  - `/app/src/main/java/com/example/auth/AuthOtpStepComponents.kt` (country picker, merchant optional commercial fields, 6-digit OTP step)
  - `/app/src/main/java/com/example/auth/AuthOtpScreen.kt` (redesigned bilingual 4-method Register/Sign In UI — incorrect Google/Apple error removed)
  - `/app/src/main/java/com/example/auth/AuthHelper.kt` (Email/Password, reset, WhatsApp Custom Token, safe Email/Google linking)
  - `/app/src/main/java/com/example/auth/OnboardingFlow.kt` (bilingual props + `authMethod` tracking)
  - `/app/src/main/java/com/example/data/NagdaFunctionsClient.kt` (wrappers for #54, #55, #56)
  - `/app/src/main/java/com/example/MainActivity.kt` (safe Firestore profile sync + logout/guest-mode bug fix)
  - `/app/src/test/java/com/example/NagdaAuthRepairTest.kt` (Android JVM validation & error mapping tests)

---

## 4. Security Verification

- **Trusted backend OTP:** 6-digit CSPRNG OTP hashed with salted `scrypt`, verified with `crypto.timingSafeEqual`, single-use (`used: true`), 5-minute expiry, 5-attempt lockout, 60s resend cooldown + 5/hour rate limit.
- **No Meta secrets in Android:** `WHATSAPP_BUSINESS_TOKEN` and `WHATSAPP_PHONE_NUMBER_ID` remain server-only in `process.env`.
- **No SMS or Email OTP fallback:** Strictly WhatsApp Business for phone OTP; Email uses official password + reset link.
- **Anonymous auth & leaked secrets remain blocked:** CI scan continues failing on `signInAnonymously`, `AIzaSy...`, and `BEGIN PRIVATE KEY`.
- **Rollback orphan prevention:** If Firestore transaction fails after `admin.auth().createUser`, `verifyWhatsAppAuthOtp` deletes the newly created Auth user immediately.

---

## 5. Exact Automated Verification Results

| Check | Result |
| --- | --- |
| Cloud Functions Unit, Parity & Auth Tests (7 suites) | **54/54 PASS** (`751.10ms`, 0 failed, 0 skipped) |
| JavaScript Syntax Checks | **36/36 OK** |
| Cloud Functions Exports (`functions/index.js`) | **56 exports** |
| Android Build (`compile_applet`) | **Build succeeded** |
| Android Unit & Robolectric Tests (`:app:testDebugUnitTest`) | **BUILD SUCCESSFUL** (`1m 4s`, includes `NagdaAuthRepairTest`) |
| Firestore Rules Emulator (`firestore.rules` unchanged) | **24/24 PASS** (Phase 3 baseline preserved) |
| Static Security Scan (production paths) | **Clean** *(only test assertion literals in `authRepair.test.js` matched)* |

---

## 6. Required External Actions & Real-Device Acceptance Matrix

> **Honest Status:** Do not declare final commercial completion until Staging deploy and real-device tests pass for every provider below.

1. **Firebase Console (Staging & Prod):** Enable **Email/Password** and **Apple** sign-in providers (Google is already provisioned).
2. **Meta WhatsApp Business:** Set `WHATSAPP_BUSINESS_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID`, and approved template `nagda_otp_auth` (`ar`) in Cloud Functions Secret Manager.
3. **Deploy to Staging First:** Deploy Cloud Functions exports `#54–#56` to Staging before testing on devices.
4. **Real-Device Test Checklist (`UNTESTED` — no physical devices / ADB in this cloud container):**
   - New phone registration via WhatsApp OTP without Google/Apple (`UNTESTED`)
   - New email/password registration without Google/Apple (`UNTESTED`)
   - New Google account registration (`UNTESTED`)
   - New Apple account registration (`UNTESTED`)
   - Existing account sign-in, session persistence, logout & re-login (`UNTESTED`)
   - Wrong/expired WhatsApp OTP, duplicate phone/email, account linking (`UNTESTED`)
   - Customer / Technician / Merchant role isolation (`UNTESTED`)

---

## 7. Rollback Plan

Restore backed-up files from `docs/backups/pre-auth-repair-2027/` and remove `functions/authEngine.js`, `functions/whatsappAuth.js`, `functions/authRepair.test.js`, `AuthValidation.kt`, `AuthOtpStepComponents.kt`, and `NagdaAuthRepairTest.kt` if reverting this repair.
