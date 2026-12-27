package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import dev.visudo.launcher.core.Rooms;
import dev.visudo.launcher.core.Visudo;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Rooms of friends: a common world for each, open whenever somebody wants to play. */
final class RoomsView extends View {
    private static final float ASK_SECONDS = 12;

    private final Map<String, Rooms.Now> states = new HashMap<>();
    private final Map<String, String> problems = new HashMap<>();
    /** The room this player was just a guest in; asks once whether to go on when its host has left. */
    private Rooms.Room visited;
    private boolean begun;
    private float asked = ASK_SECONDS;

    RoomsView(LauncherApp app) {
        super(app);
    }

    @Override
    Ambience.Place place() {
        return Ambience.Place.ROOMS;
    }

    @Override
    Scene.Shot shot() {
        return Scene.Shot.SERVERS;
    }

    @Override
    View fresh() {
        return new RoomsView(app);
    }

    @Override
    void build(Table root) {
        Theme t = app.theme();
        if (!begun) {
            begun = true;
            visited = app.launcher.takeVisited();
        }
        Visudo visudo = app.launcher.visudo();
        boolean ready = visudo.online() && visudo.current() != null;
        Table head = app.header(root, "Xonalar");
        if (ready) {
            head.add(app.button("Kod bilan", t.normal, this::code)).width(130).height(44).padRight(8);
            head.add(app.iconButton(Icons.PLUS, "Yangi xona", t.primary, () -> app.open(new NewWorldView(app, true)))).height(44);
        }
        Table list = new Table();
        list.top();
        List<Rooms.Room> rooms = app.launcher.rooms().all();
        if (!visudo.online()) {
            setUp(list, "Xonalar uchun Visudo serveri kerak", "Xona olami shu kichik server xotirasida turadi va kirgan o'yinchiga beriladi. "
                    + "O'yin unda ishlamaydi, kompyuter yoqib qo'yish shart emas. Uni bir marta, bepul ochasiz: docs/VISUDO-SERVER.md.",
                    "Manzilini yozish", () -> Dialogs.visudoServer(app));
        } else if (visudo.current() == null) {
            setUp(list, "Avval Visudo profilini oching", "Do'stlaringiz sizni shu ism bilan ko'radi. Parol va e-pochta so'ralmaydi.",
                    "Akkaunt", () -> app.open(new AccountView(app)));
        } else if (rooms.isEmpty()) {
            list.add(app.wrapped("Xona ochsangiz, do'stlaringiz unga istagan vaqtda kiradi, sizni kutish shart emas. Birinchi kirgan o'yinchi olamni ochadi, "
                    + "qolganlar unga qo'shiladi. U chiqsa, olam saqlanib, keyingi o'yinchiga o'tadi.", t.body, Theme.MUTED)).growX().pad(24).row();
        }
        for (Rooms.Room r : rooms) {
            list.add(row(r, ready)).growX().padBottom(8).padRight(10).row();
        }
        ScrollPane pane = app.scroll(list);
        root.add(pane).grow();
        if (ready) {
            pane.addAction(Actions.forever(Actions.sequence(Actions.run(() -> {
                asked += 1;
                if (asked > ASK_SECONDS) {
                    asked = 0;
                    ask();
                }
            }), Actions.delay(1))));
        }
    }

    private void setUp(Table list, String title, String text, String button, Runnable action) {
        Theme t = app.theme();
        Table card = new Table();
        card.setBackground(t.card);
        card.add(app.label(title, t.name, Theme.TEXT)).left().row();
        card.add(app.wrapped(text, t.small, Theme.MUTED)).growX().left().padTop(4).padBottom(10).row();
        card.add(app.button(button, t.primary, action)).minWidth(170).height(44).left();
        list.add(card).growX().padBottom(8).padRight(10).row();
    }

    private Table row(Rooms.Room r, boolean ready) {
        Theme t = app.theme();
        Table row = new Table();
        row.setBackground(t.card);
        Rooms.Now now = states.get(r.code());
        String problem = problems.get(r.code());
        boolean open = now != null && now.open();
        row.add(app.sign(Icons.ROOM, t.iconBig, open ? new Color(Theme.GOOD) : Theme.ACCENT)).width(44).padLeft(4).padRight(12);
        Table words = new Table();
        words.add(app.shortened(r.name(), t.name, Theme.TEXT)).growX().minWidth(0).left().row();
        words.add(app.shortened(problem != null ? problem : now == null ? ready ? "So'ralmoqda..." : "" : text(now), t.small,
                problem != null ? new Color(Theme.BAD) : open ? new Color(Theme.GOOD) : Theme.MUTED)).growX().minWidth(0).left();
        row.add(words).growX().minWidth(0);
        row.add(app.label(r.version(), t.small, Theme.GOLD)).padLeft(10).padRight(12);
        row.add(app.iconButton(Icons.SEND, "", t.normal, () -> invite(r))).size(48, 44).padRight(6);
        row.add(app.button("Kirish", t.primary, () -> enter(r))).width(110).height(44);
        row.add(app.button("X", t.quiet, () -> remove(r, now != null && now.mine()))).width(40).height(44).padLeft(4);
        return row;
    }

