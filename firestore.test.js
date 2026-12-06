const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_1";
const BOB_UID = "bob_listener_2";
const ADMIN_UID = "admin_mod_9";
const VALID_SHA256 = "a".repeat(64);

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validCreatorPayload(uid, username = "nexa_alice", role = "CREATOR") {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    username,
    displayName: "Alice Sound",
    bio: "Original electronic producer",
    role,
    verified: false,
    payoutEligible: false,
    restricted: false,
    appealStatus: "NONE",
    followerCount: 0,
    strikesCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTrackPayload(uid, status = "PUBLISHED") {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    creatorUsername: "nexa_alice",
    title: "Midnight Pulse",
    primaryArtist: "Alice Sound",
    genre: "Electronic",
    language: "English",
    status,
    rightsDeclared: true,
    audioSourceUri: "https://firebasestorage.googleapis.com/v0/b/gen-lang-client-0463414302.firebasestorage.app/o/tracks%2Falice%2Ftrack_1.mp3?alt=media",
    storagePath: "tracks/alice_creator_1/track_1.mp3",
    coverArtUri: "https://firebasestorage.googleapis.com/v0/b/gen-lang-client-0463414302.firebasestorage.app/o/covers%2Falice%2Fcover_1.jpg?alt=media",
    coverStoragePath: "covers/alice_creator_1/cover_1.jpg",
    audioFormat: "MP3",
    audioFileSizeBytes: 1024000,
    durationMs: 185000,
    sha256Hash: VALID_SHA256,
    aiGenerated: false,
    rawPlays: 0,
    validatedPlays: 0,
    totalListenMinutes: 0,
    uniqueListenerCount: 0,
    likeCount: 0,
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

test("Guest Mode (unauthenticated): can read PUBLISHED tracks & channels, blocked from drafts, writes, and audit logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(
    aliceDb.collection("creators").doc(ALICE_UID).set(validCreatorPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("tracks").doc("pub_guest_1").set(validTrackPayload(ALICE_UID, "PUBLISHED"))
  );
  await assertSucceeds(
    aliceDb.collection("tracks").doc("draft_private_1").set(validTrackPayload(ALICE_UID, "DRAFT"))
  );

  // Guests can browse published tracks, view public channel profile, and record bounded validated play
  await assertSucceeds(unauthDb.collection("tracks").where("status", "==", "PUBLISHED").get());
  await assertSucceeds(unauthDb.collection("creators").doc(ALICE_UID).get());
  await assertSucceeds(
    unauthDb.collection("tracks").doc("pub_guest_1").update({
      rawPlays: 1,
      validatedPlays: 1,
      totalListenMinutes: 1.5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Guests CANNOT read private drafts, like tracks, list creators directory, create docs, or read audit logs
  await assertFails(unauthDb.collection("tracks").doc("draft_private_1").get());
  await assertFails(
    unauthDb.collection("tracks").doc("pub_guest_1").update({
      likeCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(unauthDb.collection("creators").get());
  await assertFails(unauthDb.collection("creators").doc(ALICE_UID).set(validCreatorPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("tracks").doc("track_1").set(validTrackPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("moderation_actions").get());
  await assertFails(unauthDb.collection("rights_audit_logs").get());
});

test("Creator profile: self-ADMIN, self-monetization, and self-appeal-uphold rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Reject self-verification on create
  await assertFails(
    aliceDb.collection("creators").doc(ALICE_UID).set({
      ...validCreatorPayload(ALICE_UID),
      verified: true,
    })
  );

  // Reject self-ADMIN registration
  await assertFails(
    aliceDb.collection("creators").doc(ALICE_UID).set({
      ...validCreatorPayload(ALICE_UID, "nexa_alice", "ADMIN"),
    })
  );

  // Reject self-payoutEligible on create
  await assertFails(
    aliceDb.collection("creators").doc(ALICE_UID).set({
      ...validCreatorPayload(ALICE_UID),
      payoutEligible: true,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("creators").doc(ALICE_UID).set({
      ...validCreatorPayload(ALICE_UID),
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Valid create
  await assertSucceeds(
    aliceDb.collection("creators").doc(ALICE_UID).set(validCreatorPayload(ALICE_UID))
  );

  // Owner partial update succeeds (profile + LISTENER/CREATOR switch + PENDING appeal)
  await assertSucceeds(
    aliceDb.collection("creators").doc(ALICE_UID).update({
      displayName: "Alice Synth",
      bio: "Updated bio",
      appealStatus: "PENDING",
      appealReason: "Original stems uploaded for verification.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner cannot self-escalate to ADMIN, self-verify, self-monetize, or self-UPHELD appeal
  await assertFails(
    aliceDb.collection("creators").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("creators").doc(ALICE_UID).update({
      payoutEligible: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("creators").doc(ALICE_UID).update({
      appealStatus: "UPHELD",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob can read Alice's public profile and increment followerCount by 1
  await assertSucceeds(bobDb.collection("creators").doc(ALICE_UID).get());
  await assertSucceeds(
    bobDb.collection("creators").doc(ALICE_UID).update({
      followerCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot jump followerCount by +50 or overwrite displayName
  await assertFails(
    bobDb.collection("creators").doc(ALICE_UID).update({
      followerCount: 50,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("creators").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Role & 3-Strike Upload Guards: Listener blocked from uploading, Creator allowed, 3-strike restricted Creator blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "vinodkumarmalviya834@gmail.com",
    email_verified: true,
  }).firestore();

  // Register Bob as LISTENER and Alice as CREATOR
  await assertSucceeds(
    bobDb.collection("creators").doc(BOB_UID).set(validCreatorPayload(BOB_UID, "bob_listens", "LISTENER"))
  );
  await assertSucceeds(
    aliceDb.collection("creators").doc(ALICE_UID).set(validCreatorPayload(ALICE_UID, "nexa_alice", "CREATOR"))
  );

  // Listener Bob is strictly blocked from uploading tracks
  await assertFails(
    bobDb.collection("tracks").doc("bob_illegal_upload").set(validTrackPayload(BOB_UID, "PUBLISHED"))
  );

  // Creator Alice is allowed to upload tracks
  await assertSucceeds(
    aliceDb.collection("tracks").doc("alice_track_1").set(validTrackPayload(ALICE_UID, "PUBLISHED"))
  );

  // Admin issues 3rd strike & restricts Alice
  await assertSucceeds(
    verifiedAdminDb.collection("creators").doc(ALICE_UID).update({
      strikesCount: 3,
      restricted: true,
      payoutEligible: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Restricted Creator Alice is now blocked from uploading new tracks
  await assertFails(
    aliceDb.collection("tracks").doc("alice_blocked_track").set(validTrackPayload(ALICE_UID, "PUBLISHED"))
  );

  // Admin upholds appeal -> reduces strikes to 2 and lifts restriction
  await assertSucceeds(
    verifiedAdminDb.collection("creators").doc(ALICE_UID).update({
      strikesCount: 2,
      restricted: false,
      appealStatus: "UPHELD",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice can upload again after restriction lifted
  await assertSucceeds(
    aliceDb.collection("tracks").doc("alice_track_2").set(validTrackPayload(ALICE_UID, "PUBLISHED"))
  );
});

test("Tracks: create, edit, queries, listener counter update, and DocumentId/shadow-field blocks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Reject publishing without rightsDeclared == true
  await assertFails(
    aliceDb.collection("tracks").doc("bad_rights").set({
      ...validTrackPayload(ALICE_UID, "PUBLISHED"),
      rightsDeclared: false,
    })
  );

  // Reject @DocumentId `id` field in payload
  await assertFails(
    aliceDb.collection("tracks").doc("bad_id_field").set({
      ...validTrackPayload(ALICE_UID, "PUBLISHED"),
      id: "bad_id_field",
    })
  );

  // Valid published & draft track creates
  await assertSucceeds(
    aliceDb.collection("tracks").doc("track_pub_1").set(validTrackPayload(ALICE_UID, "PUBLISHED"))
  );
  await assertSucceeds(
    aliceDb.collection("tracks").doc("track_draft_1").set(validTrackPayload(ALICE_UID, "DRAFT"))
  );

  // Filtered Kotlin queries succeed
  await assertSucceeds(bobDb.collection("tracks").where("status", "==", "PUBLISHED").get());
  await assertSucceeds(aliceDb.collection("tracks").where("userId", "==", ALICE_UID).get());

  // Unfiltered query by non-admin fails
  await assertFails(bobDb.collection("tracks").get());

  // Bob cannot read Alice's DRAFT track
  await assertFails(bobDb.collection("tracks").doc("track_draft_1").get());

  // Owner metadata partial update succeeds; immutable createdAt mutation fails
  await assertSucceeds(
    aliceDb.collection("tracks").doc("track_pub_1").update({
      title: "Midnight Pulse (Remastered)",
      lyricsTranscript: "Verse 1: Neon waves...",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("tracks").doc("track_pub_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Listener play/like counter increment by 1 succeeds; inflation by +100 fails
  await assertSucceeds(
    bobDb.collection("tracks").doc("track_pub_1").update({
      rawPlays: 1,
      validatedPlays: 1,
      totalListenMinutes: 3.1,
      uniqueListenerCount: 1,
      likeCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("tracks").doc("track_pub_1").update({
      rawPlays: 100,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User subcollections (playlists, liked_tracks, recent_plays, following): strict owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").set({
      userId: ALICE_UID,
      name: "Late Night Synth",
      trackIds: ["track_pub_1"],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("playlists").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("liked_tracks").doc("track_pub_1").set({
      userId: ALICE_UID,
      trackId: "track_pub_1",
      createdAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("liked_tracks").doc("track_pub_1").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("recent_plays").doc("track_pub_1").set({
      userId: ALICE_UID,
      trackId: "track_pub_1",
      playCount: 1,
      validatedCount: 1,
      totalMinutes: 2.5,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("recent_plays").get()
  );
});

test("Tamper-resistant Audit Logs & Admin Moderation: non-admin blocked, admin writes immutable logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: "vinodkumarmalviya834@gmail.com",
    email_verified: false,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "vinodkumarmalviya834@gmail.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("tracks").doc("track_rep_1").set(validTrackPayload(ALICE_UID, "PUBLISHED"))
  );

  const ts = new Date(Date.now() - 2000);

  // Rights audit log: creator writes immutable SHA-256 record; cannot update or delete; Bob cannot read
  await assertSucceeds(
    aliceDb.collection("rights_audit_logs").doc("rights_1").set({
      creatorId: ALICE_UID,
      trackId: "track_rep_1",
      sha256Hash: VALID_SHA256,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("rights_audit_logs").where("creatorId", "==", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("rights_audit_logs").doc("rights_1").get());
  await assertFails(
    aliceDb.collection("rights_audit_logs").doc("rights_1").update({ sha256Hash: "b".repeat(64) })
  );
  await assertFails(aliceDb.collection("rights_audit_logs").doc("rights_1").delete());

  // Bob reports track_rep_1 (exists check passes)
  await assertSucceeds(
    bobDb.collection("copyright_reports").doc("rep_1").set({
      reporterId: BOB_UID,
      trackId: "track_rep_1",
      trackTitle: "Midnight Pulse",
      trackOwnerId: ALICE_UID,
      reason: "COPYRIGHT_INFRINGEMENT",
      details: "Contains uncleared sample from my original work.",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Spoofed admin & regular users cannot access moderation_actions or moderate tracks
  await assertFails(spoofedAdminDb.collection("copyright_reports").get());
  await assertFails(bobDb.collection("moderation_actions").get());
  await assertFails(
    bobDb.collection("moderation_actions").doc("act_illegal").set({
      adminId: BOB_UID,
      targetId: "track_rep_1",
      actionType: "REMOVE",
      reasonCode: "COPYRIGHT_INFRINGEMENT",
      notes: "Unauthorized moderation attempt",
      createdAt: ts,
    })
  );
  await assertFails(
    spoofedAdminDb.collection("tracks").doc("track_rep_1").update({
      status: "REMOVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified admin moderates track, resolves report, and writes immutable moderation_actions audit log
  await assertSucceeds(verifiedAdminDb.collection("copyright_reports").get());
  await assertSucceeds(
    verifiedAdminDb.collection("tracks").doc("track_rep_1").update({
      status: "REMOVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("copyright_reports").doc("rep_1").update({
      status: "RESOLVED",
      adminNotes: "Track removed after verification.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("moderation_actions").doc("act_1").set({
      adminId: ADMIN_UID,
      targetId: "track_rep_1",
      actionType: "REMOVE",
      reasonCode: "COPYRIGHT_INFRINGEMENT",
      notes: "Verified takedown and strike log.",
      createdAt: ts,
    })
  );
  await assertSucceeds(verifiedAdminDb.collection("moderation_actions").get());

  // Audit log immutability: even Admin cannot tamper with or delete moderation_actions
  await assertFails(
    verifiedAdminDb.collection("moderation_actions").doc("act_1").update({ notes: "Altered" })
  );
  await assertFails(verifiedAdminDb.collection("moderation_actions").doc("act_1").delete());

  // Terminal state lock: owner cannot re-publish a REMOVED track, and resolved report cannot be re-edited
  await assertFails(
    aliceDb.collection("tracks").doc("track_rep_1").update({
      status: "PUBLISHED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    verifiedAdminDb.collection("copyright_reports").doc("rep_1").update({
      status: "DISMISSED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("In-App Notifications & Firestore role='admin' promotion: strict creator isolation and admin-only dispatch", async () => {
  const CONSOLE_ADMIN_UID = "console_promoted_admin_1";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const consoleAdminDb = testEnv.authenticatedContext(CONSOLE_ADMIN_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  // Simulate promoting a user to role: 'admin' in Firebase Firestore Console (bypassing client rules)
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("creators").doc(CONSOLE_ADMIN_UID).set({
      ...validCreatorPayload(CONSOLE_ADMIN_UID, "platform_owner", "admin"),
    });
  });

  // Creator Alice cannot self-forge a notification; Bob cannot send a notification to Alice
  const validNotification = {
    userId: ALICE_UID,
    type: "TRACK_APPROVED",
    title: "Track Approved",
    message: "\"Midnight Pulse\" is now published and streaming on NEXA MUSIC.",
    targetId: "track_1",
    read: false,
    createdAt: ts,
  };

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_self").set(validNotification)
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_bob").set(validNotification)
  );

  // Console-promoted role='admin' user succeeds in dispatching approval & strike notifications
  await assertSucceeds(
    consoleAdminDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_approved").set(validNotification)
  );
  await assertSucceeds(
    consoleAdminDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_strike").set({
      userId: ALICE_UID,
      type: "STRIKE_ISSUED",
      title: "Copyright Strike Issued (1/3)",
      message: "A verified copyright claim resulted in a policy strike.",
      targetId: "rep_99",
      read: false,
      createdAt: ts,
    })
  );

  // Alice can read her own notifications and mark them as read
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_approved").update({
      read: true,
    })
  );

  // Alice cannot tamper with title/message of a notification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_strike").update({
      title: "Fake Title",
      read: true,
    })
  );

  // Bob cannot read, update, or delete Alice's notifications
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_approved").update({
      read: true,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_approved").delete()
  );

  // Alice can dismiss/delete her own notification
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_approved").delete()
  );
});

test("YouTube-Style Channel Customization & Dual Audio/MP4 Video Rules with Song Credits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  // Create initial creator profile
  await assertSucceeds(
    aliceDb.collection("creators").doc(ALICE_UID).set(validCreatorPayload(ALICE_UID))
  );

  // Owner customizes Channel Branding (name, avatar, banner, social links, channelCreated: true)
  await assertSucceeds(
    aliceDb.collection("creators").doc(ALICE_UID).update({
      channelName: "Alice Official Music",
      username: "alice_official",
      bio: "Original Hindi & Electronic music videos and acoustic sessions.",
      avatarUrl: "https://firebasestorage.googleapis.com/v0/b/gen-lang-client-0463414302.firebasestorage.app/o/channels%2Falice%2Favatar.jpg?alt=media",
      avatarStoragePath: "channels/alice_creator_1/avatar.jpg",
      bannerUrl: "https://firebasestorage.googleapis.com/v0/b/gen-lang-client-0463414302.firebasestorage.app/o/channels%2Falice%2Fbanner.jpg?alt=media",
      bannerStoragePath: "channels/alice_creator_1/banner.jpg",
      socialLinks: "https://instagram.com/aliceofficial",
      channelCreated: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot hijack Alice's channel branding
  await assertFails(
    bobDb.collection("creators").doc(ALICE_UID).update({
      channelName: "Hijacked Channel",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Creator uploads a 95 MB HD MP4 Music Video with Lyricist, Composer & Explicit flag (allowed up to 100 MB)
  await assertSucceeds(
    aliceDb.collection("tracks").doc("video_hd_1").set({
      ...validTrackPayload(ALICE_UID, "PUBLISHED"),
      mediaType: "VIDEO",
      audioFormat: "MP4",
      qualityTag: "1080p HD MP4",
      explicit: true,
      audioFileSizeBytes: 95 * 1024 * 1024,
      storagePath: "videos/alice_creator_1/video_hd_1.mp4",
      channelAvatarUrl: "https://firebasestorage.googleapis.com/v0/b/gen-lang-client-0463414302.firebasestorage.app/o/channels%2Falice%2Favatar.jpg?alt=media",
      lyricist: "Irshad Kamil",
      composer: "Alice Sound & Studio Collective",
    })
  );

  // Oversized 105 MB MP4 Music Video is strictly rejected (> 100 MB video cap)
  await assertFails(
    aliceDb.collection("tracks").doc("video_too_big").set({
      ...validTrackPayload(ALICE_UID, "PUBLISHED"),
      mediaType: "VIDEO",
      audioFormat: "MP4",
      audioFileSizeBytes: 105 * 1024 * 1024,
    })
  );

  // Oversized 30 MB MP3 Audio Track is still strictly rejected (> 25 MB audio cap)
  await assertFails(
    aliceDb.collection("tracks").doc("audio_too_big").set({
      ...validTrackPayload(ALICE_UID, "PUBLISHED"),
      mediaType: "AUDIO",
      audioFormat: "MP3",
      audioFileSizeBytes: 30 * 1024 * 1024,
    })
  );

  // Listener Bob can read the published MP4 Music Video
  await assertSucceeds(bobDb.collection("tracks").doc("video_hd_1").get());
});

test("Track Comments & Anonymous Auth Provider Block: guests read, signed-in users post, creator hearts/deletes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const anonDb = testEnv.authenticatedContext("anon_guest_uid", {
    firebase: { sign_in_provider: "anonymous" },
  }).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("tracks").doc("track_cmt_1").set(validTrackPayload(ALICE_UID, "PUBLISHED"))
  );

  const validComment = {
    trackId: "track_cmt_1",
    userId: BOB_UID,
    authorName: "Bob Listener",
    authorAvatarUrl: "",
    text: "Incredible bassline and crisp mastering!",
    creatorHearted: false,
    createdAt: ts,
  };

  // Guests & anonymous auth providers CANNOT post comments or subscribe
  await assertFails(
    unauthDb.collection("tracks").doc("track_cmt_1").collection("comments").doc("c_guest").set(validComment)
  );
  await assertFails(
    anonDb.collection("tracks").doc("track_cmt_1").collection("comments").doc("c_anon").set({
      ...validComment,
      userId: "anon_guest_uid",
    })
  );
  await assertFails(
    anonDb.collection("users").doc("anon_guest_uid").collection("following").doc(ALICE_UID).set({
      userId: "anon_guest_uid",
      creatorId: ALICE_UID,
      createdAt: ts,
    })
  );

  // Signed-in listener Bob posts a comment (cannot self-heart on create)
  await assertFails(
    bobDb.collection("tracks").doc("track_cmt_1").collection("comments").doc("c_self_heart").set({
      ...validComment,
      creatorHearted: true,
    })
  );
  await assertSucceeds(
    bobDb.collection("tracks").doc("track_cmt_1").collection("comments").doc("c_1").set(validComment)
  );

  // Guests can read public track comments
  await assertSucceeds(
    unauthDb.collection("tracks").doc("track_cmt_1").collection("comments").get()
  );

  // Bob cannot heart his own comment; Track Creator Alice CAN heart Bob's comment
  await assertFails(
    bobDb.collection("tracks").doc("track_cmt_1").collection("comments").doc("c_1").update({
      creatorHearted: true,
    })
  );
  await assertSucceeds(
    aliceDb.collection("tracks").doc("track_cmt_1").collection("comments").doc("c_1").update({
      creatorHearted: true,
    })
  );

  // Track Creator Alice can delete inappropriate comments on her track
  await assertSucceeds(
    aliceDb.collection("tracks").doc("track_cmt_1").collection("comments").doc("c_1").delete()
  );
});

test("Deterministic Anti-Spam Likes (likes/{uid}_{songId}) & 5-Star Ratings (ratings/{uid}_{songId}) with Self-Rating Block", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const anonDb = testEnv.authenticatedContext("anon_guest_uid", {
    firebase: { sign_in_provider: "anonymous" },
  }).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("tracks").doc("track_rate_1").set({
      ...validTrackPayload(ALICE_UID, "PUBLISHED"),
      averageRating: 0,
      ratingCount: 0,
      ratingSum: 0,
    })
  );

  const bobLikeId = `${BOB_UID}_track_rate_1`;
  const bobRatingId = `${BOB_UID}_track_rate_1`;
  const aliceRatingId = `${ALICE_UID}_track_rate_1`;

  // --- DETERMINISTIC ONE-PER-USER LIKES ---
  // Bob can pre-read his own non-existent deterministic like doc (for tx.get), but cannot probe Alice's
  await assertSucceeds(bobDb.collection("likes").doc(bobLikeId).get());
  await assertFails(bobDb.collection("likes").doc(`${ALICE_UID}_track_rate_1`).get());

  // Unauthenticated & anonymous users CANNOT create likes
  await assertFails(
    unauthDb.collection("likes").doc(bobLikeId).set({
      userId: BOB_UID,
      trackId: "track_rate_1",
      createdAt: ts,
    })
  );
  await assertFails(
    anonDb.collection("likes").doc("anon_guest_uid_track_rate_1").set({
      userId: "anon_guest_uid",
      trackId: "track_rate_1",
      createdAt: ts,
    })
  );

  // Random non-deterministic like doc ID is strictly rejected (prevents duplicate like spamming)
  await assertFails(
    bobDb.collection("likes").doc("random_spam_like_id").set({
      userId: BOB_UID,
      trackId: "track_rate_1",
      createdAt: ts,
    })
  );

  // Valid deterministic like create + list + delete succeeds; update is forbidden
  await assertSucceeds(
    bobDb.collection("likes").doc(bobLikeId).set({
      userId: BOB_UID,
      trackId: "track_rate_1",
      createdAt: ts,
    })
  );
  await assertSucceeds(bobDb.collection("likes").where("userId", "==", BOB_UID).get());
  await assertFails(
    bobDb.collection("likes").doc(bobLikeId).update({
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("likes").doc(bobLikeId).delete());
  await assertSucceeds(bobDb.collection("likes").doc(bobLikeId).delete());

  // --- DETERMINISTIC 5-STAR RATINGS & CREATOR SELF-RATING BLOCK ---
  // Bob can pre-read his own non-existent deterministic rating doc (for tx.get)
  await assertSucceeds(bobDb.collection("ratings").doc(bobRatingId).get());

  // Guests & anonymous users CANNOT submit ratings
  await assertFails(
    unauthDb.collection("ratings").doc(bobRatingId).set({
      userId: BOB_UID,
      trackId: "track_rate_1",
      stars: 5,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    anonDb.collection("ratings").doc("anon_guest_uid_track_rate_1").set({
      userId: "anon_guest_uid",
      trackId: "track_rate_1",
      stars: 5,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Creator Alice is STRICTLY BLOCKED from rating her own track (both in ratings and tracks collections)
  await assertFails(
    aliceDb.collection("ratings").doc(aliceRatingId).set({
      userId: ALICE_UID,
      trackId: "track_rate_1",
      stars: 5,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("tracks").doc("track_rate_1").update({
      averageRating: 5.0,
      ratingCount: 1,
      ratingSum: 5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid star bounds (0 or 6) & non-deterministic rating doc ID are rejected
  await assertFails(
    bobDb.collection("ratings").doc(bobRatingId).set({
      userId: BOB_UID,
      trackId: "track_rate_1",
      stars: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("ratings").doc(bobRatingId).set({
      userId: BOB_UID,
      trackId: "track_rate_1",
      stars: 6,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("ratings").doc("random_rating_spam").set({
      userId: BOB_UID,
      trackId: "track_rate_1",
      stars: 5,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Listener Bob submits initial 4-star rating + updates track aggregates
  await assertSucceeds(
    bobDb.collection("ratings").doc(bobRatingId).set({
      userId: BOB_UID,
      trackId: "track_rate_1",
      stars: 4,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("tracks").doc("track_rate_1").update({
      averageRating: 4.0,
      ratingCount: 1,
      ratingSum: 4,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Listener Bob edits rating from 4 -> 5 stars WITHOUT double-counting ratingCount
  await assertSucceeds(
    bobDb.collection("ratings").doc(bobRatingId).update({
      stars: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb.collection("tracks").doc("track_rate_1").update({
      averageRating: 5.0,
      ratingCount: 1,
      ratingSum: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bounded aggregate tamper attempt (+10 ratingCount) is strictly rejected
  await assertFails(
    bobDb.collection("tracks").doc("track_rate_1").update({
      averageRating: 5.0,
      ratingCount: 11,
      ratingSum: 55,
      updatedAt: new Date(Date.now() - 250),
    })
  );
});




