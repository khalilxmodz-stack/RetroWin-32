# Physical Device Test Checklist

Run this checklist on a real 32-bit ARM Android phone after installing the ARMv7 debug APK.

## Launcher checks

- [ ] App installs and opens without a native-library error.
- [ ] The launcher displays the RetroWin 32 dark theme.
- [ ] Android's folder picker opens from **Add Game Folder**.
- [ ] A selected folder remains selected after closing and reopening the app.
- [ ] EXE files in the selected folder and its subfolders appear in the library.
- [ ] Search matches both the displayed game title and the original EXE filename.
- [ ] Architecture filters show x86 games separately from other executable types.
- [ ] Empty folders and folders with unreadable children do not crash the app.
- [ ] A folder with more than 2,500 EXE files stops scanning at the documented safety limit.
- [ ] JVM PE parser unit tests pass for x86, x64, ARM, invalid signatures and truncated headers.

## Box86 checks

- [ ] The APK includes `box86-neon` and `box86-interpreter` assets.
- [ ] The app detects NEON support and selects the matching Box86 build.
- [ ] The app extracts Box86 into its private files directory.
- [ ] `box86 --version` completes successfully on the physical ARM32 phone.
- [ ] A simple x86 Linux ELF test program runs through Box86.

## Wine/game checks (not yet available)

- [ ] A compatible 32-bit x86 Wine runtime initializes.
- [ ] A minimal 32-bit Windows GUI test application opens through Wine.
- [ ] Audio, rendering and input work.
- [ ] Half-Life and Counter-Strike 1.6 are tested separately.
- [ ] GTA and Red Alert variants are tested only after the basic runtime passes.

Record Android version, device model, CPU features, ABI, game version, renderer and logcat output for every compatibility test.
