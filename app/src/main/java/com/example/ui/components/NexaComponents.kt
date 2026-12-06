package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.audio.PlayerState
import com.example.audio.PlayerViewMode
import com.example.model.MusicTrack
import com.example.ui.theme.NexaBorder
import com.example.ui.theme.NexaError
import com.example.ui.theme.NexaPrimary
import com.example.ui.theme.NexaPrimaryGlow
import com.example.ui.theme.NexaSurface
import com.example.ui.theme.NexaSurfaceElevated
import com.example.ui.theme.NexaSurfaceVariant
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextPrimary
import com.google.firebase.Timestamp
import java.util.Locale

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

fun formatFileSize(bytes: Long): String {
    return when {
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> "$bytes B"
    }
}

fun formatCompactCount(count: Long): String {
    return when {
        count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
        count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
        else -> count.toString()
    }
}

fun formatRelativeTime(timestamp: Timestamp?): String {
    if (timestamp == null) return "Just now"
    val nowSec = System.currentTimeMillis() / 1000L
    val diffSec = (nowSec - timestamp.seconds).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        diffSec < 86_400L -> {
            val hrs = diffSec / 3600L
            if (hrs == 1L) "1 hour ago" else "$hrs hours ago"
        }
        diffSec < 2_592_000L -> {
            val days = diffSec / 86_400L
            if (days == 1L) "1 day ago" else "$days days ago"
        }
        diffSec < 31_536_000L -> {
            val months = diffSec / 2_592_000L
            if (months == 1L) "1 month ago" else "$months months ago"
        }
        else -> {
            val yrs = diffSec / 31_536_000L
            if (yrs == 1L) "1 year ago" else "$yrs years ago"
        }
    }
}

@Composable
fun NexaChannelAvatar(
    avatarUrl: String,
    name: String,
    size: Dp = 40.dp,
    borderColor: Color = NexaPrimary.copy(alpha = 0.65f),
    modifier: Modifier = Modifier
) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "N"
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(NexaPrimary.copy(alpha = 0.7f), NexaSurfaceElevated)
                )
            )
            .border(1.2.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (avatarUrl.isNotBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = "Channel avatar for $name",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        } else {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun NexaTrackArtwork(
    coverArtUri: String,
    title: String,
    size: Dp = 56.dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(NexaPrimary.copy(alpha = 0.55f), NexaSurfaceElevated)
                )
            )
            .border(1.dp, NexaBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        if (coverArtUri.isNotBlank()) {
            AsyncImage(
                model = coverArtUri,
                contentDescription = "Cover art for $title",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = "Default artwork for $title",
                tint = NexaPrimaryGlow,
                modifier = Modifier.size(size * 0.45f)
            )
        }
    }
}

/**
 * YouTube + YouTube Music Hybrid Widescreen Media Feed Card:
 * - 16:9 high-res thumbnail/cover art
 * - Top-left quality/format badge (`HD MP4` / `HQ MP3`)
 * - Bottom-right duration pill (`03:45`)
 * - Creator circular Channel Avatar on left (clickable -> Public Channel Page)
 * - Song Title, Channel Name, Validated Views/Plays count, and relative timestamp ("2 days ago")
 */
