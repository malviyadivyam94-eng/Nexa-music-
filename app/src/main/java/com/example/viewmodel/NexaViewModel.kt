package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.ai.MusicGenMode
import com.example.ai.MusicGenerationState
import com.example.ai.NexaAiService
import com.example.ai.TranscriptionState
import com.example.audio.AudioFileValidator
import com.example.audio.NexaAudioEngine
import com.example.audio.PlayerState
import com.example.audio.ValidatedAudioFile
import com.example.audio.ValidatedCoverFile
import com.example.data.GuestSessionStore
import com.example.data.NexaQuotaLimits
import com.example.data.NexaRepository
import com.example.data.NexaRoleGuard
import com.example.data.NexaSamplePreviewHelper
import com.example.model.AdminOverviewMetrics
import com.example.model.AppealStatus
import com.example.model.AudioFormat
import com.example.model.CopyrightReport
import com.example.model.CreatorAnalyticsSummary
import com.example.model.CreatorFollow
import com.example.model.CreatorProfile
import com.example.model.LikedTrack
import com.example.model.MediaType
import com.example.model.ModerationAuditLog
import com.example.model.MusicTrack
import com.example.model.NexaCatalogOptions
import com.example.model.NexaNotification
import com.example.model.RecentPlay
import com.example.model.ReportReason
import com.example.model.ReportStatus
import com.example.model.RightsAuditLog
import com.example.model.TrackComment
import com.example.model.TrackRating
import com.example.model.TrackStatus
import com.example.model.UiState
import com.example.model.UserPlaylist
import com.example.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "NexaViewModel"
private const val STOP_TIMEOUT_MS = 5000L

data class ToastEvent(
    val message: String,
    val isError: Boolean = false
)

enum class UploadSubmissionStage {
    IDLE,
    UPLOADING,
    PAUSED,
    FAILED,
    COMPLETE
}

data class UploadWizardState(
    val step: Int = 0,
    val mediaType: MediaType = MediaType.AUDIO,
    val qualityTag: String = NexaCatalogOptions.audioQualityOptions.first(),
    val title: String = "",
    val primaryArtist: String = "",
    val featuringArtists: String = "",
    val lyricist: String = "",
    val composer: String = "",
    val description: String = "",
    val genre: String = NexaCatalogOptions.uploadGenres.first(),
    val language: String = NexaCatalogOptions.uploadLanguages.first(),
    val explicit: Boolean = false,
    val lyricsTranscript: String = "",
    val rightsDeclared: Boolean = false,
    val publishImmediately: Boolean = true,
    val validatedAudio: ValidatedAudioFile? = null,
    val audioValidationError: String? = null,
    val isInspectingAudio: Boolean = false,
    val validatedCover: ValidatedCoverFile? = null,
    val coverValidationError: String? = null,
    val isInspectingCover: Boolean = false,
    val aiGenerated: Boolean = false,
    val submissionStage: UploadSubmissionStage = UploadSubmissionStage.IDLE,
    val uploadProgress: Float = 0f,
    val submissionError: String? = null
)

