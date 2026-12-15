package com.retrowin.app;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Installs the separately generated Debian i386 Wine rootfs into app-private
 * storage. ZIP entries are extracted as regular files only; path traversal,
 * duplicate entries and oversized archives are rejected.
 */
final class WineRuntimeInstaller {
    private static final String ROOT_DIRECTORY = "compat";
    private static final String INSTALL_DIRECTORY = "wine32";
    private static final String MANIFEST = "RETROWIN_WINE32_ROOTFS.txt";
    private static final long MAX_UNPACKED_BYTES = 2L * 1024L * 1024L * 1024L;
    private static final int MAX_ENTRIES = 100000;

    private WineRuntimeInstaller() { }

    static File getRoot(File appFiles) {
        return new File(new File(appFiles, ROOT_DIRECTORY), INSTALL_DIRECTORY);
    }

    static boolean isInstalled(File appFiles) {
        return validate(getRoot(appFiles)) == null;
    }

    static File install(InputStream archive, File appFiles) throws IOException {
        File parent = new File(appFiles, ROOT_DIRECTORY);
        if (!parent.exists() && !parent.mkdirs()) {
            throw new IOException("Cannot create the private compatibility directory.");
        }

        File staging = new File(parent, INSTALL_DIRECTORY + ".installing");
        deleteRecursively(staging);
        if (!staging.mkdirs()) throw new IOException("Cannot create the temporary Wine rootfs directory.");

        boolean installed = false;
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(archive))) {
            Set<String> names = new HashSet<>();
            byte[] buffer = new byte[32768];
            long totalBytes = 0;
            int entryCount = 0;
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (++entryCount > MAX_ENTRIES) {
                    throw new IOException("Wine rootfs ZIP contains too many files.");
                }

                String name = entry.getName();
                validateEntryName(name);
                if (!names.add(name)) throw new IOException("Duplicate ZIP entry: " + name);

                File target = new File(staging, name);
                String stagingPath = staging.getCanonicalPath() + File.separator;
                String targetPath = target.getCanonicalPath();
                if (!targetPath.startsWith(stagingPath)) {
                    throw new IOException("ZIP entry escapes the installation directory.");
                }

                if (entry.isDirectory()) {
                    if (!target.isDirectory() && !target.mkdirs()) {
                        throw new IOException("Cannot create directory: " + name);
                    }
                } else {
                    File targetParent = target.getParentFile();
                    if (targetParent == null || (!targetParent.isDirectory() && !targetParent.mkdirs())) {
                        throw new IOException("Cannot create parent directory for: " + name);
                    }
                    try (BufferedOutputStream output = new BufferedOutputStream(
                            new FileOutputStream(target, false))) {
                        int count;
                        while ((count = zip.read(buffer)) != -1) {
                            totalBytes += count;
                            if (totalBytes > MAX_UNPACKED_BYTES) {
                                throw new IOException("Wine rootfs ZIP exceeds the 2 GiB safety limit.");
                            }
                            output.write(buffer, 0, count);
                        }
                    }
                }
                zip.closeEntry();
            }

            String validation = validate(staging);
            if (validation != null) throw new IOException(validation);

            new File(staging, "usr/lib/wine/wine").setExecutable(true, false);
            new File(staging, "usr/lib/wine/wine-preloader").setExecutable(true, false);
            new File(staging, "usr/lib/wine/wine-preloader.static").setExecutable(true, false);
            new File(staging, "usr/lib/wine/wineserver").setExecutable(true, false);
            new File(staging, "usr/lib/wine/wineserver32").setExecutable(true, false);

            File current = getRoot(appFiles);
            File backup = new File(parent, INSTALL_DIRECTORY + ".previous");
            deleteRecursively(backup);
            if (current.exists() && !current.renameTo(backup)) {
                throw new IOException("Cannot move the previous Wine rootfs out of the way.");
            }
            if (!staging.renameTo(current)) {
                if (backup.exists()) backup.renameTo(current);
                throw new IOException("Cannot activate the new Wine rootfs.");
            }
            deleteRecursively(backup);
            installed = true;
            return current;
        } finally {
            if (!installed) deleteRecursively(staging);
        }
    }

    static String validate(File root) {
        if (root == null || !root.isDirectory()) return "Wine rootfs directory is missing.";

        File wine = new File(root, "usr/lib/wine/wine");
        if (!isElf32I386(wine)) return "Wine loader is missing or is not a 32-bit x86 ELF binary.";
        File preloader = new File(root, "usr/lib/wine/wine-preloader");
        if (!isElf32I386(preloader)) {
            return "Wine32 preloader is missing or is not a 32-bit x86 ELF binary.";
        }
        File wineServer = new File(root, "usr/lib/wine/wineserver32");
        if (!isElf32I386(wineServer)) {
            return "Wine32 i386 wineserver is missing or is not a 32-bit x86 ELF binary.";
        }

        File loader = new File(root, "lib/ld-linux.so.2");
        if (!loader.isFile()) {
            loader = new File(root, "lib/i386-linux-gnu/ld-linux.so.2");
        }
        if (!loader.isFile()) return "The i386 glibc loader (ld-linux.so.2) is missing.";

        File wineDllRoot = new File(root, "usr/lib/i386-linux-gnu/wine");
        File dllDirectory = new File(wineDllRoot, "i386-windows");
        if (!new File(dllDirectory, "kernel32.dll").isFile()
                || !new File(dllDirectory, "ntdll.dll").isFile()) {
            return "Wine's built-in kernel32.dll or ntdll.dll is missing.";
        }
        File wineZlib = new File(wineDllRoot, "zlib1.dll");
        if (!wineZlib.isFile()) {
            return "Wine's required 32-bit Windows zlib1.dll dependency is missing.";
        }
        File unixDirectory = new File(root, "usr/lib/i386-linux-gnu/wine/i386-unix");
        if (!new File(unixDirectory, "ntdll.so").isFile()) {
            return "Wine's i386 ntdll Unix module is missing.";
        }
        if (!new File(unixDirectory, "winex11.so").isFile()
                || !new File(dllDirectory, "winex11.drv").isFile()) {
            return "Wine's X11 graphics driver is missing from the rootfs.";
        }
        if (!new File(root, MANIFEST).isFile()) return "Wine rootfs manifest is missing.";

        try {
            Map<String, String> manifest = readManifest(new File(root, MANIFEST));
            if (!"retrowin-wine32-rootfs-v1".equals(manifest.get("format"))) {
                return "Unsupported Wine rootfs archive format.";
            }
            if (!"i386".equals(manifest.get("architecture"))) {
                return "Wine rootfs architecture is not i386.";
            }
            String expected = manifest.get("wine_binary_sha256");
            String actual = sha256(wine);
            if (expected == null || !expected.equalsIgnoreCase(actual)) {
                return "Wine binary checksum does not match the rootfs manifest.";
            }
            String expectedPreloader = manifest.get("wine_preloader_sha256");
            if (expectedPreloader == null
                    || !expectedPreloader.equalsIgnoreCase(sha256(preloader))) {
                return "Wine32 preloader checksum does not match the rootfs manifest.";
            }
            String expectedWineServer = manifest.get("wine_server_sha256");
            if (!"usr/lib/wine/wineserver32".equals(manifest.get("wine_server"))
                    || expectedWineServer == null
                    || !expectedWineServer.equalsIgnoreCase(sha256(wineServer))) {
                return "Wine32 server path or checksum does not match the rootfs manifest.";
            }
            String expectedWineZlib = manifest.get("wine_zlib_sha256");
            if (!"usr/lib/i386-linux-gnu/wine/zlib1.dll".equals(manifest.get("wine_zlib"))
                    || expectedWineZlib == null
                    || !expectedWineZlib.equalsIgnoreCase(sha256(wineZlib))) {
                return "Wine's i386 zlib1.dll path or checksum does not match the rootfs manifest.";
            }
            if (manifest.get("wine_package_version") == null
                    || manifest.get("wine_package_version").trim().isEmpty()) {
                return "Wine package version is missing from the manifest.";
            }
        } catch (IOException error) {
            return "Cannot verify Wine rootfs: " + error.getMessage();
        }
        return null;
    }

    private static void validateEntryName(String name) throws IOException {
        if (name == null || name.isEmpty() || name.startsWith("/")
                || name.indexOf('\\') >= 0 || name.indexOf('\0') >= 0) {
            throw new IOException("Unsafe ZIP entry name.");
        }
        String[] components = name.split("/");
        for (String component : components) {
            if ("..".equals(component) || ".".equals(component)) {
                throw new IOException("ZIP entry contains a path traversal component.");
            }
        }
    }

    private static boolean isElf32I386(File file) {
        if (!file.isFile()) return false;
        try (FileInputStream input = new FileInputStream(file)) {
            byte[] header = new byte[20];
            int offset = 0;
            while (offset < header.length) {
                int count = input.read(header, offset, header.length - offset);
                if (count < 0) return false;
                offset += count;
            }
            return header[0] == 0x7f && header[1] == 'E'
                    && header[2] == 'L' && header[3] == 'F'
                    && header[4] == 1 && header[5] == 1
                    && (header[18] & 0xff) == 3 && header[19] == 0;
        } catch (IOException ignored) {
            return false;
        }
    }

    private static Map<String, String> readManifest(File file) throws IOException {
        Map<String, String> values = new HashMap<>();
        try (java.io.BufferedReader reader = new java.io.BufferedReader(
                new java.io.FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                int separator = line.indexOf('=');
                if (separator <= 0) continue;
                values.put(line.substring(0, separator).trim(),
                        line.substring(separator + 1).trim());
            }
        }
        return values;
    }

    private static String sha256(File file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream input = new FileInputStream(file)) {
                byte[] buffer = new byte[32768];
                int count;
                while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
            }
            byte[] hash = digest.digest();
            StringBuilder text = new StringBuilder(hash.length * 2);
            for (byte value : hash) text.append(String.format("%02x", value & 0xff));
            return text.toString();
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IOException("SHA-256 is unavailable.", impossible);
        }
    }

    private static void deleteRecursively(File path) {
        if (path == null || !path.exists()) return;
        if (path.isDirectory()) {
            File[] children = path.listFiles();
            if (children != null) {
                for (File child : children) deleteRecursively(child);
            }
        }
        path.delete();
    }
}
