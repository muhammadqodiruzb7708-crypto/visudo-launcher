package dev.visudo.launcher.core;

/** Our server has said no; the text is meant for the player. */
final class Refused extends LauncherException {
    private static final long serialVersionUID = 1L;

    private final int status;

    Refused(int status, String text) {
        super(text);
        this.status = status;
    }

    /** True when the server does not know this player's key. */
    boolean unknown() {
        return status == 401;
    }

    /** True when the room has gone on without this player, is gone, or has become too large to keep. */
    boolean forGood() {
        return status == 404 || status == 409 || status == 413;
    }
}
