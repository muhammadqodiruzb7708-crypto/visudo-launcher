package dev.visudo.launcher.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Finds and installs mod loaders. Fabric and Quilt give a ready profile; for Forge and NeoForge their own
 * installation program is run, exactly as the player would do by hand.
 */
final class Loaders {
    private static final String FABRIC = "https://meta.fabricmc.net/v2/versions/loader/";
    private static final String QUILT = "https://meta.quiltmc.org/v3/versions/loader/";
    private static final String NEOFORGE_LIST = "https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge";
    private static final String NEOFORGE_FILES = "https://maven.neoforged.net/releases/net/neoforged/neoforge/";
    private static final String FORGE_LIST = "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json";
    private static final String FORGE_FILES = "https://maven.minecraftforge.net/net/minecraftforge/forge/";
    private static final int INSTALL_MINUTES = 20;

    private Loaders() {
    }

    /** The newest version of a loader for this version of the game; a finished release wins over a test build. */
    static String newest(Loader loader, String game) throws IOException, LauncherException {
        String found = switch (loader) {
            case NONE -> null;
            case FABRIC -> newestOf(metaVersions(FABRIC, game));
            case QUILT -> newestOf(metaVersions(QUILT, game));
            case NEOFORGE -> newestOf(neoForgeVersions(game));
            case FORGE -> {
                JsonObject promos = Json.obj(Http.getObject(FORGE_LIST), "promos");
                yield Json.str(promos, game + "-recommended", Json.str(promos, game + "-latest", null));
            }
        };
        if (found == null) {
            throw new LauncherException(loader.title() + " hali " + game + " versiyasini qo'llamaydi. Boshqa mod yuklovchini tanlang.");
        }
        return found;
    }

    private static List<String> metaVersions(String url, String game) throws IOException {
        List<String> out = new ArrayList<>();
        try {
            for (JsonElement e : Json.parse(Http.get(url + path(game))).getAsJsonArray()) {
                out.add(Json.str(Json.obj(e.getAsJsonObject(), "loader"), "version", ""));
            }
        } catch (FileNotFoundException e) {
            // The loader does not know this version.
        }
        return out;
    }

    private static List<String> neoForgeVersions(String game) throws IOException {
        String prefix = neoForgePrefix(game);
        List<String> out = new ArrayList<>();
        if (prefix != null) {
            for (JsonElement e : Json.arr(Http.getObject(NEOFORGE_LIST), "versions")) {
                String v = e.getAsString();
                if (v.startsWith(prefix) && !v.contains("+")) {
                    out.add(v);
                }
            }
        }
        return out;
    }

    /** NeoForge numbers follow the game: 1.21.1 is 21.1.x, 1.21 is 21.0.x, 26.4 is 26.4.0.x. */
    static String neoForgePrefix(String game) {
        if (!game.matches("\\d+(\\.\\d+){1,2}")) {
            return null;
        }
        String[] p = game.split("\\.");
        String patch = p.length > 2 ? p[2] : "0";
        return p[0].equals("1") ? p[1] + "." + patch + "." : p[0] + "." + p[1] + "." + patch + ".";
    }

    static String newestOf(List<String> versions) {
        String best = null;
        for (String v : versions) {
            if (best == null || test(best) && !test(v) || test(best) == test(v) && compare(v, best) > 0) {
                best = v;
            }
        }
        return best;
    }

    private static boolean test(String version) {
        return version.matches(".*(alpha|beta|pre|rc).*");
    }

