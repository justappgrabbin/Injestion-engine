const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";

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

function makeValidSnapshotPayload(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Harmonic Resonance Snapshot",
    summary: "11 rules, 7 capabilities, 3 emergent formations",
    cycleCount: 3,
    revisionCount: 3,
    rulesCount: 11,
    automataCount: 7,
    formationsCount: 3,
    snapshotData: {
      cycleCounter: 3,
      revisionCounter: 3,
      artifacts: [],
      rules: [{ id: "rule_1", name: "Harmonic coupling" }],
    },
    createdAt: now,
    updatedAt: now,
  };
}

function makeValidRulesetPayload(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Harmonic Phase Ruleset",
    ruleText: "RULE phase_sync: WHEN coherence > 0.72 -> EMIT resonance_lock",
    modality: "ruleset",
    epistemicStatus: "explicit",
    confidence: 0.92,
    tags: ["swarm", "harmonic"],
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("kb_snapshots").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("rulesets").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("kb_snapshots").doc("snap_1").set(
      makeValidSnapshotPayload(ALICE_UID)
    )
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("rulesets").doc("rule_1").set(
      makeValidRulesetPayload(ALICE_UID)
    )
  );
});

test("Root /users/{userId} doc and arbitrary top-level paths remain denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).set({ userId: ALICE_UID }));
  await assertFails(aliceDb.collection("tasks").doc("t1").set({ title: "nope" }));
});

test("Owner kb_snapshots: Kotlin-mirrored create, list, get, partial update, delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("kb_snapshots");

  // Empty list succeeds (allow list does not inspect existing())
  await assertSucceeds(col.orderBy("updatedAt", "desc").get());

  // Create
  await assertSucceeds(col.doc("snap_01").set(makeValidSnapshotPayload(ALICE_UID)));

  // Get & ordered list
  await assertSucceeds(col.doc("snap_01").get());
  await assertSucceeds(col.orderBy("updatedAt", "desc").get());

  // Partial update preserving createdAt & userId
  await assertSucceeds(
    col.doc("snap_01").update({
      title: "Harmonic Resonance Snapshot v2",
      rulesCount: 14,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete
  await assertSucceeds(col.doc("snap_01").delete());
});

test("Owner rulesets: Kotlin-mirrored create, list, partial update, delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("rulesets");

  await assertSucceeds(col.orderBy("updatedAt", "desc").get());
  await assertSucceeds(col.doc("ruleset_01").set(makeValidRulesetPayload(ALICE_UID)));
  await assertSucceeds(
    col.doc("ruleset_01").update({
      epistemicStatus: "empirical",
      confidence: 0.98,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(col.doc("ruleset_01").delete());
});

test("Cross-user isolation: Alice cannot read, list, create, update, or delete Bob's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).collection("kb_snapshots").doc("bob_snap").set(
      makeValidSnapshotPayload(BOB_UID)
    );
    await db.collection("users").doc(BOB_UID).collection("rulesets").doc("bob_rule").set(
      makeValidRulesetPayload(BOB_UID)
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobSnaps = aliceDb.collection("users").doc(BOB_UID).collection("kb_snapshots");
  const bobRules = aliceDb.collection("users").doc(BOB_UID).collection("rulesets");

  await assertFails(bobSnaps.get());
  await assertFails(bobSnaps.doc("bob_snap").get());
  await assertFails(bobSnaps.doc("bob_snap_new").set(makeValidSnapshotPayload(ALICE_UID)));
  await assertFails(bobSnaps.doc("bob_snap").update({ title: "Hijacked", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(bobSnaps.doc("bob_snap").delete());

  await assertFails(bobRules.get());
  await assertFails(bobRules.doc("bob_rule").get());
  await assertFails(bobRules.doc("bob_rule_new").set(makeValidRulesetPayload(BOB_UID)));
  await assertFails(bobRules.doc("bob_rule").update({ title: "Hijacked", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(bobRules.doc("bob_rule").delete());
});

test("Security bounds & negative tests: ghost keys, @DocumentId id injection, immutability, timestamps, ranges", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const snaps = aliceDb.collection("users").doc(ALICE_UID).collection("kb_snapshots");
  const rules = aliceDb.collection("users").doc(ALICE_UID).collection("rulesets");

  // Injecting @DocumentId "id" key fails
  await assertFails(
    snaps.doc("snap_with_id").set({ ...makeValidSnapshotPayload(ALICE_UID), id: "snap_with_id" })
  );

  // Ghost field fails
  await assertFails(
    rules.doc("rule_ghost").set({ ...makeValidRulesetPayload(ALICE_UID), isAdmin: true })
  );

  // Invalid doc ID fails
  await assertFails(
    snaps.doc("bad id!").set(makeValidSnapshotPayload(ALICE_UID))
  );

  // Future timestamp fails
  await assertFails(
    rules.doc("rule_future").set({
      ...makeValidRulesetPayload(ALICE_UID),
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Invalid enum or out-of-bounds confidence or >10 tags fail
  await assertFails(
    rules.doc("rule_bad_enum").set({
      ...makeValidRulesetPayload(ALICE_UID),
      epistemicStatus: "invented",
    })
  );
  await assertFails(
    rules.doc("rule_bad_conf").set({
      ...makeValidRulesetPayload(ALICE_UID),
      confidence: 1.5,
    })
  );
  await assertFails(
    rules.doc("rule_too_many_tags").set({
      ...makeValidRulesetPayload(ALICE_UID),
      tags: ["1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11"],
    })
  );

  // Immutable createdAt & userId on update fail
  await assertSucceeds(snaps.doc("snap_immut").set(makeValidSnapshotPayload(ALICE_UID)));
  await assertFails(
    snaps.doc("snap_immut").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    snaps.doc("snap_immut").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
