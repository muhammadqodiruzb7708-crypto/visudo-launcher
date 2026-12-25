package dev.visudo.launcher.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** The "allow / disallow" rules of Mojang's version files. */
final class Rules {
    private Rules() {
    }

    static boolean allow(JsonObject owner, Os os, Set<String> features) {
        JsonArray rules = Json.arr(owner, "rules");
        if (rules.isEmpty()) {
            return true;
        }
        boolean allowed = false;
        for (JsonElement e : rules) {
            JsonObject rule = e.getAsJsonObject();
            if (matches(rule, os, features)) {
                allowed = Json.str(rule, "action", "allow").equals("allow");
            }
        }
        return allowed;
    }

    private static boolean matches(JsonObject rule, Os os, Set<String> features) {
        JsonObject want = Json.obj(rule, "os");
        String name = Json.str(want, "name", os.name());
        // "osx-arm64" and the like appear in some files made by third parties.
        if (!name.equals(os.name()) && !name.equals(os.name() + "-" + os.arch())) {
            return false;
        }
        String arch = Json.str(want, "arch", os.arch());
        if (!arch.equals(os.arch())) {
            return false;
        }
        String version = Json.str(want, "version", null);
        if (version != null && !Pattern.compile(version).matcher(os.version()).find()) {
            return false;
        }
        JsonObject range = Json.obj(want, "versionRange");
        String min = Json.str(range, "min", null);
        String max = Json.str(range, "max", null);
        if (min != null && compare(os.version(), min) < 0 || max != null && compare(os.version(), max) >= 0) {
            return false;
        }
        for (Map.Entry<String, JsonElement> f : Json.obj(rule, "features").entrySet()) {
            if (f.getValue().getAsBoolean() != features.contains(f.getKey())) {
                return false;
            }
        }
        return true;
    }

    /** Compares dotted numbers; a missing part counts as the largest, "10.0" is "some Windows 10". */
    static int compare(String a, String b) {
        String[] x = a.split("[^0-9]+");
        String[] y = b.split("[^0-9]+");
        for (int i = 0; i < y.length; i++) {
            if (i >= x.length) {
                return 1;
            }
            int c = Long.compare(number(x[i]), number(y[i]));
            if (c != 0) {
                return c;
            }
        }
        return 0;
    }

    private static long number(String s) {
        return s.isEmpty() || s.length() > 18 ? 0 : Long.parseLong(s);
    }
}
