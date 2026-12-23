const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_01";
const BOB_UID = "bob_uid_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validEntryPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Morning Walk",
    body: "Quiet air along the park trail before sunrise.",
    entryDate: "2026-12-23",
    mood: "CALM",
    weather: "SUNNY",
    tags: ["morning", "walk"],
    starred: false,
    wordCount: 10,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validNotePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Reading List",
    body: "",
    noteType: "CHECKLIST",
    checklistItems: [{ text: "Meditations", checked: false }],
    colorTint: "SAGE",
    folder: "Reading",
    tags: ["books"],
    pinned: true,
    archived: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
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

test("Unauthenticated users cannot read or write entries or notes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("entries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("entries").doc("e1").set(validEntryPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("notes").doc("n1").set(validNotePayload(ALICE_UID))
  );
});

test("Owner can list empty entries and notes subcollections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("entries").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notes").get());
});

test("Owner can create, update, star, and delete journal entries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("entries").doc("entry_1");

  await assertSucceeds(ref.set(validEntryPayload(ALICE_UID)));
  await assertSucceeds(ref.get());
  await assertSucceeds(
    ref.update({
      starred: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    ref.update({
      title: "Updated Morning Walk",
      body: "Added a cup of tea after returning.",
      mood: "GRATEFUL",
      wordCount: 14,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(ref.delete());
});

test("Rejects invalid journal entry payloads and immutable field edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const entries = aliceDb.collection("users").doc(ALICE_UID).collection("entries");

  // Extra @DocumentId 'id' field rejected
  await assertFails(entries.doc("bad_id").set(validEntryPayload(ALICE_UID, { id: "bad_id" })));
  // Bad mood enum rejected
  await assertFails(entries.doc("bad_mood").set(validEntryPayload(ALICE_UID, { mood: "UNKNOWN" })));
  // Bad date format rejected
  await assertFails(entries.doc("bad_date").set(validEntryPayload(ALICE_UID, { entryDate: "12/23/2026" })));
  // Future timestamp rejected
  await assertFails(
    entries.doc("future_ts").set(validEntryPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );
  // Spoofed userId rejected
  await assertFails(entries.doc("spoof_uid").set(validEntryPayload(BOB_UID)));
  // Ghost field rejected
  await assertFails(entries.doc("ghost").set(validEntryPayload(ALICE_UID, { isAdmin: true })));

  // Create valid doc, then try mutating createdAt or userId
  const good = entries.doc("good_1");
  await assertSucceeds(good.set(validEntryPayload(ALICE_UID)));
  await assertFails(good.update({ createdAt: new Date(Date.now() - 100), updatedAt: new Date(Date.now() - 100) }));
  await assertFails(good.update({ userId: BOB_UID, updatedAt: new Date(Date.now() - 100) }));
});

test("Owner can create, toggle checklist, pin, archive, and delete notes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1");

  await assertSucceeds(ref.set(validNotePayload(ALICE_UID)));
  await assertSucceeds(
    ref.update({
      checklistItems: [{ text: "Meditations", checked: true }],
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    ref.update({
      archived: true,
      pinned: false,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(ref.delete());
});

test("Rejects cross-user reads, writes, and deletes on entries and notes", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.collection("users").doc(BOB_UID).collection("entries").doc("bob_e1").set(validEntryPayload(BOB_UID));
    await adminDb.collection("users").doc(BOB_UID).collection("notes").doc("bob_n1").set(validNotePayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("entries").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("entries").doc("bob_e1").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("entries").doc("bob_e1").update({ starred: true, updatedAt: new Date(Date.now() - 100) })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("entries").doc("bob_e1").delete());

  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notes").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notes").doc("bob_n1").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notes").doc("bob_n1").delete());
});
