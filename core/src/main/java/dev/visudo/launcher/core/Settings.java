package dev.visudo.launcher.core;

import java.io.IOException;
import java.nio.file.Path;

/** The player's choices. Fields are public because Gson and the settings screen both use them. */
public final class Settings {
    public static final int MIN_MEMORY = 1024;

    /** 0 = decide from the size of the computer's memory. */
    public int memoryMb;
    /** Own Java program; empty = the one Mojang ships for the version. */
    public String javaPath = "";
    public boolean snapshots;
    /** Only on phones. */
    public Renderer renderer = Renderer.AUTO;
    /** Version of the big "play" button; empty = the newest release. */
    public String playVersion = "";

    static Settings load(Path file) {
        Settings s = Json.load(file, Settings.class, new Settings());
        if (s.renderer == null) {
            s.renderer = Renderer.AUTO;
        }
        return s;
    }

    void save(Path file) throws IOException {
        Json.save(file, this);
    }

    public int effectiveMemory() {
        return memoryMb > 0 ? Math.max(MIN_MEMORY, memoryMb) : autoMemory(Os.memoryMb());
    }

    /** A third of the memory: enough for the game, and the system keeps the rest. Between 1.5 and 6 GB. */
    static int autoMemory(int total) {
        return Math.max(1536, Math.min(6144, total / 3 / 256 * 256));
    }
}
