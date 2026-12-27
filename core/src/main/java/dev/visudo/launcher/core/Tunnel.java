package dev.visudo.launcher.core;

import com.google.gson.JsonObject;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Brings a world that is open to LAN to players far away. Both sides call our server, so neither needs an open port or
 * a public address; the server passes the bytes on as they are. Who may join is still decided by the game: it asks
 * Mojang about every player, exactly as in one house.
 */
public final class Tunnel implements Closeable {
    /**
     * Everything the side that runs next to the game has to know. On phones it travels to the game's own process.
     *
     * @param server address of our server
     * @param key the player's Visudo key; never written anywhere
     * @param name name of the world to show, or null when nothing is to be opened to others
     * @param version of the game
     * @param open true to list the world for everybody, false for friends who have its code
     * @param world the world to join, or null
     * @param port where the game looks for that world on this device
     * @param room the room this world belongs to, or null
     * @param lease the right to run that room's world; never written anywhere either
     */
    public record Plan(String server, String key, String name, String version, boolean open, String world, int port,
                       String room, String lease) {
        @Override
        public String toString() {
            return "Plan[" + world + "]";
        }

        public String json() {
            return Json.GSON.toJson(this);
        }

        public static Plan of(String json) {
            return Json.GSON.fromJson(json, Plan.class);
        }
    }

    private static final int CHUNK = 32 * 1024;
    /** Small writes of the game that follow each other so closely travel together. */
    private static final int GATHER_MS = 8;
    private static final int CALL_MS = 25_000;
    private static final int AGAIN_MS = 4000;

    private final Plan plan;
    private final ServerSocket door;
    private final Map<Integer, Socket> guests = new ConcurrentHashMap<>();
    private final Consumer<String> shown;
    private volatile WebSocket line;
    private volatile int opened;
    private volatile boolean closed;

