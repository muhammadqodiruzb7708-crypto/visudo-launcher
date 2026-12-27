package dev.visudo.launcher.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OwnerTest {
    private static byte[] mod(String version) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("fabric.mod.json"));
            zip.write(("{\"id\":\"x\",\"name\":\"x\",\"version\":\"" + version + "\",\"depends\":{\"minecraft\":\"~1.21.11\",\"fabricloader\":\">=0.20.1\"}}").getBytes(StandardCharsets.UTF_8));
        }
        return out.toByteArray();
    }

    private static JsonArray releases(String tag, String url) throws IOException {
        return Json.parse("[{\"tag_name\":\"empty\",\"assets\":[]},{\"tag_name\":\"" + tag + "\",\"assets\":["
                + "{\"name\":\"x-sources.jar\",\"browser_download_url\":\"http://127.0.0.1:1/no\"},"
                + "{\"name\":\"x.jar\",\"browser_download_url\":\"" + url + tag + "\"}]}]").getAsJsonArray();
    }

    @Test
    void opensOnlyWithTheCodeAndTellsNothingBefore(@TempDir Path dir) throws Exception {
        String sealed = Owner.seal("test so'z 1", "someone/thing");
        assertFalse(new String(java.util.Base64.getDecoder().decode(sealed), StandardCharsets.ISO_8859_1).contains("someone"));
        assertNotEquals(sealed, Owner.seal("test so'z 1", "someone/thing"));
        Owner owner = new Owner(dir, sealed);
        assertTrue(owner.exists());
        assertFalse(owner.unlock(""));
        assertFalse(owner.unlock("test"));
        assertFalse(owner.unlocked());
        assertTrue(owner.unlock(" Test SO'Z1 "), "spaces and capitals do not matter");
        assertTrue(new Owner(dir, sealed).unlocked(), "asked only once on a device");
        assertFalse(new Owner(dir, Owner.seal("another", "someone/thing")).unlocked(), "a new code locks it again");
        owner.lock();
        assertFalse(new Owner(dir, sealed).unlocked());
        assertFalse(new Owner(dir, "").exists());
        assertFalse(new Owner(dir, "").unlock("test so'z 1"));
    }

    @Test
    void takesTheNewestReleaseAndUpdates(@TempDir Path dir) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", e -> {
            String tag = e.getRequestURI().getPath().substring(1);
            byte[] body = tag.equals("bad") ? new byte[] {1, 2, 3} : mod(tag);
            e.sendResponseHeaders(200, body.length);
            e.getResponseBody().write(body);
            e.close();
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
            String sealed = Owner.seal("a b c", "someone/thing");
            Owner owner = new Owner(dir, sealed);
            assertNull(owner.title());
            assertTrue(owner.take(releases("1", url), new Progress()));
            assertEquals(List.of(), owner.files("1.21.11"), "locked");
            assertTrue(owner.unlock("abc"));
            assertEquals(1, owner.files("1.21.11").size());
            assertEquals(List.of(), owner.files("1.21.1"));
            assertTrue(owner.content("0.20.1") && owner.content("0.21.0") && owner.content("1.0"));
            assertFalse(owner.content("0.19.4") || owner.content("0.20.0"));
            assertFalse(owner.take(releases("1", url), new Progress()), "nothing new");
            Path old = owner.files("1.21.11").get(0);
            assertThrows(IOException.class, () -> owner.take(releases("bad", url), new Progress()));
            assertEquals(old, owner.files("1.21.11").get(0), "a damaged file does not replace a good one");
            Thread.sleep(5);
            assertTrue(owner.take(releases("2", url), new Progress()));
            assertTrue(owner.title().startsWith("x 2"));
            assertNotEquals(old, owner.files("1.21.11").get(0));
            assertTrue(Files.exists(old), "a game that is opening may still need it");
            assertEquals(1, new Owner(dir, sealed).files("1.21.11").size());
            assertFalse(Files.exists(old));
        } finally {
            server.stop(0);
        }
    }
}
