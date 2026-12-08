const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const ADMIN_UID = "admin_777";
const ADMIN_EMAIL = "abdellatifghiat77@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("chat_rooms").get());
  await assertFails(unauth.collection("announcements").get());
  await assertFails(unauth.collection("upgrade_requests").get());
});

test("User profile and snapshots are strictly owner-isolated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Snapshot under /users/{uid}/snapshots/{id}
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("snapshots").doc("snap_1").set({
      userId: ALICE_UID,
      buildingsCount: 2,
      residentsCount: 5,
      contributionsCount: 3,
      payloadJson: "{\"ok\":true}",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("snapshots").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("snapshots").get());
});

test("Chat rooms and messages enforce memberUids and filtered queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc("room_general").set({
      nameAr: "النقاش العام",
      nameEn: "General Chat",
      roomType: "general",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered query matching rule succeeds
  await assertSucceeds(
    aliceDb.collection("chat_rooms").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Unfiltered query fails
  await assertFails(aliceDb.collection("chat_rooms").get());

  // Bob cannot post in room he is not a member of
  await assertFails(
    bobDb.collection("chat_rooms").doc("room_general").collection("messages").doc("m1").set({
      roomId: "room_general",
      senderId: BOB_UID,
      senderName: "Bob",
      content: "Intruder",
      pinned: false,
      reported: false,
      memberUids: [BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice posts valid message
  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc("room_general").collection("messages").doc("m1").set({
      roomId: "room_general",
      senderId: ALICE_UID,
      senderName: "Alice",
      content: "Hello neighbors",
      pinned: false,
      reported: false,
      memberUids: [ALICE_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc("room_general").collection("messages").where("memberUids", "array-contains", ALICE_UID).get()
  );
});

test("Upgrade requests prevent self-approval and allow verified admin review", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("upgrade_requests").doc("req_1").set({
      userId: ALICE_UID,
      residentName: "Alice",
      phone: "0600000001",
      reason: "Building 1 treasurer",
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice cannot self-approve
  await assertFails(
    aliceDb.collection("upgrade_requests").doc("req_1").update({
      status: "approved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Spoofed unverified email cannot approve
  await assertFails(
    spoofedAdminDb.collection("upgrade_requests").doc("req_1").update({
      status: "approved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified admin approves
  await assertSucceeds(
    realAdminDb.collection("upgrade_requests").doc("req_1").update({
      status: "approved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin promotes Alice in /admins/{uid}, and Alice cannot self-promote before approval
  await assertFails(
    bobDb.collection("admins").doc(BOB_UID).set({
      userId: BOB_UID,
      grantedBy: BOB_UID,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    realAdminDb.collection("admins").doc(ALICE_UID).set({
      userId: ALICE_UID,
      grantedBy: ADMIN_UID,
      createdAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("upgrade_requests").get());
});

test("Community rooms and announcements work via ALL marker while keeping private ones isolated", async () => {
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    realAdminDb.collection("chat_rooms").doc("room_public").set({
      nameAr: "النقاش العام",
      nameEn: "General Chat",
      roomType: "general",
      createdBy: ADMIN_UID,
      memberUids: ["ALL", ADMIN_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chat_rooms").where("memberUids", "array-contains-any", [ALICE_UID, "ALL"]).get()
  );

  await assertSucceeds(
    bobDb.collection("chat_rooms").doc("room_public").collection("messages").doc("msg_1").set({
      roomId: "room_public",
      senderId: BOB_UID,
      senderName: "Bob",
      content: "Hello Group 7 & 8",
      pinned: false,
      reported: false,
      memberUids: ["ALL", BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Non-admin Alice can report Bob's message, cannot pin it
  await assertFails(
    aliceDb.collection("chat_rooms").doc("room_public").collection("messages").doc("msg_1").update({
      pinned: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chat_rooms").doc("room_public").collection("messages").doc("msg_1").update({
      reported: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Announcements for ALL vs targeted
  await assertSucceeds(
    realAdminDb.collection("announcements").doc("ann_all").set({
      authorId: ADMIN_UID,
      authorName: "Admin",
      targetType: "all",
      title: "Water Maintenance",
      content: "Tomorrow 10 AM",
      publishDate: "2026-12-08",
      audienceUids: ["ALL"],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("announcements").where("audienceUids", "array-contains-any", [ALICE_UID, "ALL"]).get()
  );
});

