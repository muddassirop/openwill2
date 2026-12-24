const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_01";
const BOB_UID = "bob_uid_02";
const MALLORY_UID = "mallory_uid_03";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function workspacePayload(ownerUid, inviteCode = "VELO99") {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId: ownerUid,
    name: "ThreeJS Studio",
    description: "Animated WebGL video pipeline",
    language: "javascript",
    branch: "main",
    inviteCode,
    memberUids: [ownerUid],
    memberEmails: ["alice@example.com"],
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write workspaces or tasks", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("workspaces").get());
  await assertFails(unauth.collection("workspaces").doc("ws_1").set(workspacePayload(ALICE_UID)));
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("tasks").get());
});

test("Owner can create, read, query, and update workspace; non-member blocked", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const mallory = testEnv.authenticatedContext(MALLORY_UID).firestore();

  await assertSucceeds(alice.collection("workspaces").doc("ws_1").set(workspacePayload(ALICE_UID)));
  await assertSucceeds(alice.collection("workspaces").doc("ws_1").get());
  await assertSucceeds(
    alice.collection("workspaces").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Unfiltered list query denied
  await assertFails(alice.collection("workspaces").get());
  // Non-member cannot read or edit
  await assertFails(mallory.collection("workspaces").doc("ws_1").get());
  await assertFails(
    mallory.collection("workspaces").doc("ws_1").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Owner can update branch metadata
  await assertSucceeds(
    alice.collection("workspaces").doc("ws_1").update({
      branch: "feat-shaders",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Collaborator can join workspace via workspaceInvites and collaborate on files", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(alice.collection("workspaces").doc("ws_collab").set(workspacePayload(ALICE_UID, "JOIN42")));
  await assertSucceeds(
    alice.collection("workspaceInvites").doc("JOIN42").set({
      workspaceId: "ws_collab",
      workspaceName: "ThreeJS Studio",
      ownerId: ALICE_UID,
      createdAt: now,
    })
  );

  // Invite list is strictly disallowed
  await assertFails(bob.collection("workspaceInvites").get());
  // Direct lookup by invite code succeeds
  await assertSucceeds(bob.collection("workspaceInvites").doc("JOIN42").get());

  // Bob joins adding only himself
  await assertSucceeds(
    bob.collection("workspaces").doc("ws_collab").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberEmails: ["alice@example.com", "bob@example.com"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Create collaborative file with denormalized memberUids
  await assertSucceeds(
    alice.collection("workspaces").doc("ws_collab").collection("files").doc("file_1").set({
      ownerId: ALICE_UID,
      workspaceId: "ws_collab",
      memberUids: [ALICE_UID, BOB_UID],
      path: "scene.js",
      name: "scene.js",
      language: "javascript",
      content: "const scene = new THREE.Scene();",
      lastEditedBy: ALICE_UID,
      lastEditedByName: "Alice",
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob queries files with memberUids filter and edits file
  await assertSucceeds(
    bob.collection("workspaces").doc("ws_collab").collection("files")
      .where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bob.collection("workspaces").doc("ws_collab").collection("files").doc("file_1").update({
      content: "const scene = new THREE.Scene(); // updated",
      lastEditedBy: BOB_UID,
      lastEditedByName: "Bob",
      version: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Extra @DocumentId `id` field rejected
  await assertFails(
    alice.collection("workspaces").doc("ws_collab").collection("files").doc("file_bad").set({
      id: "file_bad",
      ownerId: ALICE_UID,
      workspaceId: "ws_collab",
      memberUids: [ALICE_UID, BOB_UID],
      path: "bad.js",
      name: "bad.js",
      language: "javascript",
      content: "",
      lastEditedBy: ALICE_UID,
      lastEditedByName: "Alice",
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("User-scoped tasks, extensions, and custom provider metadata enforce isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      title: "Render 60fps intro",
      notes: "Use PowerShell script",
      status: "TODO",
      priority: "HIGH",
      workspaceId: "ws_1",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("tasks").get());

  // Reject ghost API key field in providers collection
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("providers").doc("prov_1").set({
      name: "My Provider",
      baseUrl: "https://api.example.com/v1",
      modelId: "coder-1",
      protocol: "OPENAI_COMPAT",
      enabled: true,
      apiKey: "secret-should-fail",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("providers").doc("prov_1").set({
      name: "OpenRouter",
      baseUrl: "https://openrouter.ai/api/v1",
      modelId: "qwen/qwen-2.5-coder-32b-instruct",
      protocol: "OPENAI_COMPAT",
      enabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject future tampered timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("extensions").doc("ext_1").set({
      name: "ThreeJS Helper",
      commandPrefix: "three",
      description: "Quick scene tools",
      category: "3D",
      scriptTemplate: "Write-Host 'Ready'",
      enabled: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );
});
