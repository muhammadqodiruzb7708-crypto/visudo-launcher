package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import dev.visudo.launcher.core.Account;
import dev.visudo.launcher.core.BuildInfo;
import dev.visudo.launcher.core.LauncherException;
import dev.visudo.launcher.core.Visudo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Three ways to be somebody: Microsoft for the game itself, Visudo for a name and a skin, and playing without internet. */
final class AccountView extends View {
    AccountView(LauncherApp app) {
        super(app);
    }

    @Override
    Ambience.Place place() {
        return Ambience.Place.ACCOUNT;
    }

    @Override
    Scene.Shot shot() {
        return Scene.Shot.ACCOUNT;
    }

    /** The figure shows the skin that is being chosen. */
    @Override
    boolean besideFigure() {
        return true;
    }

    @Override
    void build(Table root) {
        app.header(root, "Akkaunt");
        Table list = new Table();
        list.top().left();
        Account account = app.launcher.accounts().current();
        microsoft(list, account);
        visudo(list, app.launcher.visudo().current());
        offline(list, account);
        root.add(app.scroll(list)).grow();
    }

    /** The first thing on the page: one tap opens Microsoft's own sign-in page. */
    private void microsoft(Table list, Account account) {
        Theme t = app.theme();
        if (account != null) {
            Table row = card(list, Icons.SHIELD, account.name(), "Microsoft · litsenziya tekshirilgan, hamma olam va serverlar ochiq");
            row.add(app.button("Chiqish", t.normal, () -> app.jobs.run(() -> {
                app.launcher.accounts().signOut();
                return null;
            }, x -> refresh(), app::fail))).size(150, 42).left();
            return;
        }
        boolean ready = app.launcher.accounts().enabled();
        TextButton go = app.button("", t.primary, () -> Dialogs.microsoft(app));
        go.clearChildren();
        go.add(app.sign(Icons.SHIELD, t.iconBig, Theme.INK)).padLeft(6).padRight(14);
        Table words = new Table();
        words.add(app.label("Microsoft bilan kirish", t.title, Theme.INK)).left().row();
        words.add(app.shortened(ready ? "To'g'ri Microsoft sahifasi ochiladi, keyin o'zi qaytadi" : "Avval ilova raqamini yozing", t.small, Theme.INK))
                .left().growX().minWidth(0).padTop(-2);
        go.add(words).growX().minWidth(0);
        list.add(go).growX().height(76).padBottom(6).padRight(10).row();
        Table small = new Table();
        small.add(app.wrapped("To'liq o'yin, serverlar va xonalar uchun. Minecraft: Java Edition sotib olingan akkaunt kerak.", t.small, Theme.MUTED)).growX();
        if (ready) {
            small.add(app.button("Kod bilan", t.chipButton, () -> Dialogs.withCode(app))).height(36).padLeft(8);
        }
        small.add(app.iconButton(Icons.KEY, "", t.chipButton, () -> Dialogs.application(app))).size(44, 36).padLeft(6);
        list.add(small).growX().padBottom(12).padRight(10).row();
    }

    private void visudo(Table list, Visudo.Profile p) {
        Theme t = app.theme();
        Visudo visudo = app.launcher.visudo();
        String who;
        if (p == null) {
            who = "Bepul: o'z ismingiz va o'z skiningiz.";
        } else if (visudo.skin() == null) {
            who = p.name() + " · skin tanlanmagan";
        } else if (!visudo.online()) {
            who = p.name() + " · skinni hozircha faqat o'zingiz ko'rasiz: Visudo serveri hali ulanmagan";
        } else if (p.minecraft() == null) {
            who = p.name() + " · boshqalar ko'rishi uchun Microsoft bilan bir marta kiring";
        } else {
            who = p.name() + " · skinni Visudo'dan kirganlar " + p.minecraft() + " ustida ko'radi";
        }
        Table row = card(list, Icons.SHIRT, "Visudo", who);
        if (p == null) {
            row.add(app.button("Yaratish", t.primary, this::create)).size(150, 42).left();
            if (visudo.online()) {
                row.add(app.button("Kalit bilan kirish", t.normal, this::openWithKey)).size(180, 42).padLeft(8);
            }
            return;
        }
        row.add(app.button(visudo.skin() == null ? "Skin tanlash" : "Almashtirish", visudo.skin() == null ? t.primary : t.normal,
                this::choose)).size(150, 42).left();
        if (visudo.skin() != null) {
            row.add(app.button(p.slim() ? "Qo'l: ingichka" : "Qo'l: oddiy", t.normal, () -> app.jobs.run(() -> visudo.shape(!p.slim()), x -> {
                refresh();
                send();
            }, app::fail))).size(150, 42).padLeft(8);
        }
        row.add(app.button("...", t.normal, () -> more(p))).size(50, 42).padLeft(8);
    }

