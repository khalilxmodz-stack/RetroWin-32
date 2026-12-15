package com.retrowin.app;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Map;

/** Starts 32-bit Windows PE files through Wine (i386) and Box86 (ARM32). */
final class WineGameLauncher {
    private WineGameLauncher() { }

    static Process start(File appFiles, File rootfs, File box86, File gameDirectory,
                         String executableName, String display, File logFile)
            throws IOException {
        String validation = WineRuntimeInstaller.validate(rootfs);
        if (validation != null) throw new IOException(validation);
        if (box86 == null || !box86.isFile() || !box86.canExecute()) {
            throw new IOException("Box86 is not ready on this device.");
        }
        if (gameDirectory == null || !gameDirectory.isDirectory()) {
            throw new IOException("The private game working directory is missing.");
        }
        if (executableName == null || executableName.trim().isEmpty()) {
            throw new IOException("Invalid Windows executable path.");
        }

        String relativePath = executableName.replace('\\', '/');
        if (relativePath.startsWith("/") || relativePath.indexOf('\0') >= 0) {
            throw new IOException("Invalid Windows executable path.");
        }
        for (String part : relativePath.split("/")) {
            if (part.isEmpty() || ".".equals(part) || "..".equals(part)) {
                throw new IOException("Unsafe component in Windows executable path.");
            }
        }
        File executable = new File(gameDirectory,
                relativePath.replace('/', File.separatorChar)).getCanonicalFile();
        String gamePath = gameDirectory.getCanonicalPath() + File.separator;
        if (!executable.getPath().startsWith(gamePath) || !executable.isFile()) {
            throw new IOException("The selected Windows EXE is missing from the copied game folder.");
        }
        PeExecutableInspector.PeInfo peInfo;
        try (FileInputStream input = new FileInputStream(executable)) {
            peInfo = PeExecutableInspector.inspect(input);
        }
        if (!peInfo.isX86) {
            throw new IOException("Only Windows 32-bit x86 PE32 executables can run in RetroWin 32.");
        }

        verifyLocalDisplay(display);

        File wine = new File(rootfs, "usr/lib/wine/wine");
        if (!wine.isFile()) throw new IOException("The Wine32 loader is missing.");
        File prefix = new File(appFiles, "wineprefix32");
        File home = new File(appFiles, "wine-home");
        File temp = new File(appFiles, "wine-tmp");
        ensureDirectory(prefix);
        ensureDirectory(home);
        ensureDirectory(temp);
        installWindowsRuntimeDependencies(rootfs, prefix);
        if (logFile != null) {
            File parent = logFile.getParentFile();
            if (parent != null) ensureDirectory(parent);
        }

        ProcessBuilder builder = new ProcessBuilder(
                box86.getAbsolutePath(), wine.getAbsolutePath(), executable.getAbsolutePath());
        File workingDirectory = executable.getParentFile();
        if (workingDirectory == null || !workingDirectory.isDirectory()) {
            throw new IOException("The Windows executable working directory is missing.");
        }
        builder.directory(workingDirectory);
        builder.redirectErrorStream(true);
        // MainActivity drains the merged stdout/stderr stream into the log file.

        configureEnvironment(builder.environment(), rootfs, appFiles,
                prefix, home, temp, display);

        try {
            return builder.start();
        } catch (IOException error) {
            throw new IOException("Could not start Box86/Wine: " + error.getMessage(), error);
        }
    }

    /**
     * Copies Windows-side runtime DLLs into the Wine prefix. PE dependency
     * lookup searches the Windows system32 directory; WINEDLLPATH alone is
     * used for Wine's builtin/Unix module directories.
     */
    static void installWindowsRuntimeDependencies(File rootfs, File prefix) throws IOException {
        File source = new File(rootfs, "usr/lib/i386-linux-gnu/wine/zlib1.dll");
        if (!source.isFile()) {
            throw new IOException("Wine's Windows zlib1.dll dependency is missing from the runtime.");
        }

        File system32 = new File(prefix, "drive_c/windows/system32");
        ensureDirectory(system32);
        File target = new File(system32, "zlib1.dll");
        byte[] buffer = new byte[32768];
        try (FileInputStream input = new FileInputStream(source);
             java.io.FileOutputStream output = new java.io.FileOutputStream(target, false)) {
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            output.flush();
        }
    }

