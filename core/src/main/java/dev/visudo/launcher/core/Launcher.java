package dev.visudo.launcher.core;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * Everything the screens need. Methods that take a {@link Progress} or talk to the internet block, so they
 * are called from a worker thread.
 */
public final class Launcher {
    /** A server's answer together with the version we would join it with (null when it cannot be told). */
    public record Probe(ServerPing.Status status, String version) {
    }

    /** Without it the first start stops at a welcome screen instead of going on into the world. */
    private static final String FIRST_OPTIONS = "onboardAccessibility:false\n";

    private static final long SETTLE_MS = 30_000;

    private final Path root;
    private final Path official;
    private final Os os;
    private final Engine engine;
    private final Settings settings;
    private final Accounts accounts;
    private final Visudo visudo;
    private final Servers servers;
    private final Rooms rooms;
    private final Owner owner;
    private final Instances instances;
    private final List<GameSession> sessions = new ArrayList<>();
    private Versions versions;
    private Protocols protocols;
    private volatile String notice;
    private volatile String code;
    private volatile Rooms.Room visited;

    public Launcher() {
        this(Os.CURRENT.defaultRoot(), Os.CURRENT.officialMinecraft(), Os.CURRENT, null);
    }

    /** @param engine what runs the game on a phone, or null on a computer */
    public Launcher(Path root, Path official, Os os, Engine engine) {
        this.root = root.toAbsolutePath();
        this.official = official;
        this.os = os;
        this.engine = engine;
        this.settings = Settings.load(this.root.resolve("settings.json"));
        this.accounts = new Accounts(this.root, engine != null);
        this.visudo = new Visudo(this.root, "");
        useConnections();
        this.owner = new Owner(this.root, BuildInfo.OWNER);
        this.rooms = new Rooms(this.root.resolve("rooms.json"), visudo);
        this.servers = new Servers(this.root.resolve("servers.json"));
        this.instances = new Instances(this.root.resolve("instances"));
    }

    /** What the player has typed in wins over what was built in. A damaged value is as good as none. */
    private void useConnections() {
        accounts.use(settings.clientId.isEmpty() ? BuildInfo.MICROSOFT_CLIENT_ID : settings.clientId);
        String server = BuildInfo.VISUDO_SERVER;
        try {
            server = settings.server.isEmpty() ? server : Visudo.address(settings.server);
        } catch (IllegalArgumentException e) {
            notice = "Visudo serveri manzili noto'g'ri yozilgan.";
        }
        visudo.use(server);
    }

    /** Remembers the Microsoft application this launcher signs in with. Empty = the one that was built in. */
    public void setClientId(String id) throws IOException, LauncherException {
        String clean = id.strip().toLowerCase(Locale.ROOT);
        if (!clean.isEmpty() && !clean.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")) {
            throw new LauncherException("Ilova raqami shunday ko'rinadi: 1a2b3c4d-1111-2222-3333-444455556666.");
        }
        settings.clientId = clean;
        saveSettings();
        useConnections();
    }

    /** Remembers the address of the Visudo server after making sure that there is one. Empty = the one that was built in. */
    public void setServer(String address) throws IOException, LauncherException {
        String clean = address.strip().replaceAll("/+$", "");
        if (!clean.isEmpty()) {
            clean = clean.contains("://") ? clean : "https://" + clean;
            try {
                Visudo.address(clean);
            } catch (IllegalArgumentException e) {
                throw new LauncherException("Manzil shunday ko'rinadi: https://visudo.nomingiz.workers.dev");
            }
            Http.Response r = Http.send("GET", clean + "/v1/worlds", null, (String) null, null);
            if (r.status() != 401 || !r.body().contains("Visudo")) {
                throw new LauncherException("Bu manzilda Visudo serveri javob bermadi.");
            }
        }
        settings.server = clean;
        saveSettings();
        useConnections();
        visudo.moved();
    }

    /** Mod loaders that work here. */
    public List<Loader> loaders() {
        return Arrays.stream(Loader.values()).filter(l -> engine == null || !l.hasInstaller()).toList();
    }

    public Path root() {
        return root;
    }

    public Settings settings() {
        return settings;
    }

    public void saveSettings() throws IOException {
        settings.save(root.resolve("settings.json"));
    }

    /** The launcher's own profile with the player's skin. */
    public Visudo visudo() {
        return visudo;
    }

    /** Something the player should know about the last start, once; or null. */
    public String takeNotice() {
        String n = notice;
        notice = null;
        return n;
    }

    public Accounts accounts() {
        return accounts;
    }

    public Rooms rooms() {
        return rooms;
    }

    public Servers servers() {
        return servers;
    }

    public synchronized Versions versions() throws IOException {
        if (versions == null) {
            versions = Versions.load(root.resolve("cache/versions.json"));
        }
        return versions;
    }

    private synchronized Protocols protocols() throws IOException {
        if (protocols == null) {
            protocols = Protocols.load(root.resolve("cache/protocols.json"));
        }
        return protocols;
    }

    /** Versions to offer, newest first. */
    public List<String> choices() throws IOException {
        return (settings.snapshots ? versions().all() : versions().releases()).stream().map(Versions.Version::id).toList();
    }

    public String playVersion() throws IOException {
        if (!settings.playVersion.isEmpty()) {
            return settings.playVersion;
        }
        return engine == null ? versions().latestRelease() : engine.newest();
    }

    // --- worlds ---

    public List<Worlds.World> worlds() throws IOException {
        return Worlds.list(instances.all(), official, protocols());
    }

