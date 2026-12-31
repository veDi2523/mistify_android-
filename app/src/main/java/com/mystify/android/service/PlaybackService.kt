package com.mystify.android.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.mystify.android.MainActivity
import com.mystify.android.R
import com.mystify.android.core.PlayerCommandDto
import com.mystify.android.core.PlayerStateDto
import com.mystify.android.core.RustBridge
import com.mystify.android.core.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground MediaSessionService keeping playback alive in the background and publishing
 * Android system media controls (notification shade, lockscreen, Bluetooth/headset buttons).
 */
@UnstableApi
class PlaybackService : MediaSessionService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    private lateinit var rustPlayer: RustSessionPlayer
    private lateinit var audioManager: AudioManager
    private lateinit var notificationManager: NotificationManager
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var noisyReceiverRegistered = false
    private var hasAudioFocus = false
    private var pausedByFocusLoss = false
    private var duckedVolumeRestore: Float? = null
    private var isForeground = false

    private var artJob: Job? = null
    private var cachedArtUrl: String? = null
    private var cachedArtBitmap: Bitmap? = null

    private val focusRequest: AudioFocusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                PlatformAudioAttributes.Builder()
                    .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
                    .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAcceptsDelayedFocusGain(true)
            .setOnAudioFocusChangeListener { change ->
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS -> {
                        pausedByFocusLoss = false
                        serviceScope.launch { RustBridge.sendCommand(PlayerCommandDto.Pause) }
                    }
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                        if (RustBridge.playerState.value.playing) {
                            pausedByFocusLoss = true
                            serviceScope.launch { RustBridge.sendCommand(PlayerCommandDto.Pause) }
                        }
                    }
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                        val currentVol = RustBridge.playerState.value.volume
                        if (duckedVolumeRestore == null) {
                            duckedVolumeRestore = currentVol
                            serviceScope.launch {
                                RustBridge.sendCommand(PlayerCommandDto.SetVolume((currentVol * 0.25f).coerceIn(0.05f, 1f)))
                            }
                        }
                    }
                    AudioManager.AUDIOFOCUS_GAIN -> {
                        duckedVolumeRestore?.let { vol ->
                            duckedVolumeRestore = null
                            serviceScope.launch { RustBridge.sendCommand(PlayerCommandDto.SetVolume(vol)) }
                        }
                        if (pausedByFocusLoss) {
                            pausedByFocusLoss = false
                            serviceScope.launch {
                                if (!RustBridge.playerState.value.playing) {
                                    RustBridge.sendCommand(PlayerCommandDto.TogglePause)
                                }
                            }
                        }
                    }
                }
            }
            .build()
    }

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                val shouldPause = context?.let { SettingsStore.shouldPauseOnDisconnect(it) } ?: true
                if (shouldPause) {
                    pausedByFocusLoss = false
                    serviceScope.launch { RustBridge.sendCommand(PlayerCommandDto.Pause) }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AudioManager::class.java)
        notificationManager = getSystemService(NotificationManager::class.java)
        ensureNotificationChannel()

        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "mystify:playback").apply {
            setReferenceCounted(false)
        }
        val wm = applicationContext.getSystemService(WifiManager::class.java)
        val wifiMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            WifiManager.WIFI_MODE_FULL_LOW_LATENCY
        } else {
            @Suppress("DEPRECATION")
            WifiManager.WIFI_MODE_FULL_HIGH_PERF
        }
        wifiLock = wm?.createWifiLock(wifiMode, "mystify:wifi_stream")?.apply {
            setReferenceCounted(false)
        }

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        rustPlayer = RustSessionPlayer(serviceScope)
        mediaSession = MediaSession.Builder(this, rustPlayer)
            .setSessionActivity(sessionActivityIntent)
            .build()

        serviceScope.launch {
            RustBridge.playerState.collectLatest { state ->
                rustPlayer.updateFromRust(state)
                syncSystemPlaybackState(state)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PREV -> serviceScope.launch { RustBridge.sendCommand(PlayerCommandDto.Previous) }
            ACTION_TOGGLE -> serviceScope.launch { RustBridge.sendCommand(PlayerCommandDto.TogglePause) }
            ACTION_NEXT -> serviceScope.launch { RustBridge.sendCommand(PlayerCommandDto.Next) }
            ACTION_STOP -> serviceScope.launch {
                RustBridge.sendCommand(PlayerCommandDto.Stop)
                stopSelf()
            }
        }
        // Always satisfy startForegroundService() immediately when started on Android 8+.
        val currentState = RustBridge.playerState.value
        if (intent?.action == ACTION_ENSURE_FOREGROUND || currentState.playing || currentState.nowPlaying != null) {
            promoteOrUpdateNotification(currentState, forceForeground = intent?.action == ACTION_ENSURE_FOREGROUND)
        }
        super.onStartCommand(intent, flags, startId)
        return START_STICKY
    }

    private fun syncSystemPlaybackState(state: PlayerStateDto) {
        val keepAlive = state.playing || state.audioLoading
        if (keepAlive) {
            if (state.playing && !hasAudioFocus) {
                hasAudioFocus = audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
            registerNoisyIfNeeded()
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(4 * 60 * 60 * 1000L)
            }
            if (wifiLock?.isHeld == false) {
                runCatching { wifiLock?.acquire() }
            }
        } else {
            unregisterNoisyIfNeeded()
            if (!pausedByFocusLoss && hasAudioFocus) {
                runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
                hasAudioFocus = false
            }
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
            if (wifiLock?.isHeld == true) {
                runCatching { wifiLock?.release() }
            }
        }
        promoteOrUpdateNotification(state, forceForeground = false)
    }

    private fun promoteOrUpdateNotification(state: PlayerStateDto, forceForeground: Boolean) {
        val session = mediaSession ?: return
        val track = state.nowPlaying
        if (track == null && !forceForeground) {
            artJob?.cancel()
            if (isForeground) {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                isForeground = false
            }
            notificationManager.cancel(NOTIFICATION_ID)
            return
        }

        val artUrl = track?.art?.pick(400)
        if (artUrl != cachedArtUrl) {
            cachedArtUrl = artUrl
            cachedArtBitmap = null
            artJob?.cancel()
            if (!artUrl.isNullOrBlank()) {
                artJob = serviceScope.launch {
                    val bmp = loadArtworkBitmap(artUrl)
                    if (bmp != null && cachedArtUrl == artUrl) {
                        cachedArtBitmap = bmp
                        val latest = RustBridge.playerState.value
                        val updated = buildMediaNotification(session, latest, bmp)
                        runCatching { notificationManager.notify(NOTIFICATION_ID, updated) }
                    }
                }
            }
        }

        val notification = buildMediaNotification(session, state, cachedArtBitmap)
        if (state.playing || state.audioLoading || forceForeground) {
            runCatching {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    } else {
                        0
                    },
                )
                isForeground = true
            }
        } else {
            // Keep the media card visible when paused so the user can resume from lockscreen/shade.
            if (isForeground) {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
                isForeground = false
            }
            runCatching { notificationManager.notify(NOTIFICATION_ID, notification) }
        }
    }

    private fun buildMediaNotification(
        session: MediaSession,
        state: PlayerStateDto,
        artwork: Bitmap?,
    ): Notification {
        val track = state.nowPlaying
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val prevIntent = serviceActionPendingIntent(ACTION_PREV, 1)
        val toggleIntent = serviceActionPendingIntent(ACTION_TOGGLE, 2)
        val nextIntent = serviceActionPendingIntent(ACTION_NEXT, 3)

        val playPauseIcon = if (state.playing) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val playPauseLabel = if (state.playing) "Pause" else "Play"

        val subtitle = when {
            !state.error.isNullOrBlank() -> state.error
            state.audioLoading -> "Buffering…"
            else -> track?.artistNames?.ifBlank { track.album?.name.orEmpty() } ?: "Ready to play"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_music)
            .setContentTitle(track?.title ?: getString(R.string.app_name))
            .setContentText(subtitle)
            .setSubText(track?.album?.name?.takeIf { it.isNotBlank() })
            .setLargeIcon(artwork)
            .setContentIntent(openApp)
            .setDeleteIntent(serviceActionPendingIntent(ACTION_STOP, 4))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true)
            .setOngoing(state.playing)
            .setShowWhen(false)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevIntent)
            .addAction(playPauseIcon, playPauseLabel, toggleIntent)
            .addAction(android.R.drawable.ic_media_next, "Next", nextIntent)
            .setStyle(
                MediaStyleNotificationHelper.MediaStyle(session)
                    .setShowActionsInCompactView(0, 1, 2),
            )
            .build()
    }

    private fun serviceActionPendingIntent(action: String, reqCode: Int): PendingIntent {
        val intent = Intent(this, PlaybackService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private suspend fun loadArtworkBitmap(url: String): Bitmap? = try {
        val loader = SingletonImageLoader.get(applicationContext)
        val request = ImageRequest.Builder(applicationContext)
            .data(url)
            .size(256, 256)
            .allowHardware(false)
            .build()
        withContext(Dispatchers.IO) {
            loader.execute(request).image?.toBitmap()
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Exception) {
        null
    }

    private fun ensureNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Playback controls",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Media playback controls on notification shade and lock screen"
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun registerNoisyIfNeeded() {
        if (noisyReceiverRegistered) return
        ContextCompat.registerReceiver(
            this,
            noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        noisyReceiverRegistered = true
    }

    private fun unregisterNoisyIfNeeded() {
        if (!noisyReceiverRegistered) return
        runCatching { unregisterReceiver(noisyReceiver) }
        noisyReceiverRegistered = false
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep playing in the background when active or buffering; stop cleanly if idle/paused.
        val state = RustBridge.playerState.value
        if (!state.playing && !state.audioLoading) {
            stopSelf()
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        artJob?.cancel()
        unregisterNoisyIfNeeded()
        if (hasAudioFocus) {
            runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
            hasAudioFocus = false
        }
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
        if (wifiLock?.isHeld == true) {
            runCatching { wifiLock?.release() }
        }
        if (isForeground) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isForeground = false
        }
        mediaSession?.release()
        mediaSession = null
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "mystify_playback"
        const val NOTIFICATION_ID = 1001
        const val ACTION_ENSURE_FOREGROUND = "com.mystify.android.action.ENSURE_FOREGROUND"
        private const val ACTION_PREV = "com.mystify.android.action.PREV"
        private const val ACTION_TOGGLE = "com.mystify.android.action.TOGGLE"
        private const val ACTION_NEXT = "com.mystify.android.action.NEXT"
        private const val ACTION_STOP = "com.mystify.android.action.STOP"
    }
}

@UnstableApi
private class RustSessionPlayer(
    private val scope: CoroutineScope,
) : SimpleBasePlayer(android.os.Looper.getMainLooper()) {
    private var lastState: PlayerStateDto = PlayerStateDto()
    private val mediaAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    fun updateFromRust(state: PlayerStateDto) {
        lastState = state
        invalidateState()
    }

    override fun getState(): State {
        val track = lastState.nowPlaying
        val commands = Player.Commands.Builder()
            .addAll(
                Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_PREPARE,
                Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
                Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                Player.COMMAND_SET_SHUFFLE_MODE,
                Player.COMMAND_SET_REPEAT_MODE,
                Player.COMMAND_STOP,
                Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                Player.COMMAND_GET_TIMELINE,
                Player.COMMAND_GET_METADATA,
                Player.COMMAND_GET_AUDIO_ATTRIBUTES,
            )
            .build()

        val playbackState = when {
            track == null -> Player.STATE_IDLE
            lastState.audioLoading -> Player.STATE_BUFFERING
            else -> Player.STATE_READY
        }

        val repeatMode = when (lastState.repeat) {
            "track" -> Player.REPEAT_MODE_ONE
            "context" -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }

        val builder = State.Builder()
            .setAvailableCommands(commands)
            .setAudioAttributes(mediaAttributes)
            .setPlayWhenReady(lastState.playing, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setPlaybackState(playbackState)
            .setShuffleModeEnabled(lastState.shuffle)
            .setRepeatMode(repeatMode)
            .setContentPositionMs { RustBridge.positionMs().coerceAtLeast(0L) }

        if (track != null) {
            val artUrl = track.art.pick(640)
            val metadata = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artistNames)
                .setAlbumTitle(track.album?.name)
                .setArtworkUri(artUrl?.let(Uri::parse))
                .build()
            val durationUs = if (lastState.durationMs > 0) lastState.durationMs * 1000L else C.TIME_UNSET
            val itemData = MediaItemData.Builder(track.uri.ifBlank { "mystify:current" })
                .setMediaItem(
                    MediaItem.Builder()
                        .setMediaId(track.uri.ifBlank { "mystify:current" })
                        .setMediaMetadata(metadata)
                        .build(),
                )
                .setMediaMetadata(metadata)
                .setDurationUs(durationUs)
                .setIsSeekable(lastState.durationMs > 0)
                .build()
            builder.setPlaylist(listOf(itemData))
            builder.setCurrentMediaItemIndex(0)
        }
        return builder.build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        scope.launch {
            if (playWhenReady) {
                if (!lastState.playing) RustBridge.sendCommand(PlayerCommandDto.TogglePause)
            } else {
                RustBridge.sendCommand(PlayerCommandDto.Pause)
            }
        }
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(
        mediaItemIndex: Int,
        positionMs: Long,
        seekCommand: Int,
    ): ListenableFuture<*> {
        scope.launch {
            when (seekCommand) {
                Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> {
                    RustBridge.sendCommand(PlayerCommandDto.Next)
                }
                Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> {
                    RustBridge.sendCommand(PlayerCommandDto.Previous)
                }
                else -> {
                    if (positionMs != C.TIME_UNSET) {
                        RustBridge.sendCommand(PlayerCommandDto.SeekMs(positionMs.coerceAtLeast(0L)))
                    }
                }
            }
        }
        return Futures.immediateVoidFuture()
    }

    override fun handleSetShuffleModeEnabled(shuffleModeEnabled: Boolean): ListenableFuture<*> {
        if (shuffleModeEnabled != lastState.shuffle) {
            scope.launch { RustBridge.sendCommand(PlayerCommandDto.ToggleShuffle) }
        }
        return Futures.immediateVoidFuture()
    }

    override fun handleSetRepeatMode(repeatMode: Int): ListenableFuture<*> {
        val mode = when (repeatMode) {
            Player.REPEAT_MODE_ONE -> "track"
            Player.REPEAT_MODE_ALL -> "context"
            else -> "off"
        }
        scope.launch { RustBridge.sendCommand(PlayerCommandDto.SetRepeat(mode)) }
        return Futures.immediateVoidFuture()
    }

    override fun handleStop(): ListenableFuture<*> {
        scope.launch { RustBridge.sendCommand(PlayerCommandDto.Stop) }
        return Futures.immediateVoidFuture()
    }
}
