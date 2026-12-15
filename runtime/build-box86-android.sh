#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 2 ]]; then
  echo "Usage: $0 <box86-source-dir> <output-runtime-dir>" >&2
  exit 2
fi

BOX86_SOURCE="$(cd "$1" && pwd)"
OUTPUT_DIR="$2"
ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-}"
BUILD_JOBS="${BUILD_JOBS:-2}"
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
EXPECTED_COMMIT="$(tr -d '[:space:]' < "$(dirname "$0")/box86.commit")"
ACTUAL_COMMIT="$(git -C "$BOX86_SOURCE" rev-parse HEAD)"

if [[ -z "$ANDROID_NDK_HOME" || ! -f "$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" ]]; then
  echo "ANDROID_NDK_HOME must point to a valid Android NDK installation." >&2
  exit 1
fi

if [[ "$ACTUAL_COMMIT" != "$EXPECTED_COMMIT" ]]; then
  echo "Box86 source mismatch: expected $EXPECTED_COMMIT, got $ACTUAL_COMMIT" >&2
  exit 1
fi

# Bionic only added clog/clogf/cpow/cpowf in API 26. RetroWin targets API 23,
# so inject local compatibility implementations into Box86's libm wrapper
# translation unit. Keeping this scoped to wrappedlibm.c avoids changing
# symbols or behavior in the rest of the pinned upstream source.
WRAPPED_MATH="$BOX86_SOURCE/src/wrapped/wrappedlibm.c"
COMPLEX_COMPAT="$SCRIPT_DIR/android_complex_math_compat.h"
if [[ ! -f "$WRAPPED_MATH" || ! -f "$COMPLEX_COMPAT" ]]; then
  echo "Box86 wrapped libm source or RetroWin complex compatibility header is missing." >&2
  exit 1
fi
if ! grep -Fq 'retrowin_android_complex_math_compat.h' "$WRAPPED_MATH"; then
  sed -i '/#include <complex.h>/a #include "retrowin_android_complex_math_compat.h"' "$WRAPPED_MATH"
fi
cp "$COMPLEX_COMPAT" "$BOX86_SOURCE/src/wrapped/retrowin_android_complex_math_compat.h"

# Upstream's Android executable block links dynarec unconditionally, even
# when ARM_DYNAREC=OFF. The interpreter-only variant has no dynarec target,
# so let the later ARM_DYNAREC conditional choose the correct engine library.
python3 - "$BOX86_SOURCE/CMakeLists.txt" <<'PY'
from pathlib import Path
import sys

cmake_file = Path(sys.argv[1])
source = cmake_file.read_text()
old = """add_executable(${BOX86} ${ELFLOADER_SRC} ${WRAPPEDS} "${BOX86_ROOT}/src/git_head.h")
add_dependencies(${BOX86} WRAPPERS)
add_dependencies(${BOX86} PRINTER)
if(ANDROID)
    if(TERMUX)
    target_link_libraries(${BOX86} dynarec interpreter m dl android-complex-math android-sysv-semaphore android-spawn )
    else()
    target_link_libraries(${BOX86} dynarec interpreter m dl)
    endif()
    target_link_libraries(${BOX86} c m dl)
"""
new = """add_executable(${BOX86} ${ELFLOADER_SRC} ${WRAPPEDS} "${BOX86_ROOT}/src/git_head.h")
add_dependencies(${BOX86} WRAPPERS)
add_dependencies(${BOX86} PRINTER)
if(ANDROID)
    if(TERMUX)
    target_link_libraries(${BOX86} dynarec interpreter m dl android-complex-math android-sysv-semaphore android-spawn )
    else()
    target_link_libraries(${BOX86} m dl)
    endif()
    target_link_libraries(${BOX86} c m dl)
"""
if old not in source:
    raise SystemExit("Could not locate the upstream Android executable link block")
cmake_file.write_text(source.replace(old, new, 1))
PY

