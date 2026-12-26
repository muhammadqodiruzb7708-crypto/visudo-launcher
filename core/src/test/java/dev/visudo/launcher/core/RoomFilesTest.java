package dev.visudo.launcher.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RoomFilesTest {
    @TempDir
    Path dir;

    private static Map<String, byte[]> pack(Path world, List<RoomFiles.Item> items) throws IOException {
        Map<String, byte[]> out = new HashMap<>();
        for (RoomFiles.Item item : items) {
            for (int i = 0; i < item.pieces().size(); i++) {
                out.put(item.pieces().get(i), RoomFiles.packed(world, item, i));
            }
        }
        return out;
    }

    @Test
    void aWorldTravelsAndOnlyItsChangesTravelAgain() throws Exception {
        Path a = dir.resolve("a");
        Path b = dir.resolve("b");
        byte[] region = new byte[RoomFiles.PIECE * 2 + 4096];
        new Random(1).nextBytes(region);
        Files.createDirectories(a.resolve("region"));
        Files.write(a.resolve("region/r.-1.0.mca"), region);
        Files.write(a.resolve("level.dat"), new byte[] {1, 2, 3});
        Files.write(a.resolve("empty.dat"), new byte[0]);
        Files.write(a.resolve("session.lock"), new byte[] {1});
        Files.createDirectories(a.resolve("datapacks"));
        Files.write(a.resolve("datapacks/evil.json"), new byte[] {1});
        List<RoomFiles.Item> items = RoomFiles.scan(a, new Progress());
        assertEquals(3, items.size());
        Map<String, byte[]> there = pack(a, items);
        RoomFiles.bring(b, items, there::get, new Progress());
        assertArrayEquals(region, Files.readAllBytes(b.resolve("region/r.-1.0.mca")));
        assertEquals(0, Files.size(b.resolve("empty.dat")));
        assertFalse(Files.exists(b.resolve("session.lock")));

        region[RoomFiles.PIECE + 5]++;
        Files.write(a.resolve("region/r.-1.0.mca"), region);
        Files.delete(a.resolve("empty.dat"));
        items = RoomFiles.scan(a, new Progress());
        Map<String, byte[]> now = pack(a, items);
        List<String> fetched = new ArrayList<>();
        RoomFiles.bring(b, items, hash -> {
            fetched.add(hash);
            return now.get(hash);
        }, new Progress());
        assertEquals(1, fetched.size());
        assertArrayEquals(region, Files.readAllBytes(b.resolve("region/r.-1.0.mca")));
        assertFalse(Files.exists(b.resolve("empty.dat")));
    }

    @Test
    void refusesFilesThatDoNotBelongIntoAWorld() throws Exception {
        String hash = RoomFiles.hash(new byte[] {1}, 1);
        for (String path : List.of("../level.dat", "/etc/x.dat", "datapacks/a.json", "a/../../b.dat", "x.jar", "C:/x.dat", ".x.dat")) {
            assertThrows(IOException.class, () -> RoomFiles.bring(dir, List.of(new RoomFiles.Item(path, 1, List.of(hash))),
                    h -> new byte[0], new Progress()), path);
        }
        Path other = dir.resolve("other");
        Files.createDirectories(other);
        Files.write(other.resolve("level.dat"), new byte[] {2});
        byte[] wrong = RoomFiles.packed(other, RoomFiles.scan(other, new Progress()).get(0), 0);
        assertThrows(IOException.class, () -> RoomFiles.bring(dir.resolve("c"), List.of(new RoomFiles.Item("level.dat", 1, List.of(hash))),
                h -> wrong, new Progress()));
        assertFalse(Files.exists(dir.resolve("c/level.dat")));
    }

    @Test
    @SuppressWarnings("try")
    void seesThatAGameHasTheWorld() throws Exception {
        assertFalse(RoomFiles.inUse(dir));
        Files.write(dir.resolve("session.lock"), new byte[] {1});
        assertFalse(RoomFiles.inUse(dir));
        try (FileChannel c = FileChannel.open(dir.resolve("session.lock"), StandardOpenOption.WRITE); FileLock lock = c.lock()) {
            assertTrue(RoomFiles.inUse(dir));
        }
    }

    @Test
    void forgetsWhoPlayedLast() throws Exception {
        Path file = dir.resolve("level.dat");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("Time", 5L);
        data.put("Player", Map.of("Pos", List.of(1.0, 2.0), "Name", "Ali"));
        data.put("LevelName", "Xona");
        data.put("singleplayer_uuid", List.of(1, 2, 3, 4));
        Nbt.write(file, Map.of("Data", data));
        assertTrue(Nbt.strip(file, Set.of("Player", "singleplayer_uuid")));
        try (InputStream in = Files.newInputStream(file)) {
            assertEquals(Map.of("Data", Map.of("Time", 5L, "LevelName", "Xona")), Nbt.read(in));
        }
        assertFalse(Nbt.strip(file, Set.of("Player")));
    }
}
