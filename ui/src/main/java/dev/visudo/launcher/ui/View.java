package dev.visudo.launcher.ui;

import com.badlogic.gdx.scenes.scene2d.ui.Table;

/** One screen. It is built again when the window changes its scale, so everything worth keeping lives in fields. */
abstract class View {
    final LauncherApp app;

    View(LauncherApp app) {
        this.app = app;
    }

    /** Where in the field the camera goes; not asked when the screen is in {@link #space}. */
    Scene.Shot shot() {
        return Scene.Shot.HOME;
    }

    /** What this screen sounds like. */
    Ambience.Place place() {
        return Ambience.Place.HOME;
    }

    /** True for screens on the other side of the black hole, among the worlds. */
    boolean space() {
        return false;
    }

    /** True when the screen has no pane of its own and lies freely over the picture. */
    boolean open() {
        return space();
    }

    /** What the back key does. */
    void back() {
        app.home();
    }

    /** Somebody tapped the picture itself, -1..1. */
    void tapped(float x, float y) {
    }

    /** Called before every picture. */
    void frame(float dt) {
    }

    abstract void build(Table root);

    /** True when the page should leave the player's figure in sight. */
    boolean besideFigure() {
        return false;
    }

    /** The same screen with everything asked again; worlds may have changed while playing. */
    View fresh() {
        return this;
    }

    /** Called when another screen takes its place. */
    void closed() {
    }

    /** Files dropped onto the window. */
    void filesDropped(java.util.List<java.nio.file.Path> files) {
        app.say("Fayl qo'shish uchun avval \"Modlar va resurslar\" bo'limini oching.", Theme.GOLD);
    }
}
