const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const SHIRPUR_CITY_ID = "11111111-1111-4111-8111-111111111001";
const KARVAND_ID = "22222222-2222-4222-8222-222222222001";
const CAT_ELECTRICAL_ID = "33333333-3333-4333-8333-333333333001";

const ALICE_UID = "alice_customer_1";
const BOB_UID = "bob_customer_2";
const PARTNER_UID = "partner_raj_1";
const ADMIN_UID = "ops_admin_1";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTimestamp(msAgo = 1000) {
  return new Date(Date.now() - msAgo);
}

function futureTimestamp() {
  return new Date(Date.now() + 60000);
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

test("Unauthenticated users are denied all Firestore reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb
      .collection("public_partners")
      .where("cityId", "==", SHIRPUR_CITY_ID)
      .where("published", "==", true)
      .get()
  );
  await assertFails(
    unauthDb.collection("bookings").where("customerId", "==", ALICE_UID).get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );
});

test("User account creation, partial update, cross-user denial, and timestamp tamper rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTimestamp(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Shirpur",
      email: "alice@example.com",
      phoneVerified: false,
      selectedLocalityId: KARVAND_ID,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      selectedLocalityId: "22222222-2222-4222-8222-222222222002",
      updatedAt: pastTimestamp(500),
    })
  );

  // Tampered future timestamp fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      selectedLocalityId: KARVAND_ID,
      updatedAt: futureTimestamp(),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastTimestamp(200),
      updatedAt: pastTimestamp(200),
    })
  );

  // Cross-user read and write fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastTimestamp(100),
    })
  );
});

test("Admin gate requires email_verified=true or admins/{uid} record", async () => {
  // Unverified spoofed owner email fails
  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: "goskillset@gmail.com",
      email_verified: false,
    })
    .firestore();
  await assertFails(spoofedAdminDb.collection("audit_events").get());

  // Verified owner email succeeds
  const ownerAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "goskillset@gmail.com",
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(ownerAdminDb.collection("audit_events").get());
  await assertSucceeds(
    ownerAdminDb.collection("admins").doc("staff_2").set({
      uid: "staff_2",
      email: "staff2@nearseva.in",
      cityId: SHIRPUR_CITY_ID,
      opsScopes: ["support"],
      active: true,
      createdAt: pastTimestamp(),
      updatedAt: pastTimestamp(),
    })
  );
});

