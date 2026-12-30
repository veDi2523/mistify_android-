# Mystify for Android (Phase 1: Core App & Playback) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a runnable, verified Android APK (`arm64-v8a` + `x86_64`) that compiles Mystify's real Rust engine (`mystify-proto`, `mystify-core`, `mystify-audio`, `mystify-player`) via Android NDK and exposes it through a polished Liquid Glass Jetpack Compose UI with springy fluid animations, OAuth device login, Home/Search/Library/Detail navigation, and `MediaSession` background playback.

**Architecture:** Vendor Mystify's four portable Rust crates under `rust/crates/` with minimal Android shims (`user_data::set_data_dir`, `reqwest` on `rustls-tls-webpki-roots`), add a thin `mystify-android` `cdylib` JNI bridge returning JSON DTOs (plus primitive playhead polling), and wrap it in a Kotlin + Jetpack Compose app (`app/`) backed by a Media3 `MediaSessionService` foreground playback service. Visual craft centers on a shared `MystifyMotion` spring system, edge-to-edge animated `LiquidBackground`, frosted `GlassSurface` components (real blur on API 31+, translucent scrim on API 26–30), and bundled `SpotifyMix` fonts.

**Tech Stack:** Rust 1.100+, Android NDK (side-by-side latest LTS), `cargo-ndk`, `jni` crate, `ndk-context`, `tokio`, `serde_json`, `reqwest` (`rustls-tls-webpki-roots`), Kotlin, Jetpack Compose (BOM + Material 3), Navigation Compose, AndroidX Media3 (`media3-session`), Coil 3 (artwork), Palette KTX (dynamic accent), Browser Custom Tabs (OAuth), Gradle / AGP.

**Spec:** [`docs/superpowers/specs/2026-12-30-mystify-android-design.md`](../specs/2026-12-30-mystify-android-design.md)

*(Scope note: This plan delivers **Phase 1**. Phase 2 [multi-provider synced lyrics, 6/12-band EQ + FFT + 12-key pitch shifter, reorderable queue, offline downloads, all 12 themes + dynamic drivers, all 13 i18n catalogs + Arabic RTL] and Phase 3 [extracted `mystify-connect` for Connect/Cast/Jam, Sonos/DLNA, `MediaStore` local music, persistent listening journal/recap, debug export] get dedicated plans right after Phase 1 compiles and passes verification.)*

## Global Constraints

- `minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`.
- ABIs: `arm64-v8a` (`aarch64-linux-android`) primary, `x86_64` (`x86_64-linux-android`) for emulator/verification; `build-android.sh` also accepts `armeabi-v7a` (`armv7-linux-androideabi`).
- Switch workspace `reqwest` to `default-features = false, features = ["rustls-tls-webpki-roots", "json", "socks"]` (no OpenSSL dependency).
- Preserve MIT `LICENSE` and all third-party `NOTICE.md` files (`playplay/data/NOTICE.md`, `readings/data/NOTICE.md`, `cast/NOTICE.md`).
- Never block Android's main/UI thread on JNI network, auth, or disk calls (`Dispatchers.IO`).
- Background playback must use `foregroundServiceType="mediaPlayback"` and handle `ACTION_AUDIO_BECOMING_NOISY`.
- `Modifier.blur` / `RenderEffect` only on API 31+; API 26–30 must fall back to layered translucent scrims.
- Respect `Settings.Global.ANIMATOR_DURATION_SCALE` (reduced motion).
- Shared springs: `SnappySpring(0.72f, 500f)`, `FluidSpring(0.82f, 300f)`, `PlayfulSpring(0.58f, 380f)`.

## Review Focus

- **Unauthenticated / expired refresh token on cold start** — cold-starting with no `session.json` or a corrupted/expired token must route cleanly to `LoginScreen` without panicking or hanging the UI. (Tested in Tasks 2 & 3.)
- **Oversized or null/missing JSON fields from Spotify GraphQL/API** — Kotlin DTO decoding must ignore unknown keys and default missing optional strings/lists/image sets so unexpected API shapes don't crash the app. (Tested in Task 5.)
- **Empty or offline state on Home/Search/Library** — network failures must surface a recoverable inline error state with retry inside the Compose screen rather than blank screens or uncaught exceptions. (Tested in Tasks 5 & 7.)
- **Re-entrant or rapid JNI calls / uninitialized native state** — calling `RustBridge` before `nativeInit` or firing rapid `play`/`pause`/`seek` taps must return safe errors / serialize cleanly without Rust panics unwinding across JNI. (Tested in Task 3.)
- **Reduced motion & API < 31 rendering** — `MystifyMotion` with scale `0f` must snap cleanly without infinite animations, and `GlassSurface` on API < 31 must skip `RenderEffect` blur cleanly. (Tested in Task 6.)

