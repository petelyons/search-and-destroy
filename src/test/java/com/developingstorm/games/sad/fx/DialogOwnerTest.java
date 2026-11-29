package com.developingstorm.games.sad.fx;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every dialog the FX UI shows must have an owner window. On macOS an ownerless dialog shown
 * while the game window is full screen opens in a full-screen space of its own, and closing it
 * deadlocks JavaFX (the FX thread waits on the renderer while holding the render lock). The
 * game hung that way closing the Save dialog.
 */
public class DialogOwnerTest {

    private static final Path FX = Path.of("src/main/java/com/developingstorm/games/sad/fx");
    private static final Pattern SHOW = Pattern.compile("\\b(\\w+)\\s*\\.show(?:AndWait)?\\(\\)");
    /** These take their owner in the constructor. */
    private static final Pattern OWNS_ITSELF =
        Pattern.compile("new (?:NewGameDialog|SaveGameDialog|LoadingDialog)\\(");

    @Test
    public void everyShownDialogHasAnOwner() throws IOException {
        List<String> missing = new ArrayList<>();
        try (Stream<Path> files = Files.list(FX)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String src = Files.readString(f);
                Matcher m = SHOW.matcher(src);
                while (m.find()) {
                    String var = m.group(1);
                    if (var.equals("primaryStage")) continue;
                    int declared = lastAssignment(src, var, m.start());
                    String between = src.substring(Math.max(declared, 0), m.start());
                    if (!between.contains(var + ".initOwner(") && !OWNS_ITSELF.matcher(between).find()) {
                        int line = src.substring(0, m.start()).split("\n", -1).length;
                        missing.add(f.getFileName() + ":" + line + " " + var);
                    }
                }
            }
        }
        assertTrue(missing.isEmpty(), "dialogs shown without initOwner: " + missing);
    }

    /** Start of the last {@code var = ...} before {@code end}, or -1. */
    private static int lastAssignment(String src, String var, int end) {
        Matcher a = Pattern.compile("\\b" + var + "\\s*=[^=]").matcher(src);
        int at = -1;
        while (a.find() && a.start() < end) {
            at = a.start();
        }
        return at;
    }
}