    /** Versions a world can be opened with: its own one first, then the newer ones. Older ones would damage it. */
    public List<String> choicesFor(Worlds.World world) throws IOException {
        Versions v = versions();
        if (world.version() == null) {
            return choices();
        }
        List<String> out = new ArrayList<>();
        out.add(world.version());
        List<String> newer = choices().stream().filter(id -> v.compare(id, world.version()) > 0).toList();
        for (int i = newer.size() - 1; i >= 0; i--) {
            out.add(newer.get(i));
        }
        return out;
    }

    /**
     * Opens a world with the version that made it, or with a newer one the player picked. In the second case,
     * and for worlds of the official launcher, a copy is opened and the original stays as it was.
     */
    public GameSession openWorld(Worlds.World world, String version, Progress progress) throws IOException, LauncherException {
        if (BuildInfo.DEMO && accounts.current() == null && demoWorld(world)) {
            return play(world.instance(), progress);
        }
        Account account = accounts.ready();
        if (world.version() != null && versions().compare(version, world.version()) < 0) {
            throw new LauncherException("Dunyo " + world.version() + " da saqlangan, eskiroq " + version + " uni buzib qo'yadi.");
        }
        Instances.Instance instance = instances.get(version);
        String folder = world.dir().getFileName().toString();
        if (world.external() || !version.equals(world.instance())) {
            // Prepared first: a failed download should not leave a useless copy behind.
            prepare(instance, progress);
            folder = Worlds.copyInto(world, instance, progress);
        }
        return start(instance, account, LaunchPlan.Target.world(folder, world.name()), progress);
    }

    /** The one world the official demo plays; test builds open it without an account. */
    private static boolean demoWorld(Worlds.World world) {
        return !world.external() && world.dir().getFileName().toString().equals(NewWorld.DEMO_FOLDER);
    }

    /** Whether the launcher can make a world for this version. Older ones cannot be told to open one: they start in their own menu. */
    public boolean makesWorlds(String version) throws IOException {
        return NewWorld.supported(versions(), version);
    }

    /** Makes a world and goes straight into it. */
    public GameSession createWorld(NewWorld world, String version, Progress progress) throws IOException, LauncherException {
        Account account = accounts.ready();
        Instances.Instance instance = instances.get(version);
        Installer.Installed ready = prepare(instance, progress);
        progress.stage("Olam tayyorlanmoqda");
        String folder = NewWorld.folder(instance.saves(), world.name());
        world.write(instance.saves().resolve(folder), version, ready.jar(), NewWorld.split(versions(), version));
        return start(instance, account, LaunchPlan.Target.world(folder, world.name()), progress);
    }

    /** What the player did last: a world or a server. Null when there was nothing yet. */
    public record Recent(Worlds.World world, Servers.Server server) {
    }

    public Recent recent() throws IOException {
        List<Worlds.World> worlds = worlds().stream().filter(w -> !w.external() && w.version() != null).toList();
        if (BuildInfo.DEMO && accounts.current() == null) {
            worlds = worlds.stream().filter(Launcher::demoWorld).toList();
        }
        Servers.Server server = servers.all().stream().filter(s -> s.address().equals(settings.lastServer)).findFirst().orElse(null);
        Worlds.World world = worlds.isEmpty() ? null : worlds.get(0);
        if (server != null && accounts.current() != null && (world == null || settings.lastServerTime > world.lastPlayed())) {
            return new Recent(null, server);
        }
        return world == null ? null : new Recent(world, null);
    }

    /** False when the version has no "open this world" option (before 1.20) and stops at its own menu. */
    public boolean opensDirectly(String version) throws IOException, LauncherException {
        return LaunchPlan.quickPlay(versions().json(version, root.resolve("versions")));
    }

    // --- servers ---

    /** Asks the server which version it runs. */
    public Probe probe(String address) throws IOException {
        ServerAddress a = ServerAddress.parse(address);
        ServerPing.Status status = ServerPing.ping(a, -1);
        String version = protocols().forServer(status.protocol(), status.version(), versions());
        if (version == null) {
            // Some servers only repeat the number they were asked with: then the newest version is welcome too.
            String latest = versions().latestRelease();
            int protocol = protocols().protocolOf(latest);
            if (protocol > 0 && ServerPing.ping(a, protocol).protocol() == protocol) {
                version = latest;
            }
        }
        return new Probe(status, version);
    }

    /** Joins with the server's own version, downloading it first when needed. */
    public GameSession joinServer(Servers.Server server, Progress progress) throws IOException, LauncherException {
        Account account = accounts.ready();
        String version = server.version();
        if (version == null) {
            progress.stage("Server versiyasi so'ralmoqda");
            try {
                version = probe(server.address()).version();
            } catch (IOException e) {
                throw new LauncherException("Server javob bermadi: " + server.address(), e);
            }
            if (version == null) {
                throw new LauncherException("Server versiyasi aniqlanmadi. Uni ro'yxatda qo'lda tanlang.");
            }
        }
        GameSession session = start(instances.get(version), account, LaunchPlan.Target.server(server.address(), server.name()), progress);
        settings.lastServer = server.address();
        settings.lastServerTime = System.currentTimeMillis();
        saveSettings();
        return session;
    }

    /** Starts listening for worlds that friends in the same network have opened. Close it when nobody looks any more. */
    public LanGames lanGames() throws IOException {
        return new LanGames();
    }