---

## File Structure

- `rust/Cargo.toml`, `rust/Cargo.lock`, `rust/build-android.sh` — Android-compatible Rust workspace & NDK build script.
- `rust/crates/mystify-proto/` — Copied verbatim from Mystify.
- `rust/crates/mystify-core/` — Copied + `user_data::set_data_dir` shim + `rustls-tls` compatibility.
- `rust/crates/mystify-audio/` — Copied verbatim (`pulseaudio` already gated to `target_os = "linux"`).
- `rust/crates/mystify-player/` — Copied verbatim.
- `rust/crates/mystify-android/` — `cdylib` JNI bridge (`lib.rs`, `dto.rs`, `bridge.rs`, `panic_guard.rs`).
- `LICENSE`, `NOTICE/` (or preserved in-place `NOTICE.md`s inside `rust/crates/mystify-core/`), `README.md`.
- `settings.gradle.kts`, `build.gradle.kts`, `gradle/`, `gradlew`, `gradle.properties` — Gradle project setup.
- `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`.
- `app/src/main/res/font/spotify_mix_*.ttf`, `app/src/main/res/drawable/` & `mipmap-*/` (from `logo-256.png`).
- `app/src/main/java/com/mystify/android/MystifyApp.kt` — Native library load, `nativeInit`, global singletons.
- `app/src/main/java/com/mystify/android/core/Models.kt` — `kotlinx.serialization` DTOs matching Rust JSON.
- `app/src/main/java/com/mystify/android/core/RustBridge.kt` — Coroutine-safe wrapper over JNI + `StateFlow<PlayerStateDto>`.
- `app/src/main/java/com/mystify/android/service/PlaybackService.kt` — Media3 `MediaSessionService` + `SimpleBasePlayer` bridge + `AudioFocus` + noisy receiver.
- `app/src/main/java/com/mystify/android/ui/theme/MystifyMotion.kt` — Spring specs + reduced-motion helper + `Modifier.springPress()`.
- `app/src/main/java/com/mystify/android/ui/theme/MystifyTheme.kt` — Theme tokens (Aurora & Dusk defaults for Phase 1), `SpotifyMix` typography, tabular figures.
- `app/src/main/java/com/mystify/android/ui/components/GlassSurface.kt` — Frosted glass container with API 31+ blur & API 26–30 scrim fallback.
- `app/src/main/java/com/mystify/android/ui/components/LiquidBackground.kt` — Animated ambient gradient backdrop reacting to cover art palette.
- `app/src/main/java/com/mystify/android/ui/components/ArtworkAndRows.kt` — `ArtworkImage`, `TrackRow`, `ShelfCard`, `PlayButton`, `ErrorBanner`.
- `app/src/main/java/com/mystify/android/ui/screens/LoginScreen.kt` — OAuth 2.0 device flow UI (Custom Tab + code copy + polling state).
- `app/src/main/java/com/mystify/android/ui/screens/HomeScreen.kt` — Home shelves with spring entrance & hero cards.
- `app/src/main/java/com/mystify/android/ui/screens/SearchScreen.kt` — Debounced global search with animated result tabs.
- `app/src/main/java/com/mystify/android/ui/screens/LibraryScreen.kt` — Library playlists/albums/artists + Liked Songs + Grid/List toggle.
- `app/src/main/java/com/mystify/android/ui/screens/DetailScreen.kt` — Playlist / Album / Artist detail with collapsing cover header & track list.
- `app/src/main/java/com/mystify/android/ui/screens/NowPlayingSheet.kt` — Expandable MiniPlayer ↔ full Now Playing with velocity-aware drag, swipe cover pager, dynamic palette, animated seek bar.
- `app/src/main/java/com/mystify/android/ui/navigation/MainScaffold.kt` — Floating glass bottom nav with spring pill indicator + persistent MiniPlayer + overlay NowPlayingSheet.
- `app/src/main/java/com/mystify/android/MainActivity.kt` — Edge-to-edge Compose host, Custom Tab launcher, `POST_NOTIFICATIONS` request.

---

### Task 1: Toolchain Setup (Android NDK, Rust Targets & `cargo-ndk`)

**Files:**
- Create: `rust/build-android.sh`

