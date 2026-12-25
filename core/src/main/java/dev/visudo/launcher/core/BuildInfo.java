package dev.visudo.launcher.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Properties;

/** Values fixed when the launcher is built. */
public final class BuildInfo {
    public static final String NAME = "Visudo Launcher";
    public static final String VERSION;
    public static final String MICROSOFT_CLIENT_ID;
    /** Only in test builds (-Pdemo=true): the game's own demo opens without an account. */
    public static final boolean DEMO;

    static {
        Properties p = new Properties();
        try (InputStream in = BuildInfo.class.getResourceAsStream("/dev/visudo/launcher/launcher.properties")) {
            p.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        VERSION = p.getProperty("version", "dev").trim();
        MICROSOFT_CLIENT_ID = p.getProperty("microsoft.clientId", "").trim();
        DEMO = Boolean.parseBoolean(p.getProperty("demo", "false").trim());
    }

    private BuildInfo() {
    }
}
