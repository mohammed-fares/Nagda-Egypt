const { test, before, after, beforeEach } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('/usr/local/lib/node_modules/@firebase/rules-unit-testing');
const {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  serverTimestamp,
} = require('/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/firestore');

const PROJECT_ID = 'demo-no-project';
const DB_ID = 'ai-studio-android-754b960c-dbd0-4eaa-a0a4-b3652f0691cc';

let testEnv;

before(async () => {
  const hostPort = process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8085';
  const [host, portStr] = hostPort.split(':');
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host,
      port: Number(portStr),
      databaseId: DB_ID,
      rules: fs.readFileSync('firestore.rules', 'utf8'),
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

function neutralProfile(uid, extra = {}) {
  return {
    userId: uid,
    displayName: 'Test User',
    phone: '01012345678',
    district: 'مدينة نصر',
    preferredRole: 'CUSTOMER',
    rating: 0,
    cancellationCount: 0,
    kycStatus: 'PENDING',
    subscriptionTier: 'NONE',
    walletBalanceEgp: 0,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...extra,
  };
}

function validSosTicket(ticketId, ownerUid, extra = {}) {
  return {
    ticketId,
    ownerUid,
    status: 'NEW',
    customer: { uid: ownerUid, name: 'Mohamed', phone: '01012345678' },
    vehicle: { brandModel: 'Toyota Corolla 2022', plateNumber: 'أ ب ج 123' },
    location: { lat: 30.05, lng: 31.34, address: 'مدينة نصر' },
    finance: { depositAmount: 150, depositStatus: 'LOCKED' },
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...extra,
  };
}

test('Unauthenticated users cannot read or write profiles', async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore(DB_ID);
  await assertFails(getDoc(doc(unauthDb, 'users/alice')));
  await assertFails(setDoc(doc(unauthDb, 'users/alice'), neutralProfile('alice')));
});

test('Owner can create neutral profile but cannot self-elevate role/KYC/balance', async () => {
  const aliceDb = testEnv.authenticatedContext('alice', { role: 'CUSTOMER' }).firestore(DB_ID);
  await assertFails(setDoc(doc(aliceDb, 'users/alice'), neutralProfile('alice', { preferredRole: 'ADMIN' })));
  await assertFails(setDoc(doc(aliceDb, 'users/alice'), neutralProfile('alice', { walletBalanceEgp: 5000 })));
  await assertSucceeds(setDoc(doc(aliceDb, 'users/alice'), neutralProfile('alice')));

  // Owner can update displayName/district only
  await assertSucceeds(updateDoc(doc(aliceDb, 'users/alice'), { displayName: 'Alice Updated', updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(aliceDb, 'users/alice'), { kycStatus: 'VERIFIED', updatedAt: serverTimestamp() }));
});

test('Reviewer can update kycStatus only; cannot alter role or wallet', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(DB_ID), 'users/tech1'), neutralProfile('tech1', { preferredRole: 'TECHNICIAN' }));
  });
  const reviewerDb = testEnv.authenticatedContext('rev1', { role: 'REVIEWER' }).firestore(DB_ID);
  await assertSucceeds(updateDoc(doc(reviewerDb, 'users/tech1'), { kycStatus: 'VERIFIED', updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(reviewerDb, 'users/tech1'), { preferredRole: 'ADMIN', updatedAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(reviewerDb, 'users/tech1'), { walletBalanceEgp: 999, updatedAt: serverTimestamp() }));
});

test('SUPER_ADMIN can delete user; regular ADMIN cannot', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(DB_ID), 'users/bob'), neutralProfile('bob'));
  });
  const adminDb = testEnv.authenticatedContext('adm1', { role: 'ADMIN', admin: true }).firestore(DB_ID);
  const superDb = testEnv.authenticatedContext('sup1', { role: 'SUPER_ADMIN', admin: true }).firestore(DB_ID);
  await assertFails(deleteDoc(doc(adminDb, 'users/bob')));
  await assertSucceeds(deleteDoc(doc(superDb, 'users/bob')));
});

test('Wallet ledger is strictly server-only for writes', async () => {
  const aliceDb = testEnv.authenticatedContext('alice').firestore(DB_ID);
  const adminDb = testEnv.authenticatedContext('adm1', { role: 'ADMIN', admin: true }).firestore(DB_ID);
  await assertFails(setDoc(doc(aliceDb, 'users/alice/walletTransactions/tx1'), { title: 'Hack', amountEgp: 500, txType: 'TOPUP', referenceId: 'r1', createdAt: serverTimestamp() }));
  await assertFails(setDoc(doc(adminDb, 'users/alice/walletTransactions/tx1'), { title: 'Manual', amountEgp: 500, txType: 'TOPUP', referenceId: 'r1', createdAt: serverTimestamp() }));
});

