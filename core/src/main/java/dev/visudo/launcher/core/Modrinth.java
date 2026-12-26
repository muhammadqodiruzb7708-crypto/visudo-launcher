package dev.visudo.launcher.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

/** Searching Modrinth and installing from it. */
public final class Modrinth {
    private static final String API = "https://api.modrinth.com/v2";
    static final String FABRIC_API = "P7dR8mSH";
    private static final String IRIS = "YL57xq9U";
    private static final String BACKUP = "backup";

    public enum Kind {
        MOD("mod", "mods", ""),
        RESOURCE_PACK("resourcepack", "resourcepacks", "minecraft"),
        SHADER("shader", "shaderpacks", "iris");

        final String type;
        final String folder;
        private final String loader;

        /** Null for things we do not install. */
        static Kind of(String type) {
            for (Kind k : values()) {
                if (k.type.equals(type)) {
                    return k;
                }
            }
            return null;
        }

        Kind(String type, String folder, String loader) {
            this.type = type;
            this.folder = folder;
            this.loader = loader;
        }

        /** Loader names a file may be made for. Quilt runs Fabric mods as well. */
        JsonArray loaders(Loader game) {
            JsonArray names = new JsonArray();
            if (this != MOD) {
                names.add(loader);
            } else if (game == Loader.NONE) {
                names.add(Loader.FABRIC.id);
            } else {
                names.add(game.id);
                if (game == Loader.QUILT) {
                    names.add(Loader.FABRIC.id);
                }
            }
            return names;
        }
    }

    public record Project(String id, String title, String author, String summary, String iconUrl, long downloads) {
    }

    public record Page(List<Project> projects, int total) {
    }

    /** Something installed into a version, remembered in content.json. Only mods belong to a loader. */
    public record Installed(String projectId, String versionId, String title, String kind, String file, String loader) {
        private Loader madeFor() {
            // Launcher 0.1.0 only knew Fabric and did not write it down.
            return loader == null ? Loader.FABRIC : Loader.of(loader);
        }

        private boolean mod() {
            return kind.equals(Kind.MOD.name());
        }
    }

    /** A newer file for something installed. */
    public record Update(Installed old, String versionId, String number) {
    }

    private record Change(Installed old, Installed now) {
    }

    private static final class Saved {
        List<Installed> content = new ArrayList<>();
        /** What the last update replaced; the old files are in the folder "backup". */
        List<Change> undo = new ArrayList<>();
    }

    private Modrinth() {
    }

