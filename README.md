# RetroWin 32

RetroWin 32 is an Android ARM32 launcher project for organising and, over time, running classic Windows PC games.

> **Development status:** The dark launcher, folder picker, recursive EXE discovery, searchable game library, architecture filters, and validated Windows PE architecture detection are implemented. The pinned Box86 engine is built for Android ARM32 and packaged in CI. The library labels 32-bit x86 and 64-bit x64 executables separately. **Windows game execution is not ready yet:** a compatible 32-bit x86 Wine runtime, its Linux userspace dependencies, and graphics/audio integration are still required.

## Current target

- Android devices using 32-bit ARM (`armeabi-v7a`).
- Android 6.0 (API 23) and newer.
- Dark gaming launcher and local game library.
- User-selected game folders through Android's Storage Access Framework.
- Recursive discovery of Windows `.exe` files through Android's Storage Access Framework.
- Validated PE-header inspection to identify x86 (32-bit), x64 (64-bit), Windows ARM and unknown/corrupt files.
- Searchable game library with filters for x86 games and other executable architectures.
- Box86 ARM32 engine, with a NEON dynamic-recompiler build and an interpreter fallback.

## Build

GitHub Actions pins and builds upstream Box86 for Android ARM32, packages both variants in the APK, then verifies the native ABI and bundled runtime assets.

The APK contains:
- `lib/armeabi-v7a/libretrowin.so` (RetroWin JNI bridge).
- `assets/runtime/box86-neon` (ARMv7 + NEON dynamic recompiler).
- `assets/runtime/box86-interpreter` (ARMv7 interpreter fallback).
- The upstream Box86 MIT license and build revision.

To build locally with Android SDK, NDK 27.2.12479018, CMake 3.22.1 and JDK 17, first build Box86 as documented in [runtime/README.md](runtime/README.md), then run:

```bash
gradle clean assembleDebug
```

APK output:

```
app/build/outputs/apk/debug/app-debug.apk
```

## Important compatibility boundary

Box86 translates x86 **Linux ELF** programs; it is not a Windows `.exe` loader. Wine supplies Windows API compatibility and must itself run as a 32-bit x86 Linux program through Box86. A graphics and audio path is also required for games. The app therefore reports Box86 startup readiness separately and does not advertise an EXE as playable until Wine is integrated and tested.

## Roadmap

1. **Launcher foundation:** ARM32 APK, folder picker, EXE scanner, searchable library and architecture filters.
2. **PE validation:** isolated PE32/PE32+ inspection with JVM unit tests for valid, unsupported and malformed executable headers.
2. **Box86 foundation:** pinned upstream ARM32 Android builds, NEON and interpreter variants, APK packaging and startup smoke check.
3. **Wine runtime:** integrate a compatible 32-bit x86 Wine build and a controlled Linux userspace/runtime layout.
4. **Graphics and audio:** investigate legacy DirectX-to-OpenGL ES translation and audio output.
5. **Controls and compatibility:** touchscreen mapping, then title-by-title tests starting with Half-Life and Counter-Strike 1.6.

Game compatibility varies by Android version, CPU features, GPU driver, and game build. No Windows game is marked as working until tested on physical ARM32 hardware. Users must supply their own legally obtained game files.

## Third-party components

- [Box86](https://github.com/ptitSeb/box86) — MIT license; source revision is pinned in `runtime/box86.commit`.
- Wine is not bundled yet; its license and source revision will be documented when integrated.

## Project license

A top-level project license has not been selected yet. Third-party components retain their upstream licenses.
