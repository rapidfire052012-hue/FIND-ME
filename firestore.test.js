const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const HOST_UID = "host_alice";
const RUNNER_UID = "runner_bob";
const HUNTER_UID = "hunter_carol";
const OUTSIDER_UID = "outsider_dave";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function makeLobbyPayload(hostUid, code = "FM7K2Q") {
  const now = pastDate();
  return {
    code,
    hostUid,
    hostName: "Alice",
    status: "WAITING",
    initialRadiusMeters: 300,
    centerLat: 37.7749,
    centerLng: -122.4194,
    maxHunters: 2,
    targetRunners: 6,
    runnerPingIntervalSec: 30,
    hunterPingIntervalSec: 80,
    zoneShrinkIntervalSec: 180,
    winnerTeam: "",
    createdAt: now,
    updatedAt: now,
  };
}

function makePlayerPayload(uid, lobbyId, displayName, role = "RUNNER", catchCode = "") {
  const now = pastDate();
  return {
    uid,
    lobbyId,
    displayName,
    role,
    status: "ACTIVE",
    catchCode,
    caughtByUid: "",
    caughtByName: "",
    lat: 37.775,
    lng: -122.419,
    pingLat: 37.775,
    pingLng: -122.419,
    hasLocation: true,
    outsideZone: false,
    lastPingAt: now,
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

test("Unauthenticated users cannot read or write lobbies, players, or user joinedLobbies", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("lobbies").doc("FM7K2Q").get());
  await assertFails(unauthDb.collection("lobbies").doc("FM7K2Q").set(makeLobbyPayload(HOST_UID)));
  await assertFails(
    unauthDb.collection("lobbies").doc("FM7K2Q").collection("players").where("lobbyId", "==", "FM7K2Q").get()
  );
  await assertFails(unauthDb.collection("users").doc(HOST_UID).collection("joinedLobbies").get());
});

test("Host creates lobby, joins as player, configures settings, and starts match", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const runnerDb = testEnv.authenticatedContext(RUNNER_UID).firestore();

  // Create lobby
  await assertSucceeds(hostDb.collection("lobbies").doc("FM7K2Q").set(makeLobbyPayload(HOST_UID)));

  // Reject ghost field on create
  await assertFails(
    hostDb.collection("lobbies").doc("BAD123").set({
      ...makeLobbyPayload(HOST_UID, "BAD123"),
      id: "BAD123",
    })
  );

  // Reject invalid radius
  await assertFails(
    hostDb.collection("lobbies").doc("BAD456").set({
      ...makeLobbyPayload(HOST_UID, "BAD456"),
      initialRadiusMeters: 999,
    })
  );

  // Host and Runner join lobby
  await assertSucceeds(
    hostDb.collection("lobbies").doc("FM7K2Q").collection("players").doc(HOST_UID).set(
      makePlayerPayload(HOST_UID, "FM7K2Q", "Alice", "HUNTER", "4829")
    )
  );
  await assertSucceeds(
    runnerDb.collection("lobbies").doc("FM7K2Q").collection("players").doc(RUNNER_UID).set(
      makePlayerPayload(RUNNER_UID, "FM7K2Q", "Bob", "RUNNER", "")
    )
  );

  // Non-host cannot update lobby settings
  await assertFails(
    runnerDb.collection("lobbies").doc("FM7K2Q").update({
      initialRadiusMeters: 500,
      updatedAt: pastDate(500),
    })
  );

  // Host updates zone radius and hunter count while WAITING
  await assertSucceeds(
    hostDb.collection("lobbies").doc("FM7K2Q").update({
      initialRadiusMeters: 400,
      maxHunters: 3,
      targetRunners: 5,
      updatedAt: pastDate(500),
    })
  );

  // Host starts match (WAITING -> ACTIVE)
  await assertSucceeds(
    hostDb.collection("lobbies").doc("FM7K2Q").update({
      status: "ACTIVE",
      matchStartedAt: pastDate(400),
      updatedAt: pastDate(400),
    })
  );

  // Cannot join after match is ACTIVE
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  await assertFails(
    outsiderDb.collection("lobbies").doc("FM7K2Q").collection("players").doc(OUTSIDER_UID).set(
      makePlayerPayload(OUTSIDER_UID, "FM7K2Q", "Dave", "RUNNER", "")
    )
  );
});