    static Page search(Kind kind, String text, String game, Loader loader, int offset, int limit) throws IOException {
        JsonArray facets = new JsonArray();
        facets.add(facet("project_type:" + kind.type));
        facets.add(facet("versions:" + game));
        if (kind == Kind.MOD) {
            JsonArray loaders = new JsonArray();
            kind.loaders(loader).forEach(l -> loaders.add("categories:" + l.getAsString()));
            facets.add(loaders);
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
        boolean fabric = instance.loader() == Loader.FABRIC || instance.loader() == Loader.QUILT;
        if (kind == Kind.MOD && fabric && !seen.contains(FABRIC_API)) {
            add(Kind.MOD, FABRIC_API, null, "Fabric API", instance, seen, added, progress);
        }
        if (!seen.contains(projectId)) {
            add(kind, projectId, null, title, instance, seen, added, progress);
        }
        return added;
    }

    /** What Modrinth itself knows about these projects; those that do not exist are missing in the answer. */
    static List<JsonObject> projects(List<String> ids) throws IOException {
        List<JsonObject> out = new ArrayList<>();
        for (int from = 0; from < ids.size(); from += 100) {
            JsonArray some = new JsonArray();
            ids.subList(from, Math.min(ids.size(), from + 100)).forEach(some::add);
            Json.parse(Http.get(API + "/projects?ids=" + Http.encode(some.toString()))).getAsJsonArray().forEach(e -> out.add(e.getAsJsonObject()));
        }
        return out;
    }

    /** The versions of the game every one of these projects has files for. */
    static Map<String, Set<String>> gameVersions(List<String> projectIds) throws IOException {
        Map<String, Set<String>> out = new HashMap<>();
        for (JsonObject p : projects(projectIds)) {
            Set<String> versions = new HashSet<>();
            Json.arr(p, "game_versions").forEach(v -> versions.add(v.getAsString()));
            out.put(Json.str(p, "id", ""), versions);
        }
        return out;
    }

    /**
     * Installs several projects and goes on when one has nothing for this version.
     *
     * @param wanted project ids with their names
     * @return the names of those that could not be had
     */
    static List<String> installAll(Kind kind, Map<String, String> wanted, Instances.Instance instance, Progress progress) throws IOException {
        List<String> missing = new ArrayList<>();
        for (Map.Entry<String, String> e : wanted.entrySet()) {
            Set<String> seen = new HashSet<>();
            installed(instance).forEach(i -> seen.add(i.projectId()));
            if (seen.contains(e.getKey())) {
                continue;
            }
            progress.stage(e.getValue() + " tekshirilmoqda");
            try {
                add(kind, e.getKey(), null, e.getValue(), instance, seen, new ArrayList<>(), progress);
            } catch (LauncherException x) {
                missing.add(e.getValue());
            }
        }
        return missing;
    }

    /** Fails when the mod has nothing for this version of the game. */
    static void requireFile(String projectId, String title, Instances.Instance instance) throws IOException, LauncherException {
        if (newest(Kind.MOD, projectId, instance) == null) {
            throw noFile(Kind.MOD, title, instance);
        }
    }

    private static LauncherException noFile(Kind kind, String title, Instances.Instance instance) {
        return new LauncherException(title + ": " + instance.game() + (kind == Kind.MOD ? " " + instance.loader().title() : "")
                + " uchun fayl topilmadi.");
    }

    /** The newest fitting file, or null. The list is newest first; a stable file wins over a newer test build. */
    private static JsonObject newest(Kind kind, String projectId, Instances.Instance instance) throws IOException {
        JsonObject first = null;
        for (JsonElement e : Json.parse(Http.get(API + "/project/" + Http.encode(projectId) + "/version?loaders="
                + Http.encode(kind.loaders(instance.loader()).toString()) + "&game_versions="
                + Http.encode("[\"" + instance.game() + "\"]"))).getAsJsonArray()) {
            JsonObject v = e.getAsJsonObject();
            if (Json.str(v, "version_type", "").equals("release")) {
                return v;
            }
            first = first == null ? v : first;
        }
        return first;
    }

    /** Brings one file into a folder of ours, without touching the player's own mods. Asks again only when it is missing. */
    static Path beside(Path dir, String projectId, String title, Instances.Instance instance, Progress progress) throws IOException, LauncherException {
        Path note = dir.resolve(projectId + "-" + instance.game() + ".txt");
        if (Files.isRegularFile(note)) {
            Path have = FileTools.inside(dir, Files.readString(note).strip());
            if (Files.isRegularFile(have)) {
                return have;
            }
        }
        JsonObject version = newest(Kind.MOD, projectId, instance);
        JsonObject file = version == null ? null : primaryFile(version);
        if (file == null) {
            throw noFile(Kind.MOD, title, instance);
        }
        String name = FileTools.fileName(Json.str(file, "filename", ""));
        progress.stage(title + " yuklanmoqda", Json.num(file, "size", 0));
        Http.download(Json.str(file, "url", ""), dir.resolve(name), Json.str(Json.obj(file, "hashes"), "sha1", ""), progress);
        Files.writeString(note, name);
        return dir.resolve(name);
    }

    /** Installs one mod with only what it cannot do without. */
    static void installAlone(String projectId, String title, Instances.Instance instance, Progress progress)
            throws IOException, LauncherException {
        Set<String> seen = new HashSet<>();
        installed(instance).forEach(i -> seen.add(i.projectId()));
        if (!seen.contains(projectId)) {
            add(Kind.MOD, projectId, null, title, instance, seen, new ArrayList<>(), progress);
        }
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
        JsonObject version = versionId != null ? Http.getObject(API + "/version/" + Http.encode(versionId))
                : newest(kind, projectId, instance);
        String name = title != null ? title : title(projectId);
        if (version == null) {
            throw noFile(kind, name, instance);
        }
        addDependencies(version, instance, seen, added, progress);
        Installed record = fetch(kind, projectId, version, name, instance, progress);
        Saved saved = saved(instance);
        saved.content.add(record);
        save(instance, saved);
        added.add(record);
    }

    private static void addDependencies(JsonObject version, Instances.Instance instance, Set<String> seen, List<Installed> added,
                                        Progress progress) throws IOException, LauncherException {
        for (JsonElement e : Json.arr(version, "dependencies")) {
            JsonObject d = e.getAsJsonObject();
            String dependency = Json.str(d, "project_id", null);
            if (Json.str(d, "dependency_type", "").equals("required") && dependency != null && !seen.contains(dependency)) {
                add(Kind.MOD, dependency, Json.str(d, "version_id", null), null, instance, seen, added, progress);
            }
        }
    }

    private static Installed fetch(Kind kind, String projectId, JsonObject version, String name, Instances.Instance instance,
                                   Progress progress) throws IOException, LauncherException {
        JsonObject file = primaryFile(version);
        if (file == null) {
            throw new LauncherException(name + ": yuklab olinadigan fayl yo'q.");
        }
        String fileName = FileTools.fileName(Json.str(file, "filename", ""));
        progress.stage(name + " yuklanmoqda", Json.num(file, "size", 0));
        Http.download(Json.str(file, "url", ""), instance.dir().resolve(kind.folder).resolve(fileName),
                Json.str(Json.obj(file, "hashes"), "sha1", ""), progress);
        return new Installed(projectId, Json.str(version, "id", ""), name, kind.name(), fileName,
                kind == Kind.MOD ? instance.loader().id : null);
    }

    private static String title(String projectId) throws IOException {
        return Json.str(Http.getObject(API + "/project/" + Http.encode(projectId)), "title", projectId);
    }

    private static JsonObject primaryFile(JsonObject version) {
        JsonObject file = null;
        for (JsonElement e : Json.arr(version, "files")) {
            JsonObject f = e.getAsJsonObject();
            if (file == null || f.has("primary") && f.get("primary").getAsBoolean()) {
                file = f;
            }
        }
        return file;
    }

    /** Asks Modrinth about all files at once, by their hashes. */
    static List<Update> updates(Instances.Instance instance) throws IOException {
        List<Update> out = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            Map<String, Installed> byHash = new LinkedHashMap<>();
            JsonArray hashes = new JsonArray();
            for (Installed i : installed(instance)) {
                if (i.kind().equals(kind.name())) {
                    String hash = Http.sha1(path(instance, i));
                    byHash.put(hash, i);
                    hashes.add(hash);
                }
            }
            if (byHash.isEmpty()) {
                continue;
            }
            JsonArray games = new JsonArray();
            games.add(instance.game());
            JsonObject question = new JsonObject();
            question.add("hashes", hashes);
            question.addProperty("algorithm", "sha1");
            question.add("loaders", kind.loaders(instance.loader()));
            question.add("game_versions", games);
            Http.Response r = Http.send("POST", API + "/version_files/update", "application/json", question.toString(), null);
            if (!r.ok()) {
                throw new IOException("Modrinth: HTTP " + r.status());
            }
            for (Map.Entry<String, JsonElement> e : Json.object(r.body()).entrySet()) {
                JsonObject version = e.getValue().getAsJsonObject();
                JsonObject file = primaryFile(version);
                Installed old = byHash.get(e.getKey());
                boolean same = file == null || Json.str(Json.obj(file, "hashes"), "sha1", "").equalsIgnoreCase(e.getKey());
                // Test builds are never offered as an update.
                if (old != null && !same && Json.str(version, "version_type", "").equals("release")) {
                    out.add(new Update(old, Json.str(version, "id", ""), Json.str(version, "version_number", "")));
                }
            }
        }
        return out;
    }

