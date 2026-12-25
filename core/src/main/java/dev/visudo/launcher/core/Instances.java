package dev.visudo.launcher.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** One game folder per version, so mods and worlds of different versions never mix. */
public final class Instances {
    /** @param fabric Fabric loader version, or null when the game runs without mods */
    public record Instance(String game, String fabric, Path dir) {
        Path saves() {
            return dir.resolve("saves");
        }
    }

    private static final class Saved {
        String game;
        String fabric;
    }

    private final Path root;

    Instances(Path root) {
        this.root = root;
    }

    Instance get(String game) throws IOException {
        Path dir = FileTools.inside(root, FileTools.fileName(game));
        Saved saved = Json.load(dir.resolve("instance.json"), Saved.class, new Saved());
        if (saved.game == null) {
            saved.game = game;
            Files.createDirectories(dir);
            Json.save(dir.resolve("instance.json"), saved);
        }
        return new Instance(game, saved.fabric, dir);
    }

    Instance withFabric(Instance instance, String loader) throws IOException {
        Saved saved = new Saved();
        saved.game = instance.game();
        saved.fabric = loader;
        Json.save(instance.dir().resolve("instance.json"), saved);
        return new Instance(instance.game(), loader, instance.dir());
    }

    List<Instance> all() throws IOException {
        List<Instance> out = new ArrayList<>();
        if (Files.isDirectory(root)) {
            try (Stream<Path> dirs = Files.list(root)) {
                for (Path dir : dirs.filter(d -> Files.isRegularFile(d.resolve("instance.json"))).sorted().toList()) {
                    Saved saved = Json.load(dir.resolve("instance.json"), Saved.class, new Saved());
                    if (saved.game != null) {
                        out.add(new Instance(saved.game, saved.fabric, dir));
                    }
                }
            }
        }
        return out;
    }
}
