const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const EMPLOYER_UID = "employer_alice";
const WORKER_UID = "worker_ben";
const OTHER_UID = "stranger_charlie";
const ADMIN_EMAIL = "LanceTyller@gmail.com";
const ADMIN_UID = "admin_lance";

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

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("service_listings").where("active", "==", true).get());
  await assertFails(unauthDb.collection("users").doc(EMPLOYER_UID).get());
  await assertFails(unauthDb.collection("bookings").where("participantIds", "array-contains", EMPLOYER_UID).get());
});

test("User profile: owner create/read/update succeeds; cross-user PII read fails", async () => {
  const aliceDb = testEnv.authenticatedContext(EMPLOYER_UID).firestore();
  const bobDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(EMPLOYER_UID).set({
      userId: EMPLOYER_UID,
      displayName: "Alice Employer",
      email: "alice@example.com",
      activeRole: "employer",
      location: "Westlands",
      serviceInterests: ["house_cleaning"],
      favoriteWorkerIds: [],
      onboardingDone: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(EMPLOYER_UID).get());
  await assertFails(bobDb.collection("users").doc(EMPLOYER_UID).get());
  await assertFails(bobDb.collection("users").where("userId", "==", EMPLOYER_UID).get());

  // Shadow update with extra field must fail
  await assertFails(
    aliceDb.collection("users").doc(EMPLOYER_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(EMPLOYER_UID).update({
      activeRole: "worker",
      updatedAt: pastDate(1000),
    })
  );
});

test("Service listings: worker create, active marketplace query, and self-verification block", async () => {
  const workerDb = testEnv.authenticatedContext(WORKER_UID).firestore();
  const employerDb = testEnv.authenticatedContext(EMPLOYER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const now = pastDate(10000);

  // Worker cannot self-verify or self-feature on create
  await assertFails(
    workerDb.collection("service_listings").doc("listing_bad").set({
      workerId: WORKER_UID,
      workerName: "Ben Worker",
      category: "house_cleaning",
      title: "Sparkling Home Cleaning",
      description: "Full deep clean for apartments and family homes.",
      pricingType: "hourly",
      priceAmount: 25,
      serviceArea: "Kilimani",
      availabilityDays: ["Mon", "Wed", "Fri"],
      verificationStatus: "verified",
      featured: false,
      active: true,
      completedJobsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid worker create
  await assertSucceeds(
    workerDb.collection("service_listings").doc("listing_1").set({
      workerId: WORKER_UID,
      workerName: "Ben Worker",
      category: "house_cleaning",
      title: "Sparkling Home Cleaning",
      description: "Full deep clean for apartments and family homes.",
      bio: "5 years of eco-friendly residential cleaning experience.",
      pricingType: "hourly",
      priceAmount: 25,
      serviceArea: "Kilimani",
      availabilityDays: ["Mon", "Wed", "Fri"],
      portfolioTags: ["Kitchen Deep Clean", "Eco Products"],
      verificationStatus: "unverified",
      featured: false,
      active: true,
      completedJobsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Employer can query active listings, but unfiltered query fails
  await assertSucceeds(employerDb.collection("service_listings").where("active", "==", true).get());
  await assertFails(employerDb.collection("service_listings").get());

  // Worker cannot self-verify on update
  await assertFails(
    workerDb.collection("service_listings").doc("listing_1").update({
      verificationStatus: "verified",
      updatedAt: pastDate(1000),
    })
  );

  // Admin can verify and feature listing (and email spoof without email_verified fails)
  const spoofAdminDb = testEnv
    .authenticatedContext(OTHER_UID, { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  await assertFails(
    spoofAdminDb.collection("service_listings").doc("listing_1").update({
      verificationStatus: "verified",
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    adminDb.collection("service_listings").doc("listing_1").update({
      verificationStatus: "verified",
      featured: true,
      updatedAt: pastDate(1000),
    })
  );
});

test("Bookings, chat messages, and reviews lifecycle enforces participants and state transitions", async () => {
  const employerDb = testEnv.authenticatedContext(EMPLOYER_UID).firestore();
  const workerDb = testEnv.authenticatedContext(WORKER_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = pastDate(20000);

  await assertSucceeds(
    workerDb.collection("service_listings").doc("listing_1").set({
      workerId: WORKER_UID,
      workerName: "Ben Worker",
      category: "laundry",
      title: "Wash, Fold & Press",
      description: "Same-day pickup laundry care with gentle detergents.",
      pricingType: "fixed",
      priceAmount: 30,
      serviceArea: "Lavington",
      availabilityDays: ["Tue", "Thu", "Sat"],
      verificationStatus: "unverified",
      featured: false,
      active: true,
      completedJobsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create booking as employer
  await assertSucceeds(
    employerDb.collection("bookings").doc("booking_1").set({
      employerId: EMPLOYER_UID,
      employerName: "Alice Employer",
      workerId: WORKER_UID,
      workerName: "Ben Worker",
      listingId: "listing_1",
      serviceTitle: "Wash, Fold & Press",
      category: "laundry",
      scheduledDate: "2026-12-20",
      scheduledTime: "10:00 AM",
      serviceAddress: "14 Riverside Drive",
      notes: "2 large laundry baskets",
      totalPrice: 30,
      pricingType: "fixed",
      paymentMethod: "mpesa",
      paymentStatus: "paid",
      status: "pending",
      reviewed: false,
      disputeFlagged: false,
      participantIds: [EMPLOYER_UID, WORKER_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Stranger cannot read or query bookings
  await assertFails(strangerDb.collection("bookings").doc("booking_1").get());
  await assertFails(
    strangerDb.collection("bookings").where("participantIds", "array-contains", EMPLOYER_UID).get()
  );

  // Participants can query their own bookings
  await assertSucceeds(
    employerDb.collection("bookings").where("participantIds", "array-contains", EMPLOYER_UID).get()
  );

  // Worker accepts -> in_progress -> completed
  await assertSucceeds(
    workerDb.collection("bookings").doc("booking_1").update({
      status: "accepted",
      updatedAt: pastDate(15000),
    })
  );

  // Chat message in booking thread
  await assertSucceeds(
    employerDb
      .collection("bookings")
      .doc("booking_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        bookingId: "booking_1",
        senderId: EMPLOYER_UID,
        senderName: "Alice Employer",
        senderRole: "employer",
        text: "Gate code is 4521",
        participantIds: [EMPLOYER_UID, WORKER_UID],
        createdAt: pastDate(12000),
      })
  );
  await assertFails(
    strangerDb
      .collection("bookings")
      .doc("booking_1")
      .collection("messages")
      .where("participantIds", "array-contains", EMPLOYER_UID)
      .get()
  );
  await assertSucceeds(
    workerDb
      .collection("bookings")
      .doc("booking_1")
      .collection("messages")
      .where("participantIds", "array-contains", WORKER_UID)
      .get()
  );

  // Cannot review before completion
  await assertFails(
    employerDb.collection("reviews").doc("rev_1").set({
      bookingId: "booking_1",
      listingId: "listing_1",
      workerId: WORKER_UID,
      employerId: EMPLOYER_UID,
      employerName: "Alice Employer",
      rating: 5,
      comment: "Great job!",
      visible: true,
      createdAt: pastDate(10000),
    })
  );

  // Complete booking
  await assertSucceeds(
    workerDb.collection("bookings").doc("booking_1").update({
      status: "in_progress",
      updatedAt: pastDate(9000),
    })
  );
  await assertSucceeds(
    workerDb.collection("bookings").doc("booking_1").update({
      status: "completed",
      paymentStatus: "paid",
      updatedAt: pastDate(8000),
    })
  );

  // Terminal state lock: worker cannot revert completed booking
  await assertFails(
    workerDb.collection("bookings").doc("booking_1").update({
      status: "accepted",
      updatedAt: pastDate(7000),
    })
  );

  // Employer submits review & marks booking reviewed
  await assertSucceeds(
    employerDb.collection("reviews").doc("rev_1").set({
      bookingId: "booking_1",
      listingId: "listing_1",
      workerId: WORKER_UID,
      employerId: EMPLOYER_UID,
      employerName: "Alice Employer",
      rating: 5,
      comment: "Spotless folding and right on time!",
      visible: true,
      createdAt: pastDate(6000),
    })
  );
  await assertSucceeds(
    employerDb.collection("bookings").doc("booking_1").update({
      reviewed: true,
      updatedAt: pastDate(5000),
    })
  );

  // Public visible reviews query works
  await assertSucceeds(employerDb.collection("reviews").where("visible", "==", true).get());
});
