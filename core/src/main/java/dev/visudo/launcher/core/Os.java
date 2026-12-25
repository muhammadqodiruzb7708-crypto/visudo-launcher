package dev.visudo.launcher.core;

import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.util.Locale;

/** What the computer is, in the words Mojang's files use. */
public record Os(String name, String arch, String version) {
    public static final Os CURRENT = new Os(
            nameOf(System.getProperty("os.name", "")),
            archOf(System.getProperty("os.arch", "")),
            System.getProperty("os.version", ""));

    static String nameOf(String raw) {
        String s = raw.toLowerCase(Locale.ROOT);
        if (s.contains("win")) {
            return "windows";
        }
        return s.contains("mac") || s.contains("darwin") ? "osx" : "linux";
    }

    public static String archOf(String raw) {
        String s = raw.toLowerCase(Locale.ROOT);
        if (s.equals("aarch64") || s.equals("arm64")) {
            return "arm64";
        }
        return s.contains("64") ? "x64" : "x86";
    }

    public boolean windows() {
        return name.equals("windows");
    }

    /** Key of this system in Mojang's list of Java runtimes. */
    String runtimeKey() {
        return switch (name) {
            case "windows" -> "windows-" + arch;
            case "osx" -> arch.equals("arm64") ? "mac-os-arm64" : "mac-os";
            default -> arch.equals("x86") ? "linux-i386" : arch.equals("arm64") ? "linux-arm64" : "linux";
        };
    }

    /** Where the launcher keeps its files unless the player chose another folder. */
    public Path defaultRoot() {
        return dataFolder("VisudoLauncher", "visudo-launcher");
    }

    /** The folder of the official launcher; read only for us. */
    public Path officialMinecraft() {
        return name.equals("linux") ? home().resolve(".minecraft")
                : name.equals("osx") ? home().resolve("Library/Application Support/minecraft")
                : dataFolder(".minecraft", ".minecraft");
    }

    private Path dataFolder(String desktopName, String linuxName) {
        switch (name) {
            case "windows" -> {
                String appData = System.getenv("APPDATA");
                Path base = appData == null || appData.isBlank() ? home().resolve("AppData/Roaming") : Path.of(appData);
                return base.resolve(desktopName);
            }
            case "osx" -> {
                return home().resolve("Library/Application Support").resolve(desktopName);
            }
            default -> {
                String xdg = System.getenv("XDG_DATA_HOME");
                Path base = xdg == null || xdg.isBlank() ? home().resolve(".local/share") : Path.of(xdg);
                return base.resolve(linuxName);
            }
        }
    }

    private static Path home() {
        return Path.of(System.getProperty("user.home", "."));
    }

    /** Physical memory in MB, or 4096 when the Java runtime does not tell. */
    public static int memoryMb() {
        try {
            if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean bean) {
                return (int) (bean.getTotalMemorySize() / (1024 * 1024));
            }
        } catch (LinkageError ignored) {
            // A runtime without the management module.
        }
        return 4096;
    }
}
