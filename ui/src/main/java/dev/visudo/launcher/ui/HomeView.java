package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.utils.Scaling;
import dev.visudo.launcher.core.Account;
import dev.visudo.launcher.core.BuildInfo;
import dev.visudo.launcher.core.Launcher.Recent;
import dev.visudo.launcher.core.Settings;
import dev.visudo.launcher.core.Visudo;

/** The first screen: straight into a world or a server on the left, the player and Patrick on the right. */
final class HomeView extends View {
    /** What to go on with; null until it is known, and when there is nothing yet. */
    private Recent recent;
    private boolean asked;
    /** Only for the demo of a test build. */
    private String version;

    HomeView(LauncherApp app) {
        super(app);
    }

    @Override
    Scene.Shot shot() {
        return Scene.Shot.HOME;
    }

    @Override
    boolean open() {
        return true;
    }

    @Override
    View fresh() {
        return new HomeView(app);
    }

    @Override
    void build(Table root) {
        Theme t = app.theme();
        Account account = app.launcher.accounts().current();
        Visudo.Profile visudo = app.launcher.visudo().current();
        boolean touch = app.platform.touch();

        Table menu = new Table();
        menu.setBackground(t.panel);
        menu.pad(16, 20, 20, 20);
        Table title = new Table();
        title.add(new Image(t.mark, Scaling.fit)).size(66, 41).padRight(12).padLeft(2);
        title.add(app.label("VISUDO", t.title, Theme.TEXT)).left();
        title.add(app.label("LAUNCHER", t.small, Theme.ACCENT)).left().bottom().padLeft(9).padBottom(5).expandX();
        menu.add(title).growX().padTop(2).padBottom(touch ? 12 : 16).row();
        menu.add(main(account)).growX().height(76).padBottom(10).row();

        Table big = new Table();
        float tall = touch ? 88 : 96;
        big.add(app.tile(Icons.PLUS, "Yangi olam", () -> app.open(new NewWorldView(app)))).height(tall).growX().uniformX();
        big.add(app.tile(Icons.ROOM, "Xonalar", () -> app.open(new RoomsView(app)))).height(tall).growX().uniformX().padLeft(10);
        big.add(app.tile(Icons.ENTER, "Serverlar", () -> app.open(new ServersView(app)))).height(tall).growX().uniformX().padLeft(10);
        menu.add(big).growX().padBottom(10).row();

        Table small = new Table();
        small(small, Icons.WORLD, "Olamlar", () -> app.open(new WorldsView(app)));
        small(small, Icons.MODS, "Modlar", () -> app.open(new ContentView(app)));
        small(small, Icons.SETTINGS, "Sozlash", () -> app.open(new SettingsView(app)));
        menu.add(small).growX().row();

        root.pad(touch ? 14 : 20, touch ? 30 : 40, touch ? 8 : 12, touch ? 22 : 22);
        Table top = new Table();
        top.add().growX();
        boolean nobody = account == null && visudo == null;
        // The game knows the player by the Minecraft name, so that one comes first.
        top.add(app.iconButton(Icons.USER, nobody ? "Akkauntga kirish" : account != null ? account.name() : visudo.name(), t.chipButton,
                () -> app.open(new AccountView(app)))).height(40);
        Settings settings = app.launcher.settings();
        top.add(app.iconButton(Icons.LOOK, "", t.chipButton, () -> app.open(new LookView(app)))).size(44, 40).padLeft(8);
        top.add(app.iconButton(settings.sound > 0 ? Icons.SOUND : Icons.SILENCE, "", t.chipButton, () -> {
            settings.sound = settings.sound > 0 ? 0 : new Settings().sound;
            Dialogs.save(app);
            app.rebuild();
        })).size(44, 40).padLeft(8);
        if (!touch) {
            // A phone app is left with the phone's own gesture.
            top.add(app.iconButton(Icons.LEAVE, "", t.chipButton, () -> Gdx.app.exit())).size(44, 40).padLeft(8);
        }
        Table side = new Table();
        side.add(top).growX().expandY().top().row();
        Label note = app.label(BuildInfo.NAME + " " + BuildInfo.VERSION + "  ·  Mojang yoki Microsoft mahsuloti emas", t.small, Theme.TEXT);
        Table chip = new Table();
        chip.setBackground(t.tag);
        chip.add(note).pad(1, 4, 1, 4);
        side.add(chip).right();
        root.add(menu).width(touch ? 424 : 428).left().center();
        root.add(side).grow();

        if (!asked) {
            asked = true;
            app.jobs.run(app.launcher::recent, r -> {
                recent = r;
                app.refreshed(this);
            }, message -> { });
            if (account == null && BuildInfo.DEMO) {
                app.jobs.run(app.launcher::playVersion, v -> {
                    version = v;
                    app.refreshed(this);
                }, message -> app.say(message, Theme.BAD));
            }
        }
    }

    /** The big button: on with the last world or server, or the first world. */
    private TextButton main(Account account) {
        if (recent != null && recent.world() != null) {
            return hero("Davom etish", recent.world().name() + "  ·  " + recent.world().version(),
                    () -> FlightView.start(app, WorldsView.planet(recent.world()), recent.world().version(),
                            p -> app.launcher.openWorld(recent.world(), recent.world().version(), p)));
        }
        if (recent != null) {
            return hero("Davom etish", recent.server().name(), () -> FlightView.start(app, ServersView.planet(recent.server()), recent.server().address(),
                    p -> app.launcher.joinServer(recent.server(), p)));
        }
        if (account == null && BuildInfo.DEMO) {
            return hero("Demo olamga kirish", "Rasmiy sinov olami" + (version == null ? "" : "  ·  " + version), () -> {
                if (version != null) {
                    FlightView.start(app, new Space.Planet("Demo World", 7, Space.Kind.EARTH), version, p -> app.launcher.play(version, p));
                }
            });
        }
        return account == null ? hero("Boshlash", "Avval akkauntga kiring", () -> app.open(new AccountView(app)))
                : hero("Birinchi olamni yaratish", "Bir daqiqada tayyor", () -> app.open(new NewWorldView(app)));
    }

    private TextButton hero(String title, String text, Runnable action) {
        Theme t = app.theme();
        TextButton b = app.button(title, t.primary, action);
        b.clearChildren();
        b.add(app.sign(Icons.PLAY, t.iconBig, Theme.INK)).padLeft(6).padRight(14);
        Table words = new Table();
        words.add(app.label(title, t.title, Theme.INK)).left().row();
        words.add(app.shortened(text, t.small, Theme.INK)).left().growX().minWidth(0).padTop(-2);
        b.add(words).growX().minWidth(0);
        return b;
    }

    private void small(Table to, String sign, String text, Runnable action) {
        Theme t = app.theme();
        TextButton b = app.button(text, t.normal, action);
        b.clearChildren();
        b.add(app.sign(sign, t.icon, Theme.ACCENT)).padBottom(4).row();
        b.add(app.label(text, t.small, Theme.TEXT));
        boolean first = to.getCells().size == 0;
        to.add(b).height(62).growX().uniformX().padLeft(first ? 0 : 10);
    }
}
