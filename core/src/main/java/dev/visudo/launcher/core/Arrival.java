package dev.visudo.launcher.core;

import java.util.function.IntConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Follows a starting game through its log, up to the moment the player stands in the world. Every version writes these
 * lines; the numbers say how much of the way usually lies behind.
 */
public final class Arrival {
    /** Our own mod writes this with the first picture of the world, see mod/. */
    public static final String SEEN = "[Visudo] in the world";

    private static final Pattern SPAWN = Pattern.compile("Preparing spawn area: (\\d{1,3})%");
    /**
     * Only where the game itself begins a line, with its time or in its XML form: friends reach the port that stands
     * here, so nobody may be able to write such a line in the chat. The second wording is that of 26.3.
     */
    private static final String BEGINS = "^\\s*(?:<log4j:Message><!\\[CDATA\\[|\\[[0-9:.]+\\] \\[[^\\[\\]<>]+\\](?::| \\([A-Za-z ]+\\):?) )?";
    private static final Pattern SERVING = Pattern.compile(BEGINS
            + "(?:Started serving on|Published LAN server on port) (\\d{1,5})(?!\\d)");
    /** Our mod writes this when the player goes: the game only tidies up from then on. */
    private static final Pattern LEFT = Pattern.compile(BEGINS + "(?:\\[STDOUT\\]: )?\\[Visudo\\] (?:leaving the world|back to the launcher)");
    private static final Pattern PACE = Pattern.compile("\\[Visudo\\] pace (\\d{1,4})");
    private static final Object[][] SIGNS = {
        {"Setting user:", 0.22f, "O'yin ochilmoqda"},
        {"LWJGL", 0.28f, "O'yin ochilmoqda"},
        {"Reloading ResourceManager", 0.34f, "Rasmlar tayyorlanmoqda"},
        {"/atlas/", 0.52f, "Rasmlar tayyorlanmoqda"},
        {"Starting integrated minecraft server", 0.66f, "Olam uyg'onmoqda"},
        {"Connecting to ", 0.75f, "Serverga ulanmoqda"},
        {"Selecting global world spawn", 0.70f, "Joy tanlanmoqda"},
        {"Time elapsed:", 0.94f, "Qo'nmoqda"},
        {"logged in with entity id", 0.97f, "Qo'nmoqda"},
    };

    /** The game has something to say: whatever covers it should go. */
    private static final String[] TROUBLE = {"Couldn't connect to server", "disconnected with reason", "Reported exception thrown",
            "Preparing crash report", "Failed to load level"};

    private volatile float progress = 0.05f;
    private volatile String stage = "Java ishga tushmoqda";
    private volatile boolean joined;
    private volatile boolean seen;
    private volatile boolean failed;
    private volatile boolean left;
    private volatile int port;
    private volatile IntConsumer pace = fps -> { };

    /** Takes a line of the log, or several at once. */
    public void read(String line) {
        left |= line.contains("[Visudo] ") && LEFT.matcher(line).find();
        if (seen) {
            port(line);
            Matcher m = PACE.matcher(line);
            if (m.find()) {
                pace.accept(Integer.parseInt(m.group(1)));
            }
            return;
        }
        if (line.contains(SEEN)) {
            progress = 1;
            joined = true;
            seen = true;
            return;
        }
        for (Object[] sign : SIGNS) {
            if ((float) sign[1] > progress && line.contains((String) sign[0])) {
                progress = (float) sign[1];
                stage = (String) sign[2];
            }
        }
        for (String sign : TROUBLE) {
            failed |= line.contains(sign);
        }
        if (line.contains("logged in with entity id")) {
            joined = true;
        }
        Matcher m = SPAWN.matcher(line);
        if (m.find()) {
            float at = 0.72f + Math.min(100, Integer.parseInt(m.group(1))) * 0.0021f;
            if (at > progress) {
                progress = at;
                stage = "Yer yaratilmoqda";
            }
        }
        port(line);
    }

    private void port(String line) {
        if (line.contains("serving on") || line.contains("Published LAN")) {
            Matcher m = SERVING.matcher(line);
            if (m.find()) {
                int p = Integer.parseInt(m.group(1));
                port = p > 0 && p < 65536 ? p : 0;
            }
        }
    }

    /** @param listener gets the pictures per second every few seconds while the player is moving; only where it was asked for */
    public void onPace(IntConsumer listener) {
        pace = listener;
    }

    /** 0..1. */
    public float progress() {
        return progress;
    }

    /** What is going on, for the player to read. */
    public String stage() {
        return stage;
    }

    /** True once the world has let the player in; the first picture follows within a second or two. */
    public boolean joined() {
        return joined;
    }

    /** True once the world is on the screen. Only known where our mod is in the game. */
    public boolean seen() {
        return seen;
    }

    /** True when it did not work and the game shows why. */
    public boolean failed() {
        return failed;
    }

    /** True once the player has left; there is nothing more to see in the game. */
    public boolean left() {
        return left;
    }

    /** The port on which the player has opened the world to others, or 0. */
    public int port() {
        return port;
    }
}
