#!/usr/bin/env bash
set -euo pipefail

OUTPUT_ZIP="${1:-/workspace/runtime/retrowin-wine32-rootfs.zip}"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

export DEBIAN_FRONTEND=noninteractive

echo "[Wine32] Preparing Debian Bookworm i386 package resolver"
apt-get update
apt-get install -y --no-install-recommends ca-certificates python3 binutils unzip
dpkg --add-architecture i386
apt-get update
apt-get clean

echo "[Wine32] Downloading Wine32 and its complete i386 dependency closure"
apt-get install -y --no-install-recommends --download-only wine32:i386 wine32-preloader:i386 fonts-wine

EXTRACTED="$WORK/extracted"
ROOTFS="$WORK/rootfs"
mkdir -p "$EXTRACTED" "$ROOTFS" "$(dirname "$OUTPUT_ZIP")"

# Avoid Bash's nounset edge case for an empty array when nullglob is enabled.
# Read package paths as NUL-delimited records so spaces and unusual names are safe.
if ! find /var/cache/apt/archives -maxdepth 1 -type f -name '*.deb' -print -quit | grep -q .; then
  echo "APT did not download any Debian packages for Wine32." >&2
  exit 1
fi

DEB_COUNT="$(find /var/cache/apt/archives -maxdepth 1 -type f -name '*.deb' | wc -l)"
echo "[Wine32] Extracting $DEB_COUNT downloaded Debian packages"
while IFS= read -r -d '' package; do
  echo "[Wine32] Extracting $(basename "$package")"
  dpkg-deb -x "$package" "$EXTRACTED"
done < <(find /var/cache/apt/archives -maxdepth 1 -type f -name '*.deb' -print0 | sort -z)

# Keep package symlinks while assembling the rootfs. The ZIP packager resolves
# valid links inside this rootfs and skips dangling optional configuration links.
cp -a "$EXTRACTED/." "$ROOTFS/"

# Debian's Wine loader resolves its i386 Unix modules relative to /lib.
# Keep the package's real files in /usr/lib and provide the matching /lib alias.
mkdir -p "$ROOTFS/lib/i386-linux-gnu"
if [[ ! -e "$ROOTFS/lib/i386-linux-gnu/wine/i386-unix/ntdll.so" ]]; then
  rm -rf "$ROOTFS/lib/i386-linux-gnu/wine"
  ln -s ../../usr/lib/i386-linux-gnu/wine "$ROOTFS/lib/i386-linux-gnu/wine"
fi
test -s "$ROOTFS/lib/i386-linux-gnu/wine/i386-unix/ntdll.so"

WINE="$ROOTFS/usr/lib/wine/wine"
PRELOADER="$ROOTFS/usr/lib/wine/wine-preloader"
WINE_SERVER="$ROOTFS/usr/lib/wine/wineserver32"
LOADER="$ROOTFS/lib/ld-linux.so.2"
UNIX_DLLS="$ROOTFS/usr/lib/i386-linux-gnu/wine/i386-unix"
WINE_DLL_ROOT="$ROOTFS/usr/lib/i386-linux-gnu/wine"
WINDOWS_DLLS="$WINE_DLL_ROOT/i386-windows"
MINGW_ZLIB="$ROOTFS/usr/i686-w64-mingw32/lib/zlib1.dll"

# Wine's i386 user32.dll imports the 32-bit Windows zlib runtime. Debian places
# that PE DLL under the i686 MinGW triplet, not in Wine's builtin DLL folder.
if [[ ! -s "$MINGW_ZLIB" ]]; then
  echo "The i686 Windows zlib1.dll dependency is missing from libz-mingw-w64." >&2
  exit 1
fi
# Wine resolves this imported helper directly from WINEDLLPATH (the Wine
# architecture root), rather than the nested i386-windows builtin directory.
install -m 0644 "$MINGW_ZLIB" "$WINE_DLL_ROOT/zlib1.dll"
objdump -f "$WINE_DLL_ROOT/zlib1.dll" | grep -Eq 'architecture: i386'

