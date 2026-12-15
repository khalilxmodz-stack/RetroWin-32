# Box86 and Wine32 Android ARM32 runtime

RetroWin builds upstream Box86 for Android's `armeabi-v7a` ABI using the Android NDK and packages a Debian Bookworm i386 Wine rootfs separately.

## Box86

- `box86-neon`: ARM dynamic-recompiler build for ARMv7 CPUs exposing NEON.
- `box86-interpreter`: interpreter-only build for ARMv7 CPUs without NEON.
- `BOX86-LICENSE.txt`: upstream MIT license.
- `BOX86-BUILD.txt`: pinned source revision and build configuration.

The source revision is pinned in `box86.commit`. CI checks out that exact revision and passes it to `build-box86-android.sh`.

## Wine32 rootfs

CI builds a separate Debian 12 Bookworm i386 userspace archive with:

- `wine32:i386`, `wine32-preloader:i386` and `libwine:i386` (Wine's 32-bit x86 loader, required prelinked Wine preloader, Unix modules and built-in Windows DLLs).
- The i386 glibc loader and i386 Linux library dependencies selected by APT.
- Wine's X11 graphics modules: `i386-unix/winex11.so` and `i386-windows/winex11.drv`.
- The 32-bit Windows `zlib1.dll` required by Wine's i386 `user32.dll`, copied from Debian's i686 MinGW runtime.
- `fonts-wine` and Debian copyright/license notices.
- A manifest with package versions and SHA-256 digests of both the Wine loader and its required preloader.

Run the builder inside a Debian Bookworm container:

~~~bash
docker run --rm \
  -v "$PWD/runtime:/workspace/runtime" \
  debian:bookworm-slim \
  bash /workspace/runtime/build-wine32-rootfs.sh /workspace/runtime/retrowin-wine32-rootfs.zip
~~~

The script resolves packages from Debian's signed APT repositories, extracts the i386 packages without installing them onto Android, dereferences in-root symlinks so the app can safely import a ZIP, checks the Wine ELF machine type and verifies the Wine X11 modules. It also runs a `wine --version` smoke test on the x86-64 CI host through the packaged i386 loader.

## Running Windows programs

Wine is started as a 32-bit x86 Linux process through Box86. The app configures:

- `BOX86_LD_LIBRARY_PATH` and `BOX86_PATH` for the rootfs.
- `WINEDLLPATH=/usr/lib/i386-linux-gnu/wine`; Wine selects `i386-windows` for PE builtins and `i386-unix` for Unix modules below this base directory.
- `WINESERVER=/usr/lib/wine/wineserver32` to force Debian's 32-bit i386 server.
- A private `WINEPREFIX` with `WINEARCH=win32`.
- The Windows `zlib1.dll` helper is copied into `WINEPREFIX/drive_c/windows/system32` so PE imports can resolve it.
- App-private `HOME`, `TMPDIR` and `XDG_CACHE_HOME`.
- `DISPLAY=127.0.0.1:1` by default, targeting the local Termux:X11 bridge.
- Audio driver and DirectSound overrides set to disabled.

The launched EXE's containing directory is passed as the Linux working directory. The process output is redirected to an app-private log file. Only PE32/x86 Windows files are accepted.

## Android X11 display

Wine uses its X11 graphics driver. RetroWin does not bundle an Android-native X server; the documented Android setup uses Termux:X11, which requires Android 7+ and both its Android app and Termux companion package. In Termux, start `termux-x11 :0`, then bridge the local TCP port to `$TMPDIR/.X11-unix/X0` with `socat` bound only to `127.0.0.1`. The app checks the local display port before launching and can import an optional Xauthority file.

The app includes `assets/samples/retrowin-2d-smoke.exe`, generated in CI from `tests/windows/retrowin_2d_smoke.c`. The sample creates a GDI window and draws text and shapes; CI runs it under Wine/Xvfb and the app can run it against the device's Termux:X11 server.

## Audio policy

**This project intentionally has no sound.** Audio output, music, sound effects and audio-device support are not implemented and will not be added. Wine audio drivers and DirectSound are disabled for games launched by RetroWin.
