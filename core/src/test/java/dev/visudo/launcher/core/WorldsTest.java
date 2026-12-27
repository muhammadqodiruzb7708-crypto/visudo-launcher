package dev.visudo.launcher.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldsTest {
    @TempDir
    Path dir;

    @Test
    void knowsWhichVersionMadeAWorld() throws Exception {
        Protocols p = Protocols.builtIn();
        Instances instances = new Instances(dir.resolve("instances"));
        Instances.Instance i = instances.get("1.21.11");
        TestData.world(i.saves(), "a", "Yangi dunyo", 4671, "1.21.11");
        Path official = dir.resolve("official");
        TestData.world(official.resolve("saves"), "old", "Juda eski", 0, "");
        TestData.world(official.resolve("saves"), "b", "Rasmiy", 3465, "1.20.1");
        Files.createDirectories(official.resolve("saves/broken"));
        Files.writeString(official.resolve("saves/broken/level.dat"), "garbage");

        List<Worlds.World> all = Worlds.list(instances.all(), official, p);
        assertEquals(List.of("Yangi dunyo", "Rasmiy", "Juda eski", "broken"), all.stream().map(Worlds.World::name).toList());
        assertEquals("1.21.11", all.get(0).version());
        assertEquals("1.20.1", all.get(1).version());
        assertTrue(all.get(1).external());
        assertNull(all.get(2).version());
        assertNull(all.get(3).version());
    }

    @Test
    void copiesLeaveTheOriginalAlone() throws Exception {
        Protocols p = Protocols.builtIn();
        Instances instances = new Instances(dir.resolve("instances"));
        Path official = dir.resolve("official");
        Path original = TestData.world(official.resolve("saves"), "b", "Rasmiy", 3465, "1.20.1");
        Worlds.World world = Worlds.list(List.of(), official, p).get(0);
        Instances.Instance target = instances.get("26.4.1");

        assertEquals("b", Worlds.copyInto(world, target, new Progress()));
        assertEquals("b (2)", Worlds.copyInto(world, target, new Progress()));
        assertEquals("chunks of Rasmiy", Files.readString(target.saves().resolve("b/region/r.0.0.mca")));
        assertFalse(Files.exists(target.saves().resolve("b/session.lock")));
        assertTrue(Files.exists(original.resolve("level.dat")));
        assertFalse(Files.exists(target.dir().resolve("visudo-copy.part")));
        // Once copied, the original is not offered a second time.
        assertTrue(Worlds.list(instances.all(), official, p).stream().noneMatch(Worlds.World::external));
    }
}