    /** Joins the world of a player far away, through our server, with the version it runs in. */
    public GameSession joinWorld(Visudo.World world, Progress progress) throws IOException, LauncherException {
        Account account = accounts.ready();
        if (versions().find(world.version()) == null) {
            throw new LauncherException("Bu olamning versiyasi noma'lum: " + world.version());
        }
        Tunnel.Plan plan = visudo.plan(null, world.version(), Share.OFF, world.id());
        return start(instances.get(world.version()), account, LaunchPlan.Target.server("127.0.0.1:" + plan.port(), world.name()), plan, progress);
    }

    // --- rooms ---

    /**
     * Goes into a room: joins whoever has it open, or opens it for the others. Waits while somebody is just coming or
     * going.
     */
    public GameSession enterRoom(Rooms.Room room, Progress progress) throws IOException, LauncherException {
        return enterRoom(room, accounts.ready(), progress);
    }

    GameSession enterRoom(Rooms.Room room, Account account, Progress progress) throws IOException, LauncherException {
        if (!NewWorld.supported(versions(), room.version())) {
            throw new LauncherException("Xona " + room.version() + " uchun ochilgan, xonalar " + NewWorld.FIRST + " dan ishlaydi.");
        }
        // What is still here from the last time goes back first, else it would be lost.
        saveRooms(progress);
        while (true) {
            progress.check();
            Rooms.Entry entry = rooms.enter(room);
            switch (entry.role()) {
                case "guest" -> {
                    visited = entry.room();
                    return joinWorld(new Visudo.World(entry.world(), entry.host(), entry.room().name(), entry.room().version(), 0), progress);
                }
                case "host" -> {
                    return hostRoom(entry, account, progress);
                }
                default -> progress.stage(entry.host() + (entry.state().equals("saving") ? " olamni saqlayapti, biroz kuting"
                        : " xonani ochyapti, biroz kuting"));
            }
            try {
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted", e);
            }
        }
    }

    private GameSession hostRoom(Rooms.Entry entry, Account account, Progress progress) throws IOException, LauncherException {
        Rooms.Room room = entry.room();
        boolean started = false;
        try {
            Instances.Instance instance = instances.get(room.version());
            if (instance.loader() == Loader.NONE) {
                // Our own mod opens the world to the others, so nobody has to press anything.
                instance = instances.withLoader(instance, Loader.FABRIC, Loaders.newest(Loader.FABRIC, room.version()));
            } else if (instance.loader() != Loader.FABRIC && instance.loader() != Loader.QUILT) {
                notice = instance.loader().title() + " bilan xona o'zi ochilmaydi: o'yinda Esc, \"Open to LAN\" ni bosing.";
            }
            Path world = instance.saves().resolve(room.folder());
            if (RoomFiles.inUse(world)) {
                throw new LauncherException("Bu xona shu qurilmada ochiq turibdi.");
            }
            if (entry.files().isEmpty()) {
                FileTools.deleteTree(world);
                NewWorld wish = room.world() != null ? room.world()
                        : new NewWorld(room.name(), NewWorld.Mode.SURVIVAL, NewWorld.Difficulty.NORMAL, NewWorld.Kind.NORMAL, "", false, false);
                wish.write(world, room.version(), prepare(instance, progress).jar(), NewWorld.split(versions(), room.version()));
            } else {
                rooms.download(entry, world, progress);
                // Without this the next player would wake up as the last one, with that player's things.
                Nbt.strip(world.resolve("level.dat"), Set.of("Player", "singleplayer_uuid"));
            }
            rooms.took(room, entry.lease());
            GameSession session = start(instance, account, LaunchPlan.Target.world(room.folder(), room.name()),
                    visudo.plan(room, entry.lease()), progress);
            started = true;
            return session;
        } finally {
            if (!started) {
                try {
                    rooms.leave(room, entry.lease());
                } catch (IOException | LauncherException e) {
                    // The server gives the room free by itself after a while.
                    rooms.done(room.code());
                }
            }
        }
    }

    /** True when the world of a room is here and nobody plays in it any more. */
    public boolean roomsWait() throws IOException {
        for (Rooms.Out out : rooms.out()) {
            if (!RoomFiles.inUse(roomFolder(out)) && !running(out.version())) {
                return true;
            }
        }
        return false;
    }

    private Path roomFolder(Rooms.Out out) throws IOException {
        return instances.get(out.version()).saves().resolve(new Rooms.Room(out.code(), out.name(), out.version(), null).folder());
    }

    /** Sends the worlds of rooms back, so that the next player can go on with them. */
    public void saveRooms(Progress progress) throws IOException, LauncherException {
        synchronized (rooms) {
            sendRooms(progress);
        }
    }

    private void sendRooms(Progress progress) throws IOException, LauncherException {
        for (Rooms.Out out : rooms.out()) {
            Path world = roomFolder(out);
            if (running(out.version()) || RoomFiles.inUse(world)) {
                continue;
            }
            if (!Files.isRegularFile(world.resolve("level.dat"))) {
                rooms.done(out.code());
                continue;
            }
            try {
                rooms.upload(out, world, progress);
            } catch (Refused e) {
                if (!e.forGood()) {
                    throw e;
                }
                // Somebody else has gone on from the old state. What was played here is not thrown away.
                Path saves = world.getParent();
                String folder = NewWorld.folder(saves, out.name() + " (nusxam)");
                Files.move(world, saves.resolve(folder));
                rooms.done(out.code());
                notice = out.name() + ": " + e.getMessage() + " Siz o'ynagan nusxa Olamlar ro'yxatida qoldi.";
            }
        }
    }

    /** The room whose world the player has just visited, once; or null. */
    public Rooms.Room takeVisited() {
        Rooms.Room r = visited;
        visited = null;
        return r;
    }

