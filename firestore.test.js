const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function sampleUserProfile(uid, username, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    username,
    displayName: "User " + username,
    bio: "Football and Chess fan",
    interests: ["Football", "Chess"],
    interestsLower: ["football", "chess"],
    discoverable: true,
    latitude: -17.83,
    longitude: 31.05,
    locationName: "Harare",
    searchRadiusKm: 10,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write any Yesaya collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").where("discoverable", "==", true).get());
  await assertFails(unauthDb.collection("chats").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("statuses").where("viewerUids", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(sampleUserProfile(ALICE_UID, "alice_01")));
});

test("User profile, private PII account isolation, and unique username reservation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice reserves unique username and creates public profile + private PII
  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_chess").set({
      userId: ALICE_UID,
      username: "alice_chess",
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(sampleUserProfile(ALICE_UID, "alice_chess"))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("account").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Shadow field injection rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...sampleUserProfile(BOB_UID, "bob_fc"),
      isAdmin: true,
    })
  );

  // @DocumentId 'id' key rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      ...sampleUserProfile(BOB_UID, "bob_fc"),
    })
  );

  // Bob cannot read Alice's private PII email document
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("account").get()
  );

  // Bob can query discoverable profiles (matching Kotlin query)
  await assertSucceeds(
    bobDb.collection("users").where("discoverable", "==", true).get()
  );
  // Unfiltered /users list query fails
  await assertFails(bobDb.collection("users").get());
  // Listing all usernames fails
  await assertFails(bobDb.collection("usernames").get());

  // Alice can partially update her interests & radius without touching createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      interests: ["Football", "Chess", "Design"],
      interestsLower: ["football", "chess", "design"],
      searchRadiusKm: 25,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Link requests enforce sender/recipient boundaries and terminal state locking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const reqId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("linkRequests").doc(reqId).set({
      fromUserId: ALICE_UID,
      toUserId: BOB_UID,
      memberUids: [ALICE_UID, BOB_UID],
      fromUsername: "alice_chess",
      fromDisplayName: "Alice",
      toUsername: "bob_fc",
      toDisplayName: "Bob",
      sharedInterests: ["Football", "Chess"],
      introMessage: "Hey Bob! We both like Football & Chess.",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Charlie cannot read or list Alice<->Bob link requests
  await assertFails(charlieDb.collection("linkRequests").doc(reqId).get());
  await assertFails(charlieDb.collection("linkRequests").get());

  // Alice cannot self-accept her own outgoing request
  await assertFails(
    aliceDb.collection("linkRequests").doc(reqId).update({
      status: "accepted",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob accepts the link request
  await assertSucceeds(
    bobDb.collection("linkRequests").doc(reqId).update({
      status: "accepted",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state lock: Bob cannot flip accepted back to declined
  await assertFails(
    bobDb.collection("linkRequests").doc(reqId).update({
      status: "declined",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Private chats and messages are visible only to the two/group participants", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const chatId = `dm_${ALICE_UID}_${BOB_UID}`;

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      type: "direct",
      title: "",
      description: "",
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessageText: "",
      lastMessageType: "none",
      lastMessageSenderId: "",
      lastMessageAt: now,
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").set({
      chatId,
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "text",
      text: "Hello Bob!",
      createdAt: now,
    })
  );

  // Bob can query messages in the chat using memberUids filter
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages")
      .where("memberUids", "array-contains", BOB_UID).get()
  );

  // Charlie cannot read chat or read/write messages in Alice<->Bob chat
  await assertFails(charlieDb.collection("chats").doc(chatId).get());
  await assertFails(charlieDb.collection("chats").doc(chatId).collection("messages").doc("msg_1").get());
  await assertFails(charlieDb.collection("chats").doc(chatId).collection("messages").get());
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages")
      .where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    charlieDb.collection("chats").doc(chatId).collection("messages").doc("msg_2").set({
      chatId,
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      messageType: "text",
      text: "Intruder!",
      createdAt: now,
    })
  );
});

test("24h Status updates are visible only to linked contacts in viewerUids", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("statuses").doc("status_1").set({
      userId: ALICE_UID,
      username: "alice_chess",
      displayName: "Alice",
      viewerUids: [ALICE_UID, BOB_UID],
      viewedBy: [ALICE_UID],
      statusType: "text",
      text: "Playing rapid chess tonight!",
      bgColorHex: "#064E3B",
      expiresAtMs: Date.now() + 86400000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob (linked) can view Alice's status via array-contains query
  await assertSucceeds(
    bobDb.collection("statuses").where("viewerUids", "array-contains", BOB_UID).get()
  );

  // Charlie (not linked) cannot get or list Alice's status
  await assertFails(charlieDb.collection("statuses").doc("status_1").get());
  await assertFails(
    charlieDb.collection("statuses").where("viewerUids", "array-contains", ALICE_UID).get()
  );
});
