# Nagda Egypt — Standalone Admin Dashboard (`admin.nagda-egypt.com`)

## Overview
This standalone web portal hosts the 20 administrative sections for **Nagda Egypt – نجدة مصر**, styled with the platform's warm charcoal, champagne gold, emerald, and Cairo bilingual RTL/LTR design system.

## Security & Honesty Principles
- Enforces server-side RBAC via Firebase Auth custom claims (`CUSTOMER`, `TECHNICIAN`, `MERCHANT`, `SUPPORT`, `OPERATIONS`, `FINANCE`, `REVIEWER`, `ADMIN`, `SUPER_ADMIN`).
- Displays zero mock or fabricated operational numbers when unauthenticated or unconfigured.
- Never stores Service Account keys or provider tokens in client code.

## Setup
1. Copy `firebase-config.example.js` to `firebase-config.js` and fill in your Firebase Web App `apiKey` and `appId`.
2. Authorize `admin.nagda-egypt.com` under Firebase Console → Authentication → Settings → Authorized domains.
3. Deploy via Firebase Hosting multisite or Vercel/Cloudflare Pages after owner approval.