    /** Replaces files with newer ones. The old ones are kept until the next update, so it can be undone. */
    static void update(Instances.Instance instance, List<Update> updates, Progress progress) throws IOException, LauncherException {
        Path backup = instance.dir().resolve(BACKUP);
        Saved start = saved(instance);
        start.undo.clear();
        save(instance, start);
        FileTools.deleteTree(backup);
        for (Update u : updates) {
            progress.check();
            Installed old = u.old();
            Kind kind = Kind.valueOf(old.kind());
            JsonObject version = Http.getObject(API + "/version/" + Http.encode(u.versionId()));
            Path current = path(instance, old);
            Path kept = kept(instance, old);
            Files.createDirectories(kept.getParent());
            Files.move(current, kept);
            Installed now;
            try {
                String project = Json.str(version, "project_id", old.projectId());
                // A file added by hand only had its file name; Modrinth knows the real one.
                String title = old.versionId().isEmpty() ? title(project) : old.title();
                now = fetch(kind, project, version, title, instance, progress);
            } catch (IOException | LauncherException | RuntimeException e) {
                Files.move(kept, current, StandardCopyOption.REPLACE_EXISTING);
                throw e;
            }
            Saved saved = saved(instance);
            saved.content.remove(old);
            saved.content.add(now);
            saved.undo.add(new Change(old, now));
            save(instance, saved);
            // A newer version may need something the old one did not.
            Set<String> seen = new HashSet<>();
            saved.content.forEach(i -> seen.add(i.projectId()));
            addDependencies(version, instance, seen, new ArrayList<>(), progress);
        }
    }

