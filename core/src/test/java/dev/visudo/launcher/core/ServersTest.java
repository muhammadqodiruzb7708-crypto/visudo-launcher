package dev.visudo.launcher.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServersTest {
    @TempDir
    Path dir;

    @Test
    void asksAServerForItsVersion() throws Exception {
        AtomicInteger asked = new AtomicInteger();
        String json = "{\"version\":{\"name\":\"Paper 1.21.4\",\"protocol\":769},\"players\":{\"online\":3,\"max\":20},"
                + "\"description\":{\"text\":\"\u00a7aSalom \",\"extra\":[{\"text\":\"dunyo\"}]}}";
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread t = new Thread(() -> answer(socket, json, asked));
            t.start();
            ServerPing.Status s = ServerPing.ping(ServerAddress.parse("127.0.0.1:" + socket.getLocalPort()), -1);
            t.join();
            assertEquals(-1, asked.get());
            assertEquals("Salom dunyo", s.motd());
            assertEquals(3, s.online());
            assertEquals("1.21.4", Protocols.builtIn().forServer(s.protocol(), s.version(), TestData.versions()));
        }
    }

    private static void answer(ServerSocket socket, String json, AtomicInteger asked) {
        try (Socket s = socket.accept()) {
            DataInputStream in = new DataInputStream(s.getInputStream());
            ServerPing.varInt(in);
            ServerPing.varInt(in);
            asked.set(ServerPing.varInt(in));
            in.skipNBytes(ServerPing.varInt(in) + 2);
            ServerPing.varInt(in);
            ServerPing.varInt(in);
            ServerPing.varInt(in);
            byte[] text = json.getBytes(StandardCharsets.UTF_8);
            ByteArrayOutputStream packet = new ByteArrayOutputStream();
            DataOutputStream p = new DataOutputStream(packet);
            ServerPing.varInt(p, 0);
            ServerPing.varInt(p, text.length);
            p.write(text);
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            ServerPing.varInt(out, packet.size());
            packet.writeTo(out);
            out.flush();
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void picksTheVersionFromProtocolAndText() throws Exception {
        Protocols p = Protocols.builtIn();
        Versions v = TestData.versions();
        assertEquals("1.21.1", p.forServer(767, "Purpur", v));
        assertEquals("1.21", p.forServer(767, "Paper 1.21", v));
        assertEquals("1.8.9", p.forServer(47, "Requires MC 1.8 / 1.21", v));
        assertEquals("1.21.11", p.forServer(-1, "1.8.9-1.21.11", v));
        assertEquals("26.3", p.forServer(777, "", v));
        assertNull(p.forServer(-1, "Visudo", v));
    }

    @Test
    void readsAddresses() {
        assertEquals(new ServerAddress("mc.example.uz", 25565, false), ServerAddress.parse(" mc.example.uz "));
        assertEquals(new ServerAddress("10.0.0.2", 25570, true), ServerAddress.parse("10.0.0.2:25570"));
        assertEquals(new ServerAddress("::1", 25565, false), ServerAddress.parse("::1"));
        assertEquals(new ServerAddress("::1", 7, true), ServerAddress.parse("[::1]:7"));
        for (String bad : new String[] {"", "a b", "--demo", "x:99999", "x:port"}) {
            assertThrows(IllegalArgumentException.class, () -> ServerAddress.parse(bad), bad);
        }
    }

    @Test
    void remembersServers() throws Exception {
        Path file = dir.resolve("servers.json");
        Servers s = new Servers(file);
        s.add(new Servers.Server("A", "a.uz", null));
        s.add(new Servers.Server("B", "b.uz", "1.8.9"));
        s.add(new Servers.Server("A2", "A.uz", null));
        assertEquals(s.all(), new Servers(file).all());
        assertEquals(2, s.all().size());
    }
}
