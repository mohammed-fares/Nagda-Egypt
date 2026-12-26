# Nagda Egypt Admin Dashboard

Standalone React + TypeScript + Vite admin web app. It is separate from the Android application and connects to the existing Firebase project and named Firestore database.

## Current implementation
- Firebase email/password sign-in; no public registration.
- Client-side route gate checks trusted Firebase custom claims: `admin === true` or `role === "ADMIN"`. Firestore rules and Cloud Functions remain the actual security boundary.
- Live listeners for root `sos_tickets` and `users` collections.
- Operations map plots only records with valid latitude/longitude fields.
- Marketing screen invokes the existing `dispatchMarketingCampaign` callable function.
- Other sections clearly identify integrations that still need their real collection/schema or server-side workflow.

## Local setup
1. Create a Firebase Web App in the existing Firebase project.
2. Copy `.env.example` to `.env.local` and fill the Web App configuration values. Do not put service-account credentials in this app.
3. Ensure Firebase Authentication Email/Password is enabled and create an administrator account whose custom claims are granted by a trusted server-side process.
4. Run:

```bash
cd admin-dashboard
npm install
npm run dev
```

## Important integration notes
- The Android app currently stores several control-panel settings in local SharedPreferences. Those settings are not automatically shared with this web dashboard. Move shared settings into the existing `system_settings` collection using an admin-only Cloud Function before exposing editing controls.
- The Firestore rules authorize admins through custom claims. A client-side check is only a UI gate and never grants access.
- Wallet balances, payouts, role assignment, KYC approval and other privileged mutations must be performed through verified Cloud Functions/Admin SDK. Do not write wallet balances from the browser.
- SOS data has multiple shapes in the existing codebase (including nested `users/{uid}/sosRequests` and root `sos_tickets`). The current operations feed reads the root `sos_tickets` collection used by existing Cloud Functions. Confirm the canonical production schema before consolidating.
- Map tiles are provided by OpenStreetMap; review usage policy and choose a production tile provider before launch.
- This dashboard is a starter implementation, not yet a production deployment. Firebase Hosting configuration, domain/DNS, security review, indexes, integration tests and real-account validation are still required.
