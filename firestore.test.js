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

function validProfile(userId, now) {
  return {
    userId,
    displayName: "Operator One",
    cleanBuyerFace: false,
    observerOnlyMode: true,
    lastSyncedTick: 12,
    createdAt: now,
    updatedAt: now,
  };
}

function validSnapshot(userId, now) {
  return {
    userId,
    label: "Checkpoint · Tick 12",
    tick: 12,
    healthIndex: 0.92,
    agentCount: 5,
    structureCount: 7,
    autoCheckpoint: false,
    serializedWorldJson: "{\"tick\":12}",
    createdAt: now,
    updatedAt: now,
  };
}

function validClaim(userId, now) {
  return {
    userId,
    entryIndex: 0,
    tick: 0,
    claimType: "GENESIS",
    actorId: "KERNEL",
    summary: "Genesis hash-chained ledger sealed.",
    ruleCited: "C1 Conservation",
    outcome: "SEALED",
    prevHash: "0000000000000000",
    entryHash: "abcdef1234567890",
    claimLabel: "CANON",
    recordedAtMs: Date.now() - 1000,
    createdAt: now,
  };
}

function validChronicle(userId, now, includeModel = true) {
  const base = {
    userId,
    tickStart: 0,
    tickEnd: 12,
    ledgerHeadHash: "abcdef1234567890",
    chroniclerText: "World initialized with conserved 1,460.0u Meridian balance.",
    oracleInterruptText: "No discrepancies detected in tick window 0-12.",
    discrepanciesNoted: 0,
    residualsNoted: 0,
    refusalsNoted: 0,
    sourceIsGemini: includeModel,
    claimLabel: "BUILD",
    recordedAtMs: Date.now() - 1000,
    createdAt: now,
  };
  if (includeModel) {
    base.modelUsed = "gemini-4-hydrogen";
  }
  return base;
}

test("Unauthenticated user: denied across all AgentOS collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(db.doc(`users/${ALICE_UID}`).get());
  await assertFails(db.doc(`users/${ALICE_UID}`).set(validProfile(ALICE_UID, now)));
  await assertFails(db.collection(`users/${ALICE_UID}/snapshots`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/claims`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/chronicles`).get());
});

test("UserProfile: owner create, partial update, immutable createdAt, shadow field block", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).set(validProfile(ALICE_UID, now))
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      cleanBuyerFace: true,
      observerOnlyMode: false,
      lastSyncedTick: 24,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Reject ghost field / role escalation
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).set({
      ...validProfile(ALICE_UID, now),
      isAdmin: true,
    })
  );
  // Reject future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}`).update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  // Reject listing /users root
  await assertFails(aliceDb.collection("users").get());
});

test("Snapshots: owner CRUD, @DocumentId id rejection, cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/snapshots`).doc("snap_12").set(validSnapshot(ALICE_UID, now))
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/snapshots`).orderBy("tick", "desc").get()
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/snapshots/snap_12`).update({
      label: "Renamed Checkpoint",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Reject @DocumentId 'id' inside written map
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/snapshots`).doc("snap_bad").set({
      id: "snap_bad",
      ...validSnapshot(ALICE_UID, now),
    })
  );
  // Cross-user isolation
  await assertFails(bobDb.doc(`users/${ALICE_UID}/snapshots/snap_12`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/snapshots`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/snapshots/snap_12`).delete());
  // Owner delete succeeds
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/snapshots/snap_12`).delete());
});

test("Claims ledger: append-only immutability and owner list query", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/claims/claim_0`).set(validClaim(ALICE_UID, now))
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/claims`).orderBy("entryIndex", "asc").get()
  );
  // Updates MUST be denied (cryptographic immutability)
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/claims/claim_0`).update({
      summary: "Tampered claim summary",
    })
  );
  // Cross-user read/write denied
  await assertFails(bobDb.doc(`users/${ALICE_UID}/claims/claim_0`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/claims/claim_1`).set(validClaim(ALICE_UID, now))
  );
});

test("Chronicles: optional modelUsed handling, immutability, tick bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Without modelUsed (local chronicle)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/chronicles/chr_local_1`).set(validChronicle(ALICE_UID, now, false))
  );
  // With modelUsed (Gemini chronicle)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/chronicles/chr_ai_1`).set(validChronicle(ALICE_UID, now, true))
  );
  // Immutable after creation
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/chronicles/chr_ai_1`).update({
      chroniclerText: "Altered narrative",
    })
  );
  // Reject invalid tickEnd < tickStart
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/chronicles/chr_bad`).set({
      ...validChronicle(ALICE_UID, now, false),
      tickStart: 20,
      tickEnd: 5,
    })
  );
});
