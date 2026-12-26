package dev.visudo.launcher.ui;

import com.badlogic.gdx.scenes.scene2d.ui.Table;

/** One screen. It is built again when the window changes its scale, so everything worth keeping lives in fields. */
abstract class View {
    final LauncherApp app;

    View(LauncherApp app) {
        this.app = app;
    }

    abstract Scene.Shot shot();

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
