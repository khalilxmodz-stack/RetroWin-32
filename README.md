# RetroWin 32

RetroWin 32 is an Android ARM32 launcher project for organising classic Windows PC games.

> **Development status:** Early foundation. The Android launcher and recursive EXE discovery are implemented. The Windows compatibility runtime is **not integrated yet**, so this build does not launch Windows games.

## Current target

- Android devices using 32-bit ARM ( `armeabi-v7a` ).
- Android 6.0 (API 23) and newer.
- A dark, gaming-focused library interface.
- User-selected game folders through Android's Storage Access Framework.
- Recursive discovery of `.exe` files and a local game list.
- Native ARM32 bridge and CI packaging check.

## Build

The GitHub Actions workflow builds a debug APK and verifies that it contains:

```
lib/armeabi-v7a/libretrowin.so
```

To build locally with Android SDK, NDK 27.2.12479018, CMake 3.22.1 and JDK 17:

```bash
gradle clean assembleDebug
```

APK output:

```
app/build/outputs/apk/debug/app-debug.apk
```

## Current limitations

- Finding an EXE does not mean that it is runnable on Android.
- Wine, Box86, x86 instruction translation, DirectX compatibility and game input/runtime integration are not bundled yet.
- Game compatibility will be tested title by title; no game is advertised as working until it is verified on a physical ARM32 device.
- Users must supply their own legally obtained game files.

## Roadmap

1. **Launcher foundation:** ARM32-only APK, folder picker, EXE scanner and game library.
2. **Runtime foundation:** build and package a compatible ARM32 Wine/Box86 stack.
3. **Graphics and audio:** investigate legacy DirectX-to-OpenGL ES paths and audio support.
4. **Controls:** configurable touchscreen mapping and external controller support.
5. **Compatibility testing:** begin with Half-Life and Counter-Strike 1.6, then test the GTA and Red Alert titles separately.

## License

A project license has not been selected yet. Third-party runtime components will retain their respective upstream licenses.
