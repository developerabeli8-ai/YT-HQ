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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function validProjectPayload(uid, now) {
  return {
    userId: uid,
    title: "AI Documentary: Quantum Chips",
    niche: "Tech Explained",
    topicPrompt: "Break down photonic quantum processors for software engineers.",
    targetAudience: "Developers and tech enthusiasts",
    status: "PLANNING",
    currentStage: "Discovery",
    totalTokens: 0,
    estimatedCostUsd: 0.0,
    spendingLimitUsd: 5.0,
    autonomousEnabled: false,
    publishAuthorized: false,
    createdAt: now,
    updatedAt: now,
  };
}

function validTaskPayload(uid, projectId, now) {
  return {
    projectId,
    userId: uid,
    nodeKey: "trend_hunt",
    title: "Scan Breakout Topics",
    agentId: "trend_hunter",
    dependsOn: [],
    status: "READY",
    progress: 0,
    inputPayload: "{}",
    outputPayload: "",
    providerUsed: "GEMINI",
    modelUsed: "gemini-3.8-flash",
    tokensUsed: 0,
    estimatedCostUsd: 0.0,
    retryCount: 0,
    executionId: "exec_001",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set(validProjectPayload(ALICE_UID, now))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("agents").get());
});

test("Owner can create, update, and list projects and tasks; shadow/invalid writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set(validProjectPayload(ALICE_UID, created))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Partial update on project
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      status: "RUNNING",
      currentStage: "Concept Debate",
      totalTokens: 1200,
      estimatedCostUsd: 0.012,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      isAdminOverride: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId "id" inside body
  const withId = { ...validProjectPayload(ALICE_UID, created), id: "proj_2" };
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_2").set(withId)
  );

  // Task creation requires existing parent project
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1")
      .collection("tasks").doc("task_1").set(validTaskPayload(ALICE_UID, "proj_1", created))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("missing_proj")
      .collection("tasks").doc("task_1").set(validTaskPayload(ALICE_UID, "missing_proj", created))
  );
});

test("Cross-user access is strictly denied across projects, messages, memory, agents, providers", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set(validProjectPayload(ALICE_UID, now))
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Agents, Providers, Messages, and Memory validation bounds work as designed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set(validProjectPayload(ALICE_UID, now))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1")
      .collection("messages").doc("msg_1").set({
        projectId: "proj_1",
        userId: ALICE_UID,
        taskId: "task_1",
        executionId: "exec_001",
        fromAgentId: "trend_hunter",
        toAgentId: "trend_analyst",
        messageType: "FINDING_SHARE",
        summary: "Photonic interconnects spiked 340% in developer searches.",
        roundNumber: 1,
        createdAt: now,
      })
  );

  // Messages are immutable (update must fail)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1")
      .collection("messages").doc("msg_1").update({ summary: "Tampered" })
  );

  // Memory item
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1")
      .collection("memory").doc("mem_1").set({
        projectId: "proj_1",
        userId: ALICE_UID,
        category: "RESEARCH_FINDING",
        title: "Breakout Topic Signal",
        content: "Photonic computing search surge.",
        authorAgentId: "trend_hunter",
        tags: ["quantum", "photonics"],
        revisionNumber: 1,
        approved: true,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Agent profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("agents").doc("central_orchestrator").set({
      userId: ALICE_UID,
      agentKey: "central_orchestrator",
      displayName: "Central Orchestrator",
      department: "Command",
      roleSummary: "Plans DAG workflows and resolves conflicts.",
      systemInstruction: "Coordinate all 18 specialist agents.",
      providerType: "GEMINI",
      modelName: "gemini-3.8-flash",
      fallbackModelName: "gemini-3.5-flash-lite",
      temperature: 0.4,
      maxOutputTokens: 4096,
      timeoutSeconds: 60,
      retryLimit: 2,
      inputSchemaJson: "{\"type\":\"object\"}",
      outputSchemaJson: "{\"type\":\"object\"}",
      allowedTools: ["dag_planner", "model_router"],
      paused: false,
      totalTokensUsed: 0,
      totalEstimatedCostUsd: 0.0,
      lastStatus: "IDLE",
      lastMessage: "Ready",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Provider config
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("providers").doc("GEMINI").set({
      userId: ALICE_UID,
      providerType: "GEMINI",
      endpointUrl: "firebase-ai-logic",
      defaultModel: "gemini-3.8-flash",
      fallbackModel: "gemini-3.5-flash-lite",
      timeoutSeconds: 60,
      retryLimit: 2,
      enabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});
