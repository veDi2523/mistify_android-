package com.mystify.android.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mystify.android.core.LyricsDto
import com.mystify.android.ui.components.GlassSurface
import com.mystify.android.ui.components.LiquidBackground
import com.mystify.android.ui.state.UiState
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.LocalReducedMotion
import com.mystify.android.ui.theme.MystifyMotion
import com.mystify.android.ui.theme.springClickable
import kotlinx.coroutines.delay

@Composable
fun LyricsSheet(
    trackTitle: String,
    lyricsState: UiState<LyricsDto>,
    timingOffsetMs: Long,
    playing: Boolean,
    positionProvider: () -> Long,
    onAdjustOffset: (Long) -> Unit,
    onSeekMs: (Long) -> Unit,
    onRetry: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val palette = LocalMystifyPalette.current
    val reduced = LocalReducedMotion.current
    val listState = rememberLazyListState()
    var posMs by remember { mutableLongStateOf(positionProvider()) }

    LaunchedEffect(playing, trackTitle) {
        while (playing) {
            posMs = positionProvider()
            delay(80L)
        }
        posMs = positionProvider()
    }

    val effectiveMs = posMs + timingOffsetMs
    val lines = (lyricsState as? UiState.Ready)?.data?.lines.orEmpty()
    val activeIdx = remember(effectiveMs, lines) {
        lines.indexOfLast { it.startMs <= effectiveMs }.coerceAtLeast(0)
    }

    LaunchedEffect(activeIdx, lines.size) {
        if (lines.isNotEmpty() && activeIdx >= 0) {
            listState.animateScrollToItem(index = (activeIdx - 2).coerceAtLeast(0))
        }
    }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Lyrics",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.text,
                    )
                    Text(
                        text = trackTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        maxLines = 1,
                    )
                }
                GlassSurface(
                    shape = CircleShape,
                    tintAlpha = 0.5f,
                    modifier = Modifier.padding(end = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Earlier",
                            tint = palette.text,
                            modifier = Modifier
                                .size(24.dp)
                                .springClickable { onAdjustOffset(-250L) },
                        )
                        Text(
                            text = "%+.2fs".format(timingOffsetMs / 1000f),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                        )
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Later",
                            tint = palette.text,
                            modifier = Modifier
                                .size(24.dp)
                                .springClickable { onAdjustOffset(250L) },
                        )
                    }
                }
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

            when (lyricsState) {
                UiState.Idle, UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.accent)
                    }
                }
                is UiState.Error -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = lyricsState.message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.muted,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(16.dp))
                        GlassSurface(shape = CircleShape, tintAlpha = 0.6f, modifier = Modifier.springClickable(onClick = onRetry)) {
                            Text("Retry", style = MaterialTheme.typography.labelMedium, color = palette.accent, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
                        }
                    }
                }
                is UiState.Ready -> {
                    val data = lyricsState.data
                    if (data.lines.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "No synced lyrics found for this track",
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.muted,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(16.dp))
                            GlassSurface(shape = CircleShape, tintAlpha = 0.6f, modifier = Modifier.springClickable(onClick = onRetry)) {
                                Text("Retry", style = MaterialTheme.typography.labelMedium, color = palette.accent, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
                            }
                        }
                    } else {
                        val direction = if (data.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                        CompositionLocalProvider(LocalLayoutDirection provides direction) {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                itemsIndexed(data.lines, key = { idx, l -> "${l.startMs}_$idx" }) { idx, line ->
                                    val isActive = idx == activeIdx && data.syncType != "UNSYNCED"
                                    val alpha by animateFloatAsState(
                                        targetValue = when {
                                            data.syncType == "UNSYNCED" -> 0.92f
                                            isActive -> 1f
                                            idx < activeIdx -> 0.42f
                                            else -> 0.56f
                                        },
                                        animationSpec = MystifyMotion.motionSpec(MystifyMotion.FluidSpring, reduced),
                                        label = "lyricAlpha",
                                    )
                                    val scale by animateFloatAsState(
                                        targetValue = if (isActive) 1.03f else 0.98f,
                                        animationSpec = MystifyMotion.motionSpec(MystifyMotion.SnappySpring, reduced),
                                        label = "lyricScale",
                                    )
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                this.alpha = alpha
                                                scaleX = scale
                                                scaleY = scale
                                            }
                                            .springClickable(pressedScale = 0.97f) {
                                                if (data.syncType != "UNSYNCED") onSeekMs(line.startMs)
                                            },
                                    ) {
                                        Text(
                                            text = line.words,
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontSize = if (line.isBackground) 18.sp else 23.sp,
                                                lineHeight = 30.sp,
                                                fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
                                            ),
                                            color = if (isActive) palette.accent else palette.text,
                                        )
                                        if (!line.translation.isNullOrBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = line.translation,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.muted,
                                            )
                                        }
                                        if (!line.backgroundWords.isNullOrBlank()) {
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = line.backgroundWords,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.muted.copy(alpha = 0.85f),
                                            )
                                        }
                                    }
                                }
                                item {
                                    data.providerDisplayName?.takeIf { it.isNotBlank() }?.let { provider ->
                                        Text(
                                            text = "Lyrics provided by $provider",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.muted.copy(alpha = 0.6f),
                                            modifier = Modifier.padding(top = 12.dp),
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
