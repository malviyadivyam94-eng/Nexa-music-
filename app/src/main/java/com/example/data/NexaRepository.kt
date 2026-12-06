package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AppealStatus
import com.example.model.AudioFormat
import com.example.model.CopyrightReport
import com.example.model.CreatorFollow
import com.example.model.CreatorProfile
import com.example.model.LikedTrack
import com.example.model.MediaType
import com.example.model.ModerationAuditLog
import com.example.model.MusicTrack
import com.example.model.NexaNotification
import com.example.model.NotificationType
import com.example.model.RecentPlay
import com.example.model.ReportReason
import com.example.model.ReportStatus
import com.example.model.RightsAuditLog
import com.example.model.TrackComment
import com.example.model.TrackRating
import com.example.model.TrackStatus
import com.example.model.UserPlaylist
import com.example.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val ADMIN_BOOTSTRAP_EMAIL = "vinodkumarmalviya834@gmail.com"

class NexaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val storageService: NexaFirebaseStorageService = NexaFirebaseStorageService(),
    private val antiFraud: NexaAntiFraudService = NexaAntiFraudService()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun cancelActiveStorageUpload() {
        storageService.cancelActiveUpload()
    }

    suspend fun resolveAudioStreamSource(track: MusicTrack): Result<ResolvedStreamSource> =
        storageService.resolveAudioStreamSource(track)

    fun checkUploadPreflight(
        fileHash: String,
        fileSizeBytes: Long,
        existingTracks: List<MusicTrack>,
        creatorTracks: List<MusicTrack>,
        isVideo: Boolean = false
    ): UploadPreflightResult {
        val knownHashes = existingTracks.map { it.sha256Hash.lowercase() }.toSet()
        val usedBytes = creatorTracks.sumOf { it.audioFileSizeBytes.coerceAtLeast(0L) }
        return antiFraud.checkUploadPreflight(
            fileHash = fileHash,
            fileSizeBytes = fileSizeBytes,
            existingHashes = knownHashes,
            currentUsedBytes = usedBytes,
            isVideo = isVideo
        )
    }

    suspend fun uploadTrackWithStorage(
        creatorUsername: String,
        channelAvatarUrl: String = "",
        title: String,
        primaryArtist: String,
        featuringArtists: String,
        lyricist: String = "",
        composer: String = "",
        description: String,
        genre: String,
        language: String,
        mediaType: MediaType = MediaType.AUDIO,
        qualityTag: String = "MP3 320kbps",
        explicit: Boolean = false,
        publishImmediately: Boolean,
        rightsDeclared: Boolean,
        localAudioUri: String,
        localCoverUri: String?,
        coverMimeType: String?,
        audioFormat: AudioFormat,
        audioFileSizeBytes: Long,
        durationMs: Long,
        sha256Hash: String,
        lyricsTranscript: String?,
        aiGenerated: Boolean,
        existingTracks: List<MusicTrack>,
        creatorTracks: List<MusicTrack>,
        onProgress: (Float) -> Unit
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val isVideo = mediaType == MediaType.VIDEO || audioFormat == AudioFormat.MP4
        // Zero-Trust Preflight: duplicate SHA-256 hash + 25/100 MB limit + 500 MB creator quota
        val preflight = checkUploadPreflight(
            fileHash = sha256Hash,
            fileSizeBytes = audioFileSizeBytes,
            existingTracks = existingTracks,
            creatorTracks = creatorTracks,
            isVideo = isVideo
        )
        if (!preflight.allowed) {
            return Result.failure(
                IllegalStateException(preflight.reason ?: "Upload rejected by preflight quota/duplicate check.")
            )
        }

        onProgress(0.10f)
        var coverOutcome: StorageUploadOutcome? = null
        if (!localCoverUri.isNullOrBlank()) {
            coverOutcome = storageService.uploadCoverFile(
                userId = uid,
                localFileUri = localCoverUri,
                mimeType = coverMimeType ?: "image/jpeg",
                onProgress = { pct -> onProgress(0.10f + pct * 0.20f) }
            )
        }

        val audioOutcome = storageService.uploadAudioFile(
            userId = uid,
            localFileUri = localAudioUri,
            audioFormat = audioFormat,
            onProgress = { pct -> onProgress(0.30f + pct * 0.55f) }
        )

        onProgress(0.90f)
        val created = createTrack(
            creatorUsername = creatorUsername,
            channelAvatarUrl = channelAvatarUrl,
            title = title,
            primaryArtist = primaryArtist,
            featuringArtists = featuringArtists,
            lyricist = lyricist,
            composer = composer,
            description = description,
            genre = genre,
            language = language,
            mediaType = mediaType,
            qualityTag = qualityTag,
            explicit = explicit,
            publishImmediately = publishImmediately,
            rightsDeclared = rightsDeclared,
            audioSourceUri = audioOutcome.mediaUrl,
            storagePath = audioOutcome.storagePath,
            coverArtUri = coverOutcome?.mediaUrl ?: localCoverUri,
            coverStoragePath = coverOutcome?.storagePath.orEmpty(),
            audioFormat = audioFormat,
            audioFileSizeBytes = audioFileSizeBytes,
            durationMs = durationMs,
            sha256Hash = sha256Hash,
            lyricsTranscript = lyricsTranscript,
            aiGenerated = aiGenerated
        )
        if (created.isFailure && (audioOutcome.uploadedToCloud || coverOutcome?.uploadedToCloud == true)) {
            storageService.deleteTrackMedia(
                audioSourceUri = audioOutcome.mediaUrl,
                audioStoragePath = audioOutcome.storagePath,
                coverArtUri = coverOutcome?.mediaUrl.orEmpty(),
                coverStoragePath = coverOutcome?.storagePath.orEmpty()
            )
        }
        if (created.isSuccess) onProgress(1f)
        return created
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    suspend fun checkIsAdmin(userId: String): Boolean {
        val currentUser = auth.currentUser
        if (currentUser?.email == ADMIN_BOOTSTRAP_EMAIL && currentUser.isEmailVerified) {
            return true
        }
        val inAdminsCollection = try {
            db.collection("admins").document(userId).get().await().exists()
        } catch (_: Exception) {
            false
        }
        if (inAdminsCollection) return true

        return try {
            val role = db.collection("creators").document(userId).get().await().getString("role")
            role.equals("ADMIN", ignoreCase = true)
        } catch (_: Exception) {
            false
        }
    }

    // --- CREATOR PROFILES ---

    suspend fun ensureCreatorProfile(userId: String, displayName: String, photoUrl: String?): Result<CreatorProfile> {
        val path = "creators/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val docRef = db.collection("creators").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(CreatorProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) return Result.success(existing)
            }
            val cleanBase = displayName.lowercase().replace(Regex("[^a-z0-9_]"), "").take(16).ifBlank { "creator" }
            val username = "${cleanBase}_${uid.take(6).lowercase().replace(Regex("[^a-z0-9]"), "x")}"
                .padEnd(4, '0')
                .take(30)
            val safeName = displayName.trim().take(60).ifBlank { "Nexa Creator" }

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "username" to username,
                "handleLowercase" to username.lowercase(),
                "displayName" to safeName,
                "bio" to "Original artist on Nexa Music.",
                "avatarUrl" to photoUrl?.take(1000)?.takeIf { it.isNotBlank() },
                "role" to UserRole.CREATOR.wire,
                "verified" to false,
                "payoutEligible" to false,
                "restricted" to false,
                "appealStatus" to AppealStatus.NONE.wire,
                "followerCount" to 0L,
                "strikesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            val created = docRef.get().await()
                .toObject(CreatorProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: CreatorProfile(id = uid, userId = uid, username = username, handleLowercase = username.lowercase(), displayName = safeName)
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Publicly readable creator channel profile (supports both Guest Mode and signed-in listeners).
     */
    fun observeCreatorProfile(creatorId: String): Flow<CreatorProfile?> = flow {
        val path = "creators/$creatorId"
        emitAll(
            db.collection("creators").document(creatorId)
                .snapshots()
                .map { it.toObject(CreatorProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    suspend fun getCreatorProfile(creatorId: String): Result<CreatorProfile?> {
        val path = "creators/$creatorId"
        return try {
            val snap = db.collection("creators").document(creatorId).get().await()
            Result.success(snap.toObject(CreatorProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    /**
     * Real-time Firestore `handleLowercase` uniqueness verification so two creators
     * can never claim the same @handle.
     */
    suspend fun isHandleAvailable(rawHandle: String, excludeUid: String): Result<Boolean> {
        val clean = rawHandle.trim().removePrefix("@").replace(Regex("[^a-zA-Z0-9_\\-]"), "")
        if (clean.length !in 3..30) {
            return Result.failure(IllegalArgumentException("Handle must be 3–30 letters, numbers, _ or -."))
        }
        val lower = clean.lowercase()
        return try {
            requireUserId()
            val snap = db.collection("creators")
                .whereEqualTo("handleLowercase", lower)
                .limit(5)
                .get()
                .await()
            val takenByOther = snap.documents.any { it.id != excludeUid }
            Result.success(!takenByOther)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "creators")
            Result.failure(e)
        }
    }

    suspend fun updateCreatorProfile(
        username: String,
        displayName: String,
        bio: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "creators/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            val cleanUsername = username.trim().removePrefix("@").replace(Regex("[^a-zA-Z0-9_\\-]"), "")
            require(cleanUsername.length in 3..30) { "Handle must be 3 to 30 letters, numbers, _ or -." }
            val cleanDisplay = displayName.trim()
            require(cleanDisplay.length in 1..60) { "Channel name must be 1 to 60 characters." }
            val cleanBio = bio.trim().take(300)

            db.collection("creators").document(activeUid).update(
                mapOf(
                    "username" to cleanUsername,
                    "handleLowercase" to cleanUsername.lowercase(),
                    "displayName" to cleanDisplay,
                    "channelName" to cleanDisplay,
                    "bio" to cleanBio,
                    "channelCreated" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * YouTube-style Channel Creation & Customization:
     * Validates real-time `@handle` (`handleLowercase`) uniqueness, uploads Avatar and Banner
     * images to Firebase Storage, and updates the creator's public Channel document.
     */
    suspend fun saveCreatorChannel(
        channelName: String,
        handle: String,
        bio: String,
        socialLinks: String,
        localAvatarUri: String?,
        avatarMimeType: String?,
        localBannerUri: String?,
        bannerMimeType: String?,
        existingProfile: CreatorProfile?,
        onProgress: (Float) -> Unit = {}
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "creators/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            val cleanHandle = handle.trim().removePrefix("@").replace(Regex("[^a-zA-Z0-9_\\-]"), "")
            require(cleanHandle.length in 3..30) { "Channel @handle must be 3 to 30 alphanumeric characters." }
            val cleanName = channelName.trim()
            require(cleanName.length in 1..60) { "Channel name must be 1 to 60 characters." }
            val cleanBio = bio.trim().take(300)
            val cleanSocial = socialLinks.trim().take(400)

            onProgress(0.10f)
            val available = isHandleAvailable(cleanHandle, activeUid).getOrDefault(true)
            if (!available) {
                return Result.failure(IllegalArgumentException("The handle @$cleanHandle is already claimed by another channel."))
            }

            onProgress(0.20f)
            var avatarOutcome: StorageUploadOutcome? = null
            if (!localAvatarUri.isNullOrBlank()) {
                avatarOutcome = storageService.uploadChannelAvatar(
                    userId = activeUid,
                    localFileUri = localAvatarUri,
                    mimeType = avatarMimeType ?: "image/jpeg",
                    onProgress = { pct -> onProgress(0.20f + pct * 0.30f) }
                )
            }

            var bannerOutcome: StorageUploadOutcome? = null
            if (!localBannerUri.isNullOrBlank()) {
                bannerOutcome = storageService.uploadChannelBanner(
                    userId = activeUid,
                    localFileUri = localBannerUri,
                    mimeType = bannerMimeType ?: "image/jpeg",
                    onProgress = { pct -> onProgress(0.50f + pct * 0.35f) }
                )
            }

            onProgress(0.90f)
            val updates = mutableMapOf<String, Any>(
                "username" to cleanHandle,
                "handleLowercase" to cleanHandle.lowercase(),
                "displayName" to cleanName,
                "channelName" to cleanName,
                "bio" to cleanBio,
                "socialLinks" to cleanSocial,
                "channelCreated" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Promote LISTENER -> CREATOR when creating a Channel (never downgrade ADMIN)
            if (existingProfile?.parsedRole == UserRole.LISTENER) {
                updates["role"] = UserRole.CREATOR.wire
            }
            avatarOutcome?.let {
                updates["avatarUrl"] = it.mediaUrl.take(1000)
                if (it.storagePath.isNotBlank()) updates["avatarStoragePath"] = it.storagePath.take(500)
            }
            bannerOutcome?.let {
                updates["bannerUrl"] = it.mediaUrl.take(1000)
                if (it.storagePath.isNotBlank()) updates["bannerStoragePath"] = it.storagePath.take(500)
            }

            db.collection("creators").document(activeUid).update(updates).await()

            // Clean up replaced avatar/banner objects in Storage if updated
            if (avatarOutcome != null && !existingProfile?.avatarStoragePath.isNullOrBlank()) {
                storageService.deleteSingleMedia(existingProfile!!.avatarStoragePath, existingProfile.avatarUrl)
            }
            if (bannerOutcome != null && !existingProfile?.bannerStoragePath.isNullOrBlank()) {
                storageService.deleteSingleMedia(existingProfile!!.bannerStoragePath, existingProfile.bannerUrl)
            }
            onProgress(1f)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun getCreatorsByIds(creatorIds: List<String>): List<CreatorProfile> {
        if (creatorIds.isEmpty()) return emptyList()
        return creatorIds.distinct().take(30).mapNotNull { id ->
            try {
                db.collection("creators").document(id).get().await()
                    .toObject(CreatorProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } catch (_: Exception) {
                null
            }
        }
    }

    // --- TRACKS ---

    /**
     * Publicly readable discovery feed (works seamlessly in both Guest Mode and Signed-In Mode).
     * Uses safe client-side sorting so filtered Home feeds never crash on missing composite indexes.
     */
    fun observePublishedTracks(): Flow<List<MusicTrack>> = flow {
        val path = "tracks"
        emitAll(
            db.collection("tracks")
                .whereEqualTo("status", TrackStatus.PUBLISHED.wire)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MusicTrack::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeCreatorTracks(userId: String): Flow<List<MusicTrack>> = flow {
        val uid = requireUserId()
        val path = "tracks"
        emitAll(
            db.collection("tracks")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MusicTrack::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllTracksForAdmin(): Flow<List<MusicTrack>> = flow {
        val uid = requireUserId()
        val path = "tracks"
        emitAll(
            db.collection("tracks")
                .snapshots()
                .map { snap ->
                    snap.toObjects(MusicTrack::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createTrack(
        creatorUsername: String,
        channelAvatarUrl: String = "",
        title: String,
        primaryArtist: String,
        featuringArtists: String,
        lyricist: String = "",
        composer: String = "",
        description: String,
        genre: String,
        language: String,
        mediaType: MediaType = MediaType.AUDIO,
        qualityTag: String = "MP3 320kbps",
        explicit: Boolean = false,
        publishImmediately: Boolean,
        rightsDeclared: Boolean,
        audioSourceUri: String,
        storagePath: String = "",
        coverArtUri: String?,
        coverStoragePath: String = "",
        audioFormat: AudioFormat,
        audioFileSizeBytes: Long,
        durationMs: Long,
        sha256Hash: String,
        lyricsTranscript: String?,
        aiGenerated: Boolean
    ): Result<String> {
        var docPath = "tracks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanArtist = primaryArtist.trim()
            val isVideo = mediaType == MediaType.VIDEO || audioFormat == AudioFormat.MP4
            val maxBytes = if (isVideo) NexaQuotaLimits.MAX_VIDEO_BYTES else NexaQuotaLimits.MAX_AUDIO_BYTES
            require(cleanTitle.length in 1..120) { "Song title must be 1 to 120 characters." }
            require(cleanArtist.length in 1..100) { "Primary artist must be 1 to 100 characters." }
            require(sha256Hash.matches(Regex("^[a-fA-F0-9]{64}$"))) { "Valid SHA-256 fingerprint is required." }
            require(audioFileSizeBytes in 0..maxBytes) { "Media exceeds ${if (isVideo) "100 MB" else "25 MB"} limit." }
            if (publishImmediately) {
                require(rightsDeclared) { "Rights ownership declaration is required before publishing." }
            }

            val docRef = db.collection("tracks").document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "creatorUsername" to creatorUsername.trim().take(40).ifBlank { "creator" },
                "channelAvatarUrl" to channelAvatarUrl.trim().take(1000).takeIf { it.isNotBlank() },
                "title" to cleanTitle,
                "primaryArtist" to cleanArtist,
                "featuringArtists" to featuringArtists.trim().take(200).takeIf { it.isNotBlank() },
                "lyricist" to lyricist.trim().take(120).takeIf { it.isNotBlank() },
                "composer" to composer.trim().take(120).takeIf { it.isNotBlank() },
                "description" to description.trim().take(1000).takeIf { it.isNotBlank() },
                "genre" to genre.trim().take(40).ifBlank { "Electronic" },
                "language" to language.trim().take(40).ifBlank { "English" },
                "mediaType" to (if (isVideo) MediaType.VIDEO.wire else MediaType.AUDIO.wire),
                "qualityTag" to qualityTag.trim().take(40).ifBlank { if (isVideo) "1080p HD MP4" else "MP3 320kbps" },
                "explicit" to explicit,
                "status" to if (publishImmediately) TrackStatus.PUBLISHED.wire else TrackStatus.DRAFT.wire,
                "rightsDeclared" to rightsDeclared,
                "audioSourceUri" to audioSourceUri.take(1000),
                "storagePath" to storagePath.take(500).takeIf { it.isNotBlank() },
                "coverArtUri" to coverArtUri?.take(1000)?.takeIf { it.isNotBlank() },
                "coverStoragePath" to coverStoragePath.take(500).takeIf { it.isNotBlank() },
                "audioFormat" to audioFormat.wire,
                "audioFileSizeBytes" to audioFileSizeBytes,
                "durationMs" to durationMs.coerceIn(0L, 7_200_000L),
                "sha256Hash" to sha256Hash.lowercase(),
                "lyricsTranscript" to lyricsTranscript?.trim()?.take(10_000)?.takeIf { it.isNotBlank() },
                "aiGenerated" to aiGenerated,
                "rawPlays" to 0L,
                "validatedPlays" to 0L,
                "totalListenMinutes" to 0.0,
                "uniqueListenerCount" to 0L,
                "likeCount" to 0L,
                "averageRating" to 0.0,
                "ratingCount" to 0L,
                "ratingSum" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            if (rightsDeclared) {
                recordRightsAuditLog(uid, docRef.id, sha256Hash.lowercase())
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTrackMetadata(
        trackId: String,
        title: String,
        primaryArtist: String,
        featuringArtists: String,
        description: String,
        genre: String,
        language: String,
        publishNow: Boolean,
        rightsDeclared: Boolean,
        lyricsTranscript: String
    ): Result<Unit> {
        val path = "tracks/$trackId"
        return try {
            requireUserId()
            require(trackId.isNotBlank()) { "Track ID cannot be blank." }
            val cleanTitle = title.trim()
            val cleanArtist = primaryArtist.trim()
            require(cleanTitle.length in 1..120) { "Title must be 1 to 120 characters." }
            require(cleanArtist.length in 1..100) { "Primary artist must be 1 to 100 characters." }
            if (publishNow) {
                require(rightsDeclared) { "You must confirm rights ownership before publishing." }
            }

            val updates = mapOf(
                "title" to cleanTitle,
                "primaryArtist" to cleanArtist,
                "featuringArtists" to featuringArtists.trim().take(200),
                "description" to description.trim().take(1000),
                "genre" to genre.trim().take(40),
                "language" to language.trim().take(40),
                "status" to if (publishNow) TrackStatus.PUBLISHED.wire else TrackStatus.DRAFT.wire,
                "rightsDeclared" to rightsDeclared,
                "lyricsTranscript" to lyricsTranscript.trim().take(10_000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("tracks").document(trackId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveTrackTranscript(trackId: String, transcript: String): Result<Unit> {
        val path = "tracks/$trackId"
        return try {
            requireUserId()
            db.collection("tracks").document(trackId).update(
                mapOf(
                    "lyricsTranscript" to transcript.trim().take(10_000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Deletes a published song or draft from Firestore AND removes its audio + cover files
     * from Firebase Storage and on-device storage cache.
     */
    suspend fun deleteTrack(trackId: String): Result<Unit> {
        val path = "tracks/$trackId"
        return try {
            requireUserId()
            val docRef = db.collection("tracks").document(trackId)
            val snap = docRef.get().await()
            val existingTrack = snap.toObject(MusicTrack::class.java)

            docRef.delete().await()

            if (existingTrack != null) {
                storageService.deleteTrackMedia(
                    audioSourceUri = existingTrack.audioSourceUri,
                    audioStoragePath = existingTrack.storagePath,
                    coverArtUri = existingTrack.coverArtUri,
                    coverStoragePath = existingTrack.coverStoragePath
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- ANTI-FRAUD & HEARTBEAT PLAY VALIDATION (PURE FIREBASE) ---

    suspend fun startListeningSession(track: MusicTrack, durationSeconds: Int): Result<String> {
        val eventId = antiFraud.startListeningSession(track.id, durationSeconds)
        recordRawPlay(track)
        return Result.success(eventId)
    }

    suspend fun sendListeningHeartbeat(eventId: String, secondsListened: Int): Result<Unit> {
        antiFraud.recordHeartbeat(eventId, secondsListened)
        return Result.success(Unit)
    }

    suspend fun validateListeningEvent(
        track: MusicTrack,
        eventId: String,
        secondsListened: Int
    ): Result<ListeningValidationResult> {
        val outcome = antiFraud.validateListeningEvent(eventId, secondsListened)
        if (outcome.validated) {
            recordValidatedPlay(track, (secondsListened / 60.0).coerceAtLeast(0.05))
        }
        return Result.success(outcome)
    }

    suspend fun recordRawPlay(track: MusicTrack): Result<Unit> {
        val path = "tracks/${track.id}"
        return try {
            if (track.id.isBlank() || track.isSamplePreview) return Result.success(Unit)
            val uid = auth.currentUser?.uid
            var isFirstTimeListener = false

            if (uid != null) {
                val recentRef = db.collection("users").document(uid).collection("recent_plays").document(track.id)
                val existingRecent = recentRef.get().await()
                isFirstTimeListener = !existingRecent.exists()

                if (isFirstTimeListener) {
                    recentRef.set(
                        mapOf(
                            "userId" to uid,
                            "trackId" to track.id,
                            "playCount" to 1L,
                            "validatedCount" to 0L,
                            "totalMinutes" to 0.0,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    recentRef.update(
                        mapOf(
                            "playCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            if (track.parsedStatus == TrackStatus.PUBLISHED) {
                val updates = mutableMapOf<String, Any>(
                    "rawPlays" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isFirstTimeListener) {
                    updates["uniqueListenerCount"] = FieldValue.increment(1L)
                }
                db.collection("tracks").document(track.id).update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordValidatedPlay(track: MusicTrack, minutesListened: Double): Result<Unit> {
        val path = "tracks/${track.id}"
        return try {
            if (track.id.isBlank() || track.isSamplePreview) return Result.success(Unit)
            val uid = auth.currentUser?.uid
            val safeMinutes = minutesListened.coerceIn(0.05, 60.0)

            if (uid != null) {
                val recentRef = db.collection("users").document(uid).collection("recent_plays").document(track.id)
                val snap = recentRef.get().await()
                if (snap.exists()) {
                    recentRef.update(
                        mapOf(
                            "validatedCount" to FieldValue.increment(1L),
                            "totalMinutes" to FieldValue.increment(safeMinutes),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            if (track.parsedStatus == TrackStatus.PUBLISHED) {
                db.collection("tracks").document(track.id).update(
                    mapOf(
                        "validatedPlays" to FieldValue.increment(1L),
                        "totalListenMinutes" to FieldValue.increment(safeMinutes),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Merges local Guest Mode `recently_played` history into the signed-in user's Firestore
     * subcollection upon Google Sign-In upgrade without erasing existing cloud history.
     */
    suspend fun mergeGuestRecentPlays(guestPlays: List<RecentPlay>): Result<Int> {
        if (guestPlays.isEmpty()) return Result.success(0)
        return try {
            val uid = requireUserId()
            var merged = 0
            guestPlays.take(25).forEach { entry ->
                if (entry.trackId.isBlank()) return@forEach
                val ref = db.collection("users").document(uid).collection("recent_plays").document(entry.trackId)
                val snap = ref.get().await()
                if (snap.exists()) {
                    ref.update(
                        mapOf(
                            "playCount" to FieldValue.increment(entry.playCount.coerceAtLeast(1L)),
                            "validatedCount" to FieldValue.increment(entry.validatedCount.coerceAtLeast(0L)),
                            "totalMinutes" to FieldValue.increment(entry.totalMinutes.coerceAtLeast(0.0)),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    ref.set(
                        mapOf(
                            "userId" to uid,
                            "trackId" to entry.trackId,
                            "playCount" to entry.playCount.coerceAtLeast(1L),
                            "validatedCount" to entry.validatedCount.coerceAtLeast(0L),
                            "totalMinutes" to entry.totalMinutes.coerceAtLeast(0.0),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                merged++
            }
            Result.success(merged)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/recent_plays")
            Result.failure(e)
        }
    }

    // --- REAL-TIME TRACK COMMENTS ---

    fun observeTrackComments(trackId: String): Flow<List<TrackComment>> = flow {
        val path = "tracks/$trackId/comments"
        emitAll(
            db.collection("tracks").document(trackId).collection("comments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(TrackComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun postTrackComment(
        trackId: String,
        text: String,
        authorName: String,
        authorAvatarUrl: String
    ): Result<Unit> {
        val path = "tracks/$trackId/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.length in 1..500) { "Comment must be 1 to 500 characters." }
            val cleanName = authorName.trim().take(60).ifBlank { "Nexa Listener" }
            val payload = mutableMapOf<String, Any?>(
                "trackId" to trackId,
                "userId" to uid,
                "authorName" to cleanName,
                "authorAvatarUrl" to authorAvatarUrl.trim().take(1000).takeIf { it.isNotBlank() },
                "text" to cleanText,
                "creatorHearted" to false,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("tracks").document(trackId).collection("comments").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleHeartComment(trackId: String, commentId: String, hearted: Boolean): Result<Unit> {
        val path = "tracks/$trackId/comments/$commentId"
        return try {
            requireUserId()
            db.collection("tracks").document(trackId)
                .collection("comments").document(commentId)
                .update(mapOf("creatorHearted" to hearted))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTrackComment(trackId: String, commentId: String): Result<Unit> {
        val path = "tracks/$trackId/comments/$commentId"
        return try {
            requireUserId()
            db.collection("tracks").document(trackId)
                .collection("comments").document(commentId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- LIBRARY: ONE-PER-USER LIKES (`likes/{userId}_{songId}`), 5-STAR RATINGS (`ratings/{userId}_{songId}`), PLAYLISTS, RECENT PLAYS, FOLLOWS ---

    fun observeLikedTracks(userId: String): Flow<List<LikedTrack>> = flow {
        val uid = requireUserId()
        val path = "likes"
        emitAll(
            db.collection("likes")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LikedTrack::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    /**
     * Anti-spam one-per-user Like toggle backed by deterministic `likes/{userId}_{songId}` document
     * and an atomic Firestore transaction that updates `tracks/{songId}.likeCount`.
     */
    suspend fun toggleLikeTrack(track: MusicTrack, currentlyLiked: Boolean): Result<Boolean> {
        val uid = auth.currentUser?.uid
        val docId = "${uid ?: "unauth"}_${track.id}"
        val path = "likes/$docId"
        return try {
            val activeUid = requireUserId()
            require(track.id.isNotBlank()) { "Track ID cannot be blank." }
            val likeRef = db.collection("likes").document("${activeUid}_${track.id}")
            val trackRef = db.collection("tracks").document(track.id)

            val finalLiked = db.runTransaction { tx ->
                val likeSnap = tx.get(likeRef)
                val trackSnap = tx.get(trackRef)
                val currentLikeCount = (trackSnap.getLong("likeCount") ?: 0L).coerceAtLeast(0L)
                val isPublished = trackSnap.getString("status") == TrackStatus.PUBLISHED.wire

                if (likeSnap.exists()) {
                    tx.delete(likeRef)
                    if (isPublished && currentLikeCount > 0L) {
                        tx.update(
                            trackRef,
                            mapOf(
                                "likeCount" to (currentLikeCount - 1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    false
                } else {
                    tx.set(
                        likeRef,
                        mapOf(
                            "userId" to activeUid,
                            "trackId" to track.id,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (isPublished) {
                        tx.update(
                            trackRef,
                            mapOf(
                                "likeCount" to (currentLikeCount + 1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    true
                }
            }.await()
            Result.success(finalLiked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserRatings(userId: String): Flow<List<TrackRating>> = flow {
        val uid = requireUserId()
        val path = "ratings"
        emitAll(
            db.collection("ratings")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TrackRating::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    /**
     * Transactional 5-Star Rating selector backed by deterministic `ratings/{userId}_{songId}`:
     * - Blocks creators from rating their own tracks (also enforced server-side in `firestore.rules`).
     * - Editing an existing rating adjusts `ratingSum` and `averageRating` without double-counting `ratingCount`.
     */
    suspend fun submitTrackRating(track: MusicTrack, stars: Int): Result<Double> {
        val uid = auth.currentUser?.uid
        val path = "ratings/${uid ?: "unauth"}_${track.id}"
        return try {
            val activeUid = requireUserId()
            require(stars in 1..5) { "Rating must be between 1 and 5 stars." }
            require(track.id.isNotBlank()) { "Track ID cannot be blank." }
            if (track.userId == activeUid) {
                return Result.failure(IllegalStateException("Creators cannot rate their own releases."))
            }

            val ratingRef = db.collection("ratings").document("${activeUid}_${track.id}")
            val trackRef = db.collection("tracks").document(track.id)

            val newAverage = db.runTransaction { tx ->
                val trackSnap = tx.get(trackRef)
                if (!trackSnap.exists()) {
                    throw IllegalStateException("Track not found.")
                }
                if (trackSnap.getString("userId") == activeUid) {
                    throw IllegalStateException("Creators cannot rate their own releases.")
                }
                val ratingSnap = tx.get(ratingRef)
                val oldCount = (trackSnap.getLong("ratingCount") ?: 0L).coerceAtLeast(0L)
                val oldSum = (trackSnap.getLong("ratingSum") ?: 0L).coerceAtLeast(0L)

                val newCount: Long
                val newSum: Long
                if (ratingSnap.exists()) {
                    val prevStars = (ratingSnap.getLong("stars") ?: 0L).coerceIn(1L, 5L)
                    newCount = oldCount.coerceAtLeast(1L)
                    newSum = (oldSum - prevStars + stars.toLong()).coerceAtLeast(stars.toLong())
                    tx.update(
                        ratingRef,
                        mapOf(
                            "stars" to stars,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    newCount = oldCount + 1L
                    newSum = oldSum + stars.toLong()
                    tx.set(
                        ratingRef,
                        mapOf(
                            "userId" to activeUid,
                            "trackId" to track.id,
                            "stars" to stars,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val avg = kotlin.math.round((newSum.toDouble() / newCount.toDouble()) * 100.0) / 100.0
                tx.update(
                    trackRef,
                    mapOf(
                        "averageRating" to avg,
                        "ratingCount" to newCount,
                        "ratingSum" to newSum,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                avg
            }.await()

            Result.success(newAverage)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeRecentPlays(userId: String): Flow<List<RecentPlay>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/recent_plays"
        emitAll(
            db.collection("users").document(userId).collection("recent_plays")
                .snapshots()
                .map { snap ->
                    snap.toObjects(RecentPlay::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observePlaylists(userId: String): Flow<List<UserPlaylist>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/playlists"
        emitAll(
            db.collection("users").document(userId).collection("playlists")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserPlaylist::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createPlaylist(name: String, description: String): Result<String> {
        var path = "users/playlists"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            require(cleanName.length in 1..80) { "Playlist name must be 1 to 80 characters." }
            val ref = db.collection("users").document(uid).collection("playlists").document()
            path = ref.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "name" to cleanName,
                "description" to description.trim().take(300).takeIf { it.isNotBlank() },
                "trackIds" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addTrackToPlaylist(playlist: UserPlaylist, trackId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauth"}/playlists/${playlist.id}"
        return try {
            val activeUid = requireUserId()
            if (trackId in playlist.trackIds) return Result.success(Unit)
            require(playlist.trackIds.size < 200) { "Playlist reached maximum of 200 tracks." }
            val updated = playlist.trackIds + trackId
            db.collection("users").document(activeUid).collection("playlists").document(playlist.id)
                .update(mapOf("trackIds" to updated, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauth"}/playlists/$playlistId"
        return try {
            val activeUid = requireUserId()
            db.collection("users").document(activeUid).collection("playlists").document(playlistId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeFollowing(userId: String): Flow<List<CreatorFollow>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/following"
        emitAll(
            db.collection("users").document(userId).collection("following")
                .snapshots()
                .map { it.toObjects(CreatorFollow::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun toggleFollowCreator(creatorId: String, currentlyFollowing: Boolean): Result<Boolean> {
        if (NexaSamplePreviewHelper.isSampleCreatorId(creatorId)) {
            return Result.success(!currentlyFollowing)
        }
        val uid = auth.currentUser?.uid
        var path = "users/${uid ?: "unauth"}/following/$creatorId"
        return try {
            val activeUid = requireUserId()
            val followRef = db.collection("users").document(activeUid).collection("following").document(creatorId)
            val creatorRef = db.collection("creators").document(creatorId)
            val creatorExists = creatorRef.get().await().exists()
            if (currentlyFollowing) {
                followRef.delete().await()
                if (creatorExists) {
                    path = "creators/$creatorId"
                    creatorRef.update(
                        mapOf("followerCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                }
                Result.success(false)
            } else {
                followRef.set(
                    mapOf(
                        "userId" to activeUid,
                        "creatorId" to creatorId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (creatorExists) {
                    path = "creators/$creatorId"
                    creatorRef.update(
                        mapOf("followerCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                }
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- IN-APP CREATOR NOTIFICATIONS (APPROVALS, STRIKES, APPEALS, MONETIZATION) ---

    fun observeNotifications(userId: String): Flow<List<NexaNotification>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(NexaNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauth"}/notifications/$notificationId"
        return try {
            val activeUid = requireUserId()
            db.collection("users").document(activeUid)
                .collection("notifications").document(notificationId)
                .update(mapOf("read" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(notifications: List<NexaNotification>): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauth"}/notifications"
        return try {
            val activeUid = requireUserId()
            val unread = notifications.filter { !it.read && it.id.isNotBlank() }
            if (unread.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            unread.forEach { item ->
                val ref = db.collection("users").document(activeUid)
                    .collection("notifications").document(item.id)
                batch.update(ref, mapOf("read" to true))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauth"}/notifications/$notificationId"
        return try {
            val activeUid = requireUserId()
            db.collection("users").document(activeUid)
                .collection("notifications").document(notificationId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun dispatchCreatorNotification(
        recipientUserId: String,
        type: NotificationType,
        title: String,
        message: String,
        targetId: String
    ) {
        if (recipientUserId.isBlank()) return
        try {
            db.collection("users").document(recipientUserId)
                .collection("notifications").document()
                .set(
                    mapOf(
                        "userId" to recipientUserId,
                        "type" to type.wire,
                        "title" to title.trim().take(100),
                        "message" to message.trim().take(400),
                        "targetId" to targetId.take(128),
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (_: Exception) {
            // Non-blocking notification write
        }
    }

    // --- COPYRIGHT REPORTS & ADMIN MODERATION ---

    suspend fun submitCopyrightReport(
        track: MusicTrack,
        reason: ReportReason,
        details: String
    ): Result<String> {
        var path = "copyright_reports"
        return try {
            val uid = requireUserId()
            val cleanDetails = details.trim()
            require(cleanDetails.length in 5..1000) { "Please provide at least 5 characters explaining the claim." }
            val ref = db.collection("copyright_reports").document()
            path = ref.path
            ref.set(
                mapOf(
                    "reporterId" to uid,
                    "trackId" to track.id,
                    "trackTitle" to track.title.take(120),
                    "trackOwnerId" to track.userId,
                    "reason" to reason.wire,
                    "details" to cleanDetails,
                    "status" to ReportStatus.OPEN.wire,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeCopyrightReports(userId: String, isAdmin: Boolean): Flow<List<CopyrightReport>> = flow {
        val uid = requireUserId()
        val path = "copyright_reports"
        val query = if (isAdmin) {
            db.collection("copyright_reports")
        } else {
            db.collection("copyright_reports").whereEqualTo("reporterId", userId)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(CopyrightReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun moderateTrackStatus(
        trackId: String,
        newStatus: TrackStatus,
        reasonCode: String = "CATALOG_MODERATION",
        notes: String = ""
    ): Result<Unit> {
        val path = "tracks/$trackId"
        return try {
            val adminUid = requireUserId()
            val trackDoc = db.collection("tracks").document(trackId)
            val snap = trackDoc.get().await()
            val ownerUid = snap.getString("userId").orEmpty()
            val trackTitle = snap.getString("title").orEmpty().ifBlank { "Your track" }

            trackDoc.update(
                mapOf("status" to newStatus.wire, "updatedAt" to FieldValue.serverTimestamp())
            ).await()

            val actionType = when (newStatus) {
                TrackStatus.PUBLISHED -> "APPROVE"
                TrackStatus.UNDER_REVIEW -> "RESTRICT"
                TrackStatus.REMOVED -> "REMOVE"
                TrackStatus.DRAFT -> "RESTRICT"
            }
            recordModerationAuditLog(
                adminId = adminUid,
                targetId = trackId,
                actionType = actionType,
                reasonCode = reasonCode,
                notes = notes.ifBlank { "Track status changed to ${newStatus.wire}" }
            )

            val (notifType, notifTitle, notifMsg) = when (newStatus) {
                TrackStatus.PUBLISHED -> Triple(
                    NotificationType.TRACK_APPROVED,
                    "Track Approved: $trackTitle",
                    "Your release \"$trackTitle\" has been approved and is now live on Nexa Music."
                )
                TrackStatus.REMOVED -> Triple(
                    NotificationType.TRACK_REMOVED,
                    "Track Removed: $trackTitle",
                    notes.ifBlank { "\"$trackTitle\" was removed by Nexa Moderation." }
                )
                else -> Triple(
                    NotificationType.TRACK_RESTRICTED,
                    "Track Under Review: $trackTitle",
                    notes.ifBlank { "\"$trackTitle\" has been placed under moderation review." }
                )
            }
            dispatchCreatorNotification(ownerUid, notifType, notifTitle, notifMsg, trackId)

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveCopyrightReport(
        report: CopyrightReport,
        resolution: ReportStatus,
        notes: String,
        takedownTrack: Boolean,
        issueStrike: Boolean
    ): Result<Unit> {
        val path = "copyright_reports/${report.id}"
        return try {
            val adminUid = requireUserId()
            require(resolution == ReportStatus.RESOLVED || resolution == ReportStatus.DISMISSED)
            db.collection("copyright_reports").document(report.id).update(
                mapOf(
                    "status" to resolution.wire,
                    "adminNotes" to notes.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (takedownTrack) {
                db.collection("tracks").document(report.trackId).update(
                    mapOf("status" to TrackStatus.REMOVED.wire, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
                recordModerationAuditLog(
                    adminId = adminUid,
                    targetId = report.trackId,
                    actionType = "REMOVE",
                    reasonCode = report.reason,
                    notes = notes.ifBlank { "Track removed per copyright report ${report.id}" }
                )
                dispatchCreatorNotification(
                    recipientUserId = report.trackOwnerId,
                    type = NotificationType.TRACK_REMOVED,
                    title = "Track Removed: ${report.trackTitle}",
                    message = notes.ifBlank { "Your track \"${report.trackTitle}\" was taken down due to an upheld copyright report." },
                    targetId = report.trackId
                )
            }
            if (issueStrike) {
                val creatorRef = db.collection("creators").document(report.trackOwnerId)
                val creatorSnap = creatorRef.get().await()
                val currentStrikes = creatorSnap.getLong("strikesCount") ?: 0L
                val nextStrikes = currentStrikes + 1L
                val autoRestrict = nextStrikes >= 3L
                val creatorUpdates = mutableMapOf<String, Any>(
                    "strikesCount" to nextStrikes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (autoRestrict) {
                    creatorUpdates["restricted"] = true
                    creatorUpdates["payoutEligible"] = false
                }
                creatorRef.update(creatorUpdates).await()
                recordModerationAuditLog(
                    adminId = adminUid,
                    targetId = report.trackOwnerId,
                    actionType = "STRIKE_ISSUED",
                    reasonCode = if (autoRestrict) "THREE_STRIKE_RESTRICTION" else report.reason,
                    notes = notes.ifBlank {
                        if (autoRestrict) "3rd copyright strike reached — creator restricted and monetization paused."
                        else "Copyright strike #$nextStrikes issued."
                    }
                )
                dispatchCreatorNotification(
                    recipientUserId = report.trackOwnerId,
                    type = NotificationType.STRIKE_ISSUED,
                    title = if (autoRestrict) "Account Restricted (3/3 Strikes)" else "Copyright Strike Issued ($nextStrikes/3)",
                    message = if (autoRestrict) {
                        "Your account reached 3 copyright strikes on \"${report.trackTitle}\". Uploads and payouts are restricted; you may submit an appeal in Account Settings."
                    } else {
                        "Strike #$nextStrikes issued regarding \"${report.trackTitle}\". ${notes.ifBlank { "Review details or submit an appeal in Account Settings." }}"
                    },
                    targetId = report.trackId
                )
            } else {
                recordModerationAuditLog(
                    adminId = adminUid,
                    targetId = report.id,
                    actionType = if (resolution == ReportStatus.DISMISSED) "DISMISS_REPORT" else "RESOLVE_REPORT",
                    reasonCode = report.reason,
                    notes = notes.ifBlank { "Report marked ${resolution.wire}" }
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setCreatorVerified(creatorId: String, verified: Boolean): Result<Unit> {
        val path = "creators/$creatorId"
        return try {
            val adminUid = requireUserId()
            db.collection("creators").document(creatorId).update(
                mapOf("verified" to verified, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            recordModerationAuditLog(
                adminId = adminUid,
                targetId = creatorId,
                actionType = "VERIFY_CREATOR",
                reasonCode = "CREATOR_VERIFICATION",
                notes = if (verified) "Creator verified." else "Creator verification revoked."
            )
            if (verified) {
                dispatchCreatorNotification(
                    recipientUserId = creatorId,
                    type = NotificationType.VERIFIED_BADGE,
                    title = "Verified Creator Badge Granted",
                    message = "Congratulations! Your Nexa Music creator profile is now officially verified.",
                    targetId = creatorId
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setCreatorPayoutEligible(creatorId: String, eligible: Boolean): Result<Unit> {
        val path = "creators/$creatorId"
        return try {
            val adminUid = requireUserId()
            db.collection("creators").document(creatorId).update(
                mapOf("payoutEligible" to eligible, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            recordModerationAuditLog(
                adminId = adminUid,
                targetId = creatorId,
                actionType = if (eligible) "APPROVE_MONETIZATION" else "RESTRICT_MONETIZATION",
                reasonCode = "MONETIZATION_REVIEW",
                notes = if (eligible) "Creator approved for stream payouts." else "Monetization eligibility revoked."
            )
            dispatchCreatorNotification(
                recipientUserId = creatorId,
                type = NotificationType.MONETIZATION_APPROVED,
                title = if (eligible) "Monetization Approved" else "Monetization Eligibility Updated",
                message = if (eligible) {
                    "Your creator account has been approved for validated stream earnings and payouts."
                } else {
                    "Your monetization eligibility was paused by Nexa Moderation."
                },
                targetId = creatorId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOwnAccountRole(newRole: UserRole): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "creators/${uid ?: "unauth"}"
        return try {
            val activeUid = requireUserId()
            val safeRole = NexaRoleGuard.sanitizeRegistrationRole(newRole)
            db.collection("creators").document(activeUid).update(
                mapOf("role" to safeRole.wire, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitCreatorAppeal(reason: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "creators/${uid ?: "unauth"}"
        return try {
            val activeUid = requireUserId()
            val clean = reason.trim()
            require(clean.length in 10..1000) { "Please provide 10 to 1000 characters explaining your strike appeal." }
            db.collection("creators").document(activeUid).update(
                mapOf(
                    "appealStatus" to AppealStatus.PENDING.wire,
                    "appealReason" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveCreatorAppeal(creatorId: String, uphold: Boolean, notes: String): Result<Unit> {
        val path = "creators/$creatorId"
        return try {
            val adminUid = requireUserId()
            val creatorRef = db.collection("creators").document(creatorId)
            val snap = creatorRef.get().await()
            val currentStrikes = snap.getLong("strikesCount") ?: 0L
            val updates = mutableMapOf<String, Any>(
                "appealStatus" to if (uphold) AppealStatus.UPHELD.wire else AppealStatus.REJECTED.wire,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (uphold) {
                val reduced = (currentStrikes - 1L).coerceAtLeast(0L)
                updates["strikesCount"] = reduced
                if (reduced < 3L) {
                    updates["restricted"] = false
                }
            }
            creatorRef.update(updates).await()
            recordModerationAuditLog(
                adminId = adminUid,
                targetId = creatorId,
                actionType = "APPEAL_RESOLVED",
                reasonCode = if (uphold) "APPEAL_UPHELD" else "APPEAL_REJECTED",
                notes = notes.ifBlank { if (uphold) "Appeal upheld; strike reduced." else "Appeal rejected after review." }
            )
            dispatchCreatorNotification(
                recipientUserId = creatorId,
                type = if (uphold) NotificationType.APPEAL_UPHELD else NotificationType.APPEAL_REJECTED,
                title = if (uphold) "Strike Appeal Upheld" else "Strike Appeal Rejected",
                message = notes.ifBlank {
                    if (uphold) "Your copyright strike appeal was upheld and your strike count has been reduced."
                    else "Your copyright strike appeal was rejected after admin review."
                },
                targetId = creatorId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAllCreatorsForAdmin(): Flow<List<CreatorProfile>> = flow {
        val uid = requireUserId()
        val path = "creators"
        emitAll(
            db.collection("creators")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CreatorProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.strikesCount }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeModerationAuditLogs(): Flow<List<ModerationAuditLog>> = flow {
        val uid = requireUserId()
        val path = "moderation_actions"
        emitAll(
            db.collection("moderation_actions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ModerationAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeRightsAuditLogs(userId: String, isAdmin: Boolean): Flow<List<RightsAuditLog>> = flow {
        val uid = requireUserId()
        val path = "rights_audit_logs"
        val query = if (isAdmin) {
            db.collection("rights_audit_logs")
        } else {
            db.collection("rights_audit_logs").whereEqualTo("creatorId", userId)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(RightsAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = extractFirestoreError(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    private suspend fun recordRightsAuditLog(creatorId: String, trackId: String, sha256Hash: String) {
        try {
            db.collection("rights_audit_logs").document().set(
                mapOf(
                    "creatorId" to creatorId,
                    "trackId" to trackId,
                    "sha256Hash" to sha256Hash,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Non-blocking audit log write
        }
    }

    private suspend fun recordModerationAuditLog(
        adminId: String,
        targetId: String,
        actionType: String,
        reasonCode: String,
        notes: String
    ) {
        try {
            db.collection("moderation_actions").document().set(
                mapOf(
                    "adminId" to adminId,
                    "targetId" to targetId.take(128),
                    "actionType" to actionType.take(40),
                    "reasonCode" to reasonCode.take(64),
                    "notes" to notes.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Non-blocking audit log write
        }
    }

    private fun extractFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
