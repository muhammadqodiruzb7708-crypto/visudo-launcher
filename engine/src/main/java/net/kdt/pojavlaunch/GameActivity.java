package net.kdt.pojavlaunch;

import android.os.Bundle;

import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftLauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import java.util.HashMap;

/** The game screen: the engine's own one, fed by our menu and not by a saved profile. */
public final class GameActivity extends MainActivity {
    private static final String PROFILE = "7b9f0c1e-5d6a-4c1b-9a50-3f1c5e0b7a11";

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
        LauncherPreferences.PREF_BUTTON_ALL_CAPS = false;
        super.onCreate(state);
    }
}
