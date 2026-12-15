package com.retrowin.app;

import org.junit.Test;

import java.io.IOException;

import static org.junit.Assert.assertEquals;

public class GameDirectoryInstallerTest {
    @Test
    public void acceptsNormalWindowsGameFileNames() throws Exception {
        assertEquals("game.exe", GameDirectoryInstaller.safeChildName("game.exe"));
        assertEquals("Data Files", GameDirectoryInstaller.safeChildName("Data Files"));
    }

    @Test
    public void rejectsTraversalAndPathSeparators() throws Exception {
        rejects("../escape.exe");
        rejects("..");
        rejects(".");
        rejects("subfolder/game.exe");
        rejects("subfolder\\game.exe");
    }

    @Test
    public void rejectsControlCharacters() throws Exception {
        rejects("bad" + ((char) 1) + "name.exe");
    }

    private void rejects(String name) throws Exception {
        try {
            GameDirectoryInstaller.safeChildName(name);
        } catch (IOException expected) {
            return;
        }
        throw new AssertionError("Unsafe name was accepted: " + name);
    }
}
