package dev.visudo.launcher.core;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Puts our own mod, the flight into the world, into a version, or takes it out again. It comes inside the launcher. */
final class EntryMod {
    private static final String FILE = "visudo-entry.jar";
    /** Before this version the game's camera was built in another way. */
    static final String SINCE = "1.14.4";

    private EntryMod() {
    }

    static void put(Instances.Instance instance, boolean wanted) throws IOException {
        Path file = instance.dir().resolve("mods").resolve(FILE);
        if (!wanted || instance.loader() != Loader.FABRIC && instance.loader() != Loader.QUILT) {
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
    }
}
