package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.PlayerState
import com.example.model.CopyrightReport
import com.example.model.CreatorProfile
import com.example.model.LikedTrack
import com.example.model.MusicTrack
import com.example.model.RecentPlay
import com.example.model.ReportStatus
import com.example.model.TrackStatus
import com.example.model.UiState
import com.example.model.UserPlaylist
import com.example.ui.components.NexaChannelAvatar
import com.example.ui.components.NexaEmptyStateCard
import com.example.ui.components.NexaErrorCard
import com.example.ui.components.NexaShimmerSkeletonList
import com.example.ui.components.TrackRowCard
import com.example.ui.components.VerifiedCreatorBadge
import com.example.ui.components.YouTubeMediaFeedCard
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.NexaBackground
import com.example.ui.theme.NexaBorder
import com.example.ui.theme.NexaError
import com.example.ui.theme.NexaPrimary
import com.example.ui.theme.NexaPrimaryGlow
import com.example.ui.theme.NexaSuccess
import com.example.ui.theme.NexaSurface
import com.example.ui.theme.NexaSurfaceElevated
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextPrimary

enum class LegalDocType(val title: String) {
    TERMS("Terms of Service"),
    PRIVACY("Privacy Policy"),
    DMCA("DMCA & Copyright Policy")
}

/**
 * Dedicated YouTube-Style `Subscriptions` Bottom Tab:
 * - Horizontal circular Subscribed Channels avatar strip at the top
 * - Chronological widescreen feed of Songs & HD MP4 Music Videos from subscribed creators
 * - Clean Guest Mode sign-in prompt or empty listener state
 */
@Composable
fun SubscriptionsScreen(
    subscribedCreators: List<CreatorProfile>,
    subscribedCreatorIds: Set<String>,
    allTracks: List<MusicTrack>,
    playerState: PlayerState,
    isGuestMode: Boolean,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onOpenSongDetail: (String) -> Unit,
    onOpenCreator: (String) -> Unit,
    onRequireSignIn: (String) -> Unit,
    onBrowseHome: () -> Unit,
    bottomPadding: PaddingValues
) {
    val subTracks = remember(allTracks, subscribedCreatorIds) {
        allTracks
            .filter { it.userId in subscribedCreatorIds }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NexaBackground)
            .testTag("subscriptions_screen_list"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Subscriptions",
                style = MaterialTheme.typography.headlineMedium,
                color = NexaTextPrimary,
                fontWeight = FontWeight.ExtraBold
            )
        }

        if (isGuestMode) {
            item {
                NexaEmptyStateCard(
                    icon = Icons.Rounded.Subscriptions,
                    title = "Sign in to follow channels",
                    subtitle = "Subscribe to your favorite NEXA MUSIC creators and see their newest Songs & HD MP4 Music Videos here.",
                    ctaLabel = "Sign In with Google",
                    onCtaClick = { onRequireSignIn("Sign in to subscribe to creator channels and follow their new releases.") }
                )
            }
        } else if (subscribedCreators.isEmpty()) {
            item {
                NexaEmptyStateCard(
                    icon = Icons.Rounded.Subscriptions,
                    title = "No subscriptions yet",
                    subtitle = "Tap Subscribe on any creator's song, music video, or channel page to see their latest drops right here.",
                    ctaLabel = "Explore Home Feed",
                    onCtaClick = onBrowseHome
                )
            }
        } else {
            // Horizontal Circular Subscribed Channels Strip
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subscriptions_avatar_strip")
                ) {
                    items(subscribedCreators, key = { "sub_strip_${it.userId}" }) { creator ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(68.dp)
                                .clickable { onOpenCreator(creator.userId) }
                                .testTag("sub_strip_avatar_${creator.userId}")
                        ) {
                            NexaChannelAvatar(
                                avatarUrl = creator.avatarUrl,
                                name = creator.effectiveChannelName,
                                size = 56.dp,
                                borderColor = NexaPrimaryGlow
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = creator.effectiveChannelName,
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            if (subTracks.isEmpty()) {
                item {
                    NexaEmptyStateCard(
                        icon = Icons.Rounded.LibraryMusic,
                        title = "No recent drops from subscribed channels",
                        subtitle = "Tap any channel avatar above to view their full discography."
                    )
                }
            } else {
                items(subTracks, key = { "sub_track_${it.id}" }) { track ->
                    YouTubeMediaFeedCard(
                        track = track,
                        isCurrentTrack = playerState.currentTrack?.id == track.id,
                        isPlaying = playerState.isPlaying,
                        onPlayClick = { onPlayTrack(track, subTracks) },
                        onCardClick = { onOpenSongDetail(track.id) },
                        onCreatorClick = onOpenCreator
                    )
                }
            }
        }
    }
}

