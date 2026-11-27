const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";
const CHARLIE_UID = "charlie_uid_303";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function validUserPayload(uid) {
  const ts = pastDate();
  return {
    userId: uid,
    displayName: "Alice Student",
    email: "alice@example.com",
    bio: "CS Major",
    dailyGoal: 5,
    themeMode: "SYSTEM",
    notificationsEnabled: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSubjectPayload(uid) {
  const ts = pastDate();
  return {
    userId: uid,
    name: "C Programming",
    description: "Pointers, arrays, strings, functions",
    categoryType: "ACADEMIC",
    colorHex: "#5B4CE6",
    iconKey: "code",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTaskPayload(uid) {
  const ts = pastDate();
  return {
    userId: uid,
    title: "Pointers Assignment",
    description: "Complete exercises 1-10",
    notes: "Review double pointers",
    subjectId: "subj_cprog",
    subjectName: "C Programming",
    subjectColorHex: "#5B4CE6",
    category: "Academic",
    labels: ["exam", "lab"],
    priority: "HIGH",
    status: "IN_PROGRESS",
    dueAtMillis: Date.now() + 86400000,
    recurrence: "NONE",
    subtasks: [{ id: "st_1", title: "Read notes", done: false }],
    attachments: [],
    completedAtMillis: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSharedTaskPayload(ownerId, permission = "COPY_ONLY", active = true) {
  const ts = pastDate();
  return {
    ownerId,
    ownerName: "Alice Student",
    originTaskId: "task_1",
    title: "Data Structures Lab",
    description: "Implement binary search tree",
    notes: "Include traversal tests",
    subjectName: "Data Structures",
    subjectColorHex: "#0EA5E9",
    category: "Academic",
    labels: ["trees"],
    priority: "HIGH",
    dueAtMillis: Date.now() + 172800000,
    recurrence: "NONE",
    subtasks: [{ id: "st_1", title: "Insert node", done: false }],
    attachments: [],
    active,
    permission,
    copyCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validCollaborationPayload(ownerId, memberUids, shareId = null) {
  const ts = pastDate();
  const base = {
    ownerId,
    ownerName: "Alice Student",
    originTaskId: "task_1",
    title: "Computer Networks Project",
    description: "Build packet analyzer",
    subjectName: "Computer Networks",
    subjectColorHex: "#10B981",
    priority: "URGENT",
    dueAtMillis: Date.now() + 259200000,
    memberUids,
    collaboratorNames: { [ownerId]: "Alice Student" },
    collabStatus: "ACTIVE",
    progressPercent: 0,
    comments: [],
    createdAt: ts,
    updatedAt: ts,
  };
  if (shareId) base.shareId = shareId;
  return base;
}

function validSubmissionPayload(collabId, ownerId, submitterId) {
  const ts = pastDate();
  return {
    collaborationId: collabId,
    taskTitle: "Computer Networks Project",
    ownerId,
    submitterId,
    submitterName: "Bob Collaborator",
    note: "Uploaded test run screenshot",
    evidenceType: "IMAGE",
    fileName: "wireshark_result.jpg",
    mimeType: "image/jpeg",
    evidenceData: "ZmFrZWJhc2U2NA==",
    fileSizeBytes: 1024,
    reviewStatus: "SUBMITTED",
    ownerFeedback: "",
    createdAt: ts,
    updatedAt: ts,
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

// 1. UNAUTHENTICATED DENIAL ACROSS ALL COLLECTIONS
test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(unauthDb.collection("sharedTasks").doc("share1234").get());
  await assertFails(unauthDb.collection("collaborations").get());
  await assertFails(unauthDb.collection("submissions").get());
});

// 2. USER PROFILE PII ISOLATION & SHADOW UPDATE PROTECTION
test("User profile: owner CRUD succeeds, cross-user PII read fails, ghost field fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice K.",
      dailyGoal: 8,
      themeMode: "DARK",
      updatedAt: pastDate(500),
    })
  );

  // Cross-user PII read denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  // Listing users collection denied
  await assertFails(aliceDb.collection("users").get());
  // Shadow update with ghost field denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
  // Future timestamp rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validUserPayload(BOB_UID),
      createdAt: new Date(Date.now() + 60000),
    })
  );
});

// 3. PRIVATE SUBJECTS & TASKS ISOLATION (USER A CANNOT ACCESS USER B)
test("Tasks & Subjects: strict multi-user isolation and Kotlin payload parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subjects").doc("subj_cprog").set(validSubjectPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set(validTaskPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );

  // Partial update on task succeeds; mutating createdAt fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      status: "COMPLETED",
      completedAtMillis: Date.now(),
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Extra @DocumentId 'id' field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_bad").set({
      id: "task_bad",
      ...validTaskPayload(ALICE_UID),
    })
  );

  // Bob CANNOT read, list, update, or delete Alice's tasks or subjects
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("subjects").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      title: "Hijacked",
      updatedAt: pastDate(500),
    })
  );
});

