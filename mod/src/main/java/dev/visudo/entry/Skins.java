package dev.visudo.entry;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dresses the players in their Visudo skins: this player from a file the launcher has put there, so without any
 * internet, the others from the Visudo server, and from what was seen earlier when that cannot be reached. Everybody
 * else keeps the skin the game has for them. How the clothes are put on differs from version to version, see
 * {@link Wardrobe}.
 */
final class Skins {
    /** A picture of 64 by 64 dots, and whether the arms are thin. */
    static final class Skin {
        final byte[] picture;
        final boolean slim;

        Skin(byte[] picture, boolean slim) {
            this.picture = picture;
            this.slim = slim;
        }
    }

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern ANSWER = Pattern.compile("\"(default|slim)\"\\s*:\\s*\"([0-9a-f]{64})\"");
    private static final int LARGEST = 64 * 1024;
    private static final int PATIENCE_MS = 6000;
    /** Four times a second is soon enough for somebody who has just come. */
    private static final int EVERY = 5;

    private static final Skin NONE = new Skin(new byte[0], false);

    private static boolean over = !Wishes.SKINS;
    private static int ticks;
    private static Wardrobe wardrobe;
    /** What is known about each name; {@link #NONE} while it is asked for and when there is nothing. */
    private static final Map<String, Skin> KNOWN = new ConcurrentHashMap<>();
    private static final Map<String, Object> SEWN = new HashMap<>();
    private static ExecutorService messenger;

    private Skins() {
    }

    static void tick(Object minecraft) {
        if (over || ++ticks % EVERY != 0) {
            return;
        }
        try {
            if (wardrobe == null) {
                wardrobe = new Wardrobe(minecraft);
            }
            Collection<?> players = wardrobe.players();
            if (players.isEmpty()) {
                return;
            }
            for (Object player : players) {
                dress(player, wardrobe.name(player));
            }
        } catch (ReflectiveOperationException | RuntimeException | IOException | LinkageError e) {
            // A version that is built differently: everybody keeps the usual skin.
            over = true;
            System.out.println("[Visudo] no skins in this version: " + e);
        }
    }

    private static void dress(Object player, String name) throws ReflectiveOperationException, IOException {
        if (name == null || !NAME.matcher(name).matches()) {
            return;
        }
        Skin skin = KNOWN.get(name);
        if (skin == null) {
            KNOWN.put(name, NONE);
            ask(name);
        } else if (skin != NONE) {
            Object sewn = SEWN.get(name);
            if (sewn == null) {
                sewn = wardrobe.sew(name, skin);
                SEWN.put(name, sewn);
                System.out.println("[Visudo] skin of " + name);
            }
            wardrobe.wear(player, sewn, skin.slim);
        }
    }

    private static void ask(final String name) {
        if (messenger == null) {
            messenger = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "visudo-skins");
                t.setDaemon(true);
                return t;
            });
        }
        messenger.execute(() -> {
            Skin found = name.equals(Wishes.PLAYER) ? own() : null;
            if (found == null && Wishes.SERVER != null) {
                found = fromServer(name);
            }
            if (found != null) {
                KNOWN.put(name, found);
            }
        });
    }

    private static Skin own() {
        try {
            return Wishes.SKIN == null ? null : checked(Files.readAllBytes(new File(Wishes.SKIN).toPath()), Wishes.SLIM);
        } catch (IOException e) {
            System.out.println("[Visudo] own skin: " + e);
            return null;
        }
    }

    private static Skin fromServer(String name) {
        Path card = Wishes.CACHE == null ? null : new File(Wishes.CACHE, name + ".txt").toPath();
        String answer = null;
        try {
            answer = new String(get(Wishes.SERVER + name + ".json"), StandardCharsets.UTF_8);
            keep(card, answer.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            // No internet: whoever was met before still has their skin.
            answer = read(card);
        }
        Matcher m = answer == null ? null : ANSWER.matcher(answer);
        if (m == null || !m.find()) {
            return null;
        }
        String hash = m.group(2);
        boolean slim = m.group(1).equals("slim");
        Path file = Wishes.CACHE == null ? null : new File(Wishes.CACHE, hash + ".png").toPath();
        try {
            if (file != null && Files.isRegularFile(file)) {
                return checked(Files.readAllBytes(file), slim);
            }
            byte[] picture = get(Wishes.SERVER + "textures/" + hash);
            Skin skin = checked(picture, slim);
            if (skin != null) {
                keep(file, picture);
            }
            return skin;
        } catch (IOException e) {
            return null;
        }
    }

    private static String read(Path file) {
        try {
            return file == null || !Files.isRegularFile(file) ? null : new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    private static void keep(Path file, byte[] data) {
        if (file != null) {
            try {
                Files.createDirectories(file.getParent());
                Files.write(file, data);
            } catch (IOException e) {
                System.out.println("[Visudo] " + e);
            }
        }
    }

    /** The picture comes from somebody else: only a PNG of exactly the usual size gets into the game. */
    static Skin checked(byte[] p, boolean slim) {
        boolean good = p.length > 33 && p.length <= LARGEST && (p[0] & 255) == 0x89 && p[1] == 'P' && p[2] == 'N' && p[3] == 'G'
                && number(p, 16) == 64 && number(p, 20) == 64;
        return good ? new Skin(p, slim) : null;
    }

    private static int number(byte[] b, int at) {
        return (b[at] & 255) << 24 | (b[at + 1] & 255) << 16 | (b[at + 2] & 255) << 8 | b[at + 3] & 255;
    }

    private static byte[] get(String address) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(PATIENCE_MS);
        c.setReadTimeout(PATIENCE_MS);
        c.setRequestProperty("User-Agent", "visudo-launcher");
        try {
            if (c.getResponseCode() == 404) {
                // Nobody of that name: that is an answer too.
                return new byte[0];
            }
            if (c.getResponseCode() != 200) {
                throw new IOException("HTTP " + c.getResponseCode());
            }
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] piece = new byte[8192];
                for (int n; (n = in.read(piece)) > 0; ) {
                    out.write(piece, 0, n);
                    if (out.size() > LARGEST) {
                        throw new IOException("too large");
                    }
                }
                return out.toByteArray();
            }
        } finally {
            c.disconnect();
        }
    }

    static InputStream stream(Skin skin) {
        return new ByteArrayInputStream(skin.picture);
    }
}
