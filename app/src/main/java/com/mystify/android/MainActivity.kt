package com.mystify.android

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.media3.common.util.UnstableApi
import com.mystify.android.core.I18n
import com.mystify.android.core.ListeningJournal
import com.mystify.android.core.LocalMusicScanner
import com.mystify.android.core.OfflineMonitor
import com.mystify.android.core.StatsSummary
import com.mystify.android.core.TrackDto
import com.mystify.android.service.PlaybackService
import com.mystify.android.ui.navigation.MainScaffold
import com.mystify.android.ui.screens.LoginScreen
import com.mystify.android.ui.state.AppViewModel
import com.mystify.android.ui.state.AuthState
import com.mystify.android.ui.theme.MystifyAllThemes
import com.mystify.android.ui.theme.MystifyTheme
import kotlinx.coroutines.delay

@UnstableApi
class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()
    private lateinit var offlineMonitor: OfflineMonitor
    private lateinit var journal: ListeningJournal
    private var localTracksState = mutableStateOf<List<TrackDto>>(emptyList())
    private var hasAudioPermState = mutableStateOf(false)
    private var statsState = mutableStateOf(StatsSummary())

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Best-effort for Android 13+ media notification */ }

    private val audioPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasAudioPermState.value = granted
        if (granted) rescanLocalMusic()
    }

    private val backgroundImagePicker = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) persistCustomBackground(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        offlineMonitor = OfflineMonitor(this)
        journal = ListeningJournal(this)
        hasAudioPermState.value = checkAudioPermission()
        statsState.value = journal.loadSummary()

        val prefs = getSharedPreferences("mystify_prefs", Context.MODE_PRIVATE)
        prefs.getString("language", "en")?.let { I18n.setLanguage(this, it) }
        prefs.getString("theme_id", "aurora")?.let { viewModel.selectTheme(it) }
        viewModel.initSettings(com.mystify.android.core.SettingsStore.load(this))

        val app = application as MystifyApp
        setContent {
            val basePalette by viewModel.palette.collectAsState()
            val settings by viewModel.settings.collectAsState()
            val engineState by app.engineState.collectAsState()
            val authState by viewModel.authState.collectAsState()
            val activeLang by I18n.language.collectAsState()
            val isOffline by offlineMonitor.isOffline.collectAsState()
            val playerState by viewModel.playerState.collectAsState()

            val effectiveThemeId = settings.scheduledThemeId(basePalette.id)
            val scheduledPalette = if (effectiveThemeId != basePalette.id) {
                MystifyAllThemes.byId(effectiveThemeId)
            } else {
                basePalette
            }

            var spectrumHue by remember { mutableFloatStateOf(0f) }
            val spectrumDelayMs = (settings.effectiveFrameDelayMs() * 4L).coerceAtLeast(64L)
            LaunchedEffect(scheduledPalette.id, playerState.playing, spectrumDelayMs, settings.performance.reduceMotion) {
                while (scheduledPalette.id == "spectrum" && playerState.playing && !settings.performance.reduceMotion) {
                    spectrumHue = (spectrumHue + 1.5f) % 360f
                    delay(spectrumDelayMs)
                }
            }

            // Record every played song into the private on-device journal (respects history setting).
            LaunchedEffect(playerState.nowPlaying?.uri, playerState.playing, settings.audio.addToSpotifyHistory) {
                val track = playerState.nowPlaying
                if (track != null && playerState.playing && settings.audio.addToSpotifyHistory) {
                    journal.recordPlay(track)
                    statsState.value = journal.loadSummary()
                }
            }

            // Persist selected theme ID and full settings across restarts.
            LaunchedEffect(basePalette.id) {
                prefs.edit().putString("theme_id", basePalette.id).apply()
            }
            LaunchedEffect(settings) {
                com.mystify.android.core.SettingsStore.save(this@MainActivity, settings)
            }

            val resolvedPalette = MystifyAllThemes.resolveDynamic(
                base = scheduledPalette,
                coverAccent = null,
                coverDark = null,
                spectrumHue = spectrumHue,
            )

            LaunchedEffect(engineState) {
                when (val s = engineState) {
                    EngineInitState.Ready -> viewModel.bootstrap()
                    is EngineInitState.Failed -> viewModel.onEngineInitFailed(s.message)
                    EngineInitState.Loading -> Unit
                }
            }

            val bgMedia = com.mystify.android.core.AppBackgroundMedia(
                currentCoverUrl = playerState.nowPlaying?.art?.pick(settings.artworkTargetPx(800)),
                customImagePath = settings.appearance.customBackgroundPath,
            )
            val dir = if (activeLang.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            val forceReduceMotion = settings.performance.reduceMotion || settings.performance.graphicsQuality == "off"
            CompositionLocalProvider(
                LocalLayoutDirection provides dir,
                com.mystify.android.core.LocalMystifySettings provides settings,
                com.mystify.android.core.LocalBackgroundMedia provides bgMedia,
            ) {
                com.mystify.android.ui.theme.ProvideReducedMotion(forceReduce = forceReduceMotion) {
                    MystifyTheme(palette = resolvedPalette) {
                        when (authState) {
                            is AuthState.SignedIn -> MainScaffold(
                                viewModel = viewModel,
                                activeLanguage = activeLang,
                                isOffline = isOffline,
                                hasAudioPermission = hasAudioPermState.value,
                                localTracks = localTracksState.value,
                                statsSummary = statsState.value,
                                onSelectLanguage = { code ->
                                    I18n.setLanguage(this@MainActivity, code)
                                    prefs.edit().putString("language", code).apply()
                                },
                                onPickBackgroundImage = ::pickBackgroundImage,
                                onClearBackgroundImage = ::clearBackgroundImage,
                                onRequestAudioPermission = ::requestAudioPermission,
                                onRescanLocalMusic = ::rescanLocalMusic,
                                onRefreshStats = { statsState.value = journal.loadSummary() },
                                onClearStats = {
                                    journal.clear()
                                    statsState.value = StatsSummary()
                                },
                                onCopyDebugInfo = ::copyDebugInfo,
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
        }
    }

    override fun onDestroy() {
        offlineMonitor.release()
        super.onDestroy()
    }

    private fun checkAudioPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestAudioPermission() {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        audioPermission.launch(perm)
    }

    private fun rescanLocalMusic() {
        Thread {
            val scanned = LocalMusicScanner.scanTracks(this)
            localTracksState.value = scanned
            val folders = LocalMusicScanner.uniqueFolders(scanned)
            if (folders.isNotEmpty()) {
                viewModel.registerLocalFolders(folders)
            }
        }.start()
    }

    private fun pickBackgroundImage() {
        backgroundImagePicker.launch(
            androidx.activity.result.PickVisualMediaRequest(
                ActivityResultContracts.PickVisualMedia.ImageOnly,
            ),
        )
    }

    private fun clearBackgroundImage() {
        val bgDir = filesDir.resolve("mystify/bg")
        bgDir.listFiles()?.forEach { it.delete() }
        viewModel.updateAppearance {
            it.copy(
                customBackgroundPath = null,
                backgroundSource = if (it.backgroundSource == "custom_image") "theme" else it.backgroundSource,
            )
        }
    }

    private fun persistCustomBackground(uri: Uri) {
        Thread {
            runCatching {
                val bgDir = filesDir.resolve("mystify/bg").apply { mkdirs() }
                val dest = bgDir.resolve("custom_bg_${System.currentTimeMillis()}.img")
                contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                } ?: return@runCatching
                bgDir.listFiles()?.filter { it.absolutePath != dest.absolutePath }?.forEach { it.delete() }
                viewModel.updateAppearance {
                    it.copy(
                        backgroundSource = "custom_image",
                        customBackgroundPath = dest.absolutePath,
                    )
                }
                runOnUiThread {
                    Toast.makeText(this, "Background image updated", Toast.LENGTH_SHORT).show()
                }
            }.onFailure {
                runOnUiThread {
                    Toast.makeText(this, "Could not load image", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun copyDebugInfo() {
        val crashLog = filesDir.resolve("mystify/logs/last-crash.log")
            .takeIf { it.exists() }
            ?.readText()
            ?.take(800)
            ?: "none"
        val s = viewModel.settings.value
        val info = buildString {
            appendLine("Mystify Android v0.9.13")
            appendLine("Android API: ${Build.VERSION.SDK_INT}")
            appendLine("ABI: ${Build.SUPPORTED_ABIS.joinToString()}")
            appendLine("Theme: ${viewModel.palette.value.id} (auto=${s.appearance.autoThemeMode}, bg=${s.appearance.backgroundSource})")
            appendLine("Layout: ${s.appearance.layoutMode} | Graphics: ${s.performance.graphicsQuality} | Energy: ${s.performance.energySaver}")
            appendLine("Quality idx: ${s.audio.streamingQualityIndex} | Format: ${viewModel.playerState.value.formatLabel.ifBlank { "none" }} | Crossfade: ${s.audio.crossfadeEnabled} (${s.audio.crossfadeSecs}s)")
            appendLine("Language: ${I18n.language.value.code}")
            appendLine("Offline: ${offlineMonitor.isOffline.value}")
            appendLine("Last crash: $crashLog")
        }
        val cm = getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("Mystify Debug Info", info))
        Toast.makeText(this, "Debug info copied", Toast.LENGTH_SHORT).show()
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
        val intent = Intent(this, PlaybackService::class.java)
            .setAction(PlaybackService.ACTION_ENSURE_FOREGROUND)
        runCatching { ContextCompat.startForegroundService(this, intent) }
            .onFailure { runCatching { startService(intent) } }
    }
}