**Interfaces:**
- Produces: Installed NDK under `/opt/android-sdk/ndk/<ver>`, Rust targets `aarch64-linux-android` & `x86_64-linux-android`, `cargo-ndk` binary, and executable `rust/build-android.sh`.

- [ ] **Step 1: Install NDK side-by-side, Rust Android targets, and `cargo-ndk`**
  Use `/opt/android-sdk/cmdline-tools/latest/bin/sdkmanager` to install the latest available NDK + `rustup target add aarch64-linux-android x86_64-linux-android` + `cargo install cargo-ndk --locked` (or prebuilt binary if faster).
- [ ] **Step 2: Write `rust/build-android.sh`**
  Takes optional ABI list (default `arm64-v8a x86_64`, supports `armeabi-v7a`), detects `ANDROID_NDK_HOME` automatically from `$ANDROID_HOME/ndk`, and runs `cargo ndk -t <abi> -o ../app/src/main/jniLibs build --release -p mystify-android` (or `--profile` override).
- [ ] **Step 3: Verify toolchain**
  Run: `cargo ndk --version && rustup target list --installed && ls "$ANDROID_HOME/ndk"`
  Expected: All three succeed showing NDK version and both Android targets.
- [ ] **Step 4: Commit**
  ```bash
  git add rust/build-android.sh
  git commit -m "build: add Android NDK Rust build script"
  ```

---

### Task 2: Vendor Mystify Rust Crates & Apply Android Shims

**Files:**
- Create: `rust/Cargo.toml`, `LICENSE`, `rust/crates/mystify-proto/**`, `rust/crates/mystify-core/**`, `rust/crates/mystify-audio/**`, `rust/crates/mystify-player/**`
- Modify: `rust/crates/mystify-core/src/user_data.rs`, `rust/crates/mystify-core/src/lib.rs`, `rust/crates/mystify-core/Cargo.toml`, `rust/Cargo.toml`
- Test: `rust/crates/mystify-core/src/user_data.rs` (`android_data_dir_override_takes_precedence`)

**Interfaces:**
- Produces: Workspace crates compiling cleanly on host Linux AND `aarch64-linux-android` / `x86_64-linux-android`, plus `mystify_core::user_data::set_data_dir(path: PathBuf)` and `mystify_core::user_data::data_dir() -> PathBuf`.

- [ ] **Step 1: Copy `LICENSE` and the 4 engine crates from scratch Mystify clone**
  Keep all `NOTICE.md` files (`playplay/data/NOTICE.md`, `readings/data/NOTICE.md`, `cast/NOTICE.md`) intact. Create `rust/Cargo.toml` with members `crates/mystify-proto`, `crates/mystify-core`, `crates/mystify-audio`, `crates/mystify-player` and `reqwest = { version = "0.12", default-features = false, features = ["rustls-tls-webpki-roots", "json", "socks"] }`.
- [ ] **Step 2: Write failing unit test for `set_data_dir` in `rust/crates/mystify-core/src/user_data.rs`**
  ```rust
  #[test]
  fn set_data_dir_overrides_system_dir() {
      let custom = std::env::temp_dir().join("mystify-android-test-data");
      set_data_dir(custom.clone());
      assert_eq!(data_dir(), custom);
  }
  ```
- [ ] **Step 3: Run test to verify it fails**
  Run: `cargo test --manifest-path rust/Cargo.toml -p mystify-core set_data_dir_overrides_system_dir`
  Expected: FAIL (`cannot find function set_data_dir`).
- [ ] **Step 4: Implement `set_data_dir(path: PathBuf)` backed by `static DATA_DIR_OVERRIDE: OnceLock<PathBuf>` checked first in `data_dir()`**
  Also confirm `login::load_stored_session()` returns `None` cleanly on missing/corrupted JSON and `cargo check --target aarch64-linux-android` compiles all 4 crates (fix any minor `target_os = "android"` cfg edge case, e.g., `std::os::unix` or `reqwest` feature flags).
- [ ] **Step 5: Verify host tests & Android cross-check**
  Run: `cargo test --manifest-path rust/Cargo.toml -p mystify-core user_data::tests && cargo ndk -t arm64-v8a check -p mystify-player`
  Expected: Unit tests PASS; `aarch64-linux-android` check succeeds with exit code 0.
- [ ] **Step 6: Commit**
  ```bash
  git add LICENSE rust/Cargo.toml rust/crates/mystify-proto rust/crates/mystify-core rust/crates/mystify-audio rust/crates/mystify-player
  git commit -m "feat(rust): vendor Mystify engine crates with Android shims"
  ```

