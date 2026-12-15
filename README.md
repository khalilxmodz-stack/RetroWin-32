# RetroWin 32

RetroWin 32 is an experimental Android app for running classic **32-bit x86 Windows games** on **32-bit ARM (armeabi-v7a)** phones. It combines Android storage/UI, Box86 (x86 Linux to ARM translation) and a Debian i386 Wine32 runtime.

> **Current state:** RetroWin can discover and validate Windows EXE files, import the Wine32 rootfs, run the Wine startup check, copy a selected game folder into app-private storage, and launch compatible PE32/x86 executables through Wine + Box86. Wine graphics use the X11 backend and an external Termux:X11 display. CI builds a real Windows 2D GDI test program and runs it under Wine/Xvfb. Physical Android/ARM32 rendering and game compatibility still require device testing.

## Target and supported files

- Launcher: Android 6.0 (API 23) and newer, on 32-bit ARM devices (armeabi-v7a). The Termux:X11 graphics route requires Android 7 or newer. The Termux:X11 graphics route requires Android 7 or newer.
- Windows PE32 executables for Intel x86 (machine 0x014c).
- Windows 64-bit x64, Windows ARM/ARM64, DOS executables and 16-bit Windows programs are not supported by this launch path.
- The app scans user-selected folders and subfolders through Android's Storage Access Framework.
- When a game is launched, RetroWin copies the **complete selected game folder** into private app storage, retaining the directory structure. It uses the selected EXE's parent folder as the process working directory.
- Game process output is saved in the private `files/logs` directory. The app displays whether the game is running or has exited and provides a Stop button.

## Runtime architecture

1. **Box86** translates x86 Linux ELF processes for ARM32. It does not load Windows EXE files by itself.
2. **Wine32 (i386)** provides the Windows API and loads the PE32 executable.
3. **Wine's X11 driver** (`winex11.drv` + `winex11.so`) displays Windows windows using an X11 server.
4. **Android display bridge:** RetroWin connects to a local loopback X11 TCP endpoint. On Android, the documented setup uses Termux:X11 plus a loopback-only `socat` bridge.

The Wine rootfs is packaged separately from the APK because of its size. Import the ZIP from the same successful Actions run as the APK. The app validates the i386 loader and preloader, built-in DLLs, X11 graphics modules, and both executable checksums before accepting it.

## Android 2D window setup

RetroWin does not bundle an Android-native X server. Termux:X11 needs **both** its Android app and its companion Termux package, and requires Android 7 or later. Install both, then in Termux install and start the server:

~~~bash
pkg install x11-repo termux-x11-nightly socat
termux-x11 :1 &
~~~

In the same Termux session, start the local bridge:

~~~bash
socat TCP-LISTEN:6001,bind=127.0.0.1,reuseaddr,fork UNIX-CONNECT:$TMPDIR/.X11-unix/X1
~~~

Keep Termux and Termux:X11 running. In RetroWin, leave **DISPLAY** set to `127.0.0.1:1`. The bridge binds only to loopback; do not remove `bind=127.0.0.1` or expose an unauthenticated X11 server to a network. If your X server requires an authorization cookie, use **Import Xauthority File** in RetroWin.

After installing the Wine32 rootfs, choose **Run Windows 2D Window Test**. The test EXE creates a native Win32 window, draws GDI text, a rectangle and an ellipse, waits briefly, then exits. A successful app result requires both a zero process exit code and the Windows-side marker file. It is a basic 2D windowing test, not a Direct3D benchmark.

### CI graphics check

GitHub Actions cross-compiles `tests/windows/retrowin_2d_smoke.c` to a 32-bit Windows EXE, unpacks the same Debian Wine32 rootfs, and executes the EXE under Wine with Xvfb. This verifies the Windows EXE, Wine's GDI window path and X11 modules on the CI Linux host. It does **not** prove that Box86 + Wine + Termux:X11 works on every physical Android device; run the in-app test on the target phone as well.

## Installing and launching a game

1. Download `retrowin-32-armv7-debug` and `retrowin-wine32-rootfs` from the same successful GitHub Actions run.
2. Install the APK and open RetroWin.
3. Tap **Import Wine32 Rootfs** and select the rootfs ZIP.
4. Tap **Test Wine Through Box86**. The device-side test must pass first.
5. Start Termux:X11 and the loopback bridge described above.
6. Tap **Add Game Folder**, select the complete folder for a legally obtained Windows game, and wait for scanning.
7. Choose a **WIN32** entry and tap **INSTALL + RUN**. RetroWin copies the selected folder, launches the EXE through Box86/Wine, and records output in `files/logs`.
8. Use **Stop Running Game** to stop the current launcher process. If a game window opens but graphics or input fail, inspect its log before classifying it as compatible.

The game folder must include the game's data files. Installing additional Microsoft redistributables or DirectX components may be required by some games; they are not included by default. Compatibility varies by game, Wine version, CPU, Android version and X11/GPU setup.

## Audio policy — no sound

**RetroWin 32 will not support sound. This is an intentional project decision, not a missing feature.** There is no audio output path, music playback, sound effects or audio-device integration in the project. Wine audio drivers and DirectSound are explicitly disabled for launched games, and the app uses a silent/dummy audio environment. All games must be treated as silent even when the original Windows version has sound.

## Build

GitHub Actions builds:

- Box86 NEON and interpreter variants for Android ARM32.
- The Debian Bookworm i386 Wine32 rootfs and validates its X11 graphics driver files.
- The Windows 32-bit GDI smoke-test EXE.
- JVM unit tests, including PE validation, game-folder path checks and Wine environment checks.
- The ARMv7 debug APK.
- A Wine/Xvfb run of the Windows 2D test.

For a local Android build, use JDK 17, Android SDK platform 35, NDK 27.2.12479018 and CMake 3.22.1. Build Box86 as documented in `runtime/README.md`, then run:

~~~bash
gradle clean testDebugUnitTest assembleDebug
~~~

The Windows GUI test EXE is generated by CI with `i686-w64-mingw32-gcc` and packaged into the APK at `assets/samples/retrowin-2d-smoke.exe`.

## Current limitations

- The X11 display is supplied by Termux:X11; it is not a built-in Android Surface renderer.
- Touch-to-mouse/keyboard mapping and gamepad mapping are not yet implemented.
- DirectDraw/Direct3D acceleration and 3D game compatibility are not guaranteed.
- A successful Wine version check or CI Xvfb test is not proof that a game works on a physical ARM32 phone.
- Only PE32 x86 games are eligible for the current launcher. Each game still needs its own device test.
- **No audio support is planned or provided.**

## Third-party components

- Box86 — MIT license; source revision is pinned in `runtime/box86.commit`.
- Wine is packaged from Debian Bookworm's i386 `wine32` and `libwine` packages. Package metadata: https://packages.debian.org/bookworm/i386/wine32 and https://packages.debian.org/bookworm/i386/libwine. Debian copyright and license notices are retained inside the rootfs.

## Project license

A top-level project license has not been selected yet. Third-party components retain their upstream licenses.