    private static String text(Rooms.Now now) {
        return switch (now.state()) {
            case "open" -> now.host() + (now.players() > 1 ? " va yana " + (now.players() - 1) + " o'yinchi ichkarida" : " ichkarida");
            case "opening" -> now.host() + " olamni ochyapti";
            case "saving" -> now.host() + " chiqdi, olam saqlanmoqda";
            default -> "Bo'sh · kirsangiz, olam siz uchun ochiladi";
        };
    }

    private void ask() {
        for (Rooms.Room r : app.launcher.rooms().all()) {
            app.jobs.run(() -> app.launcher.rooms().now(r), now -> {
                boolean news = !now.equals(states.put(r.code(), now)) | problems.remove(r.code()) != null;
                if (news) {
                    app.refreshed(this);
                }
                if (visited != null && visited.code().equals(r.code()) && app.view() == this) {
                    visited = null;
                    if (!now.open()) {
                        goOn(r, now);
                    }
                }
            }, message -> {
                if (!message.equals(problems.put(r.code(), message))) {
                    app.refreshed(this);
                }
            });
        }
    }

    /** The one with the world has left. It goes on with whoever wants to. */
    private void goOn(Rooms.Room r, Rooms.Now now) {
        Dialogs.confirm(app, r.name(), (now.host().isEmpty() ? "Olamni ochgan o'yinchi chiqdi." : now.host() + " chiqdi.")
                + " Olam saqlanadi, davom ettirsangiz, endi siz ochasiz va qolganlar sizga qo'shiladi.", "Davom etish", () -> enter(r));
    }

    void enter(Rooms.Room r) {
        FlightView.start(app, new Space.Planet(r.name(), r.code().hashCode(), Space.Kind.SERVER), r.version(), p -> app.launcher.enterRoom(r, p));
    }

    private void invite(Rooms.Room r) {
        String text = app.launcher.rooms().invitation(r);
        if (!app.platform.share(text)) {
            Gdx.app.getClipboard().setContents(text);
            app.say("Taklif nusxalandi, do'stingizga yuboring. Kod: " + r.code(), Theme.GOOD);
        }
    }

    private void remove(Rooms.Room r, boolean mine) {
        app.overlay(app::closeOverlay, p -> {
            Theme t = app.theme();
            p.add(app.label(r.name(), t.title, Theme.TEXT)).left().padBottom(10).row();
            p.add(app.wrapped("Kod: " + r.code() + ". Ro'yxatdan olsangiz, xona do'stlaringizda qoladi va kod bilan qaytib kira olasiz.",
                    t.body, Theme.MUTED)).width(460).padBottom(14).row();
            p.add(app.button("Ro'yxatdan olish", t.line, () -> {
                app.closeOverlay();
                app.jobs.run(() -> {
                    app.launcher.rooms().forget(r);
                    return null;
                }, x -> app.rebuild(), app::fail);
            })).width(460).height(44).padBottom(6).row();
            if (mine) {
                p.add(app.button("Xonani hammaga o'chirish", t.line, () -> Dialogs.confirm(app, "Butunlay o'chirilsinmi?",
                        r.name() + " olami serverdan ham o'chadi. Buni qaytarib bo'lmaydi.", "O'chirish", () -> app.jobs.run(() -> {
                            app.launcher.rooms().delete(r);
                            return null;
                        }, x -> app.rebuild(), app::fail)))).width(460).height(44).padBottom(6).row();
            }
            p.add(app.button("Yopish", t.normal, app::closeOverlay)).width(140).height(42).padTop(6).right();
        });
    }

    private void code() {
        String copied = Gdx.app.getClipboard().getContents();
        if (Rooms.isIn(copied)) {
            take(copied);
            return;
        }
        Dialogs.ask(app, "Do'stingiz bergan kod", "Xabarni to'liq nusxalab, shu tugmani qayta bossangiz ham bo'ladi.", "Masalan: K7PM2XQA", "", null,
                "Qo'shish", this::take);
    }

    /** Takes a friend's room into the list. */
    void take(String text) {
        app.jobs.run(() -> app.launcher.rooms().add(text), r -> {
            app.closeOverlay();
            asked = ASK_SECONDS;
            app.refreshed(this);
            app.say(r.name() + " qo'shildi. Endi istagan vaqtda kirasiz.", Theme.GOOD);
        }, app::fail);
    }
}
