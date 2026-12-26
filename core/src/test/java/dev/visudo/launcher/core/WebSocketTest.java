package dev.visudo.launcher.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

class WebSocketTest {
    @Test
    void answersTheExampleOfTheStandard() {
        assertEquals("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=", WebSocket.accept("dGhlIHNhbXBsZSBub25jZQ=="));
    }

    @Test
    void talksToAServer() throws Exception {
        try (ServerSocket door = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            CompletableFuture<byte[]> heard = CompletableFuture.supplyAsync(() -> {
                try (Socket s = door.accept()) {
                    DataInputStream in = new DataInputStream(s.getInputStream());
                    String request = request(in);
                    assertTrue(request.contains("Authorization: Bearer KEY\r\n"));
                    String key = request.replaceAll("(?s).*Sec-WebSocket-Key: ([^\r]+)\r.*", "$1");
                    OutputStream out = s.getOutputStream();
                    out.write(("HTTP/1.1 101 Switching Protocols\r\nupgrade: websocket\r\nsec-websocket-accept: " + WebSocket.accept(key) + "\r\n\r\n")
                            .getBytes(StandardCharsets.ISO_8859_1));
                    // A text in two parts with a ping between them, then goodbye.
                    out.write(new byte[] {0x01, 2, 's', 'a', (byte) 0x89, 1, 7, (byte) 0x80, 3, 'l', 'o', 'm', (byte) 0x88, 0});
                    out.flush();
                    byte[] pong = frame(in);
                    assertArrayEquals(new byte[] {7}, pong);
                    return frame(in);
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            });
            byte[] data = new byte[70_000];
            data[69_999] = 5;
            try (WebSocket w = new WebSocket("http://127.0.0.1:" + door.getLocalPort() + "/x", "KEY")) {
                assertEquals("salom", w.read().text());
                assertNull(w.read());
                w.send(data.clone(), data.length);
                assertArrayEquals(data, heard.get());
            }
        }
    }

    @Test
    void showsWhatTheServerSays() throws Exception {
        try (ServerSocket door = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            CompletableFuture<Void> server = CompletableFuture.runAsync(() -> {
                try (Socket s = door.accept()) {
                    request(new DataInputStream(s.getInputStream()));
                    s.getOutputStream().write("HTTP/1.1 404 Not Found\r\nContent-Length: 17\r\n\r\n{\"error\":\"Yo'q\"} ".getBytes(StandardCharsets.UTF_8));
                    s.getOutputStream().flush();
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            });
            LauncherException e = assertThrows(LauncherException.class, () -> new WebSocket("http://127.0.0.1:" + door.getLocalPort() + "/x", "KEY").close());
            assertEquals("Yo'q", e.getMessage());
            server.get();
        }
    }

    private static String request(DataInputStream in) throws IOException {
        StringBuilder b = new StringBuilder();
        while (b.indexOf("\r\n\r\n") < 0) {
            b.append((char) in.readUnsignedByte());
        }
        return b.toString();
    }

    private static byte[] frame(DataInputStream in) throws IOException {
        in.readUnsignedByte();
        long n = in.readUnsignedByte() & 127;
        n = n == 126 ? in.readUnsignedShort() : n == 127 ? in.readLong() : n;
        byte[] mask = new byte[4];
        in.readFully(mask);
        byte[] b = new byte[(int) n];
        in.readFully(b);
        for (int i = 0; i < b.length; i++) {
            b[i] ^= mask[i & 3];
        }
        return b;
    }
}
