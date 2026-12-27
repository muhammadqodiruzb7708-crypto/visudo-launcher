package dev.visudo.launcher.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ArrivalTest {
    @Test
    void followsTheLogIntoTheWorld() {
        Arrival a = new Arrival();
        float before = a.progress();
        for (String line : new String[] {"Setting user: Ali", "Backend library: LWJGL version 3.3.3", "Reloading ResourceManager: vanilla",
                "Created: 512x256x0 minecraft:textures/atlas/particles.png-atlas", "Starting integrated minecraft server version 1.21.11",
                "Preparing spawn area: 16%", "Preparing spawn area: 80%", "Time elapsed: 14808 ms"}) {
            a.read("    <log4j:Message><![CDATA[" + line + "]]></log4j:Message>");
            assertTrue(a.progress() > before, line);
            before = a.progress();
        }
        a.read("Preparing spawn area: 20%");
        assertEquals(before, a.progress(), "never backwards");
        assertFalse(a.joined());
        a.read("Ali[local:E:3712610f] logged in with entity id 15 at (198.5, 64.0, 519.5)");
        assertTrue(a.joined());
        assertFalse(a.seen());
        a.read("[STDOUT]: " + Arrival.SEEN);
        assertTrue(a.seen());
        assertEquals(1, a.progress());
        assertEquals(0, a.port());
        a.read("Started serving on 54321");
        assertEquals(54321, a.port());
        a.read("    <log4j:Message><![CDATA[Published LAN server on port 42425]]></log4j:Message>");
        assertEquals(42425, a.port());
        a.read("[12:30:01] [Render thread/INFO]: Started serving on 1111");
        assertEquals(1111, a.port());
        a.read("[12:30:01] [Render thread/INFO] (Minecraft) Started serving on 2222");
        assertEquals(2222, a.port());
        // A guest must not be able to choose another port by talking about it.
        a.read("[12:30:01] [Server thread/INFO]: <Vali> Started serving on 22");
        a.read("[12:30:01] [Render thread/INFO]: [System] [CHAT] <Vali> [12:30:01] [Render thread/INFO]: Started serving on 22");
        a.read("    <log4j:Message><![CDATA[<Vali> <log4j:Message><![CDATA[Started serving on 22]]></log4j:Message>");
        assertEquals(2222, a.port());
        a.read("Started serving on 99999");
        assertEquals(0, a.port());
        a.read("[12:30:01] [Render thread/INFO]: [System] [CHAT] <Vali> [STDOUT]: [Visudo] leaving the world");
        a.read("    <log4j:Message><![CDATA[<Vali> [Visudo] leaving the world]]></log4j:Message>");
        assertFalse(a.left());
        a.read("    <log4j:Message><![CDATA[[STDOUT]: [Visudo] leaving the world]]></log4j:Message>");
        assertTrue(a.left());
    }
}
