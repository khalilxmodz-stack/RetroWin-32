#!/usr/bin/env python3
"""Create a regular-file-only ZIP from a Debian rootfs, resolving in-root symlinks."""
from pathlib import Path, PurePosixPath
import os
import sys
import zipfile

if len(sys.argv) != 3:
    raise SystemExit("Usage: package-wine32-rootfs.py <rootfs-dir> <output.zip>")

root = Path(sys.argv[1]).resolve()
output = Path(sys.argv[2]).resolve()
if not root.is_dir():
    raise SystemExit(f"Rootfs directory does not exist: {root}")


def resolve_rootfs_path(relative_name: str):
    """Resolve symlinks as if rootfs were /; reject escapes, loops and dangling links."""
    pending = list(PurePosixPath(relative_name).parts)
    resolved = []
    visited_links = set()

    while pending:
        part = pending.pop(0)
        if part in ("", "."):
            continue
        if part == "..":
            if not resolved:
                return None
            resolved.pop()
            continue

        candidate = root.joinpath(*resolved, part)
        if candidate.is_symlink():
            link_name = PurePosixPath(*(resolved + [part])).as_posix()
            if link_name in visited_links:
                return None
            visited_links.add(link_name)

            target = os.readlink(candidate)
            target_path = PurePosixPath(target)
            if target_path.is_absolute():
                resolved = []
                target_parts = list(target_path.parts[1:])
            else:
                target_parts = list(target_path.parts)
            pending = target_parts + pending
        else:
            resolved.append(part)

    candidate = root.joinpath(*resolved)
    if not candidate.exists():
        return None
    try:
        candidate.relative_to(root)
    except ValueError:
        return None
    return candidate


output.parent.mkdir(parents=True, exist_ok=True)
file_count = 0
skipped_links = 0
with zipfile.ZipFile(output, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6,
                     allowZip64=True) as archive:
    def emit(virtual_name: str, ancestors: set):
        global file_count, skipped_links

        resolved = resolve_rootfs_path(virtual_name)
        if resolved is None:
            skipped_links += 1
            return

        if resolved.is_dir():
            target_name = resolved.relative_to(root).as_posix()
            if target_name in ancestors:
                return
            next_ancestors = ancestors | {target_name}
            for child in sorted(resolved.iterdir(), key=lambda item: item.name):
                child_virtual = PurePosixPath(virtual_name) / child.name
                emit(child_virtual.as_posix(), next_ancestors)
            return

        if resolved.is_file():
            archive.write(resolved, PurePosixPath(virtual_name).as_posix())
            file_count += 1

    for item in sorted(root.iterdir(), key=lambda item: item.name):
        emit(item.name, set())

if file_count < 1000:
    raise SystemExit(
        f"Wine rootfs looks incomplete: only {file_count} regular files were packaged."
    )
print(f"Packaged {file_count} regular files; skipped {skipped_links} dangling or cyclic links.")
print(f"Created symlink-free archive: {output}")
