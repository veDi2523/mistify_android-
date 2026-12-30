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
    fun positionMs(): Long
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
    override fun positionMs(): Long = RustBridge.positionMs()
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

    private val _palette = MutableStateFlow(MystifyPalettes.Aurora)
    val palette: StateFlow<MystifyPalette> = _palette.asStateFlow()

    private val _commandError = MutableStateFlow<String?>(null)
    val commandError: StateFlow<String?> = _commandError.asStateFlow()

    private var loginStartJob: Job? = null
    private var loginPollJob: Job? = null
    private var searchJob: Job? = null
    private var detailJob: Job? = null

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
        viewModelScope.launch {
            data.logout()
            _searchQuery.value = ""
            _likedUris.value = emptySet()
            _commandError.value = null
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
                        is BridgeResult.Success -> UiState.Ready(DetailPayload.Album(res.data))
                        is BridgeResult.Failure -> UiState.Error(res.message)
                    }
                }
                uri.startsWith("spotify:artist:") -> {
                    when (val res = data.loadArtist(uri)) {
                        is BridgeResult.Success -> UiState.Ready(DetailPayload.Artist(res.data))
                        is BridgeResult.Failure -> UiState.Error(res.message)
                    }
                }
                else -> {
                    when (val res = data.loadPlaylist(uri)) {
                        is BridgeResult.Success -> UiState.Ready(DetailPayload.Playlist(res.data))
                        is BridgeResult.Failure -> UiState.Error(res.message)
                    }
                }
            }
        }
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

    fun togglePalettePreset() {
        _palette.value = if (_palette.value.id == MystifyPalettes.Aurora.id) {
            MystifyPalettes.Dusk
        } else {
            MystifyPalettes.Aurora
        }
    }

    fun positionMs(): Long = data.positionMs()
}
