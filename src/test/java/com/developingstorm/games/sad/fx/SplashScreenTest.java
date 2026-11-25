package com.developingstorm.games.sad.fx;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class SplashScreenTest {

    @TempDir
    Path dir;

    @Test
    public void missingDirectoryHasNoSaves() {
        assertFalse(SplashScreen.hasSaves(new File(dir.toFile(), "nope")));
    }

    @Test
    public void otherFilesAreNotSaves() throws IOException {
        Files.writeString(dir.resolve("notes.txt"), "x");
        assertFalse(SplashScreen.hasSaves(dir.toFile()));
    }

    @Test
    public void savAndJsonFilesAreSaves() throws IOException {
        Files.writeString(dir.resolve("a.sav"), "x");
        assertTrue(SplashScreen.hasSaves(dir.toFile()));
        Files.delete(dir.resolve("a.sav"));
        Files.writeString(dir.resolve("old.json"), "{}");
        assertTrue(SplashScreen.hasSaves(dir.toFile()));
    }
}
