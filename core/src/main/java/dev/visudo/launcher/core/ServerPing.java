package dev.visudo.launcher.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Asks a server for the line it shows in the server list. */
public final class ServerPing {
    private static final int TIMEOUT_MS = 6000;
    private static final int MAX_ANSWER = 2 * 1024 * 1024;

    /** @param icon PNG bytes, or null */
    public record Status(String version, int protocol, int online, int max, String motd, byte[] icon, int latencyMs) {
    }

    private ServerPing() {
    }

    /** @param protocol the protocol we claim to speak; -1 makes a server name its own */
    static Status ping(ServerAddress typed, int protocol) throws IOException {
        ServerAddress address = typed.resolve();
        try (Socket socket = new Socket()) {
            socket.setSoTimeout(TIMEOUT_MS);
            long start = System.nanoTime();
            socket.connect(new InetSocketAddress(address.host(), address.port()), TIMEOUT_MS);
            int latency = (int) ((System.nanoTime() - start) / 1_000_000);
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());

            ByteArrayOutputStream handshake = new ByteArrayOutputStream();
            DataOutputStream h = new DataOutputStream(handshake);
            varInt(h, 0);
            varInt(h, protocol);
            byte[] host = typed.host().getBytes(StandardCharsets.UTF_8);
            varInt(h, host.length);
            h.write(host);
            h.writeShort(address.port());
            varInt(h, 1);
            varInt(out, handshake.size());
            handshake.writeTo(out);
            varInt(out, 1);
            varInt(out, 0);
            out.flush();

            DataInputStream in = new DataInputStream(socket.getInputStream());
            varInt(in);
            if (varInt(in) != 0) {
                throw new IOException("unexpected answer");
            }
            int length = varInt(in);
            if (length < 0 || length > MAX_ANSWER) {
                throw new IOException("unexpected answer");
            }
            byte[] json = new byte[length];
            in.readFully(json);
            return parse(new String(json, StandardCharsets.UTF_8), latency);
        }
    }

    static Status parse(String text, int latency) throws IOException {
        JsonObject o = Json.object(text);
        JsonObject version = Json.obj(o, "version");
        JsonObject players = Json.obj(o, "players");
        byte[] icon = null;
        String favicon = Json.str(o, "favicon", "");
        int comma = favicon.indexOf(',');
        if (favicon.startsWith("data:image/png") && comma > 0) {
            try {
                icon = Base64.getMimeDecoder().decode(favicon.substring(comma + 1));
            } catch (IllegalArgumentException ignored) {
                // A broken icon is not worth failing for.
            }
        }
        StringBuilder motd = new StringBuilder();
        flatten(o.get("description"), motd, 0);
        return new Status(clean(Json.str(version, "name", "")), (int) Json.num(version, "protocol", -1),
                (int) Json.num(players, "online", 0), (int) Json.num(players, "max", 0), clean(motd.toString()), icon, latency);
    }

    /** Chat text can be a string, an object with children, or a list. */
    private static void flatten(JsonElement e, StringBuilder out, int depth) {
        if (e == null || e.isJsonNull() || depth > 32) {
            return;
        }
        if (e.isJsonPrimitive()) {
            out.append(e.getAsString());
        } else if (e.isJsonArray()) {
            e.getAsJsonArray().forEach(x -> flatten(x, out, depth + 1));
        } else {
            JsonObject o = e.getAsJsonObject();
            out.append(Json.str(o, "text", Json.str(o, "translate", "")));
            flatten(o.get("extra"), out, depth + 1);
        }
    }

    static String clean(String s) {
        return s.replaceAll("\u00a7.", "").replaceAll("[ \\t]*\\R[ \\t]*", "\n").strip();
    }

    static void varInt(DataOutputStream out, int value) throws IOException {
        int v = value;
        while ((v & ~0x7f) != 0) {
            out.writeByte(v & 0x7f | 0x80);
            v >>>= 7;
        }
        out.writeByte(v);
    }

    static int varInt(DataInputStream in) throws IOException {
        int value = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            int b = in.readUnsignedByte();
            value |= (b & 0x7f) << shift;
            if ((b & 0x80) == 0) {
                return value;
            }
        }
        throw new IOException("bad number in the answer");
    }
}
