package dev.visudo.launcher.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rooms: worlds that belong to a group and can be entered at any time. Nobody has to keep one open. The first player who
 * comes gets the world and runs it, the others join that player, and afterwards the world waits on our server for the next.
 */
public final class Rooms {
    /** @param world how the land is to be made, for a room that this player has opened; otherwise null */
    public record Room(String code, String name, String version, NewWorld world) {
        /** Its folder among the worlds; it is not shown there. */
        String folder() {
            return FOLDER + code.toLowerCase(java.util.Locale.ROOT);
        }
    }

    /**
     * @param state "empty", "opening", "open" or "saving"
     * @param host the player who has the world now
     * @param players 0 when nobody plays
     */
    public record Now(String state, String host, int players, boolean mine) {
        public boolean open() {
            return state.equals("open");
        }
    }

    /** What the server answers to somebody who comes in. */
    record Entry(String role, String state, String host, String world, String lease, List<RoomFiles.Item> files, Room room) {
    }

    /** A world that is here and still has to go back. */
    record Out(String code, String name, String version, String lease) {
        @Override
        public String toString() {
            return "Out[" + code + "]";
        }
    }

    private static final class Saved {
        List<Room> rooms = new ArrayList<>();
        List<Out> out = new ArrayList<>();
    }

    static final String FOLDER = "visudo-room-";
    private static final Pattern CODE = Pattern.compile("[A-Z0-9]{8}");
    private static final Pattern LINK = Pattern.compile("(?:visudo://room/|/room#)([A-Za-z0-9]{8})(?![A-Za-z0-9])");

    private final Path file;
    private final Visudo visudo;
    private final Saved saved;

    Rooms(Path file, Visudo visudo) {
        this.file = file;
        this.visudo = visudo;
        this.saved = Json.load(file, Saved.class, new Saved());
        saved.rooms = new ArrayList<>(saved.rooms == null ? List.of() : saved.rooms);
        saved.out = new ArrayList<>(saved.out == null ? List.of() : saved.out);
    }

    public synchronized List<Room> all() {
        return List.copyOf(saved.rooms);
    }

    /** Opens a new room for a group. The world itself is made when somebody goes in for the first time. */
    public Room create(NewWorld world, String version) throws IOException, LauncherException {
        JsonObject wish = new JsonObject();
        wish.addProperty("name", world.name().strip());
        wish.addProperty("version", version);
        JsonObject o = visudo.call("POST", "/v1/rooms", wish);
        return remember(new Room(Json.str(o, "code", ""), Json.str(o, "name", ""), version, world));
    }

    /** Takes a room that a friend has opened into the list. Understands the code and a whole message with the link. */
    public Room add(String text) throws IOException, LauncherException {
        Matcher m = LINK.matcher(text);
        String code = (m.find() ? m.group(1) : text.strip()).toUpperCase(java.util.Locale.ROOT);
        if (!CODE.matcher(code).matches()) {
            throw new LauncherException("Xona kodi 8 ta harf va raqamdan iborat.");
        }
        for (Room r : all()) {
            if (r.code().equals(code)) {
                return r;
            }
        }
        JsonObject o = visudo.call("GET", "/v1/rooms/" + code, null);
        return remember(new Room(code, Json.str(o, "name", ""), Json.str(o, "version", ""), null));
    }

    public static boolean isIn(String text) {
        return text != null && LINK.matcher(text).find();
    }

    /** A message that brings a friend into the room. */
    public String invitation(Room room) {
        String page = visudo.page("room");
        return "\"" + room.name() + "\" xonasiga kiring (Minecraft " + room.version() + "). Kod: " + room.code() + "\n"
                + (page == null ? "visudo://room/" : page + "#") + room.code();
    }

    public Now now(Room room) throws IOException, LauncherException {
        JsonObject o = visudo.call("GET", "/v1/rooms/" + room.code(), null);
        return new Now(Json.str(o, "state", "empty"), Json.str(o, "host", ""), (int) Json.num(o, "players", 0),
                o.has("mine") && o.get("mine").getAsBoolean());
    }

    /** Takes a room off this device's list; for the others it stays. */
    public synchronized void forget(Room room) throws IOException {
        saved.rooms.removeIf(r -> r.code().equals(room.code()));
        keep();
    }

