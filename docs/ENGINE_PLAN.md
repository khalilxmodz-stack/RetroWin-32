# ARM32 Windows Game Runtime Plan

This document records the intended runtime boundary. The launcher must not claim that an EXE can run merely because it was found.

## Target architecture

- Android host ABI: `armeabi-v7a` (32-bit ARM).
- Windows guest applications: primarily 32-bit x86.
- Android UI and storage: Java + Android Storage Access Framework.
- Native bridge: C++ through JNI.
- Candidate compatibility components: Wine and Box86, subject to build, licensing and device-compatibility checks.

## Required runtime work

1. Build or obtain a reproducible ARM32-compatible Box86 toolchain/runtime.
2. Build Wine for the supported Android/ARM32 environment and define the required filesystem layout.
3. Connect the x86 userspace and Wine loader through a tested process-launch bridge.
4. Provide access to selected game directories without bypassing Android scoped-storage permissions.
5. Add graphics and audio translation after a minimal non-3D Windows test program launches.
6. Validate one game at a time on real ARM32 hardware and document known issues.

## Important compatibility boundary

Box86 translates x86 Linux userspace applications; it is not by itself a Windows EXE loader. Wine supplies Windows API compatibility, and the two components need a correctly built and connected runtime environment. A graphics translation layer is a separate concern. These pieces must be integrated and tested together before the launcher can offer a working Play action.

## First compatibility targets

Start with a small 32-bit Windows test application, then investigate Half-Life and Counter-Strike 1.6. GTA titles and Red Alert variants should be treated as separate compatibility targets because their renderers, installers, audio and copy-protection behavior can differ.
