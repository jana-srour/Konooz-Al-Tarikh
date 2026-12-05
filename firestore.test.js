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

test("Unauthenticated user: cannot read or write persons, chapters, or metadata", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/persons`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/chapters`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/persons/p1`).set({
      userId: ALICE_UID,
      category: "Tarikh",
      name: "تاريخ الأندلس",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can batch-create person + chapter + metadata and update metadata revision", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const batch = aliceDb.batch();
  const personRef = aliceDb.doc(`users/${ALICE_UID}/persons/tarikh_andalus`);
  const chapterRef = aliceDb.doc(`users/${ALICE_UID}/chapters/ch_1`);
  const metaRef = aliceDb.doc(`users/${ALICE_UID}/metadata/library_sync`);

  batch.set(personRef, {
    userId: ALICE_UID,
    category: "Tarikh",
    name: "حضارة الأندلس",
    subtitle: "العصر الذهبي في قرطبة",
    imageUrl: "https://upload.wikimedia.org/wikipedia/commons/thumb/8/88/Mezquita_de_C%C3%B3rdoba.jpg/640px-Mezquita_de_C%C3%B3rdoba.jpg",
    chapterCount: 1,
    createdAt: now,
    updatedAt: now,
  });

  batch.set(chapterRef, {
    userId: ALICE_UID,
    personId: "tarikh_andalus",
    category: "Tarikh",
    title: "قرطبة حاضرة العلم",
    story: "كانت قرطبة منارة للعلم والأدب والعمارة في التاريخ الإسلامي.",
    orderIndex: 1,
    createdAt: now,
    updatedAt: now,
  });

  batch.set(metaRef, {
    userId: ALICE_UID,
    seeded: true,
    schemaVersion: 2,
    dataVersion: 1,
    assetsChecksum: "abc123def456",
    createdAt: now,
    updatedAt: now,
  });

  await assertSucceeds(batch.commit());

  await assertSucceeds(
    metaRef.update({
      dataVersion: 2,
      assetsChecksum: "xyz789",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/persons`).get()
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/chapters`).get()
  );
});

test("Owner can update allowed person fields while createdAt remains immutable", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/persons/p_adam`).set({
      userId: ALICE_UID,
      category: "Prophets",
      name: "آدم عليه السلام",
      chapterCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/persons/p_adam`).update({
      chapterCount: 2,
      subtitle: "أبو البشر",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/persons/p_adam`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/persons/p_adam`).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Reject invalid category, orphan chapter, invalid imageUrl, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/persons/p_bad`).set({
      userId: ALICE_UID,
      category: "UnknownCategory",
      name: "Test",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/persons/p_blob`).set({
      userId: ALICE_UID,
      category: "Tarikh",
      name: "Test",
      imageUrl: "data:image/png;base64,iVBORw0KGgo=",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/chapters/bad_person_ref`).set({
      userId: ALICE_UID,
      personId: "invalid/person id",
      category: "Tarikh",
      title: "Invalid Ref",
      story: "Story text",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/persons/p_future`).set({
      userId: ALICE_UID,
      category: "Tarikh",
      name: "Future",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's library", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/persons/p1`).set({
      userId: ALICE_UID,
      category: "Sahaba",
      name: "سلمان الفارسي",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.doc(`users/${ALICE_UID}/persons/p1`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/persons`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/persons/p1`).update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.doc(`users/${ALICE_UID}/persons/p1`).delete());
});
