package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TrackStatus(val wire: String) {
    DRAFT("DRAFT"),
    PUBLISHED("PUBLISHED"),
    UNDER_REVIEW("UNDER_REVIEW"),
    REMOVED("REMOVED");

    companion object {
        fun fromWire(raw: String?): TrackStatus =
            entries.firstOrNull { it.wire == raw } ?: DRAFT
    }
}

enum class MediaType(val wire: String, val label: String) {
    AUDIO("AUDIO", "Audio Song"),
    VIDEO("VIDEO", "Music Video");

    companion object {
        fun fromWire(raw: String?): MediaType =
            entries.firstOrNull { it.wire.equals(raw?.trim(), ignoreCase = true) } ?: AUDIO
    }
}

enum class AudioFormat(val wire: String, val mimeType: String) {
    MP3("MP3", "audio/mpeg"),
    WAV("WAV", "audio/wav"),
    AAC("AAC", "audio/aac"),
    M4A("M4A", "audio/mp4"),
    MP4("MP4", "video/mp4"),
    AI_LYRIA("AI_LYRIA", "audio/wav");

    companion object {
        fun fromWire(raw: String?): AudioFormat =
            entries.firstOrNull { it.wire == raw } ?: MP3
    }
}

enum class ReportReason(val wire: String, val label: String) {
    COPYRIGHT_INFRINGEMENT("COPYRIGHT_INFRINGEMENT", "Copyright Infringement"),
    UNAUTHORIZED_SAMPLE("UNAUTHORIZED_SAMPLE", "Unauthorized Sample"),
    IMPERSONATION("IMPERSONATION", "Artist Impersonation"),
    OTHER("OTHER", "Other Rights Violation");

    companion object {
        fun fromWire(raw: String?): ReportReason =
            entries.firstOrNull { it.wire == raw } ?: OTHER
    }
}

enum class UserRole(val wire: String, val label: String) {
    LISTENER("LISTENER", "Listener"),
    CREATOR("CREATOR", "Creator"),
    ADMIN("ADMIN", "Admin");

    companion object {
        fun fromWire(raw: String?): UserRole =
            entries.firstOrNull { it.wire.equals(raw?.trim(), ignoreCase = true) } ?: CREATOR
    }
}

enum class AppealStatus(val wire: String, val label: String) {
    NONE("NONE", "No Appeal"),
    PENDING("PENDING", "Appeal Pending"),
    UNDER_REVIEW("UNDER_REVIEW", "Under Review"),
    UPHELD("UPHELD", "Appeal Upheld"),
    REJECTED("REJECTED", "Appeal Rejected");

    companion object {
        fun fromWire(raw: String?): AppealStatus =
            entries.firstOrNull { it.wire.equals(raw?.trim(), ignoreCase = true) } ?: NONE
    }
}

enum class ReportStatus(val wire: String) {
    OPEN("OPEN"),
    RESOLVED("RESOLVED"),
    DISMISSED("DISMISSED");

