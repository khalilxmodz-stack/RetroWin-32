# ARM32 Windows Game Runtime Plan

RetroWin targets Android's 32-bit ARM ABI (`armeabi-v7a`) and 32-bit x86 Windows games.

## Current components

- Android UI/storage: Java + Android Storage Access Framework.
- JNI bridge: C++.
- Box86: built from the pinned upstream revision in `runtime/box86.commit`.
- Box86 variants: NEON dynamic recompiler for capable ARMv7 CPUs and interpreter fallback for ARMv7 CPUs without NEON.
- CI verifies both Box86 executables are ELF32/ARM before they are packaged into the APK.
- At app startup, RetroWin extracts the matching binary into its private directory and runs `box86 --version` as a smoke test.

## Important compatibility boundary

Box86 translates x86 Linux ELF programs; it is not a Windows PE loader. Wine provides the Windows APIs and must be a 32-bit x86 Linux build that can run through Box86. Box86's official documentation describes this pairing and notes that the x86 Wine libraries must be compatible with the wrapped host libraries. Android also differs from standard ARM Linux distributions, so the Wine package and its dependencies cannot simply be assumed to work on Bionic.

## Runtime milestone now implemented

- CI assembles a Debian Bookworm i386 rootfs from the wine32:i386 and fonts-wine package dependency closure.
- The rootfs includes wine, the i386 ELF loader, Wine Unix modules and built-in Windows DLLs.
- CI validates the i386 ELF machine and runs wine --version on its x86-64 host using the extracted i386 loader.
- The APK imports the rootfs ZIP into app-private storage, rejects path traversal and duplicate entries, limits extraction to 2 GiB and checks the Wine loader SHA-256.
- The app constructs the Box86 environment and runs a device-side wine --version smoke test with a private prefix.

## Remaining runtime work

1. Confirm the device-side Box86/Wine smoke test on multiple physical ARM32 phones and fix any missing wrapped or emulated libraries.
2. Add a minimal Windows GUI test program and connect Wine's windowing path to an Android Surface/OpenGL ES renderer.
3. Add audio routing and touch-to-mouse/keyboard/gamepad input.
4. Only after the GUI test passes, enable controlled EXE launching and begin testing Half-Life and Counter-Strike 1.6.
5. Assess GTA Vice City, GTA San Andreas and Red Alert separately after the initial 2D/3D rendering path is stable.

Do not expose a Play button as working until a Windows PE executable has successfully launched through Wine on a physical 32-bit ARM device.
