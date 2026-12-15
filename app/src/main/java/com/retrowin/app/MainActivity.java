package com.retrowin.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;

import androidx.documentfile.provider.DocumentFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {
    private static final int REQUEST_GAME_FOLDER = 101;
    private static final int REQUEST_WINE_ARCHIVE = 102;
    private static final int REQUEST_XAUTHORITY = 103;
    private static final String PREFS = "retrowin_library";
    private static final String KEY_TREE_URI = "game_tree_uri";
    private static final String KEY_DISPLAY = "x11_display";

    private static final int BG = Color.rgb(8, 10, 14);
    private static final int PANEL = Color.rgb(18, 22, 29);
    private static final int TEXT = Color.rgb(242, 245, 239);
    private static final int MUTED = Color.rgb(145, 155, 165);
    private static final int GREEN = Color.rgb(164, 243, 107);
    private static final int BORDER = Color.rgb(42, 50, 60);

    private final ExecutorService scanner = Executors.newSingleThreadExecutor();
    private final ExecutorService gameExecutor = Executors.newSingleThreadExecutor();
    private final List<GameItem> games = new ArrayList<>();
    private volatile Process runningGame;

    private LinearLayout libraryList;
    private EditText searchInput;
    private TextView filterAll;
    private TextView filterX86;
    private TextView filterOther;
    private String architectureFilter = "ALL";
    private TextView countView;
    private TextView statusView;
    private TextView folderView;
    private TextView engineView;
    private TextView wineStatusView;
    private TextView displayView;
    private TextView launchStatusView;
    private String box86RuntimeStatus = "BOX86 / NOT CHECKED";

    static {
        System.loadLibrary("retrowin");
    }

    private static native String nativeEngineStatus();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        buildScreen();
        initializeBox86Runtime();

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String saved = prefs.getString(KEY_TREE_URI, null);
        if (saved != null && !saved.isEmpty()) {
            folderView.setText("SOURCE  /  " + saved);
            scanFolder(Uri.parse(saved));
        } else {
            renderGames();
        }
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(20), dp(20), dp(30));
        scroll.addView(page, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.HORIZONTAL);
        brand.setGravity(Gravity.CENTER_VERTICAL);

        TextView logo = text("RETROWIN", 20, TEXT, true);
        logo.setLetterSpacing(0.06f);
        brand.addView(logo);

        TextView version = text("32", 12, BG, true);
        version.setGravity(Gravity.CENTER);
        version.setPadding(dp(7), dp(4), dp(7), dp(4));
        version.setBackground(round(GREEN, 7));
        LinearLayout.LayoutParams versionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        versionParams.leftMargin = dp(8);
        brand.addView(version, versionParams);

        header.addView(brand, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        TextView architecture = text("ARMV7  /  ANDROID", 10, GREEN, true);
        architecture.setPadding(dp(10), dp(8), dp(10), dp(8));
        architecture.setBackground(round(Color.rgb(24, 39, 25), 18));
        header.addView(architecture);
        page.addView(header);

        TextView eyebrow = text("THE CLASSIC PC GAME HUB", 10, GREEN, true);
        eyebrow.setLetterSpacing(0.16f);
        LinearLayout.LayoutParams eyebrowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        eyebrowParams.topMargin = dp(34);
        page.addView(eyebrow, eyebrowParams);

        TextView headline = text("Your old games.\nA new home.", 34, TEXT, true);
        headline.setLineSpacing(dp(1), 1.0f);
        LinearLayout.LayoutParams headlineParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headlineParams.topMargin = dp(10);
        page.addView(headline, headlineParams);

        TextView intro = text(
                "Build your library of classic Windows games. RetroWin checks each EXE and identifies its Windows CPU architecture.",
                14, MUTED, false
        );
        intro.setLineSpacing(dp(4), 1.0f);
        LinearLayout.LayoutParams introParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        introParams.topMargin = dp(10);
        page.addView(intro, introParams);

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(18), dp(18), dp(18), dp(18));
        hero.setBackground(roundGradient(
                new int[]{Color.rgb(31, 47, 34), Color.rgb(19, 26, 28)}, 18
        ));
        LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        heroParams.topMargin = dp(26);
        page.addView(hero, heroParams);

        TextView heroTag = text("YOUR LIBRARY  /  LOCAL STORAGE", 10, GREEN, true);
        heroTag.setLetterSpacing(0.10f);
        hero.addView(heroTag);

        TextView heroTitle = text("Bring your classics together.", 20, TEXT, true);
        LinearLayout.LayoutParams heroTitleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        heroTitleParams.topMargin = dp(10);
        hero.addView(heroTitle, heroTitleParams);

        TextView heroBody = text(
                "Choose a game folder. RetroWin will look inside it for Windows .exe files.",
                13, Color.rgb(190, 200, 188), false
        );
        heroBody.setLineSpacing(dp(3), 1.0f);
        LinearLayout.LayoutParams heroBodyParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        heroBodyParams.topMargin = dp(7);
        hero.addView(heroBody, heroBodyParams);

        TextView addButton = button("+   ADD GAME FOLDER", GREEN, BG);
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        addParams.topMargin = dp(18);
        hero.addView(addButton, addParams);
        addButton.setOnClickListener(v -> chooseGameFolder());

        folderView = text("SOURCE  /  NO FOLDER SELECTED", 10, MUTED, false);
        folderView.setMaxLines(2);
        LinearLayout.LayoutParams folderParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        folderParams.topMargin = dp(12);
        page.addView(folderView, folderParams);

        LinearLayout sectionHeader = new LinearLayout(this);
        sectionHeader.setGravity(Gravity.CENTER_VERTICAL);
        sectionHeader.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams sectionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sectionParams.topMargin = dp(30);
        page.addView(sectionHeader, sectionParams);

        TextView libraryTitle = text("YOUR LIBRARY", 13, TEXT, true);
        libraryTitle.setLetterSpacing(0.10f);
        sectionHeader.addView(libraryTitle, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        countView = text("00 GAMES", 10, GREEN, true);
        sectionHeader.addView(countView);

        searchInput = new EditText(this);
        searchInput.setSingleLine(true);
        searchInput.setTextSize(13);
        searchInput.setTextColor(TEXT);
        searchInput.setHintTextColor(MUTED);
        searchInput.setHint("Search game title or EXE filename");
        searchInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        searchInput.setPadding(dp(14), dp(11), dp(14), dp(11));
        searchInput.setBackground(round(PANEL, 12));
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        searchParams.topMargin = dp(12);
        page.addView(searchInput, searchParams);

        LinearLayout filterRow = new LinearLayout(this);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        filterRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams filterRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        filterRowParams.topMargin = dp(10);
        page.addView(filterRow, filterRowParams);

        filterAll = filterChip("ALL", "ALL");
        filterX86 = filterChip("32-BIT x86", "X86");
        filterOther = filterChip("OTHER TYPES", "OTHER");
        filterRow.addView(filterAll);
        addFilterSpacing(filterRow);
        filterRow.addView(filterX86);
        addFilterSpacing(filterRow);
        filterRow.addView(filterOther);
        updateFilterStyles();

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderGames();
            }

            @Override
            public void afterTextChanged(Editable editable) { }
        });

        libraryList = new LinearLayout(this);
        libraryList.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        listParams.topMargin = dp(13);
        page.addView(libraryList, listParams);

        statusView = text("READY  /  ADD A FOLDER TO SCAN FOR EXE FILES", 10, MUTED, false);
        statusView.setLineSpacing(dp(3), 1.0f);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusParams.topMargin = dp(18);
        page.addView(statusView, statusParams);

        engineView = text("BOX86  /  CHECKING ARM32 RUNTIME...", 10, MUTED, true);
        LinearLayout.LayoutParams engineParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        engineParams.topMargin = dp(14);
        page.addView(engineView, engineParams);

        wineStatusView = text("WINE32  /  NOT INSTALLED", 10, MUTED, true);
        LinearLayout.LayoutParams wineStatusParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wineStatusParams.topMargin = dp(18);
        page.addView(wineStatusView, wineStatusParams);

        TextView importWineButton = button("+   IMPORT WINE32 ROOTFS (.ZIP)", GREEN, BG);
        LinearLayout.LayoutParams importWineParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        importWineParams.topMargin = dp(10);
        page.addView(importWineButton, importWineParams);
        importWineButton.setOnClickListener(v -> chooseWineRuntimeArchive());

        TextView testWineButton = button("TEST WINE THROUGH BOX86", PANEL, TEXT);
        LinearLayout.LayoutParams testWineParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        testWineParams.topMargin = dp(8);
        page.addView(testWineButton, testWineParams);
        testWineButton.setOnClickListener(v -> testWineRuntime());

        displayView = text("DISPLAY  /  " + currentDisplay(), 10, MUTED, true);
        LinearLayout.LayoutParams displayViewParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        displayViewParams.topMargin = dp(18);
        page.addView(displayView, displayViewParams);

        TextView displaySettingsButton = button("SET DISPLAY ADDRESS", PANEL, TEXT);
        LinearLayout.LayoutParams displaySettingsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        displaySettingsParams.topMargin = dp(8);
        page.addView(displaySettingsButton, displaySettingsParams);
        displaySettingsButton.setOnClickListener(v -> showDisplaySettings());

        TextView displayHelpButton = button("ANDROID X11 DISPLAY SETUP", PANEL, TEXT);
        LinearLayout.LayoutParams displayHelpParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        displayHelpParams.topMargin = dp(8);
        page.addView(displayHelpButton, displayHelpParams);
        displayHelpButton.setOnClickListener(v -> showDisplayHelp());

        TextView importXAuthorityButton = button("IMPORT XAUTHORITY FILE (OPTIONAL)", PANEL, TEXT);
        LinearLayout.LayoutParams authParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        authParams.topMargin = dp(8);
        page.addView(importXAuthorityButton, authParams);
        importXAuthorityButton.setOnClickListener(v -> chooseXAuthorityFile());

        TextView run2dTestButton = button("RUN WINDOWS 2D WINDOW TEST", GREEN, BG);
        LinearLayout.LayoutParams run2dParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        run2dParams.topMargin = dp(16);
        page.addView(run2dTestButton, run2dParams);
        run2dTestButton.setOnClickListener(v -> runWindows2dTest());

        launchStatusView = text("GAME  /  NOT RUNNING", 10, MUTED, true);
        LinearLayout.LayoutParams launchStatusParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        launchStatusParams.topMargin = dp(12);
        page.addView(launchStatusView, launchStatusParams);

        TextView stopGameButton = button("STOP RUNNING GAME", PANEL, TEXT);
        LinearLayout.LayoutParams stopGameParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        stopGameParams.topMargin = dp(8);
        page.addView(stopGameButton, stopGameParams);
        stopGameButton.setOnClickListener(v -> stopRunningGame());

        updateWineRuntimeLabel();

        View divider = new View(this);
        divider.setBackgroundColor(BORDER);
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        dividerParams.topMargin = dp(26);
        page.addView(divider, dividerParams);

        TextView footer = text(
                "RETROWIN 32  •  EXPERIMENTAL WINDOWS RUNTIME\nWindows x86 games run through Wine + Box86. Graphics use a local X11 display. SOUND IS NOT SUPPORTED AND WILL REMAIN DISABLED.",
                10, MUTED, false
        );
        footer.setLineSpacing(dp(4), 1.0f);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerParams.topMargin = dp(14);
        page.addView(footer, footerParams);

        setContentView(scroll);
    }

    private void initializeBox86Runtime() {
        scanner.execute(() -> {
            boolean neon = cpuHasNeon();
            String assetName = neon ? "runtime/box86-neon" : "runtime/box86-interpreter";
            String variant = neon ? "ARMV7 NEON DYNAREC" : "ARMV7 INTERPRETER";
            try {
                File runtimeDir = new File(getFilesDir(), "runtime");
                if (!runtimeDir.exists() && !runtimeDir.mkdirs()) {
                    throw new IOException("Cannot create the private runtime directory.");
                }

                File executable = new File(runtimeDir, "box86");
                try (InputStream input = getAssets().open(assetName);
                     FileOutputStream output = new FileOutputStream(executable, false)) {
                    byte[] buffer = new byte[32768];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        output.write(buffer, 0, count);
                    }
                    output.flush();
                }

                if (!executable.setExecutable(true, true) && !executable.canExecute()) {
                    throw new IOException("Android did not allow Box86 to become executable.");
                }

                Process process = new ProcessBuilder(executable.getAbsolutePath(), "--version")
                        .redirectErrorStream(true)
                        .start();
                StringBuilder versionOutput = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (versionOutput.length() < 1200) {
                            versionOutput.append(line).append('\n');
                        }
                    }
                }
                int exitCode = process.waitFor();
                if (exitCode != 0) {
                    throw new IOException("Box86 version check exited with code " + exitCode);
                }

                String summary = "BOX86  /  READY  /  " + variant + "  •  "
                        + (WineRuntimeInstaller.isInstalled(getFilesDir())
                        ? "WINE32 INSTALLED" : "WINE32 NOT INSTALLED");
                box86RuntimeStatus = summary + "\n" + versionOutput.toString().trim();
                runOnUiThread(() -> {
                    if (engineView != null) engineView.setText(summary);
                });
            } catch (Exception error) {
                box86RuntimeStatus = "BOX86  /  STARTUP FAILED  /  " + safeMessage(error);
                runOnUiThread(() -> {
                    if (engineView != null) engineView.setText(box86RuntimeStatus);
                });
            }
        });
    }

    private boolean cpuHasNeon() {
        try (BufferedReader reader = new BufferedReader(new FileReader("/proc/cpuinfo"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String lower = line.toLowerCase(Locale.ROOT);
                if (lower.startsWith("features") || lower.startsWith("flags")) {
                    return lower.matches(".*\\bneon\\b.*");
                }
            }
        } catch (IOException ignored) {
            // If CPU features cannot be read, use the conservative interpreter build.
        }
        return false;
    }

    private void chooseWineRuntimeArchive() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_WINE_ARCHIVE);
    }

    private void installWineRuntime(Uri archiveUri) {
        if (wineStatusView != null) {
            wineStatusView.setText("WINE32  /  IMPORTING ROOTFS ARCHIVE...");
        }
        scanner.execute(() -> {
            try (InputStream input = getContentResolver().openInputStream(archiveUri)) {
                if (input == null) throw new IOException("Unable to open the selected ZIP archive.");
                File rootfs = WineRuntimeInstaller.install(input, getFilesDir());
                runOnUiThread(() -> {
                    updateWineRuntimeLabel();
                    if (wineStatusView != null) {
                        wineStatusView.setText("WINE32  /  ROOTFS INSTALLED  /  TESTING THROUGH BOX86...");
                    }
                });
                String version = runWineVersionCheck(rootfs);
                runOnUiThread(() -> {
                    if (wineStatusView != null) {
                        wineStatusView.setText("WINE32  /  BOX86 TEST PASSED  /  " + version);
                    }
                    if (engineView != null) {
                        engineView.setText("BOX86 / READY  •  WINE32 / " + version);
                    }
                });
            } catch (Exception error) {
                String message = "WINE32  /  IMPORT OR STARTUP FAILED  /  " + safeMessage(error);
                runOnUiThread(() -> {
                    if (wineStatusView != null) wineStatusView.setText(message);
                    updateWineRuntimeLabel();
                });
            }
        });
    }

    private void testWineRuntime() {
        scanner.execute(() -> {
            try {
                File rootfs = WineRuntimeInstaller.getRoot(getFilesDir());
                String version = runWineVersionCheck(rootfs);
                runOnUiThread(() -> {
                    if (wineStatusView != null) {
                        wineStatusView.setText("WINE32  /  BOX86 TEST PASSED  /  " + version);
                    }
                });
            } catch (Exception error) {
                String message = "WINE32  /  TEST FAILED  /  " + safeMessage(error);
                runOnUiThread(() -> {
                    if (wineStatusView != null) wineStatusView.setText(message);
                });
            }
        });
    }

    private String runWineVersionCheck(File rootfs) throws Exception {
        String validation = WineRuntimeInstaller.validate(rootfs);
        if (validation != null) throw new IOException(validation);

        File box86 = new File(new File(getFilesDir(), "runtime"), "box86");
        if (!box86.isFile() || !box86.canExecute()) {
            throw new IOException("Box86 runtime is not ready on this device.");
        }

        File wine = new File(rootfs, "usr/lib/wine/wine");
        File prefix = new File(getFilesDir(), "wineprefix32");
        File home = new File(getFilesDir(), "wine-home");
        File temp = new File(getCacheDir(), "wine-tmp");
        if (!prefix.exists() && !prefix.mkdirs()) throw new IOException("Cannot create Wine prefix directory.");
        if (!home.exists() && !home.mkdirs()) throw new IOException("Cannot create Wine home directory.");
        if (!temp.exists() && !temp.mkdirs()) throw new IOException("Cannot create Wine temporary directory.");

        String nativeWineLibs = joinPaths(
                new File(rootfs, "lib"),
                new File(rootfs, "lib/i386-linux-gnu"),
                new File(rootfs, "usr/lib"),
                new File(rootfs, "usr/lib/i386-linux-gnu"),
                new File(rootfs, "usr/lib/i386-linux-gnu/wine/i386-unix"),
                new File(rootfs, "usr/lib/wine")
        );
        File wineDllRoot = new File(rootfs, "usr/lib/i386-linux-gnu/wine");
        File wineServer = new File(rootfs, "usr/lib/wine/wineserver32");
        if (!new File(wineDllRoot, "zlib1.dll").isFile()) {
            throw new IOException("Wine32 rootfs is incomplete: the i386 zlib1.dll dependency is missing. Re-import the latest Wine32 rootfs ZIP.");
        }

        ProcessBuilder builder = new ProcessBuilder(
                box86.getAbsolutePath(), wine.getAbsolutePath(), "--version");
        builder.redirectErrorStream(true);
        java.util.Map<String, String> environment = builder.environment();
        environment.put("BOX86_LD_LIBRARY_PATH", nativeWineLibs);
        environment.put("BOX86_PATH", new File(rootfs, "usr/lib/wine").getAbsolutePath()
                + ":" + new File(rootfs, "usr/bin").getAbsolutePath());
        environment.put("BOX86_LOG", "1");
        environment.put("BOX86_NOBANNER", "1");
        environment.put("BOX86_PREFER_WRAPPED", "1");
        environment.put("WINEDLLPATH", wineDllRoot.getAbsolutePath());
        environment.put("WINESERVER", wineServer.getAbsolutePath());
        environment.put("WINEDLLOVERRIDES", "winealsa.drv=d;winepulse.drv=d;wineoss.drv=d;dsound=d");
        environment.put("WINEPREFIX", prefix.getAbsolutePath());
        environment.put("WINEARCH", "win32");
        environment.put("WINEDEBUG", "-all,+err");
        environment.put("WINEESYNC", "0");
        environment.put("WINEFSYNC", "0");
        environment.put("HOME", home.getAbsolutePath());
        environment.put("TMPDIR", temp.getAbsolutePath());
        environment.put("PATH", new File(rootfs, "usr/bin").getAbsolutePath() + ":/system/bin");

        Process process = builder.start();
        AtomicBoolean finished = new AtomicBoolean(false);
        Thread watchdog = new Thread(() -> {
            try {
                Thread.sleep(30000L);
                if (!finished.get()) process.destroy();
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }, "RetroWin-Wine-watchdog");
        watchdog.setDaemon(true);
        watchdog.start();

        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (output.length() < 3500) output.append(line).append('\n');
            }
        } finally {
            finished.set(true);
            watchdog.interrupt();
        }

        int exitCode = process.waitFor();
        if (exitCode != 0) {
            String details = output.toString().trim();
            throw new IOException("Box86/Wine exited with code " + exitCode
                    + (details.isEmpty() ? "" : " — " + details));
        }
        String result = output.toString().trim();
        if (result.isEmpty()) throw new IOException("Wine returned no version output.");
        return result.replace('\n', ' ').replace('\r', ' ');
    }

    private String joinPaths(File... paths) {
        StringBuilder result = new StringBuilder();
        for (File path : paths) {
            if (!path.isDirectory()) continue;
            if (result.length() > 0) result.append(':');
            result.append(path.getAbsolutePath());
        }
        return result.toString();
    }

    private void updateWineRuntimeLabel() {
        if (wineStatusView == null) return;
        String error = WineRuntimeInstaller.validate(WineRuntimeInstaller.getRoot(getFilesDir()));
        wineStatusView.setText(error == null
                ? "WINE32  /  ROOTFS INSTALLED  /  NOT YET TESTED"
                : "WINE32  /  NOT INSTALLED  /  IMPORT ROOTFS ZIP");
    }

    private void chooseGameFolder() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_GAME_FOLDER);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_XAUTHORITY) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                importXAuthority(data.getData());
            }
            return;
        }

        if (requestCode == REQUEST_WINE_ARCHIVE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                installWineRuntime(data.getData());
            }
            return;
        }

        if (requestCode != REQUEST_GAME_FOLDER || resultCode != RESULT_OK
                || data == null || data.getData() == null) {
            return;
        }

        Uri treeUri = data.getData();
        int flags = data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION;
        try {
            getContentResolver().takePersistableUriPermission(treeUri, flags);
        } catch (SecurityException ignored) {
            // Some document providers do not offer persistable permissions.
        }

        getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit().putString(KEY_TREE_URI, treeUri.toString()).apply();
        folderView.setText("SOURCE  /  " + treeUri);
        scanFolder(treeUri);
    }

    private void scanFolder(Uri treeUri) {
        statusView.setText("SCANNING  /  SEARCHING FOR WINDOWS EXECUTABLES...");
        scanner.execute(() -> {
            List<GameItem> found = new ArrayList<>();
            try {
                DocumentFile root = DocumentFile.fromTreeUri(this, treeUri);
                if (root == null || !root.canRead()) {
                    throw new IllegalStateException("This folder cannot be read.");
                }
                scanDirectory(root, found, 0, root, "");
                int x86Count = 0;
                int x64Count = 0;
                for (GameItem game : found) {
                    if (game.peInfo.isX86) x86Count++;
                    if (game.peInfo.isX64) x64Count++;
                }
                final int detectedX86 = x86Count;
                final int detectedX64 = x64Count;
                runOnUiThread(() -> {
                    games.clear();
                    games.addAll(found);
                    renderGames();
                    statusView.setText(found.isEmpty()
                            ? "SCAN COMPLETE  /  NO EXE FILES FOUND"
                            : "SCAN COMPLETE  /  " + found.size() + " EXE  •  "
                                    + detectedX86 + " WIN32 x86  •  "
                                    + detectedX64 + " WIN64 x64");
                });
            } catch (Exception error) {
                runOnUiThread(() -> statusView.setText(
                        "SCAN FAILED  /  " + safeMessage(error)));
            }
        });
    }

    private void scanDirectory(DocumentFile directory, List<GameItem> found, int depth,
                               DocumentFile sourceRoot, String relativeDirectory) {
        if (depth > 9 || found.size() >= 2500) return;

        DocumentFile[] children;
        try {
            children = directory.listFiles();
        } catch (Exception ignored) {
            return;
        }

        for (DocumentFile child : children) {
            if (found.size() >= 2500) return;
            try {
                if (child.isDirectory()) {
                    String childName = child.getName();
                    if (childName != null && !childName.isEmpty()) {
                        scanDirectory(child, found, depth + 1, sourceRoot,
                                relativeDirectory + childName + "/");
                    }
                } else if (child.isFile()) {
                    String filename = child.getName();
                    if (filename != null && filename.toLowerCase(Locale.ROOT).endsWith(".exe")) {
                        Uri executableUri = child.getUri();
                        PeExecutableInspector.PeInfo peInfo = inspectPortableExecutable(executableUri);
                        found.add(new GameItem(
                                prettyGameName(filename), filename, executableUri,
                                sourceRoot, relativeDirectory + filename, peInfo));
                    }
                }
            } catch (SecurityException ignored) {
                // Skip folders/files that a document provider refuses to expose.
            }
        }
    }

    private PeExecutableInspector.PeInfo inspectPortableExecutable(Uri uri) {
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                return PeExecutableInspector.PeInfo.unknown("Unable to open executable");
            }
            return PeExecutableInspector.inspect(input);
        } catch (IOException | SecurityException ignored) {
            return PeExecutableInspector.PeInfo.unknown("Unable to read PE header");
        }
    }

    private void renderGames() {
        if (libraryList == null) return;
        libraryList.removeAllViews();

        String query = searchInput == null ? "" :
                searchInput.getText().toString().trim().toLowerCase(Locale.ROOT);
        List<GameItem> visibleGames = new ArrayList<>();
        for (GameItem game : games) {
            boolean matchesQuery = query.isEmpty()
                    || game.title.toLowerCase(Locale.ROOT).contains(query)
                    || game.filename.toLowerCase(Locale.ROOT).contains(query);
            boolean matchesArchitecture = "ALL".equals(architectureFilter)
                    || ("X86".equals(architectureFilter) && game.peInfo.isX86)
                    || ("OTHER".equals(architectureFilter) && !game.peInfo.isX86);
            if (matchesQuery && matchesArchitecture) visibleGames.add(game);
        }

        countView.setText(visibleGames.size() == games.size()
                ? String.format(Locale.US, "%02d GAMES", games.size())
                : String.format(Locale.US, "%02d / %02d", visibleGames.size(), games.size()));

        if (visibleGames.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(18), dp(28), dp(18), dp(28));
            empty.setBackground(round(PANEL, 16));

            TextView icon = text("⌁", 30, GREEN, true);
            empty.addView(icon);

            boolean libraryEmpty = games.isEmpty();
            TextView title = text(libraryEmpty ? "Your library is waiting"
                    : "No matching games", 16, TEXT, true);
            LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            titleParams.topMargin = dp(8);
            empty.addView(title, titleParams);

            TextView detail = text(libraryEmpty
                    ? "Add a folder to discover your .exe games."
                    : "Try another search or select the ALL filter.",
                    12, MUTED, false);
            LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            detailParams.topMargin = dp(5);
            empty.addView(detail, detailParams);
            libraryList.addView(empty);
            return;
        }

        for (GameItem game : visibleGames) {
            libraryList.addView(gameRow(game));
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams)
                    libraryList.getChildAt(libraryList.getChildCount() - 1).getLayoutParams();
            params.bottomMargin = dp(9);
            libraryList.getChildAt(libraryList.getChildCount() - 1).setLayoutParams(params);
        }
    }

    private TextView filterChip(String label, String filter) {
        TextView chip = text(label, 10, MUTED, true);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(12), dp(9), dp(12), dp(9));
        chip.setBackground(round(PANEL, 10));
        chip.setOnClickListener(v -> {
            architectureFilter = filter;
            updateFilterStyles();
            renderGames();
        });
        return chip;
    }

    private void addFilterSpacing(LinearLayout row) {
        View spacer = new View(this);
        row.addView(spacer, new LinearLayout.LayoutParams(dp(7), dp(1)));
    }

    private void updateFilterStyles() {
        if (filterAll == null || filterX86 == null || filterOther == null) return;
        styleFilterChip(filterAll, "ALL".equals(architectureFilter));
        styleFilterChip(filterX86, "X86".equals(architectureFilter));
        styleFilterChip(filterOther, "OTHER".equals(architectureFilter));
    }

    private void styleFilterChip(TextView chip, boolean active) {
        chip.setTextColor(active ? BG : MUTED);
        chip.setBackground(round(active ? GREEN : PANEL, 10));
    }

    private View gameRow(GameItem game) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(13), dp(13), dp(13), dp(13));
        row.setBackground(round(PANEL, 14));

        TextView tile = text(shortMark(game.title), 14, GREEN, true);
        tile.setGravity(Gravity.CENTER);
        tile.setBackground(round(Color.rgb(34, 48, 37), 11));
        row.addView(tile, new LinearLayout.LayoutParams(dp(45), dp(45)));

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        detailParams.leftMargin = dp(12);
        row.addView(details, detailParams);

        TextView name = text(game.title, 14, TEXT, true);
        details.addView(name);
        TextView filename = text(game.filename, 10, MUTED, false);
        LinearLayout.LayoutParams filenameParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        filenameParams.topMargin = dp(4);
        details.addView(filename, filenameParams);

        TextView architecture = text(game.peInfo.description, 9,
                game.peInfo.isX86 ? GREEN : (game.peInfo.isX64
                        ? Color.rgb(255, 177, 112) : MUTED), true);
        LinearLayout.LayoutParams architectureParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        architectureParams.topMargin = dp(4);
        details.addView(architecture, architectureParams);

        TextView action = text(game.peInfo.badge, 9,
                game.peInfo.isX86 ? GREEN : (game.peInfo.isX64
                        ? Color.rgb(255, 177, 112) : MUTED), true);
        action.setGravity(Gravity.CENTER);
        action.setPadding(dp(10), dp(8), dp(10), dp(8));
        action.setBackground(round(Color.rgb(30, 43, 32), 8));
        row.addView(action);

        row.setOnClickListener(v -> showRuntimeInfo(game));
        return row;
    }

    private void showRuntimeInfo(GameItem game) {
        String engine;
        try {
            engine = nativeEngineStatus();
        } catch (Throwable error) {
            engine = "Native ARM32 bridge could not be loaded.";
        }

        boolean wineReady = WineRuntimeInstaller.isInstalled(getFilesDir());
        String message = "Executable found: " + game.filename
                + "\nDetected type: " + game.peInfo.description
                + "\n\n" + engine
                + "\n\n" + box86RuntimeStatus
                + "\n\nWine32 rootfs: " + (wineReady ? "installed" : "not installed")
                + "\nDisplay: " + currentDisplay()
                + "\n\nOnly Windows 32-bit x86 PE32 files can run. RetroWin copies the complete selected game folder into private storage, uses the EXE's own directory as the Wine working directory, and records process output in files/logs."
                + "\n\nA local X11 display must be running. Sound is intentionally disabled and is not part of this project.";
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle(game.title)
                .setMessage(message);
        if (game.peInfo.isX86) {
            dialog.setPositiveButton("INSTALL + RUN", (d, which) -> launchGame(game));
            dialog.setNeutralButton("DISPLAY HELP", (d, which) -> showDisplayHelp());
            dialog.setNegativeButton("CANCEL", (d, which) -> d.dismiss());
        } else {
            dialog.setPositiveButton("CLOSE", (d, which) -> d.dismiss());
        }
        dialog.show();
    }

    private String currentDisplay() {
        return getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString(KEY_DISPLAY, "127.0.0.1:1");
    }

    private void showDisplaySettings() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(currentDisplay());
        input.setSelection(input.getText().length());
        new AlertDialog.Builder(this)
                .setTitle("Local X11 DISPLAY")
                .setMessage("Use 127.0.0.1:1 for the Termux:X11 loopback bridge.")
                .setView(input)
                .setPositiveButton("SAVE", (dialog, which) -> {
                    String value = input.getText().toString().trim();
                    if (!value.isEmpty()) {
                        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                                .putString(KEY_DISPLAY, value).apply();
                        if (displayView != null) displayView.setText("DISPLAY  /  " + value);
                    }
                })
                .setNegativeButton("CANCEL", null)
                .show();
    }

    private void showDisplayHelp() {
        String instructions = "RetroWin uses Wine's X11 graphics driver. Android does not provide an X server to this app, so use Termux:X11 as the local display.\n\n"
                + "1. Install Termux and the Termux:X11 Android app (both are required; X11 requires Android 7+).\n"
                + "2. In Termux run:\n"
                + "pkg install x11-repo termux-x11-nightly socat\n"
                + "termux-x11 :1 &\n"
                + "3. In the same Termux session, run this loopback-only bridge:\n"
                + "socat TCP-LISTEN:6001,bind=127.0.0.1,reuseaddr,fork UNIX-CONNECT:$TMPDIR/.X11-unix/X1\n"
                + "4. Open Termux:X11 and leave the server running. In RetroWin keep DISPLAY set to 127.0.0.1:1.\n"
                + "5. Return here and run the Windows 2D window test.\n\n"
                + "The TCP bridge is bound only to 127.0.0.1. Do not remove that bind address or expose an unauthenticated X11 server to your Wi-Fi network. If your X server uses an authority cookie, import its Xauthority file in RetroWin.";
        new AlertDialog.Builder(this)
                .setTitle("Android display setup")
                .setMessage(instructions)
                .setPositiveButton("OK", null)
                .show();
    }

    private void chooseXAuthorityFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_XAUTHORITY);
    }

    private void importXAuthority(Uri uri) {
        gameExecutor.execute(() -> {
            try (InputStream input = getContentResolver().openInputStream(uri)) {
                if (input == null) throw new IOException("Cannot open the selected Xauthority file.");
                File directory = new File(getFilesDir(), "x11");
                if (!directory.isDirectory() && !directory.mkdirs()) {
                    throw new IOException("Cannot create the private X11 directory.");
                }
                File destination = new File(directory, "Xauthority");
                File staging = new File(directory, "Xauthority.tmp");
                try (FileOutputStream output = new FileOutputStream(staging, false)) {
                    byte[] buffer = new byte[4096];
                    int count;
                    long total = 0;
                    while ((count = input.read(buffer)) != -1) {
                        total += count;
                        if (total > 1024L * 1024L) {
                            throw new IOException("Xauthority file exceeds the 1 MiB safety limit.");
                        }
                        output.write(buffer, 0, count);
                    }
                    output.flush();
                }
                if (!staging.renameTo(destination)) {
                    staging.delete();
                    throw new IOException("Cannot activate the Xauthority file.");
                }
                runOnUiThread(() -> {
                    if (launchStatusView != null) launchStatusView.setText("X11  /  AUTHORITY FILE IMPORTED");
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (launchStatusView != null) launchStatusView.setText(
                            "X11 AUTH IMPORT FAILED  /  " + safeMessage(error));
                });
            }
        });
    }

    private void runWindows2dTest() {
        gameExecutor.execute(() -> {
            try {
                if (runningGame != null && isProcessRunning(runningGame)) {
                    throw new IOException("Stop the running game before starting the 2D test.");
                }
                File sampleDirectory = new File(getFilesDir(), "games/retrowin-2d-smoke");
                if (!sampleDirectory.isDirectory() && !sampleDirectory.mkdirs()) {
                    throw new IOException("Cannot create the 2D test directory.");
                }
                File executable = new File(sampleDirectory, "retrowin-2d-smoke.exe");
                try (InputStream input = getAssets().open("samples/retrowin-2d-smoke.exe");
                     FileOutputStream output = new FileOutputStream(executable, false)) {
                    byte[] buffer = new byte[32768];
                    int count;
                    while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                }
                File marker = new File(new File(getFilesDir(), "wineprefix32/drive_c"),
                        "retrowin-2d-smoke.ok");
                if (marker.exists() && !marker.delete()) {
                    throw new IOException("Cannot clear the previous 2D test result.");
                }
                startGameProcess(sampleDirectory, executable.getName(),
                        "Windows 2D window test", true);
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (launchStatusView != null) launchStatusView.setText(
                            "2D TEST FAILED  /  " + safeMessage(error));
                });
            }
        });
    }

    private void launchGame(GameItem game) {
        gameExecutor.execute(() -> {
            try {
                if (!game.peInfo.isX86) {
                    throw new IOException("This EXE is not a supported Windows 32-bit x86 program.");
                }
                if (runningGame != null && isProcessRunning(runningGame)) {
                    throw new IOException("A game is already running. Stop it before launching another.");
                }
                runOnUiThread(() -> {
                    if (launchStatusView != null) launchStatusView.setText(
                            "INSTALLING GAME  /  COPYING FILES INTO PRIVATE STORAGE...");
                });
                File privateGameDirectory = GameDirectoryInstaller.install(
                        game.sourceDirectory, getContentResolver(),
                        new File(getFilesDir(), "games"));
                startGameProcess(privateGameDirectory, game.relativeExecutablePath, game.title, false);
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (launchStatusView != null) launchStatusView.setText(
                            "GAME START FAILED  /  " + safeMessage(error));
                });
            }
        });
    }

    private void startGameProcess(File gameDirectory, String executablePath,
                                  String title, boolean smokeTest) throws Exception {
        File rootfs = WineRuntimeInstaller.getRoot(getFilesDir());
        File box86 = new File(new File(getFilesDir(), "runtime"), "box86");
        File logs = new File(getFilesDir(), "logs");
        if (!logs.isDirectory() && !logs.mkdirs()) {
            throw new IOException("Cannot create the private process log directory.");
        }
        File logFile = new File(logs, (smokeTest ? "2d-window-" : "game-")
                + System.currentTimeMillis() + ".log");

        Process process = WineGameLauncher.start(
                getFilesDir(), rootfs, box86, gameDirectory,
                executablePath, currentDisplay(), logFile);
        runningGame = process;
        runOnUiThread(() -> {
            if (launchStatusView != null) launchStatusView.setText(
                    "RUNNING  /  " + title + "\nLOG  /  " + logFile.getAbsolutePath());
        });

        Thread outputLogger = new Thread(() -> {
            try (InputStream processOutput = process.getInputStream();
                 FileOutputStream logOutput = new FileOutputStream(logFile, true)) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = processOutput.read(buffer)) != -1) {
                    logOutput.write(buffer, 0, count);
                    logOutput.flush();
                }
            } catch (IOException logError) {
                try (FileOutputStream logOutput = new FileOutputStream(logFile, true)) {
                    logOutput.write(("\n[RetroWin log capture] " + safeMessage(logError) + "\n")
                            .getBytes("UTF-8"));
                } catch (IOException ignored) {
                    // Preserve the process exit result when storage is full.
                }
            }
        }, "RetroWin-GameLog");
        outputLogger.setDaemon(true);
        outputLogger.start();

        int exitCode = process.waitFor();
        outputLogger.join(4000L);
        if (runningGame == process) runningGame = null;

        if (smokeTest) {
            File marker = new File(new File(getFilesDir(), "wineprefix32/drive_c"),
                    "retrowin-2d-smoke.ok");
            boolean passed = exitCode == 0 && marker.isFile();
            String result = passed
                    ? "WINDOWS 2D TEST PASSED  /  GDI WINDOW + TEXT + SHAPES"
                    : "WINDOWS 2D TEST FAILED  /  EXIT " + exitCode;
            runOnUiThread(() -> {
                if (launchStatusView != null) launchStatusView.setText(
                        result + "\nLOG  /  " + logFile.getAbsolutePath());
            });
        } else {
            runOnUiThread(() -> {
                if (launchStatusView != null) launchStatusView.setText(
                        "GAME EXITED  /  CODE " + exitCode
                                + "\nLOG  /  " + logFile.getAbsolutePath());
            });
        }
    }

    private boolean isProcessRunning(Process process) {
        if (process == null) return false;
        try {
            process.exitValue();
            return false;
        } catch (IllegalThreadStateException stillRunning) {
            return true;
        }
    }

    private void stopRunningGame() {
        Process process = runningGame;
        if (process == null || !isProcessRunning(process)) {
            if (launchStatusView != null) launchStatusView.setText("GAME  /  NO ACTIVE PROCESS");
            return;
        }
        process.destroy();
        if (launchStatusView != null) launchStatusView.setText("GAME  /  STOP REQUEST SENT");
    }

    private String prettyGameName(String filename) {
        String key = filename.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        if (key.equals("gtavc")) return "Grand Theft Auto: Vice City";
        if (key.equals("gta3")) return "Grand Theft Auto III";
        if (key.equals("gtasa") || key.equals("gtasap")) {
            return "Grand Theft Auto: San Andreas";
        }
        if (key.equals("hl") || key.equals("halflife")) return "Half-Life";
        if (key.equals("cstrike") || key.equals("counterstrike")) return "Counter-Strike";
        if (key.equals("ra") || key.equals("ra95") || key.equals("redalert")) return "Command & Conquer: Red Alert";
        if (key.equals("ra2") || key.equals("redalert2")) return "Command & Conquer: Red Alert 2";

        String base = filename.replaceFirst("(?i)\\.exe$", "")
                .replace('_', ' ').replace('-', ' ').replace('.', ' ').trim();
        if (base.isEmpty()) return "Unknown Windows Game";
        String[] words = base.split("\\s+");
        StringBuilder title = new StringBuilder();
        for (String word : words) {
            if (title.length() > 0) title.append(' ');
            title.append(word.substring(0, 1).toUpperCase(Locale.ROOT));
            if (word.length() > 1) title.append(word.substring(1));
        }
        return title.toString();
    }

    private String shortMark(String value) {
        String cleaned = value.replaceAll("[^A-Za-z0-9 ]", "").trim();
        if (cleaned.isEmpty()) return "PC";
        String[] words = cleaned.split("\\s+");
        if (words.length == 1) return words[0].substring(0, Math.min(2, words[0].length())).toUpperCase(Locale.ROOT);
        return (words[0].substring(0, 1) + words[1].substring(0, 1)).toUpperCase(Locale.ROOT);
    }

    private String safeMessage(Exception error) {
        String message = error.getMessage();
        return message == null ? "Unable to read this folder" : message;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return view;
    }

    private TextView button(String value, int background, int foreground) {
        TextView view = text(value, 13, foreground, true);
        view.setGravity(Gravity.CENTER);
        view.setLetterSpacing(0.05f);
        view.setBackground(round(background, 12));
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    private GradientDrawable round(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private GradientDrawable roundGradient(int[] colors, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, colors);
        drawable.setCornerRadius(dp(radiusDp));
        drawable.setStroke(dp(1), Color.rgb(54, 76, 53));
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        Process process = runningGame;
        if (process != null && isProcessRunning(process)) process.destroy();
        scanner.shutdownNow();
        gameExecutor.shutdownNow();
        super.onDestroy();
    }

    private static final class GameItem {
        final String title;
        final String filename;
        final Uri uri;
        final DocumentFile sourceDirectory;
        final String relativeExecutablePath;
        final PeExecutableInspector.PeInfo peInfo;

        GameItem(String title, String filename, Uri uri, DocumentFile sourceDirectory,
                 String relativeExecutablePath, PeExecutableInspector.PeInfo peInfo) {
            this.title = title;
            this.filename = filename;
            this.uri = uri;
            this.sourceDirectory = sourceDirectory;
            this.relativeExecutablePath = relativeExecutablePath;
            this.peInfo = peInfo;
        }
    }


}
