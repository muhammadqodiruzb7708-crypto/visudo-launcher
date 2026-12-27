package dev.visudo.launcher.core;

/** The programs that load mods into the game. */
public enum Loader {
    NONE("Modlarsiz", "none"),
    FABRIC("Fabric", "fabric"),
    QUILT("Quilt", "quilt"),
    NEOFORGE("NeoForge", "neoforge"),
    FORGE("Forge", "forge");

    private final String title;
    final String id;

    Loader(String title, String id) {
        this.title = title;
        this.id = id;
    }

    public String title() {
        return title;
    }

    /** True for the two that come with their own installation program, which only a computer can run. */
    public boolean hasInstaller() {
        return this == NEOFORGE || this == FORGE;
    }

    static Loader of(String id) {
        for (Loader l : values()) {
            if (l.id.equals(id)) {
                return l;
            }
        }
        return NONE;
    }
}
