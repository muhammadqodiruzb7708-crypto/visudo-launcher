package dev.visudo.launcher.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Shows Visudo skins inside the game. The work is done by CustomSkinLoader, an open mod for every loader and version;
 * here it is only told where to look: first the player's own file, then our server, then Mojang as usual.
 */
final class SkinMod {
    static final String PROJECT = "idMHQ4n2";
    static final String TITLE = "CustomSkinLoader";
    /** Entries of ours in the mod's list start with this word, so that the player's own entries are left alone. */
    private static final String OURS = "Visudo";

    private SkinMod() {
    }

    /**
     * @param player name the player has in the game
     * @param skin the player's own picture, or null
     * @param root address of the skin server, or null
     */
    static void configure(Path gameDir, String player, Path skin, boolean slim, String root) throws IOException {
        Path dir = gameDir.resolve("CustomSkinLoader");
        Path file = dir.resolve("CustomSkinLoader.json");
        boolean fresh = !Files.isRegularFile(file);
        JsonObject config;
        try {
            config = fresh ? new JsonObject() : Json.read(file);
        } catch (IOException e) {
            // The mod renames a broken file and starts again, so do we.
            config = new JsonObject();
            fresh = true;
        }
        JsonArray list = new JsonArray();
        FileTools.deleteTree(dir.resolve("Visudo"));
        if (skin != null) {
            Path own = dir.resolve("Visudo");
            Files.createDirectories(own);
            Files.copy(skin, FileTools.inside(own, player + ".png"), StandardCopyOption.REPLACE_EXISTING);
            JsonObject o = new JsonObject();
            o.addProperty("name", OURS + " (own)");
            o.addProperty("type", "Legacy");
            o.addProperty("checkPNG", false);
            o.addProperty("skin", "Visudo/{USERNAME}.png");
            o.addProperty("model", slim ? "slim" : "default");
            list.add(o);
        }
        if (root != null) {
            JsonObject o = new JsonObject();
            o.addProperty("name", OURS);
            o.addProperty("type", "CustomSkinAPI");
            o.addProperty("root", root);
            list.add(o);
        }
        if (fresh) {
            JsonObject mojang = new JsonObject();
            mojang.addProperty("name", "Mojang");
            mojang.addProperty("type", "MojangAPI");
            list.add(mojang);
        }
        for (JsonElement e : Json.arr(config, "loadlist")) {
            if (e.isJsonObject() && !Json.str(e.getAsJsonObject(), "name", "").startsWith(OURS)) {
                list.add(e);
            }
        }
        config.add("loadlist", list);
        if (!config.has("version")) {
            config.addProperty("version", "0");
        }
        // Otherwise a new skin would show up only after the mod's own waiting time.
        config.addProperty("enableLocalProfileCache", false);
        Json.save(file, config);
    }

    /** True when the launcher has put it there, up to 0.9.0 for every version. */
    static boolean ours(Instances.Instance instance) {
        Path file = instance.dir().resolve("CustomSkinLoader/CustomSkinLoader.json");
        try {
            return installed(instance) && Files.isRegularFile(file) && Files.readString(file).contains("\"" + OURS);
        } catch (IOException e) {
            return false;
        }
    }

    static void remove(Instances.Instance instance) throws IOException {
        for (Modrinth.Installed i : Modrinth.installed(instance)) {
            if (i.projectId().equals(PROJECT)) {
                Modrinth.remove(instance, i);
            }
        }
        FileTools.deleteTree(instance.dir().resolve("CustomSkinLoader"));
    }

    static boolean installed(Instances.Instance instance) {
        return Modrinth.installed(instance).stream().anyMatch(i -> i.projectId().equals(PROJECT));
    }
}
