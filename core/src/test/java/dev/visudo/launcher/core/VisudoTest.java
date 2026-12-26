package dev.visudo.launcher.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VisudoTest {
    @TempDir
    Path dir;

    static byte[] png(int width, int height) {
        byte[] b = new byte[60];
        System.arraycopy(new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 13, 'I', 'H', 'D', 'R'}, 0, b, 0, 16);
        b[18] = (byte) (width >> 8);
        b[19] = (byte) width;
        b[22] = (byte) (height >> 8);
        b[23] = (byte) height;
        return b;
    }

    @Test
    void aProfileWorksWithoutAServer() throws Exception {
        Visudo v = new Visudo(dir, "");
        assertFalse(v.online());
        assertThrows(LauncherException.class, () -> v.create("a b"));
        assertThrows(LauncherException.class, () -> v.create("../../etc"));
        v.create(" Ali_uz ");
        v.wear(png(64, 64), true);
        Visudo again = new Visudo(dir, "");
        assertEquals("Ali_uz", again.current().name());
        assertTrue(again.current().slim());
        assertTrue(Files.isRegularFile(again.skin()));
        assertNull(again.skinRoot());
        assertEquals(again.current(), again.send(null));
        again.signOut();
        assertNull(new Visudo(dir, "").current());
        assertNull(again.skin());
    }

    @Test
    void onlyRealSkinsAreTaken() throws Exception {
        Visudo.check(png(64, 32));
        assertThrows(LauncherException.class, () -> Visudo.check(png(128, 128)));
        assertThrows(LauncherException.class, () -> Visudo.check(new byte[60]));
        assertThrows(LauncherException.class, () -> Visudo.check(new byte[3]));
    }

    @Test
    void theServerMustBeSafe() {
        assertEquals("", Visudo.address(""));
        assertEquals("https://a.workers.dev", Visudo.address("https://a.workers.dev"));
        assertEquals("http://127.0.0.1:8787", Visudo.address("http://127.0.0.1:8787"));
        assertThrows(IllegalArgumentException.class, () -> Visudo.address("http://a.uz"));
    }

    @Test
    void theModIsToldWhereToLook() throws Exception {
        Path skin = dir.resolve("s.png");
        Files.write(skin, png(64, 64));
        Path file = dir.resolve("CustomSkinLoader/CustomSkinLoader.json");
        SkinMod.configure(dir, "Ali_uz", skin, true, "https://a.uz/csl/");
        assertTrue(Files.isRegularFile(dir.resolve("CustomSkinLoader/Visudo/Ali_uz.png")));
        JsonArray list = Json.arr(Json.read(file), "loadlist");
        assertEquals(3, list.size());
        assertEquals("slim", Json.str(list.get(0).getAsJsonObject(), "model", ""));
        assertEquals("https://a.uz/csl/", Json.str(list.get(1).getAsJsonObject(), "root", ""));

        // The player's own entry stays; ours are replaced and not repeated.
        JsonObject config = Json.read(file);
        JsonObject own = new JsonObject();
        own.addProperty("name", "Mening saytim");
        Json.arr(config, "loadlist").add(own);
        Json.save(file, config);
        SkinMod.configure(dir, "Ali_uz", null, false, null);
        list = Json.arr(Json.read(file), "loadlist");
        assertEquals(2, list.size());
        assertEquals("Mening saytim", Json.str(list.get(1).getAsJsonObject(), "name", ""));
        assertFalse(Files.exists(dir.resolve("CustomSkinLoader/Visudo")));
    }
}