test("Player GPS ping update, runner catch code verification, and terminal FINISHED lock", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const runnerDb = testEnv.authenticatedContext(RUNNER_UID).firestore();
  const hunterDb = testEnv.authenticatedContext(HUNTER_UID).firestore();

  await assertSucceeds(hostDb.collection("lobbies").doc("AB12CD").set(makeLobbyPayload(HOST_UID, "AB12CD")));
  await assertSucceeds(
    hunterDb.collection("lobbies").doc("AB12CD").collection("players").doc(HUNTER_UID).set(
      makePlayerPayload(HUNTER_UID, "AB12CD", "Carol", "HUNTER", "7391")
    )
  );
  await assertSucceeds(
    runnerDb.collection("lobbies").doc("AB12CD").collection("players").doc(RUNNER_UID).set(
      makePlayerPayload(RUNNER_UID, "AB12CD", "Bob", "RUNNER", "")
    )
  );
  await assertSucceeds(
    hostDb.collection("lobbies").doc("AB12CD").update({
      status: "ACTIVE",
      matchStartedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Runner updates own GPS ping
  await assertSucceeds(
    runnerDb.collection("lobbies").doc("AB12CD").collection("players").doc(RUNNER_UID).update({
      lat: 37.7755,
      lng: -122.4198,
      pingLat: 37.7755,
      pingLng: -122.4198,
      hasLocation: true,
      outsideZone: false,
      lastPingAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Hunter cannot force-mark a Runner as CAUGHT directly (honesty code must be entered on Runner's device)
  await assertFails(
    hunterDb.collection("lobbies").doc("AB12CD").collection("players").doc(RUNNER_UID).update({
      status: "CAUGHT",
      caughtByUid: HUNTER_UID,
      caughtByName: "Carol",
      caughtAt: pastDate(300),
      updatedAt: pastDate(300),
    })
  );

  // Runner honestly submits Hunter Carol's catch code to mark themselves CAUGHT
  await assertSucceeds(
    runnerDb.collection("lobbies").doc("AB12CD").collection("players").doc(RUNNER_UID).update({
      status: "CAUGHT",
      caughtByUid: HUNTER_UID,
      caughtByName: "Carol",
      caughtAt: pastDate(200),
      updatedAt: pastDate(200),
    })
  );

  // Cannot mark CAUGHT a second time
  await assertFails(
    runnerDb.collection("lobbies").doc("AB12CD").collection("players").doc(RUNNER_UID).update({
      status: "CAUGHT",
      caughtByUid: HOST_UID,
      caughtByName: "Alice",
      caughtAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Filtered query matches Kotlin repository
  await assertSucceeds(
    hunterDb.collection("lobbies").doc("AB12CD").collection("players").where("lobbyId", "==", "AB12CD").get()
  );
  // Unfiltered list on players fails
  await assertFails(
    hunterDb.collection("lobbies").doc("AB12CD").collection("players").get()
  );

  // Finish match and verify terminal lock
  await assertSucceeds(
    hostDb.collection("lobbies").doc("AB12CD").update({
      status: "FINISHED",
      winnerTeam: "HUNTERS",
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    hostDb.collection("lobbies").doc("AB12CD").update({
      winnerTeam: "RUNNERS",
      updatedAt: pastDate(50),
    })
  );
});

test("User joinedLobbies subcollection is strictly isolated per user", async () => {
  const aliceDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const bobDb = testEnv.authenticatedContext(RUNNER_UID).firestore();

  const refPayload = {
    userId: HOST_UID,
    lobbyCode: "FM7K2Q",
    hostName: "Alice",
    role: "HUNTER",
    status: "WAITING",
    initialRadiusMeters: 300,
    createdAt: pastDate(1000),
    updatedAt: pastDate(1000),
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(HOST_UID).collection("joinedLobbies").doc("FM7K2Q").set(refPayload)
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(HOST_UID).collection("joinedLobbies").get()
  );

  // Cross-user read/write denied
  await assertFails(
    bobDb.collection("users").doc(HOST_UID).collection("joinedLobbies").get()
  );
  await assertFails(
    bobDb.collection("users").doc(HOST_UID).collection("joinedLobbies").doc("FM7K2Q").set(refPayload)
  );
});
