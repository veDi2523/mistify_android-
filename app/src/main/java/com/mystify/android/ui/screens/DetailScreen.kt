package com.mystify.android.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mystify.android.core.CardDto
import com.mystify.android.core.TrackDto
import com.mystify.android.ui.components.ArtworkImage
import com.mystify.android.ui.components.ErrorBanner
import com.mystify.android.ui.components.GlassSurface
import com.mystify.android.ui.components.PlayPillButton
import com.mystify.android.ui.components.ShelfCard
import com.mystify.android.ui.components.TrackRow
import com.mystify.android.ui.state.DetailPayload
import com.mystify.android.ui.state.UiState
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.springClickable

@Composable
fun DetailScreen(
    state: UiState<DetailPayload>,
    playingTrackUri: String?,
    likedUris: Set<String>,
    savedLibraryUris: Set<String> = emptySet(),
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlayTracks: (label: String, uri: String, tracks: List<TrackDto>, start: Int) -> Unit,
    onShufflePlay: (label: String, uri: String, tracks: List<TrackDto>) -> Unit,
    onToggleLike: (String) -> Unit,
    onToggleSaveEntity: (String) -> Unit = {},
    onAddToPlaylist: (TrackDto) -> Unit = {},
    onOpenCard: (CardDto) -> Unit,
    bottomPadding: PaddingValues,
) {
    val palette = LocalMystifyPalette.current
    val listState = rememberLazyListState()
    val parallaxOffset by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset * 0.35f
            } else {
                0f
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (state) {
            UiState.Idle, UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(top = 64.dp)) {
                    ErrorBanner(message = state.message, onRetry = onRetry)
                }
            }
            is UiState.Ready -> {
                val payload = state.data
                val (title, subtitle, artUrl, contextUri, tracks, artistAlbums) = when (payload) {
                    is DetailPayload.Playlist -> DetailHeader(
                        payload.page.title,
                        payload.page.description.ifBlank { payload.page.owner },
                        payload.page.art.pick(640),
                        payload.page.uri,
                        payload.page.tracks,
                        emptyList(),
                    )
                    is DetailPayload.Album -> DetailHeader(
                        payload.page.title,
                        listOf(payload.page.artistNames, payload.page.year).filter { it.isNotBlank() }.joinToString(" • "),
                        payload.page.art.pick(640),
                        payload.page.uri,
                        payload.page.tracks,
                        emptyList(),
                    )
                    is DetailPayload.Artist -> DetailHeader(
                        payload.page.name,
                        if (payload.page.monthlyListeners > 0) "${payload.page.monthlyListeners} monthly listeners" else "Artist",
                        payload.page.art.pick(640) ?: payload.page.headerArt.pick(640),
                        payload.page.uri,
                        payload.page.topTracks,
                        payload.page.albums + payload.page.singles,
                    )
                }
                val canSaveEntity = contextUri.isNotBlank() && contextUri != "liked" && !contextUri.contains(":collection")
                val isEntitySaved = contextUri in savedLibraryUris

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = 56.dp, bottom = bottomPadding.calculateBottomPadding() + 28.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ArtworkImage(
                                url = artUrl,
                                contentDescription = title,
                                round = payload is DetailPayload.Artist,
                                cornerRadius = 24.dp,
                                modifier = Modifier
                                    .width(220.dp)
                                    .aspectRatio(1f)
                                    .graphicsLayer {
                                        translationY = parallaxOffset
                                        val shrink = (1f - (parallaxOffset / 700f)).coerceIn(0.84f, 1f)
                                        scaleX = shrink
                                        scaleY = shrink
                                    },
                            )
                            Spacer(Modifier.height(18.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.displaySmall,
                                color = palette.text,
                                textAlign = TextAlign.Center,
                            )
                            if (subtitle.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.muted,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                )
                            }
                            Spacer(Modifier.height(18.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                PlayPillButton(
                                    label = "Play",
                                    onClick = { onPlayTracks(title, contextUri, tracks, 0) },
                                )
                                GlassSurface(
                                    shape = CircleShape,
                                    tintAlpha = 0.55f,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .springClickable { onShufflePlay(title, contextUri, tracks) },
                                ) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shuffle,
                                            contentDescription = "Shuffle",
                                            tint = palette.accent,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                                if (canSaveEntity) {
                                    if (payload is DetailPayload.Artist) {
                                        GlassSurface(
                                            shape = CircleShape,
                                            tintAlpha = if (isEntitySaved) 0.78f else 0.52f,
                                            modifier = Modifier.springClickable { onToggleSaveEntity(contextUri) },
                                        ) {
                                            Text(
                                                text = if (isEntitySaved) "Following" else "Follow",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isEntitySaved) palette.accent else palette.text,
                                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 13.dp),
                                            )
                                        }
                                    } else {
                                        GlassSurface(
                                            shape = CircleShape,
                                            tintAlpha = 0.55f,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .springClickable { onToggleSaveEntity(contextUri) },
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = if (isEntitySaved) androidx.compose.material.icons.Icons.Rounded.Favorite else androidx.compose.material.icons.Icons.Rounded.FavoriteBorder,
                                                    contentDescription = if (isEntitySaved) "Remove from library" else "Save to library",
                                                    tint = if (isEntitySaved) palette.accent else palette.text,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                        }
                    }

                    itemsIndexed(tracks, key = { idx, t -> "${t.uri}_$idx" }) { idx, track ->
                        TrackRow(
                            track = track,
                            isPlaying = track.uri == playingTrackUri,
                            liked = track.uri in likedUris,
                            onClick = { onPlayTracks(title, contextUri, tracks, idx) },
                            onToggleLike = { onToggleLike(track.uri) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            modifier = Modifier.animateItem(),
                        )
                    }

                    if (artistAlbums.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(20.dp))
                            Text(
                                text = "Releases",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.text,
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                            Spacer(Modifier.height(12.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(artistAlbums.withIndex().toList(), key = { (idx, c) -> "${c.uri}_$idx" }) { (_, card) ->
                                    ShelfCard(card = card, onClick = { onOpenCard(card) })
                                }
                            }
                        }
                    }
                }
            }
        }

        GlassSurface(
            shape = CircleShape,
            tintAlpha = 0.6f,
            modifier = Modifier
                .padding(start = 16.dp, top = 10.dp)
                .size(42.dp)
                .springClickable(onClick = onBack),
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = palette.text,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

private data class DetailHeader(
    val title: String,
    val subtitle: String,
    val artUrl: String?,
    val uri: String,
    val tracks: List<TrackDto>,
    val releases: List<CardDto>,
)
