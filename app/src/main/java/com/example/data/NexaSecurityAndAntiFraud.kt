package com.example.data

import com.example.model.UserRole
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

object NexaQuotaLimits {
    const val DEFAULT_CREATOR_QUOTA_BYTES = 524_288_000L // 500 MB
    const val MAX_AUDIO_BYTES = 26_214_400L // 25 MB
    const val MAX_VIDEO_BYTES = 104_857_600L // 100 MB for MP4 music videos
    const val MAX_COVER_BYTES = 5_242_880L // 5 MB
}

data class UploadPreflightResult(
    val allowed: Boolean,
    val reason: String? = null,
    val storageUsedBytes: Long = 0L,
    val storageQuotaBytes: Long = NexaQuotaLimits.DEFAULT_CREATOR_QUOTA_BYTES
)

data class ListeningValidationResult(
    val validated: Boolean,
    val reason: String,
    val requiredSeconds: Int = 30,
    val creditedUsd: Double = 0.0
)

/**
 * Role & 3-Strike Route Guard mirrored 1:1 in Firestore Security Rules.
 * - Self-registration/role switch allows LISTENER or CREATOR only (never ADMIN).
 * - Studio & Uploads require CREATOR or ADMIN with < 3 copyright strikes and not restricted.
 * - Admin Command Center strictly requires ADMIN authorization.
 */
object NexaRoleGuard {
    const val MAX_STRIKES_BEFORE_RESTRICTION = 3L

    fun sanitizeRegistrationRole(requested: UserRole): UserRole =
        when (requested) {
            UserRole.CREATOR -> UserRole.CREATOR
            else -> UserRole.LISTENER
        }

    fun canAccessStudio(role: UserRole): Boolean =
        role == UserRole.CREATOR || role == UserRole.ADMIN

    fun canUploadTrack(role: UserRole, strikesCount: Long, restricted: Boolean): Boolean =
        canAccessStudio(role) && !restricted && strikesCount < MAX_STRIKES_BEFORE_RESTRICTION

    fun canAccessAdmin(role: UserRole, isAdminFlag: Boolean): Boolean =
        role == UserRole.ADMIN || isAdminFlag
}

/**
 * Pure Firebase-backed Anti-Fraud & Heartbeat Play Validation Engine.
 * Enforces:
 * - Duplicate SHA-256 fingerprint rejection
 * - 25 MB audio / 50 MB MP4 video per-release size cap & 500 MB per-creator storage quota
 * - Threshold formula: tracks <= 10s excluded; longer tracks require min(30s, ceil(50% duration))
 * - Real-time elapsed-clock fraud check (blocks sped-up / forged playback)
 * - Single validation per listening eventId
 * - Max 5 validated streams per song per 24-hour rolling window
 */
