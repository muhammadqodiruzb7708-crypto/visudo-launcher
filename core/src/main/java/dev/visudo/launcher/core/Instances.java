package dev.visudo.launcher.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** One game folder per version, so mods and worlds of different versions never mix. */
public final class Instances {
    /** @param loaderVersion version of the mod loader, or null when there is none */
    public record Instance(String game, Loader loader, String loaderVersion, Path dir) {
        Path saves() {
            return dir.resolve("saves");
        }
    }

    private static final class Saved {
        String game;
        String loader;
        String loaderVersion;
        /** Written by launcher 0.1.0, which only knew Fabric. */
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
        return instance(saved, dir);
    }

    private static Instance instance(Saved saved, Path dir) {
        if (saved.loader == null && saved.fabric != null) {
            return new Instance(saved.game, Loader.FABRIC, saved.fabric, dir);
        }
        Loader loader = saved.loader == null || saved.loaderVersion == null ? Loader.NONE : Loader.of(saved.loader);
        return new Instance(saved.game, loader, loader == Loader.NONE ? null : saved.loaderVersion, dir);
    }

    /**
     * Switches the mod loader. Mods of one loader do not work with another, so each keeps its own folder: the
     * mods in use are put aside and come back when the player returns to their loader.
     */
    Instance withLoader(Instance old, Loader loader, String loaderVersion) throws IOException {
        if (loader != old.loader()) {
            Path mods = old.dir().resolve("mods");
            Path aside = old.dir().resolve(parkedMods(old.loader()));
            Path next = old.dir().resolve(parkedMods(loader));
            if (Files.isDirectory(mods)) {
                Files.move(mods, aside);
            }
            if (Files.isDirectory(next)) {
                Files.move(next, mods);
            }
        }
        Saved saved = new Saved();
        saved.game = old.game();
        saved.loader = loader.id;
        saved.loaderVersion = loaderVersion;
        Json.save(old.dir().resolve("instance.json"), saved);
        return new Instance(old.game(), loader, loaderVersion, old.dir());
    }

    static String parkedMods(Loader loader) {
        return "mods-" + loader.id;
    }

    List<Instance> all() throws IOException {
        List<Instance> out = new ArrayList<>();
        if (Files.isDirectory(root)) {
            try (Stream<Path> dirs = Files.list(root)) {
                for (Path dir : dirs.filter(d -> Files.isRegularFile(d.resolve("instance.json"))).sorted().toList()) {
                    Saved saved = Json.load(dir.resolve("instance.json"), Saved.class, new Saved());
                    if (saved.game != null) {
                        out.add(instance(saved, dir));
                    }
                }
            }
        }
        return out;
    }
}
