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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.MusicGenMode
import com.example.ai.MusicGenerationState
import com.example.model.CreatorAnalyticsSummary
import com.example.model.MusicTrack
import com.example.model.NexaCatalogOptions
import com.example.model.TrackStatus
import com.example.model.UiState
import com.example.ui.components.NexaEmptyStateCard
import com.example.ui.components.NexaErrorCard
import com.example.ui.components.NexaShimmerSkeletonList
import com.example.ui.components.formatDuration
import com.example.ui.components.formatFileSize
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
import java.util.Locale

@Composable
fun CreatorStudioScreen(
    analytics: CreatorAnalyticsSummary,
    myTracksState: UiState<List<MusicTrack>>,
    musicGenState: MusicGenerationState,
    onBack: () -> Unit,
    onOpenUpload: () -> Unit,
    onOpenCatalogManager: () -> Unit,
    onGenerateMusic: (String, String, String, MusicGenMode) -> Unit,
    onPreviewGenerated: (MusicGenerationState.Success) -> Unit,
    onSendGeneratedToUpload: (MusicGenerationState.Success) -> Unit
) {
    BackHandler { onBack() }
    var promptText by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf(NexaCatalogOptions.uploadGenres.first()) }
    var selectedMood by remember { mutableStateOf("Energetic & Atmospheric") }
    var selectedMode by remember { mutableStateOf(MusicGenMode.CLIP_30S) }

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
            Text("Creator Studio & AI Lab", style = MaterialTheme.typography.titleLarge, color = NexaTextPrimary)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Analytics KPI Grid (100% real aggregated values from Firestore tracks)
            Text("Real-Time Analytics", style = MaterialTheme.typography.headlineSmall, color = NexaTextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StudioStatCard("Raw Plays", analytics.rawPlays.toString(), Modifier.weight(1f))
                StudioStatCard("Validated Plays", analytics.validatedPlays.toString(), Modifier.weight(1f), accent = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StudioStatCard("Unique Listeners", analytics.uniqueListeners.toString(), Modifier.weight(1f))
                StudioStatCard(
                    "Listen Minutes",
                    String.format(Locale.US, "%.1f m", analytics.listeningMinutes),
                    Modifier.weight(1f)
                )
            }

            // Earnings Ledger Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = NexaSurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NexaPrimary.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("CREATOR EARNINGS LEDGER", style = MaterialTheme.typography.labelSmall, color = NexaPrimaryGlow)
                    Text(
                        text = String.format(Locale.US, "$%.2f USD", analytics.estimatedEarningsUsd),
                        style = MaterialTheme.typography.displaySmall,
                        color = NexaSuccess,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Calculated from ${analytics.validatedPlays} anti-fraud verified streams (≥30s or 50%, max 5/24h) at $${NexaCatalogOptions.RATE_PER_VALIDATED_PLAY_USD}/stream across ${analytics.publishedTracks} published tracks (${analytics.draftTracks} drafts).",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexaTextMuted
                    )
                    Text(
                        text = "Storage Quota: ${formatFileSize(analytics.storageUsedBytes)} / ${formatFileSize(analytics.storageQuotaBytes)} • Payout Status: ${if (analytics.payoutEligible) "Eligible" else "Pending Server Approval"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NexaPrimaryGlow
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                        Button(
                            onClick = onOpenUpload,
                            colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_upload_btn")
                        ) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Release")
                        }
                        OutlinedButton(
                            onClick = onOpenCatalogManager,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_catalog_btn")
                        ) {
                            Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Catalog (${analytics.totalTracks})", color = NexaTextPrimary)
                        }
                    }
                }
            }

            // Lyria 3 AI Music Generation Lab
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = NexaSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NexaPrimary.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NexaPrimaryGlow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Lyria 3 AI Music Studio", style = MaterialTheme.typography.titleMedium, color = NexaTextPrimary)
                            Text("Compose original audio with Lyria 3 Clip or Lyria 3 Pro", style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MusicGenMode.entries.forEach { mode ->
                            val selected = selectedMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { selectedMode = mode },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NexaPrimary,
                                    selectedLabelColor = Color.White,
                                    containerColor = NexaSurfaceElevated,
                                    labelColor = NexaTextMuted
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("lyria_mode_${mode.name}")
                            )
                        }
                    }
                    Text(selectedMode.subtitle, style = MaterialTheme.typography.labelSmall, color = NexaPrimaryGlow)

                    OutlinedTextField(
                        value = promptText,
                        onValueChange = { promptText = it.take(400) },
                        label = { Text("Describe instruments, tempo, vibe & style") },
                        placeholder = { Text("e.g., 124 BPM cyber-house bassline with lush analog arpeggios and crisp hi-hats") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lyria_prompt_input")
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NexaCatalogOptions.uploadGenres) { g ->
                            FilterChip(
                                selected = selectedGenre == g,
                                onClick = { selectedGenre = g },
                                label = { Text(g) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = selectedMood,
                        onValueChange = { selectedMood = it.take(80) },
                        label = { Text("Mood / Production Texture") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = { onGenerateMusic(promptText, selectedGenre, selectedMood, selectedMode) },
                        enabled = promptText.trim().length >= 4 && musicGenState !is MusicGenerationState.Generating,
                        colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("lyria_generate_btn")
                    ) {
                        if (musicGenState is MusicGenerationState.Generating) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Generating with ${musicGenState.mode.modelName}…")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generate Music Track")
                        }
                    }

                    when (musicGenState) {
                        is MusicGenerationState.Error -> NexaErrorCard(message = musicGenState.message)
                        is MusicGenerationState.Success -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = NexaSuccess.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, NexaSuccess.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Track Ready: ${musicGenState.audioFile.displayName}", style = MaterialTheme.typography.titleSmall, color = NexaSuccess)
                                    Text(
                                        "${musicGenState.mode.modelName} • ${formatDuration(musicGenState.audioFile.durationMs)} • ${formatFileSize(musicGenState.audioFile.sizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NexaTextMuted
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onPreviewGenerated(musicGenState) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = NexaPrimaryGlow)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Preview", color = NexaTextPrimary)
                                        }
                                        Button(
                                            onClick = { onSendGeneratedToUpload(musicGenState) },
                                            colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Publish in Wizard")
                                        }
                                    }
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            }

            // Recent Creator Track Ledger Rows
            when (myTracksState) {
                is UiState.Loading -> NexaShimmerSkeletonList(count = 2)
                is UiState.Error -> NexaErrorCard(message = myTracksState.message)
                is UiState.Success -> {
                    if (myTracksState.data.isEmpty()) {
                        NexaEmptyStateCard(
                            icon = Icons.Rounded.LibraryMusic,
                            title = "No creator analytics yet",
                            subtitle = "Upload or generate your first track to unlock real-time plays, listener counts, and payout breakdowns."
                        )
                    } else {
                        Text("Track Earnings Breakdown", style = MaterialTheme.typography.titleMedium, color = NexaTextPrimary)
                        myTracksState.data.forEach { track ->
                            val earned = track.validatedPlays * NexaCatalogOptions.RATE_PER_VALIDATED_PLAY_USD
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = NexaSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, NexaBorder, RoundedCornerShape(14.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(track.title, style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary)
                                        Text(
                                            "${track.status} • ${track.rawPlays} raw / ${track.validatedPlays} validated",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NexaTextMuted
                                        )
                                    }
                                    Text(
                                        text = String.format(Locale.US, "$%.2f", earned),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NexaSuccess
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StudioStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NexaSurface,
        modifier = modifier.border(1.dp, if (accent) NexaPrimary else NexaBorder, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = if (accent) NexaPrimaryGlow else NexaTextPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun CatalogManagerScreen(
    tracksState: UiState<List<MusicTrack>>,
    onBack: () -> Unit,
    onEditTrack: (String) -> Unit,
    onDeleteTrack: (String) -> Unit,
    onOpenUpload: () -> Unit
) {
    BackHandler { onBack() }
    var statusFilter by remember { mutableStateOf("ALL") }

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
            Text("Catalog & Draft Manager", style = MaterialTheme.typography.titleLarge, color = NexaTextPrimary)
        }

        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("ALL", "PUBLISHED", "DRAFT", "REMOVED").forEach { filter ->
                FilterChip(
                    selected = statusFilter == filter,
                    onClick = { statusFilter = filter },
                    label = { Text(filter) }
                )
            }
        }

        when (tracksState) {
            is UiState.Loading -> NexaShimmerSkeletonList(modifier = Modifier.padding(16.dp))
            is UiState.Error -> NexaErrorCard(message = tracksState.message, modifier = Modifier.padding(16.dp))
            is UiState.Success -> {
                val filtered = tracksState.data.filter { statusFilter == "ALL" || it.status == statusFilter }
                if (filtered.isEmpty()) {
                    NexaEmptyStateCard(
                        icon = Icons.Rounded.LibraryMusic,
                        title = "No tracks in this view",
                        subtitle = "Upload a new release or switch filters to see your drafts and published songs.",
                        ctaLabel = "Upload Track",
                        onCtaClick = onOpenUpload,
                        modifier = Modifier.padding(16.dp)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { track ->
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
                                        Text(track.title, style = MaterialTheme.typography.titleMedium, color = NexaTextPrimary)
                                        Text(
                                            "${track.status} • ${track.genre} • ${track.validatedPlays} validated plays",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NexaTextMuted
                                        )
                                    }
                                    if (track.parsedStatus != TrackStatus.REMOVED) {
                                        IconButton(onClick = { onEditTrack(track.id) }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit track", tint = NexaPrimaryGlow)
                                        }
                                    }
                                    IconButton(onClick = { onDeleteTrack(track.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete track", tint = NexaError)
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

@Composable
fun EditTrackScreen(
    track: MusicTrack?,
    onBack: () -> Unit,
    onSave: (String, String, String, String, String, String, Boolean, Boolean, String) -> Unit
) {
    BackHandler { onBack() }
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
            Text("Edit Track Metadata", style = MaterialTheme.typography.titleLarge, color = NexaTextPrimary)
        }

        if (track == null) {
            Text("Track not found.", color = NexaTextMuted, modifier = Modifier.padding(16.dp))
            return
        }

        var title by remember(track.id) { mutableStateOf(track.title) }
        var primaryArtist by remember(track.id) { mutableStateOf(track.primaryArtist) }
        var featuring by remember(track.id) { mutableStateOf(track.featuringArtists) }
        var description by remember(track.id) { mutableStateOf(track.description) }
        var genre by remember(track.id) { mutableStateOf(track.genre) }
        var language by remember(track.id) { mutableStateOf(track.language) }
        var lyrics by remember(track.id) { mutableStateOf(track.lyricsTranscript) }
        var publishNow by remember(track.id) { mutableStateOf(track.parsedStatus == TrackStatus.PUBLISHED) }
        var rightsDeclared by remember(track.id) { mutableStateOf(track.rightsDeclared) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(value = title, onValueChange = { title = it.take(120) }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = primaryArtist, onValueChange = { primaryArtist = it.take(100) }, label = { Text("Primary Artist") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = featuring, onValueChange = { featuring = it.take(200) }, label = { Text("Featuring Artists") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = description, onValueChange = { description = it.take(1000) }, label = { Text("Description & Credits") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = genre, onValueChange = { genre = it.take(40) }, label = { Text("Genre") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = language, onValueChange = { language = it.take(40) }, label = { Text("Language") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = lyrics, onValueChange = { lyrics = it.take(10_000) }, label = { Text("Lyrics Transcript") }, minLines = 4, modifier = Modifier.fillMaxWidth())

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (publishNow) "Published" else "Draft", color = NexaTextPrimary)
                Switch(checked = publishNow, onCheckedChange = { publishNow = it })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = rightsDeclared, onCheckedChange = { rightsDeclared = it })
                Text("Rights ownership confirmed", color = NexaTextPrimary, style = MaterialTheme.typography.bodySmall)
            }

            Button(
                onClick = {
                    onSave(title, primaryArtist, featuring, description, genre, language, publishNow, rightsDeclared, lyrics)
                },
                enabled = title.isNotBlank() && primaryArtist.isNotBlank() && (!publishNow || rightsDeclared),
                colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Save Changes")
            }
        }
    }
}
