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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").where("accountStatus", "==", "active").get());
  await assertFails(unauthDb.collection("posts").where("moderationStatus", "==", "active").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("reels").where("moderationStatus", "==", "active").get());
  await assertFails(unauthDb.collection("messages").where("participantIds", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("reports").where("reporterId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("settings").doc("global").get());
});

test("User profile creation, PII isolation, and privilege escalation prevention", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const ts = pastDate(5000);

  // Alice creates valid profile (no PII)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_dev",
      displayName: "Alice Dev",
      bio: "Building on SocialSphere",
      location: "San Francisco",
      avatarUrl: "",
      coverUrl: "",
      accountVisibility: "public",
      accountStatus: "active",
      verifiedBadge: false,
      onlineStatus: "online",
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      lastActiveAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice saves private PII in subcollection (including phoneNumber)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("info").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      phoneNumber: "+8801712345678",
      notifyLikes: true,
      notifyComments: true,
      notifyFollows: true,
      notifyMessages: true,
      darkModeEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot read Alice's private PII (email/phone)
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("info").get()
  );

  // Alice cannot self-promote verifiedBadge or modify accountStatus
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      verifiedBadge: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "banned",
      updatedAt: pastDate(1000),
    })
  );

  // Shadow update with ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Updated",
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );

  // Filtered query succeeds, unfiltered query fails
  await assertSucceeds(
    bobDb.collection("users").where("accountStatus", "==", "active").get()
  );
  await assertFails(bobDb.collection("users").get());
});

