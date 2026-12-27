package dev.visudo.launcher.ui;

import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ProgressBar;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import dev.visudo.launcher.core.Arrival;
import dev.visudo.launcher.core.BuildInfo;
import dev.visudo.launcher.core.GameSession;
import dev.visudo.launcher.core.Progress;
import java.util.Locale;

/** On the way into a world: no window with a bar in the middle, only the planet coming closer while everything gets ready. */
final class FlightView extends View {
    private static final float FADE_SECONDS = 0.8f;
    private static final float LANDED_SECONDS = 2.5f;

    private final Space.Planet planet;
    private final String detail;
    private final View from;
    private final Progress progress = new Progress();
    private GameSession session;
    private boolean landing;
    private float landed;
    private boolean over;
    private boolean flown;
    private float sinceStart;
    /** How much of the game's window we still cover, on a computer. */
    private float cover;
    private float speed;
    private long before;
    private float window;
    private float shown;
    private Label stage;
    private ProgressBar bar;

    private FlightView(LauncherApp app, View from, Space.Planet planet, String detail) {
        super(app);
        this.from = from;
        this.planet = planet;
        this.detail = detail;
    }

    /** Flies there and starts the game. Without an account only a test build has something to start. */
    static void start(LauncherApp app, Space.Planet planet, String detail, Dialogs.Work<GameSession> work) {
        if (app.launcher.accounts().current() == null && !BuildInfo.DEMO) {
            app.open(new AccountView(app));
            return;
        }
        FlightView flight = new FlightView(app, app.view(), planet, detail);
        app.open(flight);
        app.jobs.run(() -> work.run(flight.progress), flight::started, flight::failed);
    }

    private void started(GameSession game) {
        session = game;
        app.started(game);
    }

    private void failed(String message) {
        if (!over) {
            over = true;
            app.open(from.fresh());
            if (!progress.cancelled()) {
                app.fail(message);
            }
        }
    }

    @Override
    Ambience.Place place() {
        return Ambience.Place.FLIGHT;
    }

    @Override
    boolean space() {
        return true;
    }

    /** Where the player comes back to after the game. */
    @Override
    View fresh() {
        return from.fresh();
    }

    @Override
    void back() {
        if (session == null) {
            over = true;
            progress.cancel();
            app.open(from.fresh());
        } else if (cover > 0) {
            // Whoever does not want to wait may look at the game's own window.
            arrived();
        }
    }

    /** True from the moment the game itself comes into sight. */
    boolean landing() {
        return landing;
    }

    /** 0..1: how much of the way is done. */
    float way() {
        return shown;
    }

    private void arrived() {
        if (!landing) {
            landing = true;
            app.sound().land();
            app.space.land();
        }
    }

    @Override
    void build(Table root) {
        Theme t = app.theme();
        if (!flown) {
            flown = true;
            app.space.fly(planet);
        }
        root.pad(18, 26, 20, 26);
        Table top = new Table();
        top.add().growX();
        if (session == null) {
            top.add(app.iconButton(Icons.NO, "", t.chipButton, this::back)).size(44, 40);
        }
        root.add(top).growX().row();
        root.add().grow().row();
        Table words = new Table();
        words.add(app.shortened(planet.name(), t.title, Theme.TEXT)).left().growX().minWidth(0);
        words.add(app.label(detail == null ? "" : detail, t.small, Theme.ACCENT)).right().bottom().padBottom(4).row();
        bar = new ProgressBar(0, 1, 0.001f, false, t.progress);
        bar.setValue(shown);
        words.add(bar).growX().height(8).colspan(2).padTop(4).padBottom(6).row();
        stage = app.shortened(" ", t.small, Theme.MUTED);
        words.add(stage).left().growX().minWidth(0).colspan(2);
        root.add(words).width(Math.min(520, app.width() - 60)).bottom();
    }

    @Override
    void frame(float dt) {
        if (stage == null) {
            return;
        }
        Arrival arrival = session == null ? null : session.arrival();
        float wanted;
        if (arrival != null) {
            stage.setText(arrival.stage());
            wanted = 0.4f + 0.6f * arrival.progress();
            sinceStart = arrival.joined() || !session.direct() ? sinceStart + dt : 0;
            if (arrival.seen() || arrival.failed() || sinceStart > (BuildInfo.DEMO || !session.direct() ? 2 : 10)) {
                arrived();
            }
            if (session.running()) {
                cover(dt);
            }
        } else {
            stage.setText(progress.stage() + amount(dt));
            // Getting ready is the smaller part of the way; a download fills it.
            wanted = session != null || progress.isStarting() ? 0.4f : 0.02f + 0.36f * Math.max(0, progress.fraction());
            if (progress.isStarting() && app.launcher.onPhone()) {
                // There the game opens over us at once and goes on with the clouds.
                arrived();
            }
        }
        landed = landing && session != null && cover == 0 ? landed + dt : 0;
        if (landed > LANDED_SECONDS) {
            // The player is in the game now; whoever looks at the launcher meanwhile finds the menu.
            app.open(from.fresh());
            return;
        }
        shown += (Math.max(shown, wanted) - shown) * (1 - (float) Math.exp(-4 * dt));
        bar.setValue(shown);
    }

    private void cover(float dt) {
        if (!session.direct()) {
            return;
        }
        if (!landing) {
            cover = 1;
            app.platform.cover(1);
        } else if (cover > 0) {
            cover = Math.max(0, cover - dt / FADE_SECONDS);
            app.platform.cover(cover);
        }
    }

    private String amount(float dt) {
        window += dt;
        long now = progress.done();
        if (window >= 0.7f) {
            speed = Math.max(0, now - before) / window;
            before = now;
            window = 0;
        }
        return progress.fraction() < 0 ? "" : String.format(Locale.ROOT, "   %.0f / %.0f MB   %.1f MB/s",
                now / 1048576f, progress.total() / 1048576f, speed / 1048576f);
    }
}
