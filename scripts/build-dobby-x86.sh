#!/usr/bin/env bash
# Build Dobby libdobby.a for x86 + x86_64 from official source.
# The vendored prebuilts only cover arm64-v8a/armeabi-v7a; Dobby
# itself supports X86/X86-64. Pinned commit, Apache-2.0.
set -euo pipefail
DOBBY_COMMIT=f9e88eb62d58eeacf160d3373ed07dea7a7fee03 # upstream "Fixup x64 arch build"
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
# Upstream x64 Android build is broken as-is: CMakeLists compiles
# every arch's closure trampoline (arm64 .asm fails on x64) and
# os_arch_features.h uses OSMemory without including platform.h.
# Patch the throwaway clone, x86_64 sources only.
sed -i '/ClosureTrampolineBridge\/arm\//d; /ClosureTrampolineBridge\/arm64\//d; /ClosureTrampolineBridge\/x86\//d; /Trampoline\/trampoline_arm/d; /Trampoline\/trampoline_x86/d' "$WORK/Dobby/CMakeLists.txt"
sed -i 's|#include "PlatformUnifiedInterface/platform.h"|#include "PlatformUnifiedInterface/platform.h"\n#include "source/PlatformUnifiedInterface/platform.h"|' "$WORK/Dobby/common/os_arch_features.h" || true
grep -q OSMemory "$WORK/Dobby/source/PlatformUnifiedInterface/platform.h"
# Circular include leaves OSMemory undeclared in os_arch_features.h;
# that android helper is not needed for the static lib.
python3 - "$WORK/Dobby/common/os_arch_features.h" <<'EOF'
import pathlib, re, sys
f = pathlib.Path(sys.argv[1]); s = f.read_text()
s = re.sub(r"inline void make_memory_readable.*?\n}\n", "inline void make_memory_readable(void *, size_t) {}\n", s, flags=re.S)
f.write_text(s)
EOF
# Refactor renames not applied to Linux/x64 paths upstream.
grep -rl 'load_address' "$WORK/Dobby/source" "$WORK/Dobby/builtin-plugin" | xargs sed -i 's/\.load_address/.base/g'
sed -i 's/a\.start < b\.start/a.start() < b.start()/' "$WORK/Dobby/source/Backend/UserMode/PlatformUtil/Linux/ProcessRuntime.cc"
sed -i "/core.arch.Cpu.h/d" "$WORK/Dobby/source/Backend/UserMode/ExecMemory/code-patch-tool-posix.cc"
# .asm needs C preprocessing (#if/#define); CMake only does that for .S
for f in "$WORK"/Dobby/source/TrampolineBridge/ClosureTrampolineBridge/x64/*.asm; do mv "$f" "${f%.asm}.S"; done
sed -i 's|closure_bridge_x64.asm|closure_bridge_x64.S|; s|closure_trampoline_x64.asm|closure_trampoline_x64.S|' "$WORK/Dobby/CMakeLists.txt"
for ABI in x86_64; do # x86 (32-bit) broken upstream: registers-x86.h includes missing core/arch/Cpu.h
  # Args mirror upstream scripts/platform_builder.py Android builder;
  # the NDK toolchain file alone misses Dobby's arch defines.
  cmake -S "$WORK/Dobby" -B "$WORK/build-$ABI" \
    -DCMAKE_SYSTEM_NAME=Android -DCMAKE_ANDROID_NDK="$NDK" \
    -DCMAKE_ANDROID_ARCH_ABI="$ABI" -DCMAKE_SYSTEM_VERSION=21 -DCMAKE_SYSTEM_PROCESSOR="$ABI" \
    -DCMAKE_C_COMPILER="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/clang" \
    -DCMAKE_CXX_COMPILER="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/clang++" \
    -DCMAKE_BUILD_TYPE=Release \
    > "$WORK/cmake-$ABI.log" 2>&1 || { cat "$WORK/cmake-$ABI.log"; exit 1; }
  cmake --build "$WORK/build-$ABI" -j"$(nproc)" \
    > "$WORK/build-$ABI.log" 2>&1 || { cat "$WORK/build-$ABI.log"; exit 1; }
  LIB=$(find "$WORK/build-$ABI" -name libdobby.a | head -n 1)
  [ -n "$LIB" ] || { echo "libdobby.a not produced for $ABI"; cat "$WORK/build-$ABI.log"; exit 1; }
  mkdir -p "$ROOT/Bcore/src/main/cpp/Dobby/$ABI"
  cp "$LIB" "$ROOT/Bcore/src/main/cpp/Dobby/$ABI/libdobby.a"
  echo "dobby $ABI: $(stat -c%s "$LIB") bytes"
done
