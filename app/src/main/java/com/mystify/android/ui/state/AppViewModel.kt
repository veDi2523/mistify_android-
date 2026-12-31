package com.mystify.android.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mystify.android.core.AlbumPageDto
import com.mystify.android.core.ArtistPageDto
import com.mystify.android.core.BridgeResult
import com.mystify.android.core.DeviceCodeDto
import com.mystify.android.core.DevicePollDto
import com.mystify.android.core.HomeDataDto
import com.mystify.android.core.LibraryDto
import com.mystify.android.core.OkDto
import com.mystify.android.core.PlayerCommandDto
import com.mystify.android.core.PlayerStateDto
import com.mystify.android.core.PlaylistPageDto
import com.mystify.android.core.RustBridge
import com.mystify.android.core.SearchDataDto
import com.mystify.android.core.SessionInfoDto
import com.mystify.android.core.TrackDto
import com.mystify.android.ui.theme.MystifyPalette
import com.mystify.android.ui.theme.MystifyPalettes
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

import com.mystify.android.core.CastSpeakerDto
import com.mystify.android.core.EqConfigDto
import com.mystify.android.core.LyricsDto
import com.mystify.android.core.UpcomingItemDto
import com.mystify.android.ui.theme.MystifyAllThemes

interface MystifyDataSource {
    val playerState: StateFlow<PlayerStateDto>
    suspend fun getSessionInfo(): BridgeResult<SessionInfoDto>
    suspend fun startDeviceLogin(): BridgeResult<DeviceCodeDto>
    suspend fun pollDeviceLogin(deviceCode: String): BridgeResult<DevicePollDto>
    suspend fun logout(): BridgeResult<OkDto>
    suspend fun loadHome(): BridgeResult<HomeDataDto>
    suspend fun search(query: String): BridgeResult<SearchDataDto>
    suspend fun loadLibrary(): BridgeResult<LibraryDto>
    suspend fun loadLikedSongs(): BridgeResult<PlaylistPageDto>
    suspend fun loadPlaylist(uri: String): BridgeResult<PlaylistPageDto>
    suspend fun loadAlbum(uri: String): BridgeResult<AlbumPageDto>
    suspend fun loadArtist(uri: String): BridgeResult<ArtistPageDto>
    suspend fun likeTracks(uris: List<String>, like: Boolean): BridgeResult<OkDto>
    suspend fun sendCommand(command: PlayerCommandDto): BridgeResult<OkDto>
    suspend fun loadLyrics(track: TrackDto): BridgeResult<LyricsDto> = BridgeResult.Failure("Not available")
    suspend fun areInLibrary(uris: List<String>): BridgeResult<Map<String, Boolean>> = BridgeResult.Success(emptyMap())
    suspend fun addToPlaylist(playlistUri: String, trackUri: String): BridgeResult<OkDto> = BridgeResult.Success(OkDto(true))
    suspend fun createPlaylist(name: String, trackUri: String): BridgeResult<String> = BridgeResult.Failure("Not available")
    suspend fun setEq(config: EqConfigDto): BridgeResult<OkDto> = BridgeResult.Success(OkDto(true))
    suspend fun applyAudioSettings(settings: com.mystify.android.core.AudioSettingsDto): BridgeResult<OkDto> =
        BridgeResult.Success(OkDto(true))
    suspend fun getUpcomingQueue(): BridgeResult<List<UpcomingItemDto>> = BridgeResult.Success(emptyList())
    suspend fun resolveJamLink(link: String): BridgeResult<String> = BridgeResult.Failure("Not available")
    suspend fun registerLocalFolders(folders: List<String>): BridgeResult<OkDto> = BridgeResult.Success(OkDto(true))
    suspend fun scanCastSpeakers(): BridgeResult<List<CastSpeakerDto>> = BridgeResult.Success(emptyList())
    fun positionMs(): Long
    fun readSpectrum(out: FloatArray): Int = 0
}

