# Box86 Android ARM32 runtime

RetroWin builds the upstream [ptitSeb/box86](https://github.com/ptitSeb/box86) project for Android's `armeabi-v7a` ABI using the Android NDK.

## What is built

- `box86-neon`: ARM dynamic-recompiler build for ARMv7 CPUs exposing the NEON feature.
- `box86-interpreter`: interpreter-only build for ARMv7 devices without NEON.
- `BOX86-LICENSE.txt`: upstream MIT license.
- `BOX86-BUILD.txt`: pinned source revision and build configuration.

The source revision is pinned in `box86.commit`. The build script checks out no code itself; CI checks out that exact revision and passes it to `build-box86-android.sh`.

## Build locally

Set `ANDROID_NDK_HOME` to an installed Android NDK and provide a clean clone of the pinned Box86 revision:

```bash
git clone https://github.com/ptitSeb/box86.git runtime/box86-upstream
git -C runtime/box86-upstream checkout "$(cat runtime/box86.commit)"
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/27.2.12479018"
bash runtime/build-box86-android.sh runtime/box86-upstream app/src/main/assets/runtime
```

The app checks the device CPU features, extracts the matching binary to its private files directory, and invokes `box86 --version` as a startup smoke test.

## Compatibility boundary

Box86 runs x86 **Linux ELF** programs on ARM Linux/Android. It does not load Windows PE `.exe` files directly. RetroWin still needs a compatible 32-bit x86 Wine runtime, its Linux userspace dependencies, and a graphics/audio path before Windows games can launch. The APK therefore reports Box86 readiness separately from Windows-game readiness.

The NEON variant is only selected when `/proc/cpuinfo` reports NEON. The interpreter build is selected otherwise.
