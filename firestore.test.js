const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_omid_1";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const SPOOF_UID = "spoof_999";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("properties").get());
  await assertFails(unauthDb.collection("buyers").get());
  await assertFails(unauthDb.collection("team_directory").get());
  await assertFails(unauthDb.collection("appointments").get());
  await assertFails(unauthDb.collection("chat_messages").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("properties").doc("prop_1").set({
      ownerId: ALICE_UID,
      title: "Unauth",
    })
  );
});

test("Bootstrapped Admin vs Email Spoof: verified admin succeeds, unverified spoof fails", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "omid.darkness22@gmail.com",
      email_verified: true,
    })
    .firestore();

  const spoofDb = testEnv
    .authenticatedContext(SPOOF_UID, {
      email: "omid.darkness22@gmail.com",
      email_verified: false,
    })
    .firestore();

  const now = pastDate();

  // Spoofed unverified email cannot create admin marker or ADMIN team_directory entry
  await assertFails(
    spoofDb.collection("admins").doc(SPOOF_UID).set({
      userId: SPOOF_UID,
      grantedBy: SPOOF_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    spoofDb.collection("team_directory").doc(SPOOF_UID).set({
      userId: SPOOF_UID,
      displayName: "Spoof",
      role: "ADMIN",
      canChatWith: [],
      canViewFilesOf: [],
      visibleToUids: [SPOOF_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Verified bootstrapped admin succeeds
  await assertSucceeds(
    adminDb.collection("admins").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      grantedBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("team_directory").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      displayName: "امید امیدیان فرد",
      role: "ADMIN",
      canChatWith: [],
      canViewFilesOf: [],
      visibleToUids: [ADMIN_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Consultant self-registration: allows CONSULTANT, blocks self-escalation & future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate();

  // Self-escalation to ADMIN must fail
  await assertFails(
    aliceDb.collection("team_directory").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "آلیس",
      role: "ADMIN",
      canChatWith: [],
      canViewFilesOf: [],
      visibleToUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Future timestamp must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "آلیس",
      email: "alice@example.com",
      emailNotificationsEnabled: false,
      dismissedMatches: [],
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );

  // Valid profile & consultant registration succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "آلیس",
      email: "alice@example.com",
      emailNotificationsEnabled: false,
      dismissedMatches: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("team_directory").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "آلیس",
      role: "CONSULTANT",
      canChatWith: [],
      canViewFilesOf: [],
      visibleToUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Consultant cannot update own role or canViewFilesOf
  await assertFails(
    aliceDb.collection("team_directory").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: pastDate(1000),
    })
  );

  // Consultant CAN update own displayName
  await assertSucceeds(
    aliceDb.collection("team_directory").doc(ALICE_UID).update({
      displayName: "آلیس جدید",
      updatedAt: pastDate(1000),
    })
  );
});

test("Properties & PropertyContacts PII isolation, ghost fields, and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  // Valid create (matches FirestoreBamelkRepository.buildPropertyPayload without `id` or nulls)
  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_1").set({
      ownerId: ALICE_UID,
      title: "آپارتمان ۱۴۰ متری فرهنگ‌شهر",
      type: "APARTMENT",
      transactionType: "SALE",
      price: 5200000000,
      description: "نوساز و خوش نقشه",
      lat: 32.3811,
      lng: 48.4058,
      status: "AVAILABLE",
      images: [],
      area: 140.0,
      yearBuilt: 1403,
      address: "دزفول، فرهنگ‌شهر",
      privateListing: false,
      viewerUids: [ALICE_UID, BOB_UID],
      elevator: true,
      parking: true,
      storage: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Store private owner phone PII under Alice's subcollection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("property_contacts").doc("prop_1").set({
      propertyOwnerName: "آقای محمدی",
      propertyOwnerPhone: "09161112233",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob CANNOT read Alice's property_contacts PII even though Bob is in viewerUids of prop_1
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("property_contacts").doc("prop_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("property_contacts").get()
  );

  // Ghost field (`isVerified`) and `@DocumentId` (`id`) must fail
  await assertFails(
    aliceDb.collection("properties").doc("prop_ghost").set({
      ownerId: ALICE_UID,
      title: "Ghost",
      type: "VILLA",
      transactionType: "SALE",
      price: 100,
      description: "",
      status: "AVAILABLE",
      images: [],
      privateListing: false,
      viewerUids: [ALICE_UID],
      elevator: false,
      parking: false,
      storage: false,
      isVerified: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("properties").doc("prop_with_id").set({
      id: "prop_with_id",
      ownerId: ALICE_UID,
      title: "Has ID",
      type: "VILLA",
      transactionType: "SALE",
      price: 100,
      description: "",
      status: "AVAILABLE",
      images: [],
      privateListing: false,
      viewerUids: [ALICE_UID],
      elevator: false,
      parking: false,
      storage: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update & renew succeed without changing createdAt
  await assertSucceeds(
    aliceDb.collection("properties").doc("prop_1").update({
      renewedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Mutating createdAt must fail
  await assertFails(
    aliceDb.collection("properties").doc("prop_1").update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Query alignment: unfiltered list fails for consultant; filtered succeeds
  await assertFails(bobDb.collection("properties").get());
  await assertSucceeds(
    bobDb.collection("properties").where("viewerUids", "array-contains", BOB_UID).get()
  );
  // Own property_contacts list succeeds (even on empty collection for Bob)
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("property_contacts").get()
  );
});

test("Buyers, BuyerContacts PII isolation, BuyerNotes parent check, and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  // Orphaned buyer_note (parent buyer missing) must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("buyer_notes").doc("note_1").set({
      buyerId: "missing_buyer",
      userId: ALICE_UID,
      text: "پیگیری",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create buyer + buyer contact
  await assertSucceeds(
    aliceDb.collection("buyers").doc("buyer_1").set({
      ownerId: ALICE_UID,
      transactionType: "SALE",
      budget: 6000000000,
      preferredType: ["APARTMENT", "VILLA"],
      notes: "فوری",
      privateListing: false,
      divarMonitored: true,
      viewerUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("buyer_contacts").doc("buyer_1").set({
      name: "خانم رضایی",
      phone: "09169998877",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Buyer note with existing parent buyer succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("buyer_notes").doc("note_1").set({
      buyerId: "buyer_1",
      userId: ALICE_UID,
      text: "بازدید فردا",
      stage: "پیگیری",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user PII read fails
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("buyer_contacts").doc("buyer_1").get()
  );
  await assertFails(bobDb.collection("buyers").get());
  await assertSucceeds(
    aliceDb.collection("buyers").where("viewerUids", "array-contains", ALICE_UID).get()
  );
});

test("Chat messages, Appointments & Notifications access controls", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "omid.darkness22@gmail.com",
      email_verified: true,
    })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  // Seed team_directory docs for Alice and Bob
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("team_directory").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "آلیس",
      role: "CONSULTANT",
      canChatWith: [BOB_UID],
      canViewFilesOf: [],
      visibleToUids: [ALICE_UID, BOB_UID],
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("team_directory").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "باب",
      role: "CONSULTANT",
      canChatWith: [ALICE_UID],
      canViewFilesOf: [],
      visibleToUids: [BOB_UID, ALICE_UID],
      createdAt: now,
      updatedAt: now,
    });
  });

  // Alice sends chat to Bob
  await assertSucceeds(
    aliceDb.collection("chat_messages").doc("msg_1").set({
      senderId: ALICE_UID,
      receiverId: BOB_UID,
      participantUids: [ALICE_UID, BOB_UID],
      text: "سلام همکار",
      read: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Sender cannot mark read; Receiver Bob can mark read
  await assertFails(
    aliceDb.collection("chat_messages").doc("msg_1").update({
      read: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("chat_messages").doc("msg_1").update({
      read: true,
      updatedAt: pastDate(1000),
    })
  );

  // Unfiltered chat query fails; participantUids query succeeds
  await assertFails(aliceDb.collection("chat_messages").get());
  await assertSucceeds(
    aliceDb.collection("chat_messages").where("participantUids", "array-contains", ALICE_UID).get()
  );

  // Notifications: Alice creates notification for Bob, Bob reads & marks read
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("notif_1").set({
      userId: BOB_UID,
      senderId: ALICE_UID,
      text: "پیام جدید از آلیس",
      read: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").get()
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("notifications").get()
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("notifications").doc("notif_1").update({
      read: true,
      updatedAt: pastDate(1000),
    })
  );

  // Appointments: Alice creates & queries own; Admin queries all
  await assertSucceeds(
    aliceDb.collection("appointments").doc("appt_1").set({
      ownerId: ALICE_UID,
      matchId: "m1",
      buyerName: "مشتری ۱",
      propertyTitle: "آپارتمان",
      date: "1405/09/20",
      time: "17:00",
      notes: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(aliceDb.collection("appointments").get());
  await assertSucceeds(
    aliceDb.collection("appointments").where("ownerId", "==", ALICE_UID).get()
  );
  await assertSucceeds(adminDb.collection("appointments").get());
});
