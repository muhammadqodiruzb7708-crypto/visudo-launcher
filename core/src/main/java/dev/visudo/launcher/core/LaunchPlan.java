package dev.visudo.launcher.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Builds the command line that starts the game. */
final class LaunchPlan {
    /** What to open as soon as the game is up. */
    record Target(String world, String server, String title) {
        static final Target MENU = new Target(null, null, null);

        /** @param title the world's name, which can differ from its folder */
        static Target world(String folder, String title) {
            return new Target(folder, null, title);
        }

        static Target server(String address, String title) {
            return new Target(null, address, title);
        }
    }

    private static final Pattern VARIABLE = Pattern.compile("\\$\\{([A-Za-z_]+)\\}");
    /** What Mojang's launcher gives to versions that do not bring settings of their own: short pauses instead of long ones. */
    private static final List<String> SMOOTH = List.of("-XX:+UnlockExperimentalVMOptions", "-XX:+UseG1GC", "-XX:G1NewSizePercent=20",
            "-XX:G1ReservePercent=20", "-XX:MaxGCPauseMillis=50", "-XX:G1HeapRegionSize=32M", "-XX:+PerfDisableSharedMem");
    /** Without it Java stops several times during the start only to make more room for the game's classes. */
    private static final String ROOM = "-XX:MetaspaceSize=256m";
    /** The memory limit is the player's setting, so the file's own limits are left out. */
    private static final Set<String> MEMORY_FLAGS = Set.of("-XX:MaxRAMPercentage", "-XX:ErgoHeapSizeLimit");

    private LaunchPlan() {
    }

    /** True when this version can open a world or server by itself (the "quick play" arguments, since 1.20). */
    static boolean quickPlay(JsonObject json) {
        return Json.obj(json, "arguments").toString().contains("${quickPlaySingleplayer}");
    }

    /**
     * @param account the signed-in player, or null for the game's demo mode
     * @param guest name of the player in the demo
     */
    static List<String> command(Installer.Installed game, Account account, String guest, Target target, Path gameDir, int memoryMb, Os os) {
        JsonObject json = game.json();
        JsonObject arguments = Json.obj(json, "arguments");
        Set<String> features = Set.of();
        Map<String, String> vars = variables(game, account, guest, gameDir);

        List<String> out = new ArrayList<>();
        out.add(game.java().toString());
        out.add("-Xmx" + memoryMb + "M");
        out.add(ROOM);
        for (String flag : expand(Json.arr(arguments, "default-user-jvm"), os, features, vars)) {
            if (!MEMORY_FLAGS.contains(flag.split("=", 2)[0])) {
                out.add(flag);
            }
        }
        if (!arguments.has("default-user-jvm")) {
            out.addAll(SMOOTH);
        }
        if (arguments.has("jvm")) {
            out.addAll(expand(Json.arr(arguments, "jvm"), os, features, vars));
        } else {
            if (os.name().equals("osx") && Json.obj(json, "javaVersion").has("component")
                    && !Json.str(Json.obj(json, "javaVersion"), "component", "").equals("jre-legacy")) {
                out.add("-XstartOnFirstThread");
            }
            out.add("-Djava.library.path=" + game.natives());
            out.add("-cp");
            out.add(vars.get("classpath"));
        }
        if (game.logConfig() != null) {
            String argument = Json.str(Json.obj(Json.obj(json, "logging"), "client"), "argument", "");
            if (!argument.isEmpty()) {
                out.add(argument.replace("${path}", game.logConfig().toString()));
            }
        }
        out.add(Json.str(json, "mainClass", "net.minecraft.client.main.Main"));
        out.addAll(arguments(game, account, guest, target, gameDir, os));
        return out;
    }

    /** The part of the command line that is for the game itself and not for Java. */
    static List<String> arguments(Installer.Installed game, Account account, String guest, Target target, Path gameDir, Os os) {
        JsonObject json = game.json();
        JsonObject arguments = Json.obj(json, "arguments");
        boolean quick = quickPlay(json);
        Set<String> features = new HashSet<>();
        Map<String, String> vars = variables(game, account, guest, gameDir);
        if (account == null) {
            features.add("is_demo_user");
        }
        if (quick && target.world() != null) {
            features.add("is_quick_play_singleplayer");
            vars.put("quickPlaySingleplayer", target.world());
        }
        if (quick && target.server() != null) {
            features.add("is_quick_play_multiplayer");
            vars.put("quickPlayMultiplayer", target.server());
        }

        List<String> out = new ArrayList<>();
        if (json.has("minecraftArguments") && !arguments.has("game")) {
            for (String part : Json.str(json, "minecraftArguments", "").split(" ")) {
                out.add(fill(part, vars));
            }
            if (account == null) {
                out.add("--demo");
            }
        } else {
            out.addAll(expand(Json.arr(arguments, "game"), os, features, vars));
        }
        if (!quick && target.server() != null) {
            ServerAddress a = ServerAddress.parse(target.server());
            out.add("--server");
            out.add(a.host());
            out.add("--port");
            out.add(Integer.toString(a.port()));
        }
        return out;
    }

    private static Map<String, String> variables(Installer.Installed game, Account account, String guest, Path gameDir) {
        Map<String, String> v = new HashMap<>();
        String token = account == null ? "0" : account.minecraftToken();
        String uuid = account == null ? "00000000000000000000000000000000" : account.uuid();
        v.put("auth_player_name", account == null ? guest : account.name());
        v.put("auth_uuid", uuid);
        v.put("auth_access_token", token);
        v.put("auth_session", "token:" + token + ":" + uuid);
        v.put("auth_xuid", "");
        v.put("clientid", "");
        v.put("user_type", "msa");
        v.put("user_properties", "{}");
        v.put("version_name", Json.str(game.json(), "id", game.game()));
        v.put("version_type", Json.str(game.json(), "type", "release"));
        v.put("game_directory", gameDir.toString());
        v.put("assets_root", game.assets().toString());
        v.put("game_assets", game.gameAssets().toString());
        v.put("assets_index_name", Json.str(Json.obj(game.json(), "assetIndex"), "id", "legacy"));
        v.put("natives_directory", game.natives().toString());
        v.put("library_directory", game.classpath().isEmpty() ? "" : game.assets().resolveSibling("libraries").toString());
        v.put("classpath_separator", File.pathSeparator);
        v.put("launcher_name", "visudo-launcher");
        v.put("launcher_version", BuildInfo.VERSION);
        v.put("classpath", game.classpath().stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator)));
        return v;
    }

    private static List<String> expand(JsonArray list, Os os, Set<String> features, Map<String, String> vars) {
        List<String> out = new ArrayList<>();
        for (JsonElement e : list) {
            if (e.isJsonPrimitive()) {
                out.add(fill(e.getAsString(), vars));
            } else if (Rules.allow(e.getAsJsonObject(), os, features)) {
                JsonElement value = e.getAsJsonObject().get("value");
                if (value.isJsonPrimitive()) {
                    out.add(fill(value.getAsString(), vars));
                } else {
                    value.getAsJsonArray().forEach(x -> out.add(fill(x.getAsString(), vars)));
                }
            }
        }
        return out;
    }

    static String fill(String text, Map<String, String> vars) {
        Matcher m = VARIABLE.matcher(text);
        // Android 13 and older know only the StringBuffer form.
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(out, Matcher.quoteReplacement(vars.getOrDefault(m.group(1), m.group())));
        }
        return m.appendTail(out).toString();
    }
}
