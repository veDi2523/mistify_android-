package com.mystify.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mystify.android.core.UpcomingItemDto
import com.mystify.android.ui.components.ArtworkImage
import com.mystify.android.ui.components.GlassSurface
import com.mystify.android.ui.components.LiquidBackground
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.springClickable

@Composable
fun QueueSheet(
    items: List<UpcomingItemDto>,
    shuffleMode: String,
    onSelectShuffleMode: (String) -> Unit,
    onPlayUpcoming: (Int) -> Unit,
    onMoveUpcoming: (Int, Int) -> Unit,
    onClearUpcoming: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalMystifyPalette.current
    val shuffleModes = listOf("random" to "Random", "balanced" to "Balanced", "fresh" to "Fresh", "smart" to "Smart")

    LiquidBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Up Next (${items.size})",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.text,
                    modifier = Modifier.weight(1f),
                )
                GlassSurface(
                    shape = CircleShape,
                    tintAlpha = 0.5f,
                    modifier = Modifier
                        .size(40.dp)
                        .springClickable(onClick = onClearUpcoming),
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear queue", tint = palette.muted, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.width(8.dp))
                GlassSurface(
                    shape = CircleShape,
                    tintAlpha = 0.55f,
                    modifier = Modifier
                        .size(40.dp)
                        .springClickable(onClick = onDismiss),
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.text)
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp),
            ) {
                items(shuffleModes, key = { it.first }) { (id, label) ->
                    val active = id == shuffleMode
                    GlassSurface(
                        shape = CircleShape,
                        tintAlpha = if (active) 0.78f else 0.42f,
                        modifier = Modifier.springClickable { onSelectShuffleMode(id) },
                    ) {
                        Text(
                            text = "Shuffle: $label",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) palette.accent else palette.text,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            if (items.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Queue is empty",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.muted,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(items, key = { "${it.source}_${it.track.uri}_${it.index}" }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .springClickable(pressedScale = 0.98f) { onPlayUpcoming(item.index) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ArtworkImage(
                                url = item.track.art.pick(200),
                                contentDescription = item.track.title,
                                cornerRadius = 10.dp,
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.track.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${item.track.artistNames} • ${item.source}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (item.index > 0) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Move up",
                                    tint = palette.muted,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .springClickable { onMoveUpcoming(item.index, item.index - 1) }
                                        .padding(6.dp),
                                )
                            }
                            if (item.index < items.lastIndex) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = "Move down",
                                    tint = palette.muted,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .springClickable { onMoveUpcoming(item.index, item.index + 1) }
                                        .padding(6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
