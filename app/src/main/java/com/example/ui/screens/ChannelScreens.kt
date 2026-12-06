package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.audio.PlayerState
import com.example.model.CreatorProfile
import com.example.model.MusicTrack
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
import com.example.ui.theme.NexaSurfaceVariant
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextPrimary
import com.example.viewmodel.ChannelEditorState

/**
 * YouTube-Style Create & Customize Channel Page (`/channel/create` & `/channel/edit`):
 * - Zero-permission Photo Picker for Channel Banner (16:9) & circular Profile Photo (Avatar)
 * - Direct Firebase Storage upload with live preview
 * - Channel Name, unique @handle, Channel Description/Bio, and Social Links
 */
@Composable
fun ChannelSetupEditScreen(
    isEditMode: Boolean,
    state: ChannelEditorState,
    onBack: () -> Unit,
    onUpdateFields: ((ChannelEditorState) -> ChannelEditorState) -> Unit,
    onPickAvatarUri: (Uri) -> Unit,
    onPickBannerUri: (Uri) -> Unit,
    onSaveChannel: () -> Unit
) {
    BackHandler { onBack() }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onPickAvatarUri(uri) }

    val bannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onPickBannerUri(uri) }

    val previewBanner = state.pendingBanner?.localFileUri ?: state.existingBannerUrl
    val previewAvatar = state.pendingAvatar?.localFileUri ?: state.existingAvatarUrl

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
                text = if (isEditMode) "Customize Channel" else "Create Your Channel",
                style = MaterialTheme.typography.titleLarge,
                color = NexaTextPrimary,
                fontWeight = FontWeight.Bold
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Interactive Banner + Overlapping Circular Avatar Preview Card
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(NexaPrimary.copy(alpha = 0.55f), NexaSurfaceElevated, Color(0xFF140D2A))
                                )
                            )
                            .border(1.dp, NexaPrimary.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                            .clickable {
                                bannerPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("channel_pick_banner_box")
                    ) {
                        if (previewBanner.isNotBlank()) {
                            AsyncImage(
                                model = previewBanner,
                                contentDescription = "Channel banner preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.25f))
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.68f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (state.isInspectingBanner) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = NexaPrimaryGlow)
                                } else {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    text = if (previewBanner.isBlank()) "Upload Banner" else "Change Banner",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(42.dp))
                }

                // Overlapping Circular Avatar Picker
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 18.dp)
                        .clickable {
                            avatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("channel_pick_avatar_box")
                ) {
                    NexaChannelAvatar(
                        avatarUrl = previewAvatar,
                        name = state.channelName.ifBlank { "N" },
                        size = 86.dp,
                        borderColor = NexaBackground
                    )
                    Surface(
                        shape = CircleShape,
                        color = NexaPrimary,
                        modifier = Modifier
                            .size(30.dp)
                            .align(Alignment.BottomEnd)
                            .border(2.dp, NexaBackground, CircleShape)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state.isInspectingAvatar) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = "Upload profile photo", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            if (state.error != null) {
                NexaErrorCard(message = state.error)
            }

            OutlinedTextField(
                value = state.channelName,
                onValueChange = { v -> onUpdateFields { it.copy(channelName = v.take(60)) } },
                label = { Text("Channel Name *") },
                placeholder = { Text("e.g. Arijit Indie Studio") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("channel_name_input")
            )

            OutlinedTextField(
                value = state.handle,
                onValueChange = { v ->
                    val cleaned = v.removePrefix("@").replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(30)
                    onUpdateFields { it.copy(handle = cleaned) }
                },
                label = { Text("Unique @handle *") },
                prefix = { Text("@", color = NexaPrimaryGlow, fontWeight = FontWeight.Bold) },
                isError = state.handleAvailable == false,
                trailingIcon = {
                    when {
                        state.isCheckingHandle -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NexaPrimaryGlow)
                        state.handleAvailable == true -> Icon(Icons.Rounded.CheckCircle, contentDescription = "Handle available", tint = NexaSuccess)
                        state.handleAvailable == false -> Icon(Icons.Rounded.ErrorOutline, contentDescription = "Handle unavailable", tint = NexaError)
                    }
                },
                supportingText = {
                    val msg = state.handleCheckMessage
                        ?: "3–30 letters, numbers, underscores or hyphens. Used for /channel/@handle."
                    val tint = when {
                        state.handleAvailable == true -> NexaSuccess
                        state.handleAvailable == false -> NexaError
                        else -> NexaTextMuted
                    }
                    Text(msg, color = tint)
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("channel_handle_input")
            )

            OutlinedTextField(
                value = state.bio,
                onValueChange = { v -> onUpdateFields { it.copy(bio = v.take(300)) } },
                label = { Text("Channel Description / Bio") },
                placeholder = { Text("Tell listeners about your music, instruments, and story…") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("channel_bio_input")
            )

            OutlinedTextField(
                value = state.socialLinks,
                onValueChange = { v -> onUpdateFields { it.copy(socialLinks = v.take(400)) } },
                label = { Text("Social Links (Instagram, YouTube, Website)") },
                placeholder = { Text("instagram.com/yourhandle, spotify.com/...") },
                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, tint = NexaPrimaryGlow) },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("channel_links_input")
            )

            if (state.isSaving) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Uploading Channel artwork & publishing profile (${(state.saveProgress * 100).toInt()}%)…",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexaPrimaryGlow
                    )
                    LinearProgressIndicator(
                        progress = { state.saveProgress },
                        modifier = Modifier.fillMaxWidth(),
                        color = NexaPrimary,
                        trackColor = NexaSurfaceVariant
                    )
                }
            }

            Button(
                onClick = onSaveChannel,
                enabled = !state.isSaving &&
                    !state.isCheckingHandle &&
                    state.handleAvailable != false &&
                    state.channelName.trim().isNotEmpty() &&
                    state.handle.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("channel_save_submit_btn")
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Saving Channel…")
                } else {
                    Text(
                        text = if (isEditMode) "Save Channel Branding" else "Create Channel & Start Publishing",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

/**
 * Public YouTube-Style Channel Page (`/channel/[handle]` & Own "You" Channel Hub):
 * - Top 16:9 Channel Banner + overlapping circular Profile Photo
 * - Channel Name, Verified badge, @handle, Subscriber Count, Releases count
 * - Prominent Subscribe / Subscribed pill (or Customize Channel + Studio actions for own profile)
 * - 5 YouTube-style Tabs: Home, Songs (Audio), Videos (MP4), Playlists, About
 */
@Composable
fun PublicChannelScreen(
    profileState: UiState<CreatorProfile?>,
    discography: List<MusicTrack>,
    playlists: List<UserPlaylist>,
    isOwnProfile: Boolean,
    isAdmin: Boolean,
    isSubscribed: Boolean,
    playerState: PlayerState,
    onBack: (() -> Unit)? = null,
    onToggleSubscribe: (String) -> Unit,
    onCustomizeChannel: () -> Unit,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onPlayPlaylist: (List<MusicTrack>) -> Unit,
    onOpenSongDetail: (String) -> Unit,
    onOpenCreator: (String) -> Unit,
    onOpenStudio: () -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenLegal: (LegalDocType) -> Unit,
    onSignOut: () -> Unit,
    bottomPadding: PaddingValues
) {
    if (onBack != null) BackHandler { onBack() }
    var selectedTab by remember { mutableIntStateOf(0) }
    val channelTabs = listOf("Home", "Songs", "Videos", "Playlists", "About")

    val audioSongs = remember(discography) { discography.filter { !it.isVideo } }
    val musicVideos = remember(discography) { discography.filter { it.isVideo } }
    val trackById = remember(discography) { discography.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NexaBackground)
            .let { if (onBack != null) it.statusBarsPadding().navigationBarsPadding() else it },
        contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (onBack != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = NexaTextPrimary)
                    }
                    val title = (profileState as? UiState.Success)?.data?.effectiveChannelName ?: "Channel"
                    Text(title, style = MaterialTheme.typography.titleLarge, color = NexaTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        when (profileState) {
            is UiState.Loading -> item {
                Box(modifier = Modifier.padding(16.dp)) { NexaShimmerSkeletonList(count = 2) }
            }
            is UiState.Error -> item {
                Box(modifier = Modifier.padding(16.dp)) { NexaErrorCard(profileState.message) }
            }
            is UiState.Success -> {
                val profile = profileState.data

                // YouTube-Style Channel Banner + Circular Avatar Header
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(136.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(NexaPrimary.copy(alpha = 0.65f), NexaSurfaceElevated, Color(0xFF1A1038))
                                    )
                                )
                        ) {
                            if (!profile?.bannerUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = profile!!.bannerUrl,
                                    contentDescription = "Channel banner",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .align(Alignment.BottomCenter)
                                    .background(
                                        Brush.verticalGradient(listOf(Color.Transparent, NexaBackground))
                                    )
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .offset(y = (-24).dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            NexaChannelAvatar(
                                avatarUrl = profile?.avatarUrl.orEmpty(),
                                name = profile?.effectiveChannelName ?: "Nexa",
                                size = 80.dp,
                                borderColor = NexaBackground
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f).padding(bottom = 2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = profile?.effectiveChannelName ?: "Nexa Creator",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = NexaTextPrimary,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (profile?.verified == true) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        VerifiedCreatorBadge()
                                    }
                                }
                                Text(
                                    text = "@${profile?.username ?: "creator"} • ${formatCompactCount(profile?.followerCount ?: 0L)} subscribers • ${discography.size} releases",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NexaTextMuted,
                                    maxLines = 2
                                )
                            }
                        }

                        if (!profile?.bio.isNullOrBlank()) {
                            Text(
                                text = profile!!.bio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = NexaTextMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        // Prominent Action Row: Subscribe/Subscribed OR Customize Channel + Studio
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (isOwnProfile) {
                                Button(
                                    onClick = onCustomizeChannel,
                                    colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("channel_customize_btn")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (profile?.channelCreated == true) "Customize Channel" else "Create Channel")
                                }
                                OutlinedButton(
                                    onClick = onOpenStudio,
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("profile_open_studio_btn")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Studio", color = NexaTextPrimary)
                                }
                            } else if (profile != null) {
                                Button(
                                    onClick = { onToggleSubscribe(profile.userId) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSubscribed) NexaSurfaceElevated else Color.White,
                                        contentColor = if (isSubscribed) NexaTextPrimary else Color.Black
                                    ),
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("channel_subscribe_btn")
                                ) {
                                    Icon(
                                        imageVector = if (isSubscribed) Icons.Rounded.NotificationsActive else Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isSubscribed) "Subscribed" else "Subscribe",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Own Channel Quick Admin & Catalog shortcuts
                if (isOwnProfile && isAdmin) {
                    item {
                        Surface(
                            onClick = onOpenAdmin,
                            shape = RoundedCornerShape(16.dp),
                            color = NexaPrimary.copy(alpha = 0.18f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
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
                                    Text("Admin Command Center", style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary)
                                    Text("Moderation queue, copyright claims & creator strikes", style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)
                                }
                            }
                        }
                    }
                }

                // 5 YouTube-Style Channel Tabs: Home, Songs, Videos, Playlists, About
                item {
                    ScrollableTabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = NexaBackground,
                        contentColor = NexaPrimaryGlow,
                        edgePadding = 12.dp
                    ) {
                        channelTabs.forEachIndexed { idx, label ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                text = {
                                    Text(
                                        text = label,
                                        color = if (selectedTab == idx) NexaTextPrimary else NexaTextMuted,
                                        fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("channel_tab_${label.lowercase()}")
                            )
                        }
                    }
                }

                when (selectedTab) {
                    // HOME TAB (Featured latest widescreen release + full catalog)
                    0 -> {
                        if (discography.isEmpty()) {
                            item {
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    NexaEmptyStateCard(
                                        icon = Icons.Rounded.LibraryMusic,
                                        title = "No releases on this channel yet",
                                        subtitle = if (isOwnProfile) {
                                            "Tap the center + button to publish your first Audio Song or MP4 Music Video."
                                        } else {
                                            "Subscribe to get notified when this creator releases new music."
                                        }
                                    )
                                }
                            }
                        } else {
                            item {
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    YouTubeMediaFeedCard(
                                        track = discography.first(),
                                        isCurrentTrack = playerState.currentTrack?.id == discography.first().id,
                                        isPlaying = playerState.isPlaying,
                                        onPlayClick = { onPlayTrack(discography.first(), discography) },
                                        onCardClick = { onOpenSongDetail(discography.first().id) },
                                        onCreatorClick = onOpenCreator
                                    )
                                }
                            }
                            if (discography.size > 1) {
                                items(discography.drop(1), key = { "ch_home_${it.id}" }) { track ->
                                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                        TrackRowCard(
                                            track = track,
                                            isCurrentTrack = playerState.currentTrack?.id == track.id,
                                            isPlaying = playerState.isPlaying,
                                            onPlayClick = { onPlayTrack(track, discography) },
                                            onRowClick = { onOpenSongDetail(track.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // SONGS (AUDIO) TAB
                    1 -> {
                        if (audioSongs.isEmpty()) {
                            item {
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    NexaEmptyStateCard(
                                        icon = Icons.Rounded.LibraryMusic,
                                        title = "No Audio Songs yet",
                                        subtitle = "Published MP3, WAV, and AAC audio tracks appear here."
                                    )
                                }
                            }
                        } else {
                            items(audioSongs, key = { "ch_song_${it.id}" }) { track ->
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    TrackRowCard(
                                        track = track,
                                        isCurrentTrack = playerState.currentTrack?.id == track.id,
                                        isPlaying = playerState.isPlaying,
                                        onPlayClick = { onPlayTrack(track, audioSongs) },
                                        onRowClick = { onOpenSongDetail(track.id) }
                                    )
                                }
                            }
                        }
                    }

                    // VIDEOS (MP4) TAB
                    2 -> {
                        if (musicVideos.isEmpty()) {
                            item {
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    NexaEmptyStateCard(
                                        icon = Icons.Rounded.Videocam,
                                        title = "No Music Videos yet",
                                        subtitle = "Published HD MP4 music videos from this channel appear here."
                                    )
                                }
                            }
                        } else {
                            items(musicVideos, key = { "ch_vid_${it.id}" }) { video ->
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    YouTubeMediaFeedCard(
                                        track = video,
                                        isCurrentTrack = playerState.currentTrack?.id == video.id,
                                        isPlaying = playerState.isPlaying,
                                        onPlayClick = { onPlayTrack(video, musicVideos) },
                                        onCardClick = { onOpenSongDetail(video.id) },
                                        onCreatorClick = onOpenCreator
                                    )
                                }
                            }
                        }
                    }

                    // PLAYLISTS TAB
                    3 -> {
                        if (playlists.isEmpty()) {
                            item {
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    NexaEmptyStateCard(
                                        icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                        title = "No channel playlists yet",
                                        subtitle = "Curated playlists created in your Library will appear here."
                                    )
                                }
                            }
                        } else {
                            items(playlists, key = { "ch_pl_${it.id}" }) { pl ->
                                val resolved = pl.trackIds.mapNotNull { trackById[it] }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = NexaSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .border(1.dp, NexaBorder, RoundedCornerShape(16.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pl.name, style = MaterialTheme.typography.titleMedium, color = NexaTextPrimary)
                                            Text(
                                                text = "${pl.trackIds.size} items" + if (pl.description.isNotBlank()) " • ${pl.description}" else "",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = NexaTextMuted
                                            )
                                        }
                                        IconButton(
                                            onClick = { if (resolved.isNotEmpty()) onPlayPlaylist(resolved) },
                                            enabled = resolved.isNotEmpty()
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play playlist", tint = NexaPrimaryGlow)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ABOUT TAB
                    else -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = NexaSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .border(1.dp, NexaBorder, RoundedCornerShape(18.dp))
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Info, contentDescription = null, tint = NexaPrimaryGlow)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("About ${profile?.effectiveChannelName ?: "Channel"}", style = MaterialTheme.typography.titleMedium, color = NexaTextPrimary)
                                    }
                                    Text(
                                        text = profile?.bio?.ifBlank { "No channel description added yet." } ?: "No channel description added yet.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = NexaTextPrimary
                                    )
                                    if (!profile?.socialLinks.isNullOrBlank()) {
                                        Text("Links", style = MaterialTheme.typography.labelLarge, color = NexaPrimaryGlow)
                                        Text(profile!!.socialLinks, style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)
                                    }
                                    val totalViews = discography.sumOf { it.validatedPlays }
                                    Text(
                                        text = "Stats: ${formatCompactCount(profile?.followerCount ?: 0L)} subscribers • ${formatCompactCount(totalViews)} validated views • ${audioSongs.size} songs • ${musicVideos.size} videos",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NexaTextMuted
                                    )
                                    if (profile?.verified == true) {
                                        Text("Verified Original Creator on NEXA MUSIC", style = MaterialTheme.typography.labelMedium, color = NexaSuccess)
                                    }
                                }
                            }
                        }

                        if (isOwnProfile) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = NexaSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .border(1.dp, NexaBorder, RoundedCornerShape(18.dp))
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Creator Tools, Legal & Account", style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onOpenCatalog() }
                                                .padding(vertical = 10.dp)
                                                .testTag("profile_open_catalog_btn"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text("My Catalog & Draft Manager", color = NexaTextPrimary, style = MaterialTheme.typography.bodyMedium)
                                        }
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
        }
    }
}

/**
 * Clean Guest Mode Profile Screen for the `You` tab:
 * - Shows local guest session badge & Play Store Explicit Filter status
 * - Prominent "Sign In / Create Your Channel" CTA card
 * - Local guest listening history (automatically synced to Firestore upon Google Sign-In)
 * - Terms, Privacy, and DMCA policy links
 */
@Composable
fun GuestProfileScreen(
    guestSessionId: String,
    recentTracks: List<MusicTrack>,
    playerState: PlayerState,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onOpenSongDetail: (String) -> Unit,
    onSignInClick: () -> Unit,
    onOpenLegal: (LegalDocType) -> Unit,
    bottomPadding: PaddingValues
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NexaBackground)
            .testTag("guest_profile_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 14.dp,
            bottom = bottomPadding.calculateBottomPadding() + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = NexaSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NexaPrimary.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(NexaPrimary.copy(alpha = 0.22f))
                                .border(1.dp, NexaPrimaryGlow.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(32.dp))
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Guest Listener", style = MaterialTheme.typography.headlineSmall, color = NexaTextPrimary, fontWeight = FontWeight.Bold)
                            Text("Session: ${guestSessionId.take(18)}", style = MaterialTheme.typography.labelSmall, color = NexaTextMuted)
                            Text("Safe Mode: Explicit Tracks Hidden", style = MaterialTheme.typography.labelSmall, color = NexaSuccess)
                        }
                    }

                    Text(
                        text = "Sign in with Google to create your NEXA MUSIC Channel, upload MP3/WAV songs or 100 MB HD MP4 music videos, subscribe to artists, like tracks, and post comments.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NexaTextMuted
                    )

                    Button(
                        onClick = onSignInClick,
                        colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("guest_profile_sign_in_btn")
                    ) {
                        Icon(Icons.Rounded.Login, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign In / Create Channel", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = NexaPrimaryGlow)
                Text("Guest Listening History", style = MaterialTheme.typography.headlineSmall, color = NexaTextPrimary)
            }
        }

        if (recentTracks.isEmpty()) {
            item {
                NexaEmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = "No songs played yet",
                    subtitle = "Stream any audio track or MP4 music video on Home or Search. Your local history will merge automatically when you sign in."
                )
            }
        } else {
            items(recentTracks, key = { "guest_rec_${it.id}" }) { track ->
                TrackRowCard(
                    track = track,
                    isCurrentTrack = playerState.currentTrack?.id == track.id,
                    isPlaying = playerState.isPlaying,
                    onPlayClick = { onPlayTrack(track, recentTracks) },
                    onRowClick = { onOpenSongDetail(track.id) }
                )
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NexaSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NexaBorder, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Legal & Safety", style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary)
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
                }
            }
        }
    }
}

