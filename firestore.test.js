const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_nagda";
const BOB_UID = "bob_nagda";
const TECH_UID = "tech_verified";
const ADMIN_UID = "admin_verified";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validNeutralProfile(uid, now) {
  return {
    userId: uid,
    displayName: "أحمد محمود",
    district: "مدينة نصر",
    preferredRole: "CUSTOMER",
    rating: 0,
    cancellationCount: 0,
    kycStatus: "PENDING",
    subscriptionTier: "NONE",
    walletBalanceEgp: 0,
    createdAt: now,
    updatedAt: now,
  };
}

function validInitialSosRequest(created) {
  return {
    vehicleLabel: "Kia Cerato 2020",
    district: "المعادي",
    landmark: "كورنيش المعادي",
    faultCategory: "سخونة",
    descriptionText: "المؤشر وصل للأحمر وفيه بخار",
    arrivalOtp: "5924",
    status: "SEARCHING",
    slaDeadlineMinutes: 20,
    dispatchFeeEgp: 180,
    scooterFeeEgp: 50,
    repairTotalEgp: 0,
    escrowHeld: false,
    warrantyActive: false,
    delayedFlag: false,
    createdAt: created,
    updatedAt: created,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write any Nagda Egypt data", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("vehicles").get()
  );
  await assertFails(
    db
      .collection("users")
      .doc(ALICE_UID)
      .collection("sosRequests")
      .doc("sos_1")
      .set(validInitialSosRequest(new Date(Date.now() - 2000)))
  );
});

test("Owner can only create neutral UserProfile and edit contact fields; privilege/balance tampering is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { admin: true, role: "ADMIN" })
    .firestore();
  const now = new Date(Date.now() - 5000);

  // Reject unsafe self-issued defaults on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validNeutralProfile(ALICE_UID, now),
      walletBalanceEgp: 1250,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validNeutralProfile(ALICE_UID, now),
      preferredRole: "ADMIN",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validNeutralProfile(ALICE_UID, now),
      kycStatus: "VERIFIED",
      subscriptionTier: "GOLD",
      rating: 4.9,
    })
  );

  // Neutral profile succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validNeutralProfile(ALICE_UID, now))
  );

  // Owner can edit safe profile fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "أحمد محمود السيد",
      district: "التجمع الخامس",
      phone: "01012345678",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner cannot mutate authoritative fields
  for (const patch of [
    { preferredRole: "ADMIN" },
    { kycStatus: "VERIFIED" },
    { subscriptionTier: "GOLD" },
    { walletBalanceEgp: 99999 },
    { rating: 5 },
    { cancellationCount: 0, isAdmin: true },
  ]) {
    await assertFails(
      aliceDb.collection("users").doc(ALICE_UID).update({
        ...patch,
        updatedAt: new Date(Date.now() - 1000),
      })
    );
  }

  // Verified admin can moderate role/KYC/tier (but still not wallet balance directly)
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      preferredRole: "MERCHANT",
      kycStatus: "VERIFIED",
      subscriptionTier: "SILVER",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    adminDb.collection("users").doc(ALICE_UID).update({
      walletBalanceEgp: 5000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & owner delete denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).delete());

  // Vehicle CRUD
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("vehicles")
      .doc("veh_1")
      .set({
        brand: "Hyundai",
        model: "Elantra CN7",
        year: 2022,
        fuelType: "PETROL",
        plateNumber: "أ ب ج 1234",
        color: "رمادي",
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("vehicles").get()
  );
});

