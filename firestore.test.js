const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";
const CAROL_UID = "carol_uid_3";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function convId(a, b) {
  return a < b ? `${a}__${b}` : `${b}__${a}`;
}

function nowMinus(ms = 1000) {
  return new Date(Date.now() - ms);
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

test("Unauthenticated users are denied everywhere", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("profiles").where("profileVisibility", "==", "PUBLIC").get());
  await assertFails(db.collection("notes").where("visibility", "==", "PUBLIC").get());
  await assertFails(db.collection("friendships").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(db.collection("conversations").where("memberUids", "array-contains", ALICE_UID).get());
});

test("Profiles and unique handles enforce ownership and schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowMinus(5000);

  await assertSucceeds(
    aliceDb.collection("handles").doc("alice_notes").set({ uid: ALICE_UID, createdAt: ts })
  );
  // Duplicate claim by Bob fails
  await assertFails(
    bobDb.collection("handles").doc("alice_notes").set({ uid: BOB_UID, createdAt: ts })
  );

  // Alice creates valid profile (no PII) with Social World fields
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).set({
      uid: ALICE_UID,
      handle: "alice_notes",
      displayName: "Alice Rahman",
      nickname: "Ali",
      avatarUrl: "https://firebasestorage.googleapis.com/v0/b/test/o/alice.jpg?alt=media",
      avatarStoragePath: `avatars/${ALICE_UID}/profile.jpg`,
      city: "Munshiganj Sadar",
      bio: "Hello Social World!",
      avatarColorHex: "#1E3A5F",
      profileVisibility: "PUBLIC",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject ghost/PII field (email/password) on profile
  await assertFails(
    bobDb.collection("profiles").doc(BOB_UID).set({
      uid: BOB_UID,
      handle: "bob_notes",
      displayName: "Bob",
      bio: "Hi",
      avatarColorHex: "#D96240",
      profileVisibility: "PUBLIC",
      email: "bob@example.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("profiles").doc(BOB_UID).set({
      uid: BOB_UID,
      handle: "bob_notes",
      displayName: "Bob",
      bio: "Hi",
      avatarColorHex: "#D96240",
      profileVisibility: "PUBLIC",
      password: "secret",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice can update nickname and city
  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      nickname: "Alee",
      city: "Tongibari, Munshiganj",
      updatedAt: nowMinus(),
    })
  );

  // Bob can read Alice's public profile with aligned query, cannot edit it
  await assertSucceeds(
    bobDb.collection("profiles").where("profileVisibility", "==", "PUBLIC").get()
  );
  await assertFails(bobDb.collection("profiles").get());
  await assertFails(
    bobDb.collection("profiles").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: nowMinus() })
  );
});

