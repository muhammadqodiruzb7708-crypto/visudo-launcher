package dev.visudo.launcher.core;

/** What draws the game on a phone: the game speaks desktop OpenGL, a phone does not. */
public enum Renderer {
    AUTO("Avtomatik"),
    MOBILE_GLUES("MobileGlues"),
    KRYPTON("Krypton (eski telefon)"),
    ZINK("Zink (Vulkan)");

    private final String title;

    Renderer(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