    static int undoSize(Instances.Instance instance) {
        return saved(instance).undo.size();
    }

    static void undo(Instances.Instance instance) throws IOException {
        Saved saved = saved(instance);
        for (Change c : List.copyOf(saved.undo)) {
            Files.deleteIfExists(path(instance, c.now()));
            Files.move(kept(instance, c.old()), path(instance, c.old()), StandardCopyOption.REPLACE_EXISTING);
            saved.content.remove(c.now());
            saved.content.add(c.old());
            saved.undo.remove(c);
            save(instance, saved);
        }
        FileTools.deleteTree(instance.dir().resolve(BACKUP));
    }

    private static Path kept(Instances.Instance instance, Installed i) throws IOException {
        return instance.dir().resolve(BACKUP).resolve(Kind.valueOf(i.kind()).folder).resolve(FileTools.fileName(i.file()));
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
        Installed record = new Installed("file:" + name, "", name.replaceAll("\\.(jar|zip)$", ""), kind.name(), name,
                kind == Kind.MOD ? instance.loader().id : null);
        Saved saved = saved(instance);
        saved.content.removeIf(i -> i.kind().equals(kind.name()) && i.file().equals(name) && Objects.equals(i.loader(), record.loader()));
        saved.content.add(record);
        save(instance, saved);
        return record;
    }

    /** Tells a mod, a resource pack and a shader pack apart. */
    static Kind kindOf(Path file) throws IOException, LauncherException {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            if (!loadersOf(zip).isEmpty()) {
                return Kind.MOD;
            }
            if (zip.stream().anyMatch(e -> e.getName().startsWith("shaders/"))) {
                return Kind.SHADER;
            }
            if (zip.getEntry("pack.mcmeta") != null && zip.getEntry("META-INF/MANIFEST.MF") == null) {
                return Kind.RESOURCE_PACK;
            }
        } catch (ZipException e) {
            throw new LauncherException(file.getFileName() + " buzilgan yoki zip/jar emas.", e);
        }
        throw new LauncherException(file.getFileName() + " mod, resurspak yoki shader emas.");
    }

    /** The loaders a mod file works with, the best one first. */
    static List<Loader> loadersOf(Path file) throws IOException {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            return loadersOf(zip);
        }
    }

    private static List<Loader> loadersOf(ZipFile zip) {
        Set<Loader> out = new LinkedHashSet<>();
        if (zip.getEntry("fabric.mod.json") != null) {
            out.add(Loader.FABRIC);
            out.add(Loader.QUILT);
        }
        if (zip.getEntry("quilt.mod.json") != null) {
            out.add(Loader.QUILT);
        }
        if (zip.getEntry("META-INF/neoforge.mods.toml") != null) {
            out.add(Loader.NEOFORGE);
        }
        if (zip.getEntry("META-INF/mods.toml") != null || zip.getEntry("mcmod.info") != null) {
            out.add(Loader.FORGE);
        }
        return new ArrayList<>(out);
    }

    /** What is in use in this version. Mods put aside with another loader are not listed. */
    static List<Installed> installed(Instances.Instance instance) {
        return saved(instance).content.stream().filter(i -> !i.mod() || i.madeFor() == instance.loader()).toList();
    }

    private static void save(Instances.Instance instance, Saved saved) throws IOException {
        Json.save(instance.dir().resolve("content.json"), saved);
    }

    private static Saved saved(Instances.Instance instance) {
        Saved saved = Json.load(instance.dir().resolve("content.json"), Saved.class, new Saved());
        // Files the player deleted by hand are forgotten.
        saved.content.removeIf(i -> i == null || i.kind() == null || !Files.exists(path(instance, i)));
        saved.undo.removeIf(c -> c == null || !Files.exists(path(instance, c.now())));
        return saved;
    }

    static void remove(Instances.Instance instance, Installed item) throws IOException {
        Files.deleteIfExists(path(instance, item));
        save(instance, saved(instance));
    }

    private static Path path(Instances.Instance instance, Installed i) {
        try {
            String folder = i.mod() && i.madeFor() != instance.loader() ? Instances.parkedMods(i.madeFor()) : Kind.valueOf(i.kind()).folder;
            return instance.dir().resolve(folder).resolve(FileTools.fileName(i.file()));
        } catch (IOException | IllegalArgumentException e) {
            return instance.dir().resolve("missing");
        }
    }
}
