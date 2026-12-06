package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.NexaAudioEngine
import com.example.data.NexaRoleGuard
import com.example.firebase.onGoogleSignInClicked
import com.example.firebase.signOutUser
import com.example.model.MediaType
import com.example.model.UiState
import com.example.model.UserRole
import com.example.ui.components.CreateActionBottomSheet
import com.example.ui.components.FloatingMiniPlayer
import com.example.ui.components.GuestSignInPromptSheet
import com.example.ui.screens.AccountSettingsScreen
import com.example.ui.screens.AdminCommandCenterScreen
import com.example.ui.screens.AuthLandingScreen
import com.example.ui.screens.CatalogManagerScreen
import com.example.ui.screens.ChannelSetupEditScreen
import com.example.ui.screens.CreatorStudioScreen
import com.example.ui.screens.EditTrackScreen
import com.example.ui.screens.FullScreenPlayerScreen
import com.example.ui.screens.GuestProfileScreen
import com.example.ui.screens.HomeDiscoveryScreen
import com.example.ui.screens.LegalDocType
import com.example.ui.screens.LegalPolicyScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NotificationsInboxScreen
import com.example.ui.screens.PublicChannelScreen
import com.example.ui.screens.RoleAccessGateScreen
import com.example.ui.screens.SearchCatalogScreen
import com.example.ui.screens.SmartUploadWizardScreen
import com.example.ui.screens.SongDetailScreen
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.screens.YouProfileHubScreen
import com.example.ui.theme.NexaBackground
import com.example.ui.theme.NexaError
import com.example.ui.theme.NexaPrimary
import com.example.ui.theme.NexaPrimaryGlow
import com.example.ui.theme.NexaSurface
import com.example.ui.theme.NexaSurfaceElevated
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextPrimary
import com.example.viewmodel.NexaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    SUBSCRIPTIONS("Subscriptions", Icons.Rounded.Subscriptions),
    LIBRARY("Library", Icons.Rounded.LibraryMusic),
    YOU("You", Icons.Rounded.Person)
}

sealed interface OverlayRoute {
    data object FullPlayer : OverlayRoute
    data object SearchOverlay : OverlayRoute
    data object Notifications : OverlayRoute
    data object UploadStudio : OverlayRoute
    data class ChannelEditor(val isEdit: Boolean) : OverlayRoute
    data class SongDetail(val trackId: String) : OverlayRoute
    data class CreatorDetail(val creatorId: String) : OverlayRoute
    data object StudioDashboard : OverlayRoute
    data object CatalogManager : OverlayRoute
    data class EditTrack(val trackId: String) : OverlayRoute
    data object AdminQueue : OverlayRoute
    data object AccountSettings : OverlayRoute
    data class LegalDoc(val docType: LegalDocType) : OverlayRoute
}

@Composable
fun NexaAppRoot() {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }

    // Hoisted single shared audio/video engine so upgrading from Guest Mode to Google Sign-In
    // never interrupts active playback, video surface, or the listening queue!
    val sharedAudioEngine = remember(appContext) {
        NexaAudioEngine(
            context = appContext,
            resolveStreamSource = { Result.failure(IllegalStateException("Initializing audio engine…")) },
            onStartListeningSession = { _, _ -> Result.success("") },
            onListeningHeartbeat = { _, _ -> Result.success(Unit) },
            onValidateListeningEvent = { _, _, _ -> Result.success(false) }
        )
    }

    DisposableEffect(sharedAudioEngine) {
        onDispose { sharedAudioEngine.release() }
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var guestModeActive by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                guestModeActive = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val firebaseUser = currentUser
    if (firebaseUser == null && !guestModeActive) {
        AuthLandingScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
                guestModeActive = false
            },
            onContinueAsGuest = {
                guestModeActive = true
            }
        )
    } else {
        val isGuestMode = firebaseUser == null
        val activeUid = firebaseUser?.uid ?: "guest_local_session"
        val activeName = firebaseUser?.displayName?.takeIf { it.isNotBlank() }
            ?: if (isGuestMode) "Guest Listener" else "Nexa Creator"
        val activeEmail = firebaseUser?.email.orEmpty()
        key(activeUid) {
            NexaAuthenticatedShell(
                currentUserId = activeUid,
                isGuestMode = isGuestMode,
                displayName = activeName,
                email = activeEmail,
                emailVerified = firebaseUser?.isEmailVerified ?: false,
                photoUrl = firebaseUser?.photoUrl?.toString(),
                sharedAudioEngine = sharedAudioEngine,
                onAuthUpgraded = {
                    currentUser = Firebase.auth.currentUser
                    guestModeActive = false
                },
                onExitGuest = {
                    guestModeActive = false
                }
            )
        }
    }
}

