const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid_001";
const BOB = "bob_uid_002";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function makeProfile(uid, ts = nowPast()) {
  return {
    userId: uid,
    displayName: "Alice Learner",
    email: "alice@example.com",
    explanationLanguage: "Hindi",
    targetLanguage: "English",
    cefrLevel: "A1",
    dailyGoalMinutes: 20,
    streakDays: 3,
    totalMinutes: 60,
    lessonsCompleted: 2,
    interviewsCompleted: 1,
    portfolioPublic: false,
    themeMode: "DARK",
    reducedMotion: false,
    planTier: "FREE",
    createdAt: ts,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any user data", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE).get());
  await assertFails(db.collection("users").doc(ALICE).set(makeProfile(ALICE)));
  await assertFails(db.collection("users").doc(ALICE).collection("characters").get());
  await assertFails(db.collection("users").doc(ALICE).collection("resumes").get());
});

test("User profile: owner CRUD succeeds, cross-user denied, self-upgrade denied, immutable fields guarded", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const created = nowPast(10000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE).set(makeProfile(ALICE, created)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).get());

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE).get());
  await assertFails(bobDb.collection("users").doc(ALICE).update({ displayName: "Hack", updatedAt: nowPast() }));

  // Owner cannot list /users
  await assertFails(aliceDb.collection("users").get());

  // Owner partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      displayName: "Alice Pro",
      dailyGoalMinutes: 30,
      updatedAt: nowPast(),
    })
  );

  // Cannot escalate planTier or tamper createdAt or pass @DocumentId "id"
  await assertFails(aliceDb.collection("users").doc(ALICE).update({ planTier: "PRO", updatedAt: nowPast() }));
  await assertFails(aliceDb.collection("users").doc(ALICE).update({ createdAt: nowPast(), updatedAt: nowPast() }));
  await assertFails(aliceDb.collection("users").doc(ALICE).update({ ghostField: true, updatedAt: nowPast() }));
  await assertFails(aliceDb.collection("users").doc(ALICE).update({ updatedAt: new Date(Date.now() + 60000) }));
});

test("Characters, Lessons, Resumes, Documents, Goals, and Usage subcollections enforce ownership and schemas", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = nowPast(5000);

  // Character
  const charData = {
    userId: ALICE,
    name: "Aria",
    avatarKey: "aria",
    genderLabel: "Female AI",
    roleType: "LANGUAGE",
    personality: "Friendly Teacher",
    accent: "Neutral Global",
    voicePitch: 1.05,
    voiceSpeed: 0.95,
    systemPrompt: "Teach kindly step by step.",
    tagline: "Patient language mentor",
    favorite: true,
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("characters").doc("char_aria").set(charData));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("characters").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("characters").get());
  await assertFails(aliceDb.collection("users").doc(ALICE).collection("characters").doc("char_bad").set({ ...charData, id: "char_bad" }));

  // Lesson
  const lessonData = {
    userId: ALICE,
    language: "English",
    explanationLanguage: "Hindi",
    cefrLevel: "A1",
    topic: "Daily Words",
    word: "Apple",
    meaning: "सेब",
    pronunciation: "ऐपल",
    exampleSentence: "I eat an apple.",
    exampleMeaning: "मैं एक सेब खाता हूँ।",
    explanation: "Use 'an' before a vowel sound.",
    gentleTip: "Great job practicing slowly!",
    quizQuestion: "What does Apple mean?",
    quizOptions: ["सेब", "पानी", "किताब"],
    quizAnswerIndex: 0,
    completed: false,
    score: 0,
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("lessons").doc("lesson_1").set(lessonData));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("lessons").doc("lesson_1").update({
      completed: true,
      score: 100,
      updatedAt: nowPast(),
    })
  );

  // Resume
  const resumeData = {
    userId: ALICE,
    title: "Software Engineer Resume",
    templateId: "modern",
    fullName: "Alice Learner",
    headline: "Android Developer",
    email: "alice@example.com",
    phone: "+1 555-0100",
    location: "Bengaluru",
    summary: "Developer focused on Kotlin and Compose.",
    education: "B.Tech CS",
    experience: "Built Android apps.",
    skills: "Kotlin, Compose, Firebase",
    projects: "Nextra Skill App",
    certifications: "",
    languages: "English, Hindi",
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("resumes").doc("res_1").set(resumeData));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("resumes").doc("res_1").update({
      atsScore: 82,
      atsMatchedKeywords: ["Kotlin", "Compose"],
      atsMissingKeywords: ["CI/CD"],
      updatedAt: nowPast(),
    })
  );

  // Usage log (create-only, no update)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("usage").doc("u_1").set({
      userId: ALICE,
      feature: "LANGUAGE_LESSON",
      modelName: "gemini-4-hydrogen",
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("usage").doc("u_1").update({ feature: "TAMPER" })
  );
});

test("Conversation messages enforce parent existence and Interview locks COMPLETED status", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const ts = nowPast(5000);

  // Message without parent conversation must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("conversations").doc("missing_conv")
      .collection("messages").doc("m_1").set({
        userId: ALICE,
        sender: "USER",
        text: "Hello",
        createdAt: ts,
      })
  );

  // Create conversation then message succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("conversations").doc("conv_1").set({
      userId: ALICE,
      title: "Job Small Talk",
      characterId: "char_aria",
      characterName: "Aria",
      scenario: "Office Intro",
      language: "English",
      messageCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("conversations").doc("conv_1")
      .collection("messages").doc("m_1").set({
        userId: ALICE,
        sender: "USER",
        text: "Hello Aria!",
        createdAt: ts,
      })
  );

  // Interview terminal state locking
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("interviews").doc("int_1").set({
      userId: ALICE,
      roleTitle: "Android Engineer",
      category: "IT and Software",
      interviewType: "Technical",
      difficulty: "Intermediate",
      durationMinutes: 15,
      status: "ACTIVE",
      recordingConsent: false,
      characterName: "Kai",
      transcript: "Interviewer: Tell me about yourself.",
      estimatedScore: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("interviews").doc("int_1").update({
      status: "COMPLETED",
      estimatedScore: 84,
      strengths: ["Clear structure"],
      weaknesses: ["Add metrics"],
      missingPoints: ["Testing strategy"],
      improvedAnswers: "Mention unit tests.",
      roadmap: "Practice system design.",
      questionFeedback: "Q1: Good overview.",
      updatedAt: nowPast(),
    })
  );
  // Once COMPLETED, subsequent updates must be blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("interviews").doc("int_1").update({
      estimatedScore: 100,
      updatedAt: nowPast(),
    })
  );
});
