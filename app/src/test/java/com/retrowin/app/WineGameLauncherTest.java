package com.retrowin.app;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WineGameLauncherTest {
    @Test
    public void configuresWinePrefixAndAndroidX11Display() throws Exception {
        File root = temporaryDirectory("root");
        File unixDlls = new File(root, "usr/lib/i386-linux-gnu/wine/i386-unix");
        File windowsDlls = new File(root, "usr/lib/i386-linux-gnu/wine/i386-windows");
        File wineLib = new File(root, "usr/lib/wine");
        assertTrue(unixDlls.mkdirs());
        assertTrue(windowsDlls.mkdirs());
        assertTrue(wineLib.mkdirs());
        File files = temporaryDirectory("files");
        File prefix = new File(files, "prefix");
        File home = new File(files, "home");
        File temp = new File(files, "tmp");
        Map<String, String> environment = new HashMap<>();

        WineGameLauncher.configureEnvironment(
                environment, root, files, prefix, home, temp, "127.0.0.1:0");

        assertEquals(prefix.getAbsolutePath(), environment.get("WINEPREFIX"));
        assertEquals("win32", environment.get("WINEARCH"));
        assertEquals(new File(wineLib, "wineserver32").getAbsolutePath(), environment.get("WINESERVER"));
        assertEquals("127.0.0.1:0", environment.get("DISPLAY"));
        assertTrue(environment.get("BOX86_LD_LIBRARY_PATH").contains(
                new File(root, "usr/lib/i386-linux-gnu/wine/i386-unix").getAbsolutePath()));
        assertEquals(new File(root, "usr/lib/i386-linux-gnu/wine").getAbsolutePath(),
                environment.get("WINEDLLPATH"));
        assertTrue(environment.get("WINEDLLOVERRIDES").contains("winealsa.drv=d"));
        assertTrue(environment.get("WINEDLLOVERRIDES").contains("dsound=d"));
        assertEquals("dummy", environment.get("SDL_AUDIODRIVER"));
        assertFalse(environment.containsKey("PULSE_SERVER"));
    }

    @Test
    public void installsWindowsRuntimeDependenciesIntoPrefixSystem32() throws Exception {
        File root = temporaryDirectory("runtime-root");
        File zlib = new File(root, "usr/lib/i386-linux-gnu/wine/zlib1.dll");
        assertTrue(zlib.getParentFile().mkdirs());
        try (java.io.FileOutputStream output = new java.io.FileOutputStream(zlib)) {
            output.write(new byte[]{10, 20, 30, 40, 50});
        }

        File prefix = temporaryDirectory("wine-prefix");
        WineGameLauncher.installWindowsRuntimeDependencies(root, prefix);

        File installed = new File(prefix, "drive_c/windows/system32/zlib1.dll");
        assertTrue(installed.isFile());
        assertEquals(5L, installed.length());
        try (java.io.FileInputStream input = new java.io.FileInputStream(installed)) {
            assertEquals(10, input.read());
            assertEquals(20, input.read());
            assertEquals(30, input.read());
            assertEquals(40, input.read());
            assertEquals(50, input.read());
        }
    }

    @Test
    public void rejectsMissingWindowsRuntimeDependencies() throws Exception {
        File root = temporaryDirectory("runtime-root");
        File prefix = temporaryDirectory("wine-prefix");
        try {
            WineGameLauncher.installWindowsRuntimeDependencies(root, prefix);
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("zlib1.dll"));
            return;
        }
        throw new AssertionError("A runtime without Windows zlib1.dll should be rejected.");
    }

    @Test
    public void rejectsRemoteX11Hosts() throws Exception {
        try {
            WineGameLauncher.verifyLocalDisplay("192.0.2.10:0");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("local X11"));
            return;
        }
        throw new AssertionError("A remote X11 host should not be accepted.");
    }

    @Test
    public void rejectsMalformedDisplayNumber() throws Exception {
        try {
            WineGameLauncher.verifyLocalDisplay("127.0.0.1:not-a-number");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("display number"));
            return;
        }
        throw new AssertionError("A malformed display number should not be accepted.");
    }

    private File temporaryDirectory(String name) throws IOException {
        File directory = File.createTempFile("retrowin-" + name, ".dir");
        if (!directory.delete() || !directory.mkdirs()) {
            throw new IOException("Cannot create test directory.");
        }
        return directory;
    }
}
