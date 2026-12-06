package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.ui.draw.clip
import com.example.model.AdminOverviewMetrics
import com.example.model.AppealStatus
import com.example.model.CopyrightReport
import com.example.model.CreatorProfile
import com.example.model.ModerationAuditLog
import com.example.model.MusicTrack
import com.example.model.NexaNotification
import com.example.model.NotificationType
import com.example.model.ReportStatus
import com.example.model.RightsAuditLog
import com.example.model.TrackStatus
import com.example.model.UiState
import com.example.model.UserRole
import com.example.ui.components.NexaEmptyStateCard
import com.example.ui.components.NexaErrorCard
import com.example.ui.components.NexaShimmerSkeletonList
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

@Composable
fun RoleAccessGateScreen(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    bottomPadding: PaddingValues = PaddingValues(0.dp)
) {
    if (onBack != null) BackHandler { onBack() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NexaBackground)
            .let { if (onBack != null) it.statusBarsPadding().navigationBarsPadding() else it }
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = bottomPadding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (onBack != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = NexaTextPrimary)
                }
            }
            Spacer(modifier = Modifier.weight(1f))
        }
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = NexaSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NexaPrimary.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                .testTag("role_access_gate_card")
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(44.dp))
                Text(title, style = MaterialTheme.typography.headlineSmall, color = NexaTextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = NexaTextMuted)
                if (actionLabel != null && onAction != null) {
                    Button(
                        onClick = onAction,
                        colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("role_gate_action_btn")
                    ) {
                        Text(actionLabel)
                    }
                }
            }
        }
        if (onBack != null) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun AccountSettingsScreen(
    email: String,
    emailVerified: Boolean,
    profile: CreatorProfile?,
    isAdmin: Boolean,
    rightsAuditLogsState: UiState<List<RightsAuditLog>>,
    onBack: () -> Unit,
    onSwitchRole: (UserRole) -> Unit,
    onSubmitAppeal: (String, () -> Unit) -> Unit,
    onEmitToast: (String, Boolean) -> Unit,
    onSecureLogout: () -> Unit
) {
    BackHandler { onBack() }
    var appealText by remember { mutableStateOf("") }
    var showAppealBox by remember { mutableStateOf(false) }

    val activeRole = if (isAdmin) UserRole.ADMIN else (profile?.parsedRole ?: UserRole.CREATOR)
    val strikes = profile?.strikesCount ?: 0L
    val isRestricted = profile?.restricted == true || strikes >= 3L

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
            Text("Account & Security Settings", style = MaterialTheme.typography.titleLarge, color = NexaTextPrimary)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Identity & Verification Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NexaSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NexaBorder, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = NexaPrimaryGlow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Account Identity", style = MaterialTheme.typography.titleMedium, color = NexaTextPrimary)
                    }
                    Text(email.ifBlank { "Signed-in Google account" }, style = MaterialTheme.typography.bodyMedium, color = NexaTextPrimary)
                    Text(
                        text = "Role: ${activeRole.label} • Email: ${if (emailVerified) "Verified" else "Unverified"} • Backend: Firebase Cloud (Firestore, Auth, Storage & AI Logic)",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexaTextMuted
                    )
                    if (!isAdmin) {
                        Text("Switch Account Mode (Role Guard)", style = MaterialTheme.typography.labelMedium, color = NexaPrimaryGlow)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(UserRole.LISTENER, UserRole.CREATOR).forEach { role ->
                                FilterChip(
                                    selected = activeRole == role,
                                    onClick = { onSwitchRole(role) },
                                    label = { Text(role.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NexaPrimary,
                                        selectedLabelColor = Color.White,
                                        containerColor = NexaSurfaceElevated,
                                        labelColor = NexaTextMuted
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_role_${role.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            // 3-Strike Policy & Appeal Center
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NexaSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (isRestricted) NexaError else NexaBorder,
                        RoundedCornerShape(18.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (isRestricted) Icons.Rounded.Block else Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = if (isRestricted) NexaError else NexaSuccess
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Copyright Standing ($strikes / 3 Strikes)", style = MaterialTheme.typography.titleMedium, color = NexaTextPrimary)
                    }
                    Text(
                        text = if (isRestricted) {
                            "Your creator account reached 3 copyright strikes. Uploads and payouts are temporarily restricted until an appeal is upheld."
                        } else {
                            "Good standing. Reaching 3 upheld copyright strikes automatically restricts uploads and pauses monetization."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isRestricted) NexaError else NexaTextMuted
                    )
                    if (profile != null && profile.parsedAppealStatus != AppealStatus.NONE) {
                        Text(
                            text = "Appeal Status: ${profile.parsedAppealStatus.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = NexaPrimaryGlow
                        )
                    }
                    if (strikes > 0L) {
                        OutlinedButton(
                            onClick = { showAppealBox = !showAppealBox },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("settings_toggle_appeal_btn")
                        ) {
                            Text(if (showAppealBox) "Hide Appeal Form" else "Submit Copyright Strike Appeal", color = NexaTextPrimary)
                        }
                    }
                    if (showAppealBox) {
                        OutlinedTextField(
                            value = appealText,
                            onValueChange = { appealText = it.take(1000) },
                            label = { Text("Explain ownership & include proof links (min 10 chars)") },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_appeal_input")
                        )
                        Button(
                            onClick = {
                                onSubmitAppeal(appealText) {
                                    appealText = ""
                                    showAppealBox = false
                                }
                            },
                            enabled = appealText.trim().length >= 10,
                            colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_submit_appeal_btn")
                        ) {
                            Text("Submit Appeal to Admin")
                        }
                    }
                }
            }

            // Creator Rights Declaration Audit Trail
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NexaSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NexaBorder, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = NexaPrimaryGlow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Rights & Upload Audit Logs", style = MaterialTheme.typography.titleMedium, color = NexaTextPrimary)
                    }
                    when (rightsAuditLogsState) {
                        is UiState.Loading -> NexaShimmerSkeletonList(count = 2)
                        is UiState.Error -> NexaErrorCard(rightsAuditLogsState.message)
                        is UiState.Success -> {
                            if (rightsAuditLogsState.data.isEmpty()) {
                                Text("No rights declaration entries logged yet.", style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)
                            } else {
                                rightsAuditLogsState.data.take(6).forEach { log ->
                                    Text(
                                        text = "Track ${log.trackId.take(10)}… • SHA-256 ${log.sha256Hash.take(18)}…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NexaTextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Secure Logout
            Button(
                onClick = onSecureLogout,
                colors = ButtonDefaults.buttonColors(containerColor = NexaError),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("settings_secure_logout_btn")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Secure Logout & Clear Audio Queue")
            }
        }
    }
}

@Composable
fun AdminCommandCenterScreen(
    metrics: AdminOverviewMetrics,
    tracksState: UiState<List<MusicTrack>>,
    creatorsState: UiState<List<CreatorProfile>>,
    reportsState: UiState<List<CopyrightReport>>,
    auditLogsState: UiState<List<ModerationAuditLog>>,
    rightsAuditLogsState: UiState<List<RightsAuditLog>>,
    onBack: () -> Unit,
    onModerateTrack: (String, TrackStatus) -> Unit,
    onResolveReport: (CopyrightReport, ReportStatus, String, Boolean, Boolean) -> Unit,
    onVerifyCreator: (String, Boolean) -> Unit,
    onSetPayoutEligible: (String, Boolean) -> Unit,
    onResolveAppeal: (String, Boolean, String) -> Unit
) {
    BackHandler { onBack() }
    var tab by remember { mutableIntStateOf(0) }
    var auditFilter by remember { mutableStateOf("ALL") }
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
            Text("Admin Command Center", style = MaterialTheme.typography.titleLarge, color = NexaTextPrimary)
        }

        // Overview Metrics Strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { AdminMetricPill("Users", metrics.totalProfiles.toString()) }
            item { AdminMetricPill("Creators", metrics.creatorCount.toString()) }
            item { AdminMetricPill("Published", metrics.publishedTracks.toString()) }
            item { AdminMetricPill("Validated Plays", metrics.validatedPlays.toString(), highlight = true) }
            item { AdminMetricPill("Pending Review", metrics.pendingReviews.toString()) }
            item { AdminMetricPill("Open Claims", metrics.openCopyrightReports.toString(), alert = metrics.openCopyrightReports > 0) }
            item { AdminMetricPill("Appeals", metrics.pendingAppeals.toString(), alert = metrics.pendingAppeals > 0) }
        }

        TabRow(selectedTabIndex = tab, containerColor = NexaSurface, contentColor = NexaPrimaryGlow) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Moderation") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Claims & Appeals") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Audit Logs") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (tab) {
                // TAB 0: TRACK MODERATION & MONETIZATION APPROVAL
                0 -> {
                    when (tracksState) {
                        is UiState.Loading -> item { NexaShimmerSkeletonList(count = 3) }
                        is UiState.Error -> item { NexaErrorCard(tracksState.message) }
                        is UiState.Success -> {
                            if (tracksState.data.isEmpty()) {
                                item {
                                    NexaEmptyStateCard(
                                        icon = Icons.Rounded.LibraryMusic,
                                        title = "No tracks in moderation queue",
                                        subtitle = "Uploaded tracks appear here for approval, restriction, or takedown."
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
                                            Text(
                                                "Status: ${track.status} • Plays: ${track.validatedPlays} • SHA-256: ${track.sha256Hash.take(16)}…",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NexaTextMuted
                                            )
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                item {
                                                    OutlinedButton(onClick = { onModerateTrack(track.id, TrackStatus.PUBLISHED) }) {
                                                        Text("Approve", color = NexaSuccess)
                                                    }
                                                }
                                                item {
                                                    OutlinedButton(onClick = { onModerateTrack(track.id, TrackStatus.UNDER_REVIEW) }) {
                                                        Text("Restrict", color = NexaPrimaryGlow)
                                                    }
                                                }
                                                item {
                                                    OutlinedButton(onClick = { onModerateTrack(track.id, TrackStatus.REMOVED) }) {
                                                        Text("Remove", color = NexaError)
                                                    }
                                                }
                                                item {
                                                    OutlinedButton(onClick = { onSetPayoutEligible(track.userId, true) }) {
                                                        Text("Approve Payout", color = NexaSuccess)
                                                    }
                                                }
                                                item {
                                                    OutlinedButton(onClick = { onVerifyCreator(track.userId, true) }) {
                                                        Text("Verify", color = NexaPrimaryGlow)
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

                // TAB 1: COPYRIGHT REPORTS & CREATOR STRIKE APPEALS
                1 -> {
                    val creatorsWithAppeals = ((creatorsState as? UiState.Success)?.data.orEmpty())
                        .filter { it.parsedAppealStatus == AppealStatus.PENDING || it.strikesCount >= 3L }
                    if (creatorsWithAppeals.isNotEmpty()) {
                        item {
                            Text("3-Strike Restrictions & Pending Appeals", style = MaterialTheme.typography.titleMedium, color = NexaTextPrimary)
                        }
                        items(creatorsWithAppeals, key = { "appeal_${it.id}" }) { creator ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = NexaSurfaceElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, NexaError.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("${creator.displayName} (@${creator.username})", style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary)
                                    Text(
                                        "Strikes: ${creator.strikesCount}/3 • Appeal: ${creator.parsedAppealStatus.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NexaError
                                    )
                                    if (creator.appealReason.isNotBlank()) {
                                        Text(creator.appealReason, style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)
                                    }
                                    if (creator.parsedAppealStatus == AppealStatus.PENDING) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onResolveAppeal(creator.userId, true, "Appeal upheld by admin.") },
                                                colors = ButtonDefaults.buttonColors(containerColor = NexaSuccess)
                                            ) { Text("Uphold & Lift Strike") }
                                            OutlinedButton(
                                                onClick = { onResolveAppeal(creator.userId, false, "Appeal rejected.") }
                                            ) { Text("Reject", color = NexaError) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Text("Copyright & Abuse Queue", style = MaterialTheme.typography.titleMedium, color = NexaTextPrimary) }
                    when (reportsState) {
                        is UiState.Loading -> item { NexaShimmerSkeletonList(count = 2) }
                        is UiState.Error -> item { NexaErrorCard(reportsState.message) }
                        is UiState.Success -> {
                            if (reportsState.data.isEmpty()) {
                                item {
                                    NexaEmptyStateCard(
                                        icon = Icons.Rounded.Shield,
                                        title = "No copyright reports in queue",
                                        subtitle = "Submitted DMCA claims appear here for review and strike enforcement."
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
                                                ) { Text("Review & Issue Action") }
                                            } else if (report.adminNotes.isNotBlank()) {
                                                Text("Admin Notes: ${report.adminNotes}", style = MaterialTheme.typography.bodySmall, color = NexaSuccess)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 2: AUDIT LOG VIEWER (FILTERABLE MODERATION + RIGHTS LOGS)
                else -> {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("ALL", "MODERATION", "STRIKES", "APPEALS", "RIGHTS").forEach { f ->
                                item {
                                    FilterChip(
                                        selected = auditFilter == f,
                                        onClick = { auditFilter = f },
                                        label = { Text(f) }
                                    )
                                }
                            }
                        }
                    }

                    if (auditFilter == "RIGHTS") {
                        when (rightsAuditLogsState) {
                            is UiState.Loading -> item { NexaShimmerSkeletonList(count = 2) }
                            is UiState.Error -> item { NexaErrorCard(rightsAuditLogsState.message) }
                            is UiState.Success -> {
                                if (rightsAuditLogsState.data.isEmpty()) {
                                    item {
                                        NexaEmptyStateCard(
                                            icon = Icons.Rounded.Gavel,
                                            title = "No rights audit logs yet",
                                            subtitle = "Every creator rights ownership declaration is logged here with its SHA-256 hash."
                                        )
                                    }
                                } else {
                                    items(rightsAuditLogsState.data, key = { it.id }) { log ->
                                        AuditLogCard(
                                            badge = "RIGHTS_DECLARED",
                                            target = "Track ${log.trackId} • Creator ${log.creatorId.take(10)}…",
                                            detail = "SHA-256: ${log.sha256Hash}"
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        when (auditLogsState) {
                            is UiState.Loading -> item { NexaShimmerSkeletonList(count = 2) }
                            is UiState.Error -> item { NexaErrorCard(auditLogsState.message) }
                            is UiState.Success -> {
                                val filtered = auditLogsState.data.filter { log ->
                                    when (auditFilter) {
                                        "STRIKES" -> log.actionType.contains("STRIKE", ignoreCase = true)
                                        "APPEALS" -> log.actionType.contains("APPEAL", ignoreCase = true)
                                        "MODERATION" -> log.actionType in listOf("APPROVE", "RESTRICT", "REMOVE")
                                        else -> true
                                    }
                                }
                                if (filtered.isEmpty()) {
                                    item {
                                        NexaEmptyStateCard(
                                            icon = Icons.Rounded.CheckCircle,
                                            title = "No audit log entries match this filter",
                                            subtitle = "All admin moderation, monetization approvals, and strike actions are logged automatically."
                                        )
                                    }
                                } else {
                                    items(filtered, key = { it.id }) { log ->
                                        AuditLogCard(
                                            badge = "${log.actionType} • ${log.reasonCode}",
                                            target = "Target: ${log.targetId} • Admin: ${log.adminId.take(10)}…",
                                            detail = log.notes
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
                        Text("Issue copyright strike (+1; 3 strikes auto-restricts)", color = NexaError, style = MaterialTheme.typography.bodySmall)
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
private fun AdminMetricPill(
    label: String,
    value: String,
    highlight: Boolean = false,
    alert: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = NexaSurface,
        modifier = Modifier.border(
            1.dp,
            when {
                alert -> NexaError
                highlight -> NexaPrimary
                else -> NexaBorder
            },
            RoundedCornerShape(14.dp)
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = NexaTextMuted)
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                color = when {
                    alert -> NexaError
                    highlight -> NexaPrimaryGlow
                    else -> NexaTextPrimary
                },
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AuditLogCard(
    badge: String,
    target: String,
    detail: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = NexaSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, NexaBorder, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(badge, style = MaterialTheme.typography.labelMedium, color = NexaPrimaryGlow, fontWeight = FontWeight.Bold)
            Text(target, style = MaterialTheme.typography.bodySmall, color = NexaTextPrimary)
            if (detail.isNotBlank()) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)
            }
        }
    }
}

@Composable
fun NotificationsInboxScreen(
    notificationsState: UiState<List<NexaNotification>>,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onDeleteNotification: (String) -> Unit
) {
    BackHandler { onBack() }

    val unreadCount = ((notificationsState as? UiState.Success)?.data.orEmpty()).count { !it.read }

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
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("notifications_back_btn")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close notifications", tint = NexaTextPrimary)
                }
                Column {
                    Text("Notifications", style = MaterialTheme.typography.titleLarge, color = NexaTextPrimary)
                    Text(
                        text = if (unreadCount > 0) "$unreadCount unread creator alerts" else "Track approvals, strikes & payouts",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexaTextMuted
                    )
                }
            }
            if (unreadCount > 0) {
                TextButton(
                    onClick = onMarkAllRead,
                    modifier = Modifier.testTag("notifications_mark_all_read_btn")
                ) {
                    Icon(Icons.Rounded.DoneAll, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Mark all read", color = NexaPrimaryGlow)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("notifications_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (notificationsState) {
                is UiState.Loading -> item { NexaShimmerSkeletonList(count = 4) }
                is UiState.Error -> item { NexaErrorCard(notificationsState.message) }
                is UiState.Success -> {
                    if (notificationsState.data.isEmpty()) {
                        item {
                            NexaEmptyStateCard(
                                icon = Icons.Rounded.NotificationsNone,
                                title = "You're all caught up",
                                subtitle = "Track approvals, copyright strikes, appeal decisions, and monetization updates appear here in real time."
                            )
                        }
                    } else {
                        items(notificationsState.data, key = { it.id }) { item ->
                            val accent = when (item.parsedType) {
                                NotificationType.TRACK_APPROVED,
                                NotificationType.MONETIZATION_APPROVED,
                                NotificationType.VERIFIED_BADGE,
                                NotificationType.APPEAL_UPHELD -> NexaSuccess
                                NotificationType.STRIKE_ISSUED,
                                NotificationType.TRACK_REMOVED,
                                NotificationType.APPEAL_REJECTED -> NexaError
                                NotificationType.TRACK_RESTRICTED -> NexaPrimaryGlow
                            }
                            val icon = when (item.parsedType) {
                                NotificationType.TRACK_APPROVED,
                                NotificationType.MONETIZATION_APPROVED,
                                NotificationType.VERIFIED_BADGE,
                                NotificationType.APPEAL_UPHELD -> Icons.Rounded.CheckCircle
                                NotificationType.STRIKE_ISSUED -> Icons.Rounded.Gavel
                                NotificationType.TRACK_REMOVED,
                                NotificationType.APPEAL_REJECTED -> Icons.Rounded.Block
                                NotificationType.TRACK_RESTRICTED -> Icons.Rounded.Shield
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (item.read) NexaSurface else NexaSurfaceElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (item.read) NexaBorder else accent.copy(alpha = 0.65f),
                                        RoundedCornerShape(16.dp)
                                    )
                                    .clickable { if (!item.read) onMarkRead(item.id) }
                                    .testTag("notification_card_${item.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (!item.read) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(accent)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                            }
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = NexaTextPrimary,
                                                fontWeight = if (item.read) FontWeight.Medium else FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = item.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NexaTextMuted
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteNotification(item.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Dismiss notification",
                                            tint = NexaTextMuted,
                                            modifier = Modifier.size(20.dp)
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
