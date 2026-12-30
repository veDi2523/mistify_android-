package com.mystify.android.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mystify.android.core.LibraryDto
import com.mystify.android.core.LibraryItemDto
import com.mystify.android.ui.components.ArtworkImage
import com.mystify.android.ui.components.ErrorBanner
import com.mystify.android.ui.components.GlassSurface
import com.mystify.android.ui.state.UiState
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.springClickable

@Composable
fun LibraryScreen(
    state: UiState<LibraryDto>,
    gridMode: Boolean,
    onToggleGridMode: () -> Unit,
    onItemClick: (String) -> Unit,
    onRetry: () -> Unit,
    onLogout: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val palette = LocalMystifyPalette.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Your Library",
                style = MaterialTheme.typography.displaySmall,
                color = palette.text,
                modifier = Modifier.weight(1f),
            )
            GlassSurface(
                shape = CircleShape,
                tintAlpha = 0.5f,
                modifier = Modifier
                    .size(42.dp)
                    .springClickable(onClick = onToggleGridMode),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (gridMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                        contentDescription = "Toggle layout",
                        tint = palette.text,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            GlassSurface(
                shape = CircleShape,
                tintAlpha = 0.5f,
                modifier = Modifier
                    .size(42.dp)
                    .springClickable(onClick = onRetry),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Rounded.Refresh,
                        contentDescription = "Refresh library",
                        tint = palette.text,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            GlassSurface(
                shape = CircleShape,
                tintAlpha = 0.5f,
                modifier = Modifier
                    .size(42.dp)
                    .springClickable(onClick = onLogout),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "Sign out",
                        tint = palette.muted,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }

        // Liked Songs Hero Card
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .springClickable { onItemClick("liked") },
            cornerRadius = 20.dp,
            tintAlpha = 0.5f,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(palette.accent.copy(alpha = 0.25f), Color.Transparent),
                        ),
                    )
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(palette.accent, palette.bgTop),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        text = "Liked Songs",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text,
                    )
                    Text(
                        text = "Your saved tracks",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        when (state) {
            UiState.Idle, UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent)
                }
            }
            is UiState.Error -> {
                ErrorBanner(message = state.message, onRetry = onRetry)
            }
            is UiState.Ready -> {
                if (state.data.items.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No playlists or albums yet",
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.muted,
                        )
                    }
                } else {
                    AnimatedContent(
                        targetState = gridMode,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                        label = "libraryLayout",
                    ) { isGrid ->
                        if (isGrid) {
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
                                items(state.data.items.withIndex().toList(), key = { (idx, item) -> "${item.uri}_$idx" }) { (_, item) ->
                                    LibraryGridItem(item = item, onClick = { onItemClick(item.uri) })
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
                            ) {
                                items(state.data.items.withIndex().toList(), key = { (idx, item) -> "${item.uri}_$idx" }) { (_, item) ->
                                    LibraryListItem(item = item, onClick = { onItemClick(item.uri) })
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
private fun LibraryGridItem(item: LibraryItemDto, onClick: () -> Unit) {
    val palette = LocalMystifyPalette.current
    val settings = com.mystify.android.core.LocalMystifySettings.current
    val coversOnly = settings.appearance.libraryCoversOnly
    Column(modifier = Modifier.springClickable(onClick = onClick)) {
        ArtworkImage(
            url = item.art.pick(settings.artworkTargetPx(400)),
            contentDescription = item.name,
            round = item.kind.equals("Artist", ignoreCase = true),
            cornerRadius = palette.cardRadius,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )
        if (!coversOnly) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.subtitle.ifBlank { item.kind },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LibraryListItem(item: LibraryItemDto, onClick: () -> Unit) {
    val palette = LocalMystifyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .springClickable(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkImage(
            url = item.art.pick(200),
            contentDescription = item.name,
            round = item.kind.equals("Artist", ignoreCase = true),
            cornerRadius = 12.dp,
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.subtitle.ifBlank { item.kind },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