test -s "$WINE"
test -s "$PRELOADER"
test -s "$WINE_SERVER"
test -s "$LOADER"
test -s "$UNIX_DLLS/ntdll.so"
test -s "$UNIX_DLLS/winex11.so"
test -s "$WINDOWS_DLLS/ntdll.dll"
test -s "$WINDOWS_DLLS/winex11.drv"
test -s "$WINDOWS_DLLS/kernel32.dll"
test -s "$WINDOWS_DLLS/user32.dll"
test -s "$WINE_DLL_ROOT/zlib1.dll"

readelf -h "$WINE" | grep -Eq 'Class:[[:space:]]+ELF32'
readelf -h "$WINE" | grep -Eq 'Machine:[[:space:]]+Intel 80386'
readelf -h "$PRELOADER" | grep -Eq 'Class:[[:space:]]+ELF32'
readelf -h "$PRELOADER" | grep -Eq 'Machine:[[:space:]]+Intel 80386'
readelf -h "$WINE_SERVER" | grep -Eq 'Class:[[:space:]]+ELF32'
readelf -h "$WINE_SERVER" | grep -Eq 'Machine:[[:space:]]+Intel 80386'

WINE_DEB="$(find /var/cache/apt/archives -maxdepth 1 -name 'wine32_*_i386.deb' -print -quit)"
LIBWINE_DEB="$(find /var/cache/apt/archives -maxdepth 1 -name 'libwine_*_i386.deb' -print -quit)"
if [[ -z "$WINE_DEB" || -z "$LIBWINE_DEB" ]]; then
  echo "Wine32 or libwine i386 Debian package was not downloaded." >&2
  exit 1
fi
WINE_VERSION="$(dpkg-deb -f "$WINE_DEB" Version)"
LIBWINE_VERSION="$(dpkg-deb -f "$LIBWINE_DEB" Version)"
WINE_SHA256="$(sha256sum "$WINE" | awk '{print $1}')"
PRELOADER_SHA256="$(sha256sum "$PRELOADER" | awk '{print $1}')"
WINE_SERVER_SHA256="$(sha256sum "$WINE_SERVER" | awk '{print $1}')"
WINE_ZLIB_SHA256="$(sha256sum "$WINE_DLL_ROOT/zlib1.dll" | awk '{print $1}')"

cat > "$ROOTFS/RETROWIN_WINE32_ROOTFS.txt" <<EOF
format=retrowin-wine32-rootfs-v1
distribution=Debian 12 Bookworm
architecture=i386
wine_package_version=$WINE_VERSION
libwine_package_version=$LIBWINE_VERSION
wine_binary=usr/lib/wine/wine
wine_binary_sha256=$WINE_SHA256
wine_preloader=usr/lib/wine/wine-preloader
wine_preloader_sha256=$PRELOADER_SHA256
wine_server=usr/lib/wine/wineserver32
wine_server_sha256=$WINE_SERVER_SHA256
wine_zlib=usr/lib/i386-linux-gnu/wine/zlib1.dll
wine_zlib_sha256=$WINE_ZLIB_SHA256
EOF

echo "[Wine32] Running native x86-64 host smoke test through the bundled i386 loader"
LIB_PATH="$ROOTFS/lib/i386-linux-gnu:$ROOTFS/usr/lib/i386-linux-gnu:$UNIX_DLLS:$ROOTFS/usr/lib/wine"
set +e
WINE_OUTPUT="$("$LOADER" --library-path "$LIB_PATH" "$WINE" --version 2>&1)"
WINE_EXIT=$?
set -e
printf '%s\n' "$WINE_OUTPUT"
if [[ $WINE_EXIT -ne 0 ]] || ! grep -qi 'wine' <<<"$WINE_OUTPUT"; then
  echo "The extracted Wine32 loader did not pass its Linux host smoke test." >&2
  exit 1
fi

python3 "$(dirname "$0")/package-wine32-rootfs.py" "$ROOTFS" "$OUTPUT_ZIP"
unzip -t "$OUTPUT_ZIP" >/dev/null
sha256sum "$OUTPUT_ZIP" > "$OUTPUT_ZIP.sha256"
echo "[Wine32] Created $OUTPUT_ZIP"
du -h "$OUTPUT_ZIP"
