package dev.visudo.launcher.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** The libraries of a version as the engine for phones wants them. */
final class EngineLibraries {
    private static final String CENTRAL = "https://repo1.maven.org/maven2/";

    private EngineLibraries() {
    }

    /** True for the library that comes with the engine. */
    static boolean builtIn(JsonObject library) {
        return Json.str(library, "name", "").startsWith("org.lwjgl");
    }

    /**
     * Three libraries are replaced by newer ones: the engine has native code only for this JNA, OSHI 6.2 stops on
     * Android, and an old ASM cannot read the engine's own classes. The engine makes the same change when it starts.
     */
    static void adapt(JsonObject version) {
        JsonArray libraries = Json.arr(version, "libraries");
        for (int i = 0; i < libraries.size(); i++) {
            JsonObject library = libraries.get(i).getAsJsonObject();
            String[] p = Json.str(library, "name", "").split(":");
            if (p.length != 3) {
                continue;
            }
            int[] v = numbers(p[2]);
            switch (p[0] + ":" + p[1]) {
                case "net.java.dev.jna:jna" -> {
                    if (v[0] < 5 || v[1] < 13) {
                        libraries.set(i, library(p[0], p[1], "5.13.0", "1200e7ebeedbe0d10062093f32925a912020e747"));
                    }
                }
                case "com.github.oshi:oshi-core" -> {
                    if (v[0] == 6 && v[1] == 2) {
                        libraries.set(i, library(p[0], p[1], "6.3.0", "9e98cf55be371cafdb9c70c35d04ec2a8c2b42ac"));
                    }
                }
                case "org.ow2.asm:asm-all" -> {
                    if (v[0] < 5) {
                        libraries.set(i, library(p[0], p[1], "5.0.4", "e6244859997b3d4237a552669279780876228909"));
                    }
                }
                default -> { }
            }
        }
    }

    private static JsonElement library(String group, String name, String version, String sha1) {
        String path = group.replace('.', '/') + "/" + name + "/" + version + "/" + name + "-" + version + ".jar";
        JsonObject artifact = new JsonObject();
        artifact.addProperty("path", path);
        artifact.addProperty("url", CENTRAL + path);
        artifact.addProperty("sha1", sha1);
        JsonObject downloads = new JsonObject();
        downloads.add("artifact", artifact);
        JsonObject library = new JsonObject();
        library.addProperty("name", group + ":" + name + ":" + version);
        library.add("downloads", downloads);
        return library;
    }

    private static int[] numbers(String version) {
        String[] p = version.split("\\D+");
        return new int[] {p.length > 0 && !p[0].isEmpty() ? Integer.parseInt(p[0]) : 0, p.length > 1 ? Integer.parseInt(p[1]) : 0};
    }
}
