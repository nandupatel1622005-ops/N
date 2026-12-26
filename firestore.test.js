const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_parent_1";
const BOB_UID = "bob_parent_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, now) {
  return {
    userId: uid,
    childName: "Aarav",
    deviceName: "Aarav Phone",
    dailyLimitMinutes: 180,
    bedtimeEnabled: true,
    bedtimeStart: "21:30",
    bedtimeEnd: "07:00",
    studyModeActive: false,
    batteryPercent: 82,
    charging: false,
    networkType: "Wi-Fi",
    storageUsedGb: 38.4,
    storageTotalGb: 128.0,
    deviceModel: "Pixel 8a",
    androidVersion: "15",
    pairingCode: "SN-4821",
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

test("Unauthenticated users are denied all access", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, now)));
  await assertFails(db.collection("users").doc(ALICE_UID).collection("app_rules").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("activity_logs").get());
});

test("Owner can create and partially update FamilyProfile; ghost fields and future timestamps fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, now))
  );

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      studyModeActive: true,
      dailyLimitMinutes: 150,
      lastCheckInLabel: "Home Wi-Fi",
      lastLatitude: 28.6139,
      lastLongitude: 77.209,
      lastAccuracyMeters: 18.5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt tamper
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set(validProfile(BOB_UID, new Date(Date.now() + 60000)))
  );

  // Reject @DocumentId `id` inside payload
  await assertFails(
    aliceDb.collection("users").doc("alice_with_id").set({
      ...validProfile("alice_with_id", now),
      id: "alice_with_id",
    })
  );

  // Reject listing /users collection
  await assertFails(aliceDb.collection("users").get());
});

test("Cross-user access is strictly denied on profile and subcollections", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfile(BOB_UID, now));
    await db.collection("users").doc(BOB_UID).collection("trusted_contacts").doc("c1").set({
      name: "Mom",
      phone: "9876543210",
      relation: "Parent",
      emergency: true,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ childName: "Spoof", updatedAt: now }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("trusted_contacts").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("trusted_contacts").doc("c1").delete());
});

test("Owner can CRUD all user-scoped subcollections with Kotlin-aligned payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 4000);

  // Empty list reads succeed
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("app_rules").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("safe_zones").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("trusted_contacts").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("vault_items").get());

  // AppRule create + update
  const ruleRef = aliceDb.collection("users").doc(ALICE_UID).collection("app_rules").doc("rule_1");
  await assertSucceeds(
    ruleRef.set({
      packageName: "com.google.android.youtube",
      appName: "YouTube",
      category: "Video",
      dailyLimitMinutes: 60,
      usedTodayMinutes: 25,
      blockedDuringBedtime: true,
      allowed: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ruleRef.update({
      dailyLimitMinutes: 45,
      blockedDuringBedtime: true,
      allowed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Cannot mutate packageName
  await assertFails(
    ruleRef.update({
      packageName: "com.other.app",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // SafeZone create + update
  const zoneRef = aliceDb.collection("users").doc(ALICE_UID).collection("safe_zones").doc("zone_1");
  await assertSucceeds(
    zoneRef.set({
      name: "Home",
      addressLabel: "Sector 14 Residence",
      latitude: 28.6139,
      longitude: 77.209,
      radiusMeters: 250,
      notifyOnCheckIn: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    zoneRef.update({
      radiusMeters: 300,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // TrustedContact create + invalid short phone rejection
  const contactRef = aliceDb.collection("users").doc(ALICE_UID).collection("trusted_contacts").doc("contact_1");
  await assertSucceeds(
    contactRef.set({
      name: "Papa",
      phone: "+91 9876543210",
      relation: "Father",
      emergency: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("trusted_contacts").doc("contact_bad").set({
      name: "Bad",
      phone: "1",
      relation: "Other",
      emergency: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // ActivityLog create + invalid category rejection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("log_1").set({
      title: "Status Synced",
      detail: "Battery 82% on Wi-Fi",
      category: "STATUS",
      severity: "GOOD",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("log_bad").set({
      title: "Bad",
      detail: "Invalid enum",
      category: "KEYLOG",
      severity: "INFO",
      createdAt: now,
      updatedAt: now,
    })
  );

  // VaultItem create + query
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vault_items").doc("vault_1").set({
      title: "School ID Card",
      mediaType: "PHOTO",
      mimeType: "image/jpeg",
      sizeKb: 420,
      localUri: "content://media/picker/0/123",
      sharedBy: "CHILD",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vault_items").orderBy("createdAt", "desc").get()
  );

  // WebFilterSettings create + update + invalid category rejection
  const settingsRef = aliceDb.collection("users").doc(ALICE_UID).collection("web_filter_settings").doc("default");
  await assertSucceeds(
    settingsRef.set({
      adultFilterEnabled: true,
      safeSearchEnabled: true,
      blockedCategories: ["ADULT", "GAMBLING"],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    settingsRef.update({
      blockedCategories: ["ADULT", "GAMBLING", "SOCIAL"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    settingsRef.update({
      blockedCategories: ["UNKNOWN_CAT"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // WebFilterRule create + update + domain immutability check
  const webRuleRef = aliceDb.collection("users").doc(ALICE_UID).collection("web_rules").doc("example_com");
  await assertSucceeds(
    webRuleRef.set({
      domain: "example.com",
      label: "Distracting site",
      category: "SOCIAL",
      action: "BLOCK",
      source: "PARENT",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    webRuleRef.update({
      action: "ALLOW",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    webRuleRef.update({
      domain: "other.com",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
