# Physical Device Test Checklist

Run this checklist on a real 32-bit ARM Android phone after installing the ARMv7 debug APK.

## Launcher checks

- [ ] App installs and opens without a native-library error.
- [ ] The launcher displays the RetroWin 32 dark theme.
- [ ] Android's folder picker opens from **Add Game Folder**.
- [ ] A selected folder remains selected after closing and reopening the app.
- [ ] EXE files in the selected folder and its subfolders appear in the library.
- [ ] Empty folders and folders with unreadable children do not crash the app.
- [ ] A discovered EXE is clearly marked as detected, not as a verified playable game.

## Runtime checks (not yet available)

- [ ] Wine/Box86 runtime starts on ARM32.
- [ ] A minimal 32-bit Windows GUI test application opens.
- [ ] Audio and window/input handling work.
- [ ] Half-Life and Counter-Strike 1.6 are tested separately.
- [ ] GTA and Red Alert variants are tested only after the basic runtime passes.

Record the Android version, device model, ABI, game version, renderer and logcat output for every compatibility test.
