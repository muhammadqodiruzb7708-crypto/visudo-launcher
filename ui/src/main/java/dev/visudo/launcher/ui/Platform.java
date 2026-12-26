package dev.visudo.launcher.ui;

import dev.visudo.launcher.core.Os;
import java.nio.file.Path;
import java.util.function.Consumer;

/** The few things each operating system does in its own way. */
public interface Platform {
    /** Shows a folder or a file in the system's own program; on a phone it is handed to an app the player picks. */
    void open(Path path);

    /** True on phones and tablets: bigger controls, and nothing that needs a file manager or a mouse. */
    default boolean touch() {
        return false;
    }

    /** Lets the player pick a file. Only asked for where {@link #touch} is true: elsewhere files are dropped on the window. */
    default void pick(Consumer<Path> picked) {
    }

    /** Hands a text to another app, such as a messenger. False where there is no such thing. */
    default boolean share(String text) {
        return false;
    }

    /** Where our own sound goes. */
    default Speaker speaker(int rate) {
        return Speaker.usual(rate);
    }

    /** True while the player listens to something of their own beside us. Asked from another thread, while we play. */
    default boolean playsMusic() {
        return false;
    }

    /** Some systems hide calls to everybody in the network from apps that do not ask for them. */
    default void lan(boolean listening) {
    }

    /**
     * On a computer the game opens in a window of its own. While it loads we lie over it, then we fade away.
     *
     * @param how 1 = cover it, down to 0 = gone
     */
    default void cover(float how) {
    }

    /** The game is over: back in front of the player. */
    default void front() {
    }

    /** Physical memory in MB. */
    default int memoryMb() {
        return Os.memoryMb();
    }
}
