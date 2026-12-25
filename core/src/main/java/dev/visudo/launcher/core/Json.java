package dev.visudo.launcher.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Small helpers around Gson. */
public final class Json {
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private Json() {
    }

    static JsonElement parse(String text) throws IOException {
        try {
            return JsonParser.parseString(text);
        } catch (JsonParseException e) {
            throw new IOException("bad JSON: " + e.getMessage(), e);
        }
    }

    static JsonObject object(String text) throws IOException {
        JsonElement e = parse(text);
        if (!e.isJsonObject()) {
            throw new IOException("bad JSON: an object was expected");
        }
        return e.getAsJsonObject();
    }

    static JsonObject read(Path file) throws IOException {
        return object(Files.readString(file));
    }

    static String str(JsonObject o, String key, String fallback) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() || !e.isJsonPrimitive() ? fallback : e.getAsString();
    }

    static long num(JsonObject o, String key, long fallback) {
        JsonElement e = o.get(key);
        try {
            return e == null || !e.isJsonPrimitive() ? fallback : e.getAsLong();
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    static JsonObject obj(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
    }

    static JsonArray arr(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonArray() ? e.getAsJsonArray() : new JsonArray();
    }

    /** Reads a settings-like file; a missing or damaged file gives the fallback. */
    static <T> T load(Path file, Class<T> type, T fallback) {
        try {
            T value = GSON.fromJson(Files.readString(file), type);
            return value == null ? fallback : value;
        } catch (IOException | JsonParseException e) {
            return fallback;
        }
    }

    /** Writes through a temporary file, so a crash never leaves half a file. */
    static void save(Path file, Object value) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path part = file.resolveSibling(file.getFileName() + ".part");
        Files.writeString(part, GSON.toJson(value));
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
