package dev.visudo.launcher.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Brings everything a version needs onto the disk. */
final class Installer {
    private static final String ASSETS = "https://resources.download.minecraft.net/";
    private static final String LIBRARIES = "https://libraries.minecraft.net/";

    /** A version that is ready to start. */
    record Installed(String game, JsonObject json, Path jar, List<Path> classpath, Path natives, Path assets, Path gameAssets,
                     Path logConfig, Path java) {
    }

    private final Path root;
    private final Os os;
    private final Versions versions;
    private final Engine engine;

    /** @param engine what runs the game on a phone, or null on a computer */
    Installer(Path root, Os os, Versions versions, Engine engine) {
        this.root = root;
        this.os = os;
        this.versions = versions;
        this.engine = engine;
    }

    /** @param ownJava the player's own Java, or null to use the one Mojang ships for this version */
    Installed install(Instances.Instance instance, Path ownJava, Progress progress) throws IOException, LauncherException {
        String game = instance.game();
        Loader loader = instance.loader();
        progress.stage(game + " tekshirilmoqda");
        Path versionsDir = root.resolve("versions");
        JsonObject json = versions.json(game, versionsDir);
        JavaRuntimes runtimes = new JavaRuntimes(root.resolve("java"), os);
        Path java = ownJava;
        if (engine != null) {
            java = null;
            if (loader.hasInstaller()) {
                throw new LauncherException(loader.title() + " telefonda hali ishlamaydi. Fabric yoki Quilt ni tanlang.");
            }
            engineJava(javaVersion(json), progress);
        } else if (java == null) {
            String component = Json.str(Json.obj(json, "javaVersion"), "component", "jre-legacy");
            java = runtimes.ensure(component, progress);
        }
        if (loader != Loader.NONE) {
            json = Versions.merge(json, Loaders.profile(loader, game, instance.loaderVersion(), root, java, runtimes, progress));
        }

        if (engine != null) {
            EngineLibraries.adapt(json);
        }

        List<Downloads.Item> files = new ArrayList<>();
        Set<Path> classpath = new LinkedHashSet<>();
        List<JsonObject> nativeLibraries = new ArrayList<>();
        List<Path> nativeJars = new ArrayList<>();
        for (JsonElement e : Json.arr(json, "libraries")) {
            JsonObject lib = e.getAsJsonObject();
            if (Rules.allow(lib, os, Set.of()) && (engine == null || !EngineLibraries.builtIn(lib))) {
                addLibrary(lib, files, classpath, nativeLibraries, nativeJars);
            }
        }
        JsonObject client = Json.obj(Json.obj(json, "downloads"), "client");
        Path jar = versionsDir.resolve(game).resolve(game + ".jar");
        files.add(new Downloads.Item(Json.str(client, "url", ""), jar, Json.str(client, "sha1", ""), Json.num(client, "size", 0)));

        Path logConfig = null;
        JsonObject log = Json.obj(Json.obj(json, "logging"), "client");
        JsonObject logFile = Json.obj(log, "file");
        if (logFile.has("url")) {
            logConfig = FileTools.inside(root.resolve("assets/log_configs"), Json.str(logFile, "id", "log.xml"));
            files.add(new Downloads.Item(Json.str(logFile, "url", ""), logConfig, Json.str(logFile, "sha1", ""), Json.num(logFile, "size", 0)));
        }
        Downloads.run("Minecraft " + game + " yuklanmoqda", files, progress);

        if (loader.hasInstaller()) {
            jar = ownCopy(jar, Json.str(json, "id", game), versionsDir);
        }
        classpath.add(jar);

        Path gameAssets = assets(json, instance.dir(), progress);
        Path natives = root.resolve("natives").resolve(game);
        for (int i = 0; i < nativeJars.size(); i++) {
            extractNatives(nativeJars.get(i), Json.arr(Json.obj(nativeLibraries.get(i), "extract"), "exclude"), natives);
        }
        Files.createDirectories(natives);

        return new Installed(game, json, jar, List.copyOf(classpath), natives, root.resolve("assets"), gameAssets, logConfig, java);
    }

    /** The Java version a version of the game asks for. */
    static int javaVersion(JsonObject json) {
        return (int) Json.num(Json.obj(json, "javaVersion"), "majorVersion", 8);
    }

    private void engineJava(int needed, Progress progress) throws IOException, LauncherException {
        String url = engine.missingJava(needed);
        if (url == null) {
            return;
        }
        Path archive = root.resolve("cache/java-" + needed + ".tar.xz");
        try {
            progress.stage("Java tayyorlanmoqda");
            Downloads.run("Java yuklanmoqda", List.of(new Downloads.Item(url, archive, "", Http.size(url))), progress);
            progress.check();
            progress.stage("Java ochilmoqda");
            engine.installJava(needed, archive);
        } finally {
            Files.deleteIfExists(archive);
        }
    }

    /**
     * Forge and NeoForge expect the game's file under the name of their own version, the way the official launcher
     * keeps it, and leave out exactly that name when they look for mods.
     */
    private static Path ownCopy(Path jar, String id, Path versionsDir) throws IOException {
        Path copy = FileTools.inside(versionsDir, id + "/" + id + ".jar");
        if (!Files.isRegularFile(copy) || Files.size(copy) != Files.size(jar)) {
            Files.copy(jar, copy, StandardCopyOption.REPLACE_EXISTING);
        }
        return copy;
    }

