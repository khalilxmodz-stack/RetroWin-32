#!/usr/bin/env python3
"""Create a symlink-free ZIP containing the Debian i386 Wine runtime rootfs."""
from pathlib import Path
import sys
import zipfile

if len(sys.argv) != 3:
    raise SystemExit("Usage: package-wine32-rootfs.py <rootfs-dir> <output.zip>")

root = Path(sys.argv[1]).resolve()
output = Path(sys.argv[2]).resolve()
if not root.is_dir():
    raise SystemExit(f"Rootfs directory does not exist: {root}")

output.parent.mkdir(parents=True, exist_ok=True)
file_count = 0
with zipfile.ZipFile(output, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6,
                     allowZip64=True) as archive:
    for path in sorted(root.rglob("*")):
        if path.is_symlink():
            raise SystemExit(f"Refusing to archive a symbolic link: {path}")
        if not path.is_file():
            continue
        relative = path.relative_to(root).as_posix()
        if relative.startswith("/") or ".." in Path(relative).parts:
            raise SystemExit(f"Unsafe rootfs path: {relative}")
        archive.write(path, relative)
        file_count += 1

if file_count < 1000:
    raise SystemExit(f"Wine rootfs looks incomplete: only {file_count} files were packaged.")
print(f"Packaged {file_count} regular files into {output}")
