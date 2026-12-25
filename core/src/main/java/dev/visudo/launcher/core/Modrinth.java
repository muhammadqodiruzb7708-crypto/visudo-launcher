package dev.visudo.launcher.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/** Searching Modrinth and installing from it. */
public final class Modrinth {
    private static final String API = "https://api.modrinth.com/v2";
    private static final String FABRIC_API = "P7dR8mSH";
    private static final String IRIS = "YL57xq9U";

    public enum Kind {
        MOD("mod", "mods", "fabric"),
        RESOURCE_PACK("resourcepack", "resourcepacks", "minecraft"),
        SHADER("shader", "shaderpacks", "iris");

        final String type;
        final String folder;
        final String loader;

        Kind(String type, String folder, String loader) {
            this.type = type;
            this.folder = folder;
            this.loader = loader;
        }
    }

    public record Project(String id, String title, String author, String summary, String iconUrl, long downloads) {
    }

    public record Page(List<Project> projects, int total) {
    }

    /** Something installed into a version, remembered in content.json. */
    public record Installed(String projectId, String versionId, String title, String kind, String file) {
    }

    private static final class Saved {
        List<Installed> content = new ArrayList<>();
    }

    private Modrinth() {
    }

    static Page search(Kind kind, String text, String game, int offset, int limit) throws IOException {
        JsonArray facets = new JsonArray();
        facets.add(facet("project_type:" + kind.type));
        facets.add(facet("versions:" + game));
        if (kind == Kind.MOD) {
            facets.add(facet("categories:fabric"));
            facets.add(facet("client_side:required", "client_side:optional"));
        }
        JsonObject o = Http.getObject(API + "/search?limit=" + limit + "&offset=" + offset
                + "&index=" + (text.isBlank() ? "downloads" : "relevance")
                + "&query=" + Http.encode(text.strip()) + "&facets=" + Http.encode(facets.toString()));
        List<Project> projects = new ArrayList<>();
        for (JsonElement e : Json.arr(o, "hits")) {
            JsonObject p = e.getAsJsonObject();
            projects.add(new Project(Json.str(p, "project_id", ""), Json.str(p, "title", ""), Json.str(p, "author", ""),
                    Json.str(p, "description", ""), Json.str(p, "icon_url", ""), Json.num(p, "downloads", 0)));
        }
        return new Page(projects, (int) Json.num(o, "total_hits", 0));
    }

    private static JsonArray facet(String... any) {
        JsonArray a = new JsonArray();
        for (String s : any) {
            a.add(s);
        }
        return a;
    }

    /** Installs the newest fitting file, and for mods everything it says it needs. Returns what was added. */
    static List<Installed> install(Kind kind, String projectId, String title, Instances.Instance instance, Progress progress)
            throws IOException, LauncherException {
        List<Installed> added = new ArrayList<>();
        if (kind == Kind.SHADER) {
            added.addAll(requireIris(instance, progress));
        }
        Set<String> seen = new HashSet<>();
        installed(instance).forEach(i -> seen.add(i.projectId()));
        if (kind == Kind.MOD && !seen.contains(FABRIC_API)) {
            add(Kind.MOD, FABRIC_API, null, "Fabric API", instance, seen, added, progress);
        }
        if (!seen.contains(projectId)) {
            add(kind, projectId, null, title, instance, seen, added, progress);
        }
        return added;
    }

    /** Shaders are drawn by the Iris mod. */
    static List<Installed> requireIris(Instances.Instance instance, Progress progress) throws IOException, LauncherException {
        return installed(instance).stream().anyMatch(i -> i.projectId().equals(IRIS)) ? List.of()
                : install(Kind.MOD, IRIS, "Iris", instance, progress);
    }

