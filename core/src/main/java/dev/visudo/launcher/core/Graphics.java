package dev.visudo.launcher.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Ready sets of the game's own video settings, for speed or for looks. */
public enum Graphics {
    KEEP("O'zim sozlayman", 0, 0, 0, null),
    FASTEST("Eng tez", 6, 5, 0, "\"false\""),
    BALANCED("O'rtacha", 10, 8, 2, "\"fast\""),
    BEAUTIFUL("Chiroyli", 16, 10, 4, "\"true\"");

    private final String title;
    private final int distance;
    private final int simulation;
    private final int mipmap;
    private final String clouds;

    Graphics(String title, int distance, int simulation, int mipmap, String clouds) {
        this.title = title;
        this.distance = distance;
        this.simulation = simulation;
        this.mipmap = mipmap;
        this.clouds = clouds;
    }

    public String title() {
        return title;
    }

    /**
     * Writes the set into the options of a version, once after every new choice, so that what the player changes inside
     * the game afterwards stays. Names the version does not know are skipped by the game.
     */
    void apply(Path gameDir) throws IOException {
        Path mark = gameDir.resolve("visudo-graphics.txt");
        String last = Files.isRegularFile(mark) ? Files.readString(mark).strip() : KEEP.name();
        if (last.equals(name())) {
            return;
        }
        Files.createDirectories(gameDir);
        if (this != KEEP) {
            Path file = gameDir.resolve("options.txt");
            List<String> lines = Files.isRegularFile(file) ? new ArrayList<>(Files.readAllLines(file)) : new ArrayList<>();
            Map<String, String> wanted = options();
            lines.removeIf(l -> wanted.containsKey(l.split(":", 2)[0]));
            wanted.forEach((k, v) -> lines.add(k + ":" + v));
            Files.write(file, lines);
        }
        Files.writeString(mark, name());
    }

    private Map<String, String> options() {
        boolean pretty = this == BEAUTIFUL;
        Map<String, String> v = new LinkedHashMap<>();
        v.put("renderDistance", Integer.toString(distance));
        v.put("simulationDistance", Integer.toString(simulation));
        v.put("mipmapLevels", Integer.toString(mipmap));
        v.put("graphicsMode", pretty ? "1" : "0");
        v.put("fancyGraphics", Boolean.toString(pretty));
        v.put("graphicsPreset", "\"custom\"");
        v.put("cutoutLeaves", Boolean.toString(pretty));
        v.put("improvedTransparency", "false");
        v.put("renderClouds", clouds);
        v.put("entityShadows", Boolean.toString(pretty));
        v.put("particles", this == FASTEST ? "2" : pretty ? "0" : "1");
        v.put("biomeBlendRadius", pretty ? "2" : this == FASTEST ? "0" : "1");
        v.put("ao", this == FASTEST ? "false" : "true");
        v.put("entityDistanceScaling", this == FASTEST ? "0.5" : pretty ? "1.0" : "0.75");
        v.put("weatherRadius", this == FASTEST ? "3" : pretty ? "10" : "5");
        v.put("vignette", Boolean.toString(pretty));
        v.put("chunkSectionFadeInTime", this == FASTEST ? "0.0" : "0.75");
        v.put("prioritizeChunkUpdates", "0");
        v.put("enableVsync", "false");
        v.put("maxFps", "260");
        return v;
    }
}