    /** Ends a room for everybody. Only the player who made it can. */
    public void delete(Room room) throws IOException, LauncherException {
        visudo.call("DELETE", "/v1/rooms/" + room.code(), null);
        forget(room);
    }

    private synchronized Room remember(Room room) throws IOException {
        saved.rooms.removeIf(r -> r.code().equals(room.code()));
        saved.rooms.add(0, room);
        keep();
        return room;
    }

    private void keep() throws IOException {
        // A lease opens the room for whoever has it.
        FileTools.writePrivate(file, Json.GSON.toJson(saved));
    }

    // --- going in ---

    Entry enter(Room room) throws IOException, LauncherException {
        JsonObject o = visudo.call("POST", "/v1/rooms/" + room.code() + "/enter", new JsonObject());
        List<RoomFiles.Item> files = new ArrayList<>();
        for (JsonElement e : Json.arr(o, "files")) {
            JsonObject f = e.getAsJsonObject();
            List<String> pieces = new ArrayList<>();
            Json.arr(f, "pieces").forEach(p -> pieces.add(p.getAsString()));
            files.add(new RoomFiles.Item(Json.str(f, "path", ""), Json.num(f, "size", -1), pieces));
        }
        // The version may only come from the server: everybody has to have the same.
        Room now = new Room(room.code(), Json.str(o, "name", room.name()), Json.str(o, "version", room.version()), room.world());
        return new Entry(Json.str(o, "role", ""), Json.str(o, "state", ""), Json.str(o, "host", ""), Json.str(o, "world", ""),
                Json.str(o, "lease", ""), files, now);
    }

    void leave(Room room, String lease) throws IOException, LauncherException {
        visudo.call("POST", "/v1/rooms/" + room.code() + "/leave?lease=" + Http.encode(lease), new JsonObject());
        done(room.code());
    }

    void download(Entry entry, Path world, Progress progress) throws IOException, LauncherException {
        String at = "/v1/rooms/" + entry.room().code() + "/pieces/";
        RoomFiles.bring(world, entry.files(), hash -> visudo.bytes(at + hash), progress);
    }

    /** From now on this device has the newest world, and it has to go back whatever happens. */
    synchronized void took(Room room, String lease) throws IOException {
        saved.out.removeIf(o -> o.code().equals(room.code()));
        saved.out.add(new Out(room.code(), room.name(), room.version(), lease));
        keep();
    }

    // --- coming back ---

    synchronized List<Out> out() {
        return List.copyOf(saved.out);
    }

    synchronized void done(String code) throws IOException {
        saved.out.removeIf(o -> o.code().equals(code));
        keep();
    }

    /** Sends the world back. Fails with a LauncherException when somebody else has gone on with the room meanwhile. */
    void upload(Out out, Path world, Progress progress) throws IOException, LauncherException {
        progress.stage(out.name() + " saqlanmoqda");
        String at = "/v1/rooms/" + out.code();
        String lease = "?lease=" + Http.encode(out.lease());
        List<RoomFiles.Item> files = RoomFiles.scan(world, progress);
        Map<String, Piece> pieces = new LinkedHashMap<>();
        for (RoomFiles.Item item : files) {
            for (int i = 0; i < item.pieces().size(); i++) {
                pieces.putIfAbsent(item.pieces().get(i), new Piece(item, i));
            }
        }
        JsonObject question = new JsonObject();
        question.add("pieces", Json.GSON.toJsonTree(List.copyOf(pieces.keySet())));
        List<String> missing = new ArrayList<>();
        Json.arr(visudo.call("POST", at + "/have" + lease, question), "missing").forEach(e -> missing.add(e.getAsString()));
        progress.stage(out.name() + " saqlanmoqda", missing.stream().mapToLong(h -> pieces.get(h).size()).sum());
        for (String hash : missing) {
            progress.check();
            Piece p = pieces.get(hash);
            visudo.put(at + "/pieces/" + hash + lease, RoomFiles.packed(world, p.item(), p.number()));
            progress.add(p.size());
        }
        JsonObject list = new JsonObject();
        list.add("files", Json.GSON.toJsonTree(files));
        visudo.call("POST", at + "/save" + lease, list);
        done(out.code());
    }

    private record Piece(RoomFiles.Item item, int number) {
        long size() {
            return Math.min(RoomFiles.PIECE, item.size() - (long) number * RoomFiles.PIECE);
        }
    }
}
