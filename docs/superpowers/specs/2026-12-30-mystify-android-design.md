# Mystify for Android — Design Document

## Intent and the Why

Bring [Angelydapeely56/Mystify](https://github.com/Angelydapeely56/Mystify) (v0.9.9) to Android by transferring everything that is genuinely portable from the desktop repository — the full Rust Spotify/local audio engine, DSP pipeline, networking, assets, fonts, theme palettes, and all 13 translations — and pairing it with a polished, touch-first Android UI featuring translucent Liquid Glass aesthetics and springy, fluid animations.

The user asked to *"transfer what is transferable"* and explicitly requested that the Android UI *look good* with *springy fluid animations*.

## Goals, Non-Goals, and Anti-Goals

### Goals
- **Reuse the real Rust engine verbatim** (with minimal Android platform shims): `mystify-proto`, `mystify-core`, `mystify-audio`, and `mystify-player`.
- **Transfer all portable data & assets:**
  - All 13 localization JSON catalogs (`ar`, `de`, `es`, `fr`, `hi`, `id`, `it`, `ja`, `pl`, `pt`, `ru`, `tr`, `zh`) with RTL support for Arabic.
  - Bundled `SpotifyMixUI` and `SpotifyMixUITitle` font families (Latin + Cyrillic variants).
  - App icon/logo assets (`assets/logo-256.png` adapted into Android adaptive launcher icons).
  - Theme presets extracted from `themes/*.css` (`arcade`, `aurora`, `blueprint`, `bubblegum`, `chameleon`, `compact`, `daylight`, `dusk`, `dynamic`, `spectrum`, `terminal`, `vinyl`) as native Android theme definitions.
  - Full `LICENSE` and `NOTICE.md` attribution files (including `playplay/data/NOTICE.md`, `readings/data/NOTICE.md`, and `cast/NOTICE.md`).
- **Expose core transferable engine features in Android:**
  - Spotify OAuth 2.0 Device Authorization login (browser/Custom Tab flow + polling) with session persistence in app-private storage (encrypted via Android Keystore / EncryptedSharedPreferences or Android-private mode).
  - Home, Search (global + in-playlist filter), Library (playlists, Liked Songs, albums, followed artists, Downloaded filter, Grid/List toggle), Artist/Album/Playlist detail pages, What's New feed, Quick Discover, Friend Activity.
  - Native Rust audio playback via `cpal` (AAudio/Oboe) wrapped in an Android `MediaSession` foreground service for background playback, lock-screen controls, Bluetooth/media button handling, and audio focus management.
  - Full DSP controls: 6-band / 12-band equalizer with presets & live FFT spectrum visualizer, WSOLA pitch & key shifter (`-12` to `+12` semitones with interactive 12-key piano + Camelot notation), loudness normalization, crossfade, A-B repeat, and smart shuffle modes (Random, Balanced, Fresh, Smart).
  - Word-by-word synced lyrics (Spotify, LyricsPlus, BiniLyrics, LRCLIB) with backing vocals, romanization, and per-song timing offset.
  - Queue management (Play Next, Add to Queue, drag-to-reorder upcoming, clear sections).
  - Offline downloads & automatic offline mode detection.
  - **Local music library scanning** via `MediaStore` direct file paths (`READ_MEDIA_AUDIO` on API 33+, `READ_EXTERNAL_STORAGE` on ≤32) with zero file copying, played alongside Spotify tracks.
  - Devices picker: Spotify Connect, Google Cast, Sonos, DLNA/UPnP casting, and native Spotify Jam (host/join, participant avatars, invite link, guest permissions).
  - Persistent local listening history journal & weekly stats recap.
  - Appearance/Settings: Liquid Glass & flat Mystify layouts, glass blur/opacity controls, dynamic accent color extracted from album cover art, theme picker (all 12 Mystify themes, including native Compose drivers for the 4 dynamic `<script>` themes: `chameleon`, `daylight`, `dynamic`, `spectrum`), language selector, audio/cache/storage settings, debug info export.
- **High-craft, springy, fluid UI:**
  - Every major transition, sheet, mini-player-to-now-playing expansion, tab indicator, press/tap feedback, card entrance, like-heart toggle, reorderable queue drag, and lyrics highlight uses physics-based Compose spring animations (`spring(dampingRatio, stiffness)`) and GPU-accelerated effects (animated cover-art gradient backdrops, real-time blur on Android 12+ with graceful translucent fallback on older versions).
  - Respect system reduced-motion accessibility setting (`Settings.Global.ANIMATOR_DURATION_SCALE`).

### Non-Goals
- Porting desktop-only UI/platform code: `rust-glass`, Windows system tray / DPAPI / WinRT / PowerShell packaging, macOS Keychain / AppKit, Linux `zbus` / PulseAudio, desktop keyboard shortcuts (`Ctrl+K`, `F11`), or desktop auto-updater.
- Porting the QuickJS JavaScript desktop extension sandbox (`rquickjs`) or live arbitrary `.css` + `<script>` file hot-reloading.
- Arbitrary restricted SAF/SD-card folder copying or modifying Rust audio decoding for `content://` file descriptors.
- Commercial redistribution or changing Spotify's authentication/API terms (PlayPlay data remains CC BY-NC-SA 4.0, non-commercial).
- Multi-platform targets beyond Android (no iOS / Wear OS / Android TV).

### Anti-Goals (what would make this fail even if it technically compiles)
- A flat, static, generic Material template that ignores Mystify's Liquid Glass visual identity and springy motion feel.
- Blocking the main/UI thread on Rust JNI calls, network requests, or audio decoding.
- Losing playback when the app is backgrounded or the screen turns off.
- Dropping Mystify's attribution/license notices or committing credentials/tokens.
- Rewriting Mystify's audio/API engine in Kotlin instead of compiling and bridging the real Rust crates.

## Constraints

- **Target platform:** Android `minSdk = 26` (Android 8.0, covers AAudio + modern Compose + good market reach), `targetSdk = 36`, `compileSdk = 36`.
- **ABIs:** Primary `arm64-v8a` (`aarch64-linux-android`); also support `x86_64` (`x86_64-linux-android`) for emulator verification and `armeabi-v7a` (`armv7-linux-androideabi`) in release packaging.
- **Environment constraints:**
  - Host currently has Rust `1.100.0`, Java `21`, Gradle, and Android SDK `34`/`35`/`36` (`/opt/android-sdk`).
  - Android NDK (side-by-side latest LTS) and Rust Android targets must be installed during setup.
  - Because `reqwest` defaults to OpenSSL (`native-tls`), workspace `reqwest` configuration must switch to `rustls-tls` (`default-features = false, features = ["rustls-tls-webpki-roots", "json", "socks"]`) so cross-compilation succeeds without bundling OpenSSL and TLS verifies certificates properly on Android.
- **Android runtime constraints:**
  - `cpal` on Android uses Oboe/AAudio, which requires `ndk_context` initialized with the Android `JavaVM` and app `Context` inside JNI startup (`JNI_OnLoad` / `nativeInit`).
  - Local music scanning uses `MediaStore` direct paths with `READ_MEDIA_AUDIO` (API 33+) or `READ_EXTERNAL_STORAGE` (API ≤32), feeding real POSIX paths into `local_files.rs` and `StreamDecoder::file`.
  - Background playback requires a `foregroundServiceType="mediaPlayback"` service and `POST_NOTIFICATIONS` permission on Android 13+.
  - Blur (`Modifier.blur` / `RenderEffect`) is hardware-accelerated on API 31+ (Android 12+); older APIs (26–30) need a crisp translucent scrim fallback instead of dropping frames.
- **Licensing:** Preserve MIT `LICENSE` and all third-party `NOTICE.md` files (`crates/mystify-core/src/playplay/data/NOTICE.md`, `readings/data/NOTICE.md`, `cast/NOTICE.md`). Note non-commercial status of PlayPlay assets in `README.md`.

## Approaches Considered

1. **Native Kotlin + Jetpack Compose UI over the real Mystify Rust engine via JNI/NDK (Selected)**
   - Vendor `mystify-proto`, `mystify-core`, `mystify-audio`, `mystify-player` under `rust/`, extract the pure-Rust backend modules from `crates/mystify` (`connect/` + `wire.proto`, `listening/journal.rs` + `recap.rs`, and `equalizer.rs` presets/Camelot tables), and expose them via a thin `mystify-android` `cdylib` crate with JNI bindings.
   - Build a touch-first Jetpack Compose UI + `MediaSession` foreground service in `app/`.
   - *Trade-off:* Requires Android NDK setup and building new Compose screens, plus extracting `connect/` (`tokio-tungstenite`, `protobuf-codegen`), but transfers virtually 100% of Mystify's portable Rust logic, codecs, DSP, assets, themes, and translations while delivering a genuine, fluid Android app.
   - *Why chosen:* User approved Approach 1 and asked for a great-looking UI with springy fluid animations, which Compose excels at.

2. **Pure Kotlin/Android rewrite (no Rust / NDK)**
   - Copy only assets/themes/translations and reimplement Spotify API, lyrics, and Media3/ExoPlayer playback in Kotlin.
   - *Trade-off:* Faster Gradle-only build, smaller APK, but abandons Mystify's actual Rust audio engine, PlayPlay lossless streaming, custom EQ, WSOLA pitch shifter, FFT spectrum, and crossfade mixer.

3. **Compile desktop `rust-glass` + `winit` UI directly for Android**
   - Attempt to run `crates/mystify` on Android `NativeActivity` using `winit` + `wgpu` Vulkan.
   - *Trade-off:* Reuses desktop UI code on paper, but `mystify` assumes mouse/hover, right-click menus, desktop multi-pane layout, `arboard`, `rquickjs`, and lacks Android `MediaSession` service integration. Poor fit for a phone UI with fluid touch gestures.

## Decisions Made

- **Extracted desktop-crate backend modules (approved):** Extract `connect/` (including `wire.proto`, `commands.rs`, `state.rs`, `event_sender.rs`, `ab_repeat.rs`), `listening/journal.rs` + `recap.rs`, and `equalizer.rs` preset/Camelot constants from `crates/mystify` into `rust/crates/mystify-connect` (or inside `mystify-android` / `mystify-player` as clean pure-Rust modules) so Spotify Connect, Google Cast handoff, live Jam pushes, weekly stats recap, and exact EQ presets all work on the real Rust code.
- **Delivery phasing (approved):** Build in 3 phased milestones:
  - **Phase 1 — Core App & Playback:** Toolchain setup (NDK + Rust targets), vendored Rust engine + `mystify-android` JNI bridge, Android Compose scaffold, `MystifyMotion` spring system + Liquid Glass surfaces + `SpotifyMix` fonts + default themes, OAuth device login, Home/Search/Library/Detail screens, `MediaSession` foreground service + MiniPlayer ↔ NowPlaying spring morph.
  - **Phase 2 — Audio Craft, Lyrics & Personalization:** Multi-provider word-by-word synced lyrics + romanization + timing offset, 6/12-band EQ + presets + live FFT spectrum + 12-key piano pitch/key shifter (Camelot), reorderable queue, offline downloads + auto offline detection, all 12 themes (including native dynamic theme drivers), and all 13 language catalogs + Arabic RTL.
  - **Phase 3 — Connect, Local Music & Stats:** Extracted `connect/` (Spotify Connect + Google Cast handoff + live Jam WebSocket updates), Sonos/DLNA casting, `MediaStore` local music scanning & playback, persistent listening journal & weekly stats recap, What's New / Quick Discover / Friend Activity polish, and debug info export.
- **Local music access (approved):** `MediaStore` direct paths (`READ_MEDIA_AUDIO` / `READ_EXTERNAL_STORAGE`), no file copying.
- **Dynamic `<script>` themes (our call):** Reimplement `chameleon`, `daylight`, `dynamic`, and `spectrum` natively in Jetpack Compose (`ThemeStore` drivers for cover-tinted surfaces, time-of-day sky gradient, subtle playback-reactive hue shift, and per-theme light/dark toggle) instead of flattening them to static palettes.
- **Localization strategy (our call):** Reuse all 13 desktop JSON catalogs verbatim in `I18n.kt` with English fallback for new Android-only strings; omit desktop-only shortcut strings from mobile UI.

## Architecture & Module Layout

```text
mistify_android-/
├── LICENSE, NOTICE files (preserved from Mystify)
├── README.md (Android build & setup instructions, non-commercial notice)
├── rust/
│   ├── Cargo.toml                  # Workspace: mystify-proto, mystify-core, mystify-audio, mystify-player, mystify-connect, mystify-android
│   ├── Cargo.lock                  # Reproducible lockfile
│   ├── crates/
│   │   ├── mystify-proto/          # Copied verbatim
│   │   ├── mystify-core/           # Copied + Android data_dir & rustls-tls shim
│   │   ├── mystify-audio/          # Copied (PulseAudio already cfg(target_os = "linux"))
│   │   ├── mystify-player/         # Copied + EQ/Camelot constants & listening journal/recap extracted from crates/mystify
│   │   ├── mystify-connect/        # Extracted from crates/mystify/src/connect/ (wire.proto, protobuf-codegen, tokio-tungstenite)
│   │   └── mystify-android/        # cdylib JNI bridge (state snapshots, commands, async jobs, audio/FFT, logs)
│   └── build-android.sh            # cargo-ndk helper script building jniLibs for app/
├── app/                            # Android Gradle module (Kotlin + Jetpack Compose)
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml     # INTERNET, FOREGROUND_SERVICE_MEDIA_PLAYBACK, POST_NOTIFICATIONS, READ_MEDIA_AUDIO / READ_EXTERNAL_STORAGE
│       ├── assets/
│       │   ├── i18n/*.json         # All 13 Mystify language catalogs
│       │   └── themes/*.json       # Parsed palette & radius presets converted from Mystify themes/*.css
│       ├── res/
│       │   ├── font/               # SpotifyMixUI & SpotifyMixUITitle TTFs
│       │   └── mipmap/drawable/    # Adaptive launcher icons generated from logo-256.png
│       └── java/com/mystify/android/
│           ├── MystifyApp.kt       # Loads native lib, initializes data dir + ndk_context + theme/i18n managers
│           ├── core/
│           │   ├── RustBridge.kt   # Thin typed Kotlin wrapper over JNI external functions (coroutines/Dispatchers.IO)
│           │   ├── Models.kt       # Serialized DTOs matching Rust JSON payloads (PlayerState, Track, Lyrics, etc.)
│           │   ├── I18n.kt         # Loader for Mystify's 13 JSON catalogs + RTL locale handling + {placeholder} formatting + English fallback
│           │   └── ThemeStore.kt   # All 12 Mystify theme presets + native Compose drivers for chameleon/daylight/dynamic/spectrum + cover-art colors
│           ├── service/
│           │   └── PlaybackService.kt  # MediaSessionService / foreground service syncing Rust PlayerState <-> MediaSession
│           ├── ui/
│           │   ├── theme/          # Compose Theme, SpotifyMix typography, MystifyMotion spring specs, glass surfaces
│           │   ├── components/     # GlassCard, LiquidBackground, MiniPlayer, SpectrumBars, PianoKeyShifter, TrackRow, ArtworkImage
│           │   ├── screens/        # Login, Home, Search, Library, Detail (Playlist/Album/Artist), NowPlaying, Lyrics, Queue, Equalizer, LocalMusic, DevicesJam, Stats, Settings, Themes
│           │   └── navigation/     # MainScaffold with floating glass bottom nav, persistent MiniPlayer -> expandable NowPlaying sheet
│           └── MainActivity.kt     # Edge-to-edge host, handles Custom Tab OAuth launch & runtime permissions
├── gradle/, settings.gradle.kts, build.gradle.kts, gradlew
└── docs/superpowers/specs/2026-12-30-mystify-android-design.md
```

### Rust ↔ Kotlin Bridge (`mystify-android`)
- **Transport format:** JSON strings over JNI (using `serde_json` on Rust + `kotlinx.serialization` on Kotlin) for structured commands, catalogs, lyrics, search results, Jam/Connect state, and listening stats; direct primitive/float-array JNI calls for hot-path polling (playhead position and FFT spectrum bars at ~30–60 fps only while Now Playing / EQ is visible).
- **Why JSON + fast primitive polling instead of UniFFI:** Zero extra codegen tooling to install/maintain in CI, trivially debuggable, matches `mystify-core`/`mystify-player` which already derive `Serialize`/`Deserialize` on `Track`, `PlayerState`, `Preferences`, etc.
- **Concurrency & lifecycle:**
  - `nativeInit(context, dataDir, cacheDir)` initializes `ndk_context`, sets `mystify_core::user_data`'s override data directory, configures a Rust `tokio` multi-thread runtime (stored in a `OnceLock`), and installs an Android log/crash hook writing to `dataDir/logs/last-crash.log`.
  - `Player::set_waker` invokes a cached JNI global callback (attached cleanly to the JVM via `JavaVM::attach_current_thread`) whenever track/queue/transport state changes, pushing state into a Kotlin `StateFlow` without busy-polling.
  - All blocking network/catalog/auth/local-scan JNI methods are invoked from Kotlin on `Dispatchers.IO`.
- **Android shims in vendored crates (kept minimal & clean):**
  - `mystify-core/src/user_data.rs`: add `pub fn set_data_dir(path: PathBuf)` backed by `OnceLock<PathBuf>`, checked first inside `data_dir()`.
  - `mystify-core/src/cache.rs`: allow passing cache dir explicitly via `AudioCache::new(cache_dir)` (already supported via `Player::spawn_with`).
  - `rust/Cargo.toml`: configure `reqwest = { version = "0.12", default-features = false, features = ["rustls-tls-webpki-roots", "json", "socks"] }`.
  - `mystify-core/src/login.rs`: keep OAuth 2.0 device auth (`start_device_login` / `await_device_login` / `refresh_stored_session`) intact; store `session.json` inside `context.filesDir` (app-private internal storage, optionally wrapped with Android Keystore on the Kotlin side if desired — left to builder).
  - `mystify-core/src/local_files.rs`: fed real POSIX file paths queried from Android `MediaStore`.

### Visual Design & Springy Fluid Motion System

This is a core user requirement, not polish added at the end:

- **Visual language ("Android Liquid Glass"):**
  - Edge-to-edge full-bleed canvas (`enableEdgeToEdge()`) with an animated **ambient album-art gradient background** (`LiquidBackground`) that smoothly cross-fades colors when the track changes (extracted from album artwork using Palette/dominant colors when "Dynamic accent" is on, or driven by the selected Mystify theme preset).
  - Translucent frosted **glass surfaces** (`GlassSurface`) with subtle 1dp specular inner highlight borders (`white @ 12–18%`), soft dark/tinted bases (`panel`/`raised` tokens from Mystify's CSS themes), and real-time `RenderEffect` blur on Android 12+ (clean layered translucent scrim fallback on API 26–30).
  - Authentic typography using the transferred `SpotifyMixUITitle` (bold/extrabold headers) and `SpotifyMixUI` (UI body/captions) fonts, with `fontFeatureSettings = "tnum"` on timestamps and stats numbers.
  - Default theme **Aurora** or **Dusk** (both showcase Liquid Glass well), with instant live switching across all 12 transferred Mystify themes (including native dynamic drivers for `chameleon`, `daylight`, `dynamic`, `spectrum`) and both **Liquid Glass** and flat **Mystify** layout modes.
- **Shared spring motion system (`MystifyMotion`):**
  - `SnappySpring`: `spring(dampingRatio = 0.72f, stiffness = 500f)` — button presses, toggles, chip selection, heart bounce, pill indicator slides.
  - `FluidSpring`: `spring(dampingRatio = 0.82f, stiffness = 300f)` — mini-player ↔ full Now Playing expansion, bottom sheets, navigation transitions, card expand/collapse.
  - `PlayfulSpring`: `spring(dampingRatio = 0.58f, stiffness = 380f)` — Like heart pop, play/pause icon morph, EQ preset snap, vinyl/cover-art bounce on track skip.
  - **Signature fluid interactions:**
    - **Floating Glass Bottom Bar + Morphing Mini Player:** Pill-shaped translucent bottom nav with a spring-sliding active indicator. Sitting above it is the floating `MiniPlayer` showing artwork, track/artist, live progress sliver, and play/pause; **swiping up or tapping** fluidly expands it into the full `NowPlaying` screen using shared-element-style animated bounds/offsets, artwork scale, corner radius interpolation, and swipe-down-to-dismiss with velocity-aware spring settling.
    - **Elastic Press Feedback:** Reusable `Modifier.springPress()` scales interactive cards, pills, and buttons smoothly on press/release (`0.95f` → `1.0f`) with subtle haptic feedback.
    - **Dynamic Cover Art & Swipe Track Skip:** Horizontal swipe pager on Now Playing cover art with parallax/rotation/scale settling to skip Next/Previous, plus smooth `AnimatedContent` crossfades for titles and background palette.
    - **Synced Word-by-Word Lyrics:** Auto-scrolling vertical list with spring-damped centering on the active line, smooth scale/opacity/blur falloff for inactive lines, word-level sweep fill, and tap-to-seek on any line.
    - **Live FFT Spectrum & Interactive EQ / Pitch Shifter:** Smoothly damped 60fps canvas spectrum bars responding to `mystify-audio`'s lock-free ring buffer; spring-animated 6/12-band EQ sliders (with double-tap reset) and a touch-friendly 12-key piano pitch/key shifter sheet.
    - **Staggered List Entrances & Reorderable Queue:** Smooth item animations (`animateItem()`) for library filters, playlist edits, and drag-to-reorder queue rows.

### Playback Service & Android Integration
- `PlaybackService` extends `MediaSessionService` (AndroidX Media3 `media3-session`) with a lightweight custom `Player` bridge (`SimpleBasePlayer` or `MediaSession` callbacks) that maps Android media actions (Play, Pause, Next, Previous, Seek, Shuffle, Repeat, Stop) to `RustBridge`, while publishing current track metadata, album art, duration, position, and playback state from Rust's `PlayerState`.
- Acquires/abandons `AudioFocus`, handles `ACTION_AUDIO_BECOMING_NOISY` (auto-pause when headphones disconnect, matching Mystify desktop's feature), and holds a partial `WakeLock` / `WifiLock` while streaming.
- OAuth Login screen launches Spotify's `verification_uri_complete` in a Chrome Custom Tab while polling `await_device_login` in Rust, displays the `user_code` prominently with a copy button as fallback, and smoothly transitions into Home on completion.

## What's Left to the Builder

- Exact Android NDK version (latest available via `sdkmanager`, e.g., r27c/r28), Rust target installation (`rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android`), and `cargo-ndk` (or direct linker env config in `build-android.sh`).
- Exact Kotlin/Gradle/Compose/Media3/Coil/Palette dependency versions compatible with AGP + Kotlin + `compileSdk 36`.
- Exact JNI binding method names and JSON DTO shapes as long as all features stay decoupled behind `RustBridge`.
- Specific layout tuning on small/large screens, RTL layout mirroring tweaks for Arabic (`ar.json`), and whether to bundle a helper script to convert `themes/*.css` into `app/src/main/assets/themes/*.json`.
- Session file encryption details (app-private internal storage is baseline; optional Android Keystore envelope encryption is acceptable if clean and doesn't break Rust reading `session.json`).
- Whether to include `armeabi-v7a` in every dev build (dev builds can target `arm64-v8a` + `x86_64` for speed; `build-android.sh` should support all three ABIs).