    private void offline(Table list, Account account) {
        Theme t = app.theme();
        boolean demo = account == null && BuildInfo.DEMO;
        Table row = card(list, Icons.OFFLINE, "Offline", account != null
                ? account.name() + " · internet bo'lmasa ham o'yin ochiladi"
                : "Internetsiz o'ynash. Bir marta Microsoft bilan kirgan bo'lsangiz, ishlaydi" + (demo ? "; hozircha rasmiy demo ochiladi." : "."));
        if (account == null && !demo) {
            return;
        }
        row.add(app.button(demo ? "Demoni ochish" : "O'ynash", t.normal,
                () -> FlightView.start(app, new Space.Planet("Demo World", 7, Space.Kind.EARTH), null, p -> app.launcher.play(app.launcher.playVersion(), p)))).size(150, 42).left();
    }

    private Table card(Table list, String sign, String title, String text) {
        Theme t = app.theme();
        Table card = new Table();
        card.setBackground(t.card);
        Table line = new Table();
        line.add(app.sign(sign, t.icon, Theme.ACCENT)).padRight(10);
        line.add(app.label(title, t.button, Theme.TEXT)).left().expandX();
        card.add(line).growX().row();
        card.add(app.wrapped(text, t.small, Theme.MUTED)).growX().left().padTop(2).padBottom(8).row();
        Table buttons = new Table();
        card.add(buttons).left();
        list.add(card).growX().padBottom(8).padRight(10).row();
        return buttons;
    }

    private void refresh() {
        app.wearSkin();
        app.rebuild();
    }

    // --- Visudo ---

    private void create() {
        ask("Visudo akkaunt", "Ism 3-16 belgi: lotin harflari, raqamlar va pastki chiziq. Parol va e-pochta so'ralmaydi.", "Ismingiz",
                "Yaratish", name -> app.launcher.visudo().create(name), p -> {
                    refresh();
                    if (p.key() != null) {
                        showKey(p.key());
                    } else {
                        app.say("Xush kelibsiz, " + p.name() + "! Endi skin tanlang.", Theme.GOOD);
                    }
                });
    }

    private void openWithKey() {
        ask("Kalit bilan kirish", "Boshqa qurilmadagi Visudo kalitini yozing.", "XXXXX-XXXXX-XXXXX-XXXXX", "Kirish",
                key -> app.launcher.visudo().open(key), p -> {
                    refresh();
                    app.say("Xush kelibsiz, " + p.name() + "!", Theme.GOOD);
                });
    }

    private interface Answer {
        Visudo.Profile take(String text) throws IOException, LauncherException;
    }

    private void ask(String title, String text, String hint, String yes, Answer answer, java.util.function.Consumer<Visudo.Profile> done) {
        app.overlay(app::closeOverlay, p -> {
            Theme t = app.theme();
            p.add(app.label(title, t.title, Theme.TEXT)).left().padBottom(8).row();
            p.add(app.wrapped(text, t.body, Theme.MUTED)).width(440).padBottom(12).row();
            TextField field = new TextField("", t.field);
            field.setMessageText(hint);
            p.add(field).width(440).height(44).padBottom(14).row();
            Table line = new Table();
            line.add(app.button("Bekor qilish", t.normal, app::closeOverlay)).width(160).height(44).padRight(8);
            TextButton go = app.button(yes, t.primary, () -> {
                String value = field.getText();
                Gdx.input.setOnscreenKeyboardVisible(false);
                app.jobs.run(() -> answer.take(value), profile -> {
                    app.closeOverlay();
                    done.accept(profile);
                }, message -> app.say(message, Theme.BAD));
            });
            line.add(go).width(160).height(44);
            p.add(line).right();
        });
    }

