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
    /** Adds a few well-known mods that make the game faster, once for every version. */
    public boolean fast = true;
    /** Loudness of the menu's music and wind in percent; 0 = silence. */
    public int sound = 60;
    /** The camera flies down into the world when it opens. */
    public boolean flight = true;
    public Graphics graphics = Graphics.KEEP;
    /** How many chunks far land is shown, with a mod; 0 = as far as the game itself does. */
    public int horizon;
    /** Percent of the screen's own resolution the game is drawn in; 0 = decide from the phone. Only on phones. */
    public int resolution;
    /** The last server joined, for the "continue" button. */
    public String lastServer = "";
    public long lastServerTime;
    /** Puts the player's Visudo skin, and other players', into the game with a small mod. */
    public boolean skins = true;
    /** The owner's own mod is used in their worlds. */
    public boolean owner = true;
    /** Who finds the player's world when it is opened to LAN; needs the Visudo server. */
    public Share share = Share.ALL;
    /** Opens the player's own worlds to LAN by themselves as soon as they are entered. */
    public boolean lan;
    /** Id of the Microsoft application for signing in, typed in by the player; empty = the one of this build. */
    public String clientId = "";
    /** Address of the Visudo server, typed in by the player; empty = the one of this build. */
    public String server = "";
    /** Buttons over the game; only on phones. */
    public Controls.Layout buttons = Controls.Layout.JOYSTICK;
    public Controls.Style buttonStyle = Controls.Style.GLASS;
    /** Percent of the usual size. */
    public int buttonSize = 100;
    public int buttonOpacity = 100;
    /** The picture behind the menu and its colors. */
    public Look look = new Look();
    /** Counts how often the player asked for fresh buttons, throwing away own changes. */
    public int buttonRevision;
    /** Version of the big "play" button; empty = the newest release. */
    public String playVersion = "";

    static Settings load(Path file) {
        Settings s = Json.load(file, Settings.class, new Settings());
        if (s.renderer == null) {
            s.renderer = Renderer.AUTO;
        }
        if (s.buttons == null) {
            s.buttons = Controls.Layout.JOYSTICK;
        }
        if (s.buttonStyle == null) {
            s.buttonStyle = Controls.Style.GLASS;
        }
        if (s.share == null) {
            s.share = Share.CODE;
        }
        if (s.clientId == null) {
            s.clientId = "";
        }
        if (s.server == null) {
            s.server = "";
        }
        s.look = Look.checked(s.look);
        s.horizon = Math.max(0, Math.min(256, s.horizon));
        if (s.graphics == null) {
            s.graphics = Graphics.KEEP;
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
