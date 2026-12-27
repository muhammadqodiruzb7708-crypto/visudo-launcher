package dev.visudo.launcher.desktop;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3WindowAdapter;
import dev.visudo.launcher.core.BuildInfo;
import dev.visudo.launcher.core.Launcher;
import dev.visudo.launcher.core.Os;
import dev.visudo.launcher.ui.LauncherApp;
import dev.visudo.launcher.ui.Platform;
import java.nio.file.Files;
import java.nio.file.Path;
import org.lwjgl.glfw.GLFW;

/** Start on Windows, Linux and macOS. */
public final class DesktopMain {
    private DesktopMain() {
    }

    public static void main(String[] args) {
        // Another data folder (a portable copy on a USB stick, tests): -Dvisudo.home=...
        String home = System.getProperty("visudo.home");
        Path root = home == null ? Os.CURRENT.defaultRoot() : Path.of(home);
        // A link from a friend that was clicked in a browser or a messenger.
        String link = args.length > 0 && args[0].startsWith("visudo://") ? args[0] : "";
        Single single = Single.start(root, link);
        if (single == null) {
            // The launcher is open already and has got the link.
            return;
        }
        Path official = Path.of(System.getProperty("visudo.official", Os.CURRENT.officialMinecraft().toString()));
        float hour = Float.parseFloat(System.getProperty("visudo.hour", "-1"));
        // -Dvisudo.touch=true shows the phone's layout, to look at it without a phone.
        boolean touch = Boolean.getBoolean("visudo.touch");
        Platform platform = new Platform() {
            @Override
            public void open(Path path) {
                DesktopMain.open(path);
            }

            private boolean covering;

            @Override
            public void cover(float how) {
                long window = window();
                if (how > 0) {
                    if (!covering) {
                        covering = true;
                        GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_FLOATING, GLFW.GLFW_TRUE);
                    }
                    GLFW.glfwSetWindowOpacity(window, how);
                } else if (covering) {
                    covering = false;
                    GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_FLOATING, GLFW.GLFW_FALSE);
                    GLFW.glfwIconifyWindow(window);
                    GLFW.glfwSetWindowOpacity(window, 1);
                }
            }

            @Override
            public void front() {
                long window = window();
                covering = false;
                GLFW.glfwSetWindowAttrib(window, GLFW.GLFW_FLOATING, GLFW.GLFW_FALSE);
                GLFW.glfwSetWindowOpacity(window, 1);
                GLFW.glfwRestoreWindow(window);
                GLFW.glfwFocusWindow(window);
            }

            @Override
            public boolean touch() {
                return touch;
            }
        };
        LauncherApp app = new LauncherApp(new Launcher(root, official, Os.CURRENT, null), platform, hour);

        if (!link.isEmpty()) {
            app.received(link);
        }
        single.listen(text -> {
            if (!text.isEmpty()) {
                app.received(text);
            }
            Gdx.app.postRunnable(platform::front);
        });
        LinuxDesktop.register();

        Lwjgl3ApplicationConfiguration c = new Lwjgl3ApplicationConfiguration();
        c.setTitle(BuildInfo.NAME);
        c.setWindowIcon("visudo/icon.png");
        c.setWindowedMode(Integer.getInteger("visudo.width", 1280), Integer.getInteger("visudo.height", 760));
        c.setWindowSizeLimits(860, 540, -1, -1);
        c.useVsync(true);
        c.setForegroundFPS(60);
        // The window sleeps while the game or another program is in front.
        c.setIdleFPS(8);
        c.setBackBufferConfig(8, 8, 8, 8, 24, 0, 4);
        c.setWindowListener(new Lwjgl3WindowAdapter() {
            @Override
            public void filesDropped(String[] files) {
                app.filesDropped(files);
            }
        });
        try {
            new Lwjgl3Application(app, c);
        } finally {
            single.close();
        }
    }

    private static long window() {
        return ((Lwjgl3Graphics) Gdx.graphics).getWindow().getWindowHandle();
    }

    private static void open(Path path) {
        Path target = path.toAbsolutePath();
        String[] command = switch (Os.CURRENT.name()) {
            case "windows" -> new String[] {"explorer.exe", target.toString()};
            case "osx" -> new String[] {"open", target.toString()};
            default -> new String[] {"xdg-open", target.toString()};
        };
        try {
            if (Files.exists(target)) {
                new ProcessBuilder(command).start();
            }
        } catch (java.io.IOException e) {
            Gdx.app.error("visudo", "cannot open " + target, e);
        }
    }
}
