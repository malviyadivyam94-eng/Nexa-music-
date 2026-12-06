package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.ai.TranscriptionState
import com.example.ai.VoiceRecorderHelper
import com.example.model.MediaType
import com.example.model.NexaCatalogOptions
import com.example.ui.components.NexaErrorCard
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
import com.example.ui.theme.NexaSurfaceVariant
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextPrimary
import com.example.viewmodel.UploadSubmissionStage
import com.example.viewmodel.UploadWizardState

@Composable
fun SmartUploadWizardScreen(
    state: UploadWizardState,
    transcriptionState: TranscriptionState,
    onSelectMediaType: (MediaType) -> Unit,
    onSelectMediaUri: (Uri, MediaType) -> Unit,
    onSelectCoverUri: (Uri) -> Unit,
    onUpdateState: ((UploadWizardState) -> UploadWizardState) -> Unit,
    onTranscribeAudio: (String, String, String) -> Unit,
    onSubmitUpload: () -> Unit,
    onPauseUpload: () -> Unit,
    onResetWizard: () -> Unit,
    onOpenAiMusicLab: () -> Unit,
    onBack: (() -> Unit)? = null,
    bottomPadding: PaddingValues = PaddingValues(0.dp)
) {
    if (onBack != null) BackHandler { onBack() }
    val context = LocalContext.current
    val voiceRecorder = remember(context) { VoiceRecorderHelper(context) }
    var isRecordingVocal by remember { mutableStateOf(false) }
    val isVideo = state.mediaType == MediaType.VIDEO

    DisposableEffect(Unit) {
        onDispose { voiceRecorder.release() }
    }

    // Zero-permission SAF Audio / Video Picker
    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onSelectMediaUri(uri, state.mediaType)
    }

    // Zero-permission Android Photo Picker for 16:9 Thumbnail / 1:1 Cover Art
    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onSelectCoverUri(uri)
    }

    // Runtime RECORD_AUDIO permission for live vocal recording -> AI transcription
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceRecorder.startRecording().onSuccess { isRecordingVocal = true }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NexaBackground)
            .let { if (onBack != null) it.statusBarsPadding().navigationBarsPadding() else it }
            .verticalScroll(rememberScrollState())
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = bottomPadding.calculateBottomPadding() + 24.dp
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = NexaTextPrimary)
                    }
                }
                Column {
                    Text("Publish to Channel", style = MaterialTheme.typography.headlineSmall, color = NexaTextPrimary, fontWeight = FontWeight.Bold)
                    Text("Audio Songs (MP3/WAV) & HD Music Videos (MP4)", style = MaterialTheme.typography.bodySmall, color = NexaPrimaryGlow)
                }
            }
            TextButton(onClick = onResetWizard, modifier = Modifier.testTag("upload_reset_btn")) {
                Text("Reset", color = NexaTextMuted)
            }
        }

        // Step Indicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("1. Media & Art", "2. Credits & Info", "3. Rights & Publish").forEachIndexed { idx, label ->
                val active = state.step == idx
                val completed = state.step > idx
                Surface(
                    onClick = { onUpdateState { it.copy(step = idx) } },
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        active -> NexaPrimary
                        completed -> NexaPrimary.copy(alpha = 0.25f)
                        else -> NexaSurface
                    },
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, if (active) NexaPrimaryGlow else NexaBorder, RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active || completed) Color.White else NexaTextMuted,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                    )
                }
            }
        }

        when (state.step) {
            // STEP 1: MEDIA TYPE SELECTOR + FILE INSPECTION + 16:9 THUMBNAIL / COVER ART
            0 -> {
                // Media Type Selector (Audio Song vs Music Video)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MediaType.entries.forEach { type ->
                        val selected = state.mediaType == type
                        Surface(
                            onClick = { onSelectMediaType(type) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) NexaPrimary.copy(alpha = 0.22f) else NexaSurface,
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) NexaPrimaryGlow else NexaBorder,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .testTag("upload_type_${type.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (type == MediaType.VIDEO) Icons.Rounded.Videocam else Icons.Rounded.AudioFile,
                                    contentDescription = null,
                                    tint = if (selected) NexaPrimaryGlow else NexaTextMuted,
                                    modifier = Modifier.size(26.dp)
                                )
                                Text(
                                    text = type.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) NexaTextPrimary else NexaTextMuted,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (type == MediaType.VIDEO) "MP4 • Max 100 MB" else "MP3/WAV/AAC • 25 MB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexaTextMuted
                                )
                            }
                        }
                    }
                }

                // Media File Picker Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = NexaSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NexaBorder, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (isVideo) "Music Video File (MP4 • Max 100 MB)" else "Audio Master (MP3, WAV, AAC/M4A • Max 25 MB)",
                            style = MaterialTheme.typography.titleSmall,
                            color = NexaTextPrimary
                        )
                        if (isVideo) {
                            Text(
                                text = "Tip: Recommend 720p or 1080p MP4 for smooth 4G/5G mobile streaming. A 2-second frame thumbnail is auto-captured if you skip custom artwork.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexaTextMuted
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    val mimes = if (isVideo) arrayOf("video/mp4", "video/*") else arrayOf("audio/*")
                                    mediaPicker.launch(mimes)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("upload_pick_audio_btn")
                            ) {
                                Icon(if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isVideo) "Select MP4 Video" else "Select Audio")
                            }
                            if (!isVideo) {
                                OutlinedButton(
                                    onClick = onOpenAiMusicLab,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("upload_open_lyria_btn")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NexaPrimaryGlow, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Lyria AI", color = NexaTextPrimary)
                                }
                            }
                        }

                        if (state.isInspectingAudio) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = NexaPrimaryGlow)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Inspecting binary Magic Bytes, decoding duration & hashing SHA-256…", color = NexaTextMuted, style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        if (state.audioValidationError != null) {
                            NexaErrorCard(message = state.audioValidationError)
                        }

                        state.validatedAudio?.let { media ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = NexaSuccess.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, NexaSuccess.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NexaSuccess, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("${media.mediaType.label} Verified (${media.format.wire})", style = MaterialTheme.typography.titleSmall, color = NexaSuccess)
                                    }
                                    Text(media.displayName, style = MaterialTheme.typography.bodySmall, color = NexaTextPrimary)
                                    Text(
                                        "Duration: ${formatDuration(media.durationMs)} • Size: ${formatFileSize(media.sizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NexaTextMuted
                                    )
                                    Text(
                                        "SHA-256: ${media.sha256Hash.take(40)}…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NexaPrimaryGlow
                                    )
                                }
                            }
                        }
                    }
                }

                // 16:9 Thumbnail / 1:1 Cover Artwork Picker
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = NexaSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NexaBorder, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (isVideo) "Widescreen Video Thumbnail (16:9 • Max 5 MB)" else "Cover Artwork / Thumbnail (16:9 or 1:1 • Max 5 MB)",
                            style = MaterialTheme.typography.titleSmall,
                            color = NexaTextPrimary
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(if (isVideo) 16f / 9f else 16f / 10f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(NexaSurfaceElevated)
                                .border(1.dp, NexaBorder, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (state.validatedCover != null) {
                                AsyncImage(
                                    model = state.validatedCover.localFileUri,
                                    contentDescription = "Selected thumbnail artwork preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (state.validatedCover.displayName.contains("_auto_thumb")) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.Black.copy(alpha = 0.78f),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(8.dp)
                                    ) {
                                        Text(
                                            text = "Auto-captured 2s Video Frame",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NexaPrimaryGlow,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.Image, contentDescription = null, tint = NexaTextMuted, modifier = Modifier.size(36.dp))
                                    Text("No thumbnail selected yet", style = MaterialTheme.typography.bodySmall, color = NexaTextMuted)
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                coverPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("upload_pick_cover_btn")
                        ) {
                            Text(if (state.validatedCover == null) "Upload Thumbnail / Cover Art" else "Change Thumbnail (${formatFileSize(state.validatedCover.sizeBytes)})", color = NexaTextPrimary)
                        }
                        if (state.coverValidationError != null) {
                            NexaErrorCard(message = state.coverValidationError)
                        }
                    }
                }

                Button(
                    onClick = { onUpdateState { it.copy(step = 1) } },
                    enabled = state.validatedAudio != null,
                    colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("upload_next_step_1_btn")
                ) {
                    Text("Continue to Song Credits & Description")
                }
            }

            // STEP 2: COMPLETE CREDITS, DESCRIPTION, QUALITY TAG + AI TRANSCRIPTION
            1 -> {
                OutlinedTextField(
                    value = state.title,
                    onValueChange = { v -> onUpdateState { it.copy(title = v.take(120)) } },
                    label = { Text("Song / Video Title *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_title_input")
                )
                OutlinedTextField(
                    value = state.primaryArtist,
                    onValueChange = { v -> onUpdateState { it.copy(primaryArtist = v.take(100)) } },
                    label = { Text("Singer / Performer (Sung By) *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_artist_input")
                )
                OutlinedTextField(
                    value = state.lyricist,
                    onValueChange = { v -> onUpdateState { it.copy(lyricist = v.take(120)) } },
                    label = { Text("Lyricist (Written By / किसने लिखा है)") },
                    placeholder = { Text("Name of song writer / lyricist") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_lyricist_input")
                )
                OutlinedTextField(
                    value = state.composer,
                    onValueChange = { v -> onUpdateState { it.copy(composer = v.take(120)) } },
                    label = { Text("Composer / Music Producer") },
                    placeholder = { Text("Music director or beat producer") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_composer_input")
                )
                OutlinedTextField(
                    value = state.featuringArtists,
                    onValueChange = { v -> onUpdateState { it.copy(featuringArtists = v.take(200)) } },
                    label = { Text("Featuring Artists (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.description,
                    onValueChange = { v -> onUpdateState { it.copy(description = v.take(1000)) } },
                    label = { Text("Detailed Song Description (Story / About)") },
                    placeholder = { Text("Share the story behind this song, studio gear, or message for fans…") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_description_input")
                )

                Text(if (isVideo) "Video Quality Tag" else "Audio Quality Tag", style = MaterialTheme.typography.labelMedium, color = NexaTextMuted)
                val qualityList = if (isVideo) NexaCatalogOptions.videoQualityOptions else NexaCatalogOptions.audioQualityOptions
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(qualityList) { tag ->
                        FilterChip(
                            selected = state.qualityTag == tag,
                            onClick = { onUpdateState { it.copy(qualityTag = tag) } },
                            label = { Text(tag) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NexaPrimary,
                                selectedLabelColor = Color.White,
                                containerColor = NexaSurface,
                                labelColor = NexaTextMuted
                            )
                        )
                    }
                }

                Text("Genre", style = MaterialTheme.typography.labelMedium, color = NexaTextMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(NexaCatalogOptions.uploadGenres) { genre ->
                        FilterChip(
                            selected = state.genre == genre,
                            onClick = { onUpdateState { it.copy(genre = genre) } },
                            label = { Text(genre) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NexaPrimary,
                                selectedLabelColor = Color.White,
                                containerColor = NexaSurface,
                                labelColor = NexaTextMuted
                            )
                        )
                    }
                }

                Text("Language", style = MaterialTheme.typography.labelMedium, color = NexaTextMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(NexaCatalogOptions.uploadLanguages) { lang ->
                        FilterChip(
                            selected = state.language == lang,
                            onClick = { onUpdateState { it.copy(language = lang) } },
                            label = { Text(lang) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NexaPrimary,
                                selectedLabelColor = Color.White,
                                containerColor = NexaSurface,
                                labelColor = NexaTextMuted
                            )
                        )
                    }
                }

                // Explicit Content / Mature Lyrics Rating (Play Store Safety)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NexaSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, if (state.explicit) NexaError.copy(alpha = 0.6f) else NexaBorder, RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = state.explicit,
                            onCheckedChange = { checked -> onUpdateState { it.copy(explicit = checked) } },
                            colors = CheckboxDefaults.colors(checkedColor = NexaError),
                            modifier = Modifier.testTag("upload_explicit_checkbox")
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Explicit Content / Mature Lyrics", style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary)
                            Text(
                                text = "Marks this release with an [E] badge and hides it from Guest Mode by default.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexaTextMuted
                            )
                        }
                    }
                }

                // AI Audio Transcription & Live Vocal Recorder
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = NexaSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NexaPrimary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("AI Lyrics Transcription (Gemini)", style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    state.validatedAudio?.let { audio ->
                                        onTranscribeAudio(audio.localFileUri, audio.format.mimeType, state.language)
                                    }
                                },
                                enabled = state.validatedAudio != null &&
                                    transcriptionState !is TranscriptionState.Loading &&
                                    transcriptionState !is TranscriptionState.Streaming,
                                colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("upload_transcribe_audio_btn")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Auto Lyrics")
                            }
                            OutlinedButton(
                                onClick = {
                                    if (isRecordingVocal) {
                                        val recordedUri = voiceRecorder.stopRecording()
                                        isRecordingVocal = false
                                        if (recordedUri != null) {
                                            onTranscribeAudio(recordedUri.toString(), "audio/mp4", state.language)
                                        }
                                    } else {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPerm) {
                                            voiceRecorder.startRecording().onSuccess { isRecordingVocal = true }
                                        } else {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("upload_record_vocal_btn")
                            ) {
                                Icon(
                                    imageVector = if (isRecordingVocal) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = null,
                                    tint = if (isRecordingVocal) NexaError else NexaPrimaryGlow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isRecordingVocal) "Stop" else "Mic Lyrics", color = NexaTextPrimary)
                            }
                        }

                        if (transcriptionState is TranscriptionState.Loading) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NexaPrimaryGlow)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Transcribing vocals…", color = NexaTextMuted, style = MaterialTheme.typography.bodySmall)
                            }
                        } else if (transcriptionState is TranscriptionState.Streaming) {
                            Text(transcriptionState.text, style = MaterialTheme.typography.bodySmall, color = NexaPrimaryGlow)
                        } else if (transcriptionState is TranscriptionState.Error) {
                            NexaErrorCard(message = transcriptionState.message)
                        }

                        OutlinedTextField(
                            value = state.lyricsTranscript,
                            onValueChange = { v -> onUpdateState { it.copy(lyricsTranscript = v.take(10_000)) } },
                            label = { Text("Lyrics / Transcript (editable)") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onUpdateState { it.copy(step = 0) } },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Back", color = NexaTextPrimary)
                    }
                    Button(
                        onClick = { onUpdateState { it.copy(step = 2) } },
                        enabled = state.title.isNotBlank() && state.primaryArtist.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("upload_next_step_2_btn")
                    ) {
                        Text("Review & Rights")
                    }
                }
            }

            // STEP 3: RIGHTS DECLARATION & PUBLISH / DRAFT
            else -> {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = NexaSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NexaBorder, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = NexaPrimaryGlow)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Release Summary & Credits", style = MaterialTheme.typography.titleMedium, color = NexaTextPrimary)
                        }
                        Text("${state.title} — ${state.primaryArtist}", style = MaterialTheme.typography.titleSmall, color = NexaTextPrimary)
                        Text(
                            "${state.mediaType.label} • ${state.qualityTag} • ${state.genre} • ${state.language} • ${formatDuration(state.validatedAudio?.durationMs ?: 0L)}" +
                                if (state.explicit) " • Explicit [E]" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexaTextMuted
                        )
                        if (state.lyricist.isNotBlank() || state.composer.isNotBlank()) {
                            Text(
                                text = buildString {
                                    if (state.lyricist.isNotBlank()) append("Written by: ${state.lyricist}")
                                    if (state.lyricist.isNotBlank() && state.composer.isNotBlank()) append("  •  ")
                                    if (state.composer.isNotBlank()) append("Music: ${state.composer}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = NexaPrimaryGlow
                            )
                        }
                        state.validatedAudio?.let {
                            Text("SHA-256: ${it.sha256Hash.take(32)}…", style = MaterialTheme.typography.labelSmall, color = NexaTextMuted)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.publishImmediately) "Publish Immediately" else "Save as Private Draft",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NexaTextPrimary
                                )
                                Text(
                                    text = if (state.publishImmediately) "Live on your Channel & Home Feed immediately." else "Only visible in your Studio Draft Manager.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NexaTextMuted
                                )
                            }
                            Switch(
                                checked = state.publishImmediately,
                                onCheckedChange = { checked -> onUpdateState { it.copy(publishImmediately = checked) } },
                                colors = SwitchDefaults.colors(checkedTrackColor = NexaPrimary),
                                modifier = Modifier.testTag("upload_publish_toggle")
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = state.rightsDeclared,
                                onCheckedChange = { checked -> onUpdateState { it.copy(rightsDeclared = checked) } },
                                colors = CheckboxDefaults.colors(checkedColor = NexaPrimary),
                                modifier = Modifier.testTag("upload_rights_checkbox")
                            )
                            Text(
                                text = "Rights Ownership Declaration (Mandatory): I confirm that I own 100% of the master audio/video and publishing rights (or hold full commercial rights) and that this release does not infringe third-party copyrights.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexaTextPrimary,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }
                    }
                }

                // Upload progress + Pause / Retry UI
                if (state.submissionStage != UploadSubmissionStage.IDLE) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = NexaSurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = when (state.submissionStage) {
                                        UploadSubmissionStage.UPLOADING -> "Uploading to Firebase Storage…"
                                        UploadSubmissionStage.PAUSED -> "Upload paused"
                                        UploadSubmissionStage.FAILED -> "Upload failed"
                                        UploadSubmissionStage.COMPLETE -> "Upload complete!"
                                        UploadSubmissionStage.IDLE -> ""
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NexaTextPrimary
                                )
                                Text(
                                    text = "${(state.uploadProgress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexaPrimaryGlow
                                )
                            }
                            LinearProgressIndicator(
                                progress = { state.uploadProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = if (state.submissionStage == UploadSubmissionStage.FAILED) NexaError else NexaPrimary,
                                trackColor = NexaSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (state.submissionStage == UploadSubmissionStage.UPLOADING) {
                                    OutlinedButton(onClick = onPauseUpload, shape = RoundedCornerShape(10.dp)) {
                                        Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Pause")
                                    }
                                }
                                if (state.submissionStage == UploadSubmissionStage.PAUSED || state.submissionStage == UploadSubmissionStage.FAILED) {
                                    Button(
                                        onClick = onSubmitUpload,
                                        colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Resume / Retry")
                                    }
                                }
                            }
                            if (state.submissionError != null) {
                                NexaErrorCard(message = state.submissionError)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onUpdateState { it.copy(step = 1) } },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Back", color = NexaTextPrimary)
                    }
                    Button(
                        onClick = onSubmitUpload,
                        enabled = state.validatedAudio != null &&
                            state.submissionStage != UploadSubmissionStage.UPLOADING &&
                            (!state.publishImmediately || state.rightsDeclared),
                        colors = ButtonDefaults.buttonColors(containerColor = NexaPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("upload_submit_final_btn")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (state.publishImmediately) "Publish Now" else "Save Draft")
                    }
                }
            }
        }
    }
}
