package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.utils.Align;
import dev.visudo.launcher.core.Account;
import dev.visudo.launcher.core.BuildInfo;

/** The first screen: a plain menu on the left, the player on the right. */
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

        Table menu = new Table();
        Label logo = app.label("VISUDO", t.logo, Theme.TEXT);
        menu.add(logo).left().padBottom(-6).row();
        menu.add(app.label("LAUNCHER", t.title, Theme.ACCENT)).left().padLeft(3).padBottom(app.platform.touch() ? 12 : 26).row();

        TextButton play = app.button(account == null && BuildInfo.DEMO && app.launcher.canPlay() ? "O'ynash (demo)" : "O'ynash", t.primary, () -> {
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
        first.add(choose).width(92).growY().padLeft(6);
        menu.add(first).width(340).height(54).padBottom(8).row();
        item(menu, "Yakka o'yin", () -> app.open(new WorldsView(app)));
        item(menu, "Serverlar", () -> app.open(new ServersView(app)));
        item(menu, "Modlar va resurslar", () -> app.open(new ContentView(app)));
        Table last = new Table();
        last.add(app.button("Sozlamalar", t.normal, () -> app.open(new SettingsView(app)))).grow().uniformX();
        last.add(app.button("Chiqish", t.normal, () -> Gdx.app.exit())).grow().uniformX().padLeft(8);
        menu.add(last).width(340).height(48).padTop(10).row();

        root.pad(app.platform.touch() ? 8 : 18, 44, app.platform.touch() ? 6 : 12, 22);
        Table top = new Table();
        top.add().growX();
        if (account == null) {
            top.add(app.button("Akkauntga kirish", t.chipButton, () -> Dialogs.login(app))).height(36);
        } else {
            Label name = app.label(account.name(), t.body, Theme.TEXT);
            Label.LabelStyle style = new Label.LabelStyle(name.getStyle());
            style.background = t.chip;
            name.setStyle(style);
            top.add(name).height(36);
        }
        root.add(top).growX().row();
        root.add(menu).left().expand().row();
        Table bottom = new Table();
        bottom.add(app.label(BuildInfo.NAME + " " + BuildInfo.VERSION, t.small, Theme.MUTED)).left().expandX();
        bottom.add(app.label("Rasmiy Minecraft mahsuloti emas. Mojang yoki Microsoft bilan bog'liq emas.", t.small, Theme.MUTED)).align(Align.right);
        root.add(bottom).growX();

        if (version == null) {
            app.jobs.run(app.launcher::playVersion, v -> {
                version = v;
                choose.setText(v);
            }, message -> app.say(message, Theme.BAD));
        }
    }

    private void item(Table menu, String text, Runnable action) {
        menu.add(app.button(text, app.theme().normal, action)).width(340).height(48).padBottom(8).row();
    }
}
