const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_dev_123";
const BOB_UID = "bob_user_456";
const ADMIN_UID = "admin_ab_999";
const ADMIN_EMAIL = "rebatibhusal3@gmail.com";

const SAMPLE_SHA256 = "a".repeat(64);
const SAMPLE_SHA256_V2 = "b".repeat(64);
const CERT_SHA256 = "c".repeat(64);
const OTHER_CERT_SHA256 = "d".repeat(64);

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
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

test("Unauthenticated users cannot read or write any store collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("apps").where("status", "==", "VERIFIED").get());
  await assertFails(unauthDb.collection("developers").where("verified", "==", true).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("reports").where("reporterId", "==", ALICE_UID).get());
});

test("Users collection: strict PII owner isolation and shadow field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Dev",
      email: "alice@example.com",
      wishlistAppIds: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot read or update Alice's PII profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" }));

  // Owner partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      wishlistAppIds: ["app_calc_pro"],
      updatedAt: pastDate(1000),
    })
  );

  // Shadow field or @DocumentId `id` fails
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      displayName: "Bob",
      wishlistAppIds: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Developers collection: registration, anti-self-verification, and admin verification", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_1", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const ts = pastDate();

  // Cannot self-verify on create
  await assertFails(
    aliceDb.collection("developers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      studioName: "Alice Studio",
      handle: "alicestudio",
      bio: "Building clean utilities.",
      verified: true,
      totalDownloads: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid create with verified=false succeeds
  await assertSucceeds(
    aliceDb.collection("developers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      studioName: "Alice Studio",
      handle: "alicestudio",
      bio: "Building clean utilities.",
      websiteUrl: "https://alicestudio.example.com",
      verified: false,
      totalDownloads: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Spoofed unverified email admin cannot verify
  await assertFails(
    spoofedAdminDb.collection("developers").doc(ALICE_UID).update({
      verified: true,
      updatedAt: pastDate(1000),
    })
  );

  // Real verified admin can verify developer
  await assertSucceeds(
    adminDb.collection("developers").doc(ALICE_UID).update({
      verified: true,
      updatedAt: pastDate(1000),
    })
  );

  // Bob can list verified developers, but not unfiltered
  await assertSucceeds(bobDb.collection("developers").where("verified", "==", true).get());
  await assertFails(bobDb.collection("developers").get());
});

test("Apps collection: publish gate, signing cert lock, admin verification, quarantine, and downloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const ts = pastDate(10000);

  // Unregistered developer cannot publish
  const appPayload = {
    developerId: ALICE_UID,
    developerName: "Alice Studio",
    developerVerified: false,
    title: "Nova Notes",
    packageName: "com.alice.novanotes",
    summary: "Fast encrypted markdown notes",
    description: "Offline-first encrypted notes built for security-conscious teams.",
    category: "PRODUCTIVITY",
    versionName: "1.0.0",
    versionCode: 1,
    minSdk: 24,
    apkUrl: "https://cdn.abdevstore.example.com/apks/novanotes-1.0.0.apk",
    apkSizeBytes: 4250000,
    apkSha256: SAMPLE_SHA256,
    signingCertSha256: CERT_SHA256,
    permissions: ["android.permission.INTERNET"],
    changelog: "Initial release",
    status: "PENDING_REVIEW",
    downloadCount: 0,
    ratingSum: 0,
    ratingCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };

  await assertFails(aliceDb.collection("apps").doc("app_novanotes").set(appPayload));

  // Register developer first
  await assertSucceeds(
    aliceDb.collection("developers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      studioName: "Alice Studio",
      handle: "alicestudio",
      bio: "Security apps",
      verified: false,
      totalDownloads: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Non-admin cannot self-publish as VERIFIED
  await assertFails(
    aliceDb.collection("apps").doc("app_novanotes").set({
      ...appPayload,
      status: "VERIFIED",
    })
  );

  // HTTP (non-HTTPS) APK URL rejected
  await assertFails(
    aliceDb.collection("apps").doc("app_novanotes").set({
      ...appPayload,
      apkUrl: "http://insecure.example.com/app.apk",
    })
  );

  // Valid PENDING_REVIEW publish succeeds
  await assertSucceeds(aliceDb.collection("apps").doc("app_novanotes").set(appPayload));

  // Bob cannot list unfiltered apps or read unverified app
  await assertFails(bobDb.collection("apps").get());
  await assertFails(bobDb.collection("apps").doc("app_novanotes").get());

  // Alice can list her own apps
  await assertSucceeds(aliceDb.collection("apps").where("developerId", "==", ALICE_UID).get());

  // Admin approves app to VERIFIED
  await assertSucceeds(
    adminDb.collection("apps").doc("app_novanotes").update({
      status: "VERIFIED",
      securityNotes: "SHA-256 and signature verified clean.",
      updatedAt: pastDate(5000),
    })
  );

  // Bob can now query VERIFIED apps
  await assertSucceeds(bobDb.collection("apps").where("status", "==", "VERIFIED").get());

  // Developer pushes valid v2 update with matching signing cert
  await assertSucceeds(
    aliceDb.collection("apps").doc("app_novanotes").update({
      versionName: "1.1.0",
      versionCode: 2,
      apkSha256: SAMPLE_SHA256_V2,
      changelog: "Added biometric lock",
      updatedAt: pastDate(3000),
    })
  );

  // Developer CANNOT swap signingCertSha256 or packageName (Signing Key Lock!)
  await assertFails(
    aliceDb.collection("apps").doc("app_novanotes").update({
      signingCertSha256: OTHER_CERT_SHA256,
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(
    aliceDb.collection("apps").doc("app_novanotes").update({
      packageName: "com.hijacked.app",
      updatedAt: pastDate(2000),
    })
  );

  // User download increment by +1 succeeds, +5 fails
  await assertSucceeds(
    bobDb.collection("apps").doc("app_novanotes").update({
      downloadCount: 1,
      updatedAt: pastDate(1500),
    })
  );
  await assertFails(
    bobDb.collection("apps").doc("app_novanotes").update({
      downloadCount: 6,
      updatedAt: pastDate(1000),
    })
  );

  // Admin quarantines app -> developer cannot update quarantined app
  await assertSucceeds(
    adminDb.collection("apps").doc("app_novanotes").update({
      status: "QUARANTINED",
      securityNotes: "Flagged for suspicious behavior",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("apps").doc("app_novanotes").update({
      status: "VERIFIED",
      updatedAt: pastDate(200),
    })
  );
});

test("Reviews & Reports: atomic review batch, filtered queries, and security reporting", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const ts = pastDate(10000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("apps").doc("app_novanotes").set({
      developerId: ALICE_UID,
      developerName: "Alice Studio",
      developerVerified: true,
      title: "Nova Notes",
      packageName: "com.alice.novanotes",
      summary: "Fast encrypted markdown notes",
      description: "Offline-first encrypted notes built for security-conscious teams.",
      category: "PRODUCTIVITY",
      versionName: "1.0.0",
      versionCode: 1,
      minSdk: 24,
      apkUrl: "https://cdn.abdevstore.example.com/apks/novanotes-1.0.0.apk",
      apkSizeBytes: 4250000,
      apkSha256: SAMPLE_SHA256,
      signingCertSha256: CERT_SHA256,
      permissions: ["android.permission.INTERNET"],
      status: "VERIFIED",
      downloadCount: 10,
      ratingSum: 0,
      ratingCount: 0,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Atomic batch: create review + increment ratingCount & ratingSum
  const batch = bobDb.batch();
  const reviewRef = bobDb.collection("apps").doc("app_novanotes").collection("reviews").doc(BOB_UID);
  const appRef = bobDb.collection("apps").doc("app_novanotes");
  batch.set(reviewRef, {
    appId: "app_novanotes",
    userId: BOB_UID,
    authorName: "Bob User",
    rating: 5,
    comment: "Clean and verified!",
    createdAt: pastDate(2000),
    updatedAt: pastDate(2000),
  });
  batch.update(appRef, {
    ratingCount: 1,
    ratingSum: 5,
    updatedAt: pastDate(2000),
  });
  await assertSucceeds(batch.commit());

  // Filtered reviews query succeeds; unfiltered fails
  await assertSucceeds(
    aliceDb.collection("apps").doc("app_novanotes").collection("reviews").where("appId", "==", "app_novanotes").get()
  );
  await assertFails(
    aliceDb.collection("apps").doc("app_novanotes").collection("reviews").get()
  );

  // Report creation & isolation
  await assertSucceeds(
    bobDb.collection("reports").doc("rep_1").set({
      appId: "app_novanotes",
      appTitle: "Nova Notes",
      reporterId: BOB_UID,
      reason: "BROKEN_APK",
      details: "Download stalled at 90% on Android 15.",
      status: "OPEN",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Alice cannot read Bob's report; Bob and Admin can
  await assertFails(aliceDb.collection("reports").doc("rep_1").get());
  await assertSucceeds(bobDb.collection("reports").where("reporterId", "==", BOB_UID).get());
  await assertSucceeds(adminDb.collection("reports").get());
});
