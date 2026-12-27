package dev.visudo.launcher.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NewWorldTest {
    @TempDir
    Path dir;

    private static NewWorld world(String name, NewWorld.Mode mode, String seed) {
        return new NewWorld(name, mode, NewWorld.Difficulty.EASY, NewWorld.Kind.NORMAL, seed, false, false);
    }

    private Path jar() throws Exception {
        Path jar = dir.resolve("game.jar");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(jar))) {
            zip.putNextEntry(new ZipEntry("version.json"));
            zip.write("{\"world_version\": 4671}".getBytes(StandardCharsets.UTF_8));
        }
        return jar;
    }

    @Test
    void seedsWorkLikeInTheGame() {
        assertEquals(-343522682L, NewWorld.DEMO.seedNumber());
        assertEquals(-42L, world("a", NewWorld.Mode.SURVIVAL, " -42 ").seedNumber());
        assertEquals("salom".hashCode(), world("a", NewWorld.Mode.SURVIVAL, "salom").seedNumber());
    }

    @Test
    void foldersAreSafe() throws Exception {
        assertEquals("Mening uyim", NewWorld.folder(dir, " Mening uyim "));
        assertEquals("___etc_passwd", NewWorld.folder(dir, "../etc/passwd"));
        assertEquals("Olam", NewWorld.folder(dir, "  "));
        assertEquals("Olam", NewWorld.folder(dir, "NUL"));
        Files.createDirectories(dir.resolve("Uy"));
        assertEquals("Uy (2)", NewWorld.folder(dir, "Uy"));
    }

    @Test
    void theOldAndTheNewFormat() throws Exception {
        Path old = dir.resolve("old");
        world("Uyim", NewWorld.Mode.HARDCORE, "7").write(old, "1.21.11", jar(), false);
        try (InputStream in = Files.newInputStream(old.resolve("level.dat"))) {
            Map<String, Object> data = Nbt.map(Nbt.read(in), "Data");
            assertEquals("Uyim", data.get("LevelName"));
            assertEquals(4671, data.get("DataVersion"));
            assertEquals((byte) 3, data.get("Difficulty"));
            assertEquals((byte) 1, data.get("hardcore"));
            assertEquals(7L, Nbt.map(data, "WorldGenSettings").get("seed"));
        }
        Path now = dir.resolve("new");
        world("Uyim", NewWorld.Mode.CREATIVE, "7").write(now, "26.4.1", jar(), true);
        try (InputStream in = Files.newInputStream(now.resolve("level.dat"))) {
            Map<String, Object> data = Nbt.map(Nbt.read(in), "Data");
            assertEquals(1, data.get("GameType"));
            assertNull(data.get("WorldGenSettings"));
            assertEquals("easy", Nbt.map(data, "difficulty_settings").get("difficulty"));
        }
        try (InputStream in = Files.newInputStream(now.resolve("data/minecraft/world_gen_settings.dat"))) {
            assertEquals(7L, Nbt.map(Nbt.read(in), "data").get("seed"));
        }
    }

    @Test
    void lanCalls() {
        assertEquals(new LanGames.Game("192.168.1.5:54321", "Ali - Uyim"),
                LanGames.parse("192.168.1.5", "[MOTD]\u00a7aAli - Uyim[/MOTD][AD]54321[/AD]"));
        assertNull(LanGames.parse("192.168.1.5", "[MOTD]x[/MOTD]"));
        assertNull(LanGames.parse("192.168.1.5", "[AD]99999[/AD]"));
        assertEquals("[fe80::1]:5", LanGames.parse("fe80::1", "[AD]5[/AD]").address());
    }

    @Test
    void graphicsAreWrittenOnceForEveryChoice() throws Exception {
        Path options = dir.resolve("options.txt");
        Files.write(options, List.of("lang:uz_uz", "renderDistance:32", "maxFps:60"));
        Graphics.KEEP.apply(dir);
        assertTrue(Files.readAllLines(options).contains("renderDistance:32"));
        Graphics.FASTEST.apply(dir);
        List<String> lines = Files.readAllLines(options);
        assertTrue(lines.contains("lang:uz_uz") && lines.contains("renderDistance:6") && !lines.contains("maxFps:60"));
        Files.write(options, List.of("renderDistance:12"));
        Graphics.FASTEST.apply(dir);
        assertEquals(List.of("renderDistance:12"), Files.readAllLines(options));
    }
}
