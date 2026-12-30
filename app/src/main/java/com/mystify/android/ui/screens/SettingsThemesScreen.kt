package com.mystify.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mystify.android.core.AppLanguage
import com.mystify.android.core.I18n
import com.mystify.android.ui.components.GlassSurface
import com.mystify.android.ui.components.LiquidBackground
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.MystifyAllThemes
import com.mystify.android.ui.theme.springClickable

@Composable
fun SettingsThemesSheet(
    selectedThemeId: String,
    smartCrossfade: Boolean,
    activeLanguage: AppLanguage,
    isOffline: Boolean,
    onSelectTheme: (String) -> Unit,
    onToggleCrossfade: (Boolean) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onOpenDevicesCast: () -> Unit,
    onOpenLocalMusic: () -> Unit,
    onOpenStats: () -> Unit,
    onCopyDebugInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalMystifyPalette.current

    LiquidBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = I18n.tr("Settings"),
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.text,
                    modifier = Modifier.weight(1f),
                )
                if (isOffline) {
                    GlassSurface(shape = CircleShape, tintAlpha = 0.6f, modifier = Modifier.padding(end = 8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = palette.accent, modifier = Modifier.size(14.dp))
                            Text("Offline", style = MaterialTheme.typography.labelSmall, color = palette.accent)
                        }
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

            // Theme Gallery (all 12 Mystify themes)
            Text("Theme Gallery (12)", style = MaterialTheme.typography.titleMedium, color = palette.text)
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                contentPadding = PaddingValues(0.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                userScrollEnabled = false,
            ) {
                items(MystifyAllThemes.ALL, key = { it.id }) { theme ->
                    val selected = theme.id == selectedThemeId
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(theme.bgTop, theme.bgBottom),
                                ),
                            )
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) theme.accent else Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(16.dp),
                            )
                            .springClickable { onSelectTheme(theme.id) }
                            .padding(10.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(theme.accent),
                            )
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = theme.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = theme.text,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Playback toggles
            GlassSurface(cornerRadius = 20.dp, tintAlpha = 0.5f, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Smart crossfade", style = MaterialTheme.typography.titleMedium, color = palette.text)
                        Text("Blend tracks smoothly without cutting album intros", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                    }
                    Switch(
                        checked = smartCrossfade,
                        onCheckedChange = onToggleCrossfade,
                        colors = SwitchDefaults.colors(checkedTrackColor = palette.accent),
                    )
                }
            }

            // Phase 3 Quick Entries
            Text("More", style = MaterialTheme.typography.titleMedium, color = palette.text)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickNavPill("Devices & Cast", onOpenDevicesCast, Modifier.weight(1f))
                QuickNavPill("Local Music", onOpenLocalMusic, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickNavPill("Listening Stats", onOpenStats, Modifier.weight(1f))
                QuickNavPill("Copy Debug Info", onCopyDebugInfo, Modifier.weight(1f))
            }

            // 13 Languages + English (RTL automatic for Arabic)
            Text("Language (${I18n.LANGUAGES.size})", style = MaterialTheme.typography.titleMedium, color = palette.text)
            GlassSurface(cornerRadius = 20.dp, tintAlpha = 0.5f, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    I18n.LANGUAGES.forEach { lang ->
                        val active = lang.code == activeLanguage.code
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .springClickable(pressedScale = 0.98f) { onSelectLanguage(lang.code) }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = lang.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (active) palette.accent else palette.text,
                                modifier = Modifier.weight(1f),
                            )
                            if (lang.rtl) {
                                Text("RTL", style = MaterialTheme.typography.labelSmall, color = palette.muted, modifier = Modifier.padding(end = 8.dp))
                            }
                            if (active) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun QuickNavPill(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalMystifyPalette.current
    GlassSurface(
        cornerRadius = 18.dp,
        tintAlpha = 0.52f,
        modifier = modifier.springClickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = palette.accent)
        }
    }
}
