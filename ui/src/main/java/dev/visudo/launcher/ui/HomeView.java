package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import dev.visudo.launcher.core.Account;
import dev.visudo.launcher.core.BuildInfo;
import dev.visudo.launcher.core.Visudo;

/** The first screen: a pane of glass on the left, the player on the right. */
final class HomeView extends View {
    private String version;

    HomeView(LauncherApp app) {
        super(app);
    }

    @Override
    Scene.Shot shot() {
        return Scene.Shot.HOME;
    }

    @Override
    void build(Table root) {
        Theme t = app.theme();
        Account account = app.launcher.accounts().current();
        Visudo.Profile visudo = app.launcher.visudo().current();

        boolean touch = app.platform.touch();
        Table menu = new Table();
        menu.setBackground(t.panel);
        menu.pad(18, 20, 20, 20);
        Table title = new Table();
        title.add(app.label("VISUDO", t.logo, Theme.TEXT)).left();
        title.add(app.label("LAUNCHER", t.small, Theme.ACCENT)).left().bottom().padLeft(8).padBottom(13).expandX();
        menu.add(title).growX().colspan(2).padTop(-8).padBottom(touch ? 6 : 12).row();

        TextButton play = app.iconButton(Icons.PLAY, account == null && BuildInfo.DEMO ? "O'ynash (demo)" : "O'ynash", t.primary, () -> {
            if (version != null) {
                Dialogs.start(app, p -> app.launcher.play(version, p));
            }
        });
        TextButton choose = app.button(version == null ? "..." : version, t.chipButton, () -> Dialogs.version(app, "Qaysi versiya?",
                null, app.launcher::choices, picked -> {
                    app.launcher.settings().playVersion = picked == null ? "" : picked;
                    Dialogs.save(app);
                    app.home();
                }));
        Table first = new Table();
        first.add(play).grow();
        first.add(choose).width(104).growY().padLeft(10);
        menu.add(first).growX().height(58).colspan(2).padBottom(10).row();
        float tall = touch ? 86 : 96;
        menu.add(app.tile(Icons.WORLD, "Yakka o'yin", () -> app.open(new WorldsView(app)))).size(170, tall);
        menu.add(app.tile(Icons.SERVER, "Serverlar", () -> app.open(new ServersView(app)))).size(170, tall).padLeft(10).row();
        menu.add(app.tile(Icons.MODS, "Modlar", () -> app.open(new ContentView(app)))).size(170, tall).padTop(10);
        menu.add(app.tile(Icons.SETTINGS, "Sozlamalar", () -> app.open(new SettingsView(app)))).size(170, tall).padTop(10).padLeft(10).row();

        root.pad(touch ? 14 : 20, touch ? 36 : 40, touch ? 8 : 12, touch ? 24 : 22);
        Table top = new Table();
        top.add().growX();
        if (account == null && visudo == null) {
            top.add(app.iconButton(Icons.USER, "Akkauntga kirish", t.chipButton, () -> app.open(new AccountView(app)))).height(40);
        } else {
            // The game knows the player by the Minecraft name, so that one comes first.
            top.add(app.iconButton(Icons.USER, account != null ? account.name() : visudo.name(), t.chipButton,
                    () -> app.open(new AccountView(app)))).height(40);
        }
        if (!touch) {
            // A phone app is left with the phone's own gesture.
            top.add(app.iconButton(Icons.LEAVE, "", t.chipButton, () -> Gdx.app.exit())).size(44, 40).padLeft(8);
        }
        Table side = new Table();
        side.add(top).growX().expandY().top().row();
        Table note = new Table();
        note.setBackground(t.chip);
        note.add(app.label(BuildInfo.NAME + " " + BuildInfo.VERSION + "  ·  Rasmiy Minecraft mahsuloti emas", t.small, Theme.MUTED)).right().row();
        note.add(app.label("Mojang yoki Microsoft bilan bog'liq emas", t.small, Theme.MUTED)).right();
        side.add(note).right();
        root.add(menu).left().center();
        root.add(side).grow();

        if (version == null) {
            app.jobs.run(app.launcher::playVersion, v -> {
                version = v;
                choose.setText(v);
            }, message -> app.say(message, Theme.BAD));
        }
    }
}