/**
 * Signed-in YouTube-Style `You` Profile Hub (`/profile`):
 * - If Logged In (No Channel): Displays listener header + inline "Create Your Channel" card
 *   (Channel Name, unique @handle with live check, Avatar & Banner pickers) that immediately
 *   unlocks Creator Mode and reveals the center `+` Create/Upload button upon saving.
 * - If Creator (`channelCreated == true`): Displays prominent "Your Channel" and "Creator Studio" links,
 *   plus channel overview & discography shortcut.
 * - If Admin (`role == 'admin'`): Displays conditional "Admin Panel" button for reports & moderation.
 */
@Composable
fun YouProfileHubScreen(
    profileState: UiState<CreatorProfile?>,
    displayName: String,
    email: String,
    hasCreatedChannel: Boolean,
    isAdmin: Boolean,
    recentTracks: List<MusicTrack>,
    channelEditorState: ChannelEditorState,
    playerState: PlayerState,
    onUpdateChannelFields: ((ChannelEditorState) -> ChannelEditorState) -> Unit,
    onPickAvatarUri: (Uri) -> Unit,
    onPickBannerUri: (Uri) -> Unit,
    onSaveNewChannel: () -> Unit,
    onOpenYourChannel: () -> Unit,
    onOpenCreatorStudio: () -> Unit,
    onCustomizeChannel: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLegal: (LegalDocType) -> Unit,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onOpenSongDetail: (String) -> Unit,
    onSignOut: () -> Unit,
    bottomPadding: PaddingValues
) {
    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onPickAvatarUri(uri) }

    val bannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onPickBannerUri(uri) }

    val profile = (profileState as? UiState.Success)?.data
    val previewBanner = channelEditorState.pendingBanner?.localFileUri ?: channelEditorState.existingBannerUrl
    val previewAvatar = channelEditorState.pendingAvatar?.localFileUri ?: channelEditorState.existingAvatarUrl

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NexaBackground)
            .testTag("you_profile_hub_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomPadding.calculateBottomPadding() + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // User Identity Header
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = NexaSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NexaBorder, RoundedCornerShape(22.dp))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexaChannelAvatar(
                        avatarUrl = profile?.avatarUrl.orEmpty(),
                        name = profile?.effectiveChannelName ?: displayName,
                        size = 64.dp
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = profile?.effectiveChannelName ?: displayName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = NexaTextPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (profile?.verified == true) {
                                Spacer(modifier = Modifier.width(6.dp))
                                VerifiedCreatorBadge()
                            }
                        }
                        Text(
                            text = if (hasCreatedChannel) {
                                "@${profile?.username.orEmpty()} • ${formatCompactCount(profile?.followerCount ?: 0L)} subscribers"
                            } else {
                                email.ifBlank { "NEXA MUSIC Listener" }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasCreatedChannel) NexaPrimaryGlow else NexaTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Branch A: Logged-in Listener without a Channel -> Inline YouTube-Style "Create Your Channel" Card
        if (!hasCreatedChannel) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = NexaSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NexaPrimary.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
                        .testTag("you_create_channel_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Create Your Channel",
                            style = MaterialTheme.typography.titleLarge,
                            color = NexaTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Set up your public Channel Name, unique @handle, Avatar, and Banner to unlock Creator Mode and the center + Upload button.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexaTextMuted
                        )

                        // Compact Banner + Avatar Pickers
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(104.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(NexaPrimary.copy(alpha = 0.5f), NexaSurfaceElevated)
                                            )
                                        )
                                        .border(1.dp, NexaBorder, RoundedCornerShape(16.dp))
                                        .clickable {
                                            bannerPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                        .testTag("you_pick_banner_box")
                                ) {
                                    if (previewBanner.isNotBlank()) {
                                        AsyncImage(
                                            model = previewBanner,
                                            contentDescription = "Channel banner preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.Black.copy(alpha = 0.68f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                            Text(if (previewBanner.isBlank()) "Banner" else "Change", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(28.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = 14.dp)
                                    .clickable {
                                        avatarPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .testTag("you_pick_avatar_box")
                            ) {
                                NexaChannelAvatar(
                                    avatarUrl = previewAvatar,
                                    name = channelEditorState.channelName.ifBlank { displayName },
                                    size = 66.dp,
                                    borderColor = NexaSurface
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = NexaPrimary,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .align(Alignment.BottomEnd)
                                        .border(2.dp, NexaSurface, CircleShape)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.CameraAlt, contentDescription = "Pick avatar", tint = Color.White, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                        }

                        if (channelEditorState.error != null) {
                            NexaErrorCard(message = channelEditorState.error)
                        }

                        OutlinedTextField(
                            value = channelEditorState.channelName,
                            onValueChange = { v -> onUpdateChannelFields { it.copy(channelName = v.take(60)) } },
                            label = { Text("Channel Name *") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("you_channel_name_input")
                        )

                        OutlinedTextField(
                            value = channelEditorState.handle,
                            onValueChange = { v ->
                                val cleaned = v.removePrefix("@").replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(30)
                                onUpdateChannelFields { it.copy(handle = cleaned) }
                            },
                            label = { Text("Unique @handle *") },
                            prefix = { Text("@", color = NexaPrimaryGlow, fontWeight = FontWeight.Bold) },
                            isError = channelEditorState.handleAvailable == false,
                            trailingIcon = {
                                when {
                                    channelEditorState.isCheckingHandle -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NexaPrimaryGlow)
                                    channelEditorState.handleAvailable == true -> Icon(Icons.Rounded.CheckCircle, contentDescription = "Handle available", tint = NexaSuccess)
                                    channelEditorState.handleAvailable == false -> Icon(Icons.Rounded.ErrorOutline, contentDescription = "Handle taken", tint = NexaError)
                                }
                            },
                            supportingText = {
                                val msg = channelEditorState.handleCheckMessage ?: "3–30 alphanumeric characters"
                                val tint = when {
                                    channelEditorState.handleAvailable == true -> NexaSuccess
                                    channelEditorState.handleAvailable == false -> NexaError
                                    else -> NexaTextMuted
                                }
                                Text(msg, color = tint)
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("you_channel_handle_input")
                        )

                        if (channelEditorState.isSaving) {
                            LinearProgressIndicator(
                                progress = { channelEditorState.saveProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = NexaPrimary,
                                trackColor = NexaSurfaceVariant
                            )
                        }

                        Button(
                            onClick = onSaveNewChannel,
                            enabled = !channelEditorState.isSaving &&
                                !channelEditorState.isCheckingHandle &&
                                channelEditorState.handleAvailable != false &&
                                channelEditorState.channelName.trim().isNotEmpty() &&
                                channelEditorState.handle.trim().length >= 3,
                            colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("you_create_channel_submit_btn")
                        ) {
                            if (channelEditorState.isSaving) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Creating Channel…")
                            } else {
                                Text("Create Channel & Unlock Creator Mode", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            // Branch B: Creator Mode Unlocked -> Prominent "Your Channel" & "Creator Studio" Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenYourChannel,
                        colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("you_your_channel_btn")
                    ) {
                        Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Your Channel", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onOpenCreatorStudio,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("you_creator_studio_btn")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Creator Studio", color = NexaTextPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                Surface(
                    onClick = onCustomizeChannel,
                    shape = RoundedCornerShape(16.dp),
                    color = NexaSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NexaBorder, RoundedCornerShape(16.dp))
                        .testTag("you_customize_channel_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, tint = NexaPrimaryGlow)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Customize Channel Branding", style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary)
                            Text("Update banner, profile photo, @handle, bio & social links", style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)
                        }
                    }
                }
            }
        }

        // Conditional Admin Panel (ONLY shown when user.role == 'admin')
        if (isAdmin) {
            item {
                Surface(
                    onClick = onOpenAdminPanel,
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
                            Text("Admin Panel", style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary, fontWeight = FontWeight.Bold)
                            Text("Manage copyright reports, catalog moderation & creator strikes", style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)
                        }
                    }
                }
            }
        }

        // Recent Listening History
        if (recentTracks.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = NexaPrimaryGlow)
                    Text("Recently Played", style = MaterialTheme.typography.titleLarge, color = NexaTextPrimary, fontWeight = FontWeight.Bold)
                }
            }
            items(recentTracks.take(6), key = { "you_rec_${it.id}" }) { track ->
                TrackRowCard(
                    track = track,
                    isCurrentTrack = playerState.currentTrack?.id == track.id,
                    isPlaying = playerState.isPlaying,
                    onPlayClick = { onPlayTrack(track, recentTracks) },
                    onRowClick = { onOpenSongDetail(track.id) }
                )
            }
        }

        // Account, Legal & Sign Out
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NexaSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NexaBorder, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Account & Legal", style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary)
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