object RustBridgeDataSource : MystifyDataSource {
    override val playerState: StateFlow<PlayerStateDto> get() = RustBridge.playerState
    override suspend fun getSessionInfo() = RustBridge.getSessionInfo()
    override suspend fun startDeviceLogin() = RustBridge.startDeviceLogin()
    override suspend fun pollDeviceLogin(deviceCode: String) = RustBridge.pollDeviceLogin(deviceCode)
    override suspend fun logout() = RustBridge.logout()
    override suspend fun loadHome() = RustBridge.loadHome()
    override suspend fun search(query: String) = RustBridge.search(query)
    override suspend fun loadLibrary() = RustBridge.loadLibrary()
    override suspend fun loadLikedSongs() = RustBridge.loadLikedSongs()
    override suspend fun loadPlaylist(uri: String) = RustBridge.loadPlaylist(uri)
    override suspend fun loadAlbum(uri: String) = RustBridge.loadAlbum(uri)
    override suspend fun loadArtist(uri: String) = RustBridge.loadArtist(uri)
    override suspend fun likeTracks(uris: List<String>, like: Boolean) = RustBridge.likeTracks(uris, like)
    override suspend fun sendCommand(command: PlayerCommandDto) = RustBridge.sendCommand(command)
    override suspend fun loadLyrics(track: TrackDto) = RustBridge.loadLyrics(track)
    override suspend fun areInLibrary(uris: List<String>) = RustBridge.areInLibrary(uris)
    override suspend fun addToPlaylist(playlistUri: String, trackUri: String) = RustBridge.addToPlaylist(playlistUri, trackUri)
    override suspend fun createPlaylist(name: String, trackUri: String) = RustBridge.createPlaylist(name, trackUri)
    override suspend fun setEq(config: EqConfigDto) = RustBridge.setEq(config)
    override suspend fun applyAudioSettings(settings: com.mystify.android.core.AudioSettingsDto) =
        RustBridge.applyAudioSettings(settings)
    override suspend fun getUpcomingQueue() = RustBridge.getUpcomingQueue()
    override suspend fun resolveJamLink(link: String) = RustBridge.resolveJamLink(link)
    override suspend fun registerLocalFolders(folders: List<String>) = RustBridge.registerLocalFolders(folders)
    override suspend fun scanCastSpeakers() = RustBridge.scanCastSpeakers()
    override fun positionMs(): Long = RustBridge.positionMs()
    override fun readSpectrum(out: FloatArray): Int = RustBridge.readSpectrum(out)
}

sealed interface AuthState {
    data object Checking : AuthState
    data object SignedOut : AuthState
    data class AwaitingCode(val code: DeviceCodeDto, val statusText: String = "Waiting for approval…") : AuthState
    data class SignedIn(val username: String?) : AuthState
    data class Error(val message: String) : AuthState
}

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Ready<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface DetailPayload {
    data class Playlist(val page: PlaylistPageDto) : DetailPayload
    data class Album(val page: AlbumPageDto) : DetailPayload
    data class Artist(val page: ArtistPageDto) : DetailPayload
}

