# RetroWin 32

RetroWin 32 is an Android ARM32 launcher project for organising and running classic Windows PC games.

> **Development status:** The launcher, searchable game library, validated PE inspection, and Android ARM32 Box86 runtime are implemented. CI also builds a separate Debian Bookworm i386 Wine32 rootfs containing Wine's Linux dependencies and built-in Windows DLLs. The app can import that ZIP into private storage and test wine --version through Box86. **Game execution is still experimental:** graphics, audio, input and physical-device compatibility must be completed and tested before games are advertised as playable.

## Current target

- Android devices using 32-bit ARM (armeabi-v7a).
- Android 6.0 (API 23) and newer.
- Dark gaming launcher and local game library.
- User-selected game folders through Android's Storage Access Framework.
- Recursive discovery of Windows EXE files.
- Validated PE-header inspection for x86, x64, Windows ARM and unknown/corrupt files.
- Searchable library with architecture filters.
- Box86 ARM32 engine with NEON dynamic-recompiler and interpreter variants.
- Optional Debian Bookworm Wine 8 i386 rootfs, including glibc, Linux dependencies, Wine Unix modules and built-in Windows DLLs.
- In-app ZIP import with path-traversal protection, ELF32/i386 validation and a SHA-256 check for the Wine loader.
- Device-side Wine startup smoke test through Box86 using a private Wine prefix and app-private HOME/TMP directories.

## Build

GitHub Actions builds Box86 for Android ARM32, builds and tests the Debian Wine32 rootfs, runs JVM unit tests, builds the APK and uploads two separate artifacts.

The APK contains the RetroWin JNI bridge and both Box86 variants. The Wine32 rootfs is deliberately delivered separately because it is much larger than the launcher.

To build locally with Android SDK, NDK 27.2.12479018, CMake 3.22.1 and JDK 17, build Box86 as documented in runtime/README.md, then run:

```bash
gradle clean testDebugUnitTest assembleDebug
```

## Installing Wine32

Download both artifacts from the same successful GitHub Actions run:

- retrowin-32-armv7-debug — the Android APK.
- retrowin-wine32-rootfs — the Debian i386 Wine runtime ZIP and SHA-256 file.

Install the APK, tap **Import Wine32 Rootfs**, and choose the ZIP. Then tap **Test Wine Through Box86**. The app checks the Wine ELF architecture, glibc loader, built-in DLLs and loader checksum before importing; it only reports a Wine test pass when wine --version exits successfully on the device.

The rootfs contains Debian's Wine built-in DLLs, including kernel32.dll and ntdll.dll. It does not include Microsoft proprietary redistributables. This milestone tests Wine's command-line startup only; it does not provide the Android graphics, audio or touch-input bridge required by games.

## Important compatibility boundary

Box86 translates x86 Linux ELF programs; it is not a Windows EXE loader. Wine supplies Windows API compatibility and must itself run as a 32-bit x86 Linux program through Box86. The app does not advertise discovered EXEs as playable until Wine startup, graphics, audio and input have been verified on physical ARM32 hardware.

## Roadmap

1. Launcher foundation: ARM32 APK, folder picker, EXE scanner, searchable library and architecture filters.
2. PE validation: isolated PE32/PE32+ inspection and JVM tests.
3. Box86 foundation: pinned ARM32 Android builds, NEON and interpreter variants.
4. Wine runtime: Debian i386 rootfs artifact, app-private ZIP installer, DLL checks and Box86/Wine smoke test.
5. Graphics and audio: connect Wine windowing and DirectDraw/Direct3D to Android surfaces and OpenGL ES; add sound.
6. Controls and compatibility: touchscreen mapping, then tests starting with Half-Life and Counter-Strike 1.6.

Game compatibility varies by Android version, CPU features, GPU driver and game build. No Windows game is marked as working until tested on physical ARM32 hardware. Users must supply their own legally obtained game files.

## Third-party components

- Box86 — MIT license; source revision is pinned in runtime/box86.commit.
- Wine is packaged from Debian Bookworm's i386 wine32 and libwine packages. Debian package metadata: https://packages.debian.org/bookworm/i386/wine32 and https://packages.debian.org/bookworm/i386/libwine. Package copyright and license notices are retained inside the rootfs.

## Project license

A top-level project license has not been selected yet. Third-party components retain their upstream licenses.