    /** Compares the numbers inside two version names, left to right. */
    static int compare(String a, String b) {
        String[] x = a.split("[^0-9]+");
        String[] y = b.split("[^0-9]+");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            long m = i < x.length && !x[i].isEmpty() ? Long.parseLong(x[i]) : 0;
            long n = i < y.length && !y[i].isEmpty() ? Long.parseLong(y[i]) : 0;
            if (m != n) {
                return Long.compare(m, n);
            }
        }
        return 0;
    }

    /** The version file of the loader. Installs it first when it is not here yet. */
    static JsonObject profile(Loader loader, String game, String version, Path root, Path java, JavaRuntimes runtimes, Progress progress)
            throws IOException, LauncherException {
        Path versions = root.resolve("versions");
        if (!loader.hasInstaller()) {
            String id = loader.id + "-loader-" + version + "-" + game;
            Path file = FileTools.inside(versions, id + "/" + id + ".json");
            if (!Files.isRegularFile(file)) {
                String url = (loader == Loader.FABRIC ? FABRIC : QUILT) + path(game) + "/" + path(version) + "/profile/json";
                Json.save(file, Http.getObject(url));
            }
            return Json.read(file);
        }
        String full = loader == Loader.FORGE ? game + "-" + version : version;
        // Remembers the name the installer gave to its version.
        Path done = FileTools.inside(root.resolve("cache/loaders"), loader.id + "-" + full + ".txt");
        if (Files.isRegularFile(done)) {
            Path file = FileTools.inside(versions, Files.readString(done).strip());
            if (Files.isRegularFile(file)) {
                return Json.read(file);
            }
        }
        String name = (loader == Loader.FORGE ? "forge-" : "neoforge-") + full + "-installer.jar";
        Path installer = done.resolveSibling(name);
        String url = (loader == Loader.FORGE ? FORGE_FILES : NEOFORGE_FILES) + full + "/" + name;
        progress.stage(loader.title() + " yuklanmoqda");
        Http.download(url, installer, Http.get(url + ".sha1").strip(), progress);
        try {
            String id = installerId(installer);
            if (id == null) {
                throw new LauncherException(loader.title() + " " + game + " uchun juda eski usulda o'rnatiladi, launcher uni qo'llamaydi.");
            }
            boolean installed = runInstaller(loader, installer, root, java, progress);
            if (!installed && Files.readString(log(root)).contains("invalid outputs")) {
                // The installer compares packed files byte by byte, and some Linux systems pack differently.
                // Mojang's Java 8 brings its own packer and gives the expected bytes.
                installed = runInstaller(loader, installer, root, runtimes.ensure("jre-legacy", progress), progress);
            }
            if (!installed) {
                throw new LauncherException(loader.title() + " o'rnatilmadi. Jurnal: " + log(root));
            }
            String relative = id + "/" + id + ".json";
            Path file = FileTools.inside(versions, relative);
            if (!Files.isRegularFile(file)) {
                throw new LauncherException(loader.title() + " o'rnatilmadi. Jurnal: " + log(root));
            }
            Files.writeString(done, relative);
            return Json.read(file);
        } finally {
            Files.deleteIfExists(installer);
        }
    }

    private static String installerId(Path jar) throws IOException {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            ZipEntry entry = zip.getEntry("version.json");
            if (entry == null) {
                return null;
            }
            try (InputStream in = zip.getInputStream(entry)) {
                return Json.str(Json.object(new String(Http.readAll(in), StandardCharsets.UTF_8)), "id", null);
            }
        }
    }

    private static Path log(Path root) {
        return root.resolve("cache/loaders/install.log");
    }

    /** @return false when the installer reported a failure; its words are in the log */
    private static boolean runInstaller(Loader loader, Path installer, Path root, Path java, Progress progress)
            throws IOException, LauncherException {
        progress.stage(loader.title() + " o'rnatilmoqda, bir necha daqiqa kuting");
        // The installers refuse a folder in which the official launcher was never started.
        Path profiles = root.resolve("launcher_profiles.json");
        if (!Files.exists(profiles)) {
            Files.writeString(profiles, "{\"profiles\":{}}");
        }
        Process process = new ProcessBuilder(java.toString(), "-Djava.awt.headless=true", "-jar", installer.toString(),
                "--installClient", root.toString()).directory(installer.getParent().toFile())
                .redirectErrorStream(true).redirectOutput(log(root).toFile()).start();
        try {
            long end = System.nanoTime() + TimeUnit.MINUTES.toNanos(INSTALL_MINUTES);
            while (!process.waitFor(200, TimeUnit.MILLISECONDS)) {
                progress.check();
                if (System.nanoTime() > end) {
                    throw new LauncherException(loader.title() + " o'rnatilishi juda cho'zildi. Internetni tekshirib, qaytadan urinib ko'ring.");
                }
            }
            return process.exitValue() == 0;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
        } finally {
            process.destroy();
        }
    }

    private static String path(String part) {
        return Http.encode(part).replace("+", "%20");
    }
}
