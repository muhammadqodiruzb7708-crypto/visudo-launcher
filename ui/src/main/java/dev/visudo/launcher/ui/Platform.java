package dev.visudo.launcher.ui;

import java.nio.file.Path;

/** The few things each operating system does in its own way. */
public interface Platform {
    /** Shows a folder or a file in the system's own program. */
    void open(Path path);
}
