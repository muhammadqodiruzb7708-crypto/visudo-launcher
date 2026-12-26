package dev.visudo.launcher.core;

import java.nio.file.Path;

/** A game that has been started. */
public interface GameSession {
    /** The version of the game. */
    String game();

    /** What the game writes while it runs. */
    Path log();

    boolean running();

    /** True when the player has left and the game only saves and ends behind the scenes. */
    default boolean leaving() {
        return false;
    }

    /** How far the game has come on its way into the world; null where it opens over the launcher and shows that itself. */
    default Arrival arrival() {
        return null;
    }

    /** False for a game that stops at its own menu instead of going on into a world or a server. */
    default boolean direct() {
        return true;
    }

    void stop();

    /** Null while running and after a normal end; otherwise advice for the player. */
    String problem();

    /** Looks for the usual reasons of a crash in the end of a log. */
    static String advice(Path log) {
        return CrashAdvice.of(log);
    }
}
