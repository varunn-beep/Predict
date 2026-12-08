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

test("Unauthenticated user: cannot read, list, or write logs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("logs").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_1").set({
      userId: ALICE_UID,
      sequenceIndex: 1,
      choice: "BIG",
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: valid Kotlin-mirrored create, optional fields, query, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 2000);

  // Full payload with optional fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_1").set({
      userId: ALICE_UID,
      sequenceIndex: 1,
      choice: "BIG",
      numberValue: 84,
      predictedChoice: "BIG",
      matchedPrediction: true,
      createdAt: created,
    })
  );

  // Minimal payload without optional fields (omitted nulls)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_2").set({
      userId: ALICE_UID,
      sequenceIndex: 2,
      choice: "SMALL",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // List query matching Kotlin repository orderBy(sequenceIndex, DESCENDING)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("logs")
      .orderBy("sequenceIndex", "desc")
      .get()
  );

  // Partial update on allowed mutable fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_2").update({
      numberValue: 12,
    })
  );

  // Delete own log
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_2").delete()
  );
});

test("Authenticated owner: rejects invalid payloads, ghost fields, future timestamps, and @DocumentId id key", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 2000);

  // Rejects extra `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_bad_id").set({
      id: "log_bad_id",
      userId: ALICE_UID,
      sequenceIndex: 1,
      choice: "BIG",
      createdAt: created,
    })
  );

  // Rejects ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_ghost").set({
      userId: ALICE_UID,
      sequenceIndex: 1,
      choice: "BIG",
      isAdmin: true,
      createdAt: created,
    })
  );

  // Rejects invalid choice enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_enum").set({
      userId: ALICE_UID,
      sequenceIndex: 1,
      choice: "MEDIUM",
      createdAt: created,
    })
  );

  // Rejects explicit null optional field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_null").set({
      userId: ALICE_UID,
      sequenceIndex: 1,
      choice: "SMALL",
      numberValue: null,
      createdAt: created,
    })
  );

  // Rejects future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_future").set({
      userId: ALICE_UID,
      sequenceIndex: 1,
      choice: "BIG",
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Rejects spoofing another userId
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("logs").doc("log_spoof").set({
      userId: BOB_UID,
      sequenceIndex: 1,
      choice: "BIG",
      createdAt: created,
    })
  );
});

test("Cross-user isolation: Alice cannot read, list, create, update, or delete Bob's logs", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).collection("logs").doc("bob_log_1").set({
      userId: BOB_UID,
      sequenceIndex: 1,
      choice: "SMALL",
      numberValue: 5,
      createdAt: new Date(Date.now() - 5000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("logs").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("logs").doc("bob_log_1").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("logs").doc("bob_log_1").update({
      choice: "BIG",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("logs").doc("bob_log_1").delete()
  );
});
