#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OUT_DIR="${OUT_DIR:-$SCRIPT_DIR/../app/src/main/jniLibs}"
PROFILE="${PROFILE:-release}"
MIN_API="${MIN_API:-26}"

if [[ $# -gt 0 ]]; then
  ABIS=("$@")
else
  ABIS=(arm64-v8a x86_64)
fi

if [[ -z "${ANDROID_NDK_HOME:-}" ]]; then
  SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"
  if [[ -d "$SDK_ROOT/ndk" ]]; then
    LATEST_NDK="$(ls -1 "$SDK_ROOT/ndk" | sort -V | tail -n 1)"
    export ANDROID_NDK_HOME="$SDK_ROOT/ndk/$LATEST_NDK"
  fi
fi

if [[ -z "${ANDROID_NDK_HOME:-}" || ! -d "$ANDROID_NDK_HOME" ]]; then
  echo "error: ANDROID_NDK_HOME not set and no NDK found under ANDROID_HOME/ndk" >&2
  exit 1
fi

echo "Using ANDROID_NDK_HOME=$ANDROID_NDK_HOME"
echo "Building ABIs: ${ABIS[*]} (profile=$PROFILE, api=$MIN_API) -> $OUT_DIR"

mkdir -p "$OUT_DIR"
CARGO_NDK_ARGS=()
for abi in "${ABIS[@]}"; do
  CARGO_NDK_ARGS+=(-t "$abi")
done

BUILD_FLAGS=()
if [[ "$PROFILE" == "release" ]]; then
  BUILD_FLAGS+=(--release)
elif [[ "$PROFILE" != "debug" && "$PROFILE" != "dev" ]]; then
  BUILD_FLAGS+=(--profile "$PROFILE")
fi

cd "$SCRIPT_DIR"
cargo ndk \
  --platform "$MIN_API" \
  "${CARGO_NDK_ARGS[@]}" \
  -o "$OUT_DIR" \
  build \
  "${BUILD_FLAGS[@]}" \
  -p mystify-android

ls -lh "$OUT_DIR"/*/libmystify_android.so
