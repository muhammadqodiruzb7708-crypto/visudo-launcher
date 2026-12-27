package dev.visudo.launcher.core;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Runs the game inside an app, where it cannot be a program of its own: on phones. It brings its own LWJGL, the
 * library the game draws, plays sound and reads the keys with, so that one is not downloaded.
 */
public interface Engine {
    /**
     * One start of the game.
     *
     * @param game the version of the game
     * @param json the version file, with the mod loader's part already in it
     * @param jar the game's own file
     * @param logConfig settings of the game's log, or null
     * @param dir the game folder
     * @param java the Java version the game asks for
     * @param memoryMb memory chosen by the player, or 0
     * @param renderer what draws the game; never {@link Renderer#AUTO}
     * @param endsWithWorld true to close the game when the player leaves the world it was started with
     * @param resolution percent of the screen's resolution, or 0
     * @param controls the buttons over the game
     * @param title name of the world or server the player goes to, or null when the game opens at its own menu
     * @param tunnel opens the world to friends far away or leads to one of theirs; null when neither is wanted
     * @param arguments arguments of the game; the player's token is among them
     */
    record Start(String game, String json, Path jar, Path logConfig, Path dir, int java, int memoryMb,
                 Renderer renderer, boolean endsWithWorld, int resolution, ControlsFile controls, String title,
                 Tunnel.Plan tunnel, List<String> arguments) {
        @Override
        public String toString() {
            // Tokens must never reach a log file.
            return "Start[" + game + "]";
        }
    }

    /**
     * A layout of buttons. The file is written once and then belongs to the player, who can change it inside the game.
     *
     * @param name a different one for every different layout
     */
    record ControlsFile(String name, String json) {
    }

    /** Lines for the options of a version that is started for the first time. */
    String firstOptions();

    /** The newest version of the game known to run well with this engine. */
    String newest();

    /** Address of the Java this version still needs, or null when it is here already. */
    String missingJava(int needed) throws LauncherException;

    void installJava(int needed, Path archive) throws IOException;

    GameSession start(Start start) throws IOException;
}
