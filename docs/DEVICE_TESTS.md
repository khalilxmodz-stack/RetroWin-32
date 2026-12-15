# Physical Device Test Checklist

Run this checklist on a real 32-bit ARM Android phone after installing the ARMv7 debug APK. Termux:X11 itself requires Android 7+ and both its Android app and Termux companion package. CI's Xvfb test is a Linux-host graphics test; it does not replace this device checklist.

## Launcher and game directory

- [ ] App installs and opens without a native-library error.
- [ ] Android's folder picker opens and keeps its read permission.
- [ ] EXE files in selected folders and subfolders appear in the library.
- [ ] PE32 x86 files are distinguished from x64, ARM and invalid files.
- [ ] Selecting a nested EXE copies the complete chosen game folder and preserves its relative path.
- [ ] The EXE launches with its containing directory as the working directory.
- [ ] Copy path rejects traversal, duplicate Windows names and oversized game folders.
- [ ] Game process log appears under app-private `files/logs`.
- [ ] Stop Running Game requests process termination.

## Box86 and Wine32

- [ ] APK includes Box86 NEON and interpreter assets.
- [ ] Box86 starts successfully on this physical ARM32 device.
- [ ] Import the Wine32 rootfs artifact from the same Actions run as the APK.
- [ ] Importer validates i386 ELF files, Wine loader + preloader, Wine DLLs, X11 modules and both SHA-256 digests.
- [ ] Test Wine Through Box86 returns a version on the device.

## X11 display and 2D GDI test

- [ ] Install both Termux and Termux:X11.
- [ ] Install `x11-repo`, `termux-x11-nightly` and `socat` in Termux.
- [ ] Start `termux-x11 :1` and open the Termux:X11 Android app.
- [ ] Start the TCP-to-Unix-socket bridge bound only to `127.0.0.1:6001`.
- [ ] RetroWin DISPLAY is `127.0.0.1:1` and the display check succeeds.
- [ ] If authentication is enabled, import the correct Xauthority file.
- [ ] Run Windows 2D Window Test; confirm the GDI window, text and shapes appear.
- [ ] App reports the marker-file test passed and stores a process log.

## Game compatibility

- [ ] Test one lightweight 2D Win32 game before attempting larger titles.
- [ ] Test Half-Life and Counter-Strike 1.6 separately only after the basic GUI path passes.
- [ ] Assess GTA and Red Alert variants separately; do not infer 3D compatibility from a 2D pass.
- [ ] Record Android version, device model, CPU/ABI, Wine/Box86 versions, game version, renderer and logcat output.

## Audio

- [x] Sound is intentionally unsupported and remains disabled. Do not test or report audio as a feature.
