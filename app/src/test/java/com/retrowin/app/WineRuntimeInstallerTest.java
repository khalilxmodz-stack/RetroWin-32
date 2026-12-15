package com.retrowin.app;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WineRuntimeInstallerTest {
    @Test
    public void installsValidatedI386Rootfs() throws Exception {
        File appFiles = temporaryDirectory();
        byte[] wineBinary = elf32I386(3);
        File root = WineRuntimeInstaller.install(
                new ByteArrayInputStream(createArchive(wineBinary, false, false, false)), appFiles);

        assertEquals(null, WineRuntimeInstaller.validate(root));
        assertTrue(WineRuntimeInstaller.isInstalled(appFiles));
        assertTrue(new File(root, "usr/lib/i386-linux-gnu/wine/i386-windows/kernel32.dll").isFile());
        assertTrue(new File(root, "usr/lib/i386-linux-gnu/wine/i386-windows/zlib1.dll").isFile());
        assertTrue(new File(root, "usr/lib/wine/wine-preloader").canExecute());
        assertTrue(new File(root, "usr/lib/wine/wineserver32").canExecute());
    }

    @Test
    public void rejectsPathTraversalEntries() throws Exception {
        File appFiles = temporaryDirectory();
        try {
            WineRuntimeInstaller.install(
                    new ByteArrayInputStream(createArchive(elf32I386(3), true, false, false)), appFiles);
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("traversal"));
            assertFalse(new File(appFiles.getParentFile(), "escape.txt").exists());
            return;
        }
        throw new AssertionError("Path traversal ZIP should be rejected.");
    }

    @Test
    public void rejectsWrongElfArchitecture() throws Exception {
        File appFiles = temporaryDirectory();
        try {
            WineRuntimeInstaller.install(
                    new ByteArrayInputStream(createArchive(elf32I386(62), false, false, false)), appFiles);
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("32-bit x86"));
            return;
        }
        throw new AssertionError("Non-i386 Wine executable should be rejected.");
    }

    @Test
    public void rejectsMissingWinePreloader() throws Exception {
        File appFiles = temporaryDirectory();
        try {
            WineRuntimeInstaller.install(
                    new ByteArrayInputStream(createArchive(elf32I386(3), false, false, true)), appFiles);
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("preloader"));
            return;
        }
        throw new AssertionError("A rootfs without the Wine32 preloader should be rejected.");
    }

    @Test
    public void rejectsMissingWineServer() throws Exception {
        File appFiles = temporaryDirectory();
        try {
            WineRuntimeInstaller.install(
                    new ByteArrayInputStream(createArchive(elf32I386(3), false, false, false, true)), appFiles);
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("wineserver"));
            return;
        }
        throw new AssertionError("A rootfs without the i386 Wine server should be rejected.");
    }

    @Test
    public void rejectsMissingWindowsZlibDependency() throws Exception {
        File appFiles = temporaryDirectory();
        try {
            WineRuntimeInstaller.install(
                    new ByteArrayInputStream(createArchive(
                            elf32I386(3), false, false, false, false, true)), appFiles);
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("zlib1.dll"));
            return;
        }
        throw new AssertionError("A rootfs without Windows zlib1.dll should be rejected.");
    }

    @Test
    public void rejectsManifestChecksumMismatch() throws Exception {
        File appFiles = temporaryDirectory();
        try {
            WineRuntimeInstaller.install(
                    new ByteArrayInputStream(createArchive(elf32I386(3), false, true, false)), appFiles);
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("checksum"));
            return;
        }
        throw new AssertionError("A mismatched Wine binary hash should be rejected.");
    }

    private File temporaryDirectory() throws IOException {
        File base = File.createTempFile("retrowin-wine-test", "dir");
        if (!base.delete() || !base.mkdirs()) throw new IOException("Cannot create test directory.");
        return base;
    }

    private byte[] createArchive(byte[] wineBinary, boolean addTraversal, boolean corruptHash,
                                 boolean omitPreloader) throws Exception {
        return createArchive(wineBinary, addTraversal, corruptHash, omitPreloader, false);
    }

    private byte[] createArchive(byte[] wineBinary, boolean addTraversal, boolean corruptHash,
                                 boolean omitPreloader, boolean omitWineServer) throws Exception {
        return createArchive(wineBinary, addTraversal, corruptHash, omitPreloader, omitWineServer, false);
    }

    private byte[] createArchive(byte[] wineBinary, boolean addTraversal, boolean corruptHash,
                                 boolean omitPreloader, boolean omitWineServer, boolean omitZlib) throws Exception {
        String hash = sha256(wineBinary);
        String preloaderHash = hash;
        if (corruptHash) hash = "00" + hash.substring(2);
        String manifest = "format=retrowin-wine32-rootfs-v1\n"
                + "distribution=Debian 12 Bookworm\n"
                + "architecture=i386\n"
                + "wine_package_version=8.0-test\n"
                + "wine_binary_sha256=" + hash + "\n"
                + "wine_preloader=usr/lib/wine/wine-preloader\n"
                + "wine_preloader_sha256=" + preloaderHash + "\n"
                + "wine_server=usr/lib/wine/wineserver32\n"
                + "wine_server_sha256=" + hash + "\n"
                + "wine_zlib=usr/lib/i386-linux-gnu/wine/i386-windows/zlib1.dll\n"
                + "wine_zlib_sha256=" + hash + "\n";

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            entry(zip, "usr/lib/wine/wine", wineBinary);
            if (!omitPreloader) entry(zip, "usr/lib/wine/wine-preloader", wineBinary);
            if (!omitWineServer) entry(zip, "usr/lib/wine/wineserver32", wineBinary);
            entry(zip, "lib/ld-linux.so.2", new byte[]{1, 2, 3, 4});
            entry(zip, "usr/lib/i386-linux-gnu/wine/i386-windows/kernel32.dll", new byte[]{1});
            entry(zip, "usr/lib/i386-linux-gnu/wine/i386-windows/ntdll.dll", new byte[]{1});
            if (!omitZlib) entry(zip, "usr/lib/i386-linux-gnu/wine/i386-windows/zlib1.dll", wineBinary);
            entry(zip, "usr/lib/i386-linux-gnu/wine/i386-unix/ntdll.so", new byte[]{1});
            entry(zip, "usr/lib/i386-linux-gnu/wine/i386-unix/winex11.so", new byte[]{1});
            entry(zip, "usr/lib/i386-linux-gnu/wine/i386-windows/winex11.drv", new byte[]{1});
            entry(zip, "RETROWIN_WINE32_ROOTFS.txt", manifest.getBytes("UTF-8"));
            if (addTraversal) entry(zip, "../escape.txt", new byte[]{1});
        }
        return bytes.toByteArray();
    }

    private void entry(ZipOutputStream zip, String name, byte[] data) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(data);
        zip.closeEntry();
    }

    private byte[] elf32I386(int machine) {
        byte[] header = new byte[32];
        header[0] = 0x7f;
        header[1] = 'E';
        header[2] = 'L';
        header[3] = 'F';
        header[4] = 1;
        header[5] = 1;
        header[18] = (byte) (machine & 0xff);
        header[19] = (byte) ((machine >>> 8) & 0xff);
        return header;
    }

    private String sha256(byte[] data) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(data);
        StringBuilder result = new StringBuilder();
        for (byte value : hash) result.append(String.format("%02x", value & 0xff));
        return result.toString();
    }
}
