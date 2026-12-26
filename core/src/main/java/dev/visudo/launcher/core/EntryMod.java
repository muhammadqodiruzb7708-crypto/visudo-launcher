package dev.visudo.launcher.core;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Puts our own mod into a version: the flight into the world, and the way back from a server, and opening a world to friends. It comes inside the launcher. */
final class EntryMod {
    private static final String FILE = "visudo-entry.jar";
    /** Before this version the game's camera was built in another way. */
    static final String SINCE = "1.14.4";

    private EntryMod() {
    }

    /**
     * @param flight the camera shall fly down into the world
     * @param back the game shall end when the player leaves the server
     * @param lan the game shall open the world to LAN by itself
     * @param pace the game shall write down how fluent it is
     */
    static void put(Instances.Instance instance, boolean flight, boolean back, boolean lan, boolean pace) throws IOException {
        Path file = instance.dir().resolve("mods").resolve(FILE);
        if (!flight && !back && !lan && !pace || instance.loader() != Loader.FABRIC && instance.loader() != Loader.QUILT) {
            Files.deleteIfExists(file);
            return;
        }
        try (InputStream in = EntryMod.class.getResourceAsStream("/dev/visudo/launcher/" + FILE)) {
            if (in == null) {
                throw new FileNotFoundException(FILE);
            }
            Files.createDirectories(file.getParent());
            // Always the one that belongs to this launcher.
            Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
        }
        Files.writeString(instance.dir().resolve("visudo-entry.properties"), "flight=" + flight + "\nback=" + back + "\nlan=" + lan + "\npace=" + pace + "\n");
    }
}
