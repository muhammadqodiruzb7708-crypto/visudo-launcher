package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Scaling;
import dev.visudo.launcher.core.Worlds.World;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Saved worlds. Each one knows its version and opens with it. */
final class WorldsView extends View {
    private static final String[] MODES = {"Omon qolish", "Ijodiy", "Sarguzasht", "Kuzatuvchi"};

    private List<World> worlds;
    private String problem;
    /** Versions the player picked by hand, per world folder. */
    private final Map<String, String> chosen = new HashMap<>();

    WorldsView(LauncherApp app) {
        super(app);
    }

    @Override
    Scene.Shot shot() {
        return Scene.Shot.WORLDS;
    }

    @Override
    void build(Table root) {
        Theme t = app.theme();
        root.pad(20, 40, 24, 40);
        Table head = app.header(root, "Yakka o'yin");
        head.add(app.button("+ Yangi dunyo", t.primary, this::create)).width(190).height(44);

        Table list = new Table();
        list.top();
        if (problem != null) {
            list.add(app.wrapped(problem, t.body, Theme.BAD)).growX().pad(30);
        } else if (worlds == null) {
            list.add(app.label("Dunyolar o'qilmoqda...", t.body, Theme.MUTED)).pad(30);
            load();
        } else if (worlds.isEmpty()) {
            list.add(app.wrapped("Hozircha dunyo yo'q. \"Yangi dunyo\" tugmasini bosing va versiyani tanlang.", t.body, Theme.MUTED)).growX().pad(30);
        } else {
            for (World w : worlds) {
                list.add(row(w)).growX().padBottom(8).padRight(10).row();
            }
        }
        root.add(app.scroll(list)).grow();
    }

    private void load() {
        app.jobs.run(app.launcher::worlds, found -> {
            worlds = found;
            app.rebuild();
        }, message -> {
            problem = message;
            app.rebuild();
        });
    }

    private Table row(World w) {
        Theme t = app.theme();
        Table row = new Table();
        row.setBackground(t.card);
        row.add(icon(w)).size(56).padRight(14);
        Table text = new Table();
        text.add(app.shortened(w.name(), t.name, Theme.TEXT)).growX().minWidth(0).left().row();
        String mode = w.hardcore() ? "Hardkor" : w.mode() >= 0 && w.mode() < MODES.length ? MODES[w.mode()] : "";
        String where = w.external() ? "  ·  rasmiy launcherdan" : "";
        text.add(app.shortened(mode + "  ·  " + when(w.lastPlayed()) + where, t.small, Theme.MUTED)).growX().minWidth(0).left();
        row.add(text).growX().minWidth(0);

        String version = chosen.getOrDefault(w.dir().toString(), w.version());
        boolean newer = w.version() != null && !w.version().equals(version);
        TextButton chip = app.button(version == null ? "Versiya?" : newer ? w.version() + " > " + version : version, t.chipButton, () -> pick(w));
        row.add(chip).height(38).minWidth(96).padLeft(10);
        row.add(app.button("O'ynash", t.primary, () -> open(w, version))).width(130).height(44).padLeft(8);
        return row;
    }

    private Actor icon(World w) {
        if (Files.isRegularFile(w.icon())) {
            try {
                byte[] data = Files.readAllBytes(w.icon());
                Pixmap p = new Pixmap(data, 0, data.length);
                Texture texture = new Texture(p);
                p.dispose();
                Image image = new Image(texture) {
                    @Override
                    protected void setStage(com.badlogic.gdx.scenes.scene2d.Stage stage) {
                        super.setStage(stage);
                        if (stage == null) {
                            texture.dispose();
                        }
                    }
                };
                image.setScaling(Scaling.fit);
                return image;
            } catch (java.io.IOException | RuntimeException e) {
                // Falls through to the letter.
            }
        }
        Label letter = app.label(w.name().isBlank() ? "?" : w.name().strip().substring(0, 1), app.theme().title, Theme.ACCENT);
        letter.getStyle().background = app.theme().chip;
        letter.setAlignment(Align.center);
        return letter;
    }

    private void pick(World w) {
        Dialogs.version(app, w.version() == null ? "Bu dunyo qaysi versiyada?" : "Qaysi versiyada ochilsin?", null,
                () -> app.launcher.choicesFor(w), v -> {
                    chosen.put(w.dir().toString(), v);
                    app.rebuild();
                });
    }

    private void open(World w, String version) {
        if (version == null) {
            pick(w);
            return;
        }
        if (w.version() != null && !w.version().equals(version)) {
            Dialogs.confirm(app, "Yangi versiyada ochish", "Dunyoning nusxasi " + version + " da ochiladi. "
                    + w.version() + " dagi asl dunyo o'z joyida, o'zgarmasdan qoladi.", "Nusxasini ochish", () -> start(w, version));
        } else {
            start(w, version);
        }
    }

    private void start(World w, String version) {
        Dialogs.start(app, p -> app.launcher.openWorld(w, version, p));
    }

    private void create() {
        Dialogs.version(app, "Yangi dunyo versiyasi", null, app.launcher::choices, v ->
                Dialogs.start(app, p -> app.launcher.play(v, p)));
    }

    static String when(long time) {
        if (time <= 0) {
            return "sanasi noma'lum";
        }
        LocalDate day = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate();
        long days = ChronoUnit.DAYS.between(day, LocalDate.now());
        if (days <= 0) {
            return "bugun";
        }
        return days == 1 ? "kecha" : days < 30 ? days + " kun oldin" : day.toString();
    }
}
