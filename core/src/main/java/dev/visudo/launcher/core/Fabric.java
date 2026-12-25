package dev.visudo.launcher.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** The Fabric mod loader, installed from its own web service. */
final class Fabric {
    private static final String META = "https://meta.fabricmc.net/v2/versions/loader/";

    private Fabric() {
    }

    static String newestLoader(String game) throws IOException, LauncherException {
        JsonArray list;
        try {
            list = Json.parse(Http.get(META + Http.encode(game).replace("+", "%20"))).getAsJsonArray();
        } catch (FileNotFoundException e) {
            list = new JsonArray();
        }
        String first = null;
        for (JsonElement e : list) {
            JsonObject loader = Json.obj(e.getAsJsonObject(), "loader");
            String version = Json.str(loader, "version", null);
            if (loader.has("stable") && loader.get("stable").getAsBoolean()) {
                return version;
            }
            first = first == null ? version : first;
        }
        if (first == null) {
            throw new LauncherException("Fabric " + game + " versiyasini qo'llamaydi, shuning uchun mod qo'shib bo'lmaydi.");
        }
        return first;
    }

    static JsonObject profile(String game, String loader, Path versionsDir) throws IOException {
        String id = "fabric-loader-" + loader + "-" + game;
        Path file = versionsDir.resolve(id).resolve(id + ".json");
        if (!Files.isRegularFile(file)) {
            JsonObject json = Http.getObject(META + Http.encode(game).replace("+", "%20") + "/" + Http.encode(loader) + "/profile/json");
            Json.save(file, json);
        }
        return Json.read(file);
    }
}
