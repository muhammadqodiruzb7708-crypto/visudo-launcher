package dev.visudo.launcher.core;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * A world that does not exist yet. The launcher writes only what the game's own "create world" screen decides; the game
 * makes the land from it when the world is opened.
 *
 * @param seed what the player typed, may be empty
 */
public record NewWorld(String name, Mode mode, Difficulty difficulty, Kind kind, String seed, boolean cheats, boolean bonusChest) {
    public enum Mode {
        SURVIVAL("Omon qolish"), CREATIVE("Ijodiy"), HARDCORE("Hardkor");

        private final String title;

        Mode(String title) {
            this.title = title;
        }

        public String title() {
            return title;
        }
    }

    public enum Difficulty {
        PEACEFUL("Tinch", "peaceful"), EASY("Oson", "easy"), NORMAL("O'rtacha", "normal"), HARD("Qiyin", "hard");

        private final String title;
        private final String id;

        Difficulty(String title, String id) {
            this.title = title;
            this.id = id;
        }

        public String title() {
            return title;
        }
    }

    public enum Kind {
        NORMAL("Oddiy"), FLAT("Tekis"), LARGE_BIOMES("Katta biomlar"), AMPLIFIED("Baland tog'lar");

        private final String title;

        Kind(String title) {
            this.title = title;
        }

        public String title() {
            return title;
        }
    }

    /** The first version the launcher can make worlds for: the first that can also be told to open one. */
    static final String FIRST = "1.20";
    /** From this one on the settings of a world lie in files of their own. */
    private static final String SPLIT = "26.1";

    /** The game's demo always plays this one world. */
    static final String DEMO_FOLDER = "Demo_World";
    static final NewWorld DEMO = new NewWorld("Demo World", Mode.SURVIVAL, Difficulty.NORMAL, Kind.NORMAL, "North Carolina", false, true);

    /** The same rule the game has: a number is taken as it is, a word is turned into one, nothing means luck. */
    long seedNumber() {
        String s = seed.strip();
        if (s.isEmpty()) {
            return new Random().nextLong();
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return s.hashCode();
        }
    }

    /** A folder name every system accepts that is still free. */
    static String folder(Path saves, String name) {
        String clean = name.strip().replaceAll("[\\\\/:*?\"<>|.\\p{Cntrl}]", "_");
        if (clean.length() > 60) {
            clean = clean.substring(0, 60).strip();
        }
        if (clean.isEmpty() || clean.matches("(?i)(con|prn|aux|nul|com\\d|lpt\\d)")) {
            clean = "Olam";
        }
        String free = clean;
        for (int i = 2; Files.exists(saves.resolve(free)); i++) {
            free = clean + " (" + i + ")";
        }
        return free;
    }

    /**
     * Writes the world.
     *
     * @param jar the game's own file, which knows the number of its data format
     * @param newer true when the version keeps world settings in files of their own
     */
    void write(Path dir, String game, Path jar, boolean newer) throws IOException {
        int format = dataVersion(jar);
        boolean hardcore = mode == Mode.HARDCORE;
        Difficulty hard = hardcore ? Difficulty.HARD : difficulty;
        Map<String, Object> generation = new LinkedHashMap<>();
        generation.put("seed", seedNumber());
        generation.put(newer ? "generate_structures" : "generate_features", (byte) 1);
        generation.put("bonus_chest", (byte) (bonusChest ? 1 : 0));
        generation.put("dimensions", dimensions());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("LevelName", name.strip());
        data.put("GameType", mode == Mode.CREATIVE ? 1 : 0);
        data.put("allowCommands", (byte) (cheats || mode == Mode.CREATIVE ? 1 : 0));
        data.put("initialized", (byte) 0);
        data.put("version", 19133);
        data.put("DataVersion", format);
        data.put("LastPlayed", System.currentTimeMillis());
        data.put("Time", 0L);
        data.put("Version", Map.of("Id", format, "Name", game, "Series", "main", "Snapshot", (byte) 0));
        data.put("DataPacks", Map.of("Enabled", List.of("vanilla"), "Disabled", List.of()));
        if (newer) {
            data.put("difficulty_settings", Map.of("difficulty", hard.id, "hardcore", (byte) (hardcore ? 1 : 0), "locked", (byte) 0));
            Nbt.write(dir.resolve("data/minecraft/world_gen_settings.dat"), Map.of("data", generation, "DataVersion", format));
        } else {
            data.put("Difficulty", (byte) hard.ordinal());
            data.put("DifficultyLocked", (byte) 0);
            data.put("hardcore", (byte) (hardcore ? 1 : 0));
            data.put("DayTime", 0L);
            data.put("WorldGenSettings", generation);
        }
        // Last, because a folder counts as a world as soon as this file is there.
        Nbt.write(dir.resolve("level.dat"), Map.of("Data", data));
    }

    private Map<String, Object> dimensions() {
        Map<String, Object> all = new LinkedHashMap<>();
        all.put("minecraft:overworld", dimension("minecraft:overworld", kind == Kind.FLAT ? flat()
                : noise(switch (kind) {
                    case LARGE_BIOMES -> "minecraft:large_biomes";
                    case AMPLIFIED -> "minecraft:amplified";
                    default -> "minecraft:overworld";
                }, Map.of("type", "minecraft:multi_noise", "preset", "minecraft:overworld"))));
        all.put("minecraft:the_nether", dimension("minecraft:the_nether",
                noise("minecraft:nether", Map.of("type", "minecraft:multi_noise", "preset", "minecraft:nether"))));
        all.put("minecraft:the_end", dimension("minecraft:the_end", noise("minecraft:end", Map.of("type", "minecraft:the_end"))));
        return all;
    }

    private static Map<String, Object> dimension(String type, Map<String, Object> generator) {
        return Map.of("type", type, "generator", generator);
    }

    private static Map<String, Object> noise(String settings, Map<String, Object> biomes) {
        return Map.of("type", "minecraft:noise", "settings", settings, "biome_source", biomes);
    }

    private static Map<String, Object> flat() {
        return Map.of("type", "minecraft:flat", "settings", Map.of("biome", "minecraft:plains", "lakes", (byte) 0, "features", (byte) 0,
                "structure_overrides", List.of("minecraft:villages", "minecraft:strongholds"),
                "layers", List.of(layer(1, "bedrock"), layer(2, "dirt"), layer(1, "grass_block"))));
    }

    private static Map<String, Object> layer(int height, String block) {
        return Map.of("height", height, "block", "minecraft:" + block);
    }

    static int dataVersion(Path jar) throws IOException {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            ZipEntry e = zip.getEntry("version.json");
            if (e == null) {
                throw new IOException("no version.json in " + jar.getFileName());
            }
            try (Reader in = new InputStreamReader(zip.getInputStream(e), StandardCharsets.UTF_8)) {
                JsonObject o = Json.GSON.fromJson(in, JsonObject.class);
                return (int) Json.num(o, "world_version", 0);
            }
        }
    }

    static boolean supported(Versions versions, String game) {
        return versions.compare(game, FIRST) >= 0;
    }

    static boolean split(Versions versions, String game) {
        return versions.compare(game, SPLIT) >= 0;
    }
}
