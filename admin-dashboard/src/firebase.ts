import { initializeApp } from "firebase/app";
import { getAuth } from "firebase/auth";
import { getFirestore } from "firebase/firestore";
import { getFunctions } from "firebase/functions";

const required = ["VITE_FIREBASE_API_KEY", "VITE_FIREBASE_AUTH_DOMAIN", "VITE_FIREBASE_PROJECT_ID", "VITE_FIREBASE_APP_ID"] as const;
const missing = required.filter((key) => !import.meta.env[key]);
if (missing.length) {
  console.warn("Firebase web configuration is incomplete:", missing.join(", "));
}

const app = initializeApp({
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY,
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN,
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID || "ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc",
  appId: import.meta.env.VITE_FIREBASE_APP_ID,
  messagingSenderId: import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID,
  storageBucket: import.meta.env.VITE_FIREBASE_STORAGE_BUCKET
});

export const auth = getAuth(app);
export const db = getFirestore(app, "ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc");
export const functions = getFunctions(app);
