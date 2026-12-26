package dev.visudo.launcher.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;

/**
 * Our own part inside the game: the flight into the world, the quick way back, skins, and opening a world to friends.
 * It belongs to the launcher and not to the player's mods, so it lies in the launcher's folder and the mod loader is told
 * where. Fabric and Quilt only.
 */
final class Inside {
    private static final String FILE = "visudo-entry.jar";
    private static final String WISHES = "visudo-entry.properties";
    /** Before this version the game was built in another way. */
    static final String SINCE = "1.14.4";

    private Inside() {
    }

    static boolean fits(Instances.Instance instance) {
        return instance.loader() == Loader.FABRIC || instance.loader() == Loader.QUILT;
    }

    /**
     * Writes down what the launcher wants this time.
     *
     * @return the file the mod loader has to load, or null when there is nothing to do in this version
     */
    static Path put(Path root, Instances.Instance instance, Properties wishes) throws IOException {
        // Up to 0.9.0 it was among the player's mods.
        Files.deleteIfExists(instance.dir().resolve("mods").resolve(FILE));
        Path note = instance.dir().resolve(WISHES);
        if (!fits(instance) || wishes.isEmpty()) {
            Files.deleteIfExists(note);
            return null;
        }
        Path file = root.resolve("parts").resolve(FILE);
        try (InputStream in = Inside.class.getResourceAsStream("/dev/visudo/launcher/" + FILE)) {
            if (in == null) {
                throw new FileNotFoundException(FILE);
            }
            byte[] ours = Http.readAll(in);
            if (!Files.isRegularFile(file) || !java.util.Arrays.equals(Files.readAllBytes(file), ours)) {
                Files.createDirectories(file.getParent());
                Files.write(file, ours);
            }
        }
        try (OutputStream out = Files.newOutputStream(note)) {
            wishes.store(out, null);
        }
        return file;
    }

    /** Tells Java, and through it the mod loader, about files that are not in the "mods" folder. */
    static void load(JsonObject version, List<Path> files) {
        if (files.isEmpty() || !version.has("arguments")) {
            return;
        }
        JsonObject arguments = version.getAsJsonObject("arguments");
        JsonArray jvm = arguments.has("jvm") ? arguments.getAsJsonArray("jvm") : new JsonArray();
        String all = files.stream().map(Path::toString).collect(Collectors.joining(java.io.File.pathSeparator));
        jvm.add("-Dfabric.addMods=" + all);
        jvm.add("-Dloader.addMods=" + all);
        arguments.add("jvm", jvm);
    }
}
