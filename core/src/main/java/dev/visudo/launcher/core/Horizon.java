package dev.visudo.launcher.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lets the player see up to 256 chunks far. The work is done by Distant Horizons, an open mod that draws far land with
 * fewer and larger blocks; the launcher installs it, sets the distance, and keeps the game's own costly distance small.
 */
final class Horizon {
    static final String PROJECT = "uCdwusMi";
    static final String TITLE = "Distant Horizons";
    /** Choices in chunks; 0 = off. */
    static final int[] CHOICES = {0, 64, 128, 256};
    /** Further away the game's own way of drawing costs more than it shows: from there on the mod takes over. */
    private static final int NEAR = 8;

    private Horizon() {
    }

    /** Written by us once the mod was added by us: only then turning it off removes it. */
    private static Path mark(Path gameDir) {
        return gameDir.resolve("visudo-horizon.txt");
    }

    static boolean ours(Path gameDir) {
        return Files.isRegularFile(mark(gameDir));
    }

    static boolean installed(Instances.Instance instance) {
        return Modrinth.installed(instance).stream().anyMatch(i -> i.projectId().equals(PROJECT));
    }

    /** Sets the distance after every new choice; what the player changes in the game afterwards stays. */
    static void apply(Path gameDir, int chunks) throws IOException {
        String now = Integer.toString(chunks);
        if (ours(gameDir) && Files.readString(mark(gameDir)).strip().equals(now)) {
            return;
        }
        Path file = gameDir.resolve("config/DistantHorizons.toml");
        // Large distances with every single block would need more memory than most have.
        Map<String, String> wanted = Map.of("lodChunkRenderDistanceRadius", now,
                "maxHorizontalResolution", chunks > 128 ? "\"TWO_BLOCKS\"" : "\"BLOCK\"", "verticalQuality", "\"LOW\"");
        if (Files.isRegularFile(file)) {
            String text = Files.readString(file);
            for (Map.Entry<String, String> e : wanted.entrySet()) {
                text = Pattern.compile("(?m)^(\\s*" + e.getKey() + "\\s*=\\s*).*$").matcher(text).replaceAll("$1" + Matcher.quoteReplacement(e.getValue()));
            }
            Files.writeString(file, text);
        } else {
            Files.createDirectories(file.getParent());
            StringBuilder text = new StringBuilder("[client.advanced.autoUpdater]\nenableAutoUpdater = false\n\n[client.advanced.graphics.quality]\n");
            wanted.forEach((k, v) -> text.append(k).append(" = ").append(v).append('\n'));
            // It would greet the player with a page of advice in the chat, in every world.
            text.append("\n[common.logging.warning]\n");
            for (String talk : List.of("showHighVanillaRenderDistanceWarning", "showGarbageCollectorWarning", "showReplayWarningOnStartup")) {
                text.append(talk).append(" = false\n");
            }
            Files.writeString(file, text.toString());
        }
        near(gameDir.resolve("options.txt"));
        Files.writeString(mark(gameDir), now);
    }

    private static void near(Path options) throws IOException {
        List<String> lines = Files.isRegularFile(options) ? new ArrayList<>(Files.readAllLines(options)) : new ArrayList<>();
        int before = lines.stream().filter(l -> l.matches("renderDistance:\\d{1,3}")).mapToInt(l -> Integer.parseInt(l.substring(l.indexOf(':') + 1))).findFirst().orElse(NEAR + 1);
        if (before <= NEAR) {
            return;
        }
        lines.removeIf(l -> l.startsWith("renderDistance:") || l.startsWith("graphicsPreset:"));
        lines.add("renderDistance:" + NEAR);
        // Since 1.21.11 a ready preset would bring its own distance back at every start.
        lines.add("graphicsPreset:\"custom\"");
        Files.write(options, lines);
    }

    /** Takes the mod away again if it was ours. */
    static void remove(Instances.Instance instance) throws IOException {
        for (Modrinth.Installed i : Modrinth.installed(instance)) {
            if (i.projectId().equals(PROJECT)) {
                Modrinth.remove(instance, i);
            }
        }
        Files.deleteIfExists(mark(instance.dir()));
    }
}
