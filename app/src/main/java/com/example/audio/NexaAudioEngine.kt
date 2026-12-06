package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.util.Log
import android.view.Surface
import com.example.data.ResolvedStreamSource
import com.example.model.MusicTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.ceil

private const val TAG = "NexaAudioEngine"
private const val VALIDATED_PLAY_CAP_SECONDS = 30
private const val MIN_VALIDATABLE_DURATION_SECONDS = 11
private const val HEARTBEAT_INTERVAL_SECONDS = 10

enum class RepeatMode {
    OFF, ALL, ONE
}

enum class PlayerViewMode {
    SONG, VIDEO
}

data class PlayerState(
    val currentTrack: MusicTrack? = null,
    val queue: List<MusicTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPercent: Int = 0,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val viewMode: PlayerViewMode = PlayerViewMode.SONG,
    val playbackSpeed: Float = 1.0f,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val byteRange206Active: Boolean = false,
    val activeListeningEventId: String? = null,
    val streamValidated: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Native Android Audio & Video Engine with MediaSession lock-screen/Bluetooth controls,
 * PARTIAL_WAKE_LOCK + mediaPlayback Foreground Service battery protection,
 * seamless Song | Video Surface switching, playback speed (1x/1.25x/1.5x/2x),
 * HTTP 206 Partial Content Byte-Range streaming support, and Anti-Fraud Heartbeat Validation.
 */
class NexaAudioEngine(
    private val context: Context,
    @Volatile private var resolveStreamSource: suspend (MusicTrack) -> Result<ResolvedStreamSource>,
    @Volatile private var onStartListeningSession: suspend (MusicTrack, Int) -> Result<String>,
    @Volatile private var onListeningHeartbeat: suspend (String, Int) -> Unit,
    @Volatile private var onValidateListeningEvent: suspend (MusicTrack, String, Int) -> Result<Boolean>
) {
    /**
     * Rebinds repository callbacks when upgrading seamlessly from Guest Mode to Google Sign-In
     * without interrupting the currently playing song/video or active playback queue.
     */
    fun rebindSessionCallbacks(
        resolveStreamSource: suspend (MusicTrack) -> Result<ResolvedStreamSource>,
        onStartListeningSession: suspend (MusicTrack, Int) -> Result<String>,
        onListeningHeartbeat: suspend (String, Int) -> Unit,
        onValidateListeningEvent: suspend (MusicTrack, String, Int) -> Result<Boolean>
    ) {
        this.resolveStreamSource = resolveStreamSource
        this.onStartListeningSession = onStartListeningSession
        this.onListeningHeartbeat = onListeningHeartbeat
        this.onValidateListeningEvent = onValidateListeningEvent
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var mediaPlayer: MediaPlayer? = null
    @Volatile
    private var attachedSurface: Surface? = null
    private var prepareJob: Job? = null
    private var progressJob: Job? = null
    private var accumulatedListenMs: Long = 0L
    private var lastHeartbeatSecond: Int = 0
    private var activeEventId: String? = null
    private var validationInFlight: Boolean = false
    private var validatedForCurrentTrack: Boolean = false
    private var lastTickMs: Long = 0L

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val mediaSession: MediaSession = MediaSession(context, "NexaMusicSession").apply {
        setCallback(object : MediaSession.Callback() {
            override fun onPlay() = resume()
            override fun onPause() = pause()
            override fun onSkipToNext() = playNext()
            override fun onSkipToPrevious() = playPrevious()
            override fun onSeekTo(pos: Long) = seekTo(pos)
            override fun onStop() = pause()
        })
        isActive = true
    }

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pause()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> applyVolume(0.25f)
            AudioManager.AUDIOFOCUS_GAIN -> applyVolume(if (_state.value.isMuted) 0f else _state.value.volume)
        }
    }

    fun playTrack(track: MusicTrack, queueContext: List<MusicTrack> = listOf(track)) {
        val list = if (queueContext.any { it.id == track.id }) queueContext else listOf(track) + queueContext
        val index = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        _state.update {
            it.copy(
                queue = list,
                currentIndex = index,
                currentTrack = list[index],
                errorMessage = null
            )
        }
        prepareAndStart(list[index])
    }

    fun playQueue(tracks: List<MusicTrack>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        _state.update {
            it.copy(
                queue = tracks,
                currentIndex = safeIdx,
                currentTrack = tracks[safeIdx],
                errorMessage = null
            )
        }
        prepareAndStart(tracks[safeIdx])
    }

    fun addToQueue(track: MusicTrack) {
        _state.update { current ->
            if (current.queue.any { it.id == track.id }) return@update current
            current.copy(queue = current.queue + track)
        }
    }

    fun removeFromQueue(index: Int) {
        val current = _state.value
        if (index !in current.queue.indices) return
        val newQueue = current.queue.toMutableList().apply { removeAt(index) }
        if (newQueue.isEmpty()) {
            clearQueue()
            return
        }
        val newIndex = when {
            index < current.currentIndex -> current.currentIndex - 1
            index == current.currentIndex -> {
                val nextIdx = index.coerceAtMost(newQueue.lastIndex)
                _state.update { it.copy(queue = newQueue, currentIndex = nextIdx, currentTrack = newQueue[nextIdx]) }
                prepareAndStart(newQueue[nextIdx])
                return
            }
            else -> current.currentIndex
        }
        _state.update { it.copy(queue = newQueue, currentIndex = newIndex) }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val current = _state.value
        if (fromIndex !in current.queue.indices || toIndex !in current.queue.indices || fromIndex == toIndex) return
        val mutable = current.queue.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        val activeId = current.currentTrack?.id
        val newIdx = mutable.indexOfFirst { it.id == activeId }.coerceAtLeast(0)
        _state.update { it.copy(queue = mutable, currentIndex = newIdx) }
    }

    fun clearQueue() {
        releasePlayerOnly()
        _state.update {
            it.copy(
                currentTrack = null,
                queue = emptyList(),
                currentIndex = -1,
                isPlaying = false,
                isBuffering = false,
                positionMs = 0L,
                durationMs = 0L,
                bufferedPercent = 0,
                byteRange206Active = false,
                activeListeningEventId = null,
                streamValidated = false,
                errorMessage = null
            )
        }
        updateMediaSessionState(PlaybackState.STATE_STOPPED, 0L)
        NexaMediaPlaybackService.stopPlaybackNotification(context)
    }

    fun togglePlayPause() {
        val current = _state.value
        if (current.currentTrack == null) return
        if (current.isPlaying) {
            pause()
        } else {
            if (mediaPlayer == null) {
                prepareAndStart(current.currentTrack)
            } else {
                resume()
            }
        }
    }

    fun resume() {
        val mp = mediaPlayer ?: return
        try {
            requestAudioFocus()
            mp.start()
            applyPlaybackSpeed(_state.value.playbackSpeed)
            lastTickMs = System.currentTimeMillis()
            _state.update { it.copy(isPlaying = true, errorMessage = null) }
            updateMediaSessionState(PlaybackState.STATE_PLAYING, mp.currentPosition.toLong())
            _state.value.currentTrack?.let { t ->
                NexaMediaPlaybackService.updatePlaybackNotification(context, t.title, t.primaryArtist, true)
            }
            startProgressTicker()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to resume playback", e)
            _state.update { it.copy(isPlaying = false, errorMessage = "Playback failed to resume.") }
        }
    }

    fun pause() {
        try {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) {
                    mp.pause()
                }
                updateMediaSessionState(PlaybackState.STATE_PAUSED, mp.currentPosition.toLong())
            }
        } catch (_: Exception) {
        }
        progressJob?.cancel()
        _state.update { it.copy(isPlaying = false) }
        _state.value.currentTrack?.let { t ->
            NexaMediaPlaybackService.updatePlaybackNotification(context, t.title, t.primaryArtist, false)
        }
    }

    fun seekTo(positionMs: Long) {
        val mp = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
        try {
            mp.seekTo(clamped.toInt())
            _state.update { it.copy(positionMs = clamped) }
            updateMediaSessionState(
                if (_state.value.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                clamped
            )
        } catch (_: Exception) {
        }
    }

    fun skipBy(deltaMs: Long) {
        val currentPos = _state.value.positionMs
        seekTo(currentPos + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _state.update { it.copy(playbackSpeed = clamped) }
        applyPlaybackSpeed(clamped)
    }

    private fun applyPlaybackSpeed(speed: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val mp = mediaPlayer ?: return
                val wasPlaying = mp.isPlaying
                mp.playbackParams = mp.playbackParams.setSpeed(speed)
                if (!wasPlaying && mp.isPlaying) {
                    mp.pause()
                }
            } catch (_: Exception) {
            }
        }
    }

    fun playNext() {
        val current = _state.value
        if (current.queue.isEmpty()) return
        val nextIndex = when {
            current.repeatMode == RepeatMode.ONE -> current.currentIndex.coerceAtLeast(0)
            current.shuffleEnabled && current.queue.size > 1 -> {
                val candidates = current.queue.indices.filter { it != current.currentIndex }
                candidates.random()
            }
            current.currentIndex + 1 < current.queue.size -> current.currentIndex + 1
            current.repeatMode == RepeatMode.ALL -> 0
            else -> {
                pause()
                seekTo(0L)
                return
            }
        }
        val nextTrack = current.queue[nextIndex]
        _state.update { it.copy(currentIndex = nextIndex, currentTrack = nextTrack, errorMessage = null) }
        prepareAndStart(nextTrack)
    }

    fun playPrevious() {
        val current = _state.value
        if (current.queue.isEmpty()) return
        if (current.positionMs > 3000L) {
            seekTo(0L)
            return
        }
        val prevIndex = when {
            current.currentIndex > 0 -> current.currentIndex - 1
            current.repeatMode == RepeatMode.ALL -> current.queue.lastIndex
            else -> 0
        }
        val prevTrack = current.queue[prevIndex]
        _state.update { it.copy(currentIndex = prevIndex, currentTrack = prevTrack, errorMessage = null) }
        prepareAndStart(prevTrack)
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _state.update { it.copy(volume = clamped, isMuted = clamped == 0f) }
        applyVolume(clamped)
    }

    fun toggleMute() {
        val current = _state.value
        val nextMuted = !current.isMuted
        _state.update { it.copy(isMuted = nextMuted) }
        applyVolume(if (nextMuted) 0f else current.volume)
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _state.update {
            val next = when (it.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            it.copy(repeatMode = next)
        }
    }

    fun setViewMode(mode: PlayerViewMode) {
        _state.update { it.copy(viewMode = mode) }
        try {
            mediaPlayer?.setSurface(if (mode == PlayerViewMode.VIDEO) attachedSurface else null)
        } catch (_: Exception) {
        }
    }

    fun attachVideoSurface(surface: Surface?) {
        attachedSurface = surface
        try {
            if (_state.value.viewMode == PlayerViewMode.VIDEO) {
                mediaPlayer?.setSurface(surface)
            } else {
                mediaPlayer?.setSurface(null)
            }
        } catch (_: Exception) {
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun prepareAndStart(track: MusicTrack) {
        releasePlayerOnly()
        accumulatedListenMs = 0L
        lastHeartbeatSecond = 0
        activeEventId = null
        validationInFlight = false
        validatedForCurrentTrack = false

        val rawSource = track.storagePath.ifBlank { track.audioSourceUri }
        if (rawSource.isBlank()) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "Audio source is missing for \"${track.title}\"."
                )
            }
            return
        }

        val defaultMode = if (track.isVideo) PlayerViewMode.VIDEO else PlayerViewMode.SONG
        _state.update {
            it.copy(
                isBuffering = true,
                isPlaying = false,
                positionMs = 0L,
                durationMs = track.durationMs,
                bufferedPercent = 0,
                viewMode = defaultMode,
                videoWidth = 0,
                videoHeight = 0,
                byteRange206Active = false,
                activeListeningEventId = null,
                streamValidated = false,
                errorMessage = null
            )
        }
        updateMediaMetadata(track)
        updateMediaSessionState(PlaybackState.STATE_BUFFERING, 0L)

        prepareJob = scope.launch {
            val resolved = resolveStreamSource(track).getOrElse { err ->
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = err.localizedMessage ?: "Failed to resolve audio stream."
                    )
                }
                return@launch
            }

            val parsedUri = Uri.parse(resolved.url)
            if (parsedUri.scheme == "file") {
                val f = File(parsedUri.path ?: "")
                if (!f.exists()) {
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            errorMessage = "Local audio file for \"${track.title}\" is unavailable on this device."
                        )
                    }
                    return@launch
                }
            }

            _state.update {
                it.copy(
                    bufferedPercent = if (parsedUri.scheme == "file") 100 else 0,
                    byteRange206Active = resolved.supportsByteRange206 && parsedUri.scheme == "https"
                )
            }

            try {
                val mp = MediaPlayer().apply {
                    setWakeMode(context.applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    if (resolved.headers.isNotEmpty() && (parsedUri.scheme == "https" || parsedUri.scheme == "http")) {
                        // Android MediaPlayer sends Range: bytes= headers automatically over HTTP(S) for 206 seeking
                        setDataSource(context, parsedUri, resolved.headers)
                    } else {
                        setDataSource(context, parsedUri)
                    }
                    setOnBufferingUpdateListener { _, percent ->
                        _state.update { it.copy(bufferedPercent = percent.coerceIn(0, 100)) }
                    }
                    setOnInfoListener { _, what, _ ->
                        when (what) {
                            MediaPlayer.MEDIA_INFO_BUFFERING_START -> _state.update { it.copy(isBuffering = true) }
                            MediaPlayer.MEDIA_INFO_BUFFERING_END -> _state.update { it.copy(isBuffering = false) }
                        }
                        false
                    }
                    setOnVideoSizeChangedListener { _, width, height ->
                        if (width > 0 && height > 0) {
                            _state.update { it.copy(videoWidth = width, videoHeight = height) }
                        }
                    }
                    if (_state.value.viewMode == PlayerViewMode.VIDEO) {
                        attachedSurface?.let { setSurface(it) }
                    }
                    setOnPreparedListener { prepared ->
                        requestAudioFocus()
                        if (_state.value.viewMode == PlayerViewMode.VIDEO) {
                            try {
                                attachedSurface?.let { prepared.setSurface(it) }
                            } catch (_: Exception) {
                            }
                        }
                        val effectiveVol = if (_state.value.isMuted) 0f else _state.value.volume
                        prepared.setVolume(effectiveVol, effectiveVol)
                        val realDurationMs = prepared.duration.toLong().takeIf { it > 0 } ?: track.durationMs
                        prepared.start()
                        if (_state.value.playbackSpeed != 1.0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            try {
                                prepared.playbackParams = prepared.playbackParams.setSpeed(_state.value.playbackSpeed)
                            } catch (_: Exception) {
                            }
                        }
                        lastTickMs = System.currentTimeMillis()
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = true,
                                durationMs = realDurationMs,
                                bufferedPercent = if (parsedUri.scheme == "file") 100 else it.bufferedPercent
                            )
                        }
                        updateMediaMetadata(track.copy(durationMs = realDurationMs))
                        updateMediaSessionState(PlaybackState.STATE_PLAYING, 0L)
                        NexaMediaPlaybackService.updatePlaybackNotification(context, track.title, track.primaryArtist, true)

                        val durationSeconds = (realDurationMs / 1000L).toInt().coerceAtLeast(1)
                        scope.launch {
                            onStartListeningSession(track, durationSeconds).onSuccess { eventId ->
                                if (_state.value.currentTrack?.id == track.id) {
                                    activeEventId = eventId
                                    _state.update { it.copy(activeListeningEventId = eventId) }
                                }
                            }
                        }
                        startProgressTicker()
                    }
                    setOnCompletionListener {
                        val activeTrack = _state.value.currentTrack
                        val eventId = activeEventId
                        val durationSec = (_state.value.durationMs / 1000L).toInt()
                        val listenedSec = (accumulatedListenMs / 1000L).toInt()
                        val requiredSec = computeValidationThresholdSeconds(durationSec)

                        if (activeTrack != null && eventId != null && requiredSec != null &&
                            !validatedForCurrentTrack && !validationInFlight && listenedSec >= requiredSec
                        ) {
                            triggerValidationRpc(activeTrack, eventId, listenedSec)
                        }
                        if (_state.value.repeatMode == RepeatMode.ONE && activeTrack != null) {
                            prepareAndStart(activeTrack)
                        } else {
                            playNext()
                        }
                    }
                    setOnErrorListener { _, what, extra ->
                        Log.e(TAG, "MediaPlayer error what=$what extra=$extra for ${track.title}")
                        _state.update {
                            it.copy(
                                isPlaying = false,
                                isBuffering = false,
                                errorMessage = "Audio stream could not be played (code $what)."
                            )
                        }
                        updateMediaSessionState(PlaybackState.STATE_ERROR, 0L)
                        true
                    }
                    prepareAsync()
                }
                mediaPlayer = mp
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize MediaPlayer", e)
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = e.localizedMessage ?: "Failed to load audio stream."
                    )
                }
            }
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null && _state.value.isPlaying) {
                    val now = System.currentTimeMillis()
                    val delta = (now - lastTickMs).coerceIn(0L, 1500L)
                    lastTickMs = now
                    accumulatedListenMs += delta

                    val pos = try { mp.currentPosition.toLong() } catch (_: Exception) { _state.value.positionMs }
                    _state.update { it.copy(positionMs = pos) }

                    val listenedSec = (accumulatedListenMs / 1000L).toInt()
                    val eventId = activeEventId

                    // Send server heartbeat every 10 continuous seconds
                    if (eventId != null && listenedSec - lastHeartbeatSecond >= HEARTBEAT_INTERVAL_SECONDS) {
                        lastHeartbeatSecond = listenedSec
                        launch { onListeningHeartbeat(eventId, listenedSec) }
                    }

                    // Server-Side Anti-Fraud Validation Trigger:
                    // 30 continuous seconds OR 50% of song duration (whichever is shorter, for tracks > 10s)
                    val track = _state.value.currentTrack
                    val durationSec = (_state.value.durationMs / 1000L).toInt()
                    val requiredSec = computeValidationThresholdSeconds(durationSec)

                    if (track != null && eventId != null && requiredSec != null &&
                        !validatedForCurrentTrack && !validationInFlight && listenedSec >= requiredSec
                    ) {
                        triggerValidationRpc(track, eventId, listenedSec)
                    }
                }
                delay(400L)
            }
        }
    }

    private fun triggerValidationRpc(track: MusicTrack, eventId: String, listenedSeconds: Int) {
        validationInFlight = true
        scope.launch {
            val result = onValidateListeningEvent(track, eventId, listenedSeconds)
            validationInFlight = false
            if (result.getOrDefault(false)) {
                validatedForCurrentTrack = true
                if (_state.value.currentTrack?.id == track.id) {
                    _state.update { it.copy(streamValidated = true) }
                }
            }
        }
    }

    private fun computeValidationThresholdSeconds(durationSeconds: Int): Int? {
        if (durationSeconds < MIN_VALIDATABLE_DURATION_SECONDS) return null
        val fiftyPercent = ceil(durationSeconds * 0.5).toInt()
        return minOf(VALIDATED_PLAY_CAP_SECONDS, fiftyPercent).coerceAtLeast(1)
    }

    private fun applyVolume(vol: Float) {
        try {
            mediaPlayer?.setVolume(vol, vol)
        } catch (_: Exception) {
        }
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(audioFocusChangeListener)
                .build()
            audioManager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
    }

    private fun updateMediaMetadata(track: MusicTrack) {
        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, track.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, track.primaryArtist)
            .putString(MediaMetadata.METADATA_KEY_GENRE, track.genre)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, track.durationMs)
            .build()
        mediaSession.setMetadata(metadata)
    }

    private fun updateMediaSessionState(stateCode: Int, positionMs: Long) {
        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_SEEK_TO or
            PlaybackState.ACTION_STOP
        val playbackState = PlaybackState.Builder()
            .setActions(actions)
            .setState(stateCode, positionMs, if (stateCode == PlaybackState.STATE_PLAYING) 1f else 0f)
            .build()
        mediaSession.setPlaybackState(playbackState)
    }

    private fun releasePlayerOnly() {
        prepareJob?.cancel()
        prepareJob = null
        progressJob?.cancel()
        progressJob = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    fun release() {
        releasePlayerOnly()
        mediaSession.isActive = false
        mediaSession.release()
        scope.cancel()
    }
}
