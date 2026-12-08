const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-laconnec-f05e60d7-b20a-4909-809e-33813cff6d5f";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserProfile(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    displayName: "Studio Engineer",
    preferredPowerProfile: "LOW_LATENCY",
    createdAt: now,
    updatedAt: now,
  };
}

function validSpeakerProfile(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    speakerAddress: "AA:BB:CC:DD:EE:01",
    speakerName: "JBL Charge 5",
    brandName: "JBL",
    phaseOffsetMs: 12,
    gainPercent: 0.9,
    pinned: true,
    createdAt: now,
    updatedAt: now,
  };
}

function validEqPreset(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    name: "Living Room Party",
    bandsDb: [4.5, 2.0, -1.0, 2.5, 3.5],
    boostEnabled: true,
    boostStrength: 0.45,
    bassTrim: 0.65,
    clarityTrim: 0.7,
    aiGenerated: true,
    explanation: "Balanced warmth for multi-brand speakers.",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user: denied on users, speaker_profiles, eq_presets, and unmatched paths", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/speaker_profiles`).get()
  );
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/speaker_profiles`)
      .doc("AA_BB_CC_DD_EE_01")
      .set(validSpeakerProfile(ALICE_UID))
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/eq_presets`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/eq_presets`)
      .doc("preset_1")
      .set(validEqPreset(ALICE_UID))
  );
  await assertFails(unauthDb.collection("unknown_collection").get());
});

test("UserProfile: owner can create, partial update, read; cross-user and invalid payloads denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DATABASE_ID);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore(DATABASE_ID);
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredPowerProfile: "BATTERY_SAVER",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Cross-user denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost / RBAC field injection denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("SpeakerCalibrationProfile: owner create, partial update, list, delete; bounds and isolation enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DATABASE_ID);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore(DATABASE_ID);
  const created = new Date(Date.now() - 10000);
  const colPath = `users/${ALICE_UID}/speaker_profiles`;

  await assertSucceeds(
    aliceDb.collection(colPath).doc("AA_BB_CC_DD_EE_01").set(validSpeakerProfile(ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.collection(colPath).orderBy("updatedAt", "desc").get()
  );

  await assertSucceeds(
    aliceDb.collection(colPath).doc("AA_BB_CC_DD_EE_01").update({
      phaseOffsetMs: -24,
      gainPercent: 0.75,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/write/list denied
  await assertFails(bobDb.collection(colPath).get());
  await assertFails(bobDb.collection(colPath).doc("AA_BB_CC_DD_EE_01").delete());

  // Bounds rejected (phaseOffsetMs out of [-50, 50], gainPercent > 1.0)
  await assertFails(
    aliceDb.collection(colPath).doc("AA_BB_CC_DD_EE_01").update({
      phaseOffsetMs: 120,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection(colPath).doc("AA_BB_CC_DD_EE_01").update({
      gainPercent: 2.5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // @DocumentId `id` field injection rejected
  await assertFails(
    aliceDb.collection(colPath).doc("bad_doc").set({
      ...validSpeakerProfile(ALICE_UID, created),
      id: "bad_doc",
    })
  );

  // Invalid doc ID rejected
  await assertFails(
    aliceDb.collection(colPath).doc("bad.id!").set(validSpeakerProfile(ALICE_UID, created))
  );

  await assertSucceeds(aliceDb.collection(colPath).doc("AA_BB_CC_DD_EE_01").delete());
});

test("SavedEqPreset: owner create without optional explanation, update, list, delete; bounds enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DATABASE_ID);
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore(DATABASE_ID);
  const created = new Date(Date.now() - 10000);
  const colPath = `users/${ALICE_UID}/eq_presets`;

  // Mirror Kotlin `.filterValues { it != null }` omitting optional `explanation`
  const minimalPreset = validEqPreset(ALICE_UID, created);
  delete minimalPreset.explanation;

  await assertSucceeds(aliceDb.collection(colPath).doc("preset_1").set(minimalPreset));
  await assertSucceeds(
    aliceDb.collection(colPath).orderBy("updatedAt", "desc").get()
  );

  // Cross-user denied
  await assertFails(bobDb.collection(colPath).get());
  await assertFails(
    bobDb.collection(colPath).doc("preset_2").set(validEqPreset(BOB_UID, created))
  );

  // Invalid bandsDb length or dB range denied
  await assertFails(
    aliceDb.collection(colPath).doc("preset_bad_len").set({
      ...minimalPreset,
      bandsDb: [0.0, 1.0, 2.0],
    })
  );
  await assertFails(
    aliceDb.collection(colPath).doc("preset_bad_db").set({
      ...minimalPreset,
      bandsDb: [18.0, 0.0, 0.0, 0.0, 0.0],
    })
  );

  // Reject ghost fields and @DocumentId `id` key
  await assertFails(
    aliceDb.collection(colPath).doc("preset_with_id").set({
      ...minimalPreset,
      id: "preset_with_id",
    })
  );

  await assertSucceeds(aliceDb.collection(colPath).doc("preset_1").delete());
});
