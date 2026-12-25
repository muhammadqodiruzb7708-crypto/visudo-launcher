package dev.visudo.launcher.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;

/** host[:port] as players type it. */
public record ServerAddress(String host, int port, boolean portGiven) {
    static final int DEFAULT_PORT = 25565;

    public static ServerAddress parse(String text) {
        String s = text.trim();
        String host = s;
        String port = null;
        if (s.startsWith("[")) {
            int end = s.indexOf(']');
            if (end < 0) {
                throw new IllegalArgumentException(text);
            }
            host = s.substring(1, end);
            port = s.startsWith(":", end + 1) ? s.substring(end + 2) : null;
        } else if (s.indexOf(':') >= 0 && s.indexOf(':') == s.lastIndexOf(':')) {
            host = s.substring(0, s.indexOf(':'));
            port = s.substring(s.indexOf(':') + 1);
        }
        if (host.isEmpty() || !host.matches("[\\p{L}\\p{N}._:-]+") || host.startsWith("-")) {
            throw new IllegalArgumentException(text);
        }
        int number = port == null ? DEFAULT_PORT : Integer.parseInt(port);
        if (number < 1 || number > 65535) {
            throw new IllegalArgumentException(text);
        }
        return new ServerAddress(host, number, port != null);
    }

    /** Follows the DNS "SRV" record most public servers use. Asked over https, which also works on Android. */
    ServerAddress resolve() {
        if (portGiven || host.matches("[\\d.]+") || host.contains(":") || !host.contains(".")) {
            return this;
        }
        try {
            JsonObject answer = Http.getObject("https://dns.google/resolve?type=SRV&name=_minecraft._tcp." + Http.encode(host));
            for (JsonElement e : Json.arr(answer, "Answer")) {
                String[] p = Json.str(e.getAsJsonObject(), "data", "").split(" ");
                if (Json.num(e.getAsJsonObject(), "type", 0) == 33 && p.length == 4) {
                    return new ServerAddress(p[3].replaceAll("\\.$", ""), Integer.parseInt(p[2]), true);
                }
            }
        } catch (IOException | NumberFormatException ignored) {
            // No record: the plain address is used.
        }
        return this;
    }
}
