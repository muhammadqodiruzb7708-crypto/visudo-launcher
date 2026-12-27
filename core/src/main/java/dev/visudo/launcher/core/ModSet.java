package dev.visudo.launcher.core;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A set of mods as a line of text that friends send to each other. It only names projects on Modrinth; the files, their
 * names and their hashes come from there, never from the friend.
 *
 * @param version version of the game
 * @param projects Modrinth project ids
 */
public record ModSet(String version, Loader loader, List<String> projects) {
    /** More than anybody has installed by hand; a longer line is not from us. */
    private static final int MOST = 400;
    private static final Pattern LINE = Pattern.compile(
            "(?:visudo://set/|/set#)([A-Za-z0-9._%-]{1,60})/([a-z]{1,12})/([A-Za-z0-9]{8}(?:\\.[A-Za-z0-9]{8})*)");

    /**
     * @param names those that are left out, because they are not from Modrinth
     * @param text a whole message, ready to be sent
     */
    public record Letter(String text, int count, List<String> names) {
    }

    /**
     * What is in a set for this device.
     *
     * @param unfit names of what does not work here or is gone
     * @param aside the loader whose mods would have to make way, or null
     */
    public record Offer(ModSet set, List<Item> items, List<String> unfit, Loader aside) {
    }

    public record Item(String id, String title, Modrinth.Kind kind) {
    }

    /** @param page address of the page that opens links, or null */
    String link(String page) {
        String rest = Http.encode(version).replace("+", "%20") + "/" + loader.id + "/" + String.join(".", projects);
        // After the # nothing is sent to the server: it never learns who plays with what.
        return page == null ? "visudo://set/" + rest : page + "#" + rest;
    }

    /** Finds a set anywhere in a message. */
    public static ModSet read(String text) throws LauncherException {
        Matcher m = LINE.matcher(text);
        if (!m.find()) {
            throw new LauncherException("Bu matnda modlar to'plami yo'q. Do'stingiz yuborgan xabarni to'liq nusxalang.");
        }
        String version;
        try {
            version = URLDecoder.decode(m.group(1), StandardCharsets.UTF_8.name());
        } catch (java.io.UnsupportedEncodingException | IllegalArgumentException e) {
            throw new LauncherException("To'plam havolasi buzilgan.");
        }
        Loader loader = Loader.of(m.group(2));
        List<String> projects = List.of(m.group(3).split("\\.")).stream().distinct().toList();
        if (!loader.id.equals(m.group(2)) || projects.size() > MOST) {
            throw new LauncherException("To'plam havolasi buzilgan yoki yangiroq launcherda yaratilgan.");
        }
        return new ModSet(version, loader, projects);
    }

    public static boolean isIn(String text) {
        return text != null && LINE.matcher(text).find();
    }
}