---

### Task 3: Create `mystify-android` JNI Bridge Crate

**Files:**
- Create: `rust/crates/mystify-android/Cargo.toml`
- Create: `rust/crates/mystify-android/src/lib.rs`
- Create: `rust/crates/mystify-android/src/dto.rs`
- Create: `rust/crates/mystify-android/src/panic_guard.rs`
- Modify: `rust/Cargo.toml` (add `"crates/mystify-android"`)
- Test: `rust/crates/mystify-android/src/dto.rs`, `rust/crates/mystify-android/src/panic_guard.rs`

**Interfaces:**
- Consumes: `mystify-core::{login, catalog, actions, user_data, AudioCache, ApiClient, AuthSession, Pathfinder}`, `mystify-player::{Player, PlayerCommand, PlayerState, RepeatMode}`.
- Produces: `libmystify_android.so` exporting JNI functions for `com.mystify.android.core.RustBridge`:
  - `nativeInit(context: Context, dataDir: String, cacheDir: String): String` (returns `{"ok":true}` or `{"error":"..."}`)
  - `nativeSetStateListener(listener: StateCallback): Unit` (registers `JavaVM` global ref invoked from `Player::set_waker`)
  - `nativeHasSession(): Boolean`
  - `nativeGetSessionInfo(): String` (`{"authenticated":bool,"username":string?,"error":string?}`)
  - `nativeStartDeviceLogin(): String` (`DeviceCodeDto` or `{"error":"..."}`)
  - `nativePollDeviceLogin(deviceCode: String): String` (`{"status":"pending"|"authorized"|"denied"|"expired","username":string?,"error":string?}`)
  - `nativeLogout(): String`
  - `nativeLoadHome(): String` (`HomeData` JSON or `{"error":"..."}`)
  - `nativeSearch(query: String): String` (`SearchData` JSON or `{"error":"..."}`)
  - `nativeLoadLibrary(): String` (playlists + albums + artists + liked summary JSON)
  - `nativeLoadLikedSongs(): String`
  - `nativeLoadPlaylist(uri: String): String`
  - `nativeLoadAlbum(uri: String): String`
  - `nativeLoadArtist(uri: String): String`
  - `nativeLikeTracks(urisJson: String, like: Boolean): String`
  - `nativeSendPlayerCommand(commandJson: String): String` (handles `PlayContext`, `PlayTrack`, `TogglePause`, `Next`, `Previous`, `SeekMs`, `SetVolume`, `ToggleShuffle`, `CycleRepeat`, `Stop`)
  - `nativeGetPlayerState(): String` (`PlayerStateDto` JSON)
  - `nativeGetPositionMs(): Long` (hot-path primitive poll)
  - `nativeGetSpectrum(out: FloatArray): Int` (reserves hot-path hook for Phase 2)

- [ ] **Step 1: Write unit tests for `dto.rs` (command parsing, `PlayerStateDto` serialization, `ApiResult::Err`) and `panic_guard.rs` (catching Rust panics + uninitialized-runtime guard)**
  Assert:
  - `parse_command(r#"{"type":"SeekMs","ms":12345}"#)` produces `PlayerCommand::SeekMs(12345)`.
  - `parse_command(r#"{"type":"Unknown"}"#)` returns an `Err` JSON string instead of panicking.
  - `guard_json(|| panic!("boom"))` returns valid JSON containing `"error"` and `"boom"` without unwinding.
  - `require_initialized()` before `init` returns `{"error":"native engine not initialized"}`.
- [ ] **Step 2: Run tests to verify failure**
  Run: `cargo test --manifest-path rust/Cargo.toml -p mystify-android`
  Expected: FAIL (crate/modules missing).
- [ ] **Step 3: Implement `mystify-android` (`Cargo.toml` with `crate-type = ["cdylib", "rlib"]`, `jni = "0.21"`, `ndk-context = "0.1"`, `tokio`, `serde`, `serde_json`, `android_logger` or crash file hook)**
  Implement all JNI entry points wrapped in `catch_unwind` (`panic_guard.rs`). Initialize `ndk_context::initialize_android_context` inside `nativeInit` (on `target_os = "android"` only, guarded so repeated calls are idempotent). Spawn `Player::spawn_with(session, AudioCache::new(cache_dir))` once a session is valid/authenticated.
