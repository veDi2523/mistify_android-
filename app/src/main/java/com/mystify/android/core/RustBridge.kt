package com.mystify.android.core

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString

/**
 * Coroutine-safe Kotlin facade over the native `mystify-android` JNI library.
 * Every blocking native call runs on [Dispatchers.IO].
 */
object RustBridge {
    interface StateCallback {
        fun onStateChanged()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _playerState = MutableStateFlow(PlayerStateDto())
    val playerState: StateFlow<PlayerStateDto> = _playerState.asStateFlow()

    @Volatile
    private var loaded: Boolean = false

    @Volatile
    private var initialized: Boolean = false

    fun loadLibraryIfNeeded(): Boolean {
        if (loaded) return true
        return try {
            System.loadLibrary("mystify_android")
            loaded = true
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    suspend fun init(context: Context): BridgeResult<OkDto> = withContext(Dispatchers.IO) {
        if (!loadLibraryIfNeeded()) {
            return@withContext BridgeResult.Failure("Native library libmystify_android.so failed to load")
        }
        val dataDir = context.filesDir.resolve("mystify").apply { mkdirs() }.absolutePath
        val cacheDir = context.cacheDir.resolve("audio").apply { mkdirs() }.absolutePath
        val result = decodeBridgeResult<OkDto>(nativeInit(context.applicationContext, dataDir, cacheDir))
        if (result is BridgeResult.Success) {
            initialized = true
            nativeSetStateListener(object : StateCallback {
                override fun onStateChanged() {
                    scope.launch { refreshPlayerState() }
                }
            })
            refreshPlayerState()
        }
        result
    }

    suspend fun getSessionInfo(): BridgeResult<SessionInfoDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeGetSessionInfo())
    }

