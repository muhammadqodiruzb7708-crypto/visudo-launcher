package dev.visudo.launcher.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ModSetTest {
    private static final ModSet SET = new ModSet("1.21.1", Loader.FABRIC, List.of("AANobbMI", "gvQqBUqZ"));

    @Test
    void comesBackOutOfAMessage() throws Exception {
        assertEquals("visudo://set/1.21.1/fabric/AANobbMI.gvQqBUqZ", SET.link(null));
        assertEquals(SET, ModSet.read("Salom!\n" + SET.link(null) + "\nzo'r ekan"));
        assertEquals(SET, ModSet.read("Salom " + SET.link("https://visudo.example.workers.dev/set") + "."));
        ModSet old = new ModSet("1.14.2 Pre-Release 4", Loader.NONE, List.of("AANobbMI"));
        assertEquals(old, ModSet.read(old.link(null)));
        assertTrue(ModSet.isIn(SET.link(null)));
        assertFalse(ModSet.isIn(null));
    }

    @Test
    void refusesWhatIsNotASet() {
        for (String bad : List.of("", "salom", "visudo://set/1.21.1/fabric/", "visudo://set/1.21.1/magic/AANobbMI",
                "visudo://set/../../x/fabric/AANobbMI", "visudo://set/%zz/fabric/AANobbMI",
                "visudo://set/1.21.1/fabric/" + String.join(".", java.util.stream.IntStream.range(0, 401).mapToObj(i -> String.format("a%07d", i)).toList()))) {
            assertThrows(LauncherException.class, () -> ModSet.read(bad), bad);
        }
    }
}