- [ ] **Step 4: Run host unit tests and build Android `.so` libraries**
  Run: `cargo test --manifest-path rust/Cargo.toml -p mystify-android && (cd rust && ./build-android.sh)`
  Expected: Host tests PASS; `app/src/main/jniLibs/arm64-v8a/libmystify_android.so` and `x86_64/libmystify_android.so` are created.
- [ ] **Step 5: Commit**
  ```bash
  git add rust/Cargo.toml rust/crates/mystify-android
  git commit -m "feat(rust): add mystify-android JNI bridge crate"
  ```

---

### Task 4: Scaffold Android Gradle Project & Transfer Fonts/Icons

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradle/wrapper/*`, `gradlew`
- Create: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/proguard-rules.pro`
- Create: `app/src/main/res/font/` (8 `SpotifyMix*.ttf` files copied & lowercased/underscored for Android resource naming)
- Create: `app/src/main/res/mipmap-*/` & `res/drawable/ic_launcher_foreground.png` (generated from `assets/logo-256.png`)
- Create: `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`

**Interfaces:**
- Produces: Buildable Android app module `com.mystify.android` with `minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`, Compose, Media3 Session, Coil 3, Palette KTX, Custom Tabs, `kotlinx-serialization-json`, and `src/main/jniLibs` wired automatically.

- [ ] **Step 1: Set up Gradle files & version catalog (`libs.versions.toml`)**
  Pin compatible versions of AGP, Kotlin, Compose BOM, Navigation Compose, Lifecycle ViewModel Compose, `kotlinx-serialization-json`, `androidx.media3:media3-session`, `io.coil-kt.coil3:coil-compose` + `coil-network-okhttp`, `androidx.palette:palette-ktx`, `androidx.browser:browser`, and JUnit4/Coroutines Test for unit tests.
- [ ] **Step 2: Configure `AndroidManifest.xml`**
  Permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`, `WAKE_LOCK`.
  Register `MystifyApp`, `MainActivity` (singleTop, edge-to-edge), and `PlaybackService` (`android:foregroundServiceType="mediaPlayback"`, `MediaSessionService` intent filter).
- [ ] **Step 3: Copy & rename fonts from scratch Mystify `assets/fonts/` and generate launcher icons from `assets/logo-256.png`**
  Rename e.g. `SpotifyMixUI-Regular.ttf` → `spotify_mix_ui_regular.ttf` (Android resource names must be lowercase alphanumeric + underscore).
- [ ] **Step 4: Verify Gradle configuration parses cleanly**
  Run: `./gradlew :app:tasks --no-daemon`
  Expected: BUILD SUCCESSFUL.
- [ ] **Step 5: Commit**
  ```bash
  git add settings.gradle.kts build.gradle.kts gradle.properties gradle gradlew app/build.gradle.kts app/proguard-rules.pro app/src/main/AndroidManifest.xml app/src/main/res
  git commit -m "chore(android): scaffold Compose app with SpotifyMix fonts and icons"
  ```

---

### Task 5: Kotlin Core Layer (`Models.kt`, `RustBridge.kt`, `MystifyApp.kt`)

**Files:**
- Create: `app/src/main/java/com/mystify/android/core/Models.kt`
- Create: `app/src/main/java/com/mystify/android/core/RustBridge.kt`
- Create: `app/src/main/java/com/mystify/android/MystifyApp.kt`
- Test: `app/src/test/java/com/mystify/android/core/ModelsTest.kt`

**Interfaces:**
- Consumes: `libmystify_android.so` JNI symbols from Task 3.
- Produces:
  - `RustBridge` singleton with `suspend fun` methods on `Dispatchers.IO`: `init(context)`, `getSessionInfo()`, `startDeviceLogin()`, `pollDeviceLogin(code)`, `logout()`, `loadHome()`, `search(query)`, `loadLibrary()`, `loadLikedSongs()`, `loadPlaylist(uri)`, `loadAlbum(uri)`, `loadArtist(uri)`, `likeTracks(uris, like)`, `sendCommand(cmd: PlayerCommandDto)`, `refreshPlayerState()`, `positionMs()`, plus `val playerState: StateFlow<PlayerStateDto>`.
  - `Result<T>`-returning safe JSON decoding with `Json { ignoreUnknownKeys = true; coerceInputValues = true }`.

- [ ] **Step 1: Write failing unit tests in `ModelsTest.kt`**
  Test:
  - Decoding `HomeDataDto` with unknown extra JSON keys and missing optional fields succeeds with defaults.
  - Decoding `PlayerStateDto` with `nowPlaying: null` and missing fields produces safe empty defaults.
  - Decoding `{"error":"network down"}` yields `BridgeResult.Failure("network down")`.
  - Encoding `PlayerCommandDto.SeekMs(12345)` matches Rust's `{"type":"SeekMs","ms":12345}`.
