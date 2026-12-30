package com.mystify.android.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.mystify.android.core.PlayerCommandDto
import com.mystify.android.core.PlayerStateDto
import com.mystify.android.core.RustBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground MediaSessionService syncing Android media controls, lock-screen metadata,
 * audio focus, and headphone-disconnect auto-pause with the Rust audio engine.
 */
@UnstableApi
class PlaybackService : MediaSessionService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    private lateinit var rustPlayer: RustSessionPlayer
    private lateinit var audioManager: AudioManager
    private var wakeLock: PowerManager.WakeLock? = null
    private var noisyReceiverRegistered = false
    private var hasAudioFocus = false

    private val focusRequest: AudioFocusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                    serviceScope.launch { RustBridge.sendCommand(PlayerCommandDto.Pause) }
                }
            }
            .build()
    }

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                val shouldPause = context?.let { com.mystify.android.core.SettingsStore.shouldPauseOnDisconnect(it) } ?: true
                if (shouldPause) {
                    serviceScope.launch { RustBridge.sendCommand(PlayerCommandDto.Pause) }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AudioManager::class.java)
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "mystify:playback").apply {
            setReferenceCounted(false)
        }

        rustPlayer = RustSessionPlayer(serviceScope)
        mediaSession = MediaSession.Builder(this, rustPlayer).build()

        serviceScope.launch {
            RustBridge.playerState.collectLatest { state ->
                rustPlayer.updateFromRust(state)
                syncSystemPlaybackState(state.playing)
            }
        }
    }

    private fun syncSystemPlaybackState(playing: Boolean) {
        if (playing) {
            if (!hasAudioFocus) {
                hasAudioFocus = audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
            registerNoisyIfNeeded()
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(4 * 60 * 60 * 1000L)
            }
        } else {
            unregisterNoisyIfNeeded()
            if (hasAudioFocus) {
                runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
                hasAudioFocus = false
            }
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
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

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        unregisterNoisyIfNeeded()
        if (hasAudioFocus) {
            runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
            hasAudioFocus = false
        }
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
        mediaSession?.release()
        mediaSession = null
        serviceScope.cancel()
        super.onDestroy()
    }
}

@UnstableApi
private class RustSessionPlayer(
    private val scope: CoroutineScope,
) : SimpleBasePlayer(android.os.Looper.getMainLooper()) {
    private var lastState: PlayerStateDto = PlayerStateDto()

    fun updateFromRust(state: PlayerStateDto) {
        lastState = state
        invalidateState()
    }

    override fun getState(): State {
        val track = lastState.nowPlaying
        val commands = Player.Commands.Builder()
            .addAll(
                Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SET_SHUFFLE_MODE,
                Player.COMMAND_SET_REPEAT_MODE,
                Player.COMMAND_STOP,
                Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                Player.COMMAND_GET_METADATA,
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
            val itemData = MediaItemData.Builder(track.uri.ifBlank { "mystify:current" })
                .setMediaItem(
                    MediaItem.Builder()
                        .setMediaId(track.uri.ifBlank { "mystify:current" })
                        .setMediaMetadata(metadata)
                        .build(),
                )
                .setMediaMetadata(metadata)
                .setDurationUs(
                    if (lastState.durationMs > 0) lastState.durationMs * 1000L else C.TIME_UNSET,
                )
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
