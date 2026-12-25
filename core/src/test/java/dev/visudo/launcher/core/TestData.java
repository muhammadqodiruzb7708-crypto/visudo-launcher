package dev.visudo.launcher.core;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

/** Makes the small files the tests need. */
final class TestData {
    private TestData() {
    }

    static Path world(Path saves, String folder, String name, int dataVersion, String versionName) throws IOException {
        Path dir = saves.resolve(folder);
        Files.createDirectories(dir.resolve("region"));
        Files.writeString(dir.resolve("region/r.0.0.mca"), "chunks of " + name);
        Files.writeString(dir.resolve("session.lock"), "x");
        Map<String, Object> data = new java.util.LinkedHashMap<>();
        data.put("LevelName", name);
        data.put("LastPlayed", 1_700_000_000_000L + dataVersion);
        data.put("GameType", 1);
        if (dataVersion > 0) {
            data.put("DataVersion", dataVersion);
            data.put("Version", Map.of("Name", versionName, "Id", dataVersion));
        }
        try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(dir.resolve("level.dat")))) {
            out.write(nbt(Map.of("Data", data)));
        }
        return dir;
    }

    static byte[] nbt(Map<String, Object> root) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeByte(10);
        out.writeUTF("");
        compound(out, root);
        return bytes.toByteArray();
    }

    @SuppressWarnings("unchecked")
    private static void compound(DataOutputStream out, Map<String, Object> map) throws IOException {
        for (Map.Entry<String, Object> e : map.entrySet()) {
            Object v = e.getValue();
            out.writeByte(v instanceof Byte ? 1 : v instanceof Integer ? 3 : v instanceof Long ? 4 : v instanceof String ? 8 : 10);
            out.writeUTF(e.getKey());
            if (v instanceof Byte b) {
                out.writeByte(b);
            } else if (v instanceof Integer i) {
                out.writeInt(i);
            } else if (v instanceof Long l) {
                out.writeLong(l);
            } else if (v instanceof String s) {
                out.writeUTF(s);
            } else {
                compound(out, (Map<String, Object>) v);
            }
        }
        out.writeByte(0);
    }

    static Versions versions() throws IOException {
        StringBuilder s = new StringBuilder("{\"latest\":{\"release\":\"26.4.1\"},\"versions\":[");
        String[][] all = {{"26.4.1", "release"}, {"26.4", "release"}, {"26.3", "release"}, {"1.21.11", "release"}, {"1.21.4", "release"},
            {"1.21.1", "release"}, {"1.21", "release"}, {"24w14a", "snapshot"}, {"1.20.1", "release"}, {"1.12.2", "release"}, {"1.8.9", "release"}};
        for (int i = 0; i < all.length; i++) {
            s.append(i == 0 ? "" : ",").append("{\"id\":\"").append(all[i][0]).append("\",\"type\":\"").append(all[i][1])
                    .append("\",\"url\":\"\",\"sha1\":\"\",\"releaseTime\":\"").append(2100 - i).append("\"}");
        }
        return new Versions(Json.object(s + "]}"));
    }
}