- [ ] **Step 2: Run unit test to verify failure**
  Run: `./gradlew :app:testDebugUnitTest --tests com.mystify.android.core.ModelsTest`
  Expected: FAIL (`Models` / DTO classes missing).
- [ ] **Step 3: Implement `Models.kt`, `RustBridge.kt`, and `MystifyApp.kt`**
  Ensure `System.loadLibrary("mystify_android")` runs in `MystifyApp.onCreate`, followed by `RustBridge.init(this)` and `nativeSetStateListener` updating `_playerState` via `CoroutineScope(SupervisorJob() + Dispatchers.IO)`.
- [ ] **Step 4: Run unit tests**
  Run: `./gradlew :app:testDebugUnitTest --tests com.mystify.android.core.ModelsTest`
  Expected: PASS.
- [ ] **Step 5: Commit**
  ```bash
  git add app/src/main/java/com/mystify/android/core app/src/main/java/com/mystify/android/MystifyApp.kt app/src/test/java/com/mystify/android/core
  git commit -m "feat(android): add typed DTOs and coroutine RustBridge"
  ```

---

### Task 6: Liquid Glass Design System & `MystifyMotion` Springs

**Files:**
- Create: `app/src/main/java/com/mystify/android/ui/theme/MystifyMotion.kt`
- Create: `app/src/main/java/com/mystify/android/ui/theme/MystifyTheme.kt`
- Create: `app/src/main/java/com/mystify/android/ui/components/GlassSurface.kt`
- Create: `app/src/main/java/com/mystify/android/ui/components/LiquidBackground.kt`
- Create: `app/src/main/java/com/mystify/android/ui/components/ArtworkAndRows.kt`
- Test: `app/src/test/java/com/mystify/android/ui/theme/MystifyMotionTest.kt`

**Interfaces:**
- Produces:
  - `MystifyMotion` (`SnappySpring`, `FluidSpring`, `PlayfulSpring`, `isReducedMotion(context)`, `Modifier.springPress(...)`).
  - `MystifyPalette` tokens (Phase 1 ships **Aurora** default + **Dusk** preset, matching exact hex tokens from `themes/aurora.css` and `themes/dusk.css`; Phase 2 expands to all 12 + dynamic drivers).
  - `MystifyTheme(palette, dynamicAccent, content)` using `SpotifyMixUI` & `SpotifyMixUITitle` font families.
  - `GlassSurface(modifier, shape, cornerRadius, blurEnabled, tintAlpha, content)` with API 31+ `RenderEffect` blur & API 26–30 layered scrim + 1dp specular inner border.
  - `LiquidBackground(primaryColor, secondaryColor, glowColor, content)` with smooth spring-damped ambient color cross-fading and drifting glow blobs (paused when reduced motion is enabled).
  - `ArtworkImage`, `TrackRow`, `ShelfCard`, `PlayButton`, `ErrorBanner`.

- [ ] **Step 1: Write failing unit tests in `MystifyMotionTest.kt`**
  Assert:
  - Spring specs match spec constants: `SnappySpring` (`0.72f`, `500f`), `FluidSpring` (`0.82f`, `300f`), `PlayfulSpring` (`0.58f`, `380f`).
  - `motionSpec(spring, reducedMotion = true)` returns `snap()` instead of a spring animation.
  - `shouldUseHardwareBlur(sdkInt = 30)` is `false`; `shouldUseHardwareBlur(sdkInt = 31)` is `true`.
- [ ] **Step 2: Run unit test to verify failure**
  Run: `./gradlew :app:testDebugUnitTest --tests com.mystify.android.ui.theme.MystifyMotionTest`
  Expected: FAIL.
- [ ] **Step 3: Implement `MystifyMotion.kt`, `MystifyTheme.kt`, `GlassSurface.kt`, `LiquidBackground.kt`, `ArtworkAndRows.kt`**
  Use exact Aurora tokens (`bgTop=#0F3D4A`, `bgBottom=#070D1F`, `bgGlow=#3EF0B05C`, `panel=#0D1F2B`, `raised=#15303F`, `text=#EFFFFB`, `muted=#A9CFCE`, `accent=#5CF2C0`) and Dusk tokens (`bgTop=#6B3550`, `bgBottom=#140F26`, `bgGlow=#FFA25C52`, `panel=#241A33`, `raised=#352645`, `text=#FFF3EA`, `muted=#DCBFC4`, `accent=#FFB27A`). Use `fontFeatureSettings = "tnum"` on numeric labels/timestamps. Add subtle haptic feedback in `Modifier.springPress()`.