    companion object {
        fun fromWire(raw: String?): ReportStatus =
            entries.firstOrNull { it.wire == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class CreatorProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val handleLowercase: String = "",
    val displayName: String = "",
    val channelName: String = "",
    val bio: String = "",
    val avatarUrl: String = "",
    val avatarStoragePath: String = "",
    val bannerUrl: String = "",
    val bannerStoragePath: String = "",
    val socialLinks: String = "",
    val channelCreated: Boolean = false,
    val role: String = UserRole.CREATOR.wire,
    val verified: Boolean = false,
    val payoutEligible: Boolean = false,
    val restricted: Boolean = false,
    val appealStatus: String = AppealStatus.NONE.wire,
    val appealReason: String = "",
    val storageUsedBytes: Long = 0L,
    val followerCount: Long = 0L,
    val strikesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromWire(role)
    val parsedAppealStatus: AppealStatus get() = AppealStatus.fromWire(appealStatus)
    val effectiveChannelName: String get() = channelName.ifBlank { displayName.ifBlank { "Nexa Creator" } }
}

@Keep
@IgnoreExtraProperties
data class MusicTrack(
    @DocumentId val id: String = "",
    val userId: String = "",
    val creatorUsername: String = "",
    val channelAvatarUrl: String = "",
    val title: String = "",
    val primaryArtist: String = "",
    val featuringArtists: String = "",
    val lyricist: String = "",
    val composer: String = "",
    val description: String = "",
    val genre: String = "Electronic",
    val language: String = "English",
    val mediaType: String = MediaType.AUDIO.wire,
    val qualityTag: String = "HQ MP3 320kbps",
    val explicit: Boolean = false,
    val status: String = TrackStatus.DRAFT.wire,
    val moderationStatus: String = "approved",
    val rightsDeclared: Boolean = false,
    val audioSourceUri: String = "",
    val storagePath: String = "",
    val coverArtUri: String = "",
    val coverStoragePath: String = "",
    val audioFormat: String = AudioFormat.MP3.wire,
    val audioFileSizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val sha256Hash: String = "",
    val lyricsTranscript: String = "",
    val aiGenerated: Boolean = false,
    val rawPlays: Long = 0L,
    val validatedPlays: Long = 0L,
    val totalListenMinutes: Double = 0.0,
    val uniqueListenerCount: Long = 0L,
    val likeCount: Long = 0L,
    val averageRating: Double = 0.0,
    val ratingCount: Long = 0L,
    val ratingSum: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: TrackStatus get() = TrackStatus.fromWire(status)
    val parsedFormat: AudioFormat get() = AudioFormat.fromWire(audioFormat)
    val parsedMediaType: MediaType
        get() = if (parsedFormat == AudioFormat.MP4) MediaType.VIDEO else MediaType.fromWire(mediaType)
    val isVideo: Boolean get() = parsedMediaType == MediaType.VIDEO || parsedFormat == AudioFormat.MP4
    val isSamplePreview: Boolean get() = id.startsWith("sample_preview_")
    val formattedRating: String
        get() = if (ratingCount > 0L) String.format(java.util.Locale.US, "%.1f", averageRating) else ""
    val shortBadgeLabel: String
        get() = when {
            isVideo -> if (qualityTag.contains("4K", ignoreCase = true)) "4K MP4" else "HD MP4"
            parsedFormat == AudioFormat.WAV -> "WAV HD"
            parsedFormat == AudioFormat.AI_LYRIA -> "AI HQ"
            else -> "HQ ${parsedFormat.wire}"
        }
    val isPublishedAndApproved: Boolean
        get() = parsedStatus == TrackStatus.PUBLISHED && moderationStatus.equals("approved", ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class UserPlaylist(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val trackIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LikedTrack(
    @DocumentId val id: String = "",
    val userId: String = "",
    val trackId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TrackRating(
    @DocumentId val id: String = "",
    val userId: String = "",
    val trackId: String = "",
    val stars: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RecentPlay(
    @DocumentId val id: String = "",
    val userId: String = "",
    val trackId: String = "",
    val playCount: Long = 1L,
    val validatedCount: Long = 0L,
    val totalMinutes: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CreatorFollow(
    @DocumentId val id: String = "",
    val userId: String = "",
    val creatorId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TrackComment(
    @DocumentId val id: String = "",
    val trackId: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorAvatarUrl: String = "",
    val text: String = "",
    val creatorHearted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CopyrightReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val trackId: String = "",
    val trackTitle: String = "",
    val trackOwnerId: String = "",
    val reason: String = ReportReason.COPYRIGHT_INFRINGEMENT.wire,
    val details: String = "",
    val proofUrl: String = "",
    val status: String = ReportStatus.OPEN.wire,
    val adminNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedReason: ReportReason get() = ReportReason.fromWire(reason)
    val parsedStatus: ReportStatus get() = ReportStatus.fromWire(status)
}

@Keep
@IgnoreExtraProperties
data class ModerationAuditLog(
    @DocumentId val id: String = "",
    val adminId: String = "",
    val targetId: String = "",
    val actionType: String = "",
    val reasonCode: String = "POLICY_REVIEW",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RightsAuditLog(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val trackId: String = "",
    val sha256Hash: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class NotificationType(val wire: String) {
    TRACK_APPROVED("TRACK_APPROVED"),
    TRACK_RESTRICTED("TRACK_RESTRICTED"),
    TRACK_REMOVED("TRACK_REMOVED"),
    STRIKE_ISSUED("STRIKE_ISSUED"),
    APPEAL_UPHELD("APPEAL_UPHELD"),
    APPEAL_REJECTED("APPEAL_REJECTED"),
    MONETIZATION_APPROVED("MONETIZATION_APPROVED"),
    VERIFIED_BADGE("VERIFIED_BADGE");

    companion object {
        fun fromWire(raw: String?): NotificationType =
            entries.firstOrNull { it.wire == raw } ?: TRACK_APPROVED
    }
}

@Keep
@IgnoreExtraProperties
data class NexaNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = NotificationType.TRACK_APPROVED.wire,
    val title: String = "",
    val message: String = "",
    val targetId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedType: NotificationType get() = NotificationType.fromWire(type)
}

data class AdminOverviewMetrics(
    val totalProfiles: Int = 0,
    val creatorCount: Int = 0,
    val publishedTracks: Int = 0,
    val validatedPlays: Long = 0L,
    val pendingReviews: Int = 0,
    val openCopyrightReports: Int = 0,
    val restrictedCreators: Int = 0,
    val pendingAppeals: Int = 0
)

data class PayoutRequestRecord(
    val id: String,
    val amountUsd: Double,
    val currency: String = "USD",
    val payoutMethod: String,
    val status: String,
    val requestedAt: String
)

data class CreatorAnalyticsSummary(
    val totalTracks: Int = 0,
    val publishedTracks: Int = 0,
    val draftTracks: Int = 0,
    val rawPlays: Long = 0L,
    val validatedPlays: Long = 0L,
    val uniqueListeners: Long = 0L,
    val listeningMinutes: Double = 0.0,
    val estimatedEarningsUsd: Double = 0.0,
    val storageUsedBytes: Long = 0L,
    val storageQuotaBytes: Long = 524_288_000L,
    val payoutEligible: Boolean = false
)

object NexaCatalogOptions {
    val homeUnifiedFilters = listOf(
        "All", "Songs", "Videos", "Top Rated ⭐", "Electronic", "Hip-Hop", "Indie", "Pop"
    )
    val genres = listOf(
        "All", "Electronic", "Hip-Hop", "Indie", "Pop", "R&B",
        "Lo-Fi", "Synthwave", "Classical", "Afrobeats", "Acoustic", "Ambient"
    )
    val uploadGenres = genres.drop(1)
    val languages = listOf(
        "All", "English", "Hindi", "Spanish", "Punjabi", "Tamil",
        "Korean", "Japanese", "French", "Instrumental"
    )
    val uploadLanguages = languages.drop(1)

    val audioQualityOptions = listOf(
        "MP3 320kbps",
        "WAV Lossless",
        "AAC 256kbps",
        "M4A Studio HQ"
    )
    val videoQualityOptions = listOf(
        "1080p HD MP4",
        "4K UHD MP4",
        "720p HD MP4"
    )

    // Standard transparent creator payout benchmark per validated stream (>=30s)
    const val RATE_PER_VALIDATED_PLAY_USD = 0.004
}