data class ChannelEditorState(
    val channelName: String = "",
    val handle: String = "",
    val bio: String = "",
    val socialLinks: String = "",
    val existingAvatarUrl: String = "",
    val existingBannerUrl: String = "",
    val pendingAvatar: ValidatedCoverFile? = null,
    val pendingBanner: ValidatedCoverFile? = null,
    val isInspectingAvatar: Boolean = false,
    val isInspectingBanner: Boolean = false,
    val isCheckingHandle: Boolean = false,
    val handleAvailable: Boolean? = null,
    val handleCheckMessage: String? = null,
    val isSaving: Boolean = false,
    val saveProgress: Float = 0f,
    val error: String? = null
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class NexaViewModel(
    private val appContext: Context,
    private val repository: NexaRepository,
    private val aiService: NexaAiService,
    val currentUserId: String,
    val isGuestMode: Boolean,
    private val authDisplayName: String,
    private val authPhotoUrl: String?,
    sharedAudioEngine: NexaAudioEngine? = null
) : ViewModel() {

    val guestSessionStore = GuestSessionStore(appContext)
    val guestSessionId: String = guestSessionStore.guestSessionId
    private val ownsAudioEngine: Boolean = sharedAudioEngine == null

    private val _toastEvents = MutableSharedFlow<ToastEvent>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<ToastEvent> = _toastEvents.asSharedFlow()

    val audioEngine: NexaAudioEngine = (sharedAudioEngine ?: NexaAudioEngine(
        context = appContext,
        resolveStreamSource = { track -> repository.resolveAudioStreamSource(track) },
        onStartListeningSession = { track, durationSec ->
            if (isGuestMode) guestSessionStore.recordGuestPlay(track.id, validated = false)
            repository.startListeningSession(track, durationSec)
        },
        onListeningHeartbeat = { eventId, secondsListened ->
            repository.sendListeningHeartbeat(eventId, secondsListened)
        },
        onValidateListeningEvent = { track, eventId, secondsListened ->
            repository.validateListeningEvent(track, eventId, secondsListened).map { outcome ->
                if (outcome.validated && isGuestMode) {
                    guestSessionStore.recordGuestPlay(
                        trackId = track.id,
                        validated = true,
                        minutesDelta = (secondsListened / 60.0).coerceAtLeast(0.05)
                    )
                }
                outcome.validated
            }
        }
    )).also { engine ->
        engine.rebindSessionCallbacks(
            resolveStreamSource = { track -> repository.resolveAudioStreamSource(track) },
            onStartListeningSession = { track, durationSec ->
                if (isGuestMode) guestSessionStore.recordGuestPlay(track.id, validated = false)
                repository.startListeningSession(track, durationSec)
            },
            onListeningHeartbeat = { eventId, secondsListened ->
                repository.sendListeningHeartbeat(eventId, secondsListened)
            },
            onValidateListeningEvent = { track, eventId, secondsListened ->
                repository.validateListeningEvent(track, eventId, secondsListened).map { outcome ->
                    if (outcome.validated && isGuestMode) {
                        guestSessionStore.recordGuestPlay(
                            trackId = track.id,
                            validated = true,
                            minutesDelta = (secondsListened / 60.0).coerceAtLeast(0.05)
                        )
                    }
                    outcome.validated
                }
            }
        )
    }

    val playerState: StateFlow<PlayerState> = audioEngine.state

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    // --- REACTIVE FIRESTORE STREAMS WITH TWO-TIER ERROR UNWRAPPING ---

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing $label", root)
                emit(UiState.Error(root.message ?: "Failed to load $label."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    // On-demand sample preview state (starts EMPTY; only populated when user taps "Load Sample Audio & Video")
    private val _samplePreviewTracks = MutableStateFlow<List<MusicTrack>>(emptyList())
    val hasSamplePreviewLoaded: StateFlow<Boolean> = _samplePreviewTracks
        .map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)
    private val _sampleLikedIds = MutableStateFlow<Set<String>>(emptySet())
    private val _sampleUserRatings = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val _sampleFollowedIds = MutableStateFlow<Set<String>>(emptySet())
    private val _sampleComments = MutableStateFlow<Map<String, List<TrackComment>>>(emptyMap())
    private val sampleCreatorProfilesById: Map<String, CreatorProfile> by lazy {
        NexaSamplePreviewHelper.buildSampleCreators(appContext).associateBy { it.userId }
    }

    val myProfileState: StateFlow<UiState<CreatorProfile?>> =
        if (isGuestMode) flowOf<CreatorProfile?>(null).toUiState("guest profile")
        else repository.observeCreatorProfile(currentUserId).toUiState("creator profile")

    // Play Store Safety: Guest Mode automatically hides explicit tracks by default
    val publishedTracksState: StateFlow<UiState<List<MusicTrack>>> =
        combine(repository.observePublishedTracks(), _samplePreviewTracks) { remote, samples ->
            val combined = if (remote.isNotEmpty()) remote else samples
            if (isGuestMode) combined.filter { !it.explicit } else combined
        }.toUiState("discovery feed")

    val myCreatorTracksState: StateFlow<UiState<List<MusicTrack>>> =
        if (isGuestMode) flowOf(emptyList<MusicTrack>()).toUiState("creator catalog")
        else repository.observeCreatorTracks(currentUserId).toUiState("creator catalog")

    val playlistsState: StateFlow<UiState<List<UserPlaylist>>> =
        if (isGuestMode) flowOf(emptyList<UserPlaylist>()).toUiState("playlists")
        else repository.observePlaylists(currentUserId).toUiState("playlists")

    val likedTracksState: StateFlow<UiState<List<LikedTrack>>> =
        if (isGuestMode) flowOf(emptyList<LikedTrack>()).toUiState("liked tracks")
        else combine(repository.observeLikedTracks(currentUserId), _sampleLikedIds) { remote, sampleIds ->
            val sampleLikes = sampleIds.map { tid ->
                LikedTrack(id = "${currentUserId}_$tid", userId = currentUserId, trackId = tid)
            }
            (remote + sampleLikes).distinctBy { it.trackId }
        }.toUiState("liked tracks")

    val userRatingsMap: StateFlow<Map<String, Int>> =
        if (isGuestMode) {
            MutableStateFlow<Map<String, Int>>(emptyMap()).asStateFlow()
        } else {
            combine(
                repository.observeUserRatings(currentUserId).catch { emit(emptyList()) },
                _sampleUserRatings
            ) { remote, localSample ->
                val map = mutableMapOf<String, Int>()
                remote.forEach { map[it.trackId] = it.stars }
                map.putAll(localSample)
                map.toMap()
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())
        }

    val recentPlaysState: StateFlow<UiState<List<RecentPlay>>> =
        if (isGuestMode) guestSessionStore.guestRecentPlays.toUiState("guest recently played")
        else repository.observeRecentPlays(currentUserId).toUiState("recently played")

    val followingState: StateFlow<UiState<List<CreatorFollow>>> =
        if (isGuestMode) flowOf(emptyList<CreatorFollow>()).toUiState("following")
        else combine(repository.observeFollowing(currentUserId), _sampleFollowedIds) { remote, sampleIds ->
            val sampleFollows = sampleIds.map { cid ->
                CreatorFollow(id = cid, userId = currentUserId, creatorId = cid)
            }
            (remote + sampleFollows).distinctBy { it.creatorId }
        }.toUiState("following")

    val subscribedCreatorsState: StateFlow<List<CreatorProfile>> = followingState
        .map { state ->
            val ids = (state as? UiState.Success)?.data.orEmpty().map { it.creatorId }
            if (ids.isEmpty()) {
                emptyList()
            } else {
                val (sampleIds, remoteIds) = ids.partition { NexaSamplePreviewHelper.isSampleCreatorId(it) }
                val remoteCreators = if (remoteIds.isEmpty()) emptyList() else repository.getCreatorsByIds(remoteIds)
                val localCreators = sampleIds.mapNotNull { cid ->
                    sampleCreatorProfilesById[cid]?.copy(
                        followerCount = (sampleCreatorProfilesById[cid]?.followerCount ?: 0L) + 1L
                    )
                }
                remoteCreators + localCreators
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val notificationsState: StateFlow<UiState<List<NexaNotification>>> =
        if (isGuestMode) flowOf(emptyList<NexaNotification>()).toUiState("notifications")
        else repository.observeNotifications(currentUserId).toUiState("notifications")

    val unreadNotificationCount: StateFlow<Int> = notificationsState
        .map { state ->
            (state as? UiState.Success)?.data?.count { !it.read } ?: 0
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val adminTracksState: StateFlow<UiState<List<MusicTrack>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin && !isGuestMode) repository.observeAllTracksForAdmin() else flowOf(emptyList())
        }.toUiState("moderation tracks")

    val adminCreatorsState: StateFlow<UiState<List<CreatorProfile>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin && !isGuestMode) repository.observeAllCreatorsForAdmin() else flowOf(emptyList())
        }.toUiState("creators")

    val moderationAuditLogsState: StateFlow<UiState<List<ModerationAuditLog>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin && !isGuestMode) repository.observeModerationAuditLogs() else flowOf(emptyList())
        }.toUiState("moderation audit logs")

    val rightsAuditLogsState: StateFlow<UiState<List<RightsAuditLog>>> =
        _isAdmin.flatMapLatest { admin ->
            if (isGuestMode) flowOf(emptyList()) else repository.observeRightsAuditLogs(currentUserId, admin)
        }.toUiState("rights audit logs")

    val copyrightReportsState: StateFlow<UiState<List<CopyrightReport>>> =
        _isAdmin.flatMapLatest { admin ->
            if (isGuestMode) flowOf(emptyList()) else repository.observeCopyrightReports(currentUserId, admin)
        }.toUiState("copyright reports")

    val adminOverviewMetrics: StateFlow<AdminOverviewMetrics> =
        combine(adminCreatorsState, adminTracksState, copyrightReportsState) { creatorsUi, tracksUi, reportsUi ->
            val creators = (creatorsUi as? UiState.Success)?.data.orEmpty()
            val tracks = (tracksUi as? UiState.Success)?.data.orEmpty()
            val reports = (reportsUi as? UiState.Success)?.data.orEmpty()
            AdminOverviewMetrics(
                totalProfiles = creators.size,
                creatorCount = creators.count { it.parsedRole == UserRole.CREATOR || it.parsedRole == UserRole.ADMIN },
                publishedTracks = tracks.count { it.parsedStatus == TrackStatus.PUBLISHED },
                validatedPlays = tracks.sumOf { it.validatedPlays },
                pendingReviews = tracks.count {
                    it.parsedStatus == TrackStatus.UNDER_REVIEW ||
                        it.moderationStatus.equals("pending", ignoreCase = true)
                },
                openCopyrightReports = reports.count { it.parsedStatus == ReportStatus.OPEN },
                restrictedCreators = creators.count { it.restricted || it.strikesCount >= 3L },
                pendingAppeals = creators.count { it.parsedAppealStatus == AppealStatus.PENDING }
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AdminOverviewMetrics())

    val creatorAnalytics: StateFlow<CreatorAnalyticsSummary> =
        combine(myCreatorTracksState, myProfileState) { tracksState, profileState ->
            val tracks = (tracksState as? UiState.Success)?.data.orEmpty()
            val profile = (profileState as? UiState.Success)?.data
            val validated = tracks.sumOf { it.validatedPlays }
            val computedStorageBytes = maxOf(
                profile?.storageUsedBytes ?: 0L,
                tracks.sumOf { it.audioFileSizeBytes.coerceAtLeast(0L) }
            )
            CreatorAnalyticsSummary(
                totalTracks = tracks.size,
                publishedTracks = tracks.count { it.parsedStatus == TrackStatus.PUBLISHED },
                draftTracks = tracks.count { it.parsedStatus == TrackStatus.DRAFT },
                rawPlays = tracks.sumOf { it.rawPlays },
                validatedPlays = validated,
                uniqueListeners = tracks.sumOf { it.uniqueListenerCount },
                listeningMinutes = tracks.sumOf { it.totalListenMinutes },
                estimatedEarningsUsd = validated * NexaCatalogOptions.RATE_PER_VALIDATED_PLAY_USD,
                storageUsedBytes = computedStorageBytes,
                storageQuotaBytes = NexaQuotaLimits.DEFAULT_CREATOR_QUOTA_BYTES,
                payoutEligible = profile?.payoutEligible ?: false
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CreatorAnalyticsSummary())

    // --- DISCOVERY & DEBOUNCED SEARCH FILTERS ---

    private val _homeGenre = MutableStateFlow("All")
    val homeGenre: StateFlow<String> = _homeGenre.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchGenre = MutableStateFlow("All")
    val searchGenre: StateFlow<String> = _searchGenre.asStateFlow()

    private val _searchLanguage = MutableStateFlow("All")
    val searchLanguage: StateFlow<String> = _searchLanguage.asStateFlow()

    val searchResultsState: StateFlow<UiState<List<MusicTrack>>> = combine(
        publishedTracksState,
        _searchQuery.debounce(300L),
        _searchGenre,
        _searchLanguage
    ) { tracksState, query, genre, language ->
        when (tracksState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> tracksState
            is UiState.Success -> {
                val q = query.trim().lowercase()
                val filtered = tracksState.data.filter { track ->
                    val matchesGenre = genre == "All" || track.genre.equals(genre, ignoreCase = true)
                    val matchesLang = language == "All" || track.language.equals(language, ignoreCase = true)
                    val matchesQuery = q.isEmpty() ||
                        track.title.lowercase().contains(q) ||
                        track.primaryArtist.lowercase().contains(q) ||
                        track.featuringArtists.lowercase().contains(q) ||
                        track.genre.lowercase().contains(q) ||
                        track.creatorUsername.lowercase().contains(q)
                    matchesGenre && matchesLang && matchesQuery
                }
                UiState.Success(filtered)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // --- UPLOAD WIZARD STATE ---

    private val _uploadState = MutableStateFlow(
        UploadWizardState(primaryArtist = authDisplayName.ifBlank { "" })
    )
    val uploadState: StateFlow<UploadWizardState> = _uploadState.asStateFlow()
    private var uploadJob: Job? = null

    // --- AI TRANSCRIPTION & LYRIA MUSIC GENERATION STATES ---

    private val _transcriptionState = MutableStateFlow<TranscriptionState>(TranscriptionState.Idle)
    val transcriptionState: StateFlow<TranscriptionState> = _transcriptionState.asStateFlow()
    private var transcriptionJob: Job? = null

    private val _musicGenState = MutableStateFlow<MusicGenerationState>(MusicGenerationState.Idle)
    val musicGenState: StateFlow<MusicGenerationState> = _musicGenState.asStateFlow()
    private var musicGenJob: Job? = null

    // --- CHANNEL EDITOR & INSPECTED CHANNEL PROFILE ---

    private val _channelEditorState = MutableStateFlow(ChannelEditorState())
    val channelEditorState: StateFlow<ChannelEditorState> = _channelEditorState.asStateFlow()
    private var handleCheckJob: Job? = null

    private val _viewedCreatorId = MutableStateFlow<String?>(null)
    val viewedCreatorState: StateFlow<UiState<CreatorProfile?>> = combine(
        _viewedCreatorId,
        _sampleFollowedIds
    ) { creatorId, sampleFollowed -> creatorId to sampleFollowed }
        .flatMapLatest { (creatorId, sampleFollowed) ->
            when {
                creatorId.isNullOrBlank() -> flowOf(null)
                NexaSamplePreviewHelper.isSampleCreatorId(creatorId) -> {
                    val base = sampleCreatorProfilesById[creatorId]
                    val adjusted = if (base != null && creatorId in sampleFollowed) {
                        base.copy(followerCount = base.followerCount + 1L)
                    } else base
                    flowOf(adjusted)
                }
                else -> repository.observeCreatorProfile(creatorId)
            }
        }
        .toUiState("channel profile")

    // --- REAL-TIME TRACK COMMENTS ---

    private val _activeCommentTrackId = MutableStateFlow<String?>(null)
    val activeTrackCommentsState: StateFlow<UiState<List<TrackComment>>> = _activeCommentTrackId
        .flatMapLatest { trackId ->
            when {
                trackId.isNullOrBlank() -> flowOf(emptyList())
                trackId.startsWith("sample_preview_") -> _sampleComments.map { it[trackId].orEmpty() }
                else -> repository.observeTrackComments(trackId)
            }
        }
        .toUiState("comments")

    init {
        if (!isGuestMode) {
            viewModelScope.launch {
                _isAdmin.value = repository.checkIsAdmin(currentUserId)
                repository.ensureCreatorProfile(currentUserId, authDisplayName, authPhotoUrl)
                    .onSuccess { profile ->
                        if (profile.parsedRole == UserRole.ADMIN) {
                            _isAdmin.value = true
                        }
                    }
                    .onFailure { err ->
                        Log.w(TAG, "Profile bootstrap warning", err)
                    }

                // Seamlessly merge Guest Mode listening history into signed-in Firestore account
                val pendingGuestHistory = guestSessionStore.getPendingMergeEntries()
                if (pendingGuestHistory.isNotEmpty()) {
                    repository.mergeGuestRecentPlays(pendingGuestHistory).onSuccess { mergedCount ->
                        guestSessionStore.clearAfterMerge()
                        if (mergedCount > 0) {
                            emitToast("Synced $mergedCount recently played track${if (mergedCount == 1) "" else "s"} from your Guest session!")
                        }
                    }
                }
            }
            viewModelScope.launch {
                myProfileState.collect { state ->
                    val role = (state as? UiState.Success)?.data?.parsedRole
                    if (role == UserRole.ADMIN && !_isAdmin.value) {
                        _isAdmin.value = true
                    }
                }
            }
        }
    }

    fun emitToast(message: String, isError: Boolean = false) {
        _toastEvents.tryEmit(ToastEvent(message, isError))
    }

    fun setHomeGenre(genre: String) {
        _homeGenre.value = genre
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSearchGenre(genre: String) {
        _searchGenre.value = genre
    }

    fun setSearchLanguage(language: String) {
        _searchLanguage.value = language
    }

    fun loadCreatorProfile(creatorId: String) {
        _viewedCreatorId.value = creatorId
    }

    fun loadCommentsForTrack(trackId: String) {
        _activeCommentTrackId.value = trackId
    }

    fun postComment(trackId: String, text: String, onPosted: () -> Unit = {}) {
        if (isGuestMode) return
        val profile = (myProfileState.value as? UiState.Success)?.data
        val authorName = profile?.effectiveChannelName?.ifBlank { authDisplayName } ?: authDisplayName
        val authorAvatar = profile?.avatarUrl?.ifBlank { authPhotoUrl.orEmpty() } ?: authPhotoUrl.orEmpty()
        if (trackId.startsWith("sample_preview_")) {
            val clean = text.trim()
            if (clean.isEmpty()) return
            val comment = TrackComment(
                id = "sample_cmt_${System.currentTimeMillis()}",
                trackId = trackId,
                userId = currentUserId,
                authorName = authorName.ifBlank { "Nexa Listener" },
                authorAvatarUrl = authorAvatar,
                text = clean.take(500),
                creatorHearted = false,
                createdAt = com.google.firebase.Timestamp.now()
            )
            _sampleComments.update { map ->
                val current = map[trackId].orEmpty()
                map + (trackId to (listOf(comment) + current))
            }
            emitToast("Comment posted (Preview).")
            onPosted()
            return
        }
        viewModelScope.launch {
            repository.postTrackComment(trackId, text, authorName, authorAvatar)
                .onSuccess {
                    emitToast("Comment posted.")
                    onPosted()
                }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to post comment.", isError = true) }
        }
    }

    fun toggleHeartComment(trackId: String, commentId: String, currentlyHearted: Boolean) {
        if (isGuestMode) return
        if (trackId.startsWith("sample_preview_")) {
            _sampleComments.update { map ->
                val updated = map[trackId].orEmpty().map {
                    if (it.id == commentId) it.copy(creatorHearted = !currentlyHearted) else it
                }
                map + (trackId to updated)
            }
            return
        }
        viewModelScope.launch {
            repository.toggleHeartComment(trackId, commentId, !currentlyHearted)
                .onFailure { emitToast(it.localizedMessage ?: "Could not heart comment.", isError = true) }
        }
    }

    fun deleteComment(trackId: String, commentId: String) {
        if (isGuestMode) return
        if (trackId.startsWith("sample_preview_")) {
            _sampleComments.update { map ->
                val updated = map[trackId].orEmpty().filterNot { it.id == commentId }
                map + (trackId to updated)
            }
            emitToast("Comment removed (Preview).")
            return
        }
        viewModelScope.launch {
            repository.deleteTrackComment(trackId, commentId)
                .onSuccess { emitToast("Comment removed.") }
                .onFailure { emitToast(it.localizedMessage ?: "Could not delete comment.", isError = true) }
        }
    }

    fun initChannelEditor(profile: CreatorProfile?) {
        _channelEditorState.value = ChannelEditorState(
            channelName = profile?.channelName?.ifBlank { profile.displayName } ?: authDisplayName,
            handle = profile?.username ?: "",
            bio = profile?.bio ?: "",
            socialLinks = profile?.socialLinks ?: "",
            existingAvatarUrl = profile?.avatarUrl ?: authPhotoUrl.orEmpty(),
            existingBannerUrl = profile?.bannerUrl ?: "",
            handleAvailable = true,
            handleCheckMessage = null
        )
    }

    fun updateChannelEditorFields(transform: (ChannelEditorState) -> ChannelEditorState) {
        val previousHandle = _channelEditorState.value.handle
        _channelEditorState.update(transform)
        val newHandle = _channelEditorState.value.handle
        if (newHandle != previousHandle) {
            checkChannelHandleAvailability(newHandle)
        }
    }

    private fun checkChannelHandleAvailability(rawHandle: String) {
        handleCheckJob?.cancel()
        val clean = rawHandle.trim().removePrefix("@").replace(Regex("[^a-zA-Z0-9_\\-]"), "")
        if (clean.length < 3) {
            _channelEditorState.update {
                it.copy(
                    isCheckingHandle = false,
                    handleAvailable = false,
                    handleCheckMessage = "Handle must be at least 3 letters or numbers."
                )
            }
            return
        }
        handleCheckJob = viewModelScope.launch {
            _channelEditorState.update { it.copy(isCheckingHandle = true, handleCheckMessage = "Checking @$clean…") }
            delay(350L)
            repository.isHandleAvailable(clean, currentUserId)
                .onSuccess { available ->
                    _channelEditorState.update {
                        it.copy(
                            isCheckingHandle = false,
                            handleAvailable = available,
                            handleCheckMessage = if (available) "@$clean is available" else "@$clean is already taken"
                        )
                    }
                }
                .onFailure {
                    _channelEditorState.update {
                        it.copy(isCheckingHandle = false, handleAvailable = null, handleCheckMessage = null)
                    }
                }
        }
    }

    fun inspectChannelAvatar(uri: Uri) {
        viewModelScope.launch {
            _channelEditorState.update { it.copy(isInspectingAvatar = true, error = null) }
            AudioFileValidator.inspectAndStoreCover(appContext, uri)
                .onSuccess { img ->
                    _channelEditorState.update { it.copy(isInspectingAvatar = false, pendingAvatar = img, error = null) }
                    emitToast("Channel profile photo ready.")
                }
                .onFailure { err ->
                    _channelEditorState.update { it.copy(isInspectingAvatar = false, error = err.localizedMessage) }
                    emitToast(err.localizedMessage ?: "Invalid profile photo.", isError = true)
                }
        }
    }

    fun inspectChannelBanner(uri: Uri) {
        viewModelScope.launch {
            _channelEditorState.update { it.copy(isInspectingBanner = true, error = null) }
            AudioFileValidator.inspectAndStoreCover(appContext, uri)
                .onSuccess { img ->
                    _channelEditorState.update { it.copy(isInspectingBanner = false, pendingBanner = img, error = null) }
                    emitToast("Channel banner image ready.")
                }
                .onFailure { err ->
                    _channelEditorState.update { it.copy(isInspectingBanner = false, error = err.localizedMessage) }
                    emitToast(err.localizedMessage ?: "Invalid banner image.", isError = true)
                }
        }
    }

    fun saveCreatorChannel(onSaved: () -> Unit = {}) {
        val state = _channelEditorState.value
        val existingProfile = (myProfileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            _channelEditorState.update { it.copy(isSaving = true, saveProgress = 0.05f, error = null) }
            repository.saveCreatorChannel(
                channelName = state.channelName,
                handle = state.handle,
                bio = state.bio,
                socialLinks = state.socialLinks,
                localAvatarUri = state.pendingAvatar?.localFileUri,
                avatarMimeType = state.pendingAvatar?.mimeType,
                localBannerUri = state.pendingBanner?.localFileUri,
                bannerMimeType = state.pendingBanner?.mimeType,
                existingProfile = existingProfile,
                onProgress = { pct -> _channelEditorState.update { it.copy(saveProgress = pct) } }
            ).onSuccess {
                _channelEditorState.update { it.copy(isSaving = false, saveProgress = 1f, error = null) }
                emitToast("Your NEXA MUSIC Channel is live!")
                onSaved()
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Failed to save channel."
                _channelEditorState.update { it.copy(isSaving = false, error = msg) }
                emitToast(msg, isError = true)
            }
        }
    }

    fun updateMyProfile(username: String, displayName: String, bio: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateCreatorProfile(username, displayName, bio)
                .onSuccess {
                    emitToast("Channel details updated.")
                    onDone()
                }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to update channel.", isError = true) }
        }
    }

    // --- UPLOAD WIZARD ACTIONS ---

    fun updateUploadFields(transform: (UploadWizardState) -> UploadWizardState) {
        _uploadState.update(transform)
    }

    fun prepareUploadForMediaType(mediaType: MediaType) {
        val profile = (myProfileState.value as? UiState.Success)?.data
        val defaultArtist = profile?.effectiveChannelName?.ifBlank { authDisplayName } ?: authDisplayName
        val defaultQuality = if (mediaType == MediaType.VIDEO) {
            NexaCatalogOptions.videoQualityOptions.first()
        } else {
            NexaCatalogOptions.audioQualityOptions.first()
        }
        _uploadState.update { current ->
            if (current.mediaType != mediaType) {
                current.copy(
                    mediaType = mediaType,
                    qualityTag = defaultQuality,
                    primaryArtist = current.primaryArtist.ifBlank { defaultArtist },
                    validatedAudio = null,
                    audioValidationError = null
                )
            } else {
                current.copy(primaryArtist = current.primaryArtist.ifBlank { defaultArtist })
            }
        }
    }

    fun inspectSelectedAudio(uri: Uri) {
        inspectSelectedMedia(uri, _uploadState.value.mediaType)
    }

    fun inspectSelectedMedia(uri: Uri, mediaType: MediaType) {
        viewModelScope.launch {
            _uploadState.update { it.copy(mediaType = mediaType, isInspectingAudio = true, audioValidationError = null) }
            val result = AudioFileValidator.inspectAndStoreMedia(appContext, uri, mediaType)
            result.onSuccess { valid ->
                _uploadState.update { cur ->
                    val defaultTitle = cur.title.ifBlank {
                        valid.displayName.substringBeforeLast('.').take(120)
                    }
                    val autoQuality = when (valid.format) {
                        AudioFormat.MP4 -> "1080p HD MP4"
                        AudioFormat.WAV -> "WAV Lossless"
                        AudioFormat.AAC -> "AAC 256kbps"
                        AudioFormat.M4A -> "M4A Studio HQ"
                        else -> "MP3 320kbps"
                    }
                    val resolvedCover = cur.validatedCover ?: valid.autoThumbnail
                    cur.copy(
                        isInspectingAudio = false,
                        validatedAudio = valid,
                        validatedCover = resolvedCover,
                        mediaType = valid.mediaType,
                        qualityTag = autoQuality,
                        audioValidationError = null,
                        aiGenerated = false,
                        title = defaultTitle
                    )
                }
                val kind = if (valid.mediaType == MediaType.VIDEO) {
                    if (valid.autoThumbnail != null) "MP4 Video verified & auto-thumbnail captured at 2s" else "MP4 Video verified"
                } else {
                    "Audio (${valid.format.wire}) verified & SHA-256 fingerprint generated"
                }
                emitToast("$kind.")
            }.onFailure { err ->
                _uploadState.update {
                    it.copy(
                        isInspectingAudio = false,
                        validatedAudio = null,
                        audioValidationError = err.localizedMessage ?: "Media file validation failed."
                    )
                }
                emitToast(err.localizedMessage ?: "Invalid media file.", isError = true)
            }
        }
    }

    fun inspectSelectedCover(uri: Uri) {
        viewModelScope.launch {
            _uploadState.update { it.copy(isInspectingCover = true, coverValidationError = null) }
            val result = AudioFileValidator.inspectAndStoreCover(appContext, uri)
            result.onSuccess { cover ->
                _uploadState.update {
                    it.copy(
                        isInspectingCover = false,
                        validatedCover = cover,
                        coverValidationError = null
                    )
                }
                emitToast("Cover artwork verified.")
            }.onFailure { err ->
                _uploadState.update {
                    it.copy(
                        isInspectingCover = false,
                        validatedCover = null,
                        coverValidationError = err.localizedMessage ?: "Cover image validation failed."
                    )
                }
                emitToast(err.localizedMessage ?: "Invalid cover image.", isError = true)
            }
        }
    }

    fun attachGeneratedMusicToUpload(generated: MusicGenerationState.Success) {
        _uploadState.update {
            it.copy(
                step = 1,
                title = generated.audioFile.displayName.take(120),
                primaryArtist = it.primaryArtist.ifBlank { authDisplayName.ifBlank { "Nexa Creator" } },
                description = "Created in Nexa AI Music Lab (${generated.mode.modelName}): ${generated.prompt}".take(1000),
                validatedAudio = generated.audioFile,
                audioValidationError = null,
                aiGenerated = true,
                submissionStage = UploadSubmissionStage.IDLE,
                uploadProgress = 0f,
                submissionError = null
            )
        }
    }

    fun startTrackSubmission(onUploaded: (String) -> Unit) {
        val profile = (myProfileState.value as? UiState.Success)?.data
        val activeRole = if (_isAdmin.value) UserRole.ADMIN else (profile?.parsedRole ?: UserRole.CREATOR)
        if (!NexaRoleGuard.canUploadTrack(activeRole, profile?.strikesCount ?: 0L, profile?.restricted ?: false)) {
            val msg = if ((profile?.strikesCount ?: 0L) >= 3L || profile?.restricted == true) {
                "Uploads are restricted due to 3 copyright strikes. Submit an appeal in Settings."
            } else {
                "Listener accounts cannot upload tracks. Upgrade to Creator in Account Settings."
            }
            emitToast(msg, isError = true)
            return
        }

        val state = _uploadState.value
        val audio = state.validatedAudio
        if (audio == null) {
            emitToast("Please select and validate an audio file first.", isError = true)
            return
        }
        if (state.title.trim().isEmpty() || state.primaryArtist.trim().isEmpty()) {
            emitToast("Song title and primary artist are required.", isError = true)
            return
        }
        if (state.publishImmediately && !state.rightsDeclared) {
            emitToast("Confirm the Rights Ownership Declaration to publish.", isError = true)
            return
        }

        uploadJob?.cancel()
        uploadJob = viewModelScope.launch {
            _uploadState.update {
                it.copy(
                    submissionStage = UploadSubmissionStage.UPLOADING,
                    submissionError = null,
                    uploadProgress = it.uploadProgress.coerceAtLeast(0.15f)
                )
            }

            val creatorUsername = (profile?.username)
                ?: authDisplayName.lowercase().replace(Regex("[^a-z0-9_]"), "").ifBlank { "creator" }
            val channelAvatar = profile?.avatarUrl.orEmpty()

            val publishedList = (publishedTracksState.value as? UiState.Success)?.data.orEmpty()
            val creatorList = (myCreatorTracksState.value as? UiState.Success)?.data.orEmpty()
            val allKnownTracks = (publishedList + creatorList).distinctBy { it.id }

            val result = repository.uploadTrackWithStorage(
                creatorUsername = creatorUsername,
                channelAvatarUrl = channelAvatar,
                title = state.title,
                primaryArtist = state.primaryArtist,
                featuringArtists = state.featuringArtists,
                lyricist = state.lyricist,
                composer = state.composer,
                description = state.description,
                genre = state.genre,
                language = state.language,
                mediaType = state.mediaType,
                qualityTag = state.qualityTag,
                explicit = state.explicit,
                publishImmediately = state.publishImmediately,
                rightsDeclared = state.rightsDeclared,
                localAudioUri = audio.localFileUri,
                localCoverUri = state.validatedCover?.localFileUri,
                coverMimeType = state.validatedCover?.mimeType,
                audioFormat = audio.format,
                audioFileSizeBytes = audio.sizeBytes,
                durationMs = audio.durationMs,
                sha256Hash = audio.sha256Hash,
                lyricsTranscript = state.lyricsTranscript,
                aiGenerated = state.aiGenerated,
                existingTracks = allKnownTracks,
                creatorTracks = creatorList,
                onProgress = { pct ->
                    if (_uploadState.value.submissionStage == UploadSubmissionStage.UPLOADING) {
                        _uploadState.update { it.copy(uploadProgress = pct.coerceIn(0f, 1f)) }
                    }
                }
            )

            result.onSuccess { trackId ->
                _uploadState.update {
                    it.copy(
                        submissionStage = UploadSubmissionStage.COMPLETE,
                        uploadProgress = 1f,
                        submissionError = null
                    )
                }
                val label = if (state.publishImmediately) "Track published to Nexa Music!" else "Track saved as Draft."
                emitToast(label)
                onUploaded(trackId)
            }.onFailure { err ->
                if (_uploadState.value.submissionStage == UploadSubmissionStage.PAUSED) {
                    return@launch
                }
                _uploadState.update {
                    it.copy(
                        submissionStage = UploadSubmissionStage.FAILED,
                        submissionError = err.localizedMessage ?: "Upload failed."
                    )
                }
                emitToast(err.localizedMessage ?: "Track submission failed.", isError = true)
            }
        }
    }

    fun pauseUpload() {
        repository.cancelActiveStorageUpload()
        uploadJob?.cancel()
        _uploadState.update { it.copy(submissionStage = UploadSubmissionStage.PAUSED) }
    }

    fun resetUploadWizard() {
        uploadJob?.cancel()
        _uploadState.value = UploadWizardState(primaryArtist = authDisplayName.ifBlank { "" })
    }

    // --- TRACK MANAGEMENT ---

    fun updateExistingTrack(
        trackId: String,
        title: String,
        primaryArtist: String,
        featuringArtists: String,
        description: String,
        genre: String,
        language: String,
        publishNow: Boolean,
        rightsDeclared: Boolean,
        lyricsTranscript: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            repository.updateTrackMetadata(
                trackId = trackId,
                title = title,
                primaryArtist = primaryArtist,
                featuringArtists = featuringArtists,
                description = description,
                genre = genre,
                language = language,
                publishNow = publishNow,
                rightsDeclared = rightsDeclared,
                lyricsTranscript = lyricsTranscript
            ).onSuccess {
                emitToast("Track updated.")
                onDone()
            }.onFailure {
                emitToast(it.localizedMessage ?: "Update failed.", isError = true)
            }
        }
    }

    fun deleteTrack(trackId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val currentIdx = playerState.value.queue.indexOfFirst { it.id == trackId }
            repository.deleteTrack(trackId)
                .onSuccess {
                    if (currentIdx >= 0) {
                        audioEngine.removeFromQueue(currentIdx)
                    }
                    emitToast("Track and its audio/cover files deleted.")
                    onDone()
                }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to delete track.", isError = true) }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            val current = (notificationsState.value as? UiState.Success)?.data.orEmpty()
            repository.markAllNotificationsRead(current)
                .onSuccess { emitToast("All notifications marked as read.") }
                .onFailure { emitToast(it.localizedMessage ?: "Could not update notifications.", isError = true) }
        }
    }

    fun deleteNotification(notificationId: String) {
        viewModelScope.launch {
            repository.deleteNotification(notificationId)
        }
    }

    // --- ON-DEMAND SAMPLE PREVIEW HELPER ---

    fun loadSamplePreviewCatalog() {
        viewModelScope.launch {
            val samples = withContext(Dispatchers.IO) {
                NexaSamplePreviewHelper.buildSampleTracks(appContext)
            }
            _samplePreviewTracks.value = samples
            emitToast("Loaded ${samples.size} sample Audio & HD MP4 Video previews!")
        }
    }

    fun clearSamplePreviewCatalog() {
        _samplePreviewTracks.value = emptyList()
        _sampleLikedIds.value = emptySet()
        _sampleUserRatings.value = emptyMap()
        _sampleFollowedIds.value = emptySet()
        _sampleComments.value = emptyMap()
        emitToast("Sample preview cleared.")
    }

    // --- LIBRARY & SOCIAL ACTIONS ---

    fun toggleLike(track: MusicTrack, currentlyLiked: Boolean) {
        if (track.isSamplePreview) {
            val nowLiked = !currentlyLiked
            _sampleLikedIds.update { if (nowLiked) it + track.id else it - track.id }
            _samplePreviewTracks.update { list ->
                list.map { item ->
                    if (item.id == track.id) {
                        val delta = if (nowLiked) 1L else -1L
                        item.copy(likeCount = (item.likeCount + delta).coerceAtLeast(0L))
                    } else item
                }
            }
            emitToast(if (nowLiked) "Added to Liked Songs (Preview)" else "Removed from Liked Songs (Preview)")
            return
        }
        viewModelScope.launch {
            repository.toggleLikeTrack(track, currentlyLiked)
                .onSuccess { liked ->
                    emitToast(if (liked) "Added to Liked Songs" else "Removed from Liked Songs")
                }
                .onFailure { emitToast(it.localizedMessage ?: "Action failed.", isError = true) }
        }
    }

    fun submitTrackRating(track: MusicTrack, stars: Int) {
        if (stars !in 1..5) return
        if (!isGuestMode && track.userId == currentUserId) {
            emitToast("Creators cannot rate their own releases.", isError = true)
            return
        }
        if (track.isSamplePreview) {
            val prev = _sampleUserRatings.value[track.id]
            _sampleUserRatings.update { it + (track.id to stars) }
            _samplePreviewTracks.update { list ->
                list.map { item ->
                    if (item.id == track.id) {
                        val newCount = if (prev != null) item.ratingCount.coerceAtLeast(1L) else item.ratingCount + 1L
                        val newSum = if (prev != null) (item.ratingSum - prev + stars) else (item.ratingSum + stars)
                        val avg = kotlin.math.round((newSum.toDouble() / newCount.toDouble()) * 100.0) / 100.0
                        item.copy(averageRating = avg, ratingCount = newCount, ratingSum = newSum)
                    } else item
                }
            }
            emitToast("Rated \"$stars ★\" (Preview)")
            return
        }
        viewModelScope.launch {
            repository.submitTrackRating(track, stars)
                .onSuccess { newAvg ->
                    val formatted = String.format(java.util.Locale.US, "%.1f", newAvg)
                    emitToast("Rated $stars ★ — Track rating updated to ★ $formatted")
                }
                .onFailure { emitToast(it.localizedMessage ?: "Could not submit rating.", isError = true) }
        }
    }

    fun toggleFollow(creatorId: String, currentlyFollowing: Boolean) {
        if (creatorId == currentUserId) {
            emitToast("You cannot follow your own creator profile.", isError = true)
            return
        }
        if (NexaSamplePreviewHelper.isSampleCreatorId(creatorId)) {
            val nowFollowing = !currentlyFollowing
            _sampleFollowedIds.update { if (nowFollowing) it + creatorId else it - creatorId }
            emitToast(if (nowFollowing) "Subscribed to sample channel (Preview)" else "Unsubscribed from sample channel (Preview)")
            return
        }
        viewModelScope.launch {
            repository.toggleFollowCreator(creatorId, currentlyFollowing)
                .onSuccess { following ->
                    emitToast(if (following) "Following creator" else "Unfollowed creator")
                    loadCreatorProfile(creatorId)
                }
                .onFailure { emitToast(it.localizedMessage ?: "Follow action failed.", isError = true) }
        }
    }

    fun createPlaylist(name: String, description: String, onCreated: () -> Unit = {}) {
        viewModelScope.launch {
            repository.createPlaylist(name, description)
                .onSuccess {
                    emitToast("Playlist \"$name\" created.")
                    onCreated()
                }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to create playlist.", isError = true) }
        }
    }

    fun addTrackToPlaylist(playlist: UserPlaylist, track: MusicTrack) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlist, track.id)
                .onSuccess { emitToast("Added \"${track.title}\" to ${playlist.name}") }
                .onFailure { emitToast(it.localizedMessage ?: "Could not add track.", isError = true) }
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
                .onSuccess { emitToast("Playlist removed.") }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to remove playlist.", isError = true) }
        }
    }

    // --- COPYRIGHT REPORTS & ADMIN MODERATION ---

    fun submitCopyrightReport(
        track: MusicTrack,
        reason: ReportReason,
        details: String,
        onSubmitted: () -> Unit
    ) {
        if (track.isSamplePreview) {
            emitToast("Sample preview releases are local demos and cannot be reported.")
            onSubmitted()
            return
        }
        viewModelScope.launch {
            repository.submitCopyrightReport(track, reason, details)
                .onSuccess {
                    emitToast("Copyright report submitted to Nexa Moderation.")
                    onSubmitted()
                }
                .onFailure { emitToast(it.localizedMessage ?: "Report submission failed.", isError = true) }
        }
    }

    fun moderateTrack(trackId: String, status: TrackStatus) {
        viewModelScope.launch {
            repository.moderateTrackStatus(trackId, status)
                .onSuccess { emitToast("Track status updated to ${status.wire}.") }
                .onFailure { emitToast(it.localizedMessage ?: "Moderation action failed.", isError = true) }
        }
    }

    fun resolveReport(
        report: CopyrightReport,
        resolution: ReportStatus,
        notes: String,
        takedownTrack: Boolean,
        issueStrike: Boolean
    ) {
        viewModelScope.launch {
            repository.resolveCopyrightReport(report, resolution, notes, takedownTrack, issueStrike)
                .onSuccess { emitToast("Report marked ${resolution.wire}.") }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to resolve report.", isError = true) }
        }
    }

    fun setCreatorVerified(creatorId: String, verified: Boolean) {
        viewModelScope.launch {
            repository.setCreatorVerified(creatorId, verified)
                .onSuccess {
                    emitToast(if (verified) "Creator verified." else "Verification revoked.")
                    loadCreatorProfile(creatorId)
                }
                .onFailure { emitToast(it.localizedMessage ?: "Action failed.", isError = true) }
        }
    }

    fun setCreatorPayoutEligible(creatorId: String, eligible: Boolean) {
        viewModelScope.launch {
            repository.setCreatorPayoutEligible(creatorId, eligible)
                .onSuccess {
                    emitToast(if (eligible) "Creator monetization approved." else "Monetization eligibility revoked.")
                }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to update monetization status.", isError = true) }
        }
    }

    fun switchOwnRole(newRole: UserRole) {
        viewModelScope.launch {
            repository.updateOwnAccountRole(newRole)
                .onSuccess { emitToast("Account role updated to ${newRole.label}.") }
                .onFailure { emitToast(it.localizedMessage ?: "Could not update role.", isError = true) }
        }
    }

    fun submitCreatorAppeal(reason: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.submitCreatorAppeal(reason)
                .onSuccess {
                    emitToast("Strike appeal submitted to Nexa Moderation.")
                    onDone()
                }
                .onFailure { emitToast(it.localizedMessage ?: "Appeal submission failed.", isError = true) }
        }
    }

    fun resolveCreatorAppeal(creatorId: String, uphold: Boolean, notes: String) {
        viewModelScope.launch {
            repository.resolveCreatorAppeal(creatorId, uphold, notes)
                .onSuccess {
                    emitToast(if (uphold) "Appeal upheld & strike reduced." else "Appeal rejected.")
                }
                .onFailure { emitToast(it.localizedMessage ?: "Could not resolve appeal.", isError = true) }
        }
    }

    // --- FIREBASE AI LOGIC: AUDIO TRANSCRIPTION & LYRIA MUSIC GENERATION ---

    fun transcribeAudioUri(
        audioSourceUri: String,
        mimeType: String,
        languageHint: String = "",
        saveToTrackId: String? = null,
        applyToUploadWizard: Boolean = false
    ) {
        transcriptionJob?.cancel()
        transcriptionJob = viewModelScope.launch {
            _transcriptionState.value = TranscriptionState.Loading
            val bytesResult = AudioFileValidator.readAudioBytesForAi(appContext, audioSourceUri)
            val bytes = bytesResult.getOrElse { err ->
                val msg = err.localizedMessage ?: "Could not load audio bytes for transcription."
                _transcriptionState.value = TranscriptionState.Error(msg)
                emitToast(msg, isError = true)
                return@launch
            }

            aiService.transcribeAudioStream(bytes, mimeType, languageHint).collect { state ->
                _transcriptionState.value = state
                if (state is TranscriptionState.Success) {
                    if (applyToUploadWizard) {
                        _uploadState.update { it.copy(lyricsTranscript = state.text) }
                    }
                    if (!saveToTrackId.isNullOrBlank()) {
                        repository.saveTrackTranscript(saveToTrackId, state.text)
                            .onSuccess { emitToast("AI transcription saved to track.") }
                    } else {
                        emitToast("Audio transcription complete.")
                    }
                } else if (state is TranscriptionState.Error) {
                    emitToast(state.message, isError = true)
                }
            }
        }
    }

    fun resetTranscriptionState() {
        transcriptionJob?.cancel()
        _transcriptionState.value = TranscriptionState.Idle
    }

    fun generateAiMusic(
        prompt: String,
        genre: String,
        mood: String,
        mode: MusicGenMode
    ) {
        musicGenJob?.cancel()
        musicGenJob = viewModelScope.launch {
            _musicGenState.value = MusicGenerationState.Generating(mode)
            val result = aiService.generateMusic(
                context = appContext,
                promptText = prompt,
                genre = genre,
                mood = mood,
                mode = mode
            )
            result.onSuccess { generated ->
                _musicGenState.value = generated
                emitToast("Original AI track generated with ${mode.modelName}!")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Music generation failed."
                _musicGenState.value = MusicGenerationState.Error(msg)
                emitToast(msg, isError = true)
            }
        }
    }

    fun previewGeneratedAudio(generated: MusicGenerationState.Success) {
        val tempTrack = MusicTrack(
            id = "preview_${generated.audioFile.sha256Hash.take(12)}",
            userId = currentUserId,
            creatorUsername = "ai_lab",
            title = generated.audioFile.displayName,
            primaryArtist = authDisplayName.ifBlank { "Nexa AI Lab" },
            genre = "AI Studio",
            language = "Instrumental",
            status = TrackStatus.DRAFT.wire,
            rightsDeclared = true,
            audioSourceUri = generated.audioFile.localFileUri,
            audioFormat = AudioFormat.AI_LYRIA.wire,
            audioFileSizeBytes = generated.audioFile.sizeBytes,
            durationMs = generated.audioFile.durationMs,
            sha256Hash = generated.audioFile.sha256Hash,
            aiGenerated = true
        )
        audioEngine.playTrack(tempTrack)
    }

    fun stopPlaybackForSignOut() {
        audioEngine.clearQueue()
    }

    override fun onCleared() {
        super.onCleared()
        if (ownsAudioEngine) {
            audioEngine.release()
        }
    }

    companion object {
        fun provideFactory(
            appContext: Context,
            currentUserId: String,
            isGuestMode: Boolean,
            displayName: String,
            photoUrl: String?,
            sharedAudioEngine: NexaAudioEngine? = null
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val safeCtx = appContext.applicationContext
                val databaseId = safeCtx.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                NexaViewModel(
                    appContext = safeCtx,
                    repository = NexaRepository(db),
                    aiService = NexaAiService(),
                    currentUserId = currentUserId,
                    isGuestMode = isGuestMode,
                    authDisplayName = displayName,
                    authPhotoUrl = photoUrl,
                    sharedAudioEngine = sharedAudioEngine
                )
            }
        }
    }
}