    suspend fun startDeviceLogin(): BridgeResult<DeviceCodeDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeStartDeviceLogin())
    }

    suspend fun pollDeviceLogin(deviceCode: String): BridgeResult<DevicePollDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult<DevicePollDto>(nativePollDeviceLogin(deviceCode)).also {
            if (it is BridgeResult.Success && it.data.status == "authorized") {
                refreshPlayerState()
            }
        }
    }

    suspend fun logout(): BridgeResult<OkDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult<OkDto>(nativeLogout()).also {
            _playerState.value = PlayerStateDto()
        }
    }

    suspend fun loadHome(): BridgeResult<HomeDataDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeLoadHome())
    }

    suspend fun search(query: String): BridgeResult<SearchDataDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeSearch(query))
    }

    suspend fun loadLibrary(): BridgeResult<LibraryDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeLoadLibrary())
    }

    suspend fun loadLikedSongs(): BridgeResult<PlaylistPageDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeLoadLikedSongs())
    }

    suspend fun loadPlaylist(uri: String): BridgeResult<PlaylistPageDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeLoadPlaylist(uri))
    }

    suspend fun loadAlbum(uri: String): BridgeResult<AlbumPageDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeLoadAlbum(uri))
    }

    suspend fun loadArtist(uri: String): BridgeResult<ArtistPageDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeLoadArtist(uri))
    }

    suspend fun likeTracks(uris: List<String>, like: Boolean): BridgeResult<OkDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeLikeTracks(bridgeJson.encodeToString(uris), like))
    }

    suspend fun sendCommand(command: PlayerCommandDto): BridgeResult<OkDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeSendPlayerCommand(commandJson.encodeToString(command)))
    }

    suspend fun refreshPlayerState() = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext
        val res = decodeBridgeResult<PlayerStateDto>(nativeGetPlayerState())
        if (res is BridgeResult.Success) {
            _playerState.value = res.data
        }
    }

    suspend fun loadLyrics(track: TrackDto): BridgeResult<LyricsDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeLoadLyrics(commandJson.encodeToString(track)))
    }

    suspend fun areInLibrary(uris: List<String>): BridgeResult<Map<String, Boolean>> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeAreInLibrary(bridgeJson.encodeToString(uris)))
    }

    suspend fun addToPlaylist(playlistUri: String, trackUri: String): BridgeResult<OkDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeAddToPlaylist(playlistUri, trackUri))
    }

    suspend fun createPlaylist(name: String, trackUri: String): BridgeResult<String> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        when (val res = decodeBridgeResult<kotlinx.serialization.json.JsonObject>(nativeCreatePlaylist(name, trackUri))) {
            is BridgeResult.Success -> {
                val uri = res.data["uri"]?.toString()?.trim('"').orEmpty()
                if (uri.isNotBlank()) BridgeResult.Success(uri) else BridgeResult.Failure("Failed to create playlist")
            }
            is BridgeResult.Failure -> res
        }
    }

    suspend fun setEq(config: EqConfigDto): BridgeResult<OkDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeSetEq(commandJson.encodeToString(config)))
    }

    suspend fun applyAudioSettings(settings: AudioSettingsDto): BridgeResult<OkDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeApplyAudioSettings(commandJson.encodeToString(settings)))
    }

    suspend fun getUpcomingQueue(): BridgeResult<List<UpcomingItemDto>> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeGetUpcomingQueue())
    }

    suspend fun resolveJamLink(link: String): BridgeResult<String> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        when (val res = decodeBridgeResult<kotlinx.serialization.json.JsonObject>(nativeResolveJamLink(link))) {
            is BridgeResult.Success -> {
                val tok = res.data["token"]?.toString()?.trim('"').orEmpty()
                if (tok.isNotBlank()) BridgeResult.Success(tok) else BridgeResult.Failure("Invalid Jam link")
            }
            is BridgeResult.Failure -> res
        }
    }

    suspend fun registerLocalFolders(folders: List<String>): BridgeResult<OkDto> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        when (val res = decodeBridgeResult<kotlinx.serialization.json.JsonObject>(
            nativeRegisterLocalFolders(bridgeJson.encodeToString(folders)),
        )) {
            is BridgeResult.Success -> BridgeResult.Success(OkDto(ok = true))
            is BridgeResult.Failure -> res
        }
    }

    suspend fun scanCastSpeakers(): BridgeResult<List<CastSpeakerDto>> = withContext(Dispatchers.IO) {
        if (!initialized) return@withContext BridgeResult.Failure("Engine not initialized")
        decodeBridgeResult(nativeScanCastSpeakers())
    }

    fun positionMs(): Long {
        if (!initialized) return 0L
        return nativeGetPositionMs()
    }

    fun readSpectrum(out: FloatArray): Int {
        if (!initialized) return 0
        return nativeGetSpectrum(out)
    }

    @JvmStatic
    private external fun nativeInit(context: Context, dataDir: String, cacheDir: String): String

    @JvmStatic
    private external fun nativeSetStateListener(listener: StateCallback)

    @JvmStatic
    private external fun nativeHasSession(): Boolean

    @JvmStatic
    private external fun nativeGetSessionInfo(): String

    @JvmStatic
    private external fun nativeStartDeviceLogin(): String

    @JvmStatic
    private external fun nativePollDeviceLogin(deviceCode: String): String

    @JvmStatic
    private external fun nativeLogout(): String

    @JvmStatic
    private external fun nativeLoadHome(): String

    @JvmStatic
    private external fun nativeSearch(query: String): String

    @JvmStatic
    private external fun nativeLoadLibrary(): String

    @JvmStatic
    private external fun nativeLoadLikedSongs(): String

    @JvmStatic
    private external fun nativeLoadPlaylist(uri: String): String

    @JvmStatic
    private external fun nativeLoadAlbum(uri: String): String

    @JvmStatic
    private external fun nativeLoadArtist(uri: String): String

    @JvmStatic
    private external fun nativeLikeTracks(urisJson: String, like: Boolean): String

    @JvmStatic
    private external fun nativeSendPlayerCommand(commandJson: String): String

    @JvmStatic
    private external fun nativeGetPlayerState(): String

    @JvmStatic
    private external fun nativeLoadLyrics(trackJson: String): String

    @JvmStatic
    private external fun nativeAreInLibrary(urisJson: String): String

    @JvmStatic
    private external fun nativeAddToPlaylist(playlistUri: String, trackUri: String): String

    @JvmStatic
    private external fun nativeCreatePlaylist(name: String, trackUri: String): String

    @JvmStatic
    private external fun nativeSetEq(configJson: String): String

    @JvmStatic
    private external fun nativeApplyAudioSettings(settingsJson: String): String

    @JvmStatic
    private external fun nativeGetUpcomingQueue(): String

    @JvmStatic
    private external fun nativeResolveJamLink(link: String): String

    @JvmStatic
    private external fun nativeRegisterLocalFolders(foldersJson: String): String

    @JvmStatic
    private external fun nativeScanCastSpeakers(): String

    @JvmStatic
    private external fun nativeGetPositionMs(): Long

    @JvmStatic
    private external fun nativeGetSpectrum(out: FloatArray): Int
}
