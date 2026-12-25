package dev.visudo.launcher.core;

import java.nio.file.Path;

/** A game that has been started. */
public interface GameSession {
    /** The version of the game. */
    String game();

    /** What the game writes while it runs. */
    Path log();

    boolean running();

    void stop();

    /** Null while running and after a normal end; otherwise advice for the player. */
    String problem();

    /** Looks for the usual reasons of a crash in the end of a log. */
    static String advice(Path log) {
        return CrashAdvice.of(log);
    }
}
