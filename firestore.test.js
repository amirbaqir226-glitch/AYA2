const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_aya_123";
const BOB_UID = "bob_aya_456";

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

test("Unauthenticated users cannot read or write profiles, tasks, characters, or messages", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("characters").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("chat_messages").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").doc("t1").set({
      userId: ALICE_UID,
      title: "Test",
      details: "",
      category: "DAILY",
      priority: "MEDIUM",
      completed: false,
      timerMinutes: 15,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, update, and list tasks with exact Kotlin payload shape", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "إنجاز خطة اليوم",
      details: "ترتيب المهام مع آية",
      category: "DAILY",
      priority: "HIGH",
      completed: false,
      timerMinutes: 25,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );

  // Reject @DocumentId `id` inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_2").set({
      id: "task_2",
      userId: ALICE_UID,
      title: "Invalid",
      details: "",
      category: "DAILY",
      priority: "LOW",
      completed: false,
      timerMinutes: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can create and update user profile, living characters, and chat messages", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Amr",
      email: "amr@example.com",
      robotName: "آية",
      robotGender: "FEMALE",
      userGender: "MALE",
      dialect: "IRAQI",
      customInstructions: "جاوبني بلهجة عراقية حلوة",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      robotName: "نور",
      robotGender: "MALE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("characters").doc("char_1").set({
      userId: ALICE_UID,
      name: "حمودي",
      role: "صديق الغرفة",
      personality: "كوميدي وذكي",
      dialect: "IRAQI",
      gender: "MALE",
      userSelf: false,
      hunger: 80,
      thirst: 75,
      happiness: 90,
      energy: 85,
      level: 1,
      xp: 20,
      mood: "سعيد",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chat_messages").doc("msg_1").set({
      userId: ALICE_UID,
      sender: "USER",
      text: "أوكي يا آية",
      mode: "CHAT",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("characters").doc("c_alice").set({
      userId: ALICE_UID,
      name: "آية",
      role: "مساعدة ذكية",
      personality: "لطيفة",
      dialect: "IRAQI",
      gender: "FEMALE",
      userSelf: false,
      hunger: 100,
      thirst: 100,
      happiness: 100,
      energy: 100,
      level: 1,
      xp: 0,
      mood: "نشيطة",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("characters").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("characters").doc("c_alice").update({
      hunger: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