test("Partner anti-self-elevation, aadhaar block, and verified schedule update parity", async () => {
  const partnerDb = testEnv.authenticatedContext(PARTNER_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastTimestamp(10000);

  // Self-publishing or self-approving public_partners fails
  await assertFails(
    partnerDb.collection("public_partners").doc(PARTNER_UID).set({
      partnerId: PARTNER_UID,
      displayName: "Rajesh Electricals",
      cityId: SHIRPUR_CITY_ID,
      primaryLocalityId: KARVAND_ID,
      serviceLocalityIds: [KARVAND_ID],
      languages: ["Marathi", "Hindi"],
      hourlyRatePaise: 24900,
      minBillableMinutes: 60,
      acceptedCategories: [CAT_ELECTRICAL_ID],
      experienceYears: 5,
      ratingAvg: 0.0,
      reviewCount: 0,
      availableNow: true,
      published: true,
      suspended: false,
      verificationStatus: "approved",
      nextSlotIst: "Today 4:00 PM IST",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid draft public_partners creation succeeds
  await assertSucceeds(
    partnerDb.collection("public_partners").doc(PARTNER_UID).set({
      partnerId: PARTNER_UID,
      displayName: "Rajesh Electricals",
      bio: "Wiring and MCB specialist in Shirpur",
      cityId: SHIRPUR_CITY_ID,
      primaryLocalityId: KARVAND_ID,
      serviceLocalityIds: [KARVAND_ID],
      languages: ["Marathi", "Hindi"],
      hourlyRatePaise: 24900,
      minBillableMinutes: 60,
      acceptedCategories: [CAT_ELECTRICAL_ID],
      experienceYears: 5,
      ratingAvg: 0.0,
      reviewCount: 0,
      availableNow: true,
      published: false,
      suspended: false,
      verificationStatus: "under_review",
      nextSlotIst: "Today 4:00 PM IST",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Raw aadhaarNumber inside partner_private fails
  await assertFails(
    partnerDb.collection("partner_private").doc(PARTNER_UID).set({
      partnerId: PARTNER_UID,
      aadhaarNumber: "123456789012",
      displayName: "Rajesh Electricals",
      cityId: SHIRPUR_CITY_ID,
      primaryLocalityId: KARVAND_ID,
      serviceLocalityIds: [KARVAND_ID],
      languages: ["Marathi", "Hindi"],
      experienceYears: 5,
      hourlyRatePaise: 24900,
      minBillableMinutes: 60,
      acceptedCategories: [CAT_ELECTRICAL_ID],
      kycStatus: "under_review",
      idRoute: "alt_govt_id",
      kycConsentAccepted: true,
      bankStatus: "pending",
      payoutsPaused: true,
      maskedBankLabel: "SBI ****4821",
      published: false,
      suspended: false,
      availableNow: true,
      availabilitySlots: [{ dayOfWeek: 1, startTimeIst: "09:00", endTimeIst: "19:30", isAvailable: true }],
      oneOffSlots: [],
      serviceRates: [{ categoryId: CAT_ELECTRICAL_ID, pricePaise: 24900, durationMinutes: 60, isActive: true }],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partner_private creation with full KYC & bank details succeeds
  await assertSucceeds(
    partnerDb.collection("partner_private").doc(PARTNER_UID).set({
      partnerId: PARTNER_UID,
      displayName: "Rajesh Electricals",
      legalFullName: "Rajesh Ramesh Mahajan",
      dateOfBirth: "15/08/1992",
      expertiseField: "Electrician & Split AC",
      cityId: SHIRPUR_CITY_ID,
      primaryLocalityId: KARVAND_ID,
      serviceLocalityIds: [KARVAND_ID],
      languages: ["Marathi", "Hindi"],
      experienceYears: 5,
      hourlyRatePaise: 35000,
      minBillableMinutes: 60,
      acceptedCategories: [CAT_ELECTRICAL_ID],
      kycStatus: "under_review",
      idRoute: "aadhaar_pan_kyc",
      kycConsentAccepted: true,
      aadhaarDocRef: `${PARTNER_UID}/aadhaar_123.jpg`,
      panDocRef: `${PARTNER_UID}/pan_123.jpg`,
      bankStatus: "pending",
      payoutsPaused: true,
      maskedBankLabel: "SBI ****4821",
      bankName: "State Bank of India",
      bankAccountNumber: "309182734821",
      ifscCode: "SBIN0001234",
      published: false,
      suspended: false,
      availableNow: true,
      availabilitySlots: [{ dayOfWeek: 1, startTimeIst: "09:00", endTimeIst: "19:30", isAvailable: true }],
      oneOffSlots: [],
      serviceRates: [{ categoryId: CAT_ELECTRICAL_ID, pricePaise: 35000, durationMinutes: 60, isActive: true }],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Customer cannot read partner_private; Admin can read and approve
  await assertFails(aliceDb.collection("partner_private").doc(PARTNER_UID).get());
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "goskillset@gmail.com",
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(adminDb.collection("partner_private").get());
  await assertSucceeds(
    adminDb.collection("partner_private").doc(PARTNER_UID).update({
      kycStatus: "verified",
      bankStatus: "verified",
      payoutsPaused: false,
      published: true,
      updatedAt: pastTimestamp(200),
    })
  );

  // Unfiltered public_partners list query fails; published+cityId query succeeds
  await assertFails(aliceDb.collection("public_partners").get());
  await assertSucceeds(
    aliceDb
      .collection("public_partners")
      .where("cityId", "==", SHIRPUR_CITY_ID)
      .where("published", "==", true)
      .get()
  );
});

test("Booking full lifecycle, query scoping, OTP, quote revision, review, and terminal lock", async () => {
  const created = pastTimestamp(20000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("public_partners").doc(PARTNER_UID).set({
      partnerId: PARTNER_UID,
      displayName: "Rajesh Electricals",
      cityId: SHIRPUR_CITY_ID,
      primaryLocalityId: KARVAND_ID,
      serviceLocalityIds: [KARVAND_ID],
      languages: ["Marathi"],
      hourlyRatePaise: 24900,
      minBillableMinutes: 60,
      acceptedCategories: [CAT_ELECTRICAL_ID],
      experienceYears: 5,
      ratingAvg: 4.8,
      reviewCount: 12,
      availableNow: true,
      published: true,
      suspended: false,
      verificationStatus: "approved",
      nextSlotIst: "Today 4:00 PM IST",
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const partnerDb = testEnv.authenticatedContext(PARTNER_UID).firestore();
  const bookingId = "bk_shirpur_101";

  // Customer creates requested booking (without @DocumentId "id" field)
  await assertSucceeds(
    aliceDb.collection("bookings").doc(bookingId).set({
      bookingCode: "NS-SHP-1001",
      bookingToken: "NS-ABCD-EFGH",
      customerId: ALICE_UID,
      partnerId: PARTNER_UID,
      cityId: SHIRPUR_CITY_ID,
      localityId: KARVAND_ID,
      categoryId: CAT_ELECTRICAL_ID,
      serviceAddress: "Plot 12, Karvand Naka, Shirpur 425405",
      scheduledStartUtc: "2026-12-08T10:00:00Z",
      scheduledEndUtc: "2026-12-08T11:00:00Z",
      status: "requested",
      urgent: false,
      durationMinutes: 60,
      acceptedRatePaise: 24900,
      labourAmountPaise: 24900,
      platformFeePaise: 2900,
      urgencyFeePaise: 0,
      taxAmountPaise: 5004,
      cancellationFeePaise: 0,
      quotedPricePaise: 32804,
      quoteVersion: 1,
      enRouteSharingActive: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Scoped queries succeed; unfiltered list fails; third party Bob denied
  await assertFails(aliceDb.collection("bookings").get());
  await assertSucceeds(
    aliceDb.collection("bookings").where("customerId", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    partnerDb.collection("bookings").where("partnerId", "==", PARTNER_UID).get()
  );
  await assertFails(bobDb.collection("bookings").doc(bookingId).get());

  // Partner accepts -> en_route -> arrived
  await assertSucceeds(
    partnerDb.collection("bookings").doc(bookingId).update({
      status: "accepted",
      updatedAt: pastTimestamp(5000),
    })
  );
  await assertSucceeds(
    partnerDb.collection("bookings").doc(bookingId).update({
      status: "en_route",
      enRouteSharingActive: true,
      enRouteLat: 21.35,
      enRouteLng: 74.88,
      updatedAt: pastTimestamp(4000),
    })
  );
  await assertSucceeds(
    partnerDb.collection("bookings").doc(bookingId).update({
      status: "arrived",
      enRouteSharingActive: false,
      updatedAt: pastTimestamp(3000),
    })
  );

  // Customer issues OTP challenge hash
  await assertSucceeds(
    aliceDb.collection("bookings").doc(bookingId).update({
      otpCodeHash: "abcdef1234567890",
      otpExpiresAtUtc: "2026-12-08T10:30:00Z",
      otpAttemptCount: 0,
      updatedAt: pastTimestamp(2500),
    })
  );

  // Partner starts job -> completion_requested
  await assertSucceeds(
    partnerDb.collection("bookings").doc(bookingId).update({
      status: "in_progress",
      updatedAt: pastTimestamp(2000),
    })
  );

  // Partner proposes quote revision -> Customer approves
  await assertSucceeds(
    partnerDb
      .collection("bookings")
      .doc(bookingId)
      .collection("quote_revisions")
      .doc("rev_2")
      .set({
        bookingId,
        customerId: ALICE_UID,
        partnerId: PARTNER_UID,
        quoteVersion: 2,
        addedMinutes: 30,
        addedLabourPaise: 12450,
        materialsPaise: 5000,
        materialsDescription: "MCB switch replacement",
        newTotalPaise: 53395,
        status: "pending_customer_approval",
        createdAt: pastTimestamp(1800),
        updatedAt: pastTimestamp(1800),
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("bookings")
      .doc(bookingId)
      .collection("quote_revisions")
      .doc("rev_2")
      .update({
        status: "approved",
        updatedAt: pastTimestamp(1500),
      })
  );
  await assertSucceeds(
    aliceDb.collection("bookings").doc(bookingId).update({
      quotedPricePaise: 53395,
      quoteVersion: 2,
      updatedAt: pastTimestamp(1400),
    })
  );

  // Partner requests completion -> Customer confirms completed -> Customer leaves review
  await assertSucceeds(
    partnerDb.collection("bookings").doc(bookingId).update({
      status: "completion_requested",
      updatedAt: pastTimestamp(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("bookings").doc(bookingId).update({
      status: "completed",
      updatedAt: pastTimestamp(800),
    })
  );
  await assertSucceeds(
    aliceDb
      .collection("bookings")
      .doc(bookingId)
      .collection("reviews")
      .doc(ALICE_UID)
      .set({
        bookingId,
        customerId: ALICE_UID,
        partnerId: PARTNER_UID,
        rating: 5,
        comment: "Prompt, clean work in Karvand Naka.",
        acceptedContentRules: true,
        createdAt: pastTimestamp(500),
      })
  );

  // Verify cancelled booking cannot be reopened (terminal state lock)
  const cancelledId = "bk_cancelled_1";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("bookings").doc(cancelledId).set({
      bookingCode: "NS-SHP-1002",
      bookingToken: "NS-XXXX-YYYY",
      customerId: ALICE_UID,
      partnerId: PARTNER_UID,
      cityId: SHIRPUR_CITY_ID,
      localityId: KARVAND_ID,
      categoryId: CAT_ELECTRICAL_ID,
      serviceAddress: "Main Road, Shirpur",
      scheduledStartUtc: "2026-12-09T10:00:00Z",
      scheduledEndUtc: "2026-12-09T11:00:00Z",
      status: "cancelled",
      urgent: false,
      durationMinutes: 60,
      acceptedRatePaise: 24900,
      labourAmountPaise: 24900,
      platformFeePaise: 2900,
      urgencyFeePaise: 0,
      taxAmountPaise: 5004,
      cancellationFeePaise: 0,
      quotedPricePaise: 32804,
      quoteVersion: 1,
      enRouteSharingActive: false,
      createdAt: created,
      updatedAt: created,
    });
  });
  await assertFails(
    aliceDb.collection("bookings").doc(cancelledId).update({
      status: "requested",
      updatedAt: pastTimestamp(100),
    })
  );
});

test("Partner service category cap allows up to 3 categories and rejects a 4th", async () => {
  const partnerDb = testEnv.authenticatedContext(PARTNER_UID).firestore();
  const created = pastTimestamp(10000);
  const threeCats = [
    "33333333-3333-4333-8333-333333333001",
    "33333333-3333-4333-8333-333333333002",
    "33333333-3333-4333-8333-333333333009", // TV & Cable Repair
  ];
  const fourCats = [
    ...threeCats,
    "33333333-3333-4333-8333-333333333003",
  ];

  // 4 categories in public_partners must fail
  await assertFails(
    partnerDb.collection("public_partners").doc(PARTNER_UID).set({
      partnerId: PARTNER_UID,
      displayName: "Amit TV & Electricals",
      cityId: SHIRPUR_CITY_ID,
      primaryLocalityId: KARVAND_ID,
      serviceLocalityIds: [KARVAND_ID],
      languages: ["Marathi", "Hindi"],
      hourlyRatePaise: 29900,
      minBillableMinutes: 60,
      acceptedCategories: fourCats,
      experienceYears: 4,
      ratingAvg: 0.0,
      reviewCount: 0,
      availableNow: true,
      published: false,
      suspended: false,
      verificationStatus: "under_review",
      nextSlotIst: "Today 4:00 PM IST",
      createdAt: created,
      updatedAt: created,
    })
  );

  // 3 categories in public_partners must succeed
  await assertSucceeds(
    partnerDb.collection("public_partners").doc(PARTNER_UID).set({
      partnerId: PARTNER_UID,
      displayName: "Amit TV & Electricals",
      cityId: SHIRPUR_CITY_ID,
      primaryLocalityId: KARVAND_ID,
      serviceLocalityIds: [KARVAND_ID],
      languages: ["Marathi", "Hindi"],
      hourlyRatePaise: 29900,
      minBillableMinutes: 60,
      acceptedCategories: threeCats,
      experienceYears: 4,
      ratingAvg: 0.0,
      reviewCount: 0,
      availableNow: true,
      published: false,
      suspended: false,
      verificationStatus: "under_review",
      nextSlotIst: "Today 4:00 PM IST",
      createdAt: created,
      updatedAt: created,
    })
  );

  // 4 categories in partner_private must fail
  await assertFails(
    partnerDb.collection("partner_private").doc(PARTNER_UID).set({
      partnerId: PARTNER_UID,
      displayName: "Amit TV & Electricals",
      cityId: SHIRPUR_CITY_ID,
      primaryLocalityId: KARVAND_ID,
      serviceLocalityIds: [KARVAND_ID],
      languages: ["Marathi", "Hindi"],
      experienceYears: 4,
      hourlyRatePaise: 29900,
      minBillableMinutes: 60,
      acceptedCategories: fourCats,
      kycStatus: "under_review",
      idRoute: "aadhaar_pan_kyc",
      kycConsentAccepted: true,
      bankStatus: "pending",
      payoutsPaused: true,
      maskedBankLabel: "SBI ****4821",
      published: false,
      suspended: false,
      availableNow: true,
      availabilitySlots: [],
      oneOffSlots: [],
      serviceRates: fourCats.map((categoryId) => ({
        categoryId,
        hourlyRatePaise: 29900,
        minBillableMinutes: 60,
      })),
      createdAt: created,
      updatedAt: created,
    })
  );

  // 3 categories in partner_private must succeed
  await assertSucceeds(
    partnerDb.collection("partner_private").doc(PARTNER_UID).set({
      partnerId: PARTNER_UID,
      displayName: "Amit TV & Electricals",
      cityId: SHIRPUR_CITY_ID,
      primaryLocalityId: KARVAND_ID,
      serviceLocalityIds: [KARVAND_ID],
      languages: ["Marathi", "Hindi"],
      experienceYears: 4,
      hourlyRatePaise: 29900,
      minBillableMinutes: 60,
      acceptedCategories: threeCats,
      kycStatus: "under_review",
      idRoute: "aadhaar_pan_kyc",
      kycConsentAccepted: true,
      bankStatus: "pending",
      payoutsPaused: true,
      maskedBankLabel: "SBI ****4821",
      published: false,
      suspended: false,
      availableNow: true,
      availabilitySlots: [],
      oneOffSlots: [],
      serviceRates: threeCats.map((categoryId) => ({
        categoryId,
        hourlyRatePaise: 29900,
        minBillableMinutes: 60,
      })),
      createdAt: created,
      updatedAt: created,
    })
  );
});

