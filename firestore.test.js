const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid_01";
const BOB = "bob_uid_02";
const EVE = "eve_uid_03";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => { if (testEnv) await testEnv.cleanup(); });
beforeEach(async () => { if (testEnv) await testEnv.clearFirestore(); });

const nowPast = () => new Date(Date.now() - 2000);

test("Unauthenticated users denied everywhere", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE).get());
  await assertFails(unauth.collection("publicProfiles").doc(ALICE).get());
  await assertFails(unauth.collection("chats").get());
  await assertFails(unauth.collection("calls").get());
});

test("User profile PII is strictly owner-only; publicProfile forbids email", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = nowPast();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE).set({
    userId: ALICE,
    displayName: "Alice",
    username: "alice_connect",
    email: "alice@gmail.com",
    accountType: "INDIVIDUAL",
    createdAt: ts,
    updatedAt: ts,
  }));

  // Bob cannot read Alice's private profile (email PII)
  await assertFails(bobDb.collection("users").doc(ALICE).get());

  // Public card cannot include email
  await assertFails(aliceDb.collection("publicProfiles").doc(ALICE).set({
    userId: ALICE,
    displayName: "Alice",
    username: "alice_connect",
    email: "alice@gmail.com",
    accountType: "INDIVIDUAL",
    updatedAt: ts,
  }));

  await assertSucceeds(aliceDb.collection("publicProfiles").doc(ALICE).set({
    userId: ALICE,
    displayName: "Alice",
    username: "alice_connect",
    accountType: "INDIVIDUAL",
    updatedAt: ts,
  }));
  await assertSucceeds(bobDb.collection("publicProfiles").doc(ALICE).get());
});

test("Chats & messages strictly scoped to memberUids; non-members denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const ts = nowPast();
  const chatId = "dm_alice_bob";

  await assertSucceeds(aliceDb.collection("chats").doc(chatId).set({
    title: "Bob",
    groupChat: false,
    businessChat: false,
    memberUids: [ALICE, BOB],
    lastMessage: "",
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertSucceeds(aliceDb.collection("chats").where("memberUids", "array-contains", ALICE).get());
  await assertFails(aliceDb.collection("chats").get());
  await assertFails(eveDb.collection("chats").doc(chatId).get());

  await assertSucceeds(bobDb.collection("chats").doc(chatId).collection("messages").doc("msg1").set({
    chatId,
    senderId: BOB,
    memberUids: [ALICE, BOB],
    text: "Salaam!",
    type: "TEXT",
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertFails(eveDb.collection("chats").doc(chatId).collection("messages").doc("msg1").get());
  await assertFails(aliceDb.collection("chats").doc(chatId).collection("messages").doc("spoof").set({
    chatId,
    senderId: BOB,
    memberUids: [ALICE, BOB],
    text: "Spoofed",
    type: "TEXT",
    createdAt: ts,
    updatedAt: ts,
  }));
});

test("WebRTC call signaling & future timestamp rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const ts = nowPast();

  await assertSucceeds(aliceDb.collection("calls").doc("call1").set({
    callerId: ALICE,
    calleeId: BOB,
    memberUids: [ALICE, BOB],
    callType: "VIDEO",
    state: "RINGING",
    sdpOffer: "v=0",
    sdpAnswer: "",
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertFails(eveDb.collection("calls").doc("call1").get());

  await assertFails(aliceDb.collection("calls").doc("call2").set({
    callerId: ALICE,
    calleeId: BOB,
    memberUids: [ALICE, BOB],
    callType: "VOICE",
    state: "RINGING",
    createdAt: new Date(Date.now() + 60000),
    updatedAt: new Date(Date.now() + 60000),
  }));
});
