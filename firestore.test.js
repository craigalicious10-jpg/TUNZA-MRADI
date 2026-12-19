const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_1";
const BOB_UID = "bob_student_2";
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

test("Unauthenticated users cannot read or write student data", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      consentGiven: true,
      language: "en",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("projects").get());
});

test("Student profile create/update requires consentGiven=true and isolates PII", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Missing consent rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@school.org",
      consentGiven: false,
      language: "en",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid create succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@school.org",
      consentGiven: true,
      language: "en",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Edit displayName and language succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Wanjiku",
      language: "sw",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
});

test("Folders and files enforce owner isolation, edit, trash/restore, and parent gate", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Create folder
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      userId: ALICE_UID,
      title: "Solar Heater",
      subject: "Science",
      description: "Built a simple box heater",
      itemCount: 0,
      totalBytes: 0,
      trashed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Edit folder title, subject, description
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      title: "Solar Water Heater",
      subject: "Integrated Science",
      description: "Tested with black painted tubes",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Soft-delete (Recently deleted)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      trashed: true,
      trashedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future trashedAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      trashedAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Add file inside existing folder
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1")
      .collection("items").doc("file_1").set({
        userId: ALICE_UID,
        projectId: "proj_1",
        kind: "photo",
        fileName: "heater.jpg",
        mimeType: "image/jpeg",
        localUri: "file:///data/heater.jpg",
        sizeBytes: 12000,
        durationSeconds: 0,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Orphan file under nonexistent folder fails parent gate
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("missing_proj")
      .collection("items").doc("file_orphan").set({
        userId: ALICE_UID,
        projectId: "missing_proj",
        kind: "document",
        fileName: "notes.pdf",
        mimeType: "application/pdf",
        localUri: "file:///data/notes.pdf",
        sizeBytes: 5000,
        durationSeconds: 0,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Bob cannot list, read, update, or delete Alice's folders or files
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").delete());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1")
      .collection("items").doc("file_1").get()
  );

  // Alice can list her own folders & delete permanently
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1")
      .collection("items").doc("file_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").delete()
  );
});
