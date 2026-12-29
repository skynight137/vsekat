#!/usr/bin/env bash
# Build Dobby libdobby.a for x86 + x86_64 from official source.
# The vendored prebuilts only cover arm64-v8a/armeabi-v7a; Dobby
# itself supports X86/X86-64. Pinned commit, Apache-2.0.
set -euo pipefail
DOBBY_COMMIT=aed1a0763d423d9490b7857dff803027c891ccad # pre-refactor; master rename broke x86 build
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
if [ -z "$NDK" ]; then
  NDK=$(find "${ANDROID_HOME:-$HOME/Android/Sdk}/ndk" -maxdepth 1 -mindepth 1 -type d | sort -V | tail -n 1)
fi
[ -n "$NDK" ] && [ -d "$NDK" ] || { echo "NDK not found" >&2; exit 1; }
echo "NDK=$NDK"
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
git clone --quiet https://github.com/jmpews/Dobby.git "$WORK/Dobby"
git -C "$WORK/Dobby" checkout --quiet "$DOBBY_COMMIT"
for ABI in x86 x86_64; do
  cmake -S "$WORK/Dobby" -B "$WORK/build-$ABI" \
    -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI="$ABI" -DANDROID_PLATFORM=android-24 \
    -DCMAKE_BUILD_TYPE=Release -DDOBBY_GENERATE_SHARED=OFF \
    > "$WORK/cmake-$ABI.log" 2>&1 || { cat "$WORK/cmake-$ABI.log"; exit 1; }
  cmake --build "$WORK/build-$ABI" -j"$(nproc)" \
    > "$WORK/build-$ABI.log" 2>&1 || { cat "$WORK/build-$ABI.log"; exit 1; }
  LIB=$(find "$WORK/build-$ABI" -name libdobby.a | head -n 1)
  [ -n "$LIB" ] || { echo "libdobby.a not produced for $ABI"; cat "$WORK/build-$ABI.log"; exit 1; }
  mkdir -p "$ROOT/Bcore/src/main/cpp/Dobby/$ABI"
  cp "$LIB" "$ROOT/Bcore/src/main/cpp/Dobby/$ABI/libdobby.a"
  echo "dobby $ABI: $(stat -c%s "$LIB") bytes"
done
