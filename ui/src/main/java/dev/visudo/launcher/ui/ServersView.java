package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import dev.visudo.launcher.core.LanGames;
import dev.visudo.launcher.core.Launcher.Probe;
import dev.visudo.launcher.core.Servers.Server;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The server list. Every server is asked for its version, and joined with exactly that one. */
final class ServersView extends View {
    private final Map<String, Probe> answers = new HashMap<>();
    private final Map<String, String> problems = new HashMap<>();

    /** Listens for worlds opened to LAN while this screen is open; null when the network does not allow it. */
    private LanGames lan;
    private boolean listening;
    private List<LanGames.Game> friends = List.of();

    ServersView(LauncherApp app) {
        super(app);
    }

    @Override
    void closed() {
        listening = false;
        app.platform.lan(false);
        if (lan != null) {
            lan.close();
            lan = null;
        }
    }

    private void listen() {
        listening = true;
        app.platform.lan(true);
        app.jobs.run(app.launcher::lanGames, l -> {
            if (listening) {
                lan = l;
            } else {
                l.close();
            }
        }, message -> { });
    }

    @Override
    Scene.Shot shot() {
        return Scene.Shot.SERVERS;
    }

    @Override
    void build(Table root) {
        Theme t = app.theme();
        if (!listening) {
            listen();
        }
        Table head = app.header(root, "Serverga kirish");
        head.add(app.button("Yangilash", t.normal, () -> app.open(new ServersView(app)))).width(150).height(44).padRight(8);
        head.add(app.iconButton(Icons.PLUS, "Server", t.primary, () -> Dialogs.server(app, app::rebuild))).width(150).height(44);

        Table list = new Table();
        list.top();
        lanRows(list);
        List<Server> servers = app.launcher.servers().all();
        if (servers.isEmpty()) {
            list.add(app.wrapped("Server qo'shing: launcher uning versiyasini o'zi aniqlaydi, yuklab oladi va sizni kiritadi.",
                    t.body, Theme.MUTED)).growX().pad(30);
        }
        for (Server s : servers) {
            list.add(row(s, false)).growX().padBottom(8).padRight(10).row();
        }
        ScrollPane pane = app.scroll(list);
        root.add(pane).grow();
        // Friends come and go while the screen is open.
        pane.addAction(Actions.forever(Actions.sequence(Actions.delay(1), Actions.run(() -> {
            List<LanGames.Game> now = lan == null ? List.of() : lan.now();
            if (!now.equals(friends)) {
                friends = now;
                app.rebuild();
            }
        }))));
    }

    /** Worlds that friends in the same network have opened. */
    private void lanRows(Table list) {
        Theme t = app.theme();
        Table title = new Table();
        title.add(app.sign(Icons.LAN, t.icon, Theme.ACCENT)).padRight(8);
        title.add(app.label("Yaqindagi do'stlar (LAN)", t.button, Theme.TEXT));
        list.add(title).left().padBottom(6).row();
        if (friends.isEmpty()) {
            list.add(app.wrapped("Bir Wi-Fi'dagi do'stingiz olamini LAN'ga ochsa, shu yerda o'zi chiqadi. O'yinda: Esc (Pauza) → \"Open to LAN\".",
                    t.small, Theme.MUTED)).growX().padBottom(12).row();
        }
        for (LanGames.Game g : friends) {
            list.add(row(new Server(g.name().isEmpty() ? g.address() : g.name(), g.address(), null), true)).growX().padBottom(8).padRight(10).row();
        }
        list.add(app.label("Serverlar", t.button, Theme.TEXT)).left().padTop(4).padBottom(6).row();
    }

    /** @param friend true for a world of the local network: it is not kept in the list */
    private Table row(Server s, boolean friend) {
        Theme t = app.theme();
        Table row = new Table();
        row.setBackground(t.card);
        Label line = app.shortened("So'ralmoqda...", t.small, Theme.MUTED);
        Label players = app.label("", t.small, Theme.MUTED);
        Table text = new Table();
        text.add(app.shortened(s.name(), t.name, Theme.TEXT)).growX().minWidth(0).left().row();
        text.add(line).growX().minWidth(0).left().row();
        text.add(players).left();
        row.add(text).growX().minWidth(0);
        TextButton chip = app.button(s.version() == null ? "avto" : s.version(), t.chipButton, () -> {
            if (!friend) {
                pick(s);
            }
        });
        row.add(chip).height(38).minWidth(110).padLeft(10);
        row.add(app.button("Kirish", t.primary, () -> Dialogs.start(app, p -> app.launcher.joinServer(s, p)))).width(120).height(44).padLeft(8);
        if (!friend) {
            row.add(app.button("X", t.quiet, () -> Dialogs.confirm(app, "Serverni o'chirish", s.name() + " ro'yxatdan olib tashlanadi.",
                    "Olib tashlash", () -> remove(s)))).width(40).height(44).padLeft(4);
        }

        Runnable show = () -> {
            Probe p = answers.get(s.address());
            if (p != null) {
                line.setText(p.status().motd().replace('\n', ' '));
                players.setText(p.status().online() + " / " + p.status().max() + " o'yinchi  ·  " + p.status().latencyMs() + " ms");
                players.setColor(new Color(Theme.GOOD));
                if (s.version() == null) {
                    chip.setText(p.version() == null ? "Versiya?" : "avto: " + p.version());
                }
            } else if (problems.containsKey(s.address())) {
                line.setText(problems.get(s.address()));
                line.setColor(new Color(Theme.BAD));
            }
        };
        if (answers.containsKey(s.address()) || problems.containsKey(s.address())) {
            show.run();
        } else {
            app.jobs.run(() -> app.launcher.probe(s.address()), answer -> {
                answers.put(s.address(), answer);
                show.run();
            }, message -> {
                problems.put(s.address(), "Server javob bermadi");
                show.run();
            });
        }
        return row;
    }

    private void pick(Server s) {
        Dialogs.version(app, "Server versiyasi", "Avtomatik aniqlash", app.launcher::choices, v -> change(s, new Server(s.name(), s.address(), v)));
    }

    private void change(Server old, Server now) {
        app.jobs.run(() -> {
            app.launcher.servers().replace(old, now);
            return null;
        }, x -> app.rebuild(), app::fail);
    }

    private void remove(Server s) {
        app.jobs.run(() -> {
            app.launcher.servers().remove(s);
            return null;
        }, x -> app.rebuild(), app::fail);
    }
}
