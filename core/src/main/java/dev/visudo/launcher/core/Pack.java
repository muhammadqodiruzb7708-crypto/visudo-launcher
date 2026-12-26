package dev.visudo.launcher.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** Small sets of well-known mods that go together, installed with one tap. */
public enum Pack {
    FAST("Tez", "FPS ko'tariladi, olam tezroq ochiladi, xotira kamroq ketadi",
            "AANobbMI", "Sodium", "gvQqBUqZ", "Lithium", "uXXizFIs", "FerriteCore", "NNAgCjsB", "Entity Culling", "5ZwdcRci", "ImmediatelyFast", "2ecVyZ49", "Ksyxis"),
    COMFORT("Qulay", "Mini xarita, blok va ovqat haqida ma'lumot, oson sumka",
            "1bokaNcj", "Xaero's Minimap", "nvQzSEkH", "Jade", "EsAfCjCV", "AppleSkin", "aC3cM3Vq", "Mouse Tweaks"),
    BEAUTY("Chiroyli", "Shaderlar uchun Iris, jonli harakatlar va yorug'lik",
            "YL57xq9U", "Iris", "yBW8D80W", "LambDynamicLights", "MPCX6s5C", "Not Enough Animations"),
    FRIENDS("Do'stlar bilan", "Olamingizni LAN'ga ochsangiz, uzoqdagi do'stlar ham kira oladi",
            "qANg5Jrr", "e4mc");

    /** Drawing on a phone goes through a translator that these two are not made for. */
    private static final java.util.Set<String> NOT_ON_PHONES = java.util.Set.of("AANobbMI", "5ZwdcRci", "YL57xq9U");

    /** @param missing names of mods that have nothing for the version */
    record Result(Instances.Instance instance, java.util.List<String> missing) {
    }

    private final String title;
    private final String text;
    private final Map<String, String> mods = new LinkedHashMap<>();

    /** @param idsAndTitles Modrinth project ids, each followed by the mod's name */
    Pack(String title, String text, String... idsAndTitles) {
        this.title = title;
        this.text = text;
        for (int i = 0; i < idsAndTitles.length; i += 2) {
            mods.put(idsAndTitles[i], idsAndTitles[i + 1]);
        }
    }

    public String title() {
        return title;
    }

    public String text() {
        return text;
    }

    /** Project ids with names, only those that work here. */
    Map<String, String> mods(boolean phone) {
        Map<String, String> out = new LinkedHashMap<>(mods);
        if (phone) {
            out.keySet().removeAll(NOT_ON_PHONES);
        }
        return out;
    }

    public int size(boolean phone) {
        return mods(phone).size();
    }

    /** How many of its mods are among the installed ones. */
    public int have(java.util.List<Modrinth.Installed> installed, boolean phone) {
        return (int) installed.stream().map(Modrinth.Installed::projectId).filter(mods(phone).keySet()::contains).distinct().count();
    }

    /** What is in it, for the player to read. */
    public String names(boolean phone) {
        return String.join(", ", mods(phone).values());
    }
}
