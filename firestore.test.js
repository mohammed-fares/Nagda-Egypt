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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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
    db.collection("users").doc(ALICE_UID).collection("sosRequests").doc("sos_1").set({
      vehicleLabel: "Hyundai Elantra 2022",
      district: "مدينة نصر",
      landmark: "أمام سيتي ستارز",
      faultCategory: "بطارية",
      descriptionText: "العربية مش بتدور",
      arrivalOtp: "4821",
      status: "SEARCHING",
      slaDeadlineMinutes: 25,
      dispatchFeeEgp: 150,
      scooterFeeEgp: 45,
      repairTotalEgp: 0,
      escrowHeld: true,
      warrantyActive: false,
      createdAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 2000),
    })
  );
});

test("Owner can manage UserProfile and Vehicle, cross-user is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "أحمد محمود",
      district: "مدينة نصر",
      preferredRole: "CUSTOMER",
      rating: 4.9,
      cancellationCount: 0,
      kycStatus: "VERIFIED",
      subscriptionTier: "GOLD",
      walletBalanceEgp: 1250,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Vehicle CRUD
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("veh_1").set({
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

  // Reject @DocumentId `id` inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("veh_2").set({
      id: "veh_2",
      brand: "Toyota",
      model: "Corolla",
      year: 2021,
      fuelType: "PETROL",
      plateNumber: "س ص ع 9876",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("vehicles").get()
  );
});

test("SOS ticket lifecycle respects Arrival OTP immutability and terminal state lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const sosRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("sosRequests")
    .doc("sos_101");

  await assertSucceeds(
    sosRef.set({
      vehicleLabel: "Kia Cerato 2020",
      district: "المعادي",
      landmark: "كورنيش المعادي",
      faultCategory: "سخونة",
      descriptionText: "المؤشر وصل للأحمر وفيه بخار",
      aiDiagnosis: "احتمال نقص مياه الريداتير أو تلف مروحة التبريد",
      aiEstimatedEgp: "350 - 700 ج.م",
      aiUrgency: "عاجل جداً",
      aiRecommendedRole: "ميكانيكي طوارئ متنقل",
      aiSafetyTip: "اقف على جنب واطفي المحرك فوراً",
      arrivalOtp: "5924",
      status: "SEARCHING",
      slaDeadlineMinutes: 20,
      dispatchFeeEgp: 180,
      scooterFeeEgp: 50,
      repairTotalEgp: 0,
      escrowHeld: true,
      warrantyActive: false,
      delayedFlag: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject Arrival OTP tampering
  await assertFails(
    sosRef.update({
      arrivalOtp: "0000",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Transition ASSIGNED -> ARRIVED -> COMPLETED
  await assertSucceeds(
    sosRef.update({
      status: "ASSIGNED",
      assignedTechName: "أحمد حسن - كهرباء وميكانيكا",
      assignedTechPhoneMasked: "010••••2419",
      assignedTechEtaMin: 14,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    sosRef.update({
      status: "COMPLETED",
      repairTotalEgp: 520,
      escrowHeld: false,
      warrantyActive: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal COMPLETED cannot revert to SEARCHING
  await assertFails(
    sosRef.update({
      status: "SEARCHING",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal COMPLETED can accept rating
  await assertSucceeds(
    sosRef.update({
      customerRating: 5,
      ratingComment: "سريع جداً ومحترم",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("SOS request accepts GPS, media, OBD2 fields, validates bounds, and allows cancelling search", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const sosRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("sosRequests")
    .doc("sos_gps_obd");

  await assertSucceeds(
    sosRef.set({
      vehicleLabel: "MG 5 2023",
      district: "التجمع الخامس",
      landmark: "شارع التسعين الشمالي",
      faultCategory: "ميكانيكا",
      descriptionText: "صوت خبط ولمبة Check Engine منورة",
      arrivalOtp: "7319",
      status: "SEARCHING",
      slaDeadlineMinutes: 25,
      dispatchFeeEgp: 160,
      scooterFeeEgp: 45,
      repairTotalEgp: 0,
      escrowHeld: true,
      warrantyActive: false,
      latitude: 30.0259,
      longitude: 31.4913,
      locationLink: "https://maps.google.com/?q=30.0259,31.4913",
      mediaSummary: "صورة واحدة + فيديو قصير",
      obdCodes: "P0300, P0171",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject out-of-range latitude
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sosRequests")
      .doc("sos_bad_lat")
      .set({
        vehicleLabel: "MG 5 2023",
        district: "التجمع الخامس",
        landmark: "شارع التسعين",
        faultCategory: "ميكانيكا",
        descriptionText: "اختبار إحداثيات غير صالحة",
        arrivalOtp: "7319",
        status: "SEARCHING",
        slaDeadlineMinutes: 25,
        dispatchFeeEgp: 160,
        scooterFeeEgp: 45,
        repairTotalEgp: 0,
        escrowHeld: true,
        warrantyActive: false,
        latitude: 200,
        longitude: 31.4913,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Transition SEARCHING -> CANCELLED with escrow release
  await assertSucceeds(
    sosRef.update({
      status: "CANCELLED",
      escrowHeld: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cancelled ticket cannot revert to ASSIGNED
  await assertFails(
    sosRef.update({
      status: "ASSIGNED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Chat messages and wallet ledger are immutable, marketing campaigns work", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 3000);

  const msgRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("chatMessages")
    .doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      requestId: "sos_101",
      senderRole: "CUSTOMER",
      text: "أنا واقف جنب الكوبري",
      flaggedFraud: false,
      createdAt: now,
    })
  );
  await assertFails(msgRef.update({ text: "tampered" }));

  const txRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("walletTransactions")
    .doc("tx_1");
  await assertSucceeds(
    txRef.set({
      title: "حجز عربون جدية",
      amountEgp: -180,
      txType: "ESCROW_HOLD",
      referenceId: "sos_101",
      createdAt: now,
    })
  );
  await assertFails(txRef.delete());

  const campRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("marketingCampaigns")
    .doc("camp_1");
  await assertSucceeds(
    campRef.set({
      topic: "إنقاذ البطارية في مدينة نصر",
      platform: "Instagram Reels",
      campaignType: "PAID",
      targetDistrict: "مدينة نصر",
      copyText: "عربيتك وقفت؟ نجدة إيجيبت توصلك في 20 دقيقة!",
      reelScript: "لقطة سريعة لمحور النصر وقت الزحمة...",
      ctaText: "اطلب النجدة دلوقتي",
      estimatedRoiTag: "CPA متوقع 45 ج.م",
      publishSlot: "5:00 مساءً - ذروة الخروج",
      status: "DRAFT",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    campRef.update({
      status: "SCHEDULED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("chatMessages").doc("msg_future").set({
      requestId: "sos_101",
      senderRole: "CUSTOMER",
      text: "future",
      flaggedFraud: false,
      createdAt: new Date(Date.now() + 120000),
    })
  );
});