@Composable
private fun NexaAuthenticatedShell(
    currentUserId: String,
    isGuestMode: Boolean,
    displayName: String,
    email: String,
    emailVerified: Boolean,
    photoUrl: String?,
    sharedAudioEngine: NexaAudioEngine,
    onAuthUpgraded: () -> Unit,
    onExitGuest: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: NexaViewModel = viewModel(
        key = "${currentUserId}_$isGuestMode",
        factory = NexaViewModel.provideFactory(
            appContext = context.applicationContext,
            currentUserId = currentUserId,
            isGuestMode = isGuestMode,
            displayName = displayName,
            photoUrl = photoUrl,
            sharedAudioEngine = sharedAudioEngine
        )
    )

    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val publishedTracksState by viewModel.publishedTracksState.collectAsStateWithLifecycle()
    val myCreatorTracksState by viewModel.myCreatorTracksState.collectAsStateWithLifecycle()
    val playlistsState by viewModel.playlistsState.collectAsStateWithLifecycle()
    val likedTracksState by viewModel.likedTracksState.collectAsStateWithLifecycle()
    val userRatingsMap by viewModel.userRatingsMap.collectAsStateWithLifecycle()
    val hasSamplePreviewLoaded by viewModel.hasSamplePreviewLoaded.collectAsStateWithLifecycle()
    val recentPlaysState by viewModel.recentPlaysState.collectAsStateWithLifecycle()
    val followingState by viewModel.followingState.collectAsStateWithLifecycle()
    val subscribedCreators by viewModel.subscribedCreatorsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val unreadNotificationCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val activeTrackCommentsState by viewModel.activeTrackCommentsState.collectAsStateWithLifecycle()
    val adminTracksState by viewModel.adminTracksState.collectAsStateWithLifecycle()
    val adminCreatorsState by viewModel.adminCreatorsState.collectAsStateWithLifecycle()
    val moderationAuditLogsState by viewModel.moderationAuditLogsState.collectAsStateWithLifecycle()
    val rightsAuditLogsState by viewModel.rightsAuditLogsState.collectAsStateWithLifecycle()
    val adminOverviewMetrics by viewModel.adminOverviewMetrics.collectAsStateWithLifecycle()
    val copyrightReportsState by viewModel.copyrightReportsState.collectAsStateWithLifecycle()
    val analytics by viewModel.creatorAnalytics.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()

    val myProfile = (myProfileState as? UiState.Success)?.data
    val activeRole = if (isAdmin) UserRole.ADMIN else (myProfile?.parsedRole ?: UserRole.CREATOR)
    val canAccessStudio = !isGuestMode && NexaRoleGuard.canAccessStudio(activeRole)
    val canUpload = !isGuestMode && NexaRoleGuard.canUploadTrack(
        role = activeRole,
        strikesCount = myProfile?.strikesCount ?: 0L,
        restricted = myProfile?.restricted ?: false
    )
    val hasCreatedChannel = !isGuestMode && myProfile?.channelCreated == true

    var guestPromptReason by remember { mutableStateOf<String?>(null) }
    var guestSignInLoading by remember { mutableStateOf(false) }
    var guestSignInError by remember { mutableStateOf<String?>(null) }

    fun requireSignedIn(reason: String, action: () -> Unit) {
        if (isGuestMode) {
            guestSignInError = null
            guestPromptReason = reason
        } else {
            action()
        }
    }

    fun performSecureLogout() {
        if (isGuestMode) {
            onExitGuest()
            return
        }
        signOutUser(
            credentialManager = credentialManager,
            scope = scope,
            onBeforeSignOut = { viewModel.stopPlaybackForSignOut() }
        )
    }

    val homeGenre by viewModel.homeGenre.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchGenre by viewModel.searchGenre.collectAsStateWithLifecycle()
    val searchLanguage by viewModel.searchLanguage.collectAsStateWithLifecycle()
    val searchResultsState by viewModel.searchResultsState.collectAsStateWithLifecycle()

    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val uploadState by viewModel.uploadState.collectAsStateWithLifecycle()
    val channelEditorState by viewModel.channelEditorState.collectAsStateWithLifecycle()
    val transcriptionState by viewModel.transcriptionState.collectAsStateWithLifecycle()
    val musicGenState by viewModel.musicGenState.collectAsStateWithLifecycle()
    val viewedCreatorState by viewModel.viewedCreatorState.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(MainTab.HOME) }
    var overlayStack by remember { mutableStateOf<List<OverlayRoute>>(emptyList()) }
    var showCreateSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    var lastToastIsError by remember { mutableStateOf(false) }

    fun pushOverlay(route: OverlayRoute) {
        overlayStack = overlayStack + route
    }

    fun popOverlay() {
        if (overlayStack.isNotEmpty()) {
            overlayStack = overlayStack.dropLast(1)
        }
    }

    fun openChannelEditor(isEdit: Boolean) {
        viewModel.initChannelEditor(myProfile)
        pushOverlay(OverlayRoute.ChannelEditor(isEdit = isEdit))
    }

    fun openUploadFor(mediaType: MediaType) {
        if (!hasCreatedChannel) {
            openChannelEditor(isEdit = false)
            return
        }
        viewModel.prepareUploadForMediaType(mediaType)
        pushOverlay(OverlayRoute.UploadStudio)
    }

    fun openCreatorChannel(creatorId: String) {
        viewModel.loadCreatorProfile(creatorId)
        pushOverlay(OverlayRoute.CreatorDetail(creatorId))
    }

    // Android Hardware Back Button Handler:
    // 1. Dismisses Guest Sign-In Prompt sheet or Center `+` Create bottom sheet if open.
    // 2. Closes Full-Screen Player, Channel Editor, Upload Studio, Notifications, or any active overlay.
    // 3. Returns to the Home tab before allowing the OS to exit the app.
    BackHandler(enabled = guestPromptReason != null) {
        guestPromptReason = null
    }
    BackHandler(enabled = guestPromptReason == null && showCreateSheet) {
        showCreateSheet = false
    }
    BackHandler(enabled = guestPromptReason == null && !showCreateSheet && overlayStack.isNotEmpty()) {
        popOverlay()
    }
    BackHandler(enabled = guestPromptReason == null && !showCreateSheet && overlayStack.isEmpty() && activeTab != MainTab.HOME) {
        activeTab = MainTab.HOME
    }

    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { event ->
            lastToastIsError = event.isError
            snackbarHostState.showSnackbar(
                message = event.message,
                duration = SnackbarDuration.Short
            )
        }
    }

    val allKnownTracks = remember(publishedTracksState, myCreatorTracksState) {
        val pub = (publishedTracksState as? UiState.Success)?.data.orEmpty()
        val mine = (myCreatorTracksState as? UiState.Success)?.data.orEmpty()
        (pub + mine).distinctBy { it.id }
    }
    val likedIds = remember(likedTracksState) {
        (likedTracksState as? UiState.Success)?.data.orEmpty().map { it.trackId }.toSet()
    }
    val followingIds = remember(followingState) {
        (followingState as? UiState.Success)?.data.orEmpty().map { it.creatorId }.toSet()
    }
    val playlists = (playlistsState as? UiState.Success)?.data.orEmpty()

    Box(modifier = Modifier.fillMaxSize().background(NexaBackground)) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 720.dp

            Scaffold(
                containerColor = NexaBackground,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = if (lastToastIsError) NexaError else NexaSurfaceElevated,
                            contentColor = NexaTextPrimary
                        )
                    }
                },
                bottomBar = {
                    if (!useNavRail) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (playerState.currentTrack != null) {
                                FloatingMiniPlayer(
                                    playerState = playerState,
                                    onTogglePlay = { viewModel.audioEngine.togglePlayPause() },
                                    onNext = { viewModel.audioEngine.playNext() },
                                    onExpand = { pushOverlay(OverlayRoute.FullPlayer) },
                                    onSelectViewMode = { mode ->
                                        viewModel.audioEngine.setViewMode(mode)
                                        if (mode == com.example.audio.PlayerViewMode.VIDEO) {
                                            pushOverlay(OverlayRoute.FullPlayer)
                                        }
                                    }
                                )
                            }
                            NavigationBar(
                                containerColor = NexaSurface,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                val navItemColors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = NexaPrimaryGlow,
                                    indicatorColor = NexaPrimary,
                                    unselectedIconColor = NexaTextMuted,
                                    unselectedTextColor = NexaTextMuted
                                )

                                // Slot 1: Home
                                NavigationBarItem(
                                    selected = activeTab == MainTab.HOME,
                                    onClick = { activeTab = MainTab.HOME },
                                    icon = { Icon(MainTab.HOME.icon, contentDescription = MainTab.HOME.label) },
                                    label = { Text(MainTab.HOME.label) },
                                    colors = navItemColors,
                                    modifier = Modifier.testTag("nav_tab_home")
                                )

                                // Slot 2: Subscriptions
                                NavigationBarItem(
                                    selected = activeTab == MainTab.SUBSCRIPTIONS,
                                    onClick = { activeTab = MainTab.SUBSCRIPTIONS },
                                    icon = { Icon(MainTab.SUBSCRIPTIONS.icon, contentDescription = MainTab.SUBSCRIPTIONS.label) },
                                    label = { Text("Subs") },
                                    colors = navItemColors,
                                    modifier = Modifier.testTag("nav_tab_subscriptions")
                                )

                                // Conditional Center `+` Create/Upload Button:
                                // Hidden for Guests and Listeners without a Channel; unlocked immediately once Channel is created!
                                if (hasCreatedChannel) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(64.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.Transparent,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        colors = listOf(NexaPrimary, NexaPrimaryGlow)
                                                    )
                                                )
                                                .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                                .clickable { showCreateSheet = true }
                                                .testTag("nav_center_create_btn")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = "Create or Upload",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(30.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Slot 3/4: Library
                                NavigationBarItem(
                                    selected = activeTab == MainTab.LIBRARY,
                                    onClick = { activeTab = MainTab.LIBRARY },
                                    icon = { Icon(MainTab.LIBRARY.icon, contentDescription = MainTab.LIBRARY.label) },
                                    label = { Text(MainTab.LIBRARY.label) },
                                    colors = navItemColors,
                                    modifier = Modifier.testTag("nav_tab_library")
                                )

                                // Slot 4/5: You (Profile / Channel Hub)
                                NavigationBarItem(
                                    selected = activeTab == MainTab.YOU,
                                    onClick = { activeTab = MainTab.YOU },
                                    icon = { Icon(MainTab.YOU.icon, contentDescription = MainTab.YOU.label) },
                                    label = { Text(MainTab.YOU.label) },
                                    colors = navItemColors,
                                    modifier = Modifier.testTag("nav_tab_you")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = NexaSurface,
                            header = {
                                if (hasCreatedChannel) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    FloatingActionButton(
                                        onClick = { showCreateSheet = true },
                                        containerColor = NexaPrimary,
                                        contentColor = Color.White,
                                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                                        modifier = Modifier.testTag("nav_rail_create_btn")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Create or Upload")
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            },
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(if (tab == MainTab.SUBSCRIPTIONS) "Subs" else tab.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        selectedTextColor = NexaPrimaryGlow,
                                        indicatorColor = NexaPrimary,
                                        unselectedIconColor = NexaTextMuted,
                                        unselectedTextColor = NexaTextMuted
                                    )
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        val contentPad = if (useNavRail) {
                            PaddingValues(bottom = if (playerState.currentTrack != null) 88.dp else 16.dp)
                        } else {
                            innerPadding
                        }

                        when (activeTab) {
                            MainTab.HOME -> HomeDiscoveryScreen(
                                publishedTracksState = publishedTracksState,
                                selectedFilter = homeGenre,
                                playerState = playerState,
                                hasSamplePreviewLoaded = hasSamplePreviewLoaded,
                                unreadNotificationCount = unreadNotificationCount,
                                onSelectFilter = viewModel::setHomeGenre,
                                onOpenSearch = { pushOverlay(OverlayRoute.SearchOverlay) },
                                onOpenNotifications = {
                                    requireSignedIn("Sign in to view your channel notifications and moderation alerts.") {
                                        pushOverlay(OverlayRoute.Notifications)
                                    }
                                },
                                onPlayTrack = { track, queue -> viewModel.audioEngine.playTrack(track, queue) },
                                onOpenSongDetail = { id ->
                                    viewModel.resetTranscriptionState()
                                    pushOverlay(OverlayRoute.SongDetail(id))
                                },
                                onOpenCreator = { cid -> openCreatorChannel(cid) },
                                onLoadSamplePreview = viewModel::loadSamplePreviewCatalog,
                                onClearSamplePreview = viewModel::clearSamplePreviewCatalog,
                                bottomPadding = contentPad
                            )

                            MainTab.SUBSCRIPTIONS -> SubscriptionsScreen(
                                subscribedCreators = subscribedCreators,
                                subscribedCreatorIds = followingIds,
                                allTracks = allKnownTracks,
                                playerState = playerState,
                                isGuestMode = isGuestMode,
                                onPlayTrack = { track, list -> viewModel.audioEngine.playTrack(track, list) },
                                onOpenSongDetail = { id ->
                                    viewModel.resetTranscriptionState()
                                    pushOverlay(OverlayRoute.SongDetail(id))
                                },
                                onOpenCreator = { cid -> openCreatorChannel(cid) },
                                onRequireSignIn = { reason ->
                                    guestSignInError = null
                                    guestPromptReason = reason
                                },
                                onBrowseHome = { activeTab = MainTab.HOME },
                                bottomPadding = contentPad
                            )

                            MainTab.LIBRARY -> LibraryScreen(
                                playlistsState = playlistsState,
                                likedState = likedTracksState,
                                recentState = recentPlaysState,
                                allTracks = allKnownTracks,
                                playerState = playerState,
                                onCreatePlaylist = viewModel::createPlaylist,
                                onDeletePlaylist = viewModel::deletePlaylist,
                                onPlayTracks = { list, idx -> viewModel.audioEngine.playQueue(list, idx) },
                                onOpenSongDetail = { id ->
                                    viewModel.resetTranscriptionState()
                                    pushOverlay(OverlayRoute.SongDetail(id))
                                },
                                isGuestMode = isGuestMode,
                                onRequireSignIn = { reason ->
                                    guestSignInError = null
                                    guestPromptReason = reason
                                },
                                bottomPadding = contentPad
                            )

                            MainTab.YOU -> {
                                val trackById = remember(allKnownTracks) { allKnownTracks.associateBy { it.id } }
                                val recentTracks = (recentPlaysState as? UiState.Success)?.data.orEmpty()
                                    .mapNotNull { trackById[it.trackId] }
                                if (isGuestMode) {
                                    GuestProfileScreen(
                                        guestSessionId = viewModel.guestSessionId,
                                        recentTracks = recentTracks,
                                        playerState = playerState,
                                        onPlayTrack = { t, list -> viewModel.audioEngine.playTrack(t, list) },
                                        onOpenSongDetail = { id ->
                                            viewModel.resetTranscriptionState()
                                            pushOverlay(OverlayRoute.SongDetail(id))
                                        },
                                        onSignInClick = {
                                            guestSignInError = null
                                            guestPromptReason = "Sign in with Google to save likes, rate songs, subscribe to artists, and create your NEXA MUSIC Channel."
                                        },
                                        onOpenLegal = { doc -> pushOverlay(OverlayRoute.LegalDoc(doc)) },
                                        bottomPadding = contentPad
                                    )
                                } else {
                                    LaunchedEffect(myProfile?.userId, hasCreatedChannel) {
                                        if (!hasCreatedChannel && channelEditorState.channelName.isBlank()) {
                                            viewModel.initChannelEditor(myProfile)
                                        }
                                    }
                                    YouProfileHubScreen(
                                        profileState = myProfileState,
                                        displayName = displayName,
                                        email = email,
                                        hasCreatedChannel = hasCreatedChannel,
                                        isAdmin = isAdmin,
                                        recentTracks = recentTracks,
                                        channelEditorState = channelEditorState,
                                        playerState = playerState,
                                        onUpdateChannelFields = viewModel::updateChannelEditorFields,
                                        onPickAvatarUri = viewModel::inspectChannelAvatar,
                                        onPickBannerUri = viewModel::inspectChannelBanner,
                                        onSaveNewChannel = { viewModel.saveCreatorChannel {} },
                                        onOpenYourChannel = { openCreatorChannel(currentUserId) },
                                        onOpenCreatorStudio = { pushOverlay(OverlayRoute.StudioDashboard) },
                                        onCustomizeChannel = { openChannelEditor(isEdit = true) },
                                        onOpenAdminPanel = { pushOverlay(OverlayRoute.AdminQueue) },
                                        onOpenSettings = { pushOverlay(OverlayRoute.AccountSettings) },
                                        onOpenLegal = { doc -> pushOverlay(OverlayRoute.LegalDoc(doc)) },
                                        onPlayTrack = { t, list -> viewModel.audioEngine.playTrack(t, list) },
                                        onOpenSongDetail = { id ->
                                            viewModel.resetTranscriptionState()
                                            pushOverlay(OverlayRoute.SongDetail(id))
                                        },
                                        onSignOut = { performSecureLogout() },
                                        bottomPadding = contentPad
                                    )
                                }
                            }
                        }

                        if (useNavRail && playerState.currentTrack != null) {
                            FloatingMiniPlayer(
                                playerState = playerState,
                                onTogglePlay = { viewModel.audioEngine.togglePlayPause() },
                                onNext = { viewModel.audioEngine.playNext() },
                                onExpand = { pushOverlay(OverlayRoute.FullPlayer) },
                                onSelectViewMode = { mode ->
                                    viewModel.audioEngine.setViewMode(mode)
                                    if (mode == com.example.audio.PlayerViewMode.VIDEO) {
                                        pushOverlay(OverlayRoute.FullPlayer)
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 12.dp)
                            )
                        }
                    }
                }
            }
        }

        // YouTube-style Create Bottom Sheet triggered by Center `+` Button
        if (showCreateSheet) {
            CreateActionBottomSheet(
                hasCreatedChannel = hasCreatedChannel,
                channelName = myProfile?.effectiveChannelName.orEmpty().ifBlank { displayName },
                channelHandle = myProfile?.username.orEmpty().ifBlank { "creator" },
                onDismiss = { showCreateSheet = false },
                onCreateChannel = {
                    showCreateSheet = false
                    openChannelEditor(isEdit = false)
                },
                onUploadAudio = {
                    showCreateSheet = false
                    openUploadFor(MediaType.AUDIO)
                },
                onUploadVideo = {
                    showCreateSheet = false
                    openUploadFor(MediaType.VIDEO)
                },
                onOpenStudio = {
                    showCreateSheet = false
                    pushOverlay(OverlayRoute.StudioDashboard)
                },
                onCustomizeChannel = {
                    showCreateSheet = false
                    openChannelEditor(isEdit = true)
                }
            )
        }

        // Overlay Sub-Screens with full BackHandler support
        when (val topOverlay = overlayStack.lastOrNull()) {
            is OverlayRoute.FullPlayer -> FullScreenPlayerScreen(
                playerState = playerState,
                isLiked = playerState.currentTrack?.id in likedIds,
                onClose = { popOverlay() },
                onTogglePlay = { viewModel.audioEngine.togglePlayPause() },
                onNext = { viewModel.audioEngine.playNext() },
                onPrevious = { viewModel.audioEngine.playPrevious() },
                onSeek = { viewModel.audioEngine.seekTo(it) },
                onSkipBy = { deltaMs -> viewModel.audioEngine.skipBy(deltaMs) },
                onSetPlaybackSpeed = { speed -> viewModel.audioEngine.setPlaybackSpeed(speed) },
                onVolumeChange = { viewModel.audioEngine.setVolume(it) },
                onToggleMute = { viewModel.audioEngine.toggleMute() },
                onToggleShuffle = { viewModel.audioEngine.toggleShuffle() },
                onCycleRepeat = { viewModel.audioEngine.cycleRepeatMode() },
                onSelectViewMode = { mode -> viewModel.audioEngine.setViewMode(mode) },
                onAttachVideoSurface = { surface -> viewModel.audioEngine.attachVideoSurface(surface) },
                onToggleLike = { track ->
                    requireSignedIn("Sign in to like songs and sync your Liked Songs library.") {
                        viewModel.toggleLike(track, track.id in likedIds)
                    }
                },
                onOpenSongDetail = { id ->
                    viewModel.resetTranscriptionState()
                    pushOverlay(OverlayRoute.SongDetail(id))
                },
                onPlayQueueIndex = { idx -> viewModel.audioEngine.playQueue(playerState.queue, idx) },
                onMoveQueueItem = { from, to -> viewModel.audioEngine.moveQueueItem(from, to) },
                onRemoveQueueItem = { idx -> viewModel.audioEngine.removeFromQueue(idx) },
                onClearQueue = { viewModel.audioEngine.clearQueue() }
            )

            is OverlayRoute.SearchOverlay -> SearchCatalogScreen(
                query = searchQuery,
                selectedGenre = searchGenre,
                selectedLanguage = searchLanguage,
                resultsState = searchResultsState,
                playerState = playerState,
                onQueryChange = viewModel::setSearchQuery,
                onGenreChange = viewModel::setSearchGenre,
                onLanguageChange = viewModel::setSearchLanguage,
                onPlayTrack = { track, list -> viewModel.audioEngine.playTrack(track, list) },
                onOpenSongDetail = { id ->
                    viewModel.resetTranscriptionState()
                    pushOverlay(OverlayRoute.SongDetail(id))
                },
                onBack = { popOverlay() },
                bottomPadding = PaddingValues(bottom = 16.dp)
            )

            is OverlayRoute.Notifications -> NotificationsInboxScreen(
                notificationsState = notificationsState,
                onBack = { popOverlay() },
                onMarkRead = viewModel::markNotificationRead,
                onMarkAllRead = viewModel::markAllNotificationsRead,
                onDeleteNotification = viewModel::deleteNotification
            )

            is OverlayRoute.ChannelEditor -> ChannelSetupEditScreen(
                isEditMode = topOverlay.isEdit,
                state = channelEditorState,
                onBack = { popOverlay() },
                onUpdateFields = viewModel::updateChannelEditorFields,
                onPickAvatarUri = viewModel::inspectChannelAvatar,
                onPickBannerUri = viewModel::inspectChannelBanner,
                onSaveChannel = {
                    viewModel.saveCreatorChannel {
                        popOverlay()
                    }
                }
            )

            is OverlayRoute.UploadStudio -> if (!canUpload) {
                val struckOut = (myProfile?.strikesCount ?: 0L) >= 3L || myProfile?.restricted == true
                RoleAccessGateScreen(
                    title = if (struckOut) "Creator Uploads Restricted (3 Strikes)" else "Creator Account Required",
                    subtitle = if (struckOut) {
                        "Your account has reached 3 copyright strikes. Submit an appeal in Account Settings for admin review."
                    } else {
                        "Listener accounts can stream, search, and subscribe. Switch to a Creator account to publish original audio & videos."
                    },
                    actionLabel = if (struckOut) "Open Strike Appeal" else "Upgrade to Creator Account",
                    onAction = {
                        if (struckOut) {
                            pushOverlay(OverlayRoute.AccountSettings)
                        } else {
                            viewModel.switchOwnRole(UserRole.CREATOR)
                        }
                    },
                    onBack = { popOverlay() }
                )
            } else if (!hasCreatedChannel) {
                RoleAccessGateScreen(
                    title = "Create Your Channel First",
                    subtitle = "Set up your public Channel name, @handle, profile photo, and banner before publishing audio tracks or music videos.",
                    actionLabel = "Create My Channel",
                    onAction = {
                        popOverlay()
                        openChannelEditor(isEdit = false)
                    },
                    onBack = { popOverlay() }
                )
            } else {
                SmartUploadWizardScreen(
                    state = uploadState,
                    transcriptionState = transcriptionState,
                    onSelectMediaType = viewModel::prepareUploadForMediaType,
                    onSelectMediaUri = viewModel::inspectSelectedMedia,
                    onSelectCoverUri = viewModel::inspectSelectedCover,
                    onUpdateState = viewModel::updateUploadFields,
                    onTranscribeAudio = { uri, mime, lang ->
                        viewModel.transcribeAudioUri(
                            audioSourceUri = uri,
                            mimeType = mime,
                            languageHint = lang,
                            applyToUploadWizard = true
                        )
                    },
                    onSubmitUpload = {
                        viewModel.startTrackSubmission { uploadedTrackId ->
                            viewModel.resetUploadWizard()
                            overlayStack = listOf(OverlayRoute.SongDetail(uploadedTrackId))
                            activeTab = MainTab.HOME
                        }
                    },
                    onPauseUpload = viewModel::pauseUpload,
                    onResetWizard = viewModel::resetUploadWizard,
                    onOpenAiMusicLab = { pushOverlay(OverlayRoute.StudioDashboard) },
                    onBack = { popOverlay() }
                )
            }

            is OverlayRoute.SongDetail -> {
                LaunchedEffect(topOverlay.trackId) {
                    viewModel.loadCommentsForTrack(topOverlay.trackId)
                }
                val track = allKnownTracks.firstOrNull { it.id == topOverlay.trackId }
                SongDetailScreen(
                    track = track,
                    playerState = playerState,
                    isLiked = track?.id in likedIds,
                    isSubscribed = track?.userId in followingIds,
                    isOwner = !isGuestMode && track?.userId == currentUserId,
                    playlists = playlists,
                    transcriptionState = transcriptionState,
                    commentsState = activeTrackCommentsState,
                    userRatingStars = track?.id?.let { userRatingsMap[it] } ?: 0,
                    currentUserId = currentUserId,
                    isGuestMode = isGuestMode,
                    onBack = { popOverlay() },
                    onPlay = { t -> viewModel.audioEngine.playTrack(t, allKnownTracks) },
                    onExpandFullPlayer = { pushOverlay(OverlayRoute.FullPlayer) },
                    onAddToQueue = { t ->
                        viewModel.audioEngine.addToQueue(t)
                        viewModel.emitToast("Added \"${t.title}\" to playback queue.")
                    },
                    onToggleLike = { t ->
                        requireSignedIn("Sign in to like releases and save them to your Liked Songs.") {
                            viewModel.toggleLike(t, t.id in likedIds)
                        }
                    },
                    onRateTrack = { t, stars ->
                        requireSignedIn("Sign in to rate tracks with 1–5 stars.") {
                            viewModel.submitTrackRating(t, stars)
                        }
                    },
                    onToggleSubscribe = { cid ->
                        requireSignedIn("Sign in to subscribe to creator channels.") {
                            viewModel.toggleFollow(cid, cid in followingIds)
                        }
                    },
                    onOpenCreator = { creatorId -> openCreatorChannel(creatorId) },
                    onAddToPlaylist = viewModel::addTrackToPlaylist,
                    onTranscribeTrack = { t ->
                        requireSignedIn("Sign in to generate AI lyrics transcriptions.") {
                            viewModel.transcribeAudioUri(
                                audioSourceUri = t.audioSourceUri,
                                mimeType = t.parsedFormat.mimeType,
                                languageHint = t.language,
                                saveToTrackId = if (t.userId == currentUserId) t.id else null
                            )
                        }
                    },
                    onSubmitReport = viewModel::submitCopyrightReport,
                    onPostComment = { text, onPosted ->
                        val tid = track?.id ?: return@SongDetailScreen
                        viewModel.postComment(tid, text, onPosted)
                    },
                    onToggleHeartComment = { commentId, hearted ->
                        val tid = track?.id ?: return@SongDetailScreen
                        viewModel.toggleHeartComment(tid, commentId, hearted)
                    },
                    onDeleteComment = { commentId ->
                        val tid = track?.id ?: return@SongDetailScreen
                        viewModel.deleteComment(tid, commentId)
                    },
                    onRequireGuestSignIn = { reason ->
                        guestSignInError = null
                        guestPromptReason = reason
                    }
                )
            }

            is OverlayRoute.CreatorDetail -> {
                val creatorTracks = allKnownTracks.filter { it.userId == topOverlay.creatorId }
                PublicChannelScreen(
                    profileState = viewedCreatorState,
                    discography = creatorTracks,
                    playlists = if (!isGuestMode && topOverlay.creatorId == currentUserId) playlists else emptyList(),
                    isOwnProfile = !isGuestMode && topOverlay.creatorId == currentUserId,
                    isAdmin = isAdmin,
                    isSubscribed = topOverlay.creatorId in followingIds,
                    playerState = playerState,
                    onBack = { popOverlay() },
                    onToggleSubscribe = { cid ->
                        requireSignedIn("Sign in to subscribe to this creator channel.") {
                            viewModel.toggleFollow(cid, cid in followingIds)
                        }
                    },
                    onCustomizeChannel = { openChannelEditor(isEdit = hasCreatedChannel) },
                    onPlayTrack = { t, list -> viewModel.audioEngine.playTrack(t, list) },
                    onPlayPlaylist = { tracks ->
                        if (tracks.isNotEmpty()) viewModel.audioEngine.playQueue(tracks, 0)
                    },
                    onOpenSongDetail = { id ->
                        viewModel.resetTranscriptionState()
                        pushOverlay(OverlayRoute.SongDetail(id))
                    },
                    onOpenCreator = { cid -> openCreatorChannel(cid) },
                    onOpenStudio = { pushOverlay(OverlayRoute.StudioDashboard) },
                    onOpenCatalog = { pushOverlay(OverlayRoute.CatalogManager) },
                    onOpenAdmin = { pushOverlay(OverlayRoute.AdminQueue) },
                    onOpenSettings = { pushOverlay(OverlayRoute.AccountSettings) },
                    onOpenLegal = { doc -> pushOverlay(OverlayRoute.LegalDoc(doc)) },
                    onSignOut = { performSecureLogout() },
                    bottomPadding = PaddingValues(bottom = 16.dp)
                )
            }

            is OverlayRoute.StudioDashboard -> if (!canAccessStudio) {
                RoleAccessGateScreen(
                    title = "Creator Studio Locked",
                    subtitle = "Switch from Listener to Creator to access real-time stream analytics, earnings ledgers, and Lyria 3 AI Studio.",
                    actionLabel = "Upgrade to Creator Account",
                    onAction = { viewModel.switchOwnRole(UserRole.CREATOR) },
                    onBack = { popOverlay() }
                )
            } else {
                CreatorStudioScreen(
                    analytics = analytics,
                    myTracksState = myCreatorTracksState,
                    musicGenState = musicGenState,
                    onBack = { popOverlay() },
                    onOpenUpload = { openUploadFor(MediaType.AUDIO) },
                    onOpenCatalogManager = { pushOverlay(OverlayRoute.CatalogManager) },
                    onGenerateMusic = viewModel::generateAiMusic,
                    onPreviewGenerated = viewModel::previewGeneratedAudio,
                    onSendGeneratedToUpload = { generated ->
                        viewModel.attachGeneratedMusicToUpload(generated)
                        openUploadFor(MediaType.AUDIO)
                    }
                )
            }

            is OverlayRoute.CatalogManager -> if (!canAccessStudio) {
                RoleAccessGateScreen(
                    title = "Catalog Manager Locked",
                    subtitle = "Creator permissions are required to manage releases and drafts.",
                    actionLabel = "Upgrade to Creator Account",
                    onAction = { viewModel.switchOwnRole(UserRole.CREATOR) },
                    onBack = { popOverlay() }
                )
            } else {
                CatalogManagerScreen(
                    tracksState = myCreatorTracksState,
                    onBack = { popOverlay() },
                    onEditTrack = { id -> pushOverlay(OverlayRoute.EditTrack(id)) },
                    onDeleteTrack = { id -> viewModel.deleteTrack(id) },
                    onOpenUpload = { showCreateSheet = true }
                )
            }

            is OverlayRoute.EditTrack -> {
                val track = allKnownTracks.firstOrNull { it.id == topOverlay.trackId }
                EditTrackScreen(
                    track = track,
                    onBack = { popOverlay() },
                    onSave = { title, artist, feat, desc, genre, lang, pub, rights, lyrics ->
                        viewModel.updateExistingTrack(
                            trackId = topOverlay.trackId,
                            title = title,
                            primaryArtist = artist,
                            featuringArtists = feat,
                            description = desc,
                            genre = genre,
                            language = lang,
                            publishNow = pub,
                            rightsDeclared = rights,
                            lyricsTranscript = lyrics,
                            onDone = { popOverlay() }
                        )
                    }
                )
            }

            is OverlayRoute.AdminQueue -> if (!NexaRoleGuard.canAccessAdmin(activeRole, isAdmin)) {
                RoleAccessGateScreen(
                    title = "Admin Authorization Required",
                    subtitle = "Access to the Admin Command Center is restricted to verified platform administrators via route guards and server RLS.",
                    onBack = { popOverlay() }
                )
            } else {
                AdminCommandCenterScreen(
                    metrics = adminOverviewMetrics,
                    tracksState = adminTracksState,
                    creatorsState = adminCreatorsState,
                    reportsState = copyrightReportsState,
                    auditLogsState = moderationAuditLogsState,
                    rightsAuditLogsState = rightsAuditLogsState,
                    onBack = { popOverlay() },
                    onModerateTrack = viewModel::moderateTrack,
                    onResolveReport = viewModel::resolveReport,
                    onVerifyCreator = viewModel::setCreatorVerified,
                    onSetPayoutEligible = viewModel::setCreatorPayoutEligible,
                    onResolveAppeal = viewModel::resolveCreatorAppeal
                )
            }

            is OverlayRoute.AccountSettings -> AccountSettingsScreen(
                email = email,
                emailVerified = emailVerified,
                profile = myProfile,
                isAdmin = isAdmin,
                rightsAuditLogsState = rightsAuditLogsState,
                onBack = { popOverlay() },
                onSwitchRole = viewModel::switchOwnRole,
                onSubmitAppeal = viewModel::submitCreatorAppeal,
                onEmitToast = viewModel::emitToast,
                onSecureLogout = { performSecureLogout() }
            )

            is OverlayRoute.LegalDoc -> LegalPolicyScreen(
                docType = topOverlay.docType,
                onBack = { popOverlay() }
            )

            null -> Unit
        }

        // Dark Glassmorphic Guest Mode Auth Gate Bottom Sheet (1-tap Google upgrade with zero playback interruption)
        guestPromptReason?.let { reason ->
            GuestSignInPromptSheet(
                featurePrompt = reason,
                isLoading = guestSignInLoading,
                errorMessage = guestSignInError,
                onDismiss = {
                    guestSignInLoading = false
                    guestPromptReason = null
                },
                onGoogleSignIn = {
                    guestSignInError = null
                    guestSignInLoading = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            guestSignInLoading = false
                            guestPromptReason = null
                            onAuthUpgraded()
                        },
                        onAuthError = { msg ->
                            guestSignInLoading = false
                            guestSignInError = msg
                        },
                        scope = scope,
                        onAuthCancelled = {
                            guestSignInLoading = false
                        }
                    )
                }
            )
        }
    }
}
