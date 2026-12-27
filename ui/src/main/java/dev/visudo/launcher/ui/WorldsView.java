package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.utils.Scaling;
import dev.visudo.launcher.core.Worlds.World;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Saved worlds, each a planet around one sun. A tap flies there; it opens with the version that made it. */
final class WorldsView extends View {
    private static final String[] MODES = {"Omon qolish", "Ijodiy", "Sarguzasht", "Kuzatuvchi"};
    /** One place around the sun is kept for the world that does not exist yet. */
    private static final int PER_PAGE = Space.MOST - 1;

    private List<World> worlds;
    private int page;
    private boolean shown;
    /** Versions the player picked by hand, per world folder. */
    private final Map<String, String> picked = new HashMap<>();

    WorldsView(LauncherApp app) {
        super(app);
    }

    static Space.Planet planet(World w) {
        return new Space.Planet(w.name(), w.dir().getFileName().toString().hashCode() * 31L + w.name().hashCode(),
                w.hardcore() ? Space.Kind.HARDCORE : Space.Kind.EARTH);
    }

    @Override
    Ambience.Place place() {
        return Ambience.Place.WORLDS;
    }

    @Override
    boolean space() {
        return true;
    }

    @Override
    View fresh() {
        return new WorldsView(app);
    }

    private List<World> onPage() {
        return worlds == null ? List.of() : worlds.subList(page * PER_PAGE, Math.min(worlds.size(), (page + 1) * PER_PAGE));
    }

    private void show() {
        if (app.view() != this) {
            // The player has gone on before the list was read.
            return;
        }
        List<Space.Planet> planets = new ArrayList<>();
        onPage().forEach(w -> planets.add(planet(w)));
        planets.add(new Space.Planet("Yangi olam", 3, Space.Kind.EMPTY));
        app.space.show(planets);
        app.refreshed(this);
    }

    @Override
    void build(Table root) {
        Theme t = app.theme();
        if (!shown) {
            shown = true;
            app.space.show(List.of());
            app.jobs.run(app.launcher::worlds, found -> {
                worlds = found;
                show();
            }, message -> {
                worlds = List.of();
                show();
                app.fail(message);
            });
        }
        int at = app.space.chosen();
        List<World> here = onPage();
        World chosen = at >= 0 && at < here.size() ? here.get(at) : null;

        root.pad(14, 22, 16, 22);
        Table head = new Table();
        head.add(app.iconButton(Icons.BACK, "", t.normal, this::back)).size(46, 42).padRight(12);
        head.add(app.label("Olamlar", t.title, Theme.TEXT)).left();
        head.add().growX();
        if (chosen == null) {
            head.add(app.iconButton(Icons.PLUS, "Yangi olam", t.primary, () -> app.open(new NewWorldView(app)))).width(170).height(44);
        }
        root.add(head).growX().row();
        if (chosen != null) {
            root.add(card(chosen)).width(Math.min(400, app.width() * 0.44f)).expand().right();
            return;
        }
        root.add().grow().row();
        Table foot = new Table();
        int pages = worlds == null ? 1 : Math.max(1, (worlds.size() + PER_PAGE - 1) / PER_PAGE);
        if (pages > 1) {
            foot.add(app.iconButton(Icons.BACK, "", t.normal, () -> turn(pages - 1, pages))).size(46, 40).padRight(10);
        }
        Table chip = new Table();
        chip.setBackground(t.tag);
        chip.add(app.label(worlds == null ? "Olamlar qidirilmoqda..." : worlds.isEmpty() ? "Hali olam yo'q. Kulrang sayyorani bosing"
                : "Sayyorani bosing" + (pages > 1 ? "  ·  " + (page + 1) + " / " + pages : ""), t.small, Theme.TEXT)).pad(3, 6, 3, 6);
        foot.add(chip);
        if (pages > 1) {
            foot.add(app.iconButton(Icons.FORWARD, "", t.normal, () -> turn(1, pages))).size(46, 40).padLeft(10);
        }
        root.add(foot);
    }

    private void turn(int by, int pages) {
        page = (page + by) % pages;
        show();
    }

    @Override
    void tapped(float x, float y) {
        if (worlds == null) {
            return;
        }
        int hit = app.space.hit(x, y);
        if (app.space.chosen() >= 0) {
            // Beside the planet: back to all of them.
            if (hit != app.space.chosen()) {
                leave();
            }
        } else if (hit >= onPage().size()) {
            app.open(new NewWorldView(app));
        } else if (hit >= 0) {
            app.space.choose(hit);
            app.rebuild();
        }
    }

    private void leave() {
        app.space.choose(-1);
        app.rebuild();
    }

    @Override
    void back() {
        if (app.space.chosen() >= 0) {
            leave();
        } else {
            app.home();
        }
    }

    private Table card(World w) {
        Theme t = app.theme();
        Table card = new Table();
        card.setBackground(t.panel);
        card.pad(18, 22, 20, 22);
        Table top = new Table();
        if (Files.isRegularFile(w.icon())) {
            Actor icon = icon(w);
            if (icon != null) {
                top.add(icon).size(52).padRight(14);
            }
        }
        top.add(app.shortened(w.name(), t.title, Theme.TEXT)).growX().minWidth(0).left();
        card.add(top).growX().padBottom(10).row();
        String mode = w.hardcore() ? "Hardkor" : w.mode() >= 0 && w.mode() < MODES.length ? MODES[w.mode()] : "";
        fact(card, "O'yin turi", mode);
        fact(card, "Oxirgi marta", when(w.lastPlayed()));
        if (w.external()) {
            fact(card, "Qayerdan", "Rasmiy launcher");
        }
        String version = picked.getOrDefault(w.dir().toString(), w.version());
        boolean newer = w.version() != null && !w.version().equals(version);
        Table line = new Table();
        line.add(app.label("Versiya", t.small, Theme.MUTED)).left().expandX();
        TextButton chip = app.button(version == null ? "Tanlang" : newer ? w.version() + " > " + version : version, t.chipButton, () -> pick(w));
        line.add(chip).height(36).minWidth(96);
        card.add(line).growX().padBottom(14).row();
        card.add(app.iconButton(Icons.PLAY, "Kirish", t.primary, () -> open(w, version))).growX().height(54);
        return card;
    }

    private void fact(Table card, String title, String text) {
        Theme t = app.theme();
        Table line = new Table();
        line.add(app.label(title, t.small, Theme.MUTED)).left().expandX();
        line.add(app.label(text, t.small, Theme.TEXT)).right();
        card.add(line).growX().height(26).row();
    }

    /** The picture the game keeps of a world, or null when it cannot be read. */
    private Actor icon(World w) {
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
            return null;
        }
    }

    private void pick(World w) {
        Dialogs.version(app, w.version() == null ? "Bu olam qaysi versiyada?" : "Qaysi versiyada ochilsin?", null,
                () -> app.launcher.choicesFor(w), v -> {
                    picked.put(w.dir().toString(), v);
                    app.rebuild();
                });
    }

    private void open(World w, String version) {
        if (version == null) {
            pick(w);
            return;
        }
        if (w.version() != null && !w.version().equals(version)) {
            Dialogs.confirm(app, "Yangi versiyada ochish", "Olamning nusxasi " + version + " da ochiladi. "
                    + w.version() + " dagi asl olam o'z joyida, o'zgarmasdan qoladi.", "Nusxasini ochish", () -> start(w, version));
        } else {
            start(w, version);
        }
    }

    private void start(World w, String version) {
        FlightView.start(app, planet(w), version, p -> app.launcher.openWorld(w, version, p));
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
