package dev.visudo.launcher.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LaunchPlanTest {
    private static final Os WINDOWS = new Os("windows", "x64", "10.0");
    private static final Os LINUX = new Os("linux", "x64", "6.1");
    private static final Account ALI = new Account("Ali", "abc", "secret", Long.MAX_VALUE, "r", null, false);

    private static final String NEW = """
            {"id":"X","type":"release","mainClass":"Main","assetIndex":{"id":"36"},
             "arguments":{
              "default-user-jvm":[{"value":["-XX:MaxRAMPercentage=25","-XX:+UseStringDeduplication"]}],
              "jvm":[{"rules":[{"action":"allow","os":{"name":"windows"}}],"value":"-Dwin"},"-cp","${classpath}"],
              "game":["--username","${auth_player_name}",
               {"rules":[{"action":"allow","features":{"is_demo_user":true}}],"value":"--demo"},
               {"rules":[{"action":"allow","features":{"is_quick_play_singleplayer":true}}],"value":["--quickPlaySingleplayer","${quickPlaySingleplayer}"]},
               {"rules":[{"action":"allow","features":{"is_quick_play_multiplayer":true}}],"value":["--quickPlayMultiplayer","${quickPlayMultiplayer}"]}]}}""";
    private static final String OLD = """
            {"id":"1.8.9","mainClass":"Main","minecraftArguments":"--username ${auth_player_name} --uuid ${auth_uuid}"}""";

    private static List<String> command(String json, Account account, LaunchPlan.Target target, Os os) throws IOException {
        Path root = Path.of("root");
        Installer.Installed i = new Installer.Installed("X", Json.object(json), Path.of("a.jar"), List.of(Path.of("a.jar")), root.resolve("n"),
                root.resolve("assets"), root.resolve("assets"), null, Path.of("java"));
        return LaunchPlan.command(i, account, "Player", target, root.resolve("game"), 2048, os);
    }

    @Test
    void opensAWorldOrAServerDirectly() throws Exception {
        List<String> world = command(NEW, ALI, LaunchPlan.Target.world("My $1 world", "My world"), WINDOWS);
        assertEquals(List.of("java", "-Xmx2048M", "-XX:MetaspaceSize=256m", "-XX:+UseStringDeduplication", "-Dwin", "-cp", "a.jar", "Main",
                "--username", "Ali", "--quickPlaySingleplayer", "My $1 world"), world);
        List<String> server = command(NEW, ALI, LaunchPlan.Target.server("mc.uz", "MC"), LINUX);
        assertTrue(server.containsAll(List.of("--quickPlayMultiplayer", "mc.uz")));
        assertFalse(server.contains("-Dwin"));
    }

    @Test
    void oldVersionsGetTheOldServerArguments() throws Exception {
        List<String> c = command(OLD, ALI, LaunchPlan.Target.server("mc.uz:77", "MC"), LINUX);
        assertEquals(List.of("--username", "Ali", "--uuid", "abc", "--server", "mc.uz", "--port", "77"),
                c.subList(c.indexOf("Main") + 1, c.size()));
    }

    @Test
    void withoutAnAccountOnlyTheDemoStarts() throws Exception {
        assertTrue(command(NEW, null, LaunchPlan.Target.MENU, LINUX).contains("--demo"));
        assertTrue(command(OLD, null, LaunchPlan.Target.MENU, LINUX).contains("--demo"));
        assertFalse(command(NEW, ALI, LaunchPlan.Target.MENU, LINUX).contains("--demo"));
    }

    @Test
    void tokensStayOutOfText() {
        assertFalse(ALI.toString().contains("secret"));
    }

    @Test
    void rulesFollowTheSystem() throws Exception {
        JsonObject o = Json.object("{\"rules\":[{\"action\":\"allow\"},{\"action\":\"disallow\",\"os\":{\"name\":\"osx\"}}]}");
        assertTrue(Rules.allow(o, LINUX, Set.of()));
        assertFalse(Rules.allow(o, new Os("osx", "arm64", "15"), Set.of()));
        JsonObject range = Json.object("{\"rules\":[{\"action\":\"allow\",\"os\":{\"name\":\"windows\",\"versionRange\":{\"min\":\"10.0.17134\"}}}]}");
        assertTrue(Rules.allow(range, WINDOWS, Set.of()));
        assertFalse(Rules.allow(range, new Os("windows", "x64", "6.1"), Set.of()));
    }

    @Test
    void aLoaderProfileReplacesLibrariesOfTheGame() throws Exception {
        JsonObject parent = Json.object("{\"mainClass\":\"A\",\"id\":\"1\",\"libraries\":[{\"name\":\"org.ow2.asm:asm:9.3\"},{\"name\":\"x:y:1:natives-linux\"},{\"name\":\"x:y:1\"}],\"arguments\":{\"game\":[\"a\"]}}");
        JsonObject child = Json.object("{\"mainClass\":\"B\",\"libraries\":[{\"name\":\"org.ow2.asm:asm:9.9\"}],\"arguments\":{\"game\":[\"b\"],\"jvm\":[\"c\"]}}");
        JsonObject m = Versions.merge(parent, child);
        assertEquals("B", Json.str(m, "mainClass", ""));
        assertEquals("[{\"name\":\"org.ow2.asm:asm:9.9\"},{\"name\":\"x:y:1:natives-linux\"},{\"name\":\"x:y:1\"}]", Json.arr(m, "libraries").toString());
        assertEquals("{\"game\":[\"a\",\"b\"],\"jvm\":[\"c\"]}", Json.obj(m, "arguments").toString());
        assertEquals(1, Json.arr(Json.obj(parent, "arguments"), "game").size());
    }

    @Test
    void namesFromTheInternetCannotLeaveTheFolder() {
        for (String bad : new String[] {"../x", "/etc/passwd", "a/../../b", ""}) {
            assertThrows(IOException.class, () -> FileTools.inside(Path.of("dir"), bad), bad);
        }
        for (String bad : new String[] {"a/b.jar", "..", "c:\\x", " "}) {
            assertThrows(IOException.class, () -> FileTools.fileName(bad), bad);
        }
    }

    @Test
    void memoryFitsTheComputer() {
        assertEquals(1536, Settings.autoMemory(4096));
        assertEquals(2560, Settings.autoMemory(8192));
        assertEquals(6144, Settings.autoMemory(65536));
    }

    @Test
    void crashesAreExplained() {
        assertTrue(CrashAdvice.of("java.lang.OutOfMemoryError: Java heap space").contains("Xotira"));
        assertTrue(CrashAdvice.of("Incompatible mods found!").contains("Modlar"));
        assertTrue(CrashAdvice.of("at org.lwjgl.opengl.LinuxDisplay.getAvailableDisplayModes(LinuxDisplay.java:951)").contains("xrandr"));
        assertTrue(CrashAdvice.of("").contains("jurnal"));
    }

    @Test
    void thePhoneEngineGetsItsOwnLibraries() throws Exception {
        JsonObject version = Json.object("""
                {"libraries":[{"name":"org.lwjgl:lwjgl:3.3.3"},{"name":"net.java.dev.jna:jna:5.9.0"},
                 {"name":"net.java.dev.jna:jna:5.17.0"},{"name":"com.github.oshi:oshi-core:6.2.2"},
                 {"name":"org.ow2.asm:asm-all:4.1"},{"name":"com.mojang:brigadier:1.0.18"}]}""");
        EngineLibraries.adapt(version);
        List<String> names = Json.arr(version, "libraries").asList().stream()
                .map(e -> Json.str(e.getAsJsonObject(), "name", "")).toList();
        assertEquals(List.of("org.lwjgl:lwjgl:3.3.3", "net.java.dev.jna:jna:5.13.0", "net.java.dev.jna:jna:5.17.0",
                "com.github.oshi:oshi-core:6.3.0", "org.ow2.asm:asm-all:5.0.4", "com.mojang:brigadier:1.0.18"), names);
        assertTrue(EngineLibraries.builtIn(Json.arr(version, "libraries").get(0).getAsJsonObject()));
    }
}