@Composable
fun YouTubeMediaFeedCard(
    track: MusicTrack,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    onPlayClick: () -> Unit,
    onCardClick: () -> Unit,
    onCreatorClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isCurrentTrack) NexaPrimary else NexaBorder.copy(alpha = 0.65f)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onCardClick)
            .testTag("yt_feed_card_${track.id}"),
        color = if (isCurrentTrack) NexaSurfaceElevated else NexaSurface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 16:9 Widescreen Thumbnail / Cover Art Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(NexaPrimary.copy(alpha = 0.45f), NexaSurfaceElevated, Color(0xFF140F28))
                        )
                    )
            ) {
                if (track.coverArtUri.isNotBlank()) {
                    AsyncImage(
                        model = track.coverArtUri,
                        contentDescription = "Thumbnail for ${track.title}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (track.isVideo) Icons.Rounded.Videocam else Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = NexaPrimaryGlow.copy(alpha = 0.7f),
                        modifier = Modifier
                            .size(56.dp)
                            .align(Alignment.Center)
                    )
                }

                // Subtle bottom vignette for readable badges
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))
                            )
                        )
                )

                // Top-left Format / Quality Pill (`HD MP4` / `HQ MP3`)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (track.isVideo) NexaPrimary.copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.72f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (track.isVideo) Icons.Rounded.Videocam else Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = track.shortBadgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (track.aiGenerated) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.72f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("AI", style = MaterialTheme.typography.labelSmall, color = NexaPrimaryGlow)
                            }
                        }
                    }
                    if (track.explicit) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = NexaError.copy(alpha = 0.88f)
                        ) {
                            Text(
                                text = "E",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Top-right ★ Rating Badge (e.g., `★ 4.8`)
                if (track.ratingCount > 0L) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.78f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .border(1.dp, Color(0xFFFFC107).copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .testTag("yt_card_rating_${track.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Average rating ${track.formattedRating}",
                                tint = Color(0xFFFFC107),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = track.formattedRating,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Center Play / Now Playing Overlay Pill
                Surface(
                    shape = CircleShape,
                    color = if (isCurrentTrack) NexaPrimary else Color.Black.copy(alpha = 0.58f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPlayClick)
                        .testTag("yt_card_play_${track.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isCurrentTrack && isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isCurrentTrack && isPlaying) "Pause ${track.title}" else "Play ${track.title}",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                // Bottom-right Duration Badge (`03:45`)
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.82f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Text(
                        text = formatDuration(track.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // Bottom YouTube-Style Metadata Strip (Avatar + Title + Channel • Views • Time)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Top
            ) {
                NexaChannelAvatar(
                    avatarUrl = track.channelAvatarUrl,
                    name = track.primaryArtist,
                    size = 40.dp,
                    modifier = Modifier
                        .clickable { onCreatorClick(track.userId) }
                        .testTag("yt_card_avatar_${track.id}")
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isCurrentTrack) NexaPrimaryGlow else NexaTextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${track.primaryArtist} • ${formatCompactCount(track.validatedPlays)} views • ${formatRelativeTime(track.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexaTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${track.genre} • ${track.language} • ${track.qualityTag.ifBlank { track.audioFormat }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NexaPrimaryGlow.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * YouTube-Style Center `+` Create Action Bottom Sheet:
 * - Prompts "Create Your Channel First" if user hasn't configured their public channel yet.
 * - Otherwise offers "Upload Audio Track (MP3/WAV)", "Upload Music Video (MP4)", and "Manage Channel / Studio".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateActionBottomSheet(
    hasCreatedChannel: Boolean,
    channelName: String,
    channelHandle: String,
    onDismiss: () -> Unit,
    onCreateChannel: () -> Unit,
    onUploadAudio: () -> Unit,
    onUploadVideo: () -> Unit,
    onOpenStudio: () -> Unit,
    onCustomizeChannel: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = NexaSurfaceElevated.copy(alpha = 0.98f),
        scrimColor = Color.Black.copy(alpha = 0.65f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!hasCreatedChannel) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = NexaPrimary.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NexaPrimary.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(NexaPrimary.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(32.dp))
                        }
                        Text(
                            text = "Create Your Channel First",
                            style = MaterialTheme.typography.titleLarge,
                            color = NexaTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Set up your public NEXA MUSIC Channel with a Channel Name, unique @handle, profile photo, and banner before publishing Audio Songs or MP4 Music Videos.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NexaTextMuted
                        )
                        Button(
                            onClick = {
                                onDismiss()
                                onCreateChannel()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("sheet_create_channel_btn")
                        ) {
                            Text("Create Your Channel", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Text(
                    text = "Create on NEXA MUSIC",
                    style = MaterialTheme.typography.titleLarge,
                    color = NexaTextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Publishing as $channelName (@$channelHandle)",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexaPrimaryGlow
                )

                CreateSheetOptionRow(
                    icon = Icons.Rounded.AudioFile,
                    title = "Upload Audio Track (MP3/WAV)",
                    subtitle = "Publish HQ audio with cover art, lyricist & composer credits",
                    testTag = "sheet_upload_audio_btn",
                    onClick = {
                        onDismiss()
                        onUploadAudio()
                    }
                )
                CreateSheetOptionRow(
                    icon = Icons.Rounded.VideoLibrary,
                    title = "Upload Music Video (MP4)",
                    subtitle = "Publish HD MP4 music video with widescreen thumbnail & credits",
                    testTag = "sheet_upload_video_btn",
                    onClick = {
                        onDismiss()
                        onUploadVideo()
                    }
                )
                CreateSheetOptionRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Manage Channel / Studio",
                    subtitle = "Stream analytics, earnings ledger & Lyria 3 AI Music Lab",
                    testTag = "sheet_open_studio_btn",
                    onClick = {
                        onDismiss()
                        onOpenStudio()
                    }
                )
                CreateSheetOptionRow(
                    icon = Icons.Rounded.Edit,
                    title = "Customize Channel Branding",
                    subtitle = "Update channel banner, profile photo, @handle & bio",
                    testTag = "sheet_customize_channel_btn",
                    onClick = {
                        onDismiss()
                        onCustomizeChannel()
                    }
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun CreateSheetOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = NexaSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, NexaBorder, RoundedCornerShape(16.dp))
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(NexaPrimary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = NexaTextMuted, maxLines = 2)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = NexaTextMuted)
        }
    }
}

@Composable
fun TrackRowCard(
    track: MusicTrack,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    onPlayClick: () -> Unit,
    onRowClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val borderColor = if (isCurrentTrack) NexaPrimary else NexaBorder.copy(alpha = 0.65f)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onRowClick)
            .testTag("track_row_${track.id}"),
        color = if (isCurrentTrack) NexaSurfaceElevated else NexaSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                NexaTrackArtwork(
                    coverArtUri = track.coverArtUri,
                    title = track.title,
                    size = 54.dp
                )
                if (isCurrentTrack && isPlaying) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Now playing",
                            tint = NexaPrimaryGlow,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isCurrentTrack) NexaPrimaryGlow else NexaTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (track.isVideo) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = NexaPrimary.copy(alpha = 0.25f)
                        ) {
                            Text(
                                text = "MP4",
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaPrimaryGlow,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    } else if (track.aiGenerated) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "AI studio track",
                            tint = NexaPrimaryGlow,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(track.primaryArtist)
                        if (track.featuringArtists.isNotBlank()) append(" ft. ${track.featuringArtists}")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = NexaTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = track.genre,
                        style = MaterialTheme.typography.labelSmall,
                        color = NexaPrimaryGlow
                    )
                    Text(
                        text = "• ${formatDuration(track.durationMs)} • ${formatCompactCount(track.validatedPlays)} views",
                        style = MaterialTheme.typography.labelSmall,
                        color = NexaTextMuted
                    )
                }
            }
            IconButton(
                onClick = onPlayClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("play_track_${track.id}")
            ) {
                Icon(
                    imageVector = if (isCurrentTrack && isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isCurrentTrack && isPlaying) "Pause ${track.title}" else "Play ${track.title}",
                    tint = NexaPrimaryGlow
                )
            }
            trailingContent?.invoke()
        }
    }
}

@Composable
fun FloatingMiniPlayer(
    playerState: PlayerState,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onExpand: () -> Unit,
    onSelectViewMode: (PlayerViewMode) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val track = playerState.currentTrack ?: return
    val progress = if (playerState.durationMs > 0L) {
        (playerState.positionMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, NexaPrimary.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
            .clickable(onClick = onExpand)
            .testTag("mini_player_bar"),
        color = NexaSurfaceElevated,
        tonalElevation = 8.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NexaTrackArtwork(
                    coverArtUri = track.coverArtUri,
                    title = track.title,
                    size = 44.dp,
                    cornerRadius = 10.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = NexaTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (playerState.isBuffering) "Buffering stream…" else track.primaryArtist,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (playerState.isBuffering) NexaPrimaryGlow else NexaTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (track.isVideo) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = NexaSurface,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .border(1.dp, NexaBorder, RoundedCornerShape(16.dp))
                            .testTag("mini_player_mode_toggle")
                    ) {
                        Row(modifier = Modifier.padding(2.dp)) {
                            val isSong = playerState.viewMode == PlayerViewMode.SONG
                            Surface(
                                onClick = { onSelectViewMode(PlayerViewMode.SONG) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSong) NexaPrimary else Color.Transparent
                            ) {
                                Text(
                                    text = "Song",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSong) Color.White else NexaTextMuted,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                onClick = { onSelectViewMode(PlayerViewMode.VIDEO) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (!isSong) NexaPrimary else Color.Transparent
                            ) {
                                Text(
                                    text = "Video",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!isSong) Color.White else NexaTextMuted,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                if (playerState.isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(horizontal = 10.dp)
                            .size(22.dp),
                        strokeWidth = 2.dp,
                        color = NexaPrimaryGlow
                    )
                } else {
                    IconButton(
                        onClick = onTogglePlay,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("mini_player_play_pause")
                    ) {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                            tint = NexaTextPrimary
                        )
                    }
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mini_player_next")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = NexaTextPrimary
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = NexaPrimary,
                trackColor = NexaSurfaceVariant
            )
        }
    }
}

@Composable
fun NexaShimmerSkeletonList(
    count: Int = 4,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translate by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerOffset"
    )
    val brush = Brush.linearGradient(
        colors = listOf(NexaSurface, NexaSurfaceElevated, NexaSurface),
        start = Offset(translate - 300f, 0f),
        end = Offset(translate, 200f)
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(count) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(NexaSurface)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(brush)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(brush)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.45f)
                            .height(11.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(brush)
                    )
                }
            }
        }
    }
}

