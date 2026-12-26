package net.kdt.pojavlaunch;

import android.app.Activity;

/** Something of the launcher that lives next to the game, in the game's own process. */
public interface Companion {
    /**
     * The game screen is there; the game itself is about to start.
     *
     * @param note what the launcher wrote down for it
     */
    void opened(Activity screen, String note);

    /** A line, or several, of the game's log. Not called on the screen's own thread. */
    void log(String text);
}
