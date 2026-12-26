package dev.visudo.launcher.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HorizonTest {
    @Test
    void setsTheDistanceOnceAndLeavesTheRestAlone(@TempDir Path dir) throws Exception {
        Path options = dir.resolve("options.txt");
        Path config = dir.resolve("config/DistantHorizons.toml");
        Files.writeString(options, "lang:uz_uz\nrenderDistance:16\ngraphicsPreset:\"fancy\"\n");
        Horizon.apply(dir, 256);
        assertEquals("lang:uz_uz\nrenderDistance:8\ngraphicsPreset:\"custom\"\n", Files.readString(options));
        assertTrue(Files.readString(config).contains("lodChunkRenderDistanceRadius = 256"));

        Files.writeString(config, "_version = 6\n\t# lodChunkRenderDistanceRadius is far\n\tlodChunkRenderDistanceRadius = 99\n\tother = 1\n");
        Horizon.apply(dir, 256);
        assertTrue(Files.readString(config).contains("Radius = 99"), "the player has changed it in the game");
        Horizon.apply(dir, 64);
        assertEquals("_version = 6\n\t# lodChunkRenderDistanceRadius is far\n\tlodChunkRenderDistanceRadius = 64\n\tother = 1\n", Files.readString(config));
    }
}
