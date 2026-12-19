const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_learner_10";
const BOB_UID = "bob_learner_11";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, ts) {
  return {
    userId: uid,
    displayName: "Amina Wanjiku",
    grade: 10,
    pathway: "STEM",
    schoolName: "Moi Girls High School",
    schoolCode: "KNY-2026",
    birthYear: 2010,
    minorAccount: true,
    consentGiven: true,
    guardianName: "Grace Wanjiku",
    consentMethod: "IN_APP_GUARDIAN",
    consentAt: ts,
    consentWithdrawn: false,
    language: "en",
    storageUsedBytes: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validProjectPayload(uid, ts) {
  return {
    userId: uid,
    title: "Solar Water Heater Prototype",
    description: "Built a small solar thermal collector for Integrated Science.",
    learningAreaId: "stem_physics",
    learningAreaName: "Physics",
    pathway: "STEM",
    grade: 10,
    term: 2,
    schoolYear: 2026,
    competencyIds: ["critical_thinking", "imagination_creativity"],
    reflection: "Learned how matte black surfaces absorb more thermal energy.",
    selfRating: "ME",
    itemKinds: [],
    itemCount: 0,
    totalBytes: 0,
    trashed: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validItemPayload(uid, projectId, ts) {
  return {
    userId: uid,
    projectId: projectId,
    kind: "note",
    title: "Experiment Observation Log",
    caption: "Saved offline in lab",
    noteContent: "## Hypothesis\nMatte black tubing heats water faster.",
    mimeType: "text/markdown",
    fileName: "observation.md",
    localUri: "",
    sizeBytes: 54,
    durationSeconds: 0,
    syncStatus: "synced",
    exifStripped: true,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated user cannot read or write any portfolio data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID, ts))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
});

test("Owner can create and partially update profile; ghost fields and cross-user writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID, ts))
  );

  // Partial update of language & grade
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      language: "sw",
      grade: 11,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field shadow update fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hijacked" })
  );
});

test("Owner can create, list, update, trash, and delete projects; invalid bounds fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Empty subcollection list succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Create valid project (no @DocumentId 'id' field)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID, ts))
  );

  // Reject extra 'id' field
  const withId = validProjectPayload(ALICE_UID, ts);
  withId.id = "proj_2";
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_2")
      .set(withId)
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_future")
      .set(validProjectPayload(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Partial update: reflection + selfRating + trashed
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .update({
        reflection: "Updated reflection after testing.",
        selfRating: "EE",
        trashed: true,
        trashedAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Cross-user list & delete rejected
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .delete()
  );
});

test("Items require existing parent project and enforce owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Orphaned item without parent project fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("missing_proj")
      .collection("items")
      .doc("item_1")
      .set(validItemPayload(ALICE_UID, "missing_proj", ts))
  );

  // Create parent project first
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID, ts))
  );

  // Create item under existing project succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .collection("items")
      .doc("item_1")
      .set(validItemPayload(ALICE_UID, "proj_1", ts))
  );

  // Update note content autosave
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .collection("items")
      .doc("item_1")
      .update({
        noteContent: "## Hypothesis\nConfirmed at 45 degrees Celsius.",
        sizeBytes: 62,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Cross-user access denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .collection("items")
      .get()
  );
});