    /**
     * Joining sides open their door here and now, so that the game finds it when it comes.
     *
     * @param shown gets the code with which friends come in, each time the world has been opened to them
     */
    public Tunnel(Plan plan, Consumer<String> shown) throws IOException {
        this.plan = plan;
        this.shown = shown;
        if (plan.world() == null) {
            door = null;
            return;
        }
        door = new ServerSocket();
        try {
            door.setReuseAddress(true);
            door.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), plan.port()));
        } catch (IOException e) {
            door.close();
            throw e;
        }
        run("tunnel-door", this::welcome);
    }

    /** A free port on this device. */
    static int freePort() throws IOException {
        try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            return s.getLocalPort();
        }
    }

    // --- the side with the world ---

    /** The player has opened the world to LAN on this port. */
    public synchronized void open(int port) {
        if (closed || plan.name() == null || port == opened) {
            return;
        }
        boolean first = opened == 0;
        opened = port;
        if (first) {
            run("tunnel-host", this::host);
        }
    }

    private void host() {
        while (!closed) {
            try (WebSocket socket = new WebSocket(plan.server() + "/v1/worlds/host?name=" + Http.encode(plan.name()) + "&version="
                    + Http.encode(plan.version()) + "&open=" + (plan.open() ? 1 : 0)
                    + (plan.room() == null ? "" : "&room=" + plan.room() + "&lease=" + Http.encode(plan.lease())), plan.key())) {
                line = socket;
                Thread calls = run("tunnel-call", () -> call(socket));
                try {
                    for (WebSocket.Message m; !closed && (m = socket.read()) != null; ) {
                        take(socket, m);
                    }
                } finally {
                    calls.interrupt();
                }
            } catch (IOException e) {
                // The line broke; the world is still there, so call again.
            } catch (LauncherException e) {
                System.out.println("[Visudo] " + e.getMessage());
                return;
            } finally {
                line = null;
                guests.values().forEach(Tunnel::quietly);
                guests.clear();
            }
            pause(AGAIN_MS);
        }
    }

    /** Tells the server now and then that the world is still open. */
    private void call(WebSocket socket) {
        try {
            while (!closed) {
                Thread.sleep(CALL_MS);
                socket.send("{\"here\":" + guests.size() + "}");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            quietly(socket);
        }
    }

    private void take(WebSocket socket, WebSocket.Message m) throws IOException {
        if (m.text() != null) {
            JsonObject o = Json.object(m.text());
            if (o.has("code")) {
                shown.accept(Json.str(o, "code", ""));
            } else if (o.has("in")) {
                guest(socket, (int) Json.num(o, "in", 0));
            } else if (o.has("out")) {
                Socket gone = guests.remove((int) Json.num(o, "out", 0));
                if (gone != null) {
                    quietly(gone);
                }
            }
            return;
        }
        byte[] b = m.bytes();
        Socket s = b.length < 2 ? null : guests.get((b[0] & 255) << 8 | b[1] & 255);
        if (s != null) {
            try {
                s.getOutputStream().write(b, 2, b.length - 2);
            } catch (IOException e) {
                quietly(s);
            }
        }
    }

    /** One more player: a connection of their own to the world, as if they sat in the same room. */
    private void guest(WebSocket socket, int number) {
        Socket s = new Socket();
        try {
            s.setTcpNoDelay(true);
            s.connect(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), opened), 3000);
        } catch (IOException e) {
            quietly(s);
            leave(socket, number);
            return;
        }
        guests.put(number, s);
        run("tunnel-guest", () -> {
            byte[] buffer = new byte[CHUNK + 2];
            try {
                InputStream in = s.getInputStream();
                for (int n; (n = gather(in, buffer, 2)) > 0; ) {
                    // Masking changes the buffer, so the number is written again every time.
                    buffer[0] = (byte) (number >> 8);
                    buffer[1] = (byte) number;
                    socket.send(buffer, n + 2);
                }
            } catch (IOException e) {
                // Either side has left.
            }
            quietly(s);
            if (guests.remove(number, s)) {
                leave(socket, number);
            }
        });
    }

    private static void leave(WebSocket socket, int number) {
        try {
            socket.send("{\"out\":" + number + "}");
        } catch (IOException e) {
            quietly(socket);
        }
    }

    // --- the side that joins ---

    private void welcome() {
        while (!closed) {
            try {
                Socket game = door.accept();
                run("tunnel-game", () -> join(game));
            } catch (IOException e) {
                return;
            }
        }
    }

    private void join(Socket game) {
        try (Socket g = game; WebSocket socket = new WebSocket(plan.server() + "/v1/worlds/" + Http.encode(plan.world()) + "/join", plan.key())) {
            g.setTcpNoDelay(true);
            Thread up = run("tunnel-up", () -> {
                byte[] buffer = new byte[CHUNK];
                try {
                    InputStream in = g.getInputStream();
                    for (int n; (n = gather(in, buffer, 0)) > 0; ) {
                        socket.send(buffer, n);
                    }
                } catch (IOException e) {
                    // Either side has left.
                }
                quietly(socket);
            });
            OutputStream out = g.getOutputStream();
            for (WebSocket.Message m; (m = socket.read()) != null; ) {
                if (m.bytes() != null) {
                    out.write(m.bytes());
                }
            }
            up.interrupt();
        } catch (IOException e) {
            // The game shows by itself that the connection is gone.
        } catch (LauncherException e) {
            System.out.println("[Visudo] " + e.getMessage());
        }
    }

    // --- both ---

    /** Reads what is there, and what comes within the next moment. */
    private static int gather(InputStream in, byte[] buffer, int from) throws IOException {
        int n = in.read(buffer, from, buffer.length - from);
        if (n <= 0) {
            return n;
        }
        if (n < 1024) {
            pause(GATHER_MS);
        }
        while (from + n < buffer.length && in.available() > 0) {
            int more = in.read(buffer, from + n, buffer.length - from - n);
            if (more <= 0) {
                break;
            }
            n += more;
        }
        return n;
    }

    private static Thread run(String name, Runnable work) {
        Thread t = new Thread(work, name);
        t.setDaemon(true);
        t.start();
        return t;
    }

    private static void pause(int ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void quietly(Closeable c) {
        try {
            c.close();
        } catch (IOException e) {
            // It is gone either way.
        }
    }

    @Override
    public void close() {
        closed = true;
        if (door != null) {
            quietly(door);
        }
        WebSocket l = line;
        if (l != null) {
            quietly(l);
        }
        guests.values().forEach(Tunnel::quietly);
    }
}
