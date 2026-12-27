package dev.visudo.entry;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/** What the launcher wants this time; it writes a small file before every start. */
final class Wishes {
    private static final Properties FILE = read();

    /** The camera flies down into the world. */
    static final boolean FLIGHT = is("flight");
    /** The game was started for a server: whoever leaves it goes back to the launcher. */
    static final boolean BACK = is("back");
    /** The world shall be open to others from the start, as if the player had pressed "Open to LAN". */
    static final boolean LAN = is("lan");
    /** The launcher wants to know how fluent the game is. */
    static final boolean PACE = is("pace");

    /** The player's name, their own skin as a file, and the arms that belong to it. */
    static final String PLAYER = text("player");
    static final String SKIN = text("skin");
    static final boolean SLIM = is("slim");
    /** Where the skins of others are, and a folder to remember them in. */
    static final String SERVER = text("skins");
    static final String CACHE = text("cache");
    static final boolean SKINS = SKIN != null || SERVER != null;

    private Wishes() {
    }

    private static String text(String name) {
        String value = FILE.getProperty(name);
        return value == null || value.isEmpty() ? null : value;
    }

    private static boolean is(String name) {
        return "true".equals(FILE.getProperty(name));
    }

    private static Properties read() {
        Properties p = new Properties();
        Path file = FabricLoader.getInstance().getGameDir().resolve("visudo-entry.properties");
        if (Files.isRegularFile(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                p.load(in);
            } catch (IOException | IllegalArgumentException e) {
                System.out.println("[Visudo] " + e);
            }
        }
        return p;
    }
}
