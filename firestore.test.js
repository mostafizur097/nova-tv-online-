const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_001";
const BOB_UID = "bob_user_002";
const ADMIN_UID = "admin_user_999";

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

test("Unauthenticated users cannot read or write channels or user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("channels").where("active", "==", true).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("favorites").doc("ch_1").set({
      userId: ALICE_UID,
      channelId: "ch_1",
      channelName: "Test TV",
      country: "Bangladesh",
      language: "Bengali",
      category: "News",
      streamUrl: "https://example.com/live.m3u8",
      streamFormat: "HLS",
      sourceName: "Public Source",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Public channels: authenticated user can query active==true; unfiltered query or non-admin write fails", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = new Date(Date.now() - 5000);
    await db.collection("admins").doc(ADMIN_UID).set({ role: "admin" });
    await db.collection("channels").doc("ch_active").set({
      name: "Public News Live",
      logoUrl: "https://example.com/logo.png",
      country: "International",
      language: "English",
      category: "News",
      streamUrl: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
      streamFormat: "HLS",
      sourceName: "Mux Public Stream",
      sourceAttribution: "Public test stream",
      active: true,
      featured: true,
      popular: true,
      lastVerifiedAt: now,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("channels").doc("ch_inactive").set({
      name: "Offline Channel",
      country: "International",
      language: "English",
      category: "News",
      streamUrl: "https://example.com/offline.m3u8",
      streamFormat: "HLS",
      sourceName: "Public",
      active: false,
      featured: false,
      popular: false,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();

  // Filtered active query succeeds
  await assertSucceeds(aliceDb.collection("channels").where("active", "==", true).get());
  await assertSucceeds(aliceDb.collection("channels").doc("ch_active").get());

  // Inactive doc get & unfiltered list fail
  await assertFails(aliceDb.collection("channels").doc("ch_inactive").get());
  await assertFails(aliceDb.collection("channels").get());

  // Non-admin cannot create/update/delete global channels
  const now = new Date(Date.now() - 1000);
  await assertFails(
    aliceDb.collection("channels").doc("ch_rogue").set({
      name: "Rogue TV",
      country: "International",
      language: "English",
      category: "News",
      streamUrl: "https://example.com/rogue.m3u8",
      streamFormat: "HLS",
      sourceName: "Rogue",
      active: true,
      featured: false,
      popular: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin can create and update global channel
  await assertSucceeds(
    adminDb.collection("channels").doc("ch_admin_new").set({
      name: "Verified Broadcast",
      country: "Bangladesh",
      language: "Bengali",
      category: "Bangladesh TV",
      streamUrl: "https://example.com/verified.m3u8",
      streamFormat: "HLS",
      sourceName: "Official Feed",
      active: true,
      featured: false,
      popular: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("User favorites, history, preferences, and imported_channels enforce owner isolation & schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates favorite (no `id` field, optional logoUrl omitted when empty/null)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("ch_1").set({
      userId: ALICE_UID,
      channelId: "ch_1",
      channelName: "Public News",
      country: "International",
      language: "English",
      category: "News",
      streamUrl: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
      streamFormat: "HLS",
      sourceName: "Mux",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject ghost `id` field or mismatched userId
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("ch_ghost").set({
      id: "ch_ghost",
      userId: ALICE_UID,
      channelId: "ch_ghost",
      channelName: "Ghost",
      country: "International",
      language: "English",
      category: "News",
      streamUrl: "https://example.com/a.m3u8",
      streamFormat: "HLS",
      sourceName: "Test",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can list her own favorites; Bob cannot read/write Alice's
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favorites").doc("ch_1").delete());

  // Preferences create + partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("default").set({
      userId: ALICE_UID,
      themeMode: "DARK",
      languageCode: "bn",
      autoPlay: true,
      preferHttpsOnly: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("default").update({
      languageCode: "en",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification in preferences update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("default").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // History + Imported channels
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("history").doc("ch_1").set({
      userId: ALICE_UID,
      channelId: "ch_1",
      channelName: "Public News",
      country: "International",
      category: "News",
      streamUrl: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
      streamFormat: "HLS",
      watchedAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("imported_channels").doc("imp_1").set({
      userId: ALICE_UID,
      name: "My Legal Feed",
      country: "Bangladesh",
      language: "Bengali",
      category: "Bangladesh TV",
      streamUrl: "https://example.com/legal.m3u8",
      streamFormat: "HLS",
      sourceName: "User M3U Import",
      sourceAttribution: "User-provided M3U",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("history").doc("ch_future").set({
      userId: ALICE_UID,
      channelId: "ch_future",
      channelName: "Future TV",
      country: "International",
      category: "News",
      streamUrl: "https://example.com/a.m3u8",
      streamFormat: "HLS",
      watchedAt: new Date(Date.now() + 60000),
      createdAt: now,
      updatedAt: now,
    })
  );
});
