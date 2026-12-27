package dev.visudo.launcher.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Which version speaks which network protocol and writes which world format. The table comes from
 * PrismarineJS/minecraft-data (MIT); a copy is built in, and a fresher one is fetched when there is internet.
 */
public final class Protocols {
    private static final String SOURCE =
            "https://raw.githubusercontent.com/PrismarineJS/minecraft-data/master/data/pc/common/protocolVersions.json";
    private static final Pattern VERSION = Pattern.compile("(?<![\\d.])(\\d{1,2}\\.\\d{1,2}(?:\\.\\d{1,2})?)(?![\\d.]*\\d)");

    record Row(String version, int protocol, int data) {
    }

    private final List<Row> rows;

    Protocols(List<Row> rows) {
        this.rows = List.copyOf(rows);
    }

    static Protocols builtIn() throws IOException {
        try (InputStream in = Protocols.class.getResourceAsStream("/dev/visudo/launcher/protocols.json")) {
            List<Row> rows = new ArrayList<>();
            for (JsonElement e : Json.parse(new String(Http.readAll(in), StandardCharsets.UTF_8)).getAsJsonArray()) {
                JsonArray a = e.getAsJsonArray();
                rows.add(new Row(a.get(0).getAsString(), a.get(1).getAsInt(), a.get(2).getAsInt()));
            }
            return new Protocols(rows);
        }
    }

    static Protocols load(Path cache) throws IOException {
        if (FileTools.fresh(cache, Versions.FRESH_HOURS)) {
            return parse(Files.readString(cache));
        }
        try {
            String text = Http.get(SOURCE);
            Protocols p = parse(text);
            Files.createDirectories(cache.getParent());
            Files.writeString(cache, text);
            return p;
        } catch (IOException e) {
            try {
                return parse(Files.readString(cache));
            } catch (IOException none) {
                return builtIn();
            }
        }
    }

    private static Protocols parse(String text) throws IOException {
        List<Row> rows = new ArrayList<>();
        try {
            for (JsonElement e : Json.parse(text).getAsJsonArray()) {
                JsonObject o = e.getAsJsonObject();
                if (o.has("usesNetty") && o.get("usesNetty").getAsBoolean()) {
                    rows.add(new Row(Json.str(o, "minecraftVersion", ""), (int) Json.num(o, "version", 0),
                            (int) Json.num(o, "dataVersion", 0)));
                }
            }
        } catch (IllegalStateException | UnsupportedOperationException e) {
            throw new IOException("the protocol table has an unknown form", e);
        }
        if (rows.size() < 100) {
            throw new IOException("the protocol table is too short");
        }
        return new Protocols(rows);
    }

    /** The version whose worlds carry this DataVersion, or null. */
    String byData(long data) {
        return data <= 0 ? null : rows.stream().filter(r -> r.data() == data).map(Row::version).findFirst().orElse(null);
    }

    int protocolOf(String version) {
        return rows.stream().filter(r -> r.version().equals(version)).mapToInt(Row::protocol).findFirst().orElse(-1);
    }

    /**
     * The version to join a server with.
     *
     * @param protocol what the server answered
     * @param text the version text the server shows ("Paper 1.21.4", "1.8.x-1.21.x", ...)
     * @return null when nothing fits
     */
    String forServer(int protocol, String text, Versions versions) {
        List<String> speaking = rows.stream().filter(r -> r.protocol() == protocol && versions.find(r.version()) != null)
                .map(Row::version).sorted((a, b) -> versions.compare(b, a)).toList();
        List<String> named = new ArrayList<>();
        Matcher m = VERSION.matcher(text);
        while (m.find()) {
            if (versions.find(m.group(1)) != null) {
                named.add(m.group(1));
            }
        }
        // Several versions can share a protocol (1.21 and 1.21.1): believe the text then.
        for (String v : speaking) {
            if (named.contains(v)) {
                return v;
            }
        }
        for (String v : speaking) {
            if (versions.find(v).release()) {
                return v;
            }
        }
        if (!speaking.isEmpty()) {
            return speaking.get(0);
        }
        return named.stream().max(versions::compare).orElse(null);
    }
}
