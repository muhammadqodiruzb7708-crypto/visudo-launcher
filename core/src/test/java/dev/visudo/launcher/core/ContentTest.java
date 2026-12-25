package dev.visudo.launcher.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ContentTest {
    @TempDir
    Path dir;

    private Path zip(String name, String... entries) throws IOException {
        Path file = dir.resolve(name);
        try (OutputStream out = Files.newOutputStream(file); ZipOutputStream zip = new ZipOutputStream(out)) {
            for (String e : entries) {
                zip.putNextEntry(new ZipEntry(e));
                zip.write(1);
            }
        }
        return file;
    }

    @Test
    void looksInsideAFileToTellWhatItIs() throws Exception {
        assertEquals(Modrinth.Kind.MOD, Modrinth.kindOf(zip("a.jar", "META-INF/MANIFEST.MF", "fabric.mod.json", "pack.mcmeta")));
        assertEquals(Modrinth.Kind.RESOURCE_PACK, Modrinth.kindOf(zip("b.zip", "pack.mcmeta", "assets/x.png")));
        assertEquals(Modrinth.Kind.SHADER, Modrinth.kindOf(zip("c.zip", "shaders/final.fsh")));
        Path forge = zip("d.jar", "META-INF/mods.toml");
        assertEquals(Modrinth.Kind.MOD, Modrinth.kindOf(forge));
        assertEquals(List.of(Loader.FORGE), Modrinth.loadersOf(forge));
        assertEquals(List.of(Loader.FABRIC, Loader.QUILT), Modrinth.loadersOf(dir.resolve("a.jar")));
        assertThrows(LauncherException.class, () -> Modrinth.kindOf(zip("e.zip", "readme.txt")));
        Path text = Files.writeString(dir.resolve("f.jar"), "not a zip");
        assertThrows(LauncherException.class, () -> Modrinth.kindOf(text));
    }

    @Test
    void remembersAndForgetsFiles() throws Exception {
        Instances.Instance i = new Instances(dir.resolve("instances")).get("26.4.1");
        Path pack = zip("Paket.zip", "pack.mcmeta");
        Modrinth.Installed added = Modrinth.addFile(pack, Modrinth.Kind.RESOURCE_PACK, i);
        Modrinth.addFile(pack, Modrinth.Kind.RESOURCE_PACK, i);
        assertEquals("Paket", added.title());
        assertEquals(1, Modrinth.installed(i).size());
        assertTrue(Files.exists(i.dir().resolve("resourcepacks/Paket.zip")));
        Modrinth.remove(i, added);
        assertTrue(Modrinth.installed(i).isEmpty());
        assertTrue(Files.exists(pack));
    }

    @Test
    void modsOfAnotherLoaderAreSetAsideAndComeBack() throws Exception {
        Instances instances = new Instances(dir.resolve("instances"));
        Instances.Instance fabric = instances.withLoader(instances.get("26.4.1"), Loader.FABRIC, "0.20.1");
        Modrinth.addFile(zip("m.jar", "fabric.mod.json"), Modrinth.Kind.MOD, fabric);
        Modrinth.addFile(zip("Paket.zip", "pack.mcmeta"), Modrinth.Kind.RESOURCE_PACK, fabric);

        Instances.Instance forge = instances.withLoader(fabric, Loader.FORGE, "68.0.2");
        assertFalse(Files.exists(forge.dir().resolve("mods")));
        assertEquals(List.of("Paket"), Modrinth.installed(forge).stream().map(Modrinth.Installed::title).toList());
        Modrinth.addFile(zip("f.jar", "META-INF/mods.toml"), Modrinth.Kind.MOD, forge);

        Instances.Instance back = instances.withLoader(forge, Loader.FABRIC, "0.20.1");
        assertTrue(Files.exists(back.dir().resolve("mods/m.jar")));
        assertFalse(Files.exists(back.dir().resolve("mods/f.jar")));
        assertEquals(List.of("m", "Paket"), Modrinth.installed(back).stream().map(Modrinth.Installed::title).toList());
        assertEquals(back, instances.get("26.4.1"));
    }

    @Test
    void foldersOfTheFirstLauncherVersionStillOpen() throws Exception {
        Path old = Files.createDirectories(dir.resolve("instances/1.21.11/mods")).getParent();
        Files.writeString(old.resolve("instance.json"), "{\"game\":\"1.21.11\",\"fabric\":\"0.19.0\"}");
        Files.writeString(old.resolve("mods/x.jar"), "x");
        Files.writeString(old.resolve("content.json"),
                "{\"content\":[{\"projectId\":\"p\",\"versionId\":\"v\",\"title\":\"X\",\"kind\":\"MOD\",\"file\":\"x.jar\"}]}");
        Instances.Instance i = new Instances(dir.resolve("instances")).get("1.21.11");
        assertEquals(Loader.FABRIC, i.loader());
        assertEquals("0.19.0", i.loaderVersion());
        assertEquals(1, Modrinth.installed(i).size());
    }

    @Test
    void picksLoaderVersions() {
        assertEquals("21.1.", Loaders.neoForgePrefix("1.21.1"));
        assertEquals("21.0.", Loaders.neoForgePrefix("1.21"));
        assertEquals("26.4.0.", Loaders.neoForgePrefix("26.4"));
        assertNull(Loaders.neoForgePrefix("24w14a"));
        assertEquals("0.19.10", Loaders.newestOf(List.of("0.20.0-beta.9", "0.19.9", "0.19.10")));
        assertEquals("26.4.1.10-beta", Loaders.newestOf(List.of("26.4.1.9-beta", "26.4.1.10-beta")));
        assertNull(Loaders.newestOf(List.of()));
    }
}
