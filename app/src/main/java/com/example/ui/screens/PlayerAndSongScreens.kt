package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.ai.TranscriptionState
import com.example.audio.PlayerState
import com.example.audio.PlayerViewMode
import com.example.audio.RepeatMode
import com.example.model.MusicTrack
import com.example.model.ReportReason
import com.example.model.TrackComment
import com.example.model.UiState
import com.example.model.UserPlaylist
import com.example.ui.components.NexaChannelAvatar
import com.example.ui.components.NexaErrorCard
import com.example.ui.components.NexaTrackArtwork
import kotlinx.coroutines.delay
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatDuration
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.NexaBackground
import com.example.ui.theme.NexaBorder
import com.example.ui.theme.NexaError
import com.example.ui.theme.NexaPrimary
import com.example.ui.theme.NexaPrimaryGlow
import com.example.ui.theme.NexaSuccess
import com.example.ui.theme.NexaSurface
import com.example.ui.theme.NexaSurfaceElevated
import com.example.ui.theme.NexaSurfaceVariant
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextPrimary

@Composable
fun NexaVideoSurfaceView(
    onAttachSurface: (Surface?) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSurface by remember { mutableStateOf<Surface?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            onAttachSurface(null)
            activeSurface?.release()
            activeSurface = null
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                        val s = Surface(st)
                        activeSurface = s
                        onAttachSurface(s)
                    }
                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        onAttachSurface(null)
                        activeSurface?.release()
                        activeSurface = null
                        return true
                    }
                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        },
        modifier = modifier
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullScreenPlayerScreen(
    playerState: PlayerState,
    isLiked: Boolean,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onSkipBy: (Long) -> Unit = {},
    onSetPlaybackSpeed: (Float) -> Unit = {},
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectViewMode: (PlayerViewMode) -> Unit,
    onAttachVideoSurface: (Surface?) -> Unit,
    onToggleLike: (MusicTrack) -> Unit,
    onOpenSongDetail: (String) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onClearQueue: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var isLandscapeFullscreen by remember { mutableStateOf(false) }
    var skipFeedbackLabel by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(skipFeedbackLabel) {
        if (skipFeedbackLabel != null) {
            delay(850L)
            skipFeedbackLabel = null
        }
    }

    fun setLandscapeMode(enable: Boolean) {
        isLandscapeFullscreen = enable
        activity?.requestedOrientation = if (enable) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    BackHandler {
        if (isLandscapeFullscreen) {
            setLandscapeMode(false)
        } else {
            onClose()
        }
    }

    val track = playerState.currentTrack
    var showQueueSheet by remember { mutableStateOf(false) }
    var isDraggingSeek by remember { mutableStateOf(false) }
    var dragSeekFraction by remember { mutableFloatStateOf(0f) }
    val speedSteps = remember { listOf(1.0f, 1.25f, 1.5f, 2.0f) }

    val durationMs = playerState.durationMs.coerceAtLeast(1L)
    val sliderFraction = if (isDraggingSeek) {
        dragSeekFraction
    } else {
        (playerState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    // Dedicated Immersive Landscape Fullscreen Video Stage
    if (isLandscapeFullscreen && track != null && track.isVideo && playerState.viewMode == PlayerViewMode.VIDEO) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(track.id) {
                    detectTapGestures(
                        onDoubleTap = { offset ->
                            if (offset.x < size.width / 2f) {
                                onSkipBy(-10_000L)
                                skipFeedbackLabel = "-10s"
                            } else {
                                onSkipBy(10_000L)
                                skipFeedbackLabel = "+10s"
                            }
                        }
                    )
                }
        ) {
            NexaVideoSurfaceView(
                onAttachSurface = onAttachVideoSurface,
                modifier = Modifier.fillMaxSize()
            )
            skipFeedbackLabel?.let { label ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onTogglePlay) {
                    Icon(
                        imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                        tint = Color.White
                    )
                }
                Text(
                    text = "${track.title} • ${formatDuration(playerState.positionMs)} / ${formatDuration(durationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                )
                IconButton(
                    onClick = { setLandscapeMode(false) },
                    modifier = Modifier.testTag("player_exit_fullscreen_btn")
                ) {
                    Icon(Icons.Rounded.FullscreenExit, contentDescription = "Exit fullscreen", tint = Color.White)
                }
            }
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(NexaSurfaceElevated, NexaBackground, NexaBackground)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header with YouTube Music-Style `Song | Video` Pill Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_close_btn")
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize player", tint = NexaTextPrimary)
                }

                // Segmented `Song | Video` Toggle Pill
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = NexaSurface,
                    modifier = Modifier
                        .border(1.dp, NexaBorder, RoundedCornerShape(24.dp))
                        .testTag("player_song_video_switch")
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        val isSong = playerState.viewMode == PlayerViewMode.SONG
                        Surface(
                            onClick = { onSelectViewMode(PlayerViewMode.SONG) },
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSong) NexaPrimary else Color.Transparent,
                            modifier = Modifier.testTag("player_mode_song_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = if (isSong) Color.White else NexaTextMuted, modifier = Modifier.size(15.dp))
                                Text("Song", style = MaterialTheme.typography.labelMedium, color = if (isSong) Color.White else NexaTextMuted, fontWeight = FontWeight.Bold)
                            }
                        }
                        Surface(
                            onClick = { onSelectViewMode(PlayerViewMode.VIDEO) },
                            shape = RoundedCornerShape(20.dp),
                            color = if (!isSong) NexaPrimary else Color.Transparent,
                            modifier = Modifier.testTag("player_mode_video_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = if (!isSong) Color.White else NexaTextMuted, modifier = Modifier.size(15.dp))
                                Text("Video", style = MaterialTheme.typography.labelMedium, color = if (!isSong) Color.White else NexaTextMuted, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { showQueueSheet = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_queue_btn")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "Playback queue", tint = NexaTextPrimary)
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (track == null) {
                Spacer(modifier = Modifier.height(64.dp))
                Text("No track loaded", style = MaterialTheme.typography.headlineSmall, color = NexaTextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Pick any Audio Song or MP4 Music Video from Home, Search, or Library.", color = NexaTextMuted)
                return@Column
            }

            // Dual Media Stage: Live MP4 Video Surface (with double-tap ±10s skip & Landscape toggle) OR High-Res Song Artwork
            if (playerState.viewMode == PlayerViewMode.VIDEO) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black)
                        .border(1.dp, NexaPrimary.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                        .pointerInput(track.id) {
                            detectTapGestures(
                                onDoubleTap = { offset ->
                                    if (offset.x < size.width / 2f) {
                                        onSkipBy(-10_000L)
                                        skipFeedbackLabel = "-10s"
                                    } else {
                                        onSkipBy(10_000L)
                                        skipFeedbackLabel = "+10s"
                                    }
                                }
                            )
                        }
                        .testTag("player_video_stage"),
                    contentAlignment = Alignment.Center
                ) {
                    if (track.isVideo) {
                        NexaVideoSurfaceView(
                            onAttachSurface = onAttachVideoSurface,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (!playerState.isPlaying && track.coverArtUri.isNotBlank()) {
                            AsyncImage(
                                model = track.coverArtUri,
                                contentDescription = "Video poster for ${track.title}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.7f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = track.qualityTag.ifBlank { "HD MP4" },
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaPrimaryGlow,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        // Bottom-right Landscape Fullscreen Toggle
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.68f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { setLandscapeMode(true) }
                                .testTag("player_fullscreen_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Fullscreen,
                                    contentDescription = "Landscape fullscreen video",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        skipFeedbackLabel?.let { label ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color.Black.copy(alpha = 0.78f),
                                modifier = Modifier.align(Alignment.Center)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }
                    } else {
                        // Graceful visual stage when user switches an Audio-only song into Video tab
                        if (track.coverArtUri.isNotBlank()) {
                            AsyncImage(
                                model = track.coverArtUri,
                                contentDescription = "Ambient artwork for ${track.title}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(NexaBackground.copy(alpha = 0.65f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(44.dp))
                                Text("Audio-Only Release (${track.qualityTag.ifBlank { track.audioFormat }})", style = MaterialTheme.typography.titleSmall, color = Color.White)
                                Text("Streaming seamlessly • Upload MP4 to unlock full video", style = MaterialTheme.typography.labelSmall, color = NexaTextMuted)
                            }
                        }
                    }
                }
            } else {
                NexaTrackArtwork(
                    coverArtUri = track.coverArtUri,
                    title = track.title,
                    size = 272.dp,
                    cornerRadius = 26.dp,
                    modifier = Modifier.clickable { onOpenSongDetail(track.id) }
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenSongDetail(track.id) }
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = NexaTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(track.primaryArtist)
                            if (track.featuringArtists.isNotBlank()) append(" ft. ${track.featuringArtists}")
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = NexaTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { onToggleLike(track) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_like_btn")
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isLiked) "Unlike song" else "Like song",
                        tint = if (isLiked) NexaPrimaryGlow else NexaTextMuted
                    )
                }
            }

            if (playerState.errorMessage != null) {
                Spacer(modifier = Modifier.height(10.dp))
                NexaErrorCard(message = playerState.errorMessage)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Seek bar with buffered progress underneath
            Box(modifier = Modifier.fillMaxWidth()) {
                LinearProgressIndicator(
                    progress = { (playerState.bufferedPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center)
                        .padding(horizontal = 8.dp)
                        .height(3.dp),
                    color = NexaPrimaryGlow.copy(alpha = 0.45f),
                    trackColor = NexaSurfaceVariant
                )
                Slider(
                    value = sliderFraction,
                    onValueChange = {
                        isDraggingSeek = true
                        dragSeekFraction = it
                    },
                    onValueChangeFinished = {
                        isDraggingSeek = false
                        onSeek((dragSeekFraction * durationMs).toLong())
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = NexaPrimaryGlow,
                        activeTrackColor = NexaPrimary,
                        inactiveTrackColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_seek_slider")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration((sliderFraction * durationMs).toLong()),
                    style = MaterialTheme.typography.labelSmall,
                    color = NexaTextMuted
                )
                Text(
                    text = if (playerState.isBuffering) "Buffering ${playerState.bufferedPercent}%…" else formatDuration(durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (playerState.isBuffering) NexaPrimaryGlow else NexaTextMuted
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_shuffle_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Toggle shuffle",
                        tint = if (playerState.shuffleEnabled) NexaPrimaryGlow else NexaTextMuted
                    )
                }
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_prev_btn")
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track", tint = NexaTextPrimary, modifier = Modifier.size(34.dp))
                }
                Surface(
                    shape = CircleShape,
                    color = NexaPrimary,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlay)
                        .testTag("player_play_pause_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (playerState.isBuffering) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), color = Color.White, strokeWidth = 2.5.dp)
                        } else {
                            Icon(
                                imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_next_btn")
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next track", tint = NexaTextPrimary, modifier = Modifier.size(34.dp))
                }
                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_repeat_btn")
                ) {
                    Icon(
                        imageVector = if (playerState.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Cycle repeat mode",
                        tint = if (playerState.repeatMode != RepeatMode.OFF) NexaPrimaryGlow else NexaTextMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Volume & Mute Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_mute_btn")
                ) {
                    Icon(
                        imageVector = if (playerState.isMuted || playerState.volume == 0f) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = "Mute toggle",
                        tint = NexaTextMuted
                    )
                }
                Slider(
                    value = if (playerState.isMuted) 0f else playerState.volume,
                    onValueChange = onVolumeChange,
                    colors = SliderDefaults.colors(
                        thumbColor = NexaPrimaryGlow,
                        activeTrackColor = NexaPrimaryGlow,
                        inactiveTrackColor = NexaSurfaceVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_volume_slider")
                )
                Spacer(modifier = Modifier.width(8.dp))
                // Playback Speed Selector Pill (`1x`, `1.25x`, `1.5x`, `2x`)
                val currentSpeedIdx = speedSteps.indexOfFirst { kotlin.math.abs(it - playerState.playbackSpeed) < 0.05f }.coerceAtLeast(0)
                val nextSpeed = speedSteps[(currentSpeedIdx + 1) % speedSteps.size]
                val speedLabel = if (playerState.playbackSpeed == 1.0f || playerState.playbackSpeed == 2.0f) {
                    "${playerState.playbackSpeed.toInt()}x"
                } else {
                    "${playerState.playbackSpeed}x"
                }
                Surface(
                    onClick = { onSetPlaybackSpeed(nextSpeed) },
                    shape = RoundedCornerShape(14.dp),
                    color = NexaSurface,
                    modifier = Modifier
                        .border(1.dp, NexaPrimary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .testTag("player_speed_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Speed, contentDescription = "Playback speed", tint = NexaPrimaryGlow, modifier = Modifier.size(16.dp))
                        Text(speedLabel, style = MaterialTheme.typography.labelMedium, color = NexaTextPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Double-tap video left/right for ±10s • Tap title for Credits & Comments",
                style = MaterialTheme.typography.labelSmall,
                color = NexaTextMuted
            )
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            containerColor = NexaSurfaceElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Playback Queue (${playerState.queue.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = NexaTextPrimary
                    )
                    TextButton(onClick = {
                        onClearQueue()
                        showQueueSheet = false
                    }) {
                        Text("Clear All", color = NexaError)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    itemsIndexed(playerState.queue, key = { idx, t -> "${idx}_${t.id}" }) { index, item ->
                        val active = index == playerState.currentIndex
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) NexaPrimary.copy(alpha = 0.25f) else NexaSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPlayQueueIndex(index) }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NexaTrackArtwork(item.coverArtUri, item.title, size = 44.dp, cornerRadius = 8.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.primaryArtist, style = MaterialTheme.typography.bodySmall, color = NexaTextMuted, maxLines = 1)
                                }
                                IconButton(
                                    onClick = { if (index > 0) onMoveQueueItem(index, index - 1) },
                                    enabled = index > 0
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = NexaTextMuted)
                                }
                                IconButton(
                                    onClick = { if (index < playerState.queue.lastIndex) onMoveQueueItem(index, index + 1) },
                                    enabled = index < playerState.queue.lastIndex
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = NexaTextMuted)
                                }
                                IconButton(onClick = { onRemoveQueueItem(index) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = NexaError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * YouTube-Style Watch / Listen Detail View (`/song/[id]`):
 * - Widescreen 16:9 media preview / live video stage + Play Now button
 * - Channel strip with Avatar, Name, @handle, and Subscribe / Subscribed pill
 * - Scrollable Action Pills: Like, Save to Playlist, Share, Queue, Report
 * - Expandable Description & Complete Song Credits Box:
 *   Written By (Lyricist), Sung By (Vocalist/Artist), Music / Composer, Genre & Language, Format & Quality
 * - Gemini AI Audio Transcription & Lyrics
 */
@Composable
fun SongDetailScreen(
    track: MusicTrack?,
    playerState: PlayerState,
    isLiked: Boolean,
    isSubscribed: Boolean,
    isOwner: Boolean,
    playlists: List<UserPlaylist>,
    transcriptionState: TranscriptionState,
    commentsState: UiState<List<TrackComment>> = UiState.Success(emptyList()),
    userRatingStars: Int = 0,
    currentUserId: String = "",
    isGuestMode: Boolean = false,
    onBack: () -> Unit,
    onPlay: (MusicTrack) -> Unit,
    onExpandFullPlayer: () -> Unit,
    onAddToQueue: (MusicTrack) -> Unit,
    onToggleLike: (MusicTrack) -> Unit,
    onRateTrack: (MusicTrack, Int) -> Unit = { _, _ -> },
    onToggleSubscribe: (String) -> Unit,
    onOpenCreator: (String) -> Unit,
    onAddToPlaylist: (UserPlaylist, MusicTrack) -> Unit,
    onTranscribeTrack: (MusicTrack) -> Unit,
    onSubmitReport: (MusicTrack, ReportReason, String, () -> Unit) -> Unit,
    onPostComment: (String, () -> Unit) -> Unit = { _, _ -> },
    onToggleHeartComment: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteComment: (String) -> Unit = {},
    onRequireGuestSignIn: (String) -> Unit = {}
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    var showReportDialog by remember { mutableStateOf(false) }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var descriptionExpanded by remember { mutableStateOf(true) }
    var commentDraft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NexaBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = NexaTextPrimary)
            }
            Text(
                text = if (track?.isVideo == true) "Watch Music Video" else "Listen & Song Details",
                style = MaterialTheme.typography.titleLarge,
                color = NexaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (track == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Release not found or no longer available.", color = NexaTextMuted)
            }
            return
        }

        val isPlayingThis = playerState.currentTrack?.id == track.id && playerState.isPlaying

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 16:9 Widescreen Hero Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(NexaSurfaceElevated)
                    .border(1.dp, NexaPrimary.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    .clickable {
                        if (playerState.currentTrack?.id == track.id) {
                            onExpandFullPlayer()
                        } else {
                            onPlay(track)
                            onExpandFullPlayer()
                        }
                    }
            ) {
                if (track.coverArtUri.isNotBlank()) {
                    AsyncImage(
                        model = track.coverArtUri,
                        contentDescription = "Artwork for ${track.title}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f))
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (track.isVideo) NexaPrimary else Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = track.qualityTag.ifBlank { track.shortBadgeLabel },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = NexaPrimary,
                    modifier = Modifier
                        .size(58.dp)
                        .align(Alignment.Center)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlayingThis) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                            contentDescription = "Play in Full-Screen Player",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.8f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Text(
                        text = formatDuration(track.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // Title & Views / Date Meta Line
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = NexaTextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${formatCompactCount(track.validatedPlays)} validated views • ${formatRelativeTime(track.createdAt)} • ${track.genre} • ${track.language}",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexaTextMuted
                )
            }

            // YouTube-Style Creator Channel Strip + Subscribe Button
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = NexaSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NexaBorder, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenCreator(track.userId) }
                            .testTag("song_detail_open_channel_btn"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NexaChannelAvatar(
                            avatarUrl = track.channelAvatarUrl,
                            name = track.primaryArtist,
                            size = 44.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.primaryArtist,
                                style = MaterialTheme.typography.titleMedium,
                                color = NexaTextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "@${track.creatorUsername}",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexaPrimaryGlow,
                                maxLines = 1
                            )
                        }
                    }
                    if (!isOwner) {
                        Button(
                            onClick = { onToggleSubscribe(track.userId) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSubscribed) NexaSurfaceElevated else Color.White,
                                contentColor = if (isSubscribed) NexaTextPrimary else Color.Black
                            ),
                            shape = RoundedCornerShape(22.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("song_detail_subscribe_btn")
                        ) {
                            Icon(
                                imageVector = if (isSubscribed) Icons.Rounded.NotificationsActive else Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSubscribed) "Subscribed" else "Subscribe", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // YouTube-Style Horizontal Action Pills Bar (Play, Like, Save, Share, Queue, Report)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    ActionPillButton(
                        icon = Icons.Rounded.PlayArrow,
                        label = if (track.isVideo) "Watch Now" else "Play Now",
                        highlighted = true,
                        testTag = "song_detail_play_btn",
                        onClick = {
                            onPlay(track)
                            onExpandFullPlayer()
                        }
                    )
                }
                item {
                    ActionPillButton(
                        icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        label = "Like (${track.likeCount})",
                        highlighted = isLiked,
                        testTag = "song_detail_like_btn",
                        onClick = { onToggleLike(track) }
                    )
                }
                item {
                    ActionPillButton(
                        icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        label = "Save",
                        testTag = "song_detail_save_btn",
                        onClick = {
                            if (isGuestMode) {
                                onRequireGuestSignIn("Sign in to save releases to your personal playlists.")
                            } else {
                                showPlaylistDialog = true
                            }
                        }
                    )
                }
                item {
                    ActionPillButton(
                        icon = Icons.Rounded.Share,
                        label = "Share",
                        testTag = "song_detail_share_btn",
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Check out \"${track.title}\" by ${track.primaryArtist} on NEXA MUSIC!"
                                )
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Release"))
                        }
                    )
                }
                item {
                    ActionPillButton(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        label = "Queue",
                        testTag = "song_detail_queue_btn",
                        onClick = { onAddToQueue(track) }
                    )
                }
                item {
                    ActionPillButton(
                        icon = Icons.Rounded.Flag,
                        label = "Report",
                        isDanger = true,
                        testTag = "song_detail_report_btn",
                        onClick = {
                            if (isGuestMode) {
                                onRequireGuestSignIn("Sign in to submit copyright or moderation reports.")
                            } else {
                                showReportDialog = true
                            }
                        }
                    )
                }
            }

            // 5-Star Rating Selector (`ratings/{userId}_{songId}` transactional aggregation; blocks creator self-rating)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NexaSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFFFFC107).copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .testTag("song_detail_rating_card")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = Color(0xFFFFC107),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (track.ratingCount > 0L) {
                                    "★ ${track.formattedRating} (${formatCompactCount(track.ratingCount)} rating${if (track.ratingCount == 1L) "" else "s"})"
                                } else {
                                    "Rate this release"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = NexaTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (userRatingStars > 0 && !isGuestMode) {
                            Text(
                                text = "Your rating: $userRatingStars ★",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFFFC107),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (isOwner && !isGuestMode) {
                        Text(
                            text = "Creators cannot rate their own releases. Listener star ratings appear here in real time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexaTextMuted
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                (1..5).forEach { star ->
                                    val filled = star <= userRatingStars
                                    IconButton(
                                        onClick = {
                                            if (isGuestMode) {
                                                onRequireGuestSignIn("Sign in to rate tracks with 1–5 stars.")
                                            } else {
                                                onRateTrack(track, star)
                                            }
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("song_detail_rate_star_$star")
                                    ) {
                                        Icon(
                                            imageVector = if (filled) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                            contentDescription = "Rate $star star${if (star == 1) "" else "s"}",
                                            tint = if (filled) Color(0xFFFFC107) else NexaTextMuted,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = when {
                                    isGuestMode -> "Tap to rate"
                                    userRatingStars > 0 -> "Tap to edit"
                                    else -> "1–5 stars"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaTextMuted
                            )
                        }
                    }
                }
            }

            // Expandable Description & Complete Song Credits Box
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NexaSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NexaBorder, RoundedCornerShape(18.dp))
                    .clickable { descriptionExpanded = !descriptionExpanded }
                    .testTag("song_detail_description_box")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = NexaSuccess, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Description & Song Credits", style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary, fontWeight = FontWeight.Bold)
                        }
                        Icon(
                            imageVector = if (descriptionExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (descriptionExpanded) "Collapse description" else "Expand description",
                            tint = NexaPrimaryGlow
                        )
                    }

                    Text(
                        text = track.description.ifBlank { "Original release published directly on NEXA MUSIC by ${track.primaryArtist}." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = NexaTextPrimary,
                        maxLines = if (descriptionExpanded) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    AnimatedVisibility(visible = descriptionExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = NexaSurfaceElevated,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("OFFICIAL CREDITS", style = MaterialTheme.typography.labelSmall, color = NexaPrimaryGlow, fontWeight = FontWeight.Bold)
                                    CreditLine("Written By (Lyricist)", track.lyricist.ifBlank { track.primaryArtist })
                                    CreditLine(
                                        "Sung By (Vocalist)",
                                        buildString {
                                            append(track.primaryArtist)
                                            if (track.featuringArtists.isNotBlank()) append(" ft. ${track.featuringArtists}")
                                        }
                                    )
                                    CreditLine("Music / Composer", track.composer.ifBlank { track.primaryArtist })
                                    CreditLine("Genre & Language", "${track.genre} • ${track.language}")
                                    CreditLine(
                                        "Format & Quality",
                                        "${track.qualityTag.ifBlank { track.audioFormat }} • ${formatFileSize(track.audioFileSizeBytes)}"
                                    )
                                }
                            }
                            Text(
                                text = "Raw Plays: ${track.rawPlays} • Validated Views: ${track.validatedPlays} • SHA-256: ${track.sha256Hash.take(24)}…",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaTextMuted
                            )
                        }
                    }
                }
            }

            // AI Audio Transcription / Lyrics Section
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NexaSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NexaPrimary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NexaPrimaryGlow)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Lyrics & AI Transcription", style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary)
                        }
                        if (isOwner || track.lyricsTranscript.isBlank()) {
                            OutlinedButton(
                                onClick = { onTranscribeTrack(track) },
                                enabled = transcriptionState !is TranscriptionState.Loading && transcriptionState !is TranscriptionState.Streaming,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("song_detail_transcribe_btn")
                            ) {
                                Text("Transcribe Audio", color = NexaPrimaryGlow)
                            }
                        }
                    }

                    when (transcriptionState) {
                        is TranscriptionState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NexaPrimaryGlow)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Listening & transcribing vocals with Gemini AI…", color = NexaTextMuted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is TranscriptionState.Streaming -> {
                            Text(transcriptionState.text, style = MaterialTheme.typography.bodyMedium, color = NexaTextPrimary)
                        }
                        is TranscriptionState.Error -> {
                            NexaErrorCard(message = transcriptionState.message)
                        }
                        is TranscriptionState.Success -> {
                            Text(transcriptionState.text, style = MaterialTheme.typography.bodyMedium, color = NexaTextPrimary)
                        }
                        is TranscriptionState.Idle -> {
                            if (track.lyricsTranscript.isNotBlank()) {
                                Text(track.lyricsTranscript, style = MaterialTheme.typography.bodyMedium, color = NexaTextPrimary)
                            } else {
                                Text(
                                    "No lyrics saved yet. Tap \"Transcribe Audio\" to generate lyrics with Firebase AI Logic.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NexaTextMuted
                                )
                            }
                        }
                    }
                }
            }

            // Real-Time YouTube-Style Comments Section (`tracks/{trackId}/comments`)
            val commentsList = (commentsState as? UiState.Success)?.data.orEmpty()
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NexaSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NexaBorder, RoundedCornerShape(18.dp))
                    .testTag("song_detail_comments_section")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Comments (${commentsList.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = NexaTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (isGuestMode) {
                        Surface(
                            onClick = { onRequireGuestSignIn("Sign in to post comments and interact with creators.") },
                            shape = RoundedCornerShape(12.dp),
                            color = NexaSurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, NexaBorder, RoundedCornerShape(12.dp))
                                .testTag("guest_comment_prompt_btn")
                        ) {
                            Text(
                                text = "Sign in with Google to add a public comment…",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexaTextMuted,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = commentDraft,
                                onValueChange = { commentDraft = it.take(500) },
                                placeholder = { Text("Add a comment…") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("song_detail_comment_input")
                            )
                            IconButton(
                                onClick = {
                                    val trimmed = commentDraft.trim()
                                    if (trimmed.isNotEmpty()) {
                                        onPostComment(trimmed) { commentDraft = "" }
                                    }
                                },
                                enabled = commentDraft.trim().isNotEmpty(),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("song_detail_comment_send_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Post comment",
                                    tint = if (commentDraft.trim().isNotEmpty()) NexaPrimaryGlow else NexaTextMuted
                                )
                            }
                        }
                    }

                    when (commentsState) {
                        is UiState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NexaPrimaryGlow)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Loading comments…", style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)
                            }
                        }
                        is UiState.Error -> NexaErrorCard(message = commentsState.message)
                        is UiState.Success -> {
                            if (commentsList.isEmpty()) {
                                Text(
                                    text = "No comments yet. Be the first to share your thoughts!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NexaTextMuted
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    commentsList.forEach { comment ->
                                        val canDelete = !isGuestMode && (comment.userId == currentUserId || isOwner)
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = NexaSurfaceElevated,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(10.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                NexaChannelAvatar(
                                                    avatarUrl = comment.authorAvatarUrl,
                                                    name = comment.authorName,
                                                    size = 34.dp
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        Text(
                                                            text = comment.authorName,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = NexaTextPrimary,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                        Text(
                                                            text = formatRelativeTime(comment.createdAt),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = NexaTextMuted
                                                        )
                                                    }
                                                    Text(
                                                        text = comment.text,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = NexaTextPrimary
                                                    )
                                                    if (comment.creatorHearted) {
                                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                            Icon(Icons.Rounded.Favorite, contentDescription = "Hearted by creator", tint = NexaPrimaryGlow, modifier = Modifier.size(13.dp))
                                                            Text("Hearted by creator", style = MaterialTheme.typography.labelSmall, color = NexaPrimaryGlow)
                                                        }
                                                    }
                                                }
                                                if (isOwner && !isGuestMode) {
                                                    IconButton(
                                                        onClick = { onToggleHeartComment(comment.id, comment.creatorHearted) },
                                                        modifier = Modifier.testTag("comment_heart_${comment.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = if (comment.creatorHearted) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                            contentDescription = if (comment.creatorHearted) "Remove creator heart" else "Heart comment",
                                                            tint = if (comment.creatorHearted) NexaPrimaryGlow else NexaTextMuted,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                                if (canDelete) {
                                                    IconButton(
                                                        onClick = { onDeleteComment(comment.id) },
                                                        modifier = Modifier.testTag("comment_delete_${comment.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.DeleteOutline,
                                                            contentDescription = "Delete comment",
                                                            tint = NexaError,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showPlaylistDialog && track != null) {
        AlertDialog(
            onDismissRequest = { showPlaylistDialog = false },
            containerColor = NexaSurfaceElevated,
            title = { Text("Save to Playlist", color = NexaTextPrimary) },
            text = {
                if (playlists.isEmpty()) {
                    Text("You haven't created any playlists yet. Create one in Library first.", color = NexaTextMuted)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        playlists.forEach { playlist ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = NexaSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddToPlaylist(playlist, track)
                                        showPlaylistDialog = false
                                    }
                            ) {
                                Text(
                                    text = "${playlist.name} (${playlist.trackIds.size} items)",
                                    color = NexaTextPrimary,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylistDialog = false }) { Text("Close") }
            }
        )
    }

    if (showReportDialog && track != null) {
        var selectedReason by remember { mutableStateOf(ReportReason.COPYRIGHT_INFRINGEMENT) }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = NexaSurfaceElevated,
            title = { Text("Copyright & DMCA Report", color = NexaTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Report \"${track.title}\" for moderation review:", color = NexaTextMuted, style = MaterialTheme.typography.bodySmall)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReportReason.entries.forEach { reason ->
                            FilterChip(
                                selected = selectedReason == reason,
                                onClick = { selectedReason = reason },
                                label = { Text(reason.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it.take(1000) },
                        label = { Text("Evidence & Claim Details (min 5 chars)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitReport(track, selectedReason, details) {
                            showReportDialog = false
                        }
                    },
                    enabled = details.trim().length >= 5,
                    colors = ButtonDefaults.buttonColors(containerColor = NexaError)
                ) {
                    Text("Submit Report")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ActionPillButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    isDanger: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    val bg = when {
        highlighted -> NexaPrimary
        isDanger -> NexaError.copy(alpha = 0.16f)
        else -> NexaSurfaceElevated
    }
    val fg = when {
        highlighted -> Color.White
        isDanger -> NexaError
        else -> NexaTextPrimary
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = bg,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(1.dp, if (highlighted) NexaPrimaryGlow else NexaBorder, RoundedCornerShape(22.dp))
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = fg, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CreditLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)
        Spacer(modifier = Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, color = NexaTextPrimary, fontWeight = FontWeight.SemiBold)
    }
}