- [ ] **Step 4: Run unit tests**
  Run: `./gradlew :app:testDebugUnitTest --tests com.mystify.android.ui.theme.MystifyMotionTest`
  Expected: PASS.
- [ ] **Step 5: Commit**
  ```bash
  git add app/src/main/java/com/mystify/android/ui/theme app/src/main/java/com/mystify/android/ui/components app/src/test/java/com/mystify/android/ui/theme
  git commit -m "feat(ui): add Liquid Glass surfaces, SpotifyMix theme, and spring motion system"
  ```

---

### Task 7: OAuth Login, Home, Search, Library & Detail Screens

**Files:**
- Create: `app/src/main/java/com/mystify/android/ui/screens/LoginScreen.kt`
- Create: `app/src/main/java/com/mystify/android/ui/screens/HomeScreen.kt`
- Create: `app/src/main/java/com/mystify/android/ui/screens/SearchScreen.kt`
- Create: `app/src/main/java/com/mystify/android/ui/screens/LibraryScreen.kt`
- Create: `app/src/main/java/com/mystify/android/ui/screens/DetailScreen.kt`
- Create: `app/src/main/java/com/mystify/android/ui/state/AppViewModel.kt`
- Test: `app/src/test/java/com/mystify/android/ui/state/AppViewModelTest.kt`

**Interfaces:**
- Consumes: `RustBridge`, `Models`, `MystifyMotion`, `GlassSurface`, `LiquidBackground`, `ArtworkAndRows`.
- Produces:
  - `AppViewModel` managing auth state (`Checking`, `SignedOut`, `AwaitingCode`, `SignedIn`), `HomeUiState`, `SearchUiState` (debounced 300ms), `LibraryUiState` (filter + Grid/List toggle), `DetailUiState` (playlist/album/artist), and playback actions.
  - All 5 Compose screens with spring entrance animations, pull-to-refresh, inline `ErrorBanner` retry states, and elastic press feedback.

- [ ] **Step 1: Write failing ViewModel tests in `AppViewModelTest.kt`**
  With a fake `MystifyDataSource` interface:
  - Cold start with `hasSession = false` transitions to `AuthState.SignedOut`.
  - Cold start with network error on `loadHome()` exposes `HomeUiState.Error` with non-blank message (not empty/blank screen).
  - Rapid search queries debounce cleanly to the latest query.
  - Toggling like optimistically updates UI and rolls back if `likeTracks` returns failure.
- [ ] **Step 2: Run unit test to verify failure**
  Run: `./gradlew :app:testDebugUnitTest --tests com.mystify.android.ui.state.AppViewModelTest`
  Expected: FAIL.
- [ ] **Step 3: Implement `AppViewModel.kt` (backed by injectable `MystifyDataSource` with `RustBridgeDataSource` default) and the 5 screens**
  `LoginScreen`: glass hero card, animated brand mark, starts device login, opens `verificationUriComplete` via `CustomTabsIntent`, shows large copyable `userCode`, polls smoothly until authorized.
  `DetailScreen`: collapsing cover art header with scroll-linked parallax/alpha, Play/Shuffle glass pills, staggered `TrackRow` list with like heart `PlayfulSpring` pop.
- [ ] **Step 4: Run unit tests**
  Run: `./gradlew :app:testDebugUnitTest --tests com.mystify.android.ui.state.AppViewModelTest`
  Expected: PASS.
- [ ] **Step 5: Commit**
  ```bash
  git add app/src/main/java/com/mystify/android/ui/state app/src/main/java/com/mystify/android/ui/screens app/src/test/java/com/mystify/android/ui/state
  git commit -m "feat(ui): add Login, Home, Search, Library, and Detail screens"
  ```

---

### Task 8: Media3 `PlaybackService`, Morphing `NowPlayingSheet`, Navigation & Full APK Verification

**Files:**
- Create: `app/src/main/java/com/mystify/android/service/PlaybackService.kt`
- Create: `app/src/main/java/com/mystify/android/ui/screens/NowPlayingSheet.kt`
- Create: `app/src/main/java/com/mystify/android/ui/navigation/MainScaffold.kt`
- Create: `app/src/main/java/com/mystify/android/MainActivity.kt`