    static void configureEnvironment(Map<String, String> environment, File rootfs,
                                     File appFiles, File prefix, File home, File temp,
                                     String display) {
        File wineLib = new File(rootfs, "usr/lib/wine");
        File unixDlls = new File(rootfs, "usr/lib/i386-linux-gnu/wine/i386-unix");
        File windowsDlls = new File(rootfs, "usr/lib/i386-linux-gnu/wine/i386-windows");
        String nativeLibraries = joinExisting(
                new File(rootfs, "lib"),
                new File(rootfs, "lib/i386-linux-gnu"),
                new File(rootfs, "usr/lib"),
                new File(rootfs, "usr/lib/i386-linux-gnu"),
                unixDlls,
                wineLib
        );

        environment.put("BOX86_LD_LIBRARY_PATH", nativeLibraries);
        environment.put("BOX86_PATH", wineLib.getAbsolutePath()
                + File.pathSeparator + new File(rootfs, "usr/bin").getAbsolutePath());
        environment.put("BOX86_NOBANNER", "1");
        environment.put("BOX86_PREFER_WRAPPED", "1");
        environment.put("BOX86_LOG", "0");

        // WINEDLLPATH is the Wine installation base directory. Wine appends
        // /i386-windows for PE builtins and /i386-unix for Unix modules itself.
        environment.put("WINEDLLPATH",
                new File(rootfs, "usr/lib/i386-linux-gnu/wine").getAbsolutePath());
        environment.put("WINESERVER", new File(wineLib, "wineserver32").getAbsolutePath());
        environment.put("WINEPREFIX", prefix.getAbsolutePath());
        environment.put("WINEARCH", "win32");
        environment.put("WINEDEBUG", "-all,+err");
        environment.put("WINEESYNC", "0");
        environment.put("WINEFSYNC", "0");
        environment.put("WINEDLLOVERRIDES",
                "winealsa.drv=d;winepulse.drv=d;wineoss.drv=d;dsound=d");

        environment.put("HOME", home.getAbsolutePath());
        environment.put("TMPDIR", temp.getAbsolutePath());
        environment.put("XDG_CACHE_HOME", new File(home, ".cache").getAbsolutePath());
        environment.put("PATH", wineLib.getAbsolutePath()
                + File.pathSeparator + new File(rootfs, "usr/bin").getAbsolutePath()
                + File.pathSeparator + "/system/bin");
        environment.put("DISPLAY", display);
        environment.put("SDL_AUDIODRIVER", "dummy");

        File xAuthority = new File(new File(appFiles, "x11"), "Xauthority");
        if (xAuthority.isFile()) {
            environment.put("XAUTHORITY", xAuthority.getAbsolutePath());
        } else {
            environment.remove("XAUTHORITY");
        }
    }

    static void verifyLocalDisplay(String display) throws IOException {
        if (display == null || display.trim().isEmpty()) {
            throw new IOException("No X11 display is configured. Set DISPLAY to 127.0.0.1:0.");
        }
        String value = display.trim();
        int separator = value.lastIndexOf(':');
        if (separator <= 0) throw new IOException("DISPLAY must use 127.0.0.1:0 format.");
        String host = value.substring(0, separator);
        if (!"127.0.0.1".equals(host) && !"localhost".equalsIgnoreCase(host)) {
            throw new IOException("For safety, RetroWin accepts only a local X11 display.");
        }

        String number = value.substring(separator + 1);
        int dot = number.indexOf('.');
        if (dot >= 0) number = number.substring(0, dot);
        final int displayNumber;
        try {
            displayNumber = Integer.parseInt(number);
        } catch (NumberFormatException error) {
            throw new IOException("Invalid X11 display number.", error);
        }
        if (displayNumber < 0 || displayNumber > 99) {
            throw new IOException("X11 display number is outside the supported range.");
        }

        int port = 6000 + displayNumber;
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 1200);
        } catch (IOException error) {
            throw new IOException("X11 display " + value + " is not reachable. Start Termux:X11 "
                    + "and its local socat bridge, then retry.", error);
        }
    }

    private static String joinExisting(File... directories) {
        StringBuilder result = new StringBuilder();
        for (File directory : directories) {
            if (!directory.isDirectory()) continue;
            if (result.length() > 0) result.append(File.pathSeparator);
            result.append(directory.getAbsolutePath());
        }
        return result.toString();
    }

    private static void ensureDirectory(File directory) throws IOException {
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IOException("Cannot create private Wine directory: " + directory.getName());
        }
    }
}
