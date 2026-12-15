# ARM32 Windows Game Runtime Plan

RetroWin targets Android's 32-bit ARM ABI (`armeabi-v7a`) and 32-bit x86 Windows PE32 games.

## Current components

- Android UI and SAF storage: Java + AndroidX DocumentFile.
- JNI bridge: C++.
- Box86: pinned upstream revision, with NEON dynamic-recompiler and interpreter-only ARMv7 builds.
- Wine32: Debian Bookworm i386 rootfs with glibc loader, the required prelinked `wine-preloader`, Wine modules, built-in Windows DLLs and X11 graphics driver files.
- PE32 validation: only Intel x86 Windows images are eligible for launching.
- Game folder import: copies the complete user-selected directory tree into private storage, limits size/depth/file count, checks path traversal and Windows case-insensitive filename collisions, and preserves nested EXE paths.
- Wine execution: launches Box86 -> Wine -> PE32 EXE with the EXE's parent as the working directory, a private win32 prefix, app-private HOME/TMPDIR, DLL search path, DISPLAY, disabled audio drivers and log redirection.
- Process monitoring: tracks the active launcher process, displays exit status and log path, and offers a Stop action.

## Graphics design

- The current Android-facing graphics route is Wine's X11 backend: `winex11.drv` plus `winex11.so`.
- Termux:X11 (Android 7+, its Android app plus Termux companion package) provides the Android-side X server. A loopback-only `socat` TCP listener forwards `127.0.0.1:6001` to Termux's X11 Unix socket. RetroWin sets `DISPLAY=127.0.0.1:1` and verifies the display socket before launching.
- Optional Xauthority import is available when the selected X server requires an authorization cookie.
- `tests/windows/retrowin_2d_smoke.c` creates a real Win32 GDI window, draws text and shapes, then writes a marker before closing.
- CI compiles this EXE and runs it against the bundled Wine32 rootfs under Xvfb. This verifies Wine/X11/GDI on the CI Linux host. Physical Android + Box86 + Termux:X11 still requires manual device verification.

## Compatibility boundary and known limitations

Box86 translates x86 Linux ELF programs; it does not load Windows PE files. Wine provides the Windows API compatibility layer and is itself a 32-bit x86 Linux process that runs through Box86. Debian's x86 Linux userspace is not the same as Android's Bionic userspace, so the runtime is device-dependent and must be tested on actual ARM32 hardware.

- The in-app 2D test checks a simple GDI/X11 window, not DirectDraw, Direct3D, GPU acceleration or every Win32 API.
- Touch-to-mouse/keyboard/gamepad mapping is not implemented yet.
- 3D graphics and game compatibility are not guaranteed.
- Only Windows PE32/i386 executables are supported by the current launch route.
- **Audio is permanently out of scope for this project.** No sound output, music, sound effects or audio integration will be implemented; Wine audio drivers and DirectSound are disabled.

## Next technical milestones

1. Verify the device Wine startup check and 2D GDI test on multiple physical ARM32 devices.
2. Add touch-to-mouse and keyboard mapping suitable for desktop-style game windows.
3. Improve window sizing, focus handling and orientation behavior for X11 windows.
4. Profile 2D game compatibility and stability before attempting DirectDraw/Direct3D titles.
5. Test individual games and document exact working configurations.

Do not describe a game as confirmed playable until it has been launched and exercised on physical 32-bit ARM Android hardware.