test("Notes allow public feed, author edit/delete, and friends-only isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const ts = nowMinus(10000);

  // Public note by Alice
  await assertSucceeds(
    aliceDb.collection("notes").doc("note_pub").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_notes",
      authorAvatarColor: "#1E3A5F",
      title: "Rainy tea",
      content: "Writing on NoteCircle.",
      category: "Diary",
      paperStyle: "honey",
      visibility: "PUBLIC",
      allowedUids: [ALICE_UID],
      likeCount: 0,
      commentCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject extra `id` field (@DocumentId rule parity)
  await assertFails(
    aliceDb.collection("notes").doc("note_bad_id").set({
      id: "note_bad_id",
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_notes",
      authorAvatarColor: "#1E3A5F",
      title: "Bad",
      content: "Should fail",
      category: "Thought",
      paperStyle: "cream",
      visibility: "PUBLIC",
      likeCount: 0,
      commentCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("notes").doc("note_future").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_notes",
      authorAvatarColor: "#1E3A5F",
      title: "Future",
      content: "Tampered clock",
      category: "Thought",
      paperStyle: "cream",
      visibility: "PUBLIC",
      likeCount: 0,
      commentCount: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Friends-only note shared with Bob (not Carol)
  await assertSucceeds(
    aliceDb.collection("notes").doc("note_friends").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_notes",
      authorAvatarColor: "#1E3A5F",
      title: "Secret poem",
      content: "For friends only.",
      category: "Poem",
      paperStyle: "sage",
      visibility: "FRIENDS_ONLY",
      allowedUids: [ALICE_UID, BOB_UID],
      likeCount: 0,
      commentCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(bobDb.collection("notes").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(bobDb.collection("notes").where("allowedUids", "array-contains", BOB_UID).get());
  await assertSucceeds(bobDb.collection("notes").doc("note_friends").get());
  await assertFails(carolDb.collection("notes").doc("note_friends").get());
  await assertFails(bobDb.collection("notes").get()); // unfiltered list denied

  // Bob can like & increment likeCount by +1, cannot edit content
  await assertSucceeds(
    bobDb.collection("notes").doc("note_pub").collection("likes").doc(BOB_UID).set({
      userId: BOB_UID,
      createdAt: nowMinus(),
    })
  );
  await assertSucceeds(
    bobDb.collection("notes").doc("note_pub").update({ likeCount: 1, updatedAt: nowMinus() })
  );
  await assertFails(
    bobDb.collection("notes").doc("note_pub").update({ likeCount: 99, updatedAt: nowMinus() })
  );
  await assertFails(
    bobDb.collection("notes").doc("note_pub").update({ content: "Hijacked", updatedAt: nowMinus() })
  );

  // Comments
  await assertSucceeds(
    bobDb.collection("notes").doc("note_pub").collection("comments").doc("c1").set({
      noteId: "note_pub",
      authorId: BOB_UID,
      authorName: "Bob",
      authorHandle: "bob_notes",
      authorAvatarColor: "#D96240",
      body: "Loved this!",
      createdAt: nowMinus(),
    })
  );
  await assertSucceeds(
    bobDb.collection("notes").doc("note_pub").update({ commentCount: 1, updatedAt: nowMinus() })
  );

  // Private bookmarks
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("bookmarks").doc("note_pub").set({
      noteId: "note_pub",
      savedAt: nowMinus(),
    })
  );
  await assertFails(
    carolDb.collection("users").doc(BOB_UID).collection("bookmarks").get()
  );
});

test("Friendships enforce requester/recipient acceptance flow", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const fid = convId(ALICE_UID, BOB_UID);
  const ts = nowMinus(5000);

  await assertSucceeds(
    aliceDb.collection("friendships").doc(fid).set({
      memberUids: [ALICE_UID, BOB_UID],
      requesterId: ALICE_UID,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice cannot self-accept her own outgoing request
  await assertFails(
    aliceDb.collection("friendships").doc(fid).update({ status: "ACCEPTED", updatedAt: nowMinus() })
  );
  // Carol cannot see or modify Alice-Bob friendship
  await assertFails(carolDb.collection("friendships").doc(fid).get());
  // Bob accepts
  await assertSucceeds(
    bobDb.collection("friendships").doc(fid).update({ status: "ACCEPTED", updatedAt: nowMinus() })
  );
  await assertSucceeds(
    bobDb.collection("friendships").where("memberUids", "array-contains", BOB_UID).get()
  );
});

test("Direct conversations and messages stay private to members", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const cid = convId(ALICE_UID, BOB_UID);
  const ts = nowMinus(5000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc(cid).set({
      memberUids: [ALICE_UID, BOB_UID],
      lastMessageText: "Salam!",
      lastSenderId: ALICE_UID,
      lastSentAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(cid).collection("messages").doc("m1").set({
      memberUids: [ALICE_UID, BOB_UID],
      senderId: ALICE_UID,
      recipientId: BOB_UID,
      body: "Salam!",
      sentAt: ts,
    })
  );

  await assertSucceeds(
    bobDb.collection("conversations").doc(cid).collection("messages").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(carolDb.collection("conversations").doc(cid).get());
  await assertFails(carolDb.collection("conversations").doc(cid).collection("messages").doc("m1").get());
  await assertFails(carolDb.collection("conversations").doc(cid).collection("messages").get());
  await assertFails(
    carolDb.collection("conversations").doc(cid).collection("messages").where("memberUids", "array-contains", ALICE_UID).get()
  );
});

test("Notes validate multi-media carousel attachments", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowMinus(10000);
  const photo = {
    url: "https://firebasestorage.googleapis.com/v0/b/test/o/photo.jpg?alt=media",
    type: "IMAGE",
    storagePath: `media/${ALICE_UID}/note_media/1.jpg`,
    mimeType: "image/jpeg",
  };
  const video = {
    url: "https://firebasestorage.googleapis.com/v0/b/test/o/clip.mp4?alt=media",
    type: "VIDEO",
    storagePath: `media/${ALICE_UID}/note_media/2.mp4`,
    mimeType: "video/mp4",
  };

  // Valid photo + video carousel note
  await assertSucceeds(
    aliceDb.collection("notes").doc("note_media").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_notes",
      authorAvatarColor: "#1E3A5F",
      title: "Sunset walk",
      content: "Photos and a short video.",
      category: "Story",
      paperStyle: "cream",
      visibility: "PUBLIC",
      allowedUids: [ALICE_UID],
      mediaItems: [photo, video],
      likeCount: 0,
      commentCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Author can update mediaItems
  await assertSucceeds(
    aliceDb.collection("notes").doc("note_media").update({
      mediaItems: [photo],
      updatedAt: nowMinus(),
    })
  );

  // Reject more than 10 media items
  const eleven = Array.from({ length: 11 }, (_, i) => ({
    ...photo,
    storagePath: `media/${ALICE_UID}/note_too_many/${i}.jpg`,
  }));
  await assertFails(
    aliceDb.collection("notes").doc("note_too_many").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_notes",
      authorAvatarColor: "#1E3A5F",
      title: "Too many",
      content: "Should be blocked.",
      category: "Thought",
      paperStyle: "sky",
      visibility: "PUBLIC",
      allowedUids: [ALICE_UID],
      mediaItems: eleven,
      likeCount: 0,
      commentCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject invalid media type
  await assertFails(
    aliceDb.collection("notes").doc("note_bad_type").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_notes",
      authorAvatarColor: "#1E3A5F",
      title: "Bad media",
      content: "Invalid type.",
      category: "Thought",
      paperStyle: "clay",
      visibility: "PUBLIC",
      allowedUids: [ALICE_UID],
      mediaItems: [{ ...photo, type: "AUDIO" }],
      likeCount: 0,
      commentCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Follows allow one-way follow/unfollow and deny self-follow", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowMinus(5000);

  await assertSucceeds(
    aliceDb.collection("follows").doc(`${ALICE_UID}__${BOB_UID}`).set({
      followerUid: ALICE_UID,
      targetUid: BOB_UID,
      createdAt: ts,
    })
  );
  // Self follow denied
  await assertFails(
    aliceDb.collection("follows").doc(`${ALICE_UID}__${ALICE_UID}`).set({
      followerUid: ALICE_UID,
      targetUid: ALICE_UID,
      createdAt: ts,
    })
  );
  // Bob cannot delete Alice's follow edge
  await assertFails(bobDb.collection("follows").doc(`${ALICE_UID}__${BOB_UID}`).delete());
  await assertSucceeds(aliceDb.collection("follows").get());
  await assertSucceeds(aliceDb.collection("follows").doc(`${ALICE_UID}__${BOB_UID}`).delete());
});

test("Profile views stay private to profile owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const ts = nowMinus(3000);

  // Bob records visit to Alice's profile
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("profileViews").doc(BOB_UID).set({
      viewerUid: BOB_UID,
      viewerName: "Bob",
      viewerHandle: "bob_notes",
      viewerAvatarColor: "#D96240",
      viewedAt: ts,
    })
  );
  // Alice can read who viewed her profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profileViews").get()
  );
  // Carol and Bob cannot read Alice's profile views
  await assertFails(
    carolDb.collection("users").doc(ALICE_UID).collection("profileViews").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("profileViews").get()
  );
});

test("Stories with music allow aligned public read and author-only delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowMinus(5000);

  await assertSucceeds(
    aliceDb.collection("stories").doc("story_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorHandle: "alice_notes",
      authorAvatarColor: "#1E3A5F",
      mediaUrl: "https://firebasestorage.googleapis.com/v0/b/test/o/s1.jpg?alt=media",
      mediaType: "IMAGE",
      storagePath: `stories/${ALICE_UID}/story_1/photo.jpg`,
      mimeType: "image/jpeg",
      caption: "Evening chai!",
      songTitle: "Midnight Rain",
      songArtist: "LoFi Collective",
      songUrl: "https://firebasestorage.googleapis.com/v0/b/test/o/s1.mp3?alt=media",
      songStoragePath: `stories/${ALICE_UID}/story_1/audio.mp3`,
      visibility: "PUBLIC",
      createdAt: ts,
    })
  );
  await assertSucceeds(bobDb.collection("stories").where("visibility", "==", "PUBLIC").get());
  await assertFails(bobDb.collection("stories").get()); // unfiltered list denied
  await assertFails(bobDb.collection("stories").doc("story_1").delete());
  await assertSucceeds(aliceDb.collection("stories").doc("story_1").delete());
});

test("Communities allow create, join, memberCount update, and posts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowMinus(5000);

  await assertSucceeds(
    aliceDb.collection("communities").doc("comm_poetry").set({
      name: "Dhaka Poetry Club",
      description: "Share poems and evening thoughts.",
      category: "Poem",
      creatorId: ALICE_UID,
      creatorName: "Alice",
      coverColorHex: "#1E3A5F",
      visibility: "PUBLIC",
      memberCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("communities").doc("comm_poetry").collection("members").doc(ALICE_UID).set({
      userId: ALICE_UID,
      communityId: "comm_poetry",
      joinedAt: ts,
    })
  );
  await assertSucceeds(bobDb.collection("communities").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(
    bobDb.collection("communities").doc("comm_poetry").collection("members").doc(BOB_UID).set({
      userId: BOB_UID,
      communityId: "comm_poetry",
      joinedAt: nowMinus(),
    })
  );
  await assertSucceeds(
    bobDb.collection("communities").doc("comm_poetry").update({
      memberCount: 2,
      updatedAt: nowMinus(),
    })
  );
  await assertFails(
    bobDb.collection("communities").doc("comm_poetry").update({
      memberCount: 50,
      updatedAt: nowMinus(),
    })
  );
  await assertSucceeds(
    bobDb.collection("communities").doc("comm_poetry").collection("posts").doc("p1").set({
      communityId: "comm_poetry",
      authorId: BOB_UID,
      authorName: "Bob",
      authorHandle: "bob_notes",
      authorAvatarColor: "#D96240",
      title: "First poem",
      content: "Monsoon skies over old Dhaka.",
      createdAt: nowMinus(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("communities").doc("comm_poetry").collection("posts").get()
  );
});

test("Notifications enforce recipient privacy, actor integrity, and mark-read", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();
  const ts = nowMinus(2000);

  // Bob sends a FOLLOW notification to Alice
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_follow").set({
      type: "FOLLOW",
      actorUid: BOB_UID,
      actorName: "Bob",
      actorHandle: "bob_notes",
      actorAvatarColor: "#D96240",
      actorAvatarUrl: "",
      targetNoteId: "",
      targetNoteTitle: "",
      isReel: false,
      message: "started following you",
      read: false,
      createdAt: ts,
    })
  );

  // Bob sends a DOWNLOAD notification to Alice
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_dl").set({
      type: "DOWNLOAD",
      actorUid: BOB_UID,
      actorName: "Bob",
      actorHandle: "bob_notes",
      actorAvatarColor: "#D96240",
      targetNoteId: "note_1",
      targetNoteTitle: "Padma Sunset",
      isReel: true,
      message: "downloaded your reel",
      read: false,
      createdAt: ts,
    })
  );

  // Spoofed actorUid rejected
  await assertFails(
    carolDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_spoof").set({
      type: "LIKE",
      actorUid: BOB_UID,
      actorName: "Bob",
      actorHandle: "bob_notes",
      actorAvatarColor: "#D96240",
      message: "liked your post",
      read: false,
      createdAt: ts,
    })
  );

  // Self-notification rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_self").set({
      type: "LIKE",
      actorUid: ALICE_UID,
      actorName: "Alice",
      actorHandle: "alice_notes",
      actorAvatarColor: "#1E3A5F",
      message: "liked your post",
      read: false,
      createdAt: ts,
    })
  );

  // Pre-marked read:true on create rejected
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_read").set({
      type: "SHARE",
      actorUid: BOB_UID,
      actorName: "Bob",
      actorHandle: "bob_notes",
      actorAvatarColor: "#D96240",
      message: "shared your post",
      read: true,
      createdAt: ts,
    })
  );

  // Only Alice can read/list her notifications
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertFails(carolDb.collection("users").doc(ALICE_UID).collection("notifications").get());

  // Alice can mark as read, Bob cannot
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_follow").update({ read: true })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_follow").update({ read: true })
  );
  // Alice cannot alter notification message
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_follow").update({
      read: true,
      message: "tampered",
    })
  );

  // Alice can delete her notification
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_dl").delete()
  );
});