**Interfaces:**
- Consumes: `RustBridge.playerState`, `AppViewModel`, `MystifyMotion`, `GlassSurface`, `LiquidBackground`, `Palette` dynamic accent extractor.
- Produces:
  - Foreground `PlaybackService` syncing Rust `PlayerStateDto` to Android `MediaSession` (Play/Pause/Next/Prev/Seek/Shuffle/Repeat/Stop, metadata + artwork bitmap, `AudioFocus`, `ACTION_AUDIO_BECOMING_NOISY` auto-pause, partial `WakeLock` while playing).
  - Floating glass bottom nav bar (Home, Search, Library) with spring-sliding active pill indicator.
  - Persistent `MiniPlayer` that fluidly morphs via swipe-up/tap (`FluidSpring`) into full-screen `NowPlayingSheet`, featuring velocity-aware swipe-down dismiss, horizontal swipe cover-art pager (`Next`/`Previous`), dynamic cover-art palette extraction, tabular live seek bar (polling `positionMs()` while playing & visible), play/pause icon morph, shuffle/repeat/like controls.
  - Complete debug APK built via Gradle with both `arm64-v8a` and `x86_64` Rust `.so` libraries packaged.

- [ ] **Step 1: Implement `PlaybackService.kt`**
  Extend `MediaSessionService` with a lightweight `SimpleBasePlayer` forwarding transport commands to `RustBridge.sendCommand(...)` and pushing state updates whenever `RustBridge.playerState` emits. Handle `AudioFocus` duck/pause/resume and register `ACTION_AUDIO_BECOMING_NOISY` receiver while playing.
- [ ] **Step 2: Implement `NowPlayingSheet.kt`, `MainScaffold.kt`, and `MainActivity.kt`**
  Enable edge-to-edge in `MainActivity.onCreate()`, request `POST_NOTIFICATIONS` on Android 13+ when starting playback, bind/start `PlaybackService`, and wire full morphing `MiniPlayer` ↔ `NowPlayingSheet` animation driven by a single `Animatable(0f..1f)` expansion progress settled with `MystifyMotion.FluidSpring`.
- [ ] **Step 3: Build Rust `.so` libraries + full Android unit tests + debug APK**
  Run: `(cd rust && ./build-android.sh) && ./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon`
  Expected: All unit tests PASS; `app/build/outputs/apk/debug/app-debug.apk` is produced with `lib/arm64-v8a/libmystify_android.so` and `lib/x86_64/libmystify_android.so` inside.
- [ ] **Step 4: Verify APK contents**
  Run: `unzip -l app/build/outputs/apk/debug/app-debug.apk | grep -E "libmystify_android\.so|spotify_mix"`
  Expected: Both ABIs' `.so` files and bundled `SpotifyMix` TTFs are present inside the APK.
- [ ] **Step 5: Commit**
  ```bash
  git add app/src/main/java/com/mystify/android/service app/src/main/java/com/mystify/android/ui/screens/NowPlayingSheet.kt app/src/main/java/com/mystify/android/ui/navigation app/src/main/java/com/mystify/android/MainActivity.kt
  git commit -m "feat(android): wire MediaSession PlaybackService, morphing NowPlaying, and navigation"
  ```

---

## Self-Review Check
- **Spec coverage (Phase 1):** Toolchain + NDK + `rustls-tls` (Tasks 1–2), vendored crates + `NOTICE.md` + `set_data_dir` (Task 2), JNI bridge + panic guard + `ndk_context` (Task 3), fonts/icons (Task 4), DTOs/RustBridge (Task 5), Liquid Glass + `MystifyMotion` + Aurora/Dusk (Task 6), OAuth + Home/Search/Library/Detail (Task 7), `MediaSession` + `ACTION_AUDIO_BECOMING_NOISY` + morphing MiniPlayer/NowPlaying + APK verification (Task 8).
- **Phase 2 & 3:** Deliberately queued as follow-up plans (`phase2-audio-lyrics-themes.md`, `phase3-connect-local-stats.md`) once Phase 1 APK builds cleanly.
- **Type consistency:** `RustBridge`, `PlayerStateDto`, `PlayerCommandDto`, `MystifyMotion` spring names, and `MystifyDataSource` match across Tasks 3, 5, 6, 7, and 8.
- **Review Focus tests:** Cold-start unauthenticated/corrupted session (Tasks 2–3), malformed JSON/unknown fields (Task 5), offline/error UI states (Tasks 5, 7), uninitialized/panic JNI guard (Task 3), reduced motion & API < 31 blur gate (Task 6).