// 4. SHARED TASK LINKS: ACTIVE/DISABLED, COPY COUNT, ANTI-SCRAPING, INDEPENDENT COPY
test("Shared tasks: active link get & copyCount increment succeed; disabled link & scraping fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("sharedTasks").doc("ShareCode1234").set(validSharedTaskPayload(ALICE_UID, "COPY_ONLY", true))
  );

  // Owner filtered list succeeds; unfiltered list fails
  await assertSucceeds(aliceDb.collection("sharedTasks").where("ownerId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("sharedTasks").get());

  // Bob can open active share link by exact ID
  await assertSucceeds(bobDb.collection("sharedTasks").doc("ShareCode1234").get());

  // Bob creates independent copy in his own tasks + increments copyCount
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("tasks").doc("copy_1").set({
      ...validTaskPayload(BOB_UID),
      originTaskId: "task_1",
      originOwnerId: ALICE_UID,
      originOwnerName: "Alice Student",
    })
  );
  await assertSucceeds(
    bobDb.collection("sharedTasks").doc("ShareCode1234").update({
      copyCount: 1,
      updatedAt: pastDate(500),
    })
  );

  // Bob cannot tamper with shared task title or disable Alice's link
  await assertFails(
    bobDb.collection("sharedTasks").doc("ShareCode1234").update({
      title: "Tampered",
      updatedAt: pastDate(500),
    })
  );

  // Alice disables the link -> Bob can no longer view it
  await assertSucceeds(
    aliceDb.collection("sharedTasks").doc("ShareCode1234").update({
      active: false,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(bobDb.collection("sharedTasks").doc("ShareCode1234").get());
  // Alice can still view her disabled link
  await assertSucceeds(aliceDb.collection("sharedTasks").doc("ShareCode1234").get());
});

// 5. COLLABORATIONS & PROOF SUBMISSIONS: TIERED PERMISSIONS & OWNER-ONLY APPROVAL
test("Collaborations & Submissions: tiered member updates, proof submission, owner-only approval & terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Alice creates a collaboration with Bob
  await assertSucceeds(
    aliceDb.collection("collaborations").doc("collab_1").set(validCollaborationPayload(ALICE_UID, [ALICE_UID, BOB_UID]))
  );

  // Member query succeeds for Alice & Bob; Charlie cannot read or list
  await assertSucceeds(bobDb.collection("collaborations").where("memberUids", "array-contains", BOB_UID).get());
  await assertFails(charlieDb.collection("collaborations").doc("collab_1").get());
  await assertFails(charlieDb.collection("collaborations").get());

  // Bob updates progress & submits for review
  await assertSucceeds(
    bobDb.collection("collaborations").doc("collab_1").update({
      progressPercent: 80,
      collabStatus: "SUBMITTED_FOR_REVIEW",
      updatedAt: pastDate(500),
    })
  );

  // Bob CANNOT self-approve the collaboration!
  await assertFails(
    bobDb.collection("collaborations").doc("collab_1").update({
      collabStatus: "APPROVED",
      updatedAt: pastDate(400),
    })
  );

  // Bob submits proof evidence
  await assertSucceeds(
    bobDb.collection("submissions").doc("sub_1").set(validSubmissionPayload("collab_1", ALICE_UID, BOB_UID))
  );

  // Charlie (non-member) cannot submit proof or read Bob's submission
  await assertFails(
    charlieDb.collection("submissions").doc("sub_hack").set(validSubmissionPayload("collab_1", ALICE_UID, CHARLIE_UID))
  );
  await assertFails(charlieDb.collection("submissions").doc("sub_1").get());

  // Owner & Submitter scoped queries succeed
  await assertSucceeds(aliceDb.collection("submissions").where("ownerId", "==", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("submissions").where("submitterId", "==", BOB_UID).get());

  // Bob CANNOT approve his own proof submission!
  await assertFails(
    bobDb.collection("submissions").doc("sub_1").update({
      reviewStatus: "APPROVED",
      ownerFeedback: "Self approved",
      reviewedAt: pastDate(300),
      updatedAt: pastDate(300),
    })
  );

  // Alice (owner) approves Bob's submission
  await assertSucceeds(
    aliceDb.collection("submissions").doc("sub_1").update({
      reviewStatus: "APPROVED",
      ownerFeedback: "Great work!",
      reviewedAt: pastDate(300),
      updatedAt: pastDate(300),
    })
  );

  // Terminal state lock: once APPROVED, submission cannot be modified again
  await assertFails(
    aliceDb.collection("submissions").doc("sub_1").update({
      reviewStatus: "REJECTED",
      ownerFeedback: "Changed mind",
      reviewedAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );
});

// 6. COLLABORATOR JOINING VIA COLLABORATE SHARE LINK
test("Collaborator can join collaboration via active COLLABORATE share link but not COPY_ONLY link", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("sharedTasks").doc("ShareCollab01").set(validSharedTaskPayload(ALICE_UID, "COLLABORATE", true))
  );
  await assertSucceeds(
    aliceDb.collection("sharedTasks").doc("ShareCopy01").set(validSharedTaskPayload(ALICE_UID, "COPY_ONLY", true))
  );

  // Joining COLLABORATE link succeeds
  await assertSucceeds(
    bobDb.collection("collaborations").doc("collab_joined").set(
      validCollaborationPayload(ALICE_UID, [ALICE_UID, BOB_UID], "ShareCollab01")
    )
  );

  // Joining COPY_ONLY link fails
  await assertFails(
    bobDb.collection("collaborations").doc("collab_blocked").set(
      validCollaborationPayload(ALICE_UID, [ALICE_UID, BOB_UID], "ShareCopy01")
    )
  );
});

// 7. NOTIFICATIONS: CROSS-USER DELIVERY & RECIPIENT-ONLY READING
test("Notifications: sender can deliver unread notification; only recipient can read or mark read", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("ntf_1").set({
      recipientId: ALICE_UID,
      senderId: BOB_UID,
      senderName: "Bob",
      type: "PROOF_SUBMITTED",
      title: "Proof Submitted",
      message: "Bob uploaded screenshot proof.",
      referenceId: "sub_1",
      read: false,
      createdAt: pastDate(),
    })
  );

  // Bob cannot read Alice's notifications
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  // Alice reads and marks read
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("ntf_1").update({ read: true })
  );
});
