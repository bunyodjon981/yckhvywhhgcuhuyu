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
const ADMIN_UID = "admin_789";
const ADMIN_EMAIL = "bunyodjonumaraliyev7@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, email = "alice@example.com", overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    username: "alisher",
    displayName: "Alisher",
    email,
    planLabel: "free",
    unlockedModels: ["alder-spark"],
    role: "user",
    responseStyle: "NORMAL",
    extendedThinking: false,
    notificationsEnabled: true,
    customInstructions: "",
    totalMessages: 0,
    accountActive: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertFails(unauth.collection("announcements").get());
  await assertFails(unauth.collection("modelRequests").get());
});

test("User can create own profile with free model only and cannot escalate role or unlock paid models", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));

  // Reject self-assigned admin role
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject self-unlocking paid model
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      unlockedModels: ["alder-spark", "alder-prime"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid profile preference update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alisher Pro",
      extendedThinking: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Future User",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation: Bob cannot read Alice profile, chats, or notifications", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID));
    await db.collection("users").doc(ALICE_UID).collection("conversations").doc("c1").set({
      title: "Secret chat",
      modelId: "alder-spark",
      pinned: false,
      messageCount: 1,
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const bob = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("conversations").doc("c1").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("conversations").get());
});

test("User conversation, messages, and project CRUD succeed for owner", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      title: "Kotlin savoli",
      modelId: "alder-spark",
      pinned: false,
      messageCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").collection("messages").doc("msg_1").set({
      role: "user",
      content: "Salom Alder",
      modelName: "Alder Spark",
      feedback: 0,
      errorFlag: false,
      createdAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").collection("messages").get()
  );
});

test("Model requests: user creates pending request and filtered query succeeds; only admin approves", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("modelRequests").doc("req_1").set({
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      userDisplayName: "Alisher",
      modelId: "alder-prime",
      modelName: "Alder Prime",
      note: "Iltimos ochib bering",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query succeeds; unfiltered query fails for normal user
  await assertSucceeds(alice.collection("modelRequests").where("userId", "==", ALICE_UID).get());
  await assertFails(alice.collection("modelRequests").get());

  // User cannot approve own request
  await assertFails(
    alice.collection("modelRequests").doc("req_1").update({
      status: "approved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin can list all requests and approve
  await assertSucceeds(admin.collection("modelRequests").get());
  await assertSucceeds(
    admin.collection("modelRequests").doc("req_1").update({
      status: "approved",
      adminReply: "Model ochildi!",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Spoofed unverified admin email is rejected", async () => {
  const spoof = testEnv.authenticatedContext("spoof_1", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(spoof.collection("users").get());
  await assertFails(
    spoof.collection("announcements").doc("ann_1").set({
      title: "Fake",
      body: "Fake body",
      kind: "info",
      authorEmail: ADMIN_EMAIL,
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Verified admin can grant models, list users, and publish announcements", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID));
  });

  const admin = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  await assertSucceeds(admin.collection("users").get());
  await assertSucceeds(
    admin.collection("users").doc(ALICE_UID).update({
      unlockedModels: ["alder-spark", "alder-pulse", "alder-prime"],
      planLabel: "pro",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    admin.collection("announcements").doc("ann_1").set({
      title: "Yangilanish",
      body: "Alder Prime ishga tushdi!",
      kind: "model",
      authorEmail: ADMIN_EMAIL,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(alice.collection("announcements").get());
  await assertFails(
    alice.collection("announcements").doc("ann_2").set({
      title: "Spam",
      body: "Spam",
      kind: "info",
      authorEmail: "alice@example.com",
      createdAt: new Date(Date.now() - 1000),
    })
  );
});