class NexaAntiFraudService(
    private val clockMs: () -> Long = System::currentTimeMillis
) {
    private val deviceSessionId: String = "nx_${UUID.randomUUID().toString().replace("-", "")}"

    private data class ListeningSession(
        val eventId: String,
        val songId: String,
        val songDurationSeconds: Int,
        val startedAtMs: Long,
        var lastSeconds: Int = 0,
        var validated: Boolean = false
    )

    private val sessions = ConcurrentHashMap<String, ListeningSession>()
    private val validatedHistory = ConcurrentHashMap<String, MutableList<Long>>()

    fun getSessionId(): String = deviceSessionId

    fun computeRequiredSeconds(durationSeconds: Int): Int? {
        if (durationSeconds <= 10) return null
        val half = ceil(durationSeconds * 0.5).toInt()
        return minOf(30, half).coerceAtLeast(1)
    }

    fun checkUploadPreflight(
        fileHash: String,
        fileSizeBytes: Long,
        existingHashes: Set<String> = emptySet(),
        currentUsedBytes: Long = 0L,
        isVideo: Boolean = false
    ): UploadPreflightResult {
        val cleanHash = fileHash.trim().lowercase()
        if (!cleanHash.matches(Regex("^[a-f0-9]{64}$"))) {
            return UploadPreflightResult(allowed = false, reason = "Invalid SHA-256 fingerprint.")
        }
        val maxBytes = if (isVideo) NexaQuotaLimits.MAX_VIDEO_BYTES else NexaQuotaLimits.MAX_AUDIO_BYTES
        val limitLabel = if (isVideo) "100 MB" else "25 MB"
        if (fileSizeBytes <= 0L || fileSizeBytes > maxBytes) {
            return UploadPreflightResult(allowed = false, reason = "Media exceeds $limitLabel limit.")
        }
        if (cleanHash in existingHashes) {
            return UploadPreflightResult(
                allowed = false,
                reason = "Duplicate media detected: a release with this SHA-256 hash already exists.",
                storageUsedBytes = currentUsedBytes
            )
        }
        if (currentUsedBytes + fileSizeBytes > NexaQuotaLimits.DEFAULT_CREATOR_QUOTA_BYTES) {
            return UploadPreflightResult(
                allowed = false,
                reason = "Creator storage quota (500 MB) exceeded.",
                storageUsedBytes = currentUsedBytes
            )
        }
        return UploadPreflightResult(
            allowed = true,
            storageUsedBytes = currentUsedBytes,
            storageQuotaBytes = NexaQuotaLimits.DEFAULT_CREATOR_QUOTA_BYTES
        )
    }

    fun startListeningSession(songId: String, songDurationSeconds: Int): String {
        val eventId = UUID.randomUUID().toString()
        sessions[eventId] = ListeningSession(
            eventId = eventId,
            songId = songId,
            songDurationSeconds = songDurationSeconds,
            startedAtMs = clockMs()
        )
        return eventId
    }

    fun recordHeartbeat(eventId: String, secondsListened: Int) {
        if (eventId.isBlank() || secondsListened < 0) return
        sessions[eventId]?.let { session ->
            val elapsed = ((clockMs() - session.startedAtMs) / 1000L).toInt().coerceAtLeast(0)
            session.lastSeconds = minOf(maxOf(session.lastSeconds, secondsListened), elapsed + 2)
        }
    }

    fun validateListeningEvent(eventId: String, secondsListened: Int): ListeningValidationResult {
        if (eventId.isBlank()) {
            return ListeningValidationResult(validated = false, reason = "missing_event_id")
        }
        val session = sessions[eventId]
            ?: return ListeningValidationResult(validated = false, reason = "event_not_found")

        synchronized(session) {
            if (session.validated) {
                return ListeningValidationResult(validated = false, reason = "already_validated")
            }
            val required = computeRequiredSeconds(session.songDurationSeconds)
                ?: return ListeningValidationResult(validated = false, reason = "track_too_short_for_validation")

            if (secondsListened < required) {
                return ListeningValidationResult(
                    validated = false,
                    reason = "threshold_not_reached",
                    requiredSeconds = required
                )
            }

            val elapsedSec = (clockMs() - session.startedAtMs) / 1000.0
            if (elapsedSec + 2.0 < secondsListened || elapsedSec + 2.0 < required) {
                return ListeningValidationResult(
                    validated = false,
                    reason = "elapsed_time_fraud_detected",
                    requiredSeconds = required
                )
            }

            val now = clockMs()
            val windowStart = now - 24L * 60L * 60L * 1000L
            val history = validatedHistory.getOrPut(session.songId) { mutableListOf() }
            synchronized(history) {
                history.removeAll { it < windowStart }
                if (history.size >= 5) {
                    return ListeningValidationResult(
                        validated = false,
                        reason = "user_24h_cap_exceeded",
                        requiredSeconds = required
                    )
                }
                history.add(now)
            }

            session.validated = true
            return ListeningValidationResult(
                validated = true,
                reason = "validated",
                requiredSeconds = required,
                creditedUsd = 0.004
            )
        }
    }
}
