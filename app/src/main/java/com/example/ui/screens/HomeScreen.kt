package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.PlayerState
import com.example.model.MusicTrack
import com.example.model.NexaCatalogOptions
import com.example.model.UiState
import com.example.ui.components.NexaEmptyStateCard
import com.example.ui.components.NexaErrorCard
import com.example.ui.components.NexaShimmerSkeletonList
import com.example.ui.components.YouTubeMediaFeedCard
import com.example.ui.theme.NexaBackground
import com.example.ui.theme.NexaBorder
import com.example.ui.theme.NexaPrimary
import com.example.ui.theme.NexaPrimaryGlow
import com.example.ui.theme.NexaSurface
import com.example.ui.theme.NexaSurfaceElevated
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextPrimary

/**
 * Clean, Pure YouTube + YouTube Music Consumer Home Screen (`/home`):
 * - Exact YouTube Mobile Top Bar: NEXA MUSIC logo/title on left, Search & Notification Bell on right.
 * - Single Unified Filter Bar: All, Songs, Videos, Top Rated ⭐, Electronic, Hip-Hop, Indie, Pop.
 * - Pure Widescreen Media Feed (zero promotional/studio banner clutter).
 * - Minimal empty state with optional "Load Sample Audio & Video" preview helper when 0 releases exist.
 */
@Composable
fun HomeDiscoveryScreen(
    publishedTracksState: UiState<List<MusicTrack>>,
    selectedFilter: String,
    playerState: PlayerState,
    hasSamplePreviewLoaded: Boolean = false,
    unreadNotificationCount: Int = 0,
    onSelectFilter: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onOpenSongDetail: (String) -> Unit,
    onOpenCreator: (String) -> Unit,
    onLoadSamplePreview: () -> Unit,
    onClearSamplePreview: () -> Unit,
    bottomPadding: PaddingValues
) {
    val allPublished = (publishedTracksState as? UiState.Success)?.data.orEmpty()

    // Safe client-side filter + fallback sorting for Top Rated ⭐, Songs, Videos, and Genres
    val displayedTracks = remember(allPublished, selectedFilter) {
        when (selectedFilter) {
            "All" -> allPublished.sortedByDescending { it.createdAt?.seconds ?: 0L }
            "Songs" -> allPublished
                .filter { !it.isVideo }
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
            "Videos" -> allPublished
                .filter { it.isVideo }
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
            "Top Rated ⭐" -> allPublished.sortedWith(
                compareByDescending<MusicTrack> { it.averageRating }
                    .thenByDescending { it.ratingCount }
                    .thenByDescending { it.validatedPlays }
            )
            else -> allPublished
                .filter { it.genre.equals(selectedFilter, ignoreCase = true) }
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NexaBackground)
            .testTag("home_discovery_list"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = bottomPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Exact YouTube Mobile Top Bar: Logo/Title on Left, Search + Bell on Right (Zero Clutter)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(NexaPrimary, NexaPrimaryGlow))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "NEXA MUSIC Logo",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = "NEXA MUSIC",
                        style = MaterialTheme.typography.titleLarge,
                        color = NexaTextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search songs and music videos",
                            tint = NexaTextPrimary
                        )
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("notifications_bell_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotificationCount > 0) {
                                    Badge(
                                        containerColor = NexaPrimary,
                                        contentColor = Color.White
                                    ) {
                                        Text(
                                            text = if (unreadNotificationCount > 9) "9+" else unreadNotificationCount.toString()
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = if (unreadNotificationCount > 0) {
                                    "Notifications, $unreadNotificationCount unread"
                                } else {
                                    "Notifications"
                                },
                                tint = if (unreadNotificationCount > 0) NexaPrimaryGlow else NexaTextPrimary
                            )
                        }
                    }
                }
            }
        }

        // 2. Single Unified Horizontal Scrollable Filter Chip Bar
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_unified_filter_bar")
            ) {
                items(NexaCatalogOptions.homeUnifiedFilters) { chip ->
                    val selected = selectedFilter == chip
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFilter(chip) },
                        label = {
                            Text(
                                text = chip,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color.White,
                            selectedLabelColor = Color.Black,
                            containerColor = NexaSurfaceElevated,
                            labelColor = NexaTextPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = NexaBorder.copy(alpha = 0.7f),
                            selectedBorderColor = Color.White
                        ),
                        modifier = Modifier.testTag("home_filter_chip_${chip.lowercase().replace(" ", "_")}")
                    )
                }
            }
        }

        // Optional compact Sample Preview indicator banner (only visible when user activated Sample Preview)
        if (hasSamplePreviewLoaded && allPublished.any { it.isSamplePreview }) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NexaSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NexaPrimary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Sample Audio & Video Preview active",
                            style = MaterialTheme.typography.labelMedium,
                            color = NexaPrimaryGlow
                        )
                        TextButton(
                            onClick = onClearSamplePreview,
                            modifier = Modifier.testTag("home_clear_samples_btn")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp), tint = NexaTextMuted)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear", color = NexaTextMuted)
                        }
                    }
                }
            }
        }

        // 3. Pure YouTube-Style Media Feed
        when (publishedTracksState) {
            is UiState.Loading -> {
                item { NexaShimmerSkeletonList(count = 4) }
            }

            is UiState.Error -> {
                item { NexaErrorCard(message = publishedTracksState.message) }
            }

            is UiState.Success -> {
                if (allPublished.isEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(12.dp))
                        NexaEmptyStateCard(
                            icon = Icons.Rounded.LibraryMusic,
                            title = "No songs or videos published yet",
                            subtitle = "New original audio tracks and HD MP4 music videos will appear right here as soon as creators publish.",
                            ctaLabel = "Load Sample Audio & Video",
                            onCtaClick = onLoadSamplePreview,
                            modifier = Modifier.testTag("home_empty_load_samples_card")
                        )
                    }
                } else if (displayedTracks.isEmpty()) {
                    item {
                        NexaEmptyStateCard(
                            icon = Icons.Rounded.LibraryMusic,
                            title = "No matches for \"$selectedFilter\"",
                            subtitle = "Try another filter chip or view all releases on NEXA MUSIC.",
                            ctaLabel = "Show All",
                            onCtaClick = { onSelectFilter("All") }
                        )
                    }
                } else {
                    items(displayedTracks, key = { it.id }) { track ->
                        YouTubeMediaFeedCard(
                            track = track,
                            isCurrentTrack = playerState.currentTrack?.id == track.id,
                            isPlaying = playerState.isPlaying,
                            onPlayClick = { onPlayTrack(track, displayedTracks) },
                            onCardClick = { onOpenSongDetail(track.id) },
                            onCreatorClick = onOpenCreator
                        )
                    }
                }
            }
        }
    }
}