    /** The code of the player's world, once, right after it was opened to friends; or null. */
    public String takeCode() {
        String c = code;
        code = null;
        return c;
    }

    /** Opens the door to a friend's world, or waits for the player to open their own to LAN. Ends with the game. */
    private void connect(GameSession session, Tunnel.Plan plan) throws IOException {
        Tunnel tunnel = new Tunnel(plan, c -> code = plan.room() == null ? c : null);
        Thread t = new Thread(() -> {
            try (tunnel) {
                while (session.running()) {
                    if (session.arrival() != null && session.arrival().port() > 0) {
                        tunnel.open(session.arrival().port());
                    }
                    Thread.sleep(500);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "friends");
        t.setDaemon(true);
        t.start();
    }

    /** Null when the player's world stays in the house. A tunnel that does not work is no reason not to play. */
    private Tunnel.Plan ownWorld(LaunchPlan.Target target, Account account, String version) {
        if (target.world() == null || account == null || settings.share == Share.OFF || !visudo.online() || visudo.current() == null) {
            return null;
        }
        try {
            return visudo.plan(target.title(), version, settings.share, null);
        } catch (IOException | LauncherException e) {
            notice = "Olamingizni uzoqdagi do'stlar ko'rmaydi: " + e.getMessage();
            return null;
        }
    }

    // --- plain start ---

    /**
     * Starts a version at its own menu: the only way for versions that cannot be told to open a world. Test builds play
     * the game's official demo when nobody is signed in, and that one goes straight into its world where it can.
     */
    public GameSession play(String version, Progress progress) throws IOException, LauncherException {
        Instances.Instance instance = instances.get(version);
        if (accounts.current() != null || !BuildInfo.DEMO) {
            return start(instance, accounts.ready(), LaunchPlan.Target.MENU, progress);
        }
        if (!NewWorld.supported(versions(), version)) {
            return start(instance, null, LaunchPlan.Target.MENU, progress);
        }
        Path dir = instance.saves().resolve(NewWorld.DEMO_FOLDER);
        if (!Files.isRegularFile(dir.resolve("level.dat"))) {
            NewWorld.DEMO.write(dir, version, prepare(instance, progress).jar(), NewWorld.split(versions(), version));
        }
        return start(instance, null, LaunchPlan.Target.world(NewWorld.DEMO_FOLDER, "Demo World"), progress);
    }

    private Installer.Installed prepare(Instances.Instance instance, Progress progress) throws IOException, LauncherException {
        Path ownJava = settings.javaPath.isBlank() ? null : Path.of(settings.javaPath);
        if (ownJava != null && !Files.isRegularFile(ownJava)) {
            throw new LauncherException("Sozlamalardagi Java topilmadi: " + ownJava);
        }
        return new Installer(root, os, versions(), engine).install(instance, ownJava, progress);
    }

    private GameSession start(Instances.Instance instance, Account account, LaunchPlan.Target target, Progress progress)
            throws IOException, LauncherException {
        return start(instance, account, target, null, progress);
    }

    /** @param friend the way to a friend's world, or null */
    private GameSession start(Instances.Instance instance, Account account, LaunchPlan.Target target, Tunnel.Plan friend, Progress progress)
            throws IOException, LauncherException {
        settle();
        if (engine != null && sessionRunning()) {
            throw new LauncherException("Avval ochiq turgan o'yindan chiqing.");
        }
        // Without an account only the official demo opens; a Visudo name is only a name there.
        String guest = visudo.current() == null ? "Player" : visudo.current().name();
        Path options = instance.dir().resolve("options.txt");
        if (!Files.exists(options)) {
            Files.createDirectories(instance.dir());
            Files.writeString(options, engine != null ? engine.firstOptions() : FIRST_OPTIONS);
        }
        settings.graphics.apply(instance.dir());
        instance = quickened(instance, account, progress);
        instance = widened(instance, account, progress);
        boolean known = versions().compare(instance.game(), Inside.SINCE) >= 0;
        boolean ownWorld = target.world() != null && friend == null;
        if (ownWorld && settings.owner && owner.fits(instance.game()) && (instance.loader() == Loader.NONE
                || instance.loader() == Loader.FABRIC && !owner.content(instance.loaderVersion()))) {
            instance = instances.withLoader(instance, Loader.FABRIC, Loaders.newest(Loader.FABRIC, instance.game()));
        }
        Properties wishes = new Properties();
        instance = dressed(instance, account, account == null ? guest : account.name(), wishes, progress);
        // Never together with friends: a world with the owner's mod stays closed for everybody else.
        List<Path> beside = new ArrayList<>(ownWorld ? ownerFiles(instance, progress) : List.of());
        boolean alone = !beside.isEmpty();
        try {
            if (known) {
                wish(wishes, "flight", settings.flight && target != LaunchPlan.Target.MENU);
                wish(wishes, "back", target != LaunchPlan.Target.MENU);
                wish(wishes, "lan", target.world() != null && !alone && (settings.lan || friend != null));
                wish(wishes, "pace", engine != null && settings.resolution == 0);
            }
            Path inside = Inside.put(root, instance, wishes);
            if (inside != null) {
                beside.add(inside);
            }
        } catch (IOException e) {
            notice = "O'yin ichidagi yordamchi qo'yilmadi: " + e.getMessage();
        }
        Installer.Installed ready = prepare(instance, progress);
        Inside.load(ready.json(), beside);
        if (account == null && instance.loader() != Loader.NONE && ready.json().has("minecraftArguments")) {
            // Old mod loaders drop the "demo" argument and would open the full game without an account.
            throw new LauncherException("Bu versiyani modlar bilan ochish uchun akkauntga kirish kerak.");
        }
        progress.check();
        progress.stage("Minecraft " + instance.game() + " ochilmoqda");
        progress.starting();
        Tunnel.Plan tunnel = friend != null || alone ? friend : ownWorld(target, account, instance.game());
        GameSession session;
        boolean direct = target != LaunchPlan.Target.MENU && (target.server() != null || LaunchPlan.quickPlay(ready.json()));
        boolean endsWithWorld = target.world() != null && direct;
        if (engine == null) {
            List<String> command = LaunchPlan.command(ready, account, guest, target, instance.dir(), settings.effectiveMemory(), os);
            session = ProcessSession.start(instance.game(), command, instance.dir(), direct,
                    endsWithWorld ? instance.saves().resolve(target.world()) : null);
            if (tunnel != null) {
                connect(session, tunnel);
            }
        } else {
            List<String> arguments = LaunchPlan.arguments(ready, account, guest, target, instance.dir(), os);
            session = engine.start(new Engine.Start(instance.game(), ready.json().toString(), ready.jar(), ready.logConfig(),
                    instance.dir(), Installer.javaVersion(ready.json()), settings.memoryMb,
                    renderer(instance.game()), endsWithWorld, settings.resolution, controls(),
                    direct ? target.title() : null, tunnel, arguments));
        }
        synchronized (sessions) {
            sessions.add(session);
        }
        return session;
    }

    private static void wish(Properties wishes, String name, boolean on) {
        if (on) {
            wishes.setProperty(name, "true");
        }
    }

    /** A game that is just saving is left alone until it is done: it may be the same world. */
    private void settle() throws IOException {
        List<GameSession> open;
        synchronized (sessions) {
            open = List.copyOf(sessions);
        }
        long end = System.currentTimeMillis() + SETTLE_MS;
        try {
            for (GameSession s : open) {
                while (s.running() && s.leaving() && System.currentTimeMillis() < end) {
                    Thread.sleep(50);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
        }
    }

    /** Adds the mods that make the game faster, once for every version: what the player removes afterwards stays away. */
    private Instances.Instance quickened(Instances.Instance instance, Account account, Progress progress) throws IOException {
        Path mark = instance.dir().resolve("visudo-fast.txt");
        boolean fits = instance.loader() == Loader.NONE || instance.loader() == Loader.FABRIC || instance.loader() == Loader.QUILT;
        if (!settings.fast || !fits || Files.exists(mark) || account == null && versions().compare(instance.game(), "1.13") < 0) {
            return instance;
        }
        try {
            requireStopped(instance.game());
            progress.stage("Tez rejim tayyorlanmoqda");
            Pack.Result added = addPack(Pack.FAST, instance, progress);
            Files.writeString(mark, String.join("\n", added.missing()));
            return added.instance();
        } catch (IOException | LauncherException e) {
            notice = "Tez rejim qo'shilmadi: " + e.getMessage();
            return instances.get(instance.game());
        }
    }

    /** Adds or removes the far horizon, as the player has chosen it. */
    private Instances.Instance widened(Instances.Instance instance, Account account, Progress progress) throws IOException {
        if (settings.horizon == 0) {
            if (Horizon.ours(instance.dir()) && !running(instance.game())) {
                Horizon.remove(instance);
            }
            return instance;
        }
        try {
            if (!Horizon.installed(instance)) {
                if (instance.loader() == Loader.NONE && account == null && versions().compare(instance.game(), "1.13") < 0) {
                    return instance;
                }
                requireStopped(instance.game());
                progress.stage("Uzoq ufq tayyorlanmoqda");
                Map<String, String> mod = Map.of(Horizon.PROJECT, Horizon.TITLE);
                if (Modrinth.gameVersions(List.copyOf(mod.keySet())).values().stream().noneMatch(v -> v.contains(instance.game()))) {
                    notice = "Uzoq ufq " + instance.game() + " uchun hali chiqmagan.";
                    return instance;
                }
                Instances.Instance target = instance.loader() != Loader.NONE ? instance
                        : instances.withLoader(instance, Loader.FABRIC, Loaders.newest(Loader.FABRIC, instance.game()));
                if (!Modrinth.installAll(Modrinth.Kind.MOD, mod, target, progress).isEmpty()) {
                    notice = "Uzoq ufq bu versiya va yuklovchi uchun topilmadi.";
                    return target;
                }
                Horizon.apply(target.dir(), settings.horizon);
                return target;
            }
            if (Horizon.ours(instance.dir())) {
                Horizon.apply(instance.dir(), settings.horizon);
            }
        } catch (IOException | LauncherException e) {
            notice = "Uzoq ufq qo'shilmadi: " + e.getMessage();
            return instances.get(instance.game());
        }
        return instance;
    }

    /** Distances the far horizon can be set to, in chunks. */
    public int[] horizons() {
        return Horizon.CHOICES.clone();
    }

    private Pack.Result addPack(Pack pack, Instances.Instance instance, Progress progress) throws IOException, LauncherException {
        Map<String, String> mods = pack.mods(engine != null);
        Instances.Instance target = instance;
        if (instance.loader() == Loader.NONE) {
            Map<String, Set<String>> known = Modrinth.gameVersions(List.copyOf(mods.keySet()));
            if (known.values().stream().noneMatch(v -> v.contains(instance.game()))) {
                throw new LauncherException(pack.title() + ": " + instance.game() + " uchun modlar hali chiqmagan.");
            }
            target = instances.withLoader(instance, Loader.FABRIC, Loaders.newest(Loader.FABRIC, instance.game()));
        }
        return new Pack.Result(target, Modrinth.installAll(Modrinth.Kind.MOD, mods, target, progress));
    }

    /** Installs a set of mods. Returns the names of those that do not exist for this version yet. */
    public List<String> install(Pack pack, String version, Progress progress) throws IOException, LauncherException {
        requireStopped(version);
        Pack.Result added = addPack(pack, instances.get(version), progress);
        if (pack == Pack.FAST) {
            Files.writeString(added.instance().dir().resolve("visudo-fast.txt"), String.join("\n", added.missing()));
        }
        return added.missing();
    }

    public boolean onPhone() {
        return engine != null;
    }

    /** How many of a version's mods and packs exist for another version. */
    public record Fit(String version, int works, int all) {
    }

    /** For everything installed into this version: which other versions could take it along, newest first. */
    public List<Fit> fits(String version) throws IOException {
        List<String> ids = installed(version).stream().map(Modrinth.Installed::projectId).filter(id -> id != null && !id.isEmpty()).distinct().toList();
        Map<String, Set<String>> known = ids.isEmpty() ? Map.of() : Modrinth.gameVersions(ids);
        List<Fit> out = new ArrayList<>();
        for (String v : choices()) {
            if (!v.equals(version)) {
                out.add(new Fit(v, (int) known.values().stream().filter(set -> set.contains(v)).count(), ids.size()));
            }
        }
        return out;
    }

    /** Installs the same mods and packs into another version, in the files made for that one. The first version keeps its own. */
    public List<String> takeAlong(String from, String to, Progress progress) throws IOException, LauncherException {
        requireStopped(to);
        Instances.Instance old = instances.get(from);
        Instances.Instance target = instances.get(to);
        List<Modrinth.Installed> all = Modrinth.installed(old);
        if (target.loader() == Loader.NONE && old.loader() != Loader.NONE) {
            progress.stage(old.loader().title() + " tayyorlanmoqda");
            target = instances.withLoader(target, old.loader(), Loaders.newest(old.loader(), to));
        }
        List<String> missing = new ArrayList<>();
        for (Modrinth.Kind kind : Modrinth.Kind.values()) {
            Map<String, String> wanted = new LinkedHashMap<>();
            for (Modrinth.Installed i : all) {
                if (!i.kind().equals(kind.name())) {
                    continue;
                }
                if (i.projectId() == null || i.projectId().isEmpty()) {
                    missing.add(i.title());
                } else {
                    wanted.put(i.projectId(), i.title());
                }
            }
            missing.addAll(Modrinth.installAll(kind, wanted, target, progress));
        }
        return missing;
    }

    /** Everything installed into a version, as a message for a friend. */
    public ModSet.Letter letter(String version) throws IOException, LauncherException {
        List<String> ids = new ArrayList<>();
        List<String> own = new ArrayList<>();
        for (Modrinth.Installed i : installed(version)) {
            if (i.projectId() == null || i.projectId().isEmpty()) {
                own.add(i.title());
            } else if (!i.projectId().equals(SkinMod.PROJECT) && !ids.contains(i.projectId())) {
                // The skin mod belongs to the launcher: a friend who needs it has it already.
                ids.add(i.projectId());
            }
        }
        if (ids.isEmpty()) {
            throw new LauncherException("Yuborish uchun Modrinth'dan o'rnatilgan mod yoki resurspak kerak.");
        }
        Loader loader = instances.get(version).loader();
        String page = visudo.page("set");
        String text = "Mening Minecraft to'plamim: " + version + (loader == Loader.NONE ? "" : ", " + loader.title()) + ", " + ids.size() + " ta.\n"
                + (page == null ? "Nusxa oling va Visudo Launcher'da Modlar > Do'stdan olish tugmasini bosing:\n" : "Visudo Launcher'da oching:\n")
                + new ModSet(version, loader, ids).link(page);
        return new ModSet.Letter(text, ids.size(), own);
    }

    /** Looks up what a friend has sent. The names come from Modrinth and not from the message. */
    public ModSet.Offer offer(String text) throws IOException, LauncherException {
        ModSet set = ModSet.read(text);
        if (versions().find(set.version()) == null) {
            throw new LauncherException("To'plam " + set.version() + " versiyasi uchun, bunday versiya topilmadi.");
        }
        if (!loaders().contains(set.loader())) {
            throw new LauncherException("To'plam " + set.loader().title() + " uchun yig'ilgan, u telefonda ishlamaydi.");
        }
        List<ModSet.Item> items = new ArrayList<>();
        List<String> unfit = new ArrayList<>();
        List<JsonObject> known = Modrinth.projects(set.projects());
        for (JsonObject p : known) {
            Modrinth.Kind kind = Modrinth.Kind.of(Json.str(p, "project_type", ""));
            String id = Json.str(p, "id", "");
            if (kind == null || onPhone() && Pack.NOT_ON_PHONES.contains(id)) {
                unfit.add(Json.str(p, "title", id));
            } else {
                items.add(new ModSet.Item(id, Json.str(p, "title", id), kind));
            }
        }
        if (known.size() < set.projects().size()) {
            unfit.add("Modrinth'da topilmagan " + (set.projects().size() - known.size()) + " ta");
        }
        if (items.isEmpty()) {
            throw new LauncherException("To'plamdagi modlar Modrinth'da topilmadi.");
        }
        Loader now = instances.get(set.version()).loader();
        boolean aside = set.loader() != Loader.NONE && now != Loader.NONE && now != set.loader();
        return new ModSet.Offer(set, items, unfit, aside ? now : null);
    }

    /** Installs what a friend has sent, next to what is there already. Returns the names of what could not be had. */
    public List<String> install(ModSet.Offer offer, Progress progress) throws IOException, LauncherException {
        String version = offer.set().version();
        requireStopped(version);
        Loader loader = offer.set().loader();
        if (loader != Loader.NONE && instances.get(version).loader() != loader) {
            setLoader(version, loader, progress);
        }
        List<String> missing = new ArrayList<>();
        for (Modrinth.Kind kind : Modrinth.Kind.values()) {
            Map<String, String> wanted = new LinkedHashMap<>();
            offer.items().stream().filter(i -> i.kind() == kind).forEach(i -> wanted.put(i.id(), i.title()));
            if (kind == Modrinth.Kind.MOD && loader == Loader.NONE && instances.get(version).loader() == Loader.NONE) {
                missing.addAll(wanted.values());
                continue;
            }
            missing.addAll(Modrinth.installAll(kind, wanted, instances.get(version), progress));
        }
        return missing;
    }

    /**
     * Prepares Visudo skins for this start. Skins are never worth a game that does not open, so whatever goes wrong here
     * is only told to the player. Our own part shows the skins in Fabric and Quilt; the other loaders and older versions have CustomSkinLoader for it.
     *
     * @param wishes what our own part shall do is added here
     */
    private Instances.Instance dressed(Instances.Instance instance, Account account, String player, Properties wishes, Progress progress)
            throws IOException, LauncherException {
        Path skin = visudo.skin();
        boolean wanted = settings.skins && visudo.current() != null && (skin != null || visudo.online());
        if (wanted) {
            try {
                if (visudo.online()) {
                    progress.stage("Skin serverga yuborilmoqda");
                    visudo.send(account);
                }
            } catch (IOException | LauncherException e) {
                notice = "Skin serverga yuborilmadi, boshqalar hozircha eskisini ko'radi: " + e.getMessage();
            }
        }
        boolean plain = instance.loader() == Loader.NONE;
        if ((plain || Inside.fits(instance)) && versions().compare(instance.game(), Inside.SINCE) >= 0) {
            if (SkinMod.ours(instance) && !running(instance.game())) {
                SkinMod.remove(instance);
            }
            if (!wanted) {
                return instance;
            }
            try {
                Instances.Instance target = !plain ? instance : instances.withLoader(instance, Loader.FABRIC, Loaders.newest(Loader.FABRIC, instance.game()));
                if (skin != null) {
                    wishes.setProperty("skin", skin.toAbsolutePath().toString());
                    wishes.setProperty("slim", Boolean.toString(visudo.current().slim()));
                }
                if (visudo.online()) {
                    wishes.setProperty("skins", visudo.skinRoot());
                    wishes.setProperty("cache", root.resolve("cache/skins").toString());
                }
                wishes.setProperty("player", player);
                return target;
            } catch (IOException | LauncherException e) {
                notice = "O'yin Visudo skinisiz ochildi: " + e.getMessage();
                return instance;
            }
        }
        boolean ready = SkinMod.installed(instance);
        if (!wanted) {
            if (ready) {
                SkinMod.configure(instance.dir(), player, null, false, null);
            }
            return instance;
        }
        if (!ready && account == null && versions().compare(instance.game(), "1.13") < 0) {
            // Such a version cannot open its demo with a mod loader.
            return instance;
        }
        try {
            if (!ready) {
                requireStopped(instance.game());
                progress.stage("Skin modi tayyorlanmoqda");
                if (plain) {
                    // The loader is added only when the mod exists for this version of the game.
                    Instances.Instance trial = new Instances.Instance(instance.game(), Loader.FABRIC,
                            Loaders.newest(Loader.FABRIC, instance.game()), instance.dir());
                    Modrinth.requireFile(SkinMod.PROJECT, SkinMod.TITLE, trial);
                    instance = instances.withLoader(instance, Loader.FABRIC, trial.loaderVersion());
                }
                Modrinth.installAlone(SkinMod.PROJECT, SkinMod.TITLE, instance, progress);
            }
            SkinMod.configure(instance.dir(), player, skin, visudo.current().slim(), visudo.skinRoot());
        } catch (IOException | LauncherException e) {
            notice = "O'yin Visudo skinisiz ochildi: " + e.getMessage();
        }
        return instance;
    }

    /** The owner's own mod, only in the owner's own worlds: neither on servers nor in anything shared with friends. */
    private List<Path> ownerFiles(Instances.Instance instance, Progress progress) {
        if (!owner.unlocked() || !settings.owner) {
            return List.of();
        }
        if (owner.title() == null) {
            // Later versions come while the menu is open, never while the player waits for the game.
            try {
                owner.update(false, progress);
            } catch (IOException | RuntimeException e) {
                notice = "Modingiz yuklanmadi: " + e.getMessage();
            }
        }
        List<Path> files = new ArrayList<>(owner.files(instance.game()));
        if (files.isEmpty() || instance.loader() != Loader.FABRIC) {
            return List.of();
        }
        try {
            if (Modrinth.installed(instance).stream().noneMatch(i -> i.projectId().equals(Modrinth.FABRIC_API))) {
                files.add(Modrinth.beside(owner.dir(), Modrinth.FABRIC_API, "Fabric API", instance, progress));
            }
            return files;
        } catch (IOException | LauncherException e) {
            notice = "Modingiz bu safar ochilmadi: " + e.getMessage();
            return List.of();
        }
    }

    public Owner owner() {
        return owner;
    }

    /** 26.2 and later need more of OpenGL than a translation to the phone's own graphics can give, so they go through Vulkan. */
    private Renderer renderer(String game) throws IOException {
        if (settings.renderer != Renderer.AUTO) {
            return settings.renderer;
        }
        return versions().compare(game, "26.1.2") > 0 ? Renderer.ZINK : Renderer.MOBILE_GLUES;
    }

    private Engine.ControlsFile controls() {
        Settings s = settings;
        String name = String.format(Locale.ROOT, "%s-%s-%d-%d-%d", s.buttons, s.buttonStyle, s.buttonSize, s.buttonOpacity, s.buttonRevision)
                .toLowerCase(Locale.ROOT);
        return new Engine.ControlsFile(name + ".json", new Controls(s.buttons, s.buttonStyle, s.buttonSize, s.buttonOpacity).json());
    }

    private boolean sessionRunning() {
        synchronized (sessions) {
            sessions.removeIf(s -> !s.running());
            return !sessions.isEmpty();
        }
    }

    public boolean running(String version) {
        synchronized (sessions) {
            sessions.removeIf(s -> !s.running());
            return sessions.stream().anyMatch(s -> s.game().equals(version));
        }
    }

    // --- mods, resource packs, shaders ---

    public Loader loader(String version) throws IOException {
        return instances.get(version).loader();
    }

    /** Chooses the mod loader of a version; mods of the old one are put aside, not deleted. */
    public void setLoader(String version, Loader loader, Progress progress) throws IOException, LauncherException {
        requireStopped(version);
        Instances.Instance instance = instances.get(version);
        progress.stage(loader.title() + " tekshirilmoqda");
        instances.withLoader(instance, loader, loader == Loader.NONE ? null : Loaders.newest(loader, version));
    }

    public Modrinth.Page search(Modrinth.Kind kind, String text, String version, int offset, int limit) throws IOException {
        return Modrinth.search(kind, text, version, instances.get(version).loader(), offset, limit);
    }

    public List<Modrinth.Installed> installed(String version) throws IOException {
        return Modrinth.installed(instances.get(version));
    }

    /** Works while the game runs as well: a resource pack shows up in the game's own list at once. */
    public List<Modrinth.Installed> install(Modrinth.Kind kind, Modrinth.Project project, String version, Progress progress)
            throws IOException, LauncherException {
        return Modrinth.install(kind, project.id(), project.title(), instanceFor(kind, version, Loader.FABRIC, progress), progress);
    }

    /** Copies a file that another app hands over, so that it can be added afterwards. The name is not trusted. */
    public Path receive(String name, InputStream in) throws IOException {
        Path dir = root.resolve("cache/received");
        Files.createDirectories(dir);
        Path target = FileTools.inside(dir, FileTools.fileName(name));
        Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        return target;
    }

    /** Adds a mod, resource pack or shader file downloaded from any other site. */
    public Modrinth.Installed addFile(Path file, String version, Progress progress) throws IOException, LauncherException {
        Modrinth.Kind kind = Modrinth.kindOf(file);
        List<Loader> fits = kind == Modrinth.Kind.MOD ? Modrinth.loadersOf(file) : List.of(Loader.FABRIC);
        Instances.Instance instance = instanceFor(kind, version, fits.get(0), progress);
        if (kind == Modrinth.Kind.MOD && !fits.contains(instance.loader())) {
            throw new LauncherException(file.getFileName() + " " + fits.get(0).title() + " uchun, bu versiyada esa "
                    + instance.loader().title() + " tanlangan.");
        }
        if (kind == Modrinth.Kind.SHADER) {
            Modrinth.requireIris(instance, progress);
        }
        return Modrinth.addFile(file, kind, instance);
    }

    /** Mods and shaders need a loader; resource packs work with the plain game. */
    private Instances.Instance instanceFor(Modrinth.Kind kind, String version, Loader wanted, Progress progress)
            throws IOException, LauncherException {
        Instances.Instance instance = instances.get(version);
        if (kind == Modrinth.Kind.RESOURCE_PACK || instance.loader() != Loader.NONE) {
            return instance;
        }
        progress.stage(wanted.title() + " tayyorlanmoqda");
        return instances.withLoader(instance, wanted, Loaders.newest(wanted, version));
    }

    /** Newer files on Modrinth for what is installed. Files added by hand are recognised by their content. */
    public List<Modrinth.Update> updates(String version) throws IOException {
        return Modrinth.updates(instances.get(version));
    }

    public void update(String version, List<Modrinth.Update> updates, Progress progress) throws IOException, LauncherException {
        requireStopped(version);
        Modrinth.update(instances.get(version), updates, progress);
    }

    /** How many files the last update replaced; 0 when there is nothing to undo. */
    public int undoSize(String version) throws IOException {
        return Modrinth.undoSize(instances.get(version));
    }

    /** Brings back the files the last update replaced. */
    public void undoUpdate(String version) throws IOException, LauncherException {
        requireStopped(version);
        Modrinth.undo(instances.get(version));
    }

    public Path folder(String version) throws IOException {
        return instances.get(version).dir();
    }

    public void uninstall(String version, Modrinth.Installed item) throws IOException, LauncherException {
        if (!item.kind().equals(Modrinth.Kind.RESOURCE_PACK.name())) {
            requireStopped(version);
        }
        Modrinth.remove(instances.get(version), item);
    }

    private void requireStopped(String version) throws LauncherException {
        if (running(version)) {
            throw new LauncherException("Avval Minecraft " + version + " ni yoping, uning modlari hozir ishlatilmoqda.");
        }
    }
}
