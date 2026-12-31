package com.mystify.android.ui.state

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
import com.mystify.android.core.SearchDataDto
import com.mystify.android.core.SessionInfoDto
import com.mystify.android.core.TrackDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun coldStartWithoutSessionRoutesToSignedOut() = runTest {
        val fake = FakeDataSource(authenticated = false)
        val vm = AppViewModel(fake)
        vm.bootstrap()
        advanceUntilIdle()
        assertEquals(AuthState.SignedOut, vm.authState.value)
    }

    @Test
    fun homeNetworkErrorExposesRecoverableErrorState() = runTest {
        val fake = FakeDataSource(
            authenticated = true,
            homeResult = BridgeResult.Failure("offline"),
        )
        val vm = AppViewModel(fake)
        vm.bootstrap()
        advanceUntilIdle()
        assertTrue(vm.homeState.value is UiState.Error)
        assertEquals("offline", (vm.homeState.value as UiState.Error).message)
    }

    @Test
    fun rapidSearchQueriesDebounceToLatestQuery() = runTest {
        val fake = FakeDataSource(authenticated = true)
        val vm = AppViewModel(fake)
        vm.onSearchQueryChanged("d")
        advanceTimeBy(100)
        vm.onSearchQueryChanged("da")
        advanceTimeBy(100)
        vm.onSearchQueryChanged("daft punk")
        advanceTimeBy(350)
        advanceUntilIdle()
        assertEquals(listOf("daft punk"), fake.searchQueries)
    }

    @Test
    fun likeToggleOptimisticallyUpdatesAndRollsBackOnFailure() = runTest {
        val fake = FakeDataSource(
            authenticated = true,
            likeResult = BridgeResult.Failure("server rejected"),
        )
        val vm = AppViewModel(fake)
        vm.toggleLike("spotify:track:1")
        assertTrue("spotify:track:1" in vm.likedUris.value)
        advanceUntilIdle()
        assertFalse("spotify:track:1" in vm.likedUris.value)
    }

    @Test
    fun logoutClearsSearchQueryAndLikedUris() = runTest {
        val fake = FakeDataSource(authenticated = true)
        val vm = AppViewModel(fake)
        vm.onSearchQueryChanged("jazz")
        vm.toggleLike("spotify:track:42")
        advanceUntilIdle()
        vm.logout()
        advanceUntilIdle()
        assertEquals("", vm.searchQuery.value)
        assertTrue(vm.likedUris.value.isEmpty())
    }

    @Test
    fun bootstrapSkipsReloadWhenAlreadySignedIn() = runTest {
        val fake = FakeDataSource(authenticated = true)
        val vm = AppViewModel(fake)
        vm.bootstrap()
        advanceUntilIdle()
        vm.bootstrap()
        advanceUntilIdle()
        assertEquals(1, fake.homeLoads)
    }

    @Test
    fun engineInitFailureRoutesToErrorNotSignedOut() = runTest {
        val fake = FakeDataSource(authenticated = false)
        val vm = AppViewModel(fake)
        vm.onEngineInitFailed("native crash")
        assertTrue(vm.authState.value is AuthState.Error)
        assertEquals("native crash", (vm.authState.value as AuthState.Error).message)
    }

    @Test
    fun retryCurrentTrackOnlySendsTogglePauseWhenStoppedWithTrack() = runTest {
        val fake = FakeDataSource(authenticated = true)
        val vm = AppViewModel(fake)
        // Idle with no track -> no-op
        vm.retryCurrentTrack()
        testScheduler.advanceUntilIdle()
        assertTrue(fake.sentCommands.isEmpty())

        // Stopped with track & error -> TogglePause
        (fake.playerState as MutableStateFlow).value = PlayerStateDto(
            nowPlaying = TrackDto(uri = "spotify:track:abc", title = "Song"),
            playing = false,
            error = "Playback error: HTTP 429",
        )
        vm.retryCurrentTrack()
        testScheduler.advanceUntilIdle()
        assertEquals(listOf<PlayerCommandDto>(PlayerCommandDto.TogglePause), fake.sentCommands)

        // Already playing -> no-op
        (fake.playerState as MutableStateFlow).value = PlayerStateDto(
            nowPlaying = TrackDto(uri = "spotify:track:abc", title = "Song"),
            playing = true,
        )
        vm.retryCurrentTrack()
        testScheduler.advanceUntilIdle()
        assertEquals(1, fake.sentCommands.size)
    }

    private class FakeDataSource(
        private val authenticated: Boolean,
        private val homeResult: BridgeResult<HomeDataDto> = BridgeResult.Success(HomeDataDto(greeting = "Hi")),
        private val likeResult: BridgeResult<OkDto> = BridgeResult.Success(OkDto(ok = true)),
    ) : MystifyDataSource {
        override val playerState: StateFlow<PlayerStateDto> = MutableStateFlow(PlayerStateDto())
        val searchQueries = mutableListOf<String>()
        val sentCommands = mutableListOf<PlayerCommandDto>()
        var homeLoads = 0

        override suspend fun getSessionInfo() = BridgeResult.Success(SessionInfoDto(authenticated, if (authenticated) "tester" else null))
        override suspend fun startDeviceLogin() = BridgeResult.Success(DeviceCodeDto())
        override suspend fun pollDeviceLogin(deviceCode: String) = BridgeResult.Success(DevicePollDto("pending"))
        override suspend fun logout() = BridgeResult.Success(OkDto(ok = true))
        override suspend fun loadHome(): BridgeResult<HomeDataDto> {
            homeLoads += 1
            return homeResult
        }
        override suspend fun search(query: String): BridgeResult<SearchDataDto> {
            searchQueries += query
            return BridgeResult.Success(SearchDataDto(query = query))
        }
        override suspend fun loadLibrary() = BridgeResult.Success(LibraryDto())
        override suspend fun loadLikedSongs() = BridgeResult.Success(PlaylistPageDto())
        override suspend fun loadPlaylist(uri: String) = BridgeResult.Success(PlaylistPageDto(uri = uri))
        override suspend fun loadAlbum(uri: String) = BridgeResult.Success(AlbumPageDto(uri = uri))
        override suspend fun loadArtist(uri: String) = BridgeResult.Success(ArtistPageDto(uri = uri))
        override suspend fun likeTracks(uris: List<String>, like: Boolean) = likeResult
        override suspend fun sendCommand(command: PlayerCommandDto): BridgeResult<OkDto> {
            sentCommands += command
            return BridgeResult.Success(OkDto(ok = true))
        }
        override fun positionMs(): Long = 0L
    }
}
