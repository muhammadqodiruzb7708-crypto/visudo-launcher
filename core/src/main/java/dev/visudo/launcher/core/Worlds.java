package dev.visudo.launcher.core;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** Finds saved worlds and moves them between versions without ever touching the original. */
public final class Worlds {
    private static final String ORIGIN = "visudo-origin.txt";

    /**
     * @param version the version that saved the world last, or null for worlds older than 1.9
     * @param instance the version folder it lives in, or null for a world of the official launcher
     * @param mode 0 survival, 1 creative, 2 adventure, 3 spectator
     */
    public record World(Path dir, String name, String version, String instance, long lastPlayed, int mode, boolean hardcore) {
        public Path icon() {
            return dir.resolve("icon.png");
        }

        public boolean external() {
            return instance == null;
        }
    }

    private Worlds() {
    }

    static List<World> list(List<Instances.Instance> instances, Path official, Protocols protocols) throws IOException {
        List<World> out = new ArrayList<>();
        Set<String> imported = new HashSet<>();
        for (Instances.Instance i : instances) {
            for (Path dir : folders(i.saves())) {
                add(out, dir, i.game(), protocols);
                Path origin = dir.resolve(ORIGIN);
                if (Files.isRegularFile(origin)) {
                    imported.add(Files.readString(origin).strip());
                }
            }
        }
        for (Path dir : folders(official.resolve("saves"))) {
            if (!imported.contains(dir.toAbsolutePath().toString())) {
                add(out, dir, null, protocols);
            }
        }
        out.sort(Comparator.comparingLong(World::lastPlayed).reversed());
        return out;
    }

    private static List<Path> folders(Path saves) throws IOException {
        if (!Files.isDirectory(saves)) {
            return List.of();
        }
        try (Stream<Path> dirs = Files.list(saves)) {
            // The world of a room is only opened through its room: otherwise it would go two ways.
            return dirs.filter(d -> !d.getFileName().toString().startsWith(Rooms.FOLDER) && Files.isRegularFile(d.resolve("level.dat"))).toList();
        }
    }

    private static void add(List<World> out, Path dir, String instance, Protocols protocols) {
        try {
            out.add(read(dir, instance, protocols));
        } catch (IOException | RuntimeException e) {
            // A damaged world must not hide the others; it is shown with its folder name and no version.
            out.add(new World(dir, dir.getFileName().toString(), null, instance, 0, 0, false));
        }
    }

    static World read(Path dir, String instance, Protocols protocols) throws IOException {
        Map<String, Object> data;
        try (InputStream in = Files.newInputStream(dir.resolve("level.dat"))) {
            data = Nbt.map(Nbt.read(in), "Data");
        }
        Map<String, Object> versionTag = Nbt.map(data, "Version");
        long format = Nbt.number(data, "DataVersion", Nbt.number(versionTag, "Id", 0));
        String version = protocols.byData(format);
        if (version == null) {
            version = Nbt.text(versionTag, "Name", null);
        }
        return new World(dir, Nbt.text(data, "LevelName", dir.getFileName().toString()), version, instance,
                Nbt.number(data, "LastPlayed", 0), (int) Nbt.number(data, "GameType", 0),
                Nbt.number(data, "hardcore", 0) != 0);
    }

    /** Copies a world into another version's folder and returns the name of the new folder. */
    static String copyInto(World world, Instances.Instance target, Progress progress) throws IOException {
        Files.createDirectories(target.saves());
        String base = world.dir().getFileName().toString();
        String name = base;
        for (int i = 2; Files.exists(target.saves().resolve(name)); i++) {
            name = base + " (" + i + ")";
        }
        Path done = target.saves().resolve(name);
        Path part = target.dir().resolve("visudo-copy.part");
        FileTools.deleteTree(part);
        progress.stage("Dunyo nusxalanmoqda", FileTools.treeSize(world.dir()));
        try {
            FileTools.copyTree(world.dir(), part, progress);
            if (world.external()) {
                Files.writeString(part.resolve(ORIGIN), world.dir().toAbsolutePath().toString());
            }
            Files.move(part, done);
        } finally {
            FileTools.deleteTree(part);
        }
        return name;
    }
}
