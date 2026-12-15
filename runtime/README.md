# Box86 and Wine32 Android ARM32 runtime

RetroWin builds the upstream Box86 project for Android's armeabi-v7a ABI using the Android NDK.

## Box86

- box86-neon: ARM dynamic-recompiler build for ARMv7 CPUs exposing NEON.
- box86-interpreter: interpreter-only build for ARMv7 CPUs without NEON.
- BOX86-LICENSE.txt: upstream MIT license.
- BOX86-BUILD.txt: pinned source revision and build configuration.

The source revision is pinned in box86.commit. CI checks out that exact revision and passes it to build-box86-android.sh.

## Wine32 rootfs

CI builds a separate Debian 12 Bookworm i386 userspace archive with:

- wine32:i386 and libwine:i386 (Wine's 32-bit x86 loader, Unix modules and built-in Windows DLLs).
- The i386 glibc loader and i386 Linux library dependencies selected by APT.
- fonts-wine and Debian copyright/license notices.
- A manifest with package versions and the SHA-256 digest of the Wine loader.

Run the builder inside a Debian Bookworm container:

```bash
docker run --rm \
  -v "$PWD/runtime:/workspace/runtime" \
  debian:bookworm-slim \
  bash /workspace/runtime/build-wine32-rootfs.sh /workspace/runtime/retrowin-wine32-rootfs.zip
```

The script resolves packages from Debian's signed APT repositories, extracts the i386 packages without installing them onto Android, dereferences symlinks so the app can safely import a ZIP, checks the Wine ELF machine type, and runs a wine --version smoke test on the x86-64 CI host through the packaged i386 loader.

The ZIP is uploaded as the separate retrowin-wine32-rootfs Actions artifact. In RetroWin, use Import Wine32 Rootfs to install it under the app-private files/compat/wine32 directory. The app validates wine, ld-linux.so.2, ntdll.so, kernel32.dll, ntdll.dll, and the loader SHA-256 before activating it.

Box86 is configured with the rootfs i386 library directories, Wine DLL paths, a private WINEPREFIX and an app-private HOME/TMP directory. The app's test command runs only wine --version; passing it does not yet prove GUI/game support on a physical device.
