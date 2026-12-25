package dev.visudo.launcher.android;

import android.os.Build;
import android.os.Bundle;
import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;
import dev.visudo.launcher.core.Launcher;
import dev.visudo.launcher.core.Os;
import dev.visudo.launcher.ui.LauncherApp;
import dev.visudo.launcher.ui.Platform;
import java.nio.file.Path;

/** Start on phones and tablets. Shows the same menu; the game itself does not run here yet. */
public final class AndroidMain extends AndroidApplication {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Path root = getFilesDir().toPath().resolve("launcher");
        Os os = new Os("android", Build.SUPPORTED_ABIS[0], Build.VERSION.RELEASE);
        Launcher launcher = new Launcher(root, root.resolve("official"), os);

        AndroidApplicationConfiguration c = new AndroidApplicationConfiguration();
        c.depth = 24;
        // Smoothed edges would read a little past each block picture and leave dark specks on the ground.
        c.numSamples = 0;
        c.useImmersiveMode = true;
        c.useAccelerometer = false;
        c.useCompass = false;
        initialize(new LauncherApp(launcher, new Phone(), -1), c);
    }

    private static final class Phone implements Platform {
        @Override
        public void open(Path path) {
            // The files are private to the app: there is no program to show them with.
        }

        @Override
        public boolean touch() {
            return true;
        }
    }
}
