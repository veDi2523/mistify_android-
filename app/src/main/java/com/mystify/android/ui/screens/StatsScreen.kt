package com.mystify.android.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mystify.android.core.StatsSummary
import com.mystify.android.ui.components.GlassSurface
import com.mystify.android.ui.components.LiquidBackground
import com.mystify.android.ui.components.formatDurationMs
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.springClickable

@Composable
fun StatsSheet(
    summary: StatsSummary,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalMystifyPalette.current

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
                    text = "Listening Stats",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.text,
                    modifier = Modifier.weight(1f),
                )
                GlassSurface(
                    shape = CircleShape,
                    tintAlpha = 0.5f,
                    modifier = Modifier
                        .size(40.dp)
                        .springClickable(onClick = onClearHistory),
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear history", tint = palette.muted, modifier = Modifier.size(20.dp))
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

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatTile("This week", "${summary.weeklyPlays} plays", "${summary.weeklyMinutes} min", Modifier.weight(1f))
                        StatTile("All time", "${summary.totalPlays} plays", "${summary.totalMinutes} min", Modifier.weight(1f))
                    }
                }
                if (summary.topArtists.isNotEmpty()) {
                    item {
                        Text("Top Artists", style = MaterialTheme.typography.titleLarge, color = palette.text)
                        Spacer(Modifier.height(8.dp))
                        GlassSurface(cornerRadius = 20.dp, tintAlpha = 0.5f, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                summary.topArtists.forEach { (artist, count) ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(artist, style = MaterialTheme.typography.bodyLarge, color = palette.text, modifier = Modifier.weight(1f))
                                        Text("$count×", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                                    }
                                }
                            }
                        }
                    }
                }
                if (summary.topTracks.isNotEmpty()) {
                    item {
                        Text("Top Tracks", style = MaterialTheme.typography.titleLarge, color = palette.text)
                    }
                    items(summary.topTracks.withIndex().toList(), key = { (idx, p) -> "${p.first}_$idx" }) { (idx, pair) ->
                        GlassSurface(cornerRadius = 16.dp, tintAlpha = 0.45f, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("${idx + 1}", style = MaterialTheme.typography.titleMedium, color = palette.accent, modifier = Modifier.width(28.dp))
                                Text(pair.first, style = MaterialTheme.typography.bodyLarge, color = palette.text, modifier = Modifier.weight(1f), maxLines = 1)
                                Text("${pair.second}×", style = MaterialTheme.typography.labelMedium, color = palette.muted)
                            }
                        }
                    }
                }
                if (summary.recent.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                            Text("Play some music to build your weekly recap", style = MaterialTheme.typography.bodyLarge, color = palette.muted)
                        }
                    }
                } else {
                    item {
                        Text("Recent Plays", style = MaterialTheme.typography.titleLarge, color = palette.text)
                    }
                    items(summary.recent.withIndex().toList(), key = { (idx, r) -> "${r.uri}_${r.playedAtMs}_$idx" }) { (_, rec) ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.title, style = MaterialTheme.typography.titleMedium, color = palette.text, maxLines = 1)
                                Text(rec.artistNames, style = MaterialTheme.typography.bodyMedium, color = palette.muted, maxLines = 1)
                            }
                            Text(formatDurationMs(rec.durationMs), style = MaterialTheme.typography.labelSmall, color = palette.muted)
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, primary: String, secondary: String, modifier: Modifier = Modifier) {
    val palette = LocalMystifyPalette.current
    GlassSurface(cornerRadius = 22.dp, tintAlpha = 0.55f, modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.muted)
            Text(primary, style = MaterialTheme.typography.titleLarge, color = palette.accent)
            Text(secondary, style = MaterialTheme.typography.bodyMedium, color = palette.text)
        }
    }
}
