package dev.visudo.launcher.android;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;
import com.google.gson.Gson;
import dev.visudo.launcher.core.Arrival;
import dev.visudo.launcher.core.Sharpness;
import dev.visudo.launcher.core.Tunnel;
import java.io.IOException;
import net.kdt.pojavlaunch.Companion;
import net.kdt.pojavlaunch.Engine;

/**
 * Our part of the game's process: hides the game's own loading screens until the player stands in the world, and
 * keeps the line to friends far away, and finds the sharpness at which the game is fluent. The launcher itself sleeps while the game is in front.
 */
public final class GameCompanion implements Companion {
    /**
     * @param title name of the world or server, or null when the game opens at its own menu
     * @param adapts true when the sharpness of the picture may follow what the phone can do
     * @param tunnel null when nobody far away takes part
     */
    record Note(String title, String version, boolean adapts, Tunnel.Plan tunnel) {
        String json() {
            return new Gson().toJson(this);
        }
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Arrival arrival = new Arrival();
    private Tunnel tunnel;
    /** The game writes this in every version when the player leaves their world. */
    private static final String SAVING = "Stopping singleplayer server as player logged out";
    private volatile Activity screen;
    private volatile boolean gone;
    private boolean covered;

    @Override
    public void opened(Activity screen, String text) {
        this.screen = screen;
        Note note = new Gson().fromJson(text, Note.class);
        if (note.title() != null) {
            new CloudsView(screen, note.title(), note.version(), arrival).show();
        }
        if (note.adapts()) {
            adapt(screen, note.version());
        }
        if (note.tunnel() == null) {
            return;
        }
        try {
            tunnel = new Tunnel(note.tunnel(), code -> main.post(() -> Toast.makeText(screen,
                    note.tunnel().room() != null ? "Xona ochildi, do'stlaringiz kira oladi" : "Olamingiz do'stlarga ochildi. Kod: " + code, Toast.LENGTH_LONG).show()));
        } catch (IOException e) {
            Toast.makeText(screen, "Do'stlar bilan aloqa ochilmadi: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void adapt(Activity screen, String version) {
        SharedPreferences found = screen.getSharedPreferences("visudo-sharpness", Context.MODE_PRIVATE);
        Sharpness sharpness = new Sharpness(Engine.sharpness(), found.getFloat(version, 0));
        Engine.sharpness(screen, sharpness.now());
        arrival.onPace(fps -> main.post(() -> {
            if (Math.abs(Engine.sharpness() - sharpness.now()) > 0.001f) {
                // The player has chosen in the game's own menu, and that counts.
                arrival.onPace(x -> { });
                found.edit().remove(version).apply();
                return;
            }
            if (sharpness.report(fps)) {
                Engine.sharpness(screen, sharpness.now());
                Log.i("visudo", "sharpness " + sharpness.now() + " at " + fps + " fps");
            }
            found.edit().putFloat(version, sharpness.next()).apply();
        }));
    }

    @Override
    public void log(String text) {
        for (String line : text.split("\n")) {
            arrival.read(line);
            gone |= line.contains(SAVING);
        }
        if ((gone || arrival.left()) && !covered && screen != null) {
            // Neither the game's saving screen nor its menu is of any interest now.
            covered = true;
            main.post(() -> new LeavingView(screen).show());
        }
        if (tunnel != null && arrival.port() > 0) {
            tunnel.open(arrival.port());
        }
    }
}
