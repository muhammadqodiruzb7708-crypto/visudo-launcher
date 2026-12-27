package dev.visudo.launcher.desktop;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * An AppImage is one file that nobody installs. So that it still appears in the menu of programs, and links of friends
 * open it, it writes the two small files itself that a package would have brought.
 */
final class LinuxDesktop {
    private static final String NAME = "visudo-launcher.desktop";

    private LinuxDesktop() {
    }

    static void register() {
        String image = System.getenv("APPIMAGE");
        if (image == null || !Files.isRegularFile(Path.of(image))) {
            return;
        }
        Thread t = new Thread(() -> {
            try {
                write(Path.of(image));
            } catch (IOException e) {
                // The program works without them.
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "desktop");
        t.setDaemon(true);
        t.start();
    }

    private static void write(Path image) throws IOException, InterruptedException {
        String given = System.getenv("XDG_DATA_HOME");
        Path share = given != null && Path.of(given).isAbsolute() ? Path.of(given) : Path.of(System.getProperty("user.home"), ".local", "share");
        Path icon = share.resolve("icons/hicolor/256x256/apps/visudo-launcher.png");
        Path entry = share.resolve("applications").resolve(NAME);
        String text = """
                [Desktop Entry]
                Type=Application
                Name=Visudo Launcher
                Comment=Bepul Minecraft: Java Edition launcheri
                Exec=%s %%u
                Icon=visudo-launcher
                Categories=Game;
                MimeType=x-scheme-handler/visudo;
                StartupWMClass=Visudo Launcher
                Terminal=false
                """.formatted(quoted(image.toString()));
        if (Files.isRegularFile(entry) && Files.readString(entry).equals(text) && Files.isRegularFile(icon)) {
            return;
        }
        Files.createDirectories(icon.getParent());
        Files.createDirectories(entry.getParent());
        try (InputStream in = LinuxDesktop.class.getResourceAsStream("/visudo/icon.png")) {
            if (in != null) {
                Files.write(icon, in.readAllBytes());
            }
        }
        Files.writeString(entry, text);
        run("xdg-mime", "default", NAME, "x-scheme-handler/visudo");
        run("update-desktop-database", entry.getParent().toString());
    }

    /** The way a path with spaces or signs is written in such a file. */
    static String quoted(String path) {
        return '"' + path.replace("\\", "\\\\\\\\").replace("\"", "\\\\\"").replace("`", "\\\\`").replace("$", "\\\\$").replace("%", "%%") + '"';
    }

    private static void run(String... command) throws InterruptedException {
        try {
            Process p = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if (!p.waitFor(10, TimeUnit.SECONDS)) {
                p.destroy();
            }
        } catch (IOException e) {
            // Not every desktop has these programs.
        }
    }
}
