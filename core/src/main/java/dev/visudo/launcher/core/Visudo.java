package dev.visudo.launcher.core;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The launcher's own profile: a name and a skin. It is not a licence for the game and never opens it; that is what
 * {@link Accounts} is for. Works without the skin server too, then only the player sees the skin.
 */
public final class Visudo {
    /**
     * What is remembered between starts.
     *
     * @param key opens this profile on the server, or null while it lives only on this device
     * @param slim true for the model with thin arms
     * @param waiting true when the skin still has to be sent to the server
     * @param minecraft the Minecraft name that was proven to belong to this player, or null; others see the skin on it
     */
    public record Profile(String name, String key, boolean slim, boolean waiting, String minecraft) {
        @Override
        public String toString() {
            // The key must never reach a log file.
            return "Profile[" + name + "]";
        }
    }

    /** A friend's world that is open right now. The texts come from other people and are only ever shown. */
    public record World(String id, String player, String name, String version, int players) {
    }

    private static final Pattern CODE = Pattern.compile("[A-Z0-9]{8}");
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};
    private static final int MAX_SKIN = 64 * 1024;

    private final Path file;
    private final Path skin;
    private volatile String server;
    private volatile Profile current;

    /** @param server address of the skin server, or empty when this build has none */
    Visudo(Path dir, String server) {
        this.file = dir.resolve("visudo.json");
        this.skin = dir.resolve("visudo-skin.png");
        this.server = server.replaceAll("/+$", "");
        Profile saved = Json.load(file, Profile.class, null);
        this.current = saved == null || saved.name() == null || !NAME.matcher(saved.name()).matches() ? null : saved;
    }

    public Profile current() {
        return current;
    }

    /** False when this build has no skin server: other players cannot see the skin then. */
    public boolean online() {
        return !server.isEmpty();
    }

    /** Where the skin mod asks for other players' skins, or null. */
    String skinRoot() {
        return online() ? server + "/csl/" : null;
    }

    /** A page that hands something over to the launcher ("set", "room"), or null. */
    String page(String kind) {
        return online() ? server + "/" + kind : null;
    }

    /** Goes over to another server; a profile that has no key yet gets one there when it is needed. */
    synchronized void use(String address) {
        server = address.replaceAll("/+$", "");
    }

    /** A key opens the profile only on the server that made it: after a move the profile gets a new one. */
    synchronized void moved() throws IOException, LauncherException {
        Profile p = current;
        if (p == null || p.key() == null || !online()) {
            return;
        }
        try {
            call("GET", "/v1/me", null, p.key());
        } catch (Refused e) {
            if (!e.unknown()) {
                throw e;
            }
            keep(new Profile(p.name(), null, p.slim(), skin() != null, null));
        }
    }

    /** The player's skin picture, or null when none was chosen. */
    public Path skin() {
        return current != null && Files.isRegularFile(skin) ? skin : null;
    }

    public synchronized Profile create(String name) throws IOException, LauncherException {
        String wanted = name.strip();
        if (!NAME.matcher(wanted).matches()) {
            throw new LauncherException("Nom 3-16 belgidan iborat bo'lsin: lotin harflari, raqamlar va pastki chiziq.");
        }
        String key = online() ? register(wanted) : null;
        Files.deleteIfExists(skin);
        return keep(new Profile(wanted, key, false, false, null));
    }

    private String register(String name) throws IOException, LauncherException {
        JsonObject body = new JsonObject();
        body.addProperty("name", name);
        return Json.str(call("POST", "/v1/accounts", body, null), "key", null);
    }

    /** Opens a profile made on another device. */
    public synchronized Profile open(String key) throws IOException, LauncherException {
        if (!online()) {
            throw new LauncherException("Visudo serveri hali ulanmagan, profilni boshqa qurilmadan olib bo'lmaydi.");
        }
        String clean = key.strip().toUpperCase(Locale.ROOT);
        JsonObject me = call("GET", "/v1/me", null, clean);
        Files.deleteIfExists(skin);
        String hash = Json.str(me, "skin", null);
        if (hash != null) {
            store(Http.getBytes(skinRoot() + "textures/" + Http.encode(hash)));
        }
        return keep(new Profile(Json.str(me, "name", ""), clean, Json.str(me, "model", "").equals("slim"), false,
                Json.str(me, "minecraft", null)));
    }

    /** Remembers a new skin at once; {@link #send} takes it to the server. */
    public synchronized Profile wear(byte[] picture, boolean slim) throws IOException, LauncherException {
        check(picture);
        store(picture);
        Profile p = current;
        return keep(new Profile(p.name(), p.key(), slim, true, p.minecraft()));
    }

    /** Changes only the shape of the arms. */
    public synchronized Profile shape(boolean slim) throws IOException {
        Profile p = current;
        return keep(new Profile(p.name(), p.key(), slim, skin() != null, p.minecraft()));
    }

    /**
     * Brings the server up to date: registers a profile made without it, sends the skin, and proves the Minecraft name.
     * Does nothing when there is no server or no news.
     *
     * @param account the signed-in Minecraft player, or null
     */
    public synchronized Profile send(Account account) throws IOException, LauncherException {
        Profile p = current;
        if (p == null || !online()) {
            return p;
        }
        if (p.key() == null) {
            p = keep(new Profile(p.name(), register(p.name()), p.slim(), skin() != null, null));
        }
        if (p.waiting() && skin() != null) {
            Http.Response r = Http.send("PUT", server + "/v1/skin?model=" + (p.slim() ? "slim" : "default"), "image/png",
                    Files.readAllBytes(skin), p.key());
            answer(r);
            p = keep(new Profile(p.name(), p.key(), p.slim(), false, p.minecraft()));
        }
        if (account != null && !account.name().equals(p.minecraft())) {
            p = keep(new Profile(p.name(), p.key(), p.slim(), p.waiting(), prove(account, p.key())));
        }
        return p;
    }

    /**
     * Shows the server that this Minecraft name is ours, the way every game server checks it: Mojang is told that the
     * player "joins" a word chosen by our server, which then asks Mojang whether that happened. The token goes to Mojang only.
     */
    private String prove(Account account, String key) throws IOException, LauncherException {
        String word = Json.str(call("POST", "/v1/minecraft", new JsonObject(), key), "serverId", "");
        JsonObject join = new JsonObject();
        join.addProperty("accessToken", account.minecraftToken());
        join.addProperty("selectedProfile", account.uuid());
        join.addProperty("serverId", word);
        Http.Response r = Http.send("POST", "https://sessionserver.mojang.com/session/minecraft/join", "application/json",
                join.toString(), null);
        if (!r.ok()) {
            throw new IOException("Mojang: HTTP " + r.status());
        }
        JsonObject name = new JsonObject();
        name.addProperty("name", account.name());
        return Json.str(call("POST", "/v1/minecraft/confirm", name, key), "minecraft", null);
    }

    /** Worlds that other players have opened to everybody. */
    public List<World> worlds() throws IOException, LauncherException {
        List<World> out = new ArrayList<>();
        Json.arr(call("GET", "/v1/worlds", null, key()), "worlds").forEach(e -> out.add(world(e.getAsJsonObject())));
        return out;
    }

    /** The world with this code. */
    public World world(String code) throws IOException, LauncherException {
        String clean = code.strip().toUpperCase(Locale.ROOT);
        if (!CODE.matcher(clean).matches()) {
            throw new LauncherException("Kod 8 ta harf va raqamdan iborat.");
        }
        return world(call("GET", "/v1/worlds/" + clean, null, key()));
    }

    private static World world(JsonObject o) {
        return new World(Json.str(o, "id", ""), Json.str(o, "player", ""), Json.str(o, "name", ""), Json.str(o, "version", ""),
                (int) Json.num(o, "players", 0));
    }

    /** Opens the profile on the server first when it was made without one. */
    private String key() throws IOException, LauncherException {
        if (!online()) {
            throw new LauncherException("Visudo serveri hali ochilmagan.");
        }
        if (current == null) {
            throw new LauncherException("Avval Visudo profilini oching.");
        }
        return send(null).key();
    }

    /**
     * What the tunnel needs to open the player's own world, or to join one of somebody else.
     *
     * @param world the world to join, or null
     */
    Tunnel.Plan plan(String name, String version, Share share, String world) throws IOException, LauncherException {
        return new Tunnel.Plan(server, key(), name, version, share == Share.ALL, world, world == null ? 0 : Tunnel.freePort(), null, null);
    }

    /** The world of a room: found through the room only, whoever may see the player's other worlds. */
    Tunnel.Plan plan(Rooms.Room room, String lease) throws IOException, LauncherException {
        return new Tunnel.Plan(server, key(), room.name(), room.version(), false, null, 0, room.code(), lease);
    }

    JsonObject call(String method, String path, JsonObject body) throws IOException, LauncherException {
        return call(method, path, body, key());
    }

    byte[] bytes(String path) throws IOException, LauncherException {
        return Http.getBytes(server + path, key());
    }

    /** Sends a piece of a file; a line that breaks is tried again. */
    void put(String path, byte[] data) throws IOException, LauncherException {
        IOException last = null;
        for (int attempt = 0; attempt < 4; attempt++) {
            try {
                answer(Http.send("PUT", server + path, "application/octet-stream", data, key()));
                return;
            } catch (IOException e) {
                last = e;
            }
        }
        throw last;
    }

    /** Forgets the profile on this device; on the server it stays. */
    public synchronized void signOut() throws IOException {
        current = null;
        Files.deleteIfExists(file);
        Files.deleteIfExists(skin);
    }

    /** Removes the profile from the server as well. */
    public synchronized void delete() throws IOException, LauncherException {
        Profile p = current;
        if (p.key() != null) {
            call("DELETE", "/v1/me", null, p.key());
        }
        signOut();
    }

    /** The server says for itself what is wrong, in the player's language. */
    private JsonObject call(String method, String path, JsonObject body, String key) throws IOException, LauncherException {
        return answer(Http.send(method, server + path, "application/json", body == null ? null : body.toString(), key));
    }

    private static JsonObject answer(Http.Response r) throws IOException, LauncherException {
        JsonObject o;
        try {
            o = Json.object(r.body());
        } catch (IOException e) {
            throw new IOException("Visudo server: HTTP " + r.status(), e);
        }
        if (r.status() >= 400 && r.status() < 500) {
            throw new Refused(r.status(), Json.str(o, "error", "Visudo serveri rad etdi (" + r.status() + ")."));
        }
        if (!r.ok()) {
            throw new IOException("Visudo server: HTTP " + r.status());
        }
        return o;
    }

    /** Skins are small PNG pictures of exactly two sizes; anything else could break the game or hide something else. */
    static void check(byte[] picture) throws LauncherException {
        boolean png = picture.length > 33 && picture.length <= MAX_SKIN && Arrays.equals(Arrays.copyOf(picture, 8), PNG);
        int width = png ? number(picture, 16) : 0;
        int height = png ? number(picture, 20) : 0;
        if (width != 64 || height != 64 && height != 32) {
            throw new LauncherException("Skin 64x64 yoki 64x32 o'lchamli PNG rasm bo'lishi kerak.");
        }
    }

    private static int number(byte[] b, int at) {
        return (b[at] & 255) << 24 | (b[at + 1] & 255) << 16 | (b[at + 2] & 255) << 8 | b[at + 3] & 255;
    }

    private void store(byte[] picture) throws IOException {
        Files.createDirectories(skin.getParent());
        Path part = skin.resolveSibling("visudo-skin.png.part");
        Files.write(part, picture);
        Files.move(part, skin, StandardCopyOption.REPLACE_EXISTING);
    }

    private Profile keep(Profile p) throws IOException {
        FileTools.writePrivate(file, Json.GSON.toJson(p));
        current = p;
        return p;
    }

    /** Only https, except for a server on this computer while testing. */
    static String address(String configured) {
        if (configured.isEmpty()) {
            return "";
        }
        URI uri = URI.create(configured);
        boolean here = "http".equals(uri.getScheme()) && ("127.0.0.1".equals(uri.getHost()) || "localhost".equals(uri.getHost()));
        if (!"https".equals(uri.getScheme()) && !here) {
            throw new IllegalArgumentException("visudo.server must be an https address");
        }
        return configured;
    }
}
