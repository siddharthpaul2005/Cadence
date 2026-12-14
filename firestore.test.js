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

function validProfile(uid, ts) {
  return {
    userId: uid,
    dayStartMinute: 420,
    dayEndMinute: 1380,
    dailyTargetMinutes: 600,
    weeklyTargetDays: 7,
    seededDefaults: true,
    activeTimerTrackId: "",
    activeTimerStartEpochMs: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTrack(uid, ts) {
  return {
    userId: uid,
    title: "DSA",
    domain: "CAREER",
    minTargetMinutes: 180,
    maxTargetMinutes: 240,
    accentColor: "teal",
    sortOrder: 0,
    flexible: false,
    archived: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validMilestone(uid, trackId, ts) {
  return {
    userId: uid,
    trackId: trackId,
    title: "Solve 30 Graph Problems",
    notes: "Focus on BFS, Dijkstra, and Topological Sort",
    domain: "CAREER",
    priority: "HIGH",
    completed: false,
    targetDateKey: "2026-12-20",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validDailyLog(uid, dateKey, ts) {
  return {
    userId: uid,
    dateKey: dateKey,
    totalMinutes: 210,
    trackMinutes: { track_dsa: 210 },
    reflectionNote: "Completed Dijkstra & Spring Boot controller tests.",
    focusRating: 5,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user cannot read or write any user collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, past)));
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("tracks").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("milestones").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("dailyLogs").get());
});

test("Cross-user isolation blocks Bob from reading or writing Alice's data", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, past));
    await adminDb.collection("users").doc(ALICE_UID).collection("tracks").doc("track_dsa").set(validTrack(ALICE_UID, past));
    await adminDb.collection("users").doc(ALICE_UID).collection("milestones").doc("ms_1").set(validMilestone(ALICE_UID, "track_dsa", past));
    await adminDb.collection("users").doc(ALICE_UID).collection("dailyLogs").doc("2026-12-13").set(validDailyLog(ALICE_UID, "2026-12-13", past));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tracks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("milestones").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("dailyLogs").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ dailyTargetMinutes: 120, updatedAt: new Date(Date.now() - 1000) }));
});

test("Owner can create, update, and list profile, tracks, milestones, and daily logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Create & update profile
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, past)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dayStartMinute: 390,
      dayEndMinute: 1350,
      dailyTargetMinutes: 600,
      weeklyTargetDays: 6,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      activeTimerTrackId: "track_dsa",
      activeTimerStartEpochMs: Date.now() - 60000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Create, update & list tracks
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tracks").doc("track_dsa").set(validTrack(ALICE_UID, past))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tracks").orderBy("sortOrder").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tracks").doc("track_dsa").update({
      minTargetMinutes: 180,
      maxTargetMinutes: 240,
      title: "DSA & Competitive Coding",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Create, toggle & list milestones (parent track exists)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("milestones").doc("ms_1").set(validMilestone(ALICE_UID, "track_dsa", past))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("milestones").doc("ms_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("milestones").get()
  );

  // Create, update & list dailyLogs
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailyLogs").doc("2026-12-13").set(validDailyLog(ALICE_UID, "2026-12-13", past))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailyLogs").doc("2026-12-13").update({
      totalMinutes: 270,
      trackMinutes: { track_dsa: 270 },
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailyLogs").get()
  );
});

test("Rejects shadow fields, @DocumentId 'id' leakage, missing parent track, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const future = new Date(Date.now() + 60000);

  // Reject extra 'id' field on track create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tracks").doc("track_bad").set({
      id: "track_bad",
      ...validTrack(ALICE_UID, past),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tracks").doc("track_future").set(validTrack(ALICE_UID, future))
  );

  // Reject milestone referencing non-existent parent track
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("milestones").doc("ms_orphan").set(validMilestone(ALICE_UID, "missing_track", past))
  );

  // Reject invalid dateKey format on dailyLogs
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("dailyLogs").doc("bad_date").set(validDailyLog(ALICE_UID, "bad_date", past))
  );
});
