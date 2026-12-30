package com.mystify.android.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mystify.android.R
import com.mystify.android.ui.components.GlassSurface
import com.mystify.android.ui.components.LiquidBackground
import com.mystify.android.ui.state.AuthState
import com.mystify.android.ui.theme.LocalMystifyPalette
import com.mystify.android.ui.theme.springClickable

@Composable
fun LoginScreen(
    authState: AuthState,
    onSignInClick: () -> Unit,
    onOpenVerificationUrl: (String) -> Unit,
    onCancelLogin: () -> Unit,
) {
    val palette = LocalMystifyPalette.current
    val context = LocalContext.current

    LiquidBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 32.dp,
                tintAlpha = 0.52f,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(R.drawable.mystify_logo),
                        contentDescription = "Mystify",
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(22.dp)),
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Mystify",
                        style = MaterialTheme.typography.displaySmall,
                        color = palette.text,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Native Spotify audio engine with Liquid Glass",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(28.dp))

                    AnimatedContent(
                        targetState = authState,
                        transitionSpec = {
                            (fadeIn(tween(220)) + scaleIn(initialScale = 0.94f)) togetherWith fadeOut(tween(180))
                        },
                        label = "loginState",
                    ) { state ->
                        when (state) {
                            AuthState.Checking -> {
                                CircularProgressIndicator(color = palette.accent)
                            }
                            is AuthState.AwaitingCode -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Text(
                                        text = "Enter this code on Spotify",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.muted,
                                    )
                                    GlassSurface(
                                        cornerRadius = 18.dp,
                                        tintAlpha = 0.65f,
                                        modifier = Modifier.springClickable {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Spotify Code", state.code.userCode))
                                        },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Text(
                                                text = state.code.userCode,
                                                style = MaterialTheme.typography.headlineMedium.copy(
                                                    letterSpacing = 4.sp,
                                                    fontFeatureSettings = "tnum",
                                                ),
                                                color = palette.accent,
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Copy code",
                                                tint = palette.muted,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(CircleShape)
                                            .background(palette.accent)
                                            .springClickable {
                                                val url = state.code.verificationUriComplete.ifBlank { state.code.verificationUri }
                                                onOpenVerificationUrl(url)
                                            }
                                            .padding(vertical = 14.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.OpenInBrowser,
                                            contentDescription = null,
                                            tint = Color(0xFF061014),
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.size(8.dp))
                                        Text(
                                            text = "Open Spotify",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color(0xFF061014),
                                        )
                                    }
                                    Text(
                                        text = state.statusText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.muted,
                                    )
                                    Text(
                                        text = "Cancel",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.muted,
                                        modifier = Modifier
                                            .springClickable(onClick = onCancelLogin)
                                            .padding(8.dp),
                                    )
                                }
                            }
                            is AuthState.Error -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFFFF9B9B),
                                        textAlign = TextAlign.Center,
                                    )
                                    SignInButton(onClick = onSignInClick, accent = palette.accent)
                                }
                            }
                            AuthState.SignedOut, is AuthState.SignedIn -> {
                                SignInButton(onClick = onSignInClick, accent = palette.accent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SignInButton(onClick: () -> Unit, accent: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(accent)
            .springClickable(onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Sign in with Spotify",
            style = MaterialTheme.typography.titleMedium,
            color = Color(0xFF061014),
        )
    }
}