test("SOS requests lock operational/financial fields to verified admins and preserve OTP & audit trail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { admin: true, role: "ADMIN" })
    .firestore();
  const created = new Date(Date.now() - 10000);
  const sosRefAlice = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("sosRequests")
    .doc("sos_101");
  const sosRefAdmin = adminDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("sosRequests")
    .doc("sos_101");

  // Reject client fabricating escrowHeld=true on create
  await assertFails(
    sosRefAlice.set({
      ...validInitialSosRequest(created),
      escrowHeld: true,
    })
  );

  await assertSucceeds(sosRefAlice.set(validInitialSosRequest(created)));

  // Reject owner spoofing assignment, OTP, or escrow/repair values
  await assertFails(
    sosRefAlice.update({
      arrivalOtp: "0000",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    sosRefAlice.update({
      status: "COMPLETED",
      repairTotalEgp: 520,
      warrantyActive: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner can flag delay
  await assertSucceeds(
    sosRefAlice.update({
      delayedFlag: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified admin handles operational lifecycle
  await assertSucceeds(
    sosRefAdmin.update({
      status: "ASSIGNED",
      assignedTechName: "أحمد حسن - كهرباء وميكانيكا",
      assignedTechPhoneMasked: "010••••2419",
      assignedTechEtaMin: 14,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    sosRefAdmin.update({
      status: "COMPLETED",
      repairTotalEgp: 520,
      escrowHeld: false,
      warrantyActive: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal COMPLETED cannot revert, and delete is denied
  await assertFails(
    sosRefAdmin.update({
      status: "SEARCHING",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(sosRefAlice.delete());

  // Owner can rate COMPLETED job
  await assertSucceeds(
    sosRefAlice.update({
      customerRating: 5,
      ratingComment: "سريع جداً ومحترم",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Wallet ledger is strictly server-only; chat enforces senderRole; marketing requires Admin claim", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { admin: true, role: "ADMIN" })
    .firestore();
  const now = new Date(Date.now() - 3000);

  // Customer chat allowed; SYSTEM spoof denied
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("chatMessages")
      .doc("msg_1")
      .set({
        requestId: "sos_101",
        senderRole: "CUSTOMER",
        text: "أنا واقف جنب الكوبري",
        flaggedFraud: false,
        createdAt: now,
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("chatMessages")
      .doc("msg_sys_spoof")
      .set({
        requestId: "sos_101",
        senderRole: "SYSTEM",
        text: "تم الدفع",
        flaggedFraud: false,
        createdAt: now,
      })
  );

  // Client cannot fabricate wallet transactions
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("walletTransactions")
      .doc("tx_fake")
      .set({
        title: "شحن وهمي",
        amountEgp: 50000,
        txType: "TOPUP",
        referenceId: "fake_1",
        createdAt: now,
      })
  );

  // Marketing campaign creation denied for normal users, allowed for Admin
  const campPayload = {
    topic: "إنقاذ البطارية في مدينة نصر",
    platform: "Instagram Reels",
    campaignType: "PAID",
    targetDistrict: "مدينة نصر",
    copyText: "عربيتك وقفت؟ نجدة مصر توصلك في 20 دقيقة!",
    reelScript: "لقطة سريعة لمحور النصر وقت الزحمة...",
    ctaText: "اطلب النجدة دلوقتي",
    estimatedRoiTag: "CPA متوقع 45 ج.م",
    publishSlot: "5:00 مساءً - ذروة الخروج",
    status: "DRAFT",
    createdAt: now,
    updatedAt: now,
  };
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("marketingCampaigns")
      .doc("camp_1")
      .set(campPayload)
  );
  await assertSucceeds(
    adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("marketingCampaigns")
      .doc("camp_1")
      .set(campPayload)
  );
});

test("Shared sos_tickets separate owner diagnosis, verified tech dispatch, and server-only finance release", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const techDb = testEnv
    .authenticatedContext(TECH_UID, { role: "TECHNICIAN", verified: true })
    .firestore();
  const now = new Date(Date.now() - 5000);
  const ticketRef = aliceDb.collection("sos_tickets").doc("SOS-901");

  await assertSucceeds(
    ticketRef.set({
      ticketId: "SOS-901",
      ownerUid: ALICE_UID,
      status: "EMERGENCY_TRIGGERED",
      customer: {
        uid: ALICE_UID,
        name: "محمد فارس",
        phone: "01012345678",
      },
      vehicle: {
        brandModel: "Hyundai Elantra 2022",
        plateNumber: "أ ب ج 1234",
      },
      location: {
        lat: 30.0444,
        lng: 31.2357,
        address: "محور صفط اللبن",
      },
      finance: {
        depositAmount: 150,
        depositStatus: "LOCKED",
        arrivalOtp: "4829",
      },
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unrelated user denied
  await assertFails(bobDb.collection("sos_tickets").doc("SOS-901").get());

  // Owner attaches diagnosis -> SEARCHING_TECH
  await assertSucceeds(
    ticketRef.update({
      status: "SEARCHING_TECH",
      diagnosis: {
        category: "ميكانيكا",
        quickTags: ["المحرك لا يدور"],
        audioUrl: "",
        photoUrl: "",
        aiSummary: "احتمال ضعف بطارية أو مشكلة بالمارش",
      },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner CANNOT release finance deposit client-side
  await assertFails(
    ticketRef.update({
      status: "ARRIVED",
      finance: {
        depositAmount: 150,
        depositStatus: "RELEASED",
        arrivalOtp: "4829",
      },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Verified tech can read and accept SEARCHING_TECH -> ASSIGNED, cannot touch finance
  await assertSucceeds(techDb.collection("sos_tickets").doc("SOS-901").get());
  await assertFails(
    techDb
      .collection("sos_tickets")
      .doc("SOS-901")
      .update({
        status: "ARRIVED",
        finance: {
          depositAmount: 150,
          depositStatus: "RELEASED",
          arrivalOtp: "4829",
        },
        updatedAt: new Date(Date.now() - 500),
      })
  );
  await assertSucceeds(
    techDb.collection("sos_tickets").doc("SOS-901").update({
      status: "ASSIGNED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ticket delete denied to protect audit trail
  await assertFails(ticketRef.delete());
});

test("system_settings/global_config is read-only for signed-in users and denied for writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("system_settings")
      .doc("global_config")
      .set({
        techResponseTimeoutSec: 45,
        referralRewardEgp: 50,
        autoPilotEnabled: true,
      });
  });

  await assertFails(
    unauthDb.collection("system_settings").doc("global_config").get()
  );
  await assertSucceeds(
    aliceDb.collection("system_settings").doc("global_config").get()
  );
  await assertFails(aliceDb.collection("system_settings").get());
  await assertFails(
    aliceDb
      .collection("system_settings")
      .doc("global_config")
      .update({ referralRewardEgp: 99999 })
  );
});

test("merchant_uploads allow owner create/delete and admin read, deny updates and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { admin: true, role: "ADMIN" })
    .firestore();
  const now = new Date(Date.now() - 3000);
  const uploadRef = aliceDb.collection("merchant_uploads").doc("upl_1");

  await assertSucceeds(
    uploadRef.set({
      merchantId: ALICE_UID,
      rawTextContent: "تيل فرامل أمامي هيونداي إلنترا - 650 ج.م",
      fileType: "text/csv",
      createdAt: now,
    })
  );

  await assertFails(bobDb.collection("merchant_uploads").doc("upl_1").get());
  await assertSucceeds(adminDb.collection("merchant_uploads").doc("upl_1").get());
  await assertFails(uploadRef.update({ rawTextContent: "tampered" }));
  await assertSucceeds(uploadRef.delete());
});
