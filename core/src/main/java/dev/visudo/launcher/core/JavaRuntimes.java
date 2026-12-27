package dev.visudo.launcher.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The Java each version of the game needs, fetched from Mojang like the official launcher does. */
final class JavaRuntimes {
    private static final String INDEX = "https://launchermeta.mojang.com/v1/products/java-runtime/"
            + "2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json";

    private final Path dir;
    private final Os os;

    JavaRuntimes(Path dir, Os os) {
        this.dir = dir;
        this.os = os;
    }

    /** Returns the java program, downloading the runtime first when it is not here yet. */
    Path ensure(String component, Progress progress) throws IOException, LauncherException {
        Path home = dir.resolve(component);
        Path done = home.resolve(".complete");
        Path java = home.resolve(os.windows() ? "bin/javaw.exe"
                : os.name().equals("osx") ? "jre.bundle/Contents/Home/bin/java" : "bin/java");
        if (Files.exists(done) && Files.exists(java)) {
            return java;
        }
        progress.stage("Java tayyorlanmoqda");
        String manifestUrl = null;
        JsonObject index = Http.getObject(INDEX);
        // An Apple Silicon Mac runs the Intel runtime (Rosetta) for versions that have no other.
        List<String> keys = new ArrayList<>(List.of(os.runtimeKey()));
        if (os.runtimeKey().equals("mac-os-arm64")) {
            keys.add("mac-os");
        } else if (os.runtimeKey().equals("windows-arm64")) {
            keys.add("windows-x64");
        }
        for (String key : keys) {
            JsonArray found = Json.arr(Json.obj(index, key), component);
            if (!found.isEmpty()) {
                manifestUrl = Json.str(Json.obj(found.get(0).getAsJsonObject(), "manifest"), "url", null);
                break;
            }
        }
        if (manifestUrl == null) {
            throw new LauncherException("Bu kompyuter turi (" + os.runtimeKey() + ") uchun " + component
                    + " Java topilmadi. Sozlamalarda o'z Java yo'lingizni ko'rsating.");
        }
        List<Downloads.Item> files = new ArrayList<>();
        List<Path> executables = new ArrayList<>();
        List<Map.Entry<Path, String>> links = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : Json.obj(Http.getObject(manifestUrl), "files").entrySet()) {
            Path target = FileTools.inside(home, e.getKey());
            JsonObject f = e.getValue().getAsJsonObject();
            switch (Json.str(f, "type", "")) {
                case "directory" -> Files.createDirectories(target);
                case "link" -> links.add(Map.entry(target, Json.str(f, "target", "")));
                case "file" -> {
                    JsonObject raw = Json.obj(Json.obj(f, "downloads"), "raw");
                    files.add(new Downloads.Item(Json.str(raw, "url", ""), target,
                            Json.str(raw, "sha1", ""), Json.num(raw, "size", 0)));
                    if (f.has("executable") && f.get("executable").getAsBoolean()) {
                        executables.add(target);
                    }
                }
                default -> { }
            }
        }
        Downloads.run("Java yuklanmoqda", files, progress);
        for (Path p : executables) {
            p.toFile().setExecutable(true, false);
        }
        for (Map.Entry<Path, String> link : links) {
            Path target = link.getKey();
            Files.createDirectories(target.getParent());
            Files.deleteIfExists(target);
            FileTools.inside(home, home.relativize(target.getParent().resolve(link.getValue()).normalize()).toString());
            Files.createSymbolicLink(target, Path.of(link.getValue()));
        }
        Files.writeString(done, "");
        return java;
    }
}
