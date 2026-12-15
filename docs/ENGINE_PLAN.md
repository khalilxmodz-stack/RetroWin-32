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

## Remaining runtime work

1. Select and pin a 32-bit x86 Wine build with a compatible dependency set.
2. Define an app-private root filesystem and Wine prefix layout that works without root access.
3. Integrate a process-launch bridge that runs Wine through the Android Box86 executable.
4. Add a graphics path for old DirectDraw/Direct3D games, beginning with OpenGL ES compatibility.
5. Add audio and input integration, including touch-to-mouse/keyboard mapping.
6. Verify a minimal 32-bit Windows GUI program on physical ARM32 hardware before enabling game launch.
7. Test Half-Life and Counter-Strike 1.6 first, then assess GTA Vice City, GTA San Andreas and Red Alert separately.

Do not expose a Play button as working until a Windows PE executable has successfully launched through Wine on a physical 32-bit ARM device.
