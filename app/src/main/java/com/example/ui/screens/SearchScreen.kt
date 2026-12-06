package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.audio.PlayerState
import com.example.model.MusicTrack
import com.example.model.NexaCatalogOptions
import com.example.model.UiState
import com.example.ui.components.NexaEmptyStateCard
import com.example.ui.components.NexaErrorCard
import com.example.ui.components.NexaShimmerSkeletonList
import com.example.ui.components.TrackRowCard
import com.example.ui.theme.NexaBackground
import com.example.ui.theme.NexaBorder
import com.example.ui.theme.NexaPrimary
import com.example.ui.theme.NexaPrimaryGlow
import com.example.ui.theme.NexaSurface
import com.example.ui.theme.NexaTextMuted
import com.example.ui.theme.NexaTextPrimary

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.Alignment

@Composable
fun SearchCatalogScreen(
    query: String,
    selectedGenre: String,
    selectedLanguage: String,
    resultsState: UiState<List<MusicTrack>>,
    playerState: PlayerState,
    onQueryChange: (String) -> Unit,
    onGenreChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onOpenSongDetail: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    bottomPadding: PaddingValues
) {
    if (onBack != null) BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NexaBackground)
            .let { if (onBack != null) it.statusBarsPadding().navigationBarsPadding() else it }
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("search_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = NexaTextPrimary)
                }
            }
            Text(
                text = "Search",
                style = MaterialTheme.typography.headlineMedium,
                color = NexaTextPrimary
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Songs, artists, genres, @creators…", color = NexaTextMuted) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search", tint = NexaPrimaryGlow) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear search", tint = NexaTextMuted)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NexaPrimary,
                unfocusedBorderColor = NexaBorder,
                focusedContainerColor = NexaSurface,
                unfocusedContainerColor = NexaSurface,
                focusedTextColor = NexaTextPrimary,
                unfocusedTextColor = NexaTextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_query_input")
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text("Genre", style = MaterialTheme.typography.labelMedium, color = NexaTextMuted)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            items(NexaCatalogOptions.genres) { genre ->
                FilterChip(
                    selected = selectedGenre == genre,
                    onClick = { onGenreChange(genre) },
                    label = { Text(genre) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NexaPrimary,
                        selectedLabelColor = Color.White,
                        containerColor = NexaSurface,
                        labelColor = NexaTextMuted
                    ),
                    modifier = Modifier.testTag("search_genre_$genre")
                )
            }
        }

        Text("Language", style = MaterialTheme.typography.labelMedium, color = NexaTextMuted)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            items(NexaCatalogOptions.languages) { lang ->
                FilterChip(
                    selected = selectedLanguage == lang,
                    onClick = { onLanguageChange(lang) },
                    label = { Text(lang) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NexaPrimary,
                        selectedLabelColor = Color.White,
                        containerColor = NexaSurface,
                        labelColor = NexaTextMuted
                    ),
                    modifier = Modifier.testTag("search_lang_$lang")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (resultsState) {
            is UiState.Loading -> NexaShimmerSkeletonList(count = 4)
            is UiState.Error -> NexaErrorCard(message = resultsState.message)
            is UiState.Success -> {
                if (resultsState.data.isEmpty()) {
                    NexaEmptyStateCard(
                        icon = Icons.Rounded.SearchOff,
                        title = "No matching tracks",
                        subtitle = if (query.isBlank() && selectedGenre == "All" && selectedLanguage == "All") {
                            "No tracks have been published yet. Upload or generate a track to populate the catalog."
                        } else {
                            "Try clearing filters or searching with different keywords."
                        }
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(
                            top = 4.dp,
                            bottom = bottomPadding.calculateBottomPadding() + 20.dp
                        )
                    ) {
                        items(resultsState.data, key = { it.id }) { track ->
                            TrackRowCard(
                                track = track,
                                isCurrentTrack = playerState.currentTrack?.id == track.id,
                                isPlaying = playerState.isPlaying,
                                onPlayClick = { onPlayTrack(track, resultsState.data) },
                                onRowClick = { onOpenSongDetail(track.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
