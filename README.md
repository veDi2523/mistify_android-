# Mystify for Android

Android port of [Angelydapeely56/Mystify](https://github.com/Angelydapeely56/Mystify) (v0.9.9) — powered by the real Rust audio/Spotify engine (`mystify-proto`, `mystify-core`, `mystify-audio`, `mystify-player`) bridged via JNI to a Liquid Glass Jetpack Compose UI with springy fluid animations.

## Build from Source

Requires Rust 1.90+, Android SDK (API 36), Android NDK r28+, `cargo-ndk`, and Java 17/21.

```bash
rustup target add aarch64-linux-android x86_64-linux-android
cargo install cargo-ndk --locked

# 1. Build native Rust libraries (.so)
cd rust && ./build-android.sh && cd ..

# 2. Run unit tests & build signed release APK
./gradlew :app:testDebugUnitTest :app:assembleRelease
```

### Signing

Create an untracked `keystore.properties` in the repo root (or pass `MYSTIFY_KEYSTORE_PATH`, `MYSTIFY_KEYSTORE_PASSWORD`, `MYSTIFY_KEY_ALIAS`, `MYSTIFY_KEY_PASSWORD` env vars):

```properties
storeFile=/path/to/mystify-release.jks
storePassword=***
keyAlias=mystify
keyPassword=***
```

## License & Attribution

- App code: [MIT License](LICENSE).
- Bundled third-party notices preserved in-place:
  - [`rust/crates/mystify-core/src/playplay/data/NOTICE.md`](rust/crates/mystify-core/src/playplay/data/NOTICE.md) (CC BY-NC-SA 4.0, non-commercial)
  - [`rust/crates/mystify-core/src/readings/data/NOTICE.md`](rust/crates/mystify-core/src/readings/data/NOTICE.md)
  - [`rust/crates/mystify-core/src/cast/NOTICE.md`](rust/crates/mystify-core/src/cast/NOTICE.md)

Mystify is an unofficial client and is not affiliated with, endorsed by, or sponsored by Spotify AB.
