package net.kdt.pojavlaunch;

import android.os.Bundle;
import android.system.ErrnoException;
import android.system.Os;

import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftLauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import java.io.File;
import java.util.HashMap;

/** The game screen: the engine's own one, fed by our menu and not by a saved profile. */
public final class GameActivity extends MainActivity {
    private static final String PROFILE = "7b9f0c1e-5d6a-4c1b-9a50-3f1c5e0b7a11";

    /** How long the game gets to put its files away after the world is saved. */
    private static final long CLOSE_MS = 1000;
    /** The layout that the launcher asked for last. */
    private static final String CONTROLS = "visudo.controls";

    @Override
    public void onCreate(Bundle state) {
        GameStart start = GameStart.from(getIntent());
        GameStart.current = start;

        MinecraftProfile profile = new MinecraftProfile();
        profile.name = "Visudo";
        profile.lastVersionId = GameStart.VERSION;
        profile.gameDir = start.dir;
        profile.javaDir = Tools.LAUNCHERPROFILES_RTPREFIX + Engine.runtimeName(start.java);
        profile.pojavRendererName = start.renderer;
        LauncherProfiles.mainProfileJson = new MinecraftLauncherProfiles();
        LauncherProfiles.mainProfileJson.profiles = new HashMap<>();
        LauncherProfiles.mainProfileJson.profiles.put(PROFILE, profile);
        LauncherPreferences.DEFAULT_PREF.edit().putString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, PROFILE).apply();
        if (start.memoryMb > 0) {
            LauncherPreferences.PREF_RAM_ALLOCATION = start.memoryMb;
        }
        if (start.resolution > 0) {
            LauncherPreferences.PREF_SCALE_FACTOR = start.resolution / 100f;
        }
        chooseControls(start.controls);
        LauncherPreferences.PREF_BUTTON_ALL_CAPS = false;
        super.onCreate(state);
        // The menu goes over into the game without the usual jump of one screen over another.
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        accompany(start);
        if (start.endsWithWorld) {
            Logger.addLogListener(new Logger.eventLogListener() {
                private boolean left;

                @Override
                public void onEventLogged(String text) {
                    if (!left && text.contains("Stopping singleplayer server as player logged out")) {
                        left = true;
                        new Thread(GameActivity::closeWhenSaved, "world").start();
                    }
                }
            });
        }
    }

    private void accompany(GameStart start) {
        final Companion companion;
        try {
            companion = (Companion) Class.forName(start.companion).getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        companion.opened(this, start.note);
        Logger.addLogListener(companion::log);
    }

    /** Back to our own menu instead of the game's: the world is saved when the game lets go of its lock file. */
    private static void closeWhenSaved() {
        try {
            do {
                Thread.sleep(400);
            } while (holdsWorld());
            Thread.sleep(CLOSE_MS);
        } catch (InterruptedException e) {
            return;
        }
        Tools.fullyExit();
    }

    /** The game runs inside this process, so its open files are ours. */
    private static boolean holdsWorld() {
        File[] open = new File("/proc/self/fd").listFiles();
        if (open == null) {
            return false;
        }
        for (File f : open) {
            try {
                if (Os.readlink(f.getPath()).endsWith("/session.lock")) {
                    return true;
                }
            } catch (ErrnoException e) {
                // Closed since the list was made.
            }
        }
        return false;
    }

    /** A new choice in the launcher wins; until then a layout that the player picked inside the game stays. */
    private static void chooseControls(String file) {
        if (file.equals(LauncherPreferences.DEFAULT_PREF.getString(CONTROLS, null))) {
            return;
        }
        LauncherPreferences.DEFAULT_PREF.edit().putString(CONTROLS, file).putString("defaultCtrl", file).apply();
        LauncherPreferences.PREF_DEFAULTCTRL_PATH = file;
    }
}