    private static void add(Kind kind, String projectId, String versionId, String title, Instances.Instance instance,
                            Set<String> seen, List<Installed> added, Progress progress) throws IOException, LauncherException {
        progress.check();
        seen.add(projectId);
        JsonObject version = null;
        if (versionId != null) {
            version = Http.getObject(API + "/version/" + Http.encode(versionId));
        } else {
            String loaders = "[\"" + kind.loader + "\"]";
            for (JsonElement e : Json.parse(Http.get(API + "/project/" + Http.encode(projectId) + "/version?loaders="
                    + Http.encode(loaders) + "&game_versions=" + Http.encode("[\"" + instance.game() + "\"]"))).getAsJsonArray()) {
                JsonObject v = e.getAsJsonObject();
                // The list is newest first; a stable file wins over a newer test build.
                if (version == null || Json.str(v, "version_type", "").equals("release")) {
                    version = v;
                    if (Json.str(v, "version_type", "").equals("release")) {
                        break;
                    }
                }
            }
        }
        String name = title != null ? title : Json.str(Http.getObject(API + "/project/" + Http.encode(projectId)), "title", projectId);
        if (version == null) {
            throw new LauncherException(name + ": " + instance.game() + " uchun fayl topilmadi.");
        }
        for (JsonElement e : Json.arr(version, "dependencies")) {
            JsonObject d = e.getAsJsonObject();
            String dependency = Json.str(d, "project_id", null);
            if (Json.str(d, "dependency_type", "").equals("required") && dependency != null && !seen.contains(dependency)) {
                add(Kind.MOD, dependency, Json.str(d, "version_id", null), null, instance, seen, added, progress);
            }
        }
        JsonObject file = null;
        for (JsonElement e : Json.arr(version, "files")) {
            JsonObject f = e.getAsJsonObject();
            if (file == null || f.has("primary") && f.get("primary").getAsBoolean()) {
                file = f;
            }
        }
        if (file == null) {
            throw new LauncherException(name + ": yuklab olinadigan fayl yo'q.");
        }
        String fileName = FileTools.fileName(Json.str(file, "filename", ""));
        progress.stage(name + " yuklanmoqda", Json.num(file, "size", 0));
        Http.download(Json.str(file, "url", ""), instance.dir().resolve(kind.folder).resolve(fileName),
                Json.str(Json.obj(file, "hashes"), "sha1", ""), progress);
        Installed record = new Installed(projectId, Json.str(version, "id", ""), name, kind.name(), fileName);
        Saved saved = saved(instance);
        saved.content.add(record);
        Json.save(instance.dir().resolve("content.json"), saved);
        added.add(record);
    }

    /**
     * Adds a file the player got elsewhere. The kind is read from what is inside, not from the name.
     *
     * @return what the file turned out to be
     */
    static Installed addFile(Path source, Kind kind, Instances.Instance instance) throws IOException {
        String name = FileTools.fileName(source.getFileName().toString());
        Path target = instance.dir().resolve(kind.folder).resolve(name);
        Files.createDirectories(target.getParent());
        Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
        Installed record = new Installed("file:" + name, "", name.replaceAll("\\.(jar|zip)$", ""), kind.name(), name);
        Saved saved = saved(instance);
        saved.content.removeIf(i -> i.kind().equals(kind.name()) && i.file().equals(name));
        saved.content.add(record);
        Json.save(instance.dir().resolve("content.json"), saved);
        return record;
    }

    /** Tells a mod, a resource pack and a shader pack apart. */
    static Kind kindOf(Path file) throws IOException, LauncherException {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            if (zip.getEntry("fabric.mod.json") != null) {
                return Kind.MOD;
            }
            if (zip.stream().anyMatch(e -> e.getName().startsWith("shaders/"))) {
                return Kind.SHADER;
            }
            if (zip.getEntry("pack.mcmeta") != null && zip.getEntry("META-INF/MANIFEST.MF") == null) {
                return Kind.RESOURCE_PACK;
            }
            if (zip.getEntry("META-INF/mods.toml") != null || zip.getEntry("META-INF/neoforge.mods.toml") != null
                    || zip.getEntry("mcmod.info") != null) {
                throw new LauncherException(file.getFileName() + " Forge yoki NeoForge modi. Launcher hozircha faqat Fabric modlarini ochadi.");
            }
        } catch (ZipException e) {
            throw new LauncherException(file.getFileName() + " buzilgan yoki zip/jar emas.", e);
        }
        throw new LauncherException(file.getFileName() + " mod, resurspak yoki shader emas.");
    }

    /** What is installed and still there; files the player deleted by hand are forgotten. */
    static List<Installed> installed(Instances.Instance instance) {
        return List.copyOf(saved(instance).content);
    }

    private static Saved saved(Instances.Instance instance) {
        Saved saved = Json.load(instance.dir().resolve("content.json"), Saved.class, new Saved());
        saved.content.removeIf(i -> i == null || !Files.exists(path(instance, i)));
        return saved;
    }

    static void remove(Instances.Instance instance, Installed item) throws IOException {
        Files.deleteIfExists(path(instance, item));
        Json.save(instance.dir().resolve("content.json"), saved(instance));
    }

    private static Path path(Instances.Instance instance, Installed i) {
        try {
            return instance.dir().resolve(Kind.valueOf(i.kind()).folder).resolve(FileTools.fileName(i.file()));
        } catch (IOException | IllegalArgumentException e) {
            return instance.dir().resolve("missing");
        }
    }
}
