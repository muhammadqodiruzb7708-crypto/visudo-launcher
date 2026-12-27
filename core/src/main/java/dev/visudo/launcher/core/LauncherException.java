package dev.visudo.launcher.core;

/** A failure with a message that can be shown to the player as it is. */
public class LauncherException extends Exception {
    public LauncherException(String message) {
        super(message);
    }

    public LauncherException(String message, Throwable cause) {
        super(message, cause);
    }
}