test('SOS ticket blocks plaintext arrivalOtp on main doc and isolates secrets/arrival from technicians', async () => {
  const aliceDb = testEnv.authenticatedContext('alice', { role: 'CUSTOMER' }).firestore(DB_ID);
  const techDb = testEnv.authenticatedContext('tech1', { role: 'TECHNICIAN', verified: true }).firestore(DB_ID);
  const opsDb = testEnv.authenticatedContext('ops1', { role: 'OPERATIONS' }).firestore(DB_ID);

  // Plaintext OTP inside main sos_tickets document is REJECTED
  await assertFails(setDoc(doc(aliceDb, 'sos_tickets/t_bad'), validSosTicket('t_bad', 'alice', {
    finance: { depositAmount: 150, depositStatus: 'LOCKED', arrivalOtp: '1234' },
  })));

  // Clean ticket + isolated secrets/arrival SUCCEEDS
  await assertSucceeds(setDoc(doc(aliceDb, 'sos_tickets/t_ok'), validSosTicket('t_ok', 'alice')));
  await assertSucceeds(setDoc(doc(aliceDb, 'sos_tickets/t_ok/secrets/arrival'), {
    ownerUid: 'alice',
    arrivalOtp: '4829',
    createdAt: serverTimestamp(),
  }));

  // Owner & Ops can read secret OTP; verified technician CANNOT read secret OTP!
  await assertSucceeds(getDoc(doc(aliceDb, 'sos_tickets/t_ok/secrets/arrival')));
  await assertSucceeds(getDoc(doc(opsDb, 'sos_tickets/t_ok/secrets/arrival')));
  await assertFails(getDoc(doc(techDb, 'sos_tickets/t_ok/secrets/arrival')));

  // Verified tech can still read the public ticket summary
  await assertSucceeds(getDoc(doc(techDb, 'sos_tickets/t_ok')));
});

test('FCM device tokens and notifications inbox enforce owner scoping', async () => {
  const aliceDb = testEnv.authenticatedContext('alice', { role: 'CUSTOMER' }).firestore(DB_ID);
  const bobDb = testEnv.authenticatedContext('bob', { role: 'CUSTOMER' }).firestore(DB_ID);

  await assertSucceeds(setDoc(doc(aliceDb, 'users/alice/devices/dev_1'), {
    token: 'fcm_token_placeholder_1234567890',
    platform: 'ANDROID',
    role: 'CUSTOMER',
    updatedAt: serverTimestamp(),
  }));
  await assertFails(getDoc(doc(bobDb, 'users/alice/devices/dev_1')));

  // Notifications cannot be created by clients
  await assertFails(setDoc(doc(aliceDb, 'users/alice/notifications/n1'), { title: 'Spoof', read: false }));
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(DB_ID), 'users/alice/notifications/n1'), { title: 'Update', body: 'Safe', read: false });
  });
  await assertSucceeds(updateDoc(doc(aliceDb, 'users/alice/notifications/n1'), { read: true, readAt: serverTimestamp() }));
  await assertFails(updateDoc(doc(aliceDb, 'users/alice/notifications/n1'), { title: 'Tampered' }));
});

test('Merchant cloud products/orders/invoices enforce merchant ownership and server-only invoices', async () => {
  const merchantDb = testEnv.authenticatedContext('m1', { role: 'MERCHANT', verified: true }).firestore(DB_ID);
  const buyerDb = testEnv.authenticatedContext('b1', { role: 'CUSTOMER' }).firestore(DB_ID);

  await assertSucceeds(setDoc(doc(merchantDb, 'merchants/m1/products/p1'), {
    name: 'Battery 70A',
    category: 'كهرباء',
    priceEgp: 2450,
    stockQty: 10,
    updatedAt: serverTimestamp(),
  }));
  await assertFails(setDoc(doc(buyerDb, 'merchants/m1/products/p2'), {
    name: 'Fake',
    category: 'كهرباء',
    priceEgp: 10,
    stockQty: 1,
    updatedAt: serverTimestamp(),
  }));
  await assertFails(setDoc(doc(merchantDb, 'merchants/m1/invoices/inv1'), {
    buyerUid: 'b1',
    totalEgp: 2450,
  }));
});

test('Audit logs and contact inquiries are strictly server-only for writes', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminFs = ctx.firestore(DB_ID);
    await setDoc(doc(adminFs, 'audit_logs/a1'), { actorUid: 'sys', action: 'TEST', targetPath: 'users/c1', createdAt: serverTimestamp() });
    await setDoc(doc(adminFs, 'contact_inquiries/i1'), { name: 'User', email: 'u@e.com', message: 'Hello world', status: 'NEW', createdAt: serverTimestamp() });
  });

  const customerDb = testEnv.authenticatedContext('audit_cust_1', { role: 'CUSTOMER' }).firestore(DB_ID);
  const supportDb = testEnv.authenticatedContext('audit_supp_1', { role: 'SUPPORT' }).firestore(DB_ID);
  const financeDb = testEnv.authenticatedContext('audit_fin_1', { role: 'FINANCE' }).firestore(DB_ID);

  await assertFails(setDoc(doc(customerDb, 'audit_logs/a2'), { action: 'SPOOF' }));
  await assertFails(getDoc(doc(customerDb, 'audit_logs/a1')));
  await assertFails(setDoc(doc(customerDb, 'contact_inquiries/i2'), { name: 'Spam' }));
  await assertSucceeds(getDoc(doc(financeDb, 'audit_logs/a1')));
  await assertSucceeds(getDoc(doc(supportDb, 'contact_inquiries/i1')));
  await assertFails(getDoc(doc(customerDb, 'contact_inquiries/i1')));
});

test('Marketing campaigns remain Admin-only', async () => {
  const aliceDb = testEnv.authenticatedContext('alice', { role: 'CUSTOMER' }).firestore(DB_ID);
  const adminDb = testEnv.authenticatedContext('adm1', { role: 'ADMIN', admin: true }).firestore(DB_ID);
  const camp = {
    topic: 'Winter Check',
    platform: 'Meta',
    campaignType: 'ORGANIC',
    targetDistrict: 'مدينة نصر',
    copyText: 'Copy',
    reelScript: 'Script',
    ctaText: 'Book',
    estimatedRoiTag: 'TBD',
    publishSlot: '8 PM',
    status: 'DRAFT',
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
  await assertFails(setDoc(doc(aliceDb, 'users/alice/marketingCampaigns/c1'), camp));
  await assertSucceeds(setDoc(doc(adminDb, 'users/alice/marketingCampaigns/c1'), camp));
});
