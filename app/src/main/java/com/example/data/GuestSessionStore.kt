package com.example.data

import android.content.Context
import com.example.model.RecentPlay
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Persistent local storage for Guest Mode sessions:
 * - Stores a resilient `guest_session_id` without requiring Firebase Anonymous Auth.
 * - Tracks local `recently_played` track IDs and listening counts so guests see their history
 *   immediately and seamlessly merge it into Firestore when they sign in with Google.
 */
class GuestSessionStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val guestSessionId: String = prefs.getString(KEY_SESSION_ID, null)?.takeIf { it.isNotBlank() }
        ?: "guest_${UUID.randomUUID().toString().replace("-", "").take(16)}".also { id ->
            prefs.edit().putString(KEY_SESSION_ID, id).apply()
        }

    private val _guestRecentPlays = MutableStateFlow(loadRecentPlays())
    val guestRecentPlays: StateFlow<List<RecentPlay>> = _guestRecentPlays.asStateFlow()

    fun recordGuestPlay(trackId: String, validated: Boolean = false, minutesDelta: Double = 0.0) {
        if (trackId.isBlank()) return
        val current = _guestRecentPlays.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.trackId == trackId }
        val now = Timestamp.now()
        val updated = if (existingIdx >= 0) {
            val prev = current.removeAt(existingIdx)
            prev.copy(
                playCount = prev.playCount + if (validated) 0L else 1L,
                validatedCount = prev.validatedCount + if (validated) 1L else 0L,
                totalMinutes = prev.totalMinutes + minutesDelta,
                updatedAt = now
            )
        } else {
            RecentPlay(
                id = trackId,
                userId = guestSessionId,
                trackId = trackId,
                playCount = 1L,
                validatedCount = if (validated) 1L else 0L,
                totalMinutes = minutesDelta,
                createdAt = now,
                updatedAt = now
            )
        }
        current.add(0, updated)
        val trimmed = current.take(40)
        _guestRecentPlays.value = trimmed
        saveRecentPlays(trimmed)
    }

    fun getPendingMergeEntries(): List<RecentPlay> = _guestRecentPlays.value

    fun clearAfterMerge() {
        _guestRecentPlays.value = emptyList()
        prefs.edit().remove(KEY_RECENT_PLAYS).apply()
    }

    private fun loadRecentPlays(): List<RecentPlay> {
        val raw = prefs.getString(KEY_RECENT_PLAYS, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(";").mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size < 4) return@mapNotNull null
            val trackId = parts[0].trim()
            if (trackId.isBlank()) return@mapNotNull null
            val plays = parts[1].toLongOrNull() ?: 1L
            val validated = parts[2].toLongOrNull() ?: 0L
            val minutes = parts[3].toDoubleOrNull() ?: 0.0
            val tsSec = parts.getOrNull(4)?.toLongOrNull() ?: (System.currentTimeMillis() / 1000L)
            RecentPlay(
                id = trackId,
                userId = guestSessionId,
                trackId = trackId,
                playCount = plays.coerceAtLeast(1L),
                validatedCount = validated.coerceAtLeast(0L),
                totalMinutes = minutes.coerceAtLeast(0.0),
                createdAt = Timestamp(tsSec, 0),
                updatedAt = Timestamp(tsSec, 0)
            )
        }
    }

    private fun saveRecentPlays(items: List<RecentPlay>) {
        val encoded = items.joinToString(";") { item ->
            val safeId = item.trackId.replace("|", "").replace(";", "")
            val sec = item.updatedAt?.seconds ?: (System.currentTimeMillis() / 1000L)
            "$safeId|${item.playCount}|${item.validatedCount}|${item.totalMinutes}|$sec"
        }
        prefs.edit().putString(KEY_RECENT_PLAYS, encoded).apply()
    }

    companion object {
        private const val PREFS_NAME = "nexa_guest_session_prefs"
        private const val KEY_SESSION_ID = "guest_session_id"
        private const val KEY_RECENT_PLAYS = "guest_recently_played_v1"
    }
}
