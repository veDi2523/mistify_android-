package com.mystify.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Smartphone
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.mystify.android.ui.components.GlassSurface
import com.mystify.android.ui.components.LiquidBackground
import com.mystify.android.ui.components.PlayPillButton
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.springClickable

@Composable
fun DevicesJamSheet(
    statusMessage: String,
    onResolveJamLink: (String) -> Unit,
    onScanCastDevices: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalMystifyPalette.current
    var jamLink by remember { mutableStateOf("") }

    LiquidBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Devices & Jam",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.text,
                    modifier = Modifier.weight(1f),
                )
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

            // Current device card
            GlassSurface(cornerRadius = 22.dp, tintAlpha = 0.6f, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Smartphone, contentDescription = null, tint = palette.accent, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("This phone", style = MaterialTheme.typography.titleMedium, color = palette.accent)
                        Text("Native Rust AAudio / Oboe engine", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                    }
                }
            }

            // Spotify Jam join section
            Text("Spotify Jam", style = MaterialTheme.typography.titleLarge, color = palette.text)
            GlassSurface(cornerRadius = 22.dp, tintAlpha = 0.5f, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Group, contentDescription = null, tint = palette.accent)
                        Text("Paste a spotify.link or socialsession URL", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                    }
                    GlassSurface(cornerRadius = 14.dp, tintAlpha = 0.6f, modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            if (jamLink.isEmpty()) {
                                Text("https://spotify.link/…", style = MaterialTheme.typography.bodyLarge, color = palette.muted.copy(alpha = 0.6f))
                            }
                            BasicTextField(
                                value = jamLink,
                                onValueChange = { jamLink = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.text),
                                cursorBrush = SolidColor(palette.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    PlayPillButton(label = "Join Jam", onClick = { if (jamLink.isNotBlank()) onResolveJamLink(jamLink) })
                }
            }

            // Cast / Sonos / DLNA discovery
            Text("Network Speakers", style = MaterialTheme.typography.titleLarge, color = palette.text)
            GlassSurface(cornerRadius = 22.dp, tintAlpha = 0.5f, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Cast, contentDescription = null, tint = palette.accent)
                        Text("Google Cast, Sonos & DLNA/UPnP", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                    }
                    PlayPillButton(label = "Scan Network", onClick = onScanCastDevices)
                    if (statusMessage.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(statusMessage, style = MaterialTheme.typography.bodyMedium, color = palette.accent)
                    }
                }
            }
        }
    }
}
