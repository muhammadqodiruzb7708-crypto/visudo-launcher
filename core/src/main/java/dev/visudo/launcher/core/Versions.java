package dev.visudo.launcher.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Every published version of the game, newest first, from Mojang's own list. */
public final class Versions {
    /** So long a list from the last time is good enough: starting to play should not wait for the internet. */
    static final int FRESH_HOURS = 6;

    private static final String MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

    /** @param type release, snapshot, old_beta or old_alpha */
    public record Version(String id, String type, String url, String sha1, String releaseTime) {
        public boolean release() {
            return type.equals("release");
        }
    }

    private final Map<String, Version> byId = new LinkedHashMap<>();
    private final String latestRelease;

    Versions(JsonObject manifest) {
        for (JsonElement e : Json.arr(manifest, "versions")) {
            JsonObject o = e.getAsJsonObject();
            String id = Json.str(o, "id", "");
            byId.put(id, new Version(id, Json.str(o, "type", ""), Json.str(o, "url", ""),
                    Json.str(o, "sha1", ""), Json.str(o, "releaseTime", "")));
        }
        latestRelease = Json.str(Json.obj(manifest, "latest"), "release", "");
    }

    /** Loads the list from the internet, or the copy kept from last time when there is no connection. */
    static Versions load(Path cache) throws IOException {
        if (FileTools.fresh(cache, FRESH_HOURS)) {
            return new Versions(Json.read(cache));
        }
        try {
            String text = Http.get(MANIFEST);
            Versions v = new Versions(Json.object(text));
            Files.createDirectories(cache.getParent());
            Files.writeString(cache, text);
            return v;
        } catch (IOException e) {
            if (Files.isRegularFile(cache)) {
                return new Versions(Json.read(cache));
            }
            throw e;
        }
    }

    public String latestRelease() {
        return latestRelease;
    }

    public Version find(String id) {
        return byId.get(id);
    }

    public List<Version> all() {
        return new ArrayList<>(byId.values());
    }

    public List<Version> releases() {
        return byId.values().stream().filter(Version::release).toList();
    }

    /** Negative when a is older than b. Unknown versions count as the newest (a private build, for example). */
    public int compare(String a, String b) {
        return releaseTime(a).compareTo(releaseTime(b));
    }

    private String releaseTime(String id) {
        Version v = byId.get(id);
        return v == null ? "9999" : v.releaseTime();
    }

    /** The version file of the game itself; kept on disk after the first time. */
    JsonObject json(String id, Path versionsDir) throws IOException, LauncherException {
        Path file = versionsDir.resolve(id).resolve(id + ".json");
        Version v = byId.get(id);
        if (v == null) {
            if (Files.isRegularFile(file)) {
                return Json.read(file);
            }
            throw new LauncherException(id + " versiyasi Mojang ro'yxatida yo'q.");
        }
        if (!Files.isRegularFile(file) || !Http.sha1(file).equalsIgnoreCase(v.sha1())) {
            try {
                Http.download(v.url(), file, v.sha1(), new Progress());
            } catch (IOException e) {
                if (!Files.isRegularFile(file)) {
                    throw e;
                }
            }
        }
        return Json.read(file);
    }

    /** Puts a mod loader's profile on top of the version it is made for. */
    static JsonObject merge(JsonObject parent, JsonObject child) {
        JsonObject out = parent.deepCopy();
        for (Map.Entry<String, JsonElement> e : child.entrySet()) {
            switch (e.getKey()) {
                case "libraries", "arguments", "inheritsFrom" -> { }
                default -> out.add(e.getKey(), e.getValue());
            }
        }
        // The child's copy of a library wins over the parent's.
        Map<String, JsonElement> libraries = new LinkedHashMap<>();
        for (JsonElement e : Json.arr(child, "libraries")) {
            libraries.putIfAbsent(libraryKey(e.getAsJsonObject()), e);
        }
        for (JsonElement e : Json.arr(parent, "libraries")) {
            libraries.merge(libraryKey(e.getAsJsonObject()), e, (kept, dropped) -> kept);
        }
        JsonArray list = new JsonArray();
        libraries.values().forEach(list::add);
        out.add("libraries", list);

        JsonObject arguments = Json.obj(parent, "arguments").deepCopy();
        for (Map.Entry<String, JsonElement> e : Json.obj(child, "arguments").entrySet()) {
            JsonArray joined = Json.arr(arguments, e.getKey());
            joined.addAll(e.getValue().getAsJsonArray());
            arguments.add(e.getKey(), joined);
        }
        if (arguments.size() > 0) {
            out.add("arguments", arguments);
        }
        return out;
    }

    /** group:artifact plus the classifier, and the rules: old files list one library twice with different rules. */
    private static String libraryKey(JsonObject library) {
        String[] p = Json.str(library, "name", "").split(":");
        return (p.length > 1 ? p[0] + ":" + p[1] : p[0]) + (p.length > 3 ? ":" + p[3] : "")
                + (library.has("natives") ? "|natives" : "") + Json.arr(library, "rules");
    }
}
