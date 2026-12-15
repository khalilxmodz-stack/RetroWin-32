package com.retrowin.app;

import android.content.ContentResolver;

import androidx.documentfile.provider.DocumentFile;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Mirrors one selected game directory from the Android Storage Access Framework
 * into app-private storage so Wine receives ordinary Linux file paths.
 */
final class GameDirectoryInstaller {
    private static final long MAX_BYTES = 1536L * 1024L * 1024L;
    private static final int MAX_FILES = 20000;
    private static final int MAX_DEPTH = 24;
    private static final String FILES_DIRECTORY = "files";
    private static final String SOURCE_MARKER = "source.uri";

    private GameDirectoryInstaller() { }

    static File install(DocumentFile sourceDirectory, ContentResolver resolver,
                        File gamesRoot) throws IOException {
        if (sourceDirectory == null || !sourceDirectory.isDirectory()
                || !sourceDirectory.canRead()) {
            throw new IOException("The selected game folder cannot be read.");
        }
        if (resolver == null) throw new IOException("Android storage resolver is unavailable.");
        if (!gamesRoot.isDirectory() && !gamesRoot.mkdirs()) {
            throw new IOException("Cannot create the private games directory.");
        }

        String sourceUri = sourceDirectory.getUri().toString();
        String id = sha256(sourceUri).substring(0, 20);
        File destination = new File(gamesRoot, "game-" + id);
        File marker = new File(destination, SOURCE_MARKER);
        File gameFiles = new File(destination, FILES_DIRECTORY);

        File staging = new File(gamesRoot, "game-" + id + ".installing");
        File backup = new File(gamesRoot, "game-" + id + ".previous");
        deleteRecursively(staging);
        deleteRecursively(backup);
        if (!staging.mkdirs()) throw new IOException("Cannot create the game staging directory.");

        boolean committed = false;
        try {
            File stagedFiles = new File(staging, FILES_DIRECTORY);
            if (!stagedFiles.mkdirs()) throw new IOException("Cannot create the game files directory.");

            CopyLimits limits = new CopyLimits();
            copyDirectory(sourceDirectory, resolver, stagedFiles, limits, 0);

            try (FileOutputStream output = new FileOutputStream(new File(staging, SOURCE_MARKER))) {
                output.write(sourceUri.getBytes("UTF-8"));
                output.flush();
                output.getFD().sync();
            }

            if (destination.exists() && !destination.renameTo(backup)) {
                throw new IOException("Cannot replace the previous private game copy.");
            }
            if (!staging.renameTo(destination)) {
                if (backup.exists()) backup.renameTo(destination);
                throw new IOException("Cannot activate the copied game directory.");
            }
            deleteRecursively(backup);
            committed = true;
            return new File(destination, FILES_DIRECTORY);
        } finally {
            if (!committed) deleteRecursively(staging);
        }
    }

    static String safeChildName(String name) throws IOException {
        if (name == null || name.isEmpty() || ".".equals(name) || "..".equals(name)
                || name.indexOf('/') >= 0 || name.indexOf('\\') >= 0
                || name.length() > 255) {
            throw new IOException("The game folder contains an unsafe file name.");
        }
        for (int i = 0; i < name.length(); i++) {
            if (name.charAt(i) < 32 || name.charAt(i) == 127) {
                throw new IOException("The game folder contains a control character in a file name.");
            }
        }
        return name;
    }

    private static void copyDirectory(DocumentFile source, ContentResolver resolver,
                                      File target, CopyLimits limits, int depth)
            throws IOException {
        if (depth > MAX_DEPTH) throw new IOException("Game folder nesting exceeds the safety limit.");
        DocumentFile[] children;
        try {
            children = source.listFiles();
        } catch (RuntimeException error) {
            throw new IOException("Cannot enumerate a game folder.", error);
        }
        if (children == null) throw new IOException("The game folder returned no file listing.");

        Set<String> names = new HashSet<>();
        String targetPrefix = target.getCanonicalPath() + File.separator;
        byte[] buffer = new byte[32768];

        for (DocumentFile child : children) {
            if (++limits.entries > MAX_FILES) {
                throw new IOException("Game folder contains too many files.");
            }
            String name = safeChildName(child.getName());
            if (!names.add(name.toLowerCase(Locale.ROOT))) {
                throw new IOException("The game folder contains duplicate Windows file names: " + name);
            }

            File output = new File(target, name);
            String canonical = output.getCanonicalPath();
            if (!canonical.startsWith(targetPrefix)) {
                throw new IOException("A game file resolved outside its private directory.");
            }

            if (child.isDirectory()) {
                if (!output.mkdirs() && !output.isDirectory()) {
                    throw new IOException("Cannot create game subfolder: " + name);
                }
                copyDirectory(child, resolver, output, limits, depth + 1);
            } else if (child.isFile()) {
                try (InputStream input = resolver.openInputStream(child.getUri())) {
                    if (input == null) throw new IOException("Cannot open game file: " + name);
                    try (BufferedOutputStream stream = new BufferedOutputStream(
                            new FileOutputStream(output, false))) {
                        int count;
                        while ((count = input.read(buffer)) != -1) {
                            limits.bytes += count;
                            if (limits.bytes > MAX_BYTES) {
                                throw new IOException("Game folder exceeds the 1.5 GiB copy limit.");
                            }
                            stream.write(buffer, 0, count);
                        }
                        stream.flush();
                    }
                } catch (SecurityException error) {
                    throw new IOException("Android denied access to game file: " + name, error);
                }
            } else {
                throw new IOException("Unsupported item in game folder: " + name);
            }
        }
    }

    private static String sha256(String value) throws IOException {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(value.getBytes("UTF-8"));
            StringBuilder result = new StringBuilder(bytes.length * 2);
            for (byte item : bytes) result.append(String.format(Locale.ROOT, "%02x", item & 0xff));
            return result.toString();
        } catch (java.security.NoSuchAlgorithmException error) {
            throw new IOException("SHA-256 is unavailable.", error);
        }
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) deleteRecursively(child);
            }
        }
        file.delete();
    }

    private static final class CopyLimits {
        long bytes;
        int entries;
    }
}
