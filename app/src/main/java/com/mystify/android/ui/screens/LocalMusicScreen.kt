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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mystify.android.core.TrackDto
import com.mystify.android.ui.components.GlassSurface
import com.mystify.android.ui.components.LiquidBackground
import com.mystify.android.ui.components.PlayPillButton
import com.mystify.android.ui.components.TrackRow
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.springClickable

@Composable
fun LocalMusicSheet(
    tracks: List<TrackDto>,
    hasPermission: Boolean,
    playingTrackUri: String?,
    likedUris: Set<String>,
    onRequestPermission: () -> Unit,
    onRescan: () -> Unit,
    onPlayTracks: (List<TrackDto>, Int) -> Unit,
    onToggleLike: (String) -> Unit,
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
                    text = "Local Music",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.text,
                    modifier = Modifier.weight(1f),
                )
                if (hasPermission) {
                    GlassSurface(
                        shape = CircleShape,
                        tintAlpha = 0.5f,
                        modifier = Modifier
                            .size(40.dp)
                            .springClickable(onClick = onRescan),
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = palette.text, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.width(8.dp))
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

            if (!hasPermission) {
                Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    GlassSurface(cornerRadius = 26.dp, tintAlpha = 0.55f) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = palette.accent, modifier = Modifier.size(42.dp))
                            Text("Allow audio access", style = MaterialTheme.typography.titleLarge, color = palette.text)
                            Text(
                                "Mystify scans your device's MP3, FLAC, OGG, WAV, and M4A tracks directly via MediaStore with zero file copying.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.muted,
                            )
                            PlayPillButton(label = "Grant Access", onClick = onRequestPermission)
                        }
                    }
                }
            } else if (tracks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No local audio files found on this device", style = MaterialTheme.typography.bodyLarge, color = palette.muted)
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${tracks.size} songs", style = MaterialTheme.typography.bodyMedium, color = palette.muted, modifier = Modifier.weight(1f))
                            PlayPillButton(label = "Play All", onClick = { onPlayTracks(tracks, 0) })
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    itemsIndexed(tracks, key = { idx, t -> "${t.uri}_$idx" }) { idx, track ->
                        TrackRow(
                            track = track,
                            isPlaying = track.uri == playingTrackUri,
                            liked = track.uri in likedUris,
                            onClick = { onPlayTracks(tracks, idx) },
                            onToggleLike = { onToggleLike(track.uri) },
                        )
                    }
                }
            }
        }
    }
}
