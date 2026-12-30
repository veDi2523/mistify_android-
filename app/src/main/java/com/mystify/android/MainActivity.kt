package com.mystify.android

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.media3.common.util.UnstableApi
import com.mystify.android.service.PlaybackService
import com.mystify.android.ui.navigation.MainScaffold
import com.mystify.android.ui.screens.LoginScreen
import com.mystify.android.ui.state.AppViewModel
import com.mystify.android.ui.state.AuthState
import com.mystify.android.ui.theme.MystifyTheme

@UnstableApi
class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Best-effort for Android 13+ media notification */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as MystifyApp
        setContent {
            val palette by viewModel.palette.collectAsState()
            val engineState by app.engineState.collectAsState()
            val authState by viewModel.authState.collectAsState()

            LaunchedEffect(engineState) {
                when (val s = engineState) {
                    EngineInitState.Ready -> viewModel.bootstrap()
                    is EngineInitState.Failed -> viewModel.onEngineInitFailed(s.message)
                    EngineInitState.Loading -> Unit
                }
            }

            MystifyTheme(palette = palette) {
                when (authState) {
                    is AuthState.SignedIn -> MainScaffold(
                        viewModel = viewModel,
                        onEnsurePlaybackService = ::ensurePlaybackService,
                    )
                    else -> LoginScreen(
                        authState = authState,
                        onSignInClick = { viewModel.startDeviceLogin(::openCustomTab) },
                        onOpenVerificationUrl = ::openCustomTab,
                        onCancelLogin = viewModel::cancelLogin,
                    )
                }
            }
        }
    }

    private fun openCustomTab(url: String) {
        if (url.isBlank()) return
        runCatching {
            CustomTabsIntent.Builder().build().launchUrl(this, Uri.parse(url))
        }.onFailure {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
    }

    private fun ensurePlaybackService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        // Use startService so Media3 promotes the service to foreground only once playback is active.
        val intent = Intent(this, PlaybackService::class.java)
        runCatching { startService(intent) }
    }
}
