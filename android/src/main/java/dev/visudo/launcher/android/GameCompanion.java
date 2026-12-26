package dev.visudo.launcher.android;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import com.google.gson.Gson;
import dev.visudo.launcher.core.Arrival;
import dev.visudo.launcher.core.Tunnel;
import java.io.IOException;
import net.kdt.pojavlaunch.Companion;

/**
 * Our part of the game's process: hides the game's own loading screens until the player stands in the world, and
 * keeps the line to friends far away. The launcher itself sleeps while the game is in front.
 */
public final class GameCompanion implements Companion {
    /**
     * @param title name of the world or server, or null when the game opens at its own menu
     * @param tunnel null when nobody far away takes part
     */
    record Note(String title, String version, Tunnel.Plan tunnel) {
        String json() {
            return new Gson().toJson(this);
        }
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Arrival arrival = new Arrival();
    private Tunnel tunnel;

    @Override
    public void opened(Activity screen, String text) {
        Note note = new Gson().fromJson(text, Note.class);
        if (note.title() != null) {
            new CloudsView(screen, note.title(), note.version(), arrival).show();
        }
        if (note.tunnel() == null) {
            return;
        }
        try {
            tunnel = new Tunnel(note.tunnel(), code -> main.post(() -> Toast.makeText(screen,
                    "Olamingiz do'stlarga ochildi. Kod: " + code, Toast.LENGTH_LONG).show()));
        } catch (IOException e) {
            Toast.makeText(screen, "Do'stlar bilan aloqa ochilmadi: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void log(String text) {
        for (String line : text.split("\n")) {
            arrival.read(line);
        }
        if (tunnel != null && arrival.port() > 0) {
            tunnel.open(arrival.port());
        }
    }
}
