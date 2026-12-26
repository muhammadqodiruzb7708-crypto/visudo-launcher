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

    /** Some systems hide calls to everybody in the network from apps that do not ask for them. */
    default void lan(boolean listening) {
    }

    /** Physical memory in MB. */
    default int memoryMb() {
        return Os.memoryMb();
    }
}
