package dev.visudo.launcher.core;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The player's server list. */
public final class Servers {
    /** @param version fixed by the player, or null = ask the server each time */
    public record Server(String name, String address, String version) {
    }

    private static final class Saved {
        List<Server> servers = new ArrayList<>();
    }

    private final Path file;
    private final Saved saved;

    Servers(Path file) {
        this.file = file;
        this.saved = Json.load(file, Saved.class, new Saved());
        saved.servers.removeIf(s -> s == null || s.address() == null);
    }

    public synchronized List<Server> all() {
        return List.copyOf(saved.servers);
    }

    public synchronized void add(Server server) throws IOException {
        saved.servers.removeIf(s -> s.address().equalsIgnoreCase(server.address()));
        saved.servers.add(server);
        Json.save(file, saved);
    }

    public synchronized void replace(Server old, Server now) throws IOException {
        int i = saved.servers.indexOf(old);
        if (i >= 0) {
            saved.servers.set(i, now);
            Json.save(file, saved);
        }
    }

    public synchronized void remove(Server server) throws IOException {
        saved.servers.remove(server);
        Json.save(file, saved);
    }
}
