package dev.visudo.launcher.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipFile;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * A mod of the launcher's owner that only they can use. A build knows no more than a sealed word: the address of the
 * mod's repository, locked with the owner's code. Without the code nothing can be read from it, and nothing is loaded.
 * The mod is made for one's own worlds, so it is never loaded for servers or for the worlds of others.
 */
public final class Owner {
    /** What is known about the mod that lies here. */
    private record Have(String tag, String name, String file, String games, String loader) {
    }

    private static final int SALT = 16;
    private static final int NONCE = 12;
    private static final int ROUNDS = 120_000;
    private static final long ASK_AGAIN_MS = 10 * 60 * 1000;
    private static final Pattern REPOSITORY = Pattern.compile("[A-Za-z0-9-]{1,39}/[A-Za-z0-9._-]{1,100}");
    private static final long LARGEST = 64L << 20;

    private final byte[] sealed;
    private final Path dir;
    private String repository;
    private long asked;

    Owner(Path root, String sealed) {
        this.dir = root.resolve("parts/owner");
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(sealed);
        } catch (IllegalArgumentException e) {
            bytes = new byte[0];
        }
        this.sealed = bytes.length > SALT + NONCE ? bytes : new byte[0];
        try {
            if (exists() && Files.isRegularFile(key())) {
                repository = open(Base64.getDecoder().decode(Files.readString(key()).strip()));
            }
        } catch (IOException | GeneralSecurityException | IllegalArgumentException e) {
            // Another code by now.
            repository = null;
        }
        clean();
    }

    /** False in builds that were made without a code: then there is nothing to unlock. */
    public boolean exists() {
        return sealed.length > 0;
    }

    public synchronized boolean unlocked() {
        return repository != null;
    }

    private Path key() {
        return dir.resolve("key");
    }

    /** True when it was the right code. Slow on purpose. */
    public boolean unlock(String code) throws IOException {
        if (!exists()) {
            return false;
        }
        try {
            byte[] key = derive(code, Arrays.copyOf(sealed, SALT));
            String found = open(key);
            Files.createDirectories(dir);
            FileTools.writePrivate(key(), Base64.getEncoder().encodeToString(key));
            synchronized (this) {
                repository = found;
                asked = 0;
            }
            return true;
        } catch (GeneralSecurityException e) {
            return false;
        }
    }

    /** Forgets the code and the mod on this device. */
    public synchronized void lock() throws IOException {
        repository = null;
        FileTools.deleteTree(dir);
    }

    private String open(byte[] key) throws GeneralSecurityException {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, sealed, SALT, NONCE));
        String text = new String(c.doFinal(sealed, SALT + NONCE, sealed.length - SALT - NONCE), StandardCharsets.UTF_8);
        if (!REPOSITORY.matcher(text).matches()) {
            throw new GeneralSecurityException("not a repository");
        }
        return text;
    }

    /** Capitals and spaces do not matter: the code is typed on a phone. */
    private static byte[] derive(String code, byte[] salt) throws GeneralSecurityException {
        String clean = code.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(
                clean.isEmpty() ? new char[] {' '} : clean.toCharArray(), salt, ROUNDS, 256)).getEncoded();
    }

    /** Makes the sealed word for a build. The code itself goes nowhere. */
    static String seal(String code, String repository) throws GeneralSecurityException {
        byte[] head = new byte[SALT + NONCE];
        new SecureRandom().nextBytes(head);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(derive(code, Arrays.copyOf(head, SALT)), "AES"), new GCMParameterSpec(128, head, SALT, NONCE));
        byte[] body = c.doFinal(repository.getBytes(StandardCharsets.UTF_8));
        byte[] all = Arrays.copyOf(head, head.length + body.length);
        System.arraycopy(body, 0, all, head.length, body.length);
        return Base64.getEncoder().encodeToString(all);
    }

    // --- the mod ---

    private Have have() {
        Have h = Json.load(dir.resolve("have.json"), Have.class, null);
        return h == null || h.file() == null || h.games() == null || !Files.isRegularFile(dir.resolve(h.file())) ? null : h;
    }

    /** Name and version of the mod that is here, or null. */
    public String title() {
        Have h = have();
        return h == null ? null : h.name() + " · Minecraft " + h.games();
    }

    /** Brings the newest release from GitHub. Returns true when there was something new. */
    public synchronized boolean update(boolean now, Progress progress) throws IOException {
        if (repository == null || !now && System.currentTimeMillis() - asked < ASK_AGAIN_MS) {
            return false;
        }
        asked = System.currentTimeMillis();
        return take(Json.parse(Http.get("https://api.github.com/repos/" + repository + "/releases?per_page=10")).getAsJsonArray(), progress);
    }

    /** @param releases GitHub's answer, newest first */
    boolean take(Iterable<JsonElement> releases, Progress progress) throws IOException {
        Have old = have();
        for (JsonElement e : releases) {
            JsonObject release = e.getAsJsonObject();
            JsonObject asset = jar(release);
            if (asset == null || release.has("draft") && release.get("draft").getAsBoolean()) {
                continue;
            }
            String tag = Json.str(release, "tag_name", "") + " " + Json.str(asset, "updated_at", "");
            if (old != null && old.tag().equals(tag)) {
                return false;
            }
            Files.createDirectories(dir);
            Path part = dir.resolve("new.part");
            Http.download(Json.str(asset, "browser_download_url", ""), part, "", progress);
            String digest = Json.str(asset, "digest", "");
            if (Files.size(part) > LARGEST || digest.startsWith("sha256:") && !digest.substring(7).equalsIgnoreCase(sha256(part))) {
                Files.deleteIfExists(part);
                throw new IOException("damaged file");
            }
            JsonObject about = about(part);
            String file = "mod-" + Long.toHexString(System.currentTimeMillis()) + ".jar";
            Files.move(part, dir.resolve(file));
            Json.save(dir.resolve("have.json"), new Have(tag, Json.str(about, "name", "Mod") + " " + Json.str(about, "version", ""), file, games(about),
                    Json.str(Json.obj(about, "depends"), "fabricloader", "")));
            return true;
        }
        return false;
    }

    private static String sha256(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            byte[] piece = new byte[1 << 16];
            for (int n; (n = in.read(piece)) > 0; ) {
                d.update(piece, 0, n);
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : d.digest()) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    /** Old versions go at the next start of the launcher: a game that is opening may still need them. */
    private void clean() {
        Have have = have();
        if (have == null) {
            return;
        }
        try (Stream<Path> all = Files.list(dir)) {
            for (Path p : all.filter(p -> p.getFileName().toString().startsWith("mod-") && !p.getFileName().toString().equals(have.file())).toList()) {
                Files.delete(p);
            }
        } catch (IOException e) {
            // A running game still holds it.
        }
    }

    private static JsonObject jar(JsonObject release) {
        for (JsonElement a : Json.arr(release, "assets")) {
            String name = Json.str(a.getAsJsonObject(), "name", "");
            if (name.endsWith(".jar") && !name.contains("sources") && !name.contains("dev")) {
                return a.getAsJsonObject();
            }
        }
        return null;
    }

    private static JsonObject about(Path jar) throws IOException {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            if (zip.getEntry("fabric.mod.json") == null) {
                throw new IOException("not a Fabric mod");
            }
            return Json.object(new String(Http.readAll(zip.getInputStream(zip.getEntry("fabric.mod.json"))), StandardCharsets.UTF_8));
        }
    }

    /** The version of the game it is made for, as the mod itself says. */
    private static String games(JsonObject about) {
        JsonObject depends = Json.obj(about, "depends");
        JsonElement game = depends.get("minecraft");
        return game == null ? "*" : (game.isJsonArray() ? game.toString() : game.getAsString()).replaceAll("[^0-9A-Za-z.*,~^>=<-]", "");
    }

    /** The mod for this version of the game, or nothing. */
    synchronized List<Path> files(String game) {
        Have h = have();
        if (repository == null || h == null) {
            return List.of();
        }
        boolean fits = h.games().equals("*") || Stream.of(h.games().split(",")).anyMatch(g -> g.replaceAll("^[~^>=<]+", "").equals(game));
        return fits ? List.of(dir.resolve(h.file())) : List.of();
    }

    /** Whether it could be used with this version. */
    boolean fits(String game) {
        return !files(game).isEmpty();
    }

    /** False when the mod asks for a newer Fabric than the player has. */
    synchronized boolean content(String loaderVersion) {
        Have h = have();
        if (h == null || h.loader() == null || loaderVersion == null || !h.loader().startsWith(">=")) {
            return true;
        }
        String[] least = h.loader().substring(2).split("[.+-]");
        String[] here = loaderVersion.split("[.+-]");
        for (int i = 0; i < Math.min(least.length, here.length); i++) {
            if (!least[i].matches("\\d{1,6}") || !here[i].matches("\\d{1,6}")) {
                return true;
            }
            int difference = Integer.parseInt(here[i]) - Integer.parseInt(least[i]);
            if (difference != 0) {
                return difference > 0;
            }
        }
        return true;
    }

    Path dir() {
        return dir;
    }
}