@Composable
fun LibraryScreen(
    playlistsState: UiState<List<UserPlaylist>>,
    likedState: UiState<List<LikedTrack>>,
    recentState: UiState<List<RecentPlay>>,
    allTracks: List<MusicTrack>,
    playerState: PlayerState,
    onCreatePlaylist: (String, String, () -> Unit) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onPlayTracks: (List<MusicTrack>, Int) -> Unit,
    onOpenSongDetail: (String) -> Unit,
    isGuestMode: Boolean = false,
    onRequireSignIn: (String) -> Unit = {},
    bottomPadding: PaddingValues
) {
    var selectedTab by remember { mutableIntStateOf(if (isGuestMode) 2 else 0) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    val trackMap = remember(allTracks) { allTracks.associateBy { it.id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NexaBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Library", style = MaterialTheme.typography.headlineMedium, color = NexaTextPrimary, fontWeight = FontWeight.ExtraBold)
            OutlinedButton(
                onClick = {
                    if (isGuestMode) {
                        onRequireSignIn("Sign in to create and save custom playlists.")
                    } else {
                        showCreatePlaylist = true
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("library_new_playlist_btn")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Playlist", color = NexaTextPrimary)
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = NexaSurface,
            contentColor = NexaPrimaryGlow
        ) {
            listOf("Playlists", "Liked Songs", "History").forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, color = if (selectedTab == idx) NexaPrimaryGlow else NexaTextMuted) },
                    modifier = Modifier.testTag("library_tab_$idx")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 14.dp,
                bottom = bottomPadding.calculateBottomPadding() + 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedTab) {
                0 -> when (playlistsState) {
                    is UiState.Loading -> item { NexaShimmerSkeletonList(count = 3) }
                    is UiState.Error -> item { NexaErrorCard(playlistsState.message) }
                    is UiState.Success -> {
                        if (playlistsState.data.isEmpty()) {
                            item {
                                NexaEmptyStateCard(
                                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                    title = if (isGuestMode) "Sign in to build playlists" else "No playlists created yet",
                                    subtitle = "Create custom playlists to organize your favorite original releases.",
                                    ctaLabel = if (isGuestMode) "Sign In to Create Playlist" else "Create Playlist",
                                    onCtaClick = {
                                        if (isGuestMode) {
                                            onRequireSignIn("Sign in to create and save playlists.")
                                        } else {
                                            showCreatePlaylist = true
                                        }
                                    }
                                )
                            }
                        } else {
                            items(playlistsState.data, key = { it.id }) { pl ->
                                val resolvedTracks = pl.trackIds.mapNotNull { trackMap[it] }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = NexaSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, NexaBorder, RoundedCornerShape(16.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pl.name, style = MaterialTheme.typography.titleMedium, color = NexaTextPrimary)
                                            Text(
                                                text = "${resolvedTracks.size} tracks" + if (pl.description.isNotBlank()) " • ${pl.description}" else "",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = NexaTextMuted
                                            )
                                        }
                                        IconButton(
                                            onClick = { if (resolvedTracks.isNotEmpty()) onPlayTracks(resolvedTracks, 0) },
                                            enabled = resolvedTracks.isNotEmpty()
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play playlist", tint = NexaPrimaryGlow)
                                        }
                                        IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist", tint = NexaError)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> when (likedState) {
                    is UiState.Loading -> item { NexaShimmerSkeletonList(count = 3) }
                    is UiState.Error -> item { NexaErrorCard(likedState.message) }
                    is UiState.Success -> {
                        val likedSongs = likedState.data.mapNotNull { trackMap[it.trackId] }
                        if (likedSongs.isEmpty()) {
                            item {
                                NexaEmptyStateCard(
                                    icon = Icons.Rounded.FavoriteBorder,
                                    title = if (isGuestMode) "Sign in to save Liked Songs" else "No liked songs yet",
                                    subtitle = "Tap the heart icon on any track in Discovery or Player to save it here.",
                                    ctaLabel = if (isGuestMode) "Sign In with Google" else null,
                                    onCtaClick = if (isGuestMode) { { onRequireSignIn("Sign in to like tracks and sync your Liked Songs.") } } else null
                                )
                            }
                        } else {
                            items(likedSongs, key = { it.id }) { track ->
                                TrackRowCard(
                                    track = track,
                                    isCurrentTrack = playerState.currentTrack?.id == track.id,
                                    isPlaying = playerState.isPlaying,
                                    onPlayClick = { onPlayTracks(likedSongs, likedSongs.indexOf(track)) },
                                    onRowClick = { onOpenSongDetail(track.id) }
                                )
                            }
                        }
                    }
                }

                else -> when (recentState) {
                    is UiState.Loading -> item { NexaShimmerSkeletonList(count = 3) }
                    is UiState.Error -> item { NexaErrorCard(recentState.message) }
                    is UiState.Success -> {
                        val recentTracks = recentState.data.mapNotNull { trackMap[it.trackId] }
                        if (recentTracks.isEmpty()) {
                            item {
                                NexaEmptyStateCard(
                                    icon = Icons.Rounded.History,
                                    title = "No listening history yet",
                                    subtitle = "Tracks you play will appear here automatically with stream validation telemetry."
                                )
                            }
                        } else {
                            items(recentTracks, key = { it.id }) { track ->
                                TrackRowCard(
                                    track = track,
                                    isCurrentTrack = playerState.currentTrack?.id == track.id,
                                    isPlaying = playerState.isPlaying,
                                    onPlayClick = { onPlayTracks(recentTracks, recentTracks.indexOf(track)) },
                                    onRowClick = { onOpenSongDetail(track.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylist) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            containerColor = NexaSurfaceElevated,
            title = { Text("Create Playlist", color = NexaTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it.take(80) }, label = { Text("Playlist Name") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it.take(300) }, label = { Text("Description (optional)") })
                }
            },
            confirmButton = {
                Button(
                    onClick = { onCreatePlaylist(name, desc) { showCreatePlaylist = false } },
                    enabled = name.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary)
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylist = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun CreatorProfileScreen(
    profileState: UiState<CreatorProfile?>,
    discography: List<MusicTrack>,
    isOwnProfile: Boolean,
    isAdmin: Boolean,
    isFollowing: Boolean,
    playerState: PlayerState,
    onBack: (() -> Unit)? = null,
    onToggleFollow: (String) -> Unit,
    onUpdateProfile: (String, String, String, () -> Unit) -> Unit,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onOpenSongDetail: (String) -> Unit,
    onOpenStudio: () -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenLegal: (LegalDocType) -> Unit,
    onSignOut: () -> Unit,
    bottomPadding: PaddingValues
) {
    if (onBack != null) BackHandler { onBack() }
    var showEditDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NexaBackground)
            .let { if (onBack != null) it.statusBarsPadding().navigationBarsPadding() else it },
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (onBack != null) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = NexaTextPrimary)
                    }
                    Text("Creator Profile", style = MaterialTheme.typography.titleLarge, color = NexaTextPrimary)
                }
            }
        }

        when (profileState) {
            is UiState.Loading -> item { NexaShimmerSkeletonList(count = 2) }
            is UiState.Error -> item { NexaErrorCard(profileState.message) }
            is UiState.Success -> {
                val profile = profileState.data
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = NexaSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, NexaBorder, RoundedCornerShape(22.dp))
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(NexaPrimary.copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Person, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(34.dp))
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = profile?.displayName ?: "Nexa Creator",
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = NexaTextPrimary
                                        )
                                        if (profile?.verified == true) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            VerifiedCreatorBadge()
                                        }
                                    }
                                    Text(
                                        text = "@${profile?.username ?: "creator"}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = NexaPrimaryGlow
                                    )
                                    Text(
                                        text = "${profile?.followerCount ?: 0} followers • ${discography.size} releases",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NexaTextMuted
                                    )
                                }
                                if (isOwnProfile) {
                                    IconButton(onClick = { showEditDialog = true }, modifier = Modifier.testTag("profile_edit_btn")) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit profile", tint = NexaPrimaryGlow)
                                    }
                                }
                            }
                            if (!profile?.bio.isNullOrBlank()) {
                                Text(profile!!.bio, style = MaterialTheme.typography.bodyMedium, color = NexaTextMuted)
                            }
                            if (!isOwnProfile && profile != null) {
                                Button(
                                    onClick = { onToggleFollow(profile.userId) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isFollowing) NexaSurfaceElevated else NexaPrimary
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (isFollowing) "Following" else "Follow Creator")
                                }
                            }
                        }
                    }
                }

                if (isOwnProfile) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onOpenStudio,
                                colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_open_studio_btn")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Studio & AI Lab")
                            }
                            OutlinedButton(
                                onClick = onOpenCatalog,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_open_catalog_btn")
                            ) {
                                Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("My Catalog", color = NexaTextPrimary)
                            }
                        }
                    }

                    if (isAdmin) {
                        item {
                            Surface(
                                onClick = onOpenAdmin,
                                shape = RoundedCornerShape(16.dp),
                                color = NexaPrimary.copy(alpha = 0.18f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, NexaPrimary, RoundedCornerShape(16.dp))
                                    .testTag("profile_open_admin_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = NexaPrimaryGlow)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Admin Moderation Queue", style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary)
                                        Text("Review tracks, DMCA copyright claims & creator strikes", style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Discography", style = MaterialTheme.typography.headlineSmall, color = NexaTextPrimary)
                }

                if (discography.isEmpty()) {
                    item {
                        NexaEmptyStateCard(
                            icon = Icons.Rounded.LibraryMusic,
                            title = "No published discography yet",
                            subtitle = "Published original releases will appear here."
                        )
                    }
                } else {
                    items(discography, key = { it.id }) { track ->
                        TrackRowCard(
                            track = track,
                            isCurrentTrack = playerState.currentTrack?.id == track.id,
                            isPlaying = playerState.isPlaying,
                            onPlayClick = { onPlayTrack(track, discography) },
                            onRowClick = { onOpenSongDetail(track.id) }
                        )
                    }
                }

                if (isOwnProfile) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = NexaSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, NexaBorder, RoundedCornerShape(18.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Legal & Account", style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenSettings() }
                                        .padding(vertical = 10.dp)
                                        .testTag("profile_open_settings_btn"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Account, Role & Security Settings", color = NexaTextPrimary, style = MaterialTheme.typography.bodyMedium)
                                }
                                LegalDocType.entries.forEach { doc ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenLegal(doc) }
                                            .padding(vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Gavel, contentDescription = null, tint = NexaTextMuted, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(doc.title, color = NexaTextPrimary, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                OutlinedButton(
                                    onClick = onSignOut,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                        .testTag("profile_sign_out_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = NexaError)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Sign Out", color = NexaError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val currentProfile = (profileState as? UiState.Success)?.data
    if (showEditDialog && currentProfile != null) {
        var editUsername by remember { mutableStateOf(currentProfile.username) }
        var editDisplay by remember { mutableStateOf(currentProfile.displayName) }
        var editBio by remember { mutableStateOf(currentProfile.bio) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = NexaSurfaceElevated,
            title = { Text("Edit Creator Profile", color = NexaTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = editUsername, onValueChange = { editUsername = it.take(30) }, label = { Text("Username") }, singleLine = true)
                    OutlinedTextField(value = editDisplay, onValueChange = { editDisplay = it.take(60) }, label = { Text("Artist / Display Name") }, singleLine = true)
                    OutlinedTextField(value = editBio, onValueChange = { editBio = it.take(300) }, label = { Text("Bio") }, minLines = 3)
                }
            },
            confirmButton = {
                Button(
                    onClick = { onUpdateProfile(editUsername, editDisplay, editBio) { showEditDialog = false } },
                    colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun AdminModerationScreen(
    tracksState: UiState<List<MusicTrack>>,
    reportsState: UiState<List<CopyrightReport>>,
    onBack: () -> Unit,
    onModerateTrack: (String, TrackStatus) -> Unit,
    onResolveReport: (CopyrightReport, ReportStatus, String, Boolean, Boolean) -> Unit,
    onVerifyCreator: (String, Boolean) -> Unit
) {
    BackHandler { onBack() }
    var tab by remember { mutableIntStateOf(0) }
    var activeReport by remember { mutableStateOf<CopyrightReport?>(null) }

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
            Text("Admin Moderation Queue", style = MaterialTheme.typography.titleLarge, color = NexaTextPrimary)
        }

        TabRow(selectedTabIndex = tab, containerColor = NexaSurface, contentColor = NexaPrimaryGlow) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Copyright Reports") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Catalog Moderation") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (tab == 0) {
                when (reportsState) {
                    is UiState.Loading -> item { NexaShimmerSkeletonList(count = 3) }
                    is UiState.Error -> item { NexaErrorCard(reportsState.message) }
                    is UiState.Success -> {
                        if (reportsState.data.isEmpty()) {
                            item {
                                NexaEmptyStateCard(
                                    icon = Icons.Rounded.Shield,
                                    title = "No copyright reports in queue",
                                    subtitle = "All submitted DMCA & copyright claims will appear here for review."
                                )
                            }
                        } else {
                            items(reportsState.data, key = { it.id }) { report ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = NexaSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, NexaBorder, RoundedCornerShape(16.dp))
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(report.trackTitle, style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary)
                                            Text(
                                                report.status,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (report.parsedStatus == ReportStatus.OPEN) NexaError else NexaSuccess
                                            )
                                        }
                                        Text(report.parsedReason.label, style = MaterialTheme.typography.labelMedium, color = NexaPrimaryGlow)
                                        Text(report.details, style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)
                                        if (report.parsedStatus == ReportStatus.OPEN) {
                                            Button(
                                                onClick = { activeReport = report },
                                                colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text("Review & Take Action")
                                            }
                                        } else if (report.adminNotes.isNotBlank()) {
                                            Text("Admin Notes: ${report.adminNotes}", style = MaterialTheme.typography.bodySmall, color = NexaSuccess)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                when (tracksState) {
                    is UiState.Loading -> item { NexaShimmerSkeletonList(count = 3) }
                    is UiState.Error -> item { NexaErrorCard(tracksState.message) }
                    is UiState.Success -> {
                        if (tracksState.data.isEmpty()) {
                            item {
                                NexaEmptyStateCard(
                                    icon = Icons.Rounded.LibraryMusic,
                                    title = "No tracks to moderate",
                                    subtitle = "Uploaded catalog tracks appear here for review."
                                )
                            }
                        } else {
                            items(tracksState.data, key = { it.id }) { track ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = NexaSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, NexaBorder, RoundedCornerShape(16.dp))
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("${track.title} — ${track.primaryArtist}", style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary)
                                        Text("Status: ${track.status} • SHA-256: ${track.sha256Hash.take(16)}…", style = MaterialTheme.typography.labelSmall, color = NexaTextMuted)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = { onModerateTrack(track.id, TrackStatus.PUBLISHED) }) {
                                                Text("Approve", color = NexaSuccess)
                                            }
                                            OutlinedButton(onClick = { onModerateTrack(track.id, TrackStatus.REMOVED) }) {
                                                Text("Remove", color = NexaError)
                                            }
                                            OutlinedButton(onClick = { onVerifyCreator(track.userId, true) }) {
                                                Text("Verify Artist", color = NexaPrimaryGlow)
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

    activeReport?.let { report ->
        var notes by remember { mutableStateOf("") }
        var takedown by remember { mutableStateOf(true) }
        var issueStrike by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { activeReport = null },
            containerColor = NexaSurfaceElevated,
            title = { Text("Moderate Copyright Claim", color = NexaTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Track: ${report.trackTitle}", color = NexaTextPrimary, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(value = notes, onValueChange = { notes = it.take(500) }, label = { Text("Admin resolution notes") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = takedown, onCheckedChange = { takedown = it })
                        Text("Takedown track (set REMOVED)", color = NexaTextPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = issueStrike, onCheckedChange = { issueStrike = it })
                        Text("Issue copyright strike (+1) to creator", color = NexaError, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResolveReport(report, ReportStatus.RESOLVED, notes.ifBlank { "Resolved by admin." }, takedown, issueStrike)
                        activeReport = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NexaError)
                ) { Text("Resolve Claim") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onResolveReport(report, ReportStatus.DISMISSED, notes.ifBlank { "Dismissed after review." }, false, false)
                        activeReport = null
                    }
                ) { Text("Dismiss") }
            }
        )
    }
}

@Composable
fun LegalPolicyScreen(
    docType: LegalDocType,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val body = when (docType) {
        LegalDocType.TERMS -> """
            NEXA MUSIC — TERMS OF SERVICE
            
            1. Original Creator Content
            Creators uploading audio to Nexa Music warrant that they hold 100% of the master recording and publishing rights, or possess documented licenses for every element in their track.
            
            2. Binary Integrity & Fingerprinting
            Every uploaded track undergoes client-side binary Magic Bytes inspection and SHA-256 cryptographic hashing to verify audio authenticity and deter fraudulent uploads.
            
            3. Validated Streams & Creator Earnings
            Only genuine listening sessions reaching the validated playback threshold (≥30 seconds) qualify for creator earnings ledgers. Automated play inflation violates these Terms and results in account termination.
            
            4. AI Music Lab & Audio Transcription
            Original compositions generated through the Nexa AI Music Lab (Lyria 3) and lyrics generated via Gemini Audio Transcription are labeled transparently in track metadata.
        """.trimIndent()

        LegalDocType.PRIVACY -> """
            NEXA MUSIC — PRIVACY POLICY
            
            1. Authentication & Account Security
            Nexa Music authenticates users via Google Sign-In through Android Jetpack Credential Manager and Firebase Authentication. Public creator profiles never expose email addresses or private contact data.
            
            2. On-Device Media Access
            Cover artwork and audio uploads rely on Android's zero-permission Photo Picker and Storage Access Framework (SAF). Nexa Music never requests broad device storage permissions. Microphone access is requested strictly when you initiate live vocal recording for AI transcription.
            
            3. Cloud Sync & Telemetry
            Your playlists, liked tracks, creator discography, and validated listening history are stored securely in Firebase Firestore under strict per-user security isolation rules.
        """.trimIndent()

        LegalDocType.DMCA -> """
            NEXA MUSIC — DMCA & COPYRIGHT POLICY
            
            1. Respect for Intellectual Property
            Nexa Music responds expeditiously to valid copyright infringement notices under the Digital Millennium Copyright Act (DMCA) and applicable global copyright laws.
            
            2. Reporting Infringement
            Any authenticated user may submit a structured Copyright Report directly from a track's detail screen. Reports include track ID, SHA-256 hash reference, claim category, and supporting evidence.
            
            3. Repeat Infringer & Strike Policy
            Verified copyright claims result in immediate track takedown (REMOVED status) and a recorded copyright strike against the uploading creator profile. Accounts accumulating repeated strikes face permanent suspension.
        """.trimIndent()
    }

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
            Text(docType.title, style = MaterialTheme.typography.titleLarge, color = NexaTextPrimary)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NexaSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NexaBorder, RoundedCornerShape(18.dp))
            ) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = NexaTextPrimary,
                    modifier = Modifier.padding(18.dp)
                )
            }
        }
    }
}