test("Posts, reactions, comments parent-check, and engagement counters", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Alice creates a post (NO @DocumentId `id` key)
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice Dev",
      authorUsername: "alice_dev",
      authorAvatarUrl: "",
      caption: "Hello SocialSphere! #launch",
      mediaUrls: [],
      mediaType: "text",
      hashtags: ["launch"],
      category: "Technology",
      visibility: "public",
      moderationStatus: "active",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject payload containing @DocumentId `id` field
  await assertFails(
    aliceDb.collection("posts").doc("post_bad").set({
      id: "post_bad",
      authorId: ALICE_UID,
      authorName: "Alice Dev",
      authorUsername: "alice_dev",
      caption: "Bad post",
      mediaUrls: [],
      mediaType: "text",
      hashtags: [],
      category: "General",
      visibility: "public",
      moderationStatus: "active",
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot edit Alice's caption
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      caption: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );

  // Bob can increment likesCount by +1
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").update({
      likesCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot jump likesCount by +100
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      likesCount: 100,
      updatedAt: pastDate(1000),
    })
  );

  // Bob can comment on existing post_1
  await assertSucceeds(
    bobDb.collection("comments").doc("comment_1").set({
      targetType: "post",
      targetId: "post_1",
      parentCommentId: "",
      authorId: BOB_UID,
      authorName: "Bob Builder",
      authorUsername: "bob_b",
      authorAvatarUrl: "",
      text: "Congrats on the launch!",
      moderationStatus: "active",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Orphan comment on non-existent post fails
  await assertFails(
    bobDb.collection("comments").doc("comment_orphan").set({
      targetType: "post",
      targetId: "nonexistent_post",
      parentCommentId: "",
      authorId: BOB_UID,
      authorName: "Bob Builder",
      authorUsername: "bob_b",
      text: "Orphan",
      moderationStatus: "active",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Feed query aligned with rule passes; unfiltered query fails
  await assertSucceeds(
    bobDb.collection("posts")
      .where("moderationStatus", "==", "active")
      .where("visibility", "==", "public")
      .get()
  );
  await assertFails(bobDb.collection("posts").get());

  // Increment commentsCount to 1, then verify third-party cannot delete Bob's comment, while Bob can delete and decrement -1
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").update({
      commentsCount: 1,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(aliceDb.collection("comments").doc("comment_1").delete());
  await assertSucceeds(bobDb.collection("comments").doc("comment_1").delete());
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").update({
      commentsCount: 0,
      updatedAt: pastDate(500),
    })
  );
});

test("Stories and viewer tracking isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);
  const expires = new Date(Date.now() + 86400000);

  await assertSucceeds(
    aliceDb.collection("stories").doc("story_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorUsername: "alice_dev",
      authorAvatarUrl: "",
      mediaUrl: "https://example.com/story.jpg",
      mediaType: "image",
      caption: "Morning coffee",
      viewsCount: 0,
      moderationStatus: "active",
      expiresAt: expires,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob records view
  await assertSucceeds(
    bobDb.collection("stories").doc("story_1").collection("views").doc(BOB_UID).set({
      viewerId: BOB_UID,
      viewerName: "Bob",
      viewerUsername: "bob_b",
      viewerAvatarUrl: "",
      viewedAt: pastDate(1000),
    })
  );

  // Alice (author) can list viewers; Bob cannot list viewers
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_1").collection("views").get()
  );
  await assertFails(
    bobDb.collection("stories").doc("story_1").collection("views").get()
  );
});

test("Messaging participant isolation and read receipts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_999").firestore();
  const ts = pastDate(5000);
  const convId = `${ALICE_UID}_${BOB_UID}`;

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantIds: [ALICE_UID, BOB_UID],
      otherDisplayInfo: "Alice & Bob",
      lastMessage: "Hey Bob!",
      lastSenderId: ALICE_UID,
      blockedByUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("messages").doc("msg_1").set({
      conversationId: convId,
      participantIds: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      recipientId: BOB_UID,
      text: "Hey Bob!",
      mediaUrl: "",
      mediaType: "text",
      readStatus: "sent",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can query and mark message as read
  await assertSucceeds(
    bobDb.collection("messages")
      .where("participantIds", "array-contains", BOB_UID)
      .get()
  );
  await assertSucceeds(
    bobDb.collection("messages").doc("msg_1").update({
      readStatus: "read",
      updatedAt: pastDate(1000),
    })
  );

  // Charlie cannot read or query Alice & Bob's messages
  await assertFails(charlieDb.collection("messages").doc("msg_1").get());
  await assertFails(
    charlieDb.collection("messages").where("participantIds", "array-contains", ALICE_UID).get()
  );
});

test("Admin RBAC, Email Spoofing defense, and Audit Log immutability", async () => {
  const ts = pastDate(5000);

  // Seed admin record for ADMIN_UID
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: "admin@socialsphere.app",
      role: "super_admin",
      grantedBy: "system",
      createdAt: ts,
      updatedAt: ts,
    });
    await ctx.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "bob_b",
      displayName: "Bob",
      accountVisibility: "public",
      accountStatus: "active",
      verifiedBadge: false,
      onlineStatus: "online",
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Spoofed unverified bootstrap email MUST fail
  const spoofedDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: "tsahamed2014@gmail.com",
      email_verified: false,
    })
    .firestore();
  await assertFails(
    spoofedDb.collection("users").doc(BOB_UID).update({
      accountStatus: "suspended",
      updatedAt: pastDate(1000),
    })
  );

  // Verified bootstrap email succeeds
  const bootstrapAdminDb = testEnv
    .authenticatedContext("boot_uid", {
      email: "tsahamed2014@gmail.com",
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(
    bootstrapAdminDb.collection("settings").doc("global").set({
      appName: "SocialSphere",
      maintenanceMode: false,
      allowRegistrations: true,
      maxUploadMb: 50,
      categories: ["Technology", "Art", "Music"],
      trendingHashtags: ["socialsphere", "creators"],
      releaseVersionName: "1.0.0",
      releaseVersionCode: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Regular user cannot write settings, read admin_logs, or suspend users
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("admin_logs").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      accountStatus: "banned",
      updatedAt: pastDate(1000),
    })
  );

  // Admin can suspend Bob and write immutable audit log
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  await assertSucceeds(
    adminDb.collection("users").doc(BOB_UID).update({
      accountStatus: "suspended",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("admin_logs").doc("log_1").set({
      adminUid: ADMIN_UID,
      adminEmail: "admin@socialsphere.app",
      action: "SUSPEND_USER",
      targetType: "user",
      targetId: BOB_UID,
      details: "Policy violation",
      createdAt: pastDate(1000),
    })
  );
  // Even admin cannot tamper with or delete audit logs
  await assertFails(
    adminDb.collection("admin_logs").doc("log_1").update({ details: "Erased" })
  );
  await assertFails(adminDb.collection("admin_logs").doc("log_1").delete());

  // Admin can grant moderator role, moderator can read admin_logs, and admin can revoke moderator role
  await assertSucceeds(
    adminDb.collection("admins").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice_dev",
      role: "moderator",
      grantedBy: ADMIN_UID,
      createdAt: pastDate(900),
      updatedAt: pastDate(900),
    })
  );
  await assertSucceeds(aliceDb.collection("admin_logs").get());
  await assertSucceeds(
    adminDb.collection("admins").doc(ALICE_UID).update({
      email: "alice@example.com",
      role: "super_admin",
      grantedBy: ADMIN_UID,
      updatedAt: pastDate(800),
    })
  );
  await assertSucceeds(adminDb.collection("admins").doc(ALICE_UID).delete());
  await assertFails(aliceDb.collection("admin_logs").get());
});