@Composable
fun NexaEmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    ctaLabel: String? = null,
    onCtaClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, NexaBorder, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = NexaSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(NexaPrimary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = NexaPrimaryGlow,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = NexaTextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = NexaTextMuted
            )
            if (ctaLabel != null && onCtaClick != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onCtaClick,
                    colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(ctaLabel)
                }
            }
        }
    }
}

@Composable
fun NexaErrorCard(
    message: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, NexaError.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = NexaError.copy(alpha = 0.12f)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "Error",
                tint = NexaError
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = NexaTextPrimary
            )
        }
    }
}

@Composable
fun VerifiedCreatorBadge(modifier: Modifier = Modifier) {
    Icon(
        imageVector = Icons.Rounded.Verified,
        contentDescription = "Verified creator",
        tint = NexaPrimaryGlow,
        modifier = modifier.size(18.dp)
    )
}

/**
 * Dark glassmorphic Auth Gate Bottom Sheet shown when a Guest taps restricted creator/social actions
 * (Upload, Subscribe, Like, Comment, Save to Playlist, Report, Notifications, or Creator Studio).
 * Upgrading keeps playback and queue uninterrupted and automatically merges local guest listening history.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestSignInPromptSheet(
    featurePrompt: String,
    isLoading: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onGoogleSignIn: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = NexaSurfaceElevated.copy(alpha = 0.98f),
        scrimColor = Color.Black.copy(alpha = 0.7f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(NexaPrimary.copy(alpha = 0.22f))
                    .border(1.dp, NexaPrimaryGlow.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = NexaPrimaryGlow,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = "Sign in to unlock this feature",
                style = MaterialTheme.typography.titleLarge,
                color = NexaTextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = featurePrompt,
                style = MaterialTheme.typography.bodyMedium,
                color = NexaTextMuted
            )
            Text(
                text = "Your current playback & queue will continue seamlessly, and your Guest listening history will sync automatically.",
                style = MaterialTheme.typography.labelSmall,
                color = NexaPrimaryGlow
            )
            if (!errorMessage.isNullOrBlank()) {
                NexaErrorCard(message = errorMessage)
            }
            Button(
                onClick = onGoogleSignIn,
                enabled = !isLoading,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("guest_prompt_google_signin_btn")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Connecting with Google…")
                } else {
                    Icon(Icons.Rounded.Login, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Continue with Google", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

