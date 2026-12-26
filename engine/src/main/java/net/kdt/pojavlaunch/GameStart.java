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
    private static final String CONTROLS = "visudo.controls";
    private static final String ARGUMENTS = "visudo.arguments";

    final String dir;
    final String jar;
    final int java;
    final int memoryMb;
    final String renderer;
    final String controls;
    final String[] arguments;

    /**
     * @param dir the game folder of this version
     * @param jar the game's own file
     * @param java major version of the Java to use, installed before by {@link Engine#installJava}
     * @param memoryMb memory for the game, or 0 to decide from the size of the phone's memory
     * @param renderer name of the graphics library, or null for the usual one
     * @param controls layout file of the buttons
     * @param arguments arguments of the game; they hold the player's token, so they must never reach a file or the log
     */
    public GameStart(String dir, String jar, int java, int memoryMb, String renderer, String controls, String[] arguments) {
        this.dir = dir;
        this.jar = jar;
        this.java = java;
        this.memoryMb = memoryMb;
        this.renderer = renderer;
        this.controls = controls;
        this.arguments = arguments;
    }

    static GameStart from(Intent i) {
        return new GameStart(i.getStringExtra(DIR), i.getStringExtra(JAR), i.getIntExtra(JAVA, 8),
                i.getIntExtra(MEMORY, 0), i.getStringExtra(RENDERER), i.getStringExtra(CONTROLS), i.getStringArrayExtra(ARGUMENTS));
    }

    Intent intent(Context context) {
        return new Intent(context, GameActivity.class)
                .putExtra(MainActivity.INTENT_MINECRAFT_VERSION, VERSION)
                .putExtra(DIR, dir)
                .putExtra(JAR, jar)
                .putExtra(JAVA, java)
                .putExtra(MEMORY, memoryMb)
                .putExtra(RENDERER, renderer)
                .putExtra(CONTROLS, controls)
                .putExtra(ARGUMENTS, arguments);
    }
}
