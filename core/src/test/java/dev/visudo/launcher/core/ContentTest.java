package dev.visudo.launcher.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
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
        assertTrue(assertThrows(LauncherException.class, () -> Modrinth.kindOf(zip("d.jar", "META-INF/mods.toml"))).getMessage().contains("Forge"));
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
}