    private void showKey(String key) {
        app.overlay(app::closeOverlay, p -> {
            Theme t = app.theme();
            p.add(app.label("Visudo kalitingiz", t.title, Theme.TEXT)).left().padBottom(8).row();
            p.add(app.wrapped("Boshqa telefon yoki kompyuterda shu kalit bilan kirasiz. Uni saqlab qo'ying va hech kimga bermang: "
                    + "yo'qolsa, tiklab bo'lmaydi.", t.body, Theme.MUTED)).width(460).padBottom(12).row();
            p.add(app.label(key, t.title, Theme.GOLD)).padBottom(16).row();
            Table line = new Table();
            line.add(app.button("Nusxa olish", t.normal, () -> {
                Gdx.app.getClipboard().setContents(key);
                app.say("Kalit nusxalandi.", Theme.GOOD);
            })).width(160).height(44).padRight(8);
            line.add(app.button("Saqladim", t.primary, app::closeOverlay)).width(160).height(44);
            p.add(line).right();
        });
    }

    private void more(Visudo.Profile p) {
        app.overlay(app::closeOverlay, panel -> {
            Theme t = app.theme();
            panel.add(app.label(p.name(), t.title, Theme.TEXT)).left().padBottom(12).row();
            if (p.key() != null) {
                panel.add(app.button("Kalitni ko'rsatish", t.line, () -> showKey(p.key()))).width(400).height(44).padBottom(6).row();
            }
            panel.add(app.button("Shu qurilmadan chiqish", t.line, () -> Dialogs.confirm(app, "Chiqilsinmi?", p.key() == null
                    ? "Bu profil faqat shu qurilmada saqlangan: ism va skin o'chadi." : "Qaytib kirish uchun kalitingiz kerak bo'ladi.",
                    "Chiqish", () -> leave(false)))).width(400).height(44).padBottom(6).row();
            if (p.key() != null) {
                panel.add(app.button("Akkauntni butunlay o'chirish", t.line, () -> Dialogs.confirm(app, "Butunlay o'chirilsinmi?",
                        "Ism, skin va kalit serverdan ham o'chadi. Buni qaytarib bo'lmaydi.", "O'chirish", () -> leave(true))))
                        .width(400).height(44).padBottom(6).row();
            }
            panel.add(app.button("Yopish", t.normal, app::closeOverlay)).width(140).height(42).padTop(6).right();
        });
    }

    private void leave(boolean forGood) {
        app.jobs.run(() -> {
            if (forGood) {
                app.launcher.visudo().delete();
            } else {
                app.launcher.visudo().signOut();
            }
            return null;
        }, x -> refresh(), app::fail);
    }

    // --- skin ---

    private void choose() {
        if (app.platform.touch()) {
            app.platform.pick(this::wear);
        } else {
            app.say("Skin faylini (PNG) shu oynaga olib kelib tashlang.", Theme.GOLD);
        }
    }

    @Override
    void filesDropped(List<Path> files) {
        if (app.launcher.visudo().current() == null) {
            app.say("Avval Visudo akkaunt yarating.", Theme.GOLD);
        } else if (files.get(0).toString().toLowerCase(Locale.ROOT).endsWith(".png")) {
            wear(files.get(0));
        } else {
            app.say("Skin PNG rasm bo'lishi kerak.", Theme.GOLD);
        }
    }

    private void wear(Path file) {
        app.jobs.run(() -> {
            if (Files.size(file) > 1 << 20) {
                throw new LauncherException("Bu fayl skin uchun juda katta.");
            }
            byte[] picture = Files.readAllBytes(file);
            return app.launcher.visudo().wear(picture, thinArms(picture));
        }, p -> {
            refresh();
            app.say("Skin kiyildi. Qo'llar noto'g'ri ko'rinsa, \"Qo'l\" tugmasini bosing.", Theme.GOOD);
            send();
        }, app::fail);
    }

    /** Skins with thin arms leave a strip next to the arm empty. */
    private static boolean thinArms(byte[] picture) throws LauncherException {
        Pixmap p;
        try {
            p = new Pixmap(picture, 0, picture.length);
        } catch (RuntimeException e) {
            throw new LauncherException("Bu rasmni ochib bo'lmadi. Skin 64x64 o'lchamli PNG bo'lishi kerak.", e);
        }
        try {
            return p.getWidth() == 64 && p.getHeight() == 64 && (p.getPixel(54, 24) & 255) == 0;
        } finally {
            p.dispose();
        }
    }

    /** Takes the news to the server without keeping the player waiting; it is tried again at every start of the game. */
    private void send() {
        if (app.launcher.visudo().online()) {
            app.jobs.run(() -> app.launcher.visudo().send(app.launcher.accounts().current()), p -> { },
                    message -> app.say("Skin hali serverga yuborilmadi: " + message, Theme.GOLD));
        }
    }
}
