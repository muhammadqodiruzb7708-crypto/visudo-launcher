package dev.visudo.launcher.ui;

import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import dev.visudo.launcher.core.BuildInfo;
import dev.visudo.launcher.core.NewWorld;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** Everything the game's own "create world" screen asks, asked here: the world then opens by itself. */
final class NewWorldView extends View {
    private String name = "Yangi olam";
    private String seed = "";
    private NewWorld.Mode mode = NewWorld.Mode.SURVIVAL;
    private NewWorld.Difficulty difficulty = NewWorld.Difficulty.NORMAL;
    private NewWorld.Kind kind = NewWorld.Kind.NORMAL;
    private boolean cheats;
    private boolean chest;
    private String version;
    /** True for versions before 1.20: they start in their own menu and make the world there. */
    private boolean old;

    /** True when the world is for a room of friends and not for this player alone. */
    private final boolean room;

    NewWorldView(LauncherApp app) {
        this(app, false);
    }

    NewWorldView(LauncherApp app, boolean room) {
        super(app);
        this.room = room;
        if (room) {
            name = "Do'stlar xonasi";
        }
    }

    @Override
    Ambience.Place place() {
        return Ambience.Place.NEW_WORLD;
    }

    @Override
    Scene.Shot shot() {
        return Scene.Shot.HOME;
    }

    @Override
    boolean besideFigure() {
        return true;
    }

    @Override
    void build(Table root) {
        Theme t = app.theme();
        Table head = app.header(root, room ? "Yangi xona" : "Yangi olam");
        head.add(app.button(version == null ? "..." : version, t.chipButton, () -> Dialogs.version(app, "Qaysi versiyada?", null,
                app.launcher::choices, this::choose))).height(40).minWidth(100).padRight(10);

        if (old && room) {
            root.add(app.wrapped("Xonalar 1.20 va undan yangi versiyalarda ishlaydi. Boshqa versiyani tanlang.", t.body, Theme.MUTED)).growX().padTop(6).row();
            root.add().grow();
            return;
        }
        if (old) {
            root.add(app.wrapped(version + " eski versiya: u olamga to'g'ridan-to'g'ri kirita olmaydi. O'yin ochiladi, olamni o'sha yerda yaratasiz. "
                    + "Keyin u \"Olamlar\" ro'yxatida ham chiqadi.", app.theme().body, Theme.MUTED)).growX().padTop(6).row();
            root.add().grow().row();
            root.add(app.iconButton(Icons.PLAY, "O'yinni ochish", t.primary, () -> FlightView.start(app, new Space.Planet("Minecraft " + version, version.hashCode(), Space.Kind.EARTH), version,
                            p -> app.launcher.play(version, p))))
                    .growX().height(50).padRight(8);
            return;
        }
        Table form = new Table();
        form.top().left();
        Table fields = new Table();
        TextField title = new TextField(name, t.field);
        title.setMessageText(room ? "Xona nomi" : "Olam nomi");
        title.setMaxLength(40);
        title.setTextFieldListener((f, c) -> name = f.getText());
        TextField number = new TextField(seed, t.field);
        number.setMessageText("Urug' (seed), ixtiyoriy");
        number.setMaxLength(40);
        number.setTextFieldListener((f, c) -> seed = f.getText());
        fields.add(title).growX().uniformX().height(44).padRight(8);
        fields.add(number).growX().uniformX().height(44);
        form.add(fields).growX().padBottom(10).row();

        choice(form, "O'yin turi", List.of(NewWorld.Mode.values()), NewWorld.Mode::title, mode, m -> mode = m);
        if (mode != NewWorld.Mode.HARDCORE) {
            choice(form, "Qiyinlik", List.of(NewWorld.Difficulty.values()), NewWorld.Difficulty::title, difficulty, d -> difficulty = d);
        }
        choice(form, "Yer", List.of(NewWorld.Kind.values()), NewWorld.Kind::title, kind, k -> kind = k);
        Table extra = new Table();
        extra.add(flag("Buyruqlar (cheat)", cheats, () -> cheats = !cheats)).height(38).growX().uniformX().padRight(6);
        extra.add(flag("Bonus sandiq", chest, () -> chest = !chest)).height(38).growX().uniformX();
        form.add(extra).growX().padTop(2).row();
        root.add(app.scroll(form)).grow().padRight(8).row();

        TextButton go = app.iconButton(room ? Icons.ROOM : Icons.PLAY, room ? "Xonani ochish" : "Yaratish va kirish", t.primary, this::create);
        root.add(go).growX().height(50).padTop(8).padRight(8);

        if (version == null) {
            app.jobs.run(app.launcher::playVersion, this::choose, app::fail);
        }
    }

    private void choose(String wanted) {
        app.jobs.run(() -> app.launcher.makesWorlds(wanted), can -> {
            version = wanted;
            old = !can;
            app.refreshed(this);
        }, app::fail);
    }

    private <T> void choice(Table form, String title, List<T> all, Function<T, String> text, T now, Consumer<T> set) {
        Theme t = app.theme();
        form.add(app.label(title, t.small, Theme.MUTED)).left().padBottom(4).row();
        Table line = new Table();
        for (T one : all) {
            line.add(app.button(text.apply(one), one == now ? t.primary : t.line, () -> {
                set.accept(one);
                app.rebuild();
            })).height(38).growX().padRight(one == all.get(all.size() - 1) ? 0 : 6);
        }
        form.add(line).growX().padBottom(8).row();
    }

    private TextButton flag(String text, boolean on, Runnable change) {
        Theme t = app.theme();
        return app.iconButton(on ? Icons.YES : Icons.NO, text, on ? t.primary : t.line, () -> {
            change.run();
            app.rebuild();
        });
    }

    private void create() {
        if (version == null) {
            return;
        }
        NewWorld world = new NewWorld(name.isBlank() ? "Yangi olam" : name, mode, difficulty, kind, seed, cheats, chest);
        String chosen = version;
        if (room) {
            app.jobs.run(() -> app.launcher.rooms().create(world, chosen), r -> {
                app.open(new RoomsView(app));
                app.say(r.name() + " tayyor. Kod: " + r.code() + ". Uni do'stlaringizga yuboring.", Theme.GOOD);
            }, app::fail);
            return;
        }
        if (app.launcher.accounts().current() == null) {
            app.open(new AccountView(app));
            app.say(BuildInfo.DEMO ? "O'z olamingiz uchun Microsoft bilan kiring. Hozircha rasmiy demo olam ochiladi."
                    : "O'z olamingizni ochish uchun Microsoft bilan kiring.", Theme.GOLD);
            return;
        }
        FlightView.start(app, new Space.Planet(world.name(), world.name().hashCode(), mode == NewWorld.Mode.HARDCORE ? Space.Kind.HARDCORE : Space.Kind.EARTH),
                chosen, p -> app.launcher.createWorld(world, chosen, p));
    }
}