    private void addLibrary(JsonObject lib, List<Downloads.Item> files, Set<Path> classpath,
                            List<JsonObject> nativeLibraries, List<Path> nativeJars) throws IOException {
        Path libraries = root.resolve("libraries");
        JsonObject downloads = Json.obj(lib, "downloads");
        String name = Json.str(lib, "name", "");
        JsonObject artifact = Json.obj(downloads, "artifact");
        if (artifact.has("path")) {
            Path target = FileTools.inside(libraries, Json.str(artifact, "path", ""));
            // No address: the loader's installer has made this file on this computer.
            if (!Json.str(artifact, "url", "").isEmpty()) {
                files.add(new Downloads.Item(Json.str(artifact, "url", ""), target, Json.str(artifact, "sha1", ""), Json.num(artifact, "size", 0)));
            }
            classpath.add(target);
        } else if (!downloads.has("classifiers") && !lib.has("natives")) {
            // Mod loaders give only a name and the address of a Maven repository.
            String path = mavenPath(name);
            Path target = FileTools.inside(libraries, path);
            String base = Json.str(lib, "url", LIBRARIES);
            files.add(new Downloads.Item(base + (base.endsWith("/") ? "" : "/") + path, target, Json.str(lib, "sha1", ""), Json.num(lib, "size", 0)));
            classpath.add(target);
        }
        String classifier = Json.str(Json.obj(lib, "natives"), os.name(), null);
        if (classifier != null) {
            classifier = classifier.replace("${arch}", os.arch().equals("x86") ? "32" : "64");
            JsonObject file = Json.obj(Json.obj(downloads, "classifiers"), classifier);
            if (file.has("path")) {
                Path target = FileTools.inside(libraries, Json.str(file, "path", ""));
                files.add(new Downloads.Item(Json.str(file, "url", ""), target, Json.str(file, "sha1", ""), Json.num(file, "size", 0)));
                nativeLibraries.add(lib);
                nativeJars.add(target);
            }
        }
    }

    /** group:artifact:version[:classifier] to a path in a Maven repository. */
    static String mavenPath(String name) throws IOException {
        String[] p = name.split(":");
        if (p.length < 3) {
            throw new IOException("bad library name: " + name);
        }
        return p[0].replace('.', '/') + "/" + p[1] + "/" + p[2] + "/" + p[1] + "-" + p[2]
                + (p.length > 3 ? "-" + p[3] : "") + ".jar";
    }

    /** Downloads sounds, languages and so on; returns the folder very old versions read them from. */
    private Path assets(JsonObject json, Path instanceDir, Progress progress) throws IOException {
        Path assets = root.resolve("assets");
        JsonObject info = Json.obj(json, "assetIndex");
        Path indexFile = FileTools.inside(assets.resolve("indexes"), Json.str(info, "id", "legacy") + ".json");
        Downloads.run("Resurslar ro'yxati", List.of(new Downloads.Item(Json.str(info, "url", ""), indexFile,
                Json.str(info, "sha1", ""), Json.num(info, "size", 0))), progress);
        JsonObject index = Json.read(indexFile);
        List<Downloads.Item> files = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : Json.obj(index, "objects").entrySet()) {
            JsonObject o = e.getValue().getAsJsonObject();
            String hash = Json.str(o, "hash", "");
            String path = hash.substring(0, 2) + "/" + hash;
            files.add(new Downloads.Item(ASSETS + path, FileTools.inside(assets.resolve("objects"), path), hash, Json.num(o, "size", 0)));
        }
        Downloads.run("Ovoz va resurslar yuklanmoqda", files, progress);

        boolean virtual = index.has("virtual") && index.get("virtual").getAsBoolean();
        boolean intoGame = index.has("map_to_resources") && index.get("map_to_resources").getAsBoolean();
        if (!virtual && !intoGame) {
            return assets;
        }
        Path named = intoGame ? instanceDir.resolve("resources") : assets.resolve("virtual/legacy");
        int i = 0;
        for (String name : Json.obj(index, "objects").keySet()) {
            Path source = files.get(i++).target();
            Path target = FileTools.inside(named, name);
            if (!Files.isRegularFile(target) || Files.size(target) != Files.size(source)) {
                Files.createDirectories(target.getParent());
                Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        return named;
    }

    private static void extractNatives(Path jar, Iterable<JsonElement> exclude, Path dir) throws IOException {
        Files.createDirectories(dir);
        try (InputStream in = Files.newInputStream(jar); ZipInputStream zip = new ZipInputStream(in)) {
            next:
            for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                if (e.isDirectory()) {
                    continue;
                }
                for (JsonElement x : exclude) {
                    if (e.getName().startsWith(x.getAsString())) {
                        continue next;
                    }
                }
                Path target = FileTools.inside(dir, e.getName());
                if (!Files.isRegularFile(target)) {
                    Files.createDirectories(target.getParent());
                    Files.copy(zip, target);
                }
            }
        }
    }
}
