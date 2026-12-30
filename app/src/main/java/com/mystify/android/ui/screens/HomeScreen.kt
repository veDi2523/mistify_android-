package com.mystify.android.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mystify.android.core.CardDto
import com.mystify.android.core.HomeDataDto
import com.mystify.android.core.greetingForHour
import com.mystify.android.ui.components.ErrorBanner
import com.mystify.android.ui.components.GlassSurface
import com.mystify.android.ui.components.ShelfCard
import com.mystify.android.ui.state.UiState
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.springClickable
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    state: UiState<HomeDataDto>,
    onRetry: () -> Unit,
    onCardClick: (CardDto) -> Unit,
    onToggleTheme: () -> Unit,
    bottomPadding: PaddingValues,
) {
    val palette = LocalMystifyPalette.current
    var greeting by remember { mutableStateOf(greetingForHour()) }
    LaunchedEffect(Unit) {
        while (true) {
            greeting = greetingForHour()
            delay(60_000L)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = greeting,
                style = MaterialTheme.typography.displaySmall,
                color = palette.text,
                modifier = Modifier.weight(1f),
            )
            GlassSurface(
                shape = CircleShape,
                tintAlpha = 0.5f,
                modifier = Modifier
                    .size(42.dp)
                    .springClickable(onClick = onToggleTheme),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = "Settings & Themes",
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.size(8.dp))
            GlassSurface(
                shape = CircleShape,
                tintAlpha = 0.5f,
                modifier = Modifier
                    .size(42.dp)
                    .springClickable(onClick = onRetry),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh",
                        tint = palette.text,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        AnimatedContent(
            targetState = state,
            transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
            label = "homeState",
        ) { current ->
            when (current) {
                UiState.Idle, UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.accent)
                    }
                }
                is UiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        ErrorBanner(message = current.message, onRetry = onRetry)
                    }
                }
                is UiState.Ready -> {
                    if (current.data.sections.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Nothing to show right now",
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.muted,
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
                            verticalArrangement = Arrangement.spacedBy(22.dp),
                        ) {
                            items(
                                items = current.data.sections.withIndex().toList(),
                                key = { (idx, s) -> "${s.uri.ifBlank { s.title }}_$idx" },
                            ) { (_, section) ->
                                Column(modifier = Modifier.animateItem()) {
                                    Text(
                                        text = section.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = palette.text,
                                        modifier = Modifier.padding(horizontal = 20.dp),
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 20.dp),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        items(
                                            items = section.cards.withIndex().toList(),
                                            key = { (idx, c) -> "${c.uri.ifBlank { c.title }}_$idx" },
                                        ) { (_, card) ->
                                            ShelfCard(
                                                card = card,
                                                onClick = { onCardClick(card) },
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
}