class AppViewModel(
    private val data: MystifyDataSource = RustBridgeDataSource,
) : ViewModel() {

    val playerState: StateFlow<PlayerStateDto> = data.playerState

    private val _authState = MutableStateFlow<AuthState>(AuthState.Checking)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _homeState = MutableStateFlow<UiState<HomeDataDto>>(UiState.Idle)
    val homeState: StateFlow<UiState<HomeDataDto>> = _homeState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchState = MutableStateFlow<UiState<SearchDataDto>>(UiState.Idle)
    val searchState: StateFlow<UiState<SearchDataDto>> = _searchState.asStateFlow()

    private val _libraryState = MutableStateFlow<UiState<LibraryDto>>(UiState.Idle)
    val libraryState: StateFlow<UiState<LibraryDto>> = _libraryState.asStateFlow()

    private val _libraryGridMode = MutableStateFlow(true)
    val libraryGridMode: StateFlow<Boolean> = _libraryGridMode.asStateFlow()

    private val _detailState = MutableStateFlow<UiState<DetailPayload>>(UiState.Idle)
    val detailState: StateFlow<UiState<DetailPayload>> = _detailState.asStateFlow()

    private val _likedUris = MutableStateFlow<Set<String>>(emptySet())
    val likedUris: StateFlow<Set<String>> = _likedUris.asStateFlow()

    private val _savedLibraryUris = MutableStateFlow<Set<String>>(emptySet())
    val savedLibraryUris: StateFlow<Set<String>> = _savedLibraryUris.asStateFlow()

    private val _palette = MutableStateFlow(MystifyPalettes.Aurora)
    val palette: StateFlow<MystifyPalette> = _palette.asStateFlow()

    private val _commandError = MutableStateFlow<String?>(null)
    val commandError: StateFlow<String?> = _commandError.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _lyricsState = MutableStateFlow<UiState<LyricsDto>>(UiState.Idle)
    val lyricsState: StateFlow<UiState<LyricsDto>> = _lyricsState.asStateFlow()

    private val _lyricsOffsets = MutableStateFlow<Map<String, Long>>(emptyMap())
    val lyricsOffsets: StateFlow<Map<String, Long>> = _lyricsOffsets.asStateFlow()

    private val _eqConfig = MutableStateFlow(EqConfigDto())
    val eqConfig: StateFlow<EqConfigDto> = _eqConfig.asStateFlow()

    private val _eqPresetIndex = MutableStateFlow(0)
    val eqPresetIndex: StateFlow<Int> = _eqPresetIndex.asStateFlow()

    private val _eqProMode = MutableStateFlow(false)
    val eqProMode: StateFlow<Boolean> = _eqProMode.asStateFlow()

    private val _queueItems = MutableStateFlow<List<UpcomingItemDto>>(emptyList())
    val queueItems: StateFlow<List<UpcomingItemDto>> = _queueItems.asStateFlow()

    private val _shuffleMode = MutableStateFlow("random")
    val shuffleMode: StateFlow<String> = _shuffleMode.asStateFlow()

    private val _smartCrossfade = MutableStateFlow(true)
    val smartCrossfade: StateFlow<Boolean> = _smartCrossfade.asStateFlow()

    private val _settings = MutableStateFlow(com.mystify.android.core.MystifySettings())
    val settings: StateFlow<com.mystify.android.core.MystifySettings> = _settings.asStateFlow()

    private val _devicesStatus = MutableStateFlow("")
    val devicesStatus: StateFlow<String> = _devicesStatus.asStateFlow()

    private var loginStartJob: Job? = null
    private var loginPollJob: Job? = null
    private var searchJob: Job? = null
    private var detailJob: Job? = null
    private var lyricsJob: Job? = null

    fun onEngineInitFailed(message: String) {
        _authState.value = AuthState.Error(message)
    }

    fun clearCommandError() {
        _commandError.value = null
    }

    fun bootstrap() {
        val current = _authState.value
        if (current is AuthState.SignedIn || current is AuthState.AwaitingCode) return
        viewModelScope.launch {
            _authState.value = AuthState.Checking
            when (val res = data.getSessionInfo()) {
                is BridgeResult.Success -> {
                    if (res.data.authenticated) {
                        _authState.value = AuthState.SignedIn(res.data.username)
                        pushAudioSettings()
                        loadHome()
                        loadLibrary()
                    } else {
                        _authState.value = AuthState.SignedOut
                    }
                }
                is BridgeResult.Failure -> {
                    _authState.value = AuthState.Error(res.message)
                }
            }
        }
    }

    fun startDeviceLogin(onOpenUrl: (String) -> Unit) {
        if (loginStartJob?.isActive == true || _authState.value is AuthState.AwaitingCode) return
        loginPollJob?.cancel()
        loginStartJob = viewModelScope.launch {
            when (val res = data.startDeviceLogin()) {
                is BridgeResult.Success -> {
                    val code = res.data
                    _authState.value = AuthState.AwaitingCode(code)
                    if (code.verificationUriComplete.isNotBlank()) {
                        onOpenUrl(code.verificationUriComplete)
                    }
                    beginPolling(code)
                }
                is BridgeResult.Failure -> {
                    _authState.value = AuthState.Error(res.message)
                }
            }
        }
    }

    private fun beginPolling(code: DeviceCodeDto) {
        loginPollJob?.cancel()
        loginPollJob = viewModelScope.launch {
            var intervalMs = (code.interval.coerceAtLeast(2L)) * 1000L
            while (isActive) {
                delay(intervalMs)
                when (val poll = data.pollDeviceLogin(code.deviceCode)) {
                    is BridgeResult.Success -> when (poll.data.status) {
                        "authorized" -> {
                            _authState.value = AuthState.SignedIn(poll.data.username)
                            pushAudioSettings()
                            loadHome()
                            loadLibrary()
                            return@launch
                        }
                        "slow_down" -> {
                            intervalMs += 5000L
                        }
                        "expired" -> {
                            _authState.value = AuthState.Error("Login code expired. Please try again.")
                            return@launch
                        }
                        "denied" -> {
                            _authState.value = AuthState.Error("Sign-in was canceled.")
                            return@launch
                        }
                    }
                    is BridgeResult.Failure -> {
                        _authState.value = AuthState.AwaitingCode(code, "Retrying connection…")
                    }
                }
            }
        }
    }

    fun cancelLogin() {
        loginStartJob?.cancel()
        loginPollJob?.cancel()
        _authState.value = AuthState.SignedOut
    }

    fun logout() {
        loginStartJob?.cancel()
        loginPollJob?.cancel()
        searchJob?.cancel()
        detailJob?.cancel()
        lyricsJob?.cancel()
        viewModelScope.launch {
            data.logout()
            _searchQuery.value = ""
            _likedUris.value = emptySet()
            _commandError.value = null
            _queueItems.value = emptyList()
            _lyricsState.value = UiState.Idle
            _homeState.value = UiState.Idle
            _libraryState.value = UiState.Idle
            _searchState.value = UiState.Idle
            _detailState.value = UiState.Idle
            _authState.value = AuthState.SignedOut
        }
    }

    fun loadHome() {
        viewModelScope.launch {
            _homeState.value = UiState.Loading
            _homeState.value = when (val res = data.loadHome()) {
                is BridgeResult.Success -> UiState.Ready(res.data)
                is BridgeResult.Failure -> UiState.Error(res.message)
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _searchState.value = UiState.Idle
            return
        }
        searchJob = viewModelScope.launch {
            delay(300L)
            _searchState.value = UiState.Loading
            _searchState.value = when (val res = data.search(trimmed)) {
                is BridgeResult.Success -> UiState.Ready(res.data)
                is BridgeResult.Failure -> UiState.Error(res.message)
            }
        }
    }

    fun loadLibrary() {
        viewModelScope.launch {
            _libraryState.value = UiState.Loading
            _libraryState.value = when (val res = data.loadLibrary()) {
                is BridgeResult.Success -> UiState.Ready(res.data)
                is BridgeResult.Failure -> UiState.Error(res.message)
            }
        }
    }

    fun toggleLibraryGridMode() {
        _libraryGridMode.value = !_libraryGridMode.value
    }

    fun openDetail(uri: String) {
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            _detailState.value = UiState.Loading
            _detailState.value = when {
                uri == "liked" || uri.contains(":collection") -> {
                    when (val res = data.loadLikedSongs()) {
                        is BridgeResult.Success -> {
                            _likedUris.update { it + res.data.tracks.map(TrackDto::uri) }
                            UiState.Ready(DetailPayload.Playlist(res.data))
                        }
                        is BridgeResult.Failure -> UiState.Error(res.message)
                    }
                }
                uri.startsWith("spotify:album:") -> {
                    when (val res = data.loadAlbum(uri)) {
                        is BridgeResult.Success -> {
                            checkEntityInLibrary(uri)
                            UiState.Ready(DetailPayload.Album(res.data))
                        }
                        is BridgeResult.Failure -> UiState.Error(res.message)
                    }
                }
                uri.startsWith("spotify:artist:") -> {
                    when (val res = data.loadArtist(uri)) {
                        is BridgeResult.Success -> {
                            checkEntityInLibrary(uri)
                            UiState.Ready(DetailPayload.Artist(res.data))
                        }
                        is BridgeResult.Failure -> UiState.Error(res.message)
                    }
                }
                else -> {
                    when (val res = data.loadPlaylist(uri)) {
                        is BridgeResult.Success -> {
                            checkEntityInLibrary(uri)
                            UiState.Ready(DetailPayload.Playlist(res.data))
                        }
                        is BridgeResult.Failure -> UiState.Error(res.message)
                    }
                }
            }
        }
    }

    private fun checkEntityInLibrary(uri: String) {
        if (uri.isBlank() || uri == "liked" || uri.contains(":collection")) return
        viewModelScope.launch {
            val res = data.areInLibrary(listOf(uri))
            if (res is BridgeResult.Success) {
                val saved = res.data[uri] == true
                _savedLibraryUris.update { if (saved) it + uri else it - uri }
            }
        }
    }

    fun toggleSaveEntity(uri: String) {
        if (uri.isBlank()) return
        val wasSaved = uri in _savedLibraryUris.value
        val targetSaved = !wasSaved
        _savedLibraryUris.update { if (targetSaved) it + uri else it - uri }
        val isArtist = uri.startsWith("spotify:artist:")
        viewModelScope.launch {
            val res = data.likeTracks(listOf(uri), targetSaved)
            if (res is BridgeResult.Failure) {
                _savedLibraryUris.update { if (wasSaved) it + uri else it - uri }
                _commandError.value = res.message
            } else {
                _statusBanner.value = when {
                    isArtist && targetSaved -> "Following artist"
                    isArtist -> "Unfollowed artist"
                    targetSaved -> "Saved to library"
                    else -> "Removed from library"
                }
                loadLibrary()
            }
        }
    }

    fun addTrackToPlaylist(playlistUri: String, playlistName: String, trackUri: String) {
        viewModelScope.launch {
            val res = data.addToPlaylist(playlistUri, trackUri)
            if (res is BridgeResult.Success) {
                _statusBanner.value = "Added to $playlistName"
            } else if (res is BridgeResult.Failure) {
                _commandError.value = res.message
            }
        }
    }

    fun createPlaylistAndAdd(name: String, trackUri: String) {
        viewModelScope.launch {
            when (val res = data.createPlaylist(name, trackUri)) {
                is BridgeResult.Success -> {
                    _statusBanner.value = "Created \"$name\" & added song"
                    loadLibrary()
                }
                is BridgeResult.Failure -> {
                    _commandError.value = res.message
                }
            }
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun toggleLike(uri: String) {
        if (uri.isBlank()) return
        val wasLiked = uri in _likedUris.value
        val targetLiked = !wasLiked
        _likedUris.update { if (targetLiked) it + uri else it - uri }
        viewModelScope.launch {
            val res = data.likeTracks(listOf(uri), targetLiked)
            if (res is BridgeResult.Failure) {
                _likedUris.update { if (wasLiked) it + uri else it - uri }
            }
        }
    }

    fun loadLyricsForCurrent() {
        val track = playerState.value.nowPlaying ?: return
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _lyricsState.value = UiState.Loading
            _lyricsState.value = when (val res = data.loadLyrics(track)) {
                is BridgeResult.Success -> UiState.Ready(res.data)
                is BridgeResult.Failure -> UiState.Error(res.message)
            }
        }
    }

    fun adjustLyricOffset(trackUri: String, deltaMs: Long) {
        _lyricsOffsets.update { map ->
            val next = ((map[trackUri] ?: 0L) + deltaMs).coerceIn(-10_000L, 10_000L)
            map + (trackUri to next)
        }
    }

    fun toggleEqProMode() {
        _eqProMode.value = !_eqProMode.value
    }

    fun updateEq(config: EqConfigDto, presetIdx: Int) {
        _eqConfig.value = config
        _eqPresetIndex.value = presetIdx
        viewModelScope.launch {
            val res = data.setEq(config)
            if (res is BridgeResult.Failure) {
                _commandError.value = res.message
            }
        }
    }

    fun refreshQueue() {
        viewModelScope.launch {
            val res = data.getUpcomingQueue()
            if (res is BridgeResult.Success) {
                _queueItems.value = res.data
            }
        }
    }

    fun setShuffleMode(mode: String) {
        _shuffleMode.value = mode
        _settings.update { it.copy(audio = it.audio.copy(shuffleMode = mode).clamped()) }
        dispatchCommand(PlayerCommandDto.SetShuffleMode(mode))
    }

    fun setSmartCrossfade(enabled: Boolean) {
        _smartCrossfade.value = enabled
        _settings.update { it.copy(audio = it.audio.copy(smartCrossfade = enabled)) }
        dispatchCommand(PlayerCommandDto.SetSmartCrossfade(enabled))
    }

    fun initSettings(initial: com.mystify.android.core.MystifySettings) {
        val clean = initial.clamped()
        _settings.value = clean
        _shuffleMode.value = clean.audio.shuffleMode
        _smartCrossfade.value = clean.audio.smartCrossfade
    }

    fun updateAudio(transform: (com.mystify.android.core.AudioSettings) -> com.mystify.android.core.AudioSettings) {
        val prevQuality = _settings.value.audio.streamingQualityIndex
        val next = transform(_settings.value.audio).clamped()
        _settings.update { it.copy(audio = next) }
        _shuffleMode.value = next.shuffleMode
        _smartCrossfade.value = next.smartCrossfade
        pushAudioSettings()
        if (next.streamingQualityIndex != prevQuality && playerState.value.nowPlaying != null) {
            _statusBanner.value = "Quality set to ${com.mystify.android.core.AudioSettings.QUALITY_LABELS[next.streamingQualityIndex]} (applies next song)"
        }
    }

    fun reloadCurrentTrack() {
        val track = playerState.value.nowPlaying ?: return
        val resumeMs = data.positionMs().coerceAtLeast(0L)
        viewModelScope.launch {
            data.applyAudioSettings(_settings.value.audio.toBridgeDto())
            data.sendCommand(PlayerCommandDto.PlayTrack(track))
            if (resumeMs > 2_000L) {
                kotlinx.coroutines.delay(900L)
                data.sendCommand(PlayerCommandDto.SeekMs(resumeMs))
            }
            _statusBanner.value = "Reloading stream…"
        }
    }

    fun updateAppearance(transform: (com.mystify.android.core.AppearanceSettings) -> com.mystify.android.core.AppearanceSettings) {
        val next = transform(_settings.value.appearance).clamped()
        _settings.update { it.copy(appearance = next) }
    }

    fun updatePerformance(transform: (com.mystify.android.core.PerformanceSettings) -> com.mystify.android.core.PerformanceSettings) {
        val next = transform(_settings.value.performance).clamped()
        _settings.update { it.copy(performance = next) }
    }

    fun resetGlass() {
        val (blur, opacity, tint) = com.mystify.android.core.AppearanceSettings.defaultGlass()
        updateAppearance { it.copy(glassBlur = blur, glassOpacity = opacity, glassTint = tint) }
    }

    private fun pushAudioSettings() {
        val dto = _settings.value.audio.toBridgeDto()
        viewModelScope.launch {
            data.applyAudioSettings(dto)
        }
    }

    fun playUpcoming(index: Int) {
        dispatchCommand(PlayerCommandDto.PlayUpcoming(index))
        refreshQueueDelayed()
    }

    fun moveUpcoming(from: Int, to: Int) {
        dispatchCommand(PlayerCommandDto.MoveUpcoming(from, to))
        refreshQueueDelayed()
    }

    fun clearUpcoming() {
        dispatchCommand(PlayerCommandDto.ClearUpcoming)
        refreshQueueDelayed()
    }

    private fun refreshQueueDelayed() {
        viewModelScope.launch {
            delay(180L)
            refreshQueue()
        }
    }

    fun resolveJamLink(link: String) {
        _devicesStatus.value = "Joining Jam…"
        viewModelScope.launch {
            _devicesStatus.value = when (val res = data.resolveJamLink(link)) {
                is BridgeResult.Success -> "Jam token ready: ${res.data.take(12)}…"
                is BridgeResult.Failure -> "Jam failed: ${res.message}"
            }
        }
    }

    fun scanCastSpeakers() {
        _devicesStatus.value = "Scanning local network…"
        viewModelScope.launch {
            _devicesStatus.value = when (val res = data.scanCastSpeakers()) {
                is BridgeResult.Success -> {
                    if (res.data.isEmpty()) "No Cast/Sonos speakers found on this network"
                    else "Found ${res.data.size}: ${res.data.joinToString { it.name }}"
                }
                is BridgeResult.Failure -> "Scan failed: ${res.message}"
            }
        }
    }

    fun registerLocalFolders(folders: List<String>) {
        if (folders.isEmpty()) return
        viewModelScope.launch {
            data.registerLocalFolders(folders)
        }
    }

    private fun dispatchCommand(cmd: PlayerCommandDto) {
        viewModelScope.launch {
            val res = data.sendCommand(cmd)
            if (res is BridgeResult.Failure) {
                _commandError.value = res.message
            }
        }
    }

    fun playContext(label: String, uri: String, tracks: List<TrackDto>, start: Int) {
        if (tracks.isEmpty()) return
        dispatchCommand(PlayerCommandDto.PlayContext(label, uri, tracks, start))
    }

    fun playTrack(track: TrackDto) {
        dispatchCommand(PlayerCommandDto.PlayTrack(track))
    }

    fun togglePause() {
        dispatchCommand(PlayerCommandDto.TogglePause)
    }

    fun retryCurrentTrack() {
        val state = playerState.value
        if (state.nowPlaying != null && !state.playing) {
            // TogglePause while idle keeps playlist context and resumes from pending_seek.
            dispatchCommand(PlayerCommandDto.TogglePause)
        }
    }

    fun next() {
        dispatchCommand(PlayerCommandDto.Next)
    }

    fun previous() {
        dispatchCommand(PlayerCommandDto.Previous)
    }

    fun seekMs(ms: Long) {
        dispatchCommand(PlayerCommandDto.SeekMs(ms.coerceAtLeast(0L)))
    }

    fun toggleShuffle() {
        dispatchCommand(PlayerCommandDto.ToggleShuffle)
    }

    fun cycleRepeat() {
        dispatchCommand(PlayerCommandDto.CycleRepeat)
    }

    fun selectTheme(themeId: String) {
        _palette.value = MystifyAllThemes.byId(themeId)
    }

    fun togglePalettePreset() {
        _palette.value = if (_palette.value.id == MystifyPalettes.Aurora.id) {
            MystifyPalettes.Dusk
        } else {
            MystifyPalettes.Aurora
        }
    }

    fun positionMs(): Long = data.positionMs()

    fun readSpectrum(out: FloatArray): Int = data.readSpectrum(out)
}
