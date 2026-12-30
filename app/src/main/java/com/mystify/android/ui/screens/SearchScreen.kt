package com.mystify.android.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.mystify.android.core.CardDto
import com.mystify.android.core.SearchDataDto
import com.mystify.android.core.TrackDto
import com.mystify.android.ui.components.ErrorBanner
import com.mystify.android.ui.components.GlassSurface
import com.mystify.android.ui.components.ShelfCard
import com.mystify.android.ui.components.TrackRow
import com.mystify.android.ui.state.UiState
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.LocalReducedMotion
import com.mystify.android.ui.theme.springClickable

enum class SearchFilter(val label: String) {
    All("All"),
    Songs("Songs"),
    Artists("Artists"),
    Albums("Albums"),
    Playlists("Playlists"),
}

@Composable
fun SearchScreen(
    query: String,
    state: UiState<SearchDataDto>,
    playingTrackUri: String?,
    likedUris: Set<String>,
    onQueryChange: (String) -> Unit,
    onTrackClick: (TrackDto) -> Unit,
    onCardClick: (CardDto) -> Unit,
    onToggleLike: (String) -> Unit,
    onAddToPlaylist: (TrackDto) -> Unit = {},
    bottomPadding: PaddingValues,
) {
    val palette = LocalMystifyPalette.current
    val reduced = LocalReducedMotion.current
    var activeFilter by remember { mutableStateOf(SearchFilter.All) }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Search",
            style = MaterialTheme.typography.displaySmall,
            color = palette.text,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
        )
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = CircleShape,
            tintAlpha = 0.6f,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = palette.muted,
                    modifier = Modifier.size(22.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Songs, artists, albums, playlists…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.muted.copy(alpha = 0.7f),
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.text),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = palette.muted,
                        modifier = Modifier
                            .size(20.dp)
                            .springClickable { onQueryChange("") },
                    )
                }
            }
        }

        // Category Filter Tabs on top
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchFilter.entries.forEach { filter ->
                val selected = filter == activeFilter
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selected) palette.accent.copy(alpha = 0.26f)
                            else Color.White.copy(alpha = 0.07f),
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) palette.accent else Color.White.copy(alpha = 0.14f),
                            shape = CircleShape,
                        )
                        .springClickable(pressedScale = 0.94f) { activeFilter = filter }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) palette.accent else palette.text,
                    )
                }
            }
        }

        when (state) {
            UiState.Idle -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Search Spotify's catalog",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.muted,
                    )
                }
            }
            UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent)
                }
            }
            is UiState.Error -> {
                ErrorBanner(message = state.message, onRetry = { onQueryChange(query) })
            }
            is UiState.Ready -> {
                val results = state.data
                val hasAny = results.tracks.isNotEmpty() || results.artists.isNotEmpty() ||
                    results.albums.isNotEmpty() || results.playlists.isNotEmpty()
                if (!hasAny) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No results for \"$query\"",
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.muted,
                        )
                    }
                } else {
                    AnimatedContent(
                        targetState = activeFilter,
                        transitionSpec = {
                            if (reduced) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            else fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                        },
                        label = "searchFilterBody",
                    ) { filter ->
                        when (filter) {
                            SearchFilter.All -> {
                                LazyColumn(
                                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    if (results.tracks.isNotEmpty()) {
                                        item {
                                            Text(
                                                text = "Songs",
                                                style = MaterialTheme.typography.titleLarge,
                                                color = palette.text,
                                                modifier = Modifier.padding(horizontal = 20.dp),
                                            )
                                        }
                                        items(results.tracks.take(12).withIndex().toList(), key = { (idx, t) -> "${t.uri}_$idx" }) { (_, track) ->
                                            TrackRow(
                                                track = track,
                                                isPlaying = track.uri == playingTrackUri,
                                                liked = track.uri in likedUris,
                                                onClick = { onTrackClick(track) },
                                                onToggleLike = { onToggleLike(track.uri) },
                                                onAddToPlaylist = { onAddToPlaylist(track) },
                                                modifier = Modifier.animateItem(),
                                            )
                                        }
                                    }
                                    if (results.artists.isNotEmpty()) {
                                        item { SearchCardShelf("Artists", results.artists, onCardClick) }
                                    }
                                    if (results.albums.isNotEmpty()) {
                                        item { SearchCardShelf("Albums", results.albums, onCardClick) }
                                    }
                                    if (results.playlists.isNotEmpty()) {
                                        item { SearchCardShelf("Playlists", results.playlists, onCardClick) }
                                    }
                                }
                            }
                            SearchFilter.Songs -> {
                                if (results.tracks.isEmpty()) {
                                    SearchEmptyCategory("No songs found")
                                } else {
                                    LazyColumn(
                                        contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
                                    ) {
                                        items(results.tracks.withIndex().toList(), key = { (idx, t) -> "${t.uri}_$idx" }) { (_, track) ->
                                            TrackRow(
                                                track = track,
                                                isPlaying = track.uri == playingTrackUri,
                                                liked = track.uri in likedUris,
                                                onClick = { onTrackClick(track) },
                                                onToggleLike = { onToggleLike(track.uri) },
                                                onAddToPlaylist = { onAddToPlaylist(track) },
                                                modifier = Modifier.animateItem(),
                                            )
                                        }
                                    }
                                }
                            }
                            SearchFilter.Artists -> SearchCardGrid(results.artists, "No artists found", onCardClick, bottomPadding)
                            SearchFilter.Albums -> SearchCardGrid(results.albums, "No albums found", onCardClick, bottomPadding)
                            SearchFilter.Playlists -> SearchCardGrid(results.playlists, "No playlists found", onCardClick, bottomPadding)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchEmptyCategory(message: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = message, style = MaterialTheme.typography.bodyLarge, color = LocalMystifyPalette.current.muted)
    }
}

@Composable
private fun SearchCardGrid(
    cards: List<CardDto>,
    emptyMessage: String,
    onCardClick: (CardDto) -> Unit,
    bottomPadding: PaddingValues,
) {
    if (cards.isEmpty()) {
        SearchEmptyCategory(emptyMessage)
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            bottom = bottomPadding.calculateBottomPadding() + 24.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        items(cards.withIndex().toList(), key = { (idx, c) -> "${c.uri.ifBlank { c.title }}_$idx" }) { (_, card) ->
            ShelfCard(card = card, onClick = { onCardClick(card) }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SearchCardShelf(
    title: String,
    cards: List<CardDto>,
    onCardClick: (CardDto) -> Unit,
) {
    val palette = LocalMystifyPalette.current
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.text,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(cards.withIndex().toList(), key = { (idx, c) -> "${c.uri.ifBlank { c.title }}_$idx" }) { (_, card) ->
                ShelfCard(card = card, onClick = { onCardClick(card) })
            }
        }
    }
}