mkdir -p "$OUTPUT_DIR"
OUTPUT_DIR="$(cd "$OUTPUT_DIR" && pwd)"
BUILD_ROOT="$(mktemp -d)"
trap 'rm -rf "$BUILD_ROOT"' EXIT

LLVM_BIN="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
READELF="$LLVM_BIN/llvm-readelf"
STRIP="$LLVM_BIN/llvm-strip"

if [[ ! -x "$READELF" || ! -x "$STRIP" ]]; then
  echo "Android NDK LLVM tools were not found under $LLVM_BIN" >&2
  exit 1
fi

build_variant() {
  local variant="$1"
  local dynarec="$2"
  local common_flags="-marm -march=armv7-a -mfloat-abi=softfp"
  # The forced compatibility header enables _GNU_SOURCE before including NDK headers.
  local c_flags="$common_flags -include $SCRIPT_DIR/android_bionic_compat.h"
  local asm_flags="$common_flags"

  if [[ "$dynarec" == "ON" ]]; then
    c_flags="$c_flags -mfpu=neon"
    asm_flags="$asm_flags -mfpu=neon"
  fi
  # Android Bionic exposes the C99 isinf/isnan functions, not the glibc
  # isinff/isnanf spellings used by some upstream Box86 source files.

  local build_dir="$BUILD_ROOT/$variant"

  echo "Configuring Box86 variant: $variant (ARM_DYNAREC=$dynarec)"
  cmake -S "$BOX86_SOURCE" -B "$build_dir" \
    -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI=armeabi-v7a \
    -DANDROID_PLATFORM=android-23 \
    -DANDROID=ON \
    -DARM_DYNAREC="$dynarec" \
    -DNO_LIB_INSTALL=ON \
    -DNO_CONF_INSTALL=ON \
    -DNOLOADADDR=ON \
    -DCMAKE_BUILD_TYPE=Release \
    -DCMAKE_C_FLAGS="$c_flags" \
    -DCMAKE_ASM_FLAGS="$asm_flags"

  # Box86's generated git_head.h queries git from the out-of-tree build dir.
  # Point git at the pinned source checkout so the version header is reliable.
  GIT_DIR="$BOX86_SOURCE/.git" cmake --build "$build_dir" --parallel "$BUILD_JOBS"

  local binary="$build_dir/box86"
  if [[ ! -s "$binary" ]]; then
    echo "Box86 build did not produce $binary" >&2
    exit 1
  fi

  "$STRIP" --strip-unneeded "$binary"
  "$READELF" -h "$binary" > "$BUILD_ROOT/$variant.elf-header.txt"

  grep -Eq 'Class:[[:space:]]+ELF32' "$BUILD_ROOT/$variant.elf-header.txt"
  grep -Eq 'Machine:[[:space:]]+ARM' "$BUILD_ROOT/$variant.elf-header.txt"

  cp "$binary" "$OUTPUT_DIR/box86-$variant"
  chmod 755 "$OUTPUT_DIR/box86-$variant"
  echo "Verified ARM32 Box86 binary: $OUTPUT_DIR/box86-$variant"
}

# The NEON build uses the ARM dynamic recompiler for supported ARMv7 CPUs.
# The interpreter build remains available for ARMv7 devices without NEON.
build_variant "neon" "ON"
build_variant "interpreter" "OFF"

cp "$BOX86_SOURCE/LICENSE" "$OUTPUT_DIR/BOX86-LICENSE.txt"
cat > "$OUTPUT_DIR/BOX86-BUILD.txt" <<EOF
Project: ptitSeb/box86
Commit: $EXPECTED_COMMIT
Host ABI: armeabi-v7a
Minimum Android API: 23
Variants:
  box86-neon         ARM dynamic recompiler; requires NEON-capable ARMv7 CPU
  box86-interpreter  portable interpreter build; slower, no NEON dynarec
Both variants are Android NDK builds and are not Windows EXE loaders by themselves.
Wine (32-bit x86) is still required to provide Windows APIs.
EOF
