package com.developingstorm.games.sad.brain;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class TuningConfigTest {

    @TempDir
    File tempDir;

    @Test
    public void defaultsApplyWithoutOverrides() {
        AIConfiguration c = new AIConfiguration();
        assertEquals(12, c.tuneInt(Tuning.EARLY_EXPANSION_CITIES));
        assertEquals(0.075, c.tune(Tuning.DESTROYER_SHARE));
    }

    @Test
    public void jsonTuningOverridesLoadAndSave() throws Exception {
        File f = new File(tempDir, "t.json");
        Files.writeString(f.toPath(),
            "{ \"name\": \"t\", \"tuning\": { \"EARLY_EXPANSION_CITIES\": 4, \"DESTROYER_SHARE\": 0.1 } }");
        AIConfiguration c = AIConfigurationLoader.loadFromFile(f.getPath());
        assertEquals(4, c.tuneInt(Tuning.EARLY_EXPANSION_CITIES));
        assertEquals(0.1, c.tune(Tuning.DESTROYER_SHARE), 1e-9);
        assertEquals(Tuning.MAX_OPERATIONS.getDefault(), c.tune(Tuning.MAX_OPERATIONS));

        File out = new File(tempDir, "out.json");
        AIConfigurationLoader.saveConfiguration(c, out.getPath());
        AIConfiguration again = AIConfigurationLoader.loadFromFile(out.getPath());
        assertEquals(4, again.tuneInt(Tuning.EARLY_EXPANSION_CITIES));
    }
}
