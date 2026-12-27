package net.kdt.pojavlaunch;

import android.content.Context;
import android.content.Intent;

/** What the menu hands over to the game's own process. */
public final class GameStart {
    /** Set before the game screen is built; there is one game per process. */
    static GameStart current;

    /** Folder and file name of the version file in run/. */
    static final String VERSION = "game";

    private static final String DIR = "visudo.dir";
    private static final String JAR = "visudo.jar";
    private static final String JAVA = "visudo.java";
    private static final String MEMORY = "visudo.memory";
    private static final String RENDERER = "visudo.renderer";
    private static final String ENDS_WITH_WORLD = "visudo.endsWithWorld";
    private static final String RESOLUTION = "visudo.resolution";
    private static final String CONTROLS = "visudo.controls";
    private static final String COMPANION = "visudo.companion";
    private static final String NOTE = "visudo.note";
    private static final String ARGUMENTS = "visudo.arguments";

    final String dir;
    final String jar;
    final int java;
    final int memoryMb;
    final String renderer;
    final boolean endsWithWorld;
    final int resolution;
    final String controls;
    final String companion;
    final String note;
    final String[] arguments;

    /**
     * @param dir the game folder of this version
     * @param jar the game's own file
     * @param java major version of the Java to use, installed before by {@link Engine#installJava}
     * @param memoryMb memory for the game, or 0 to decide from the size of the phone's memory
     * @param renderer name of the graphics library, or null for the usual one
     * @param endsWithWorld true to close the game when the player leaves the world it was started with
     * @param resolution percent of the screen's resolution to draw in, or 0 to decide from the phone
     * @param controls layout file of the buttons
     * @param companion name of a class of the launcher that is a {@link Companion}
     * @param note what the companion is told; it can hold a key, so it must never reach a file or the log either
     * @param arguments arguments of the game; they hold the player's token, so they must never reach a file or the log
     */
    public GameStart(String dir, String jar, int java, int memoryMb, String renderer, boolean endsWithWorld, int resolution,
                     String controls, String companion, String note, String[] arguments) {
        this.dir = dir;
        this.jar = jar;
        this.java = java;
        this.memoryMb = memoryMb;
        this.renderer = renderer;
        this.endsWithWorld = endsWithWorld;
        this.resolution = resolution;
        this.controls = controls;
        this.companion = companion;
        this.note = note;
        this.arguments = arguments;
    }

    static GameStart from(Intent i) {
        return new GameStart(i.getStringExtra(DIR), i.getStringExtra(JAR), i.getIntExtra(JAVA, 8),
                i.getIntExtra(MEMORY, 0), i.getStringExtra(RENDERER), i.getBooleanExtra(ENDS_WITH_WORLD, false),
                i.getIntExtra(RESOLUTION, 0), i.getStringExtra(CONTROLS), i.getStringExtra(COMPANION), i.getStringExtra(NOTE),
                i.getStringArrayExtra(ARGUMENTS));
    }

    Intent intent(Context context) {
        return new Intent(context, GameActivity.class)
                .putExtra(MainActivity.INTENT_MINECRAFT_VERSION, VERSION)
                .putExtra(DIR, dir)
                .putExtra(JAR, jar)
                .putExtra(JAVA, java)
                .putExtra(MEMORY, memoryMb)
                .putExtra(RENDERER, renderer)
                .putExtra(ENDS_WITH_WORLD, endsWithWorld)
                .putExtra(RESOLUTION, resolution)
                .putExtra(CONTROLS, controls)
                .putExtra(COMPANION, companion)
                .putExtra(NOTE, note)
                .putExtra(ARGUMENTS, arguments);
    }
}
