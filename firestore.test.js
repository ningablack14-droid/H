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
const CHARLIE_UID = "charlie_789";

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

function buildRoomPayload(hostUid, roomCode, visibility = "public") {
  const now = new Date(Date.now() - 1000);
  return {
    roomCode,
    hostUid,
    guestUid: "",
    hostName: "Alice FC",
    guestName: "",
    hostTeamId: "madrid_royals",
    guestTeamId: "manchester_blues",
    stadiumId: "emerald_arena_night",
    visibility,
    status: "waiting",
    hostScore: 0,
    guestScore: 0,
    matchSeconds: 0,
    matchHalf: 1,
    ballX: 0.0,
    ballY: 0.11,
    ballZ: 0.0,
    ballVx: 0.0,
    ballVy: 0.0,
    ballVz: 0.0,
    playerPositions: [0.0, -10.0, 0.0],
    guestInputX: 0.0,
    guestInputY: 0.0,
    guestSprint: false,
    guestAction: "NONE",
    guestSeq: 0,
    lastEvent: "WAITING",
    hostHeartbeat: Date.now(),
    guestHeartbeat: 0,
    winnerUid: "",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write profiles, leaderboards, or rooms", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("leaderboard").where("ranked", "==", true).get());
  await assertFails(unauthDb.collection("match_rooms").doc("UF1234").get());
  await assertFails(
    unauthDb.collection("match_rooms").doc("UF1234").set(buildRoomPayload(ALICE_UID, "UF1234"))
  );
});

test("User profile isolation and strict schema validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Striker",
      preferredTeamId: "barca_phoenix",
      wins: 3,
      draws: 1,
      losses: 0,
      goalsScored: 12,
      goalsConceded: 4,
      rating: 1250,
      careerLevel: 2,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      wins: 4,
      goalsScored: 15,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ wins: 99, updatedAt: new Date(Date.now() - 500) })
  );

  // Shadow field injection fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Leaderboard enforces ranked filter on list and owner-only writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      clubId: "madrid_royals",
      wins: 5,
      draws: 0,
      losses: 1,
      goalsScored: 18,
      rating: 1320,
      ranked: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered list query succeeds
  await assertSucceeds(bobDb.collection("leaderboard").where("ranked", "==", true).get());
  // Unfiltered list fails
  await assertFails(bobDb.collection("leaderboard").get());
  // Bob cannot overwrite Alice's leaderboard entry
  await assertFails(
    bobDb.collection("leaderboard").doc(ALICE_UID).update({ rating: 9000, updatedAt: now })
  );
});

test("Online match room: create, join, host sync, guest input, and anti-cheat validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Host creates public room
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("UF9988").set(buildRoomPayload(ALICE_UID, "UF9988", "public"))
  );

  // Public matchmaking query succeeds
  await assertSucceeds(
    bobDb.collection("match_rooms").where("status", "==", "waiting").where("visibility", "==", "public").get()
  );

  // Guest joins room
  await assertSucceeds(
    bobDb.collection("match_rooms").doc("UF9988").update({
      guestUid: BOB_UID,
      guestName: "Bob United",
      guestTeamId: "london_cannons",
      status: "playing",
      guestHeartbeat: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Host syncs physics & score
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("UF9988").update({
      ballX: 12.5,
      ballY: 0.4,
      ballZ: -3.2,
      hostScore: 1,
      matchSeconds: 45,
      playerPositions: [1.0, -5.0, 0.5, 2.0, 5.0, -0.5],
      lastEvent: "GOAL_HOME",
      hostHeartbeat: Date.now(),
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Guest sends valid inputs
  await assertSucceeds(
    bobDb.collection("match_rooms").doc("UF9988").update({
      guestInputX: 0.8,
      guestInputY: -0.4,
      guestSprint: true,
      guestAction: "SHOOT",
      guestSeq: 12,
      guestHeartbeat: Date.now(),
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // ANTI-CHEAT: Guest cannot modify hostScore or ballX!
  await assertFails(
    bobDb.collection("match_rooms").doc("UF9988").update({
      guestScore: 10,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Third party Charlie cannot tamper with active room
  await assertFails(
    charlieDb.collection("match_rooms").doc("UF9988").update({
      guestInputX: 1.0,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Host finishes match (terminal state)
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("UF9988").update({
      status: "finished",
      winnerUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Terminal lock: no further updates allowed after finished
  await assertFails(
    aliceDb.collection("match_rooms").doc("UF9988").update({
      hostScore: 5,
      updatedAt: new Date(Date.now() - 50),
    })
  );
});

test("Private rooms cannot be scraped via unfiltered list, but can be fetched by exact roomCode doc ID", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("PRIV77").set(buildRoomPayload(ALICE_UID, "PRIV77", "private"))
  );

  await assertFails(bobDb.collection("match_rooms").get());
  await assertSucceeds(bobDb.collection("match_rooms").doc("PRIV77").get());
});
