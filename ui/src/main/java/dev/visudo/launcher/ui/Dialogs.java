package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ProgressBar;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.utils.Align;
import dev.visudo.launcher.core.Account;
import dev.visudo.launcher.core.GameSession;
import dev.visudo.launcher.core.LauncherException;
import dev.visudo.launcher.core.Progress;
import dev.visudo.launcher.core.ServerAddress;
import dev.visudo.launcher.core.Servers;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Function;

/** Windows on top of a screen. */
final class Dialogs {
    /** Work that shows its progress. */
    interface Work<T> {
        T run(Progress progress) throws IOException, LauncherException;
    }

    private Dialogs() {
    }

    static void save(LauncherApp app) {
        app.jobs.run(() -> {
            app.launcher.saveSettings();
            return null;
        }, x -> { }, app::fail);
    }

    static void message(LauncherApp app, String title, String text) {
        app.overlay(app::closeOverlay, p -> {
            p.add(app.label(title, app.theme().title, Theme.TEXT)).left().padBottom(10).row();
            p.add(app.wrapped(text, app.theme().body, Theme.MUTED)).width(460).padBottom(18).row();
            p.add(app.button("Yaxshi", app.theme().primary, app::closeOverlay)).width(150).height(44).right();
        });
    }

    static void confirm(LauncherApp app, String title, String text, String yes, Runnable action) {
        app.overlay(app::closeOverlay, p -> {
            p.add(app.label(title, app.theme().title, Theme.TEXT)).left().padBottom(10).row();
            p.add(app.wrapped(text, app.theme().body, Theme.MUTED)).width(480).padBottom(18).row();
            Table line = new Table();
            line.add(app.button("Bekor qilish", app.theme().normal, app::closeOverlay)).width(160).height(44).padRight(8);
            line.add(app.button(yes, app.theme().primary, () -> {
                app.closeOverlay();
                action.run();
            })).minWidth(160).height(44);
            p.add(line).right();
        });
    }

    static void crashed(LauncherApp app, GameSession game) {
        app.overlay(app::closeOverlay, p -> {
            p.add(app.label("Minecraft " + game.game() + " to'xtab qoldi", app.theme().title, Theme.TEXT)).left().padBottom(10).row();
            p.add(app.wrapped(String.valueOf(game.problem()), app.theme().body, Theme.MUTED)).width(480).padBottom(18).row();
            Table line = new Table();
            line.add(app.button(app.platform.touch() ? "Jurnalni yuborish" : "Jurnalni ochish", app.theme().normal, () -> app.platform.open(game.log()))).width(180).height(44).padRight(8);
            line.add(app.button("Yaxshi", app.theme().primary, app::closeOverlay)).width(150).height(44);
            p.add(line).right();
        });
    }

    /** Runs the work behind a progress window with a cancel button. */
    static <T> void busy(LauncherApp app, String title, Work<T> work, Consumer<T> done) {
        Progress progress = new Progress();
        Runnable cancel = () -> {
            progress.cancel();
            app.closeOverlay();
        };
        app.overlay(cancel, p -> {
            Theme t = app.theme();
            Label stage = app.shortened("", t.body, Theme.TEXT);
            Label amount = app.label("", t.small, Theme.MUTED);
            ProgressBar bar = new ProgressBar(0, 1, 0.001f, false, t.progress);
            p.add(app.label(title, t.title, Theme.TEXT)).left().padBottom(14).row();
            p.add(stage).width(480).left().padBottom(8).row();
            p.add(bar).width(480).height(18).padBottom(6).row();
            p.add(amount).left().height(20).padBottom(14).row();
            p.add(app.button("Bekor qilish", t.normal, cancel)).width(160).height(42).right();
            p.addActor(new Actor() {
                private float speed;
                private long before;
                private float window;

                @Override
                public void act(float dt) {
                    stage.setText(progress.stage());
                    float f = progress.fraction();
                    bar.setValue(Math.max(0, f));
                    window += dt;
                    long now = progress.done();
                    if (window >= 0.7f) {
                        speed = Math.max(0, now - before) / window;
                        before = now;
                        window = 0;
                    }
                    amount.setText(f < 0 ? "" : String.format(Locale.ROOT, "%.0f / %.0f MB   %.1f MB/s",
                            now / 1048576f, progress.total() / 1048576f, speed / 1048576f));
                }
            });
        });
        app.jobs.run(() -> work.run(progress), result -> {
            if (!progress.cancelled()) {
                app.closeOverlay();
                done.accept(result);
            }
        }, message -> {
            if (!progress.cancelled()) {
                app.fail(message);
            }
        });
    }

    /**
     * A list of versions with a search field.
     *
     * @param automatic text of the first line that means "no fixed version", or null when there is none
     */
    static void version(LauncherApp app, String title, String automatic, Callable<List<String>> choices, Consumer<String> picked) {
        app.jobs.run(choices, all -> app.overlay(app::closeOverlay, p -> {
            Theme t = app.theme();
            p.add(app.label(title, t.title, Theme.TEXT)).left().padBottom(10).row();
            TextField search = new TextField("", t.field);
            search.setMessageText("Qidirish: 1.21, 26...");
            p.add(search).width(400).height(42).padBottom(10).row();
            Table list = new Table();
            list.top();
            Consumer<String> fill = text -> {
                list.clearChildren();
                if (automatic != null && text.isEmpty()) {
                    list.add(app.button(automatic, t.primary, () -> choose(app, picked, null))).growX().height(40).padBottom(6).padRight(10).row();
                }
                int shown = 0;
                for (String v : all) {
                    if (v.toLowerCase(Locale.ROOT).contains(text) && shown++ < 120) {
                        list.add(app.button(v, t.line, () -> choose(app, picked, v))).growX().height(38).padBottom(5).padRight(10).row();
                    }
                }
                if (shown == 0) {
                    list.add(app.label("Topilmadi", t.body, Theme.MUTED)).pad(20);
                }
            };
            fill.accept("");
            search.setTextFieldListener((field, c) -> fill.accept(field.getText().strip().toLowerCase(Locale.ROOT)));
            p.add(app.scroll(list)).width(400).height(Math.min(300, app.height() - 250)).padBottom(14).row();
            p.add(app.button("Yopish", t.normal, app::closeOverlay)).width(140).height(42).right();
        }), app::fail);
    }

    /** Picks one of a few named things. */
    static <T> void pick(LauncherApp app, String title, String text, List<T> choices, Function<T, String> name, T current, Consumer<T> picked) {
        app.overlay(app::closeOverlay, p -> {
            Theme t = app.theme();
            p.add(app.label(title, t.title, Theme.TEXT)).left().padBottom(6).row();
            p.add(app.wrapped(text, t.small, Theme.MUTED)).width(420).padBottom(12).row();
            for (T c : choices) {
                p.add(app.button(name.apply(c), c == current ? t.primary : t.line, () -> {
                    app.closeOverlay();
                    picked.accept(c);
                })).width(420).height(42).padBottom(6).row();
            }
            p.add(app.button("Yopish", t.normal, app::closeOverlay)).width(140).height(42).padTop(6).right();
        });
    }

    private static void choose(LauncherApp app, Consumer<String> picked, String version) {
        app.closeOverlay();
        picked.accept(version);
    }

    static void server(LauncherApp app, Runnable done) {
        app.overlay(app::closeOverlay, p -> {
            Theme t = app.theme();
            p.add(app.label("Server qo'shish", t.title, Theme.TEXT)).left().padBottom(12).row();
            TextField address = new TextField("", t.field);
            address.setMessageText("Manzil: play.server.uz");
            TextField name = new TextField("", t.field);
            name.setMessageText("Nomi (ixtiyoriy)");
            Label problem = app.label("", t.small, Theme.BAD);
            p.add(address).width(420).height(44).padBottom(8).row();
            p.add(name).width(420).height(44).padBottom(6).row();
            p.add(problem).left().height(22).padBottom(6).row();
            Runnable add = () -> {
                String a = address.getText().strip();
                try {
                    ServerAddress.parse(a);
                } catch (IllegalArgumentException e) {
                    problem.setText("Manzil noto'g'ri yozilgan.");
                    return;
                }
                String n = name.getText().strip();
                app.jobs.run(() -> {
                    app.launcher.servers().add(new Servers.Server(n.isEmpty() ? a : n, a, null));
                    return null;
                }, x -> {
                    app.closeOverlay();
                    done.run();
                }, app::fail);
            };
            Table line = new Table();
            line.add(app.button("Bekor qilish", t.normal, app::closeOverlay)).width(160).height(44).padRight(8);
            line.add(app.button("Qo'shish", t.primary, add)).width(160).height(44);
            p.add(line).right();
        });
    }

    /**
     * Asks for one line of text. The window stays open until the answer is taken or refused.
     *
     * @param where the page where the answer can be found, or null
     */
    static void ask(LauncherApp app, String title, String text, String hint, String now, String where, String yes, Consumer<String> take) {
        app.overlay(app::closeOverlay, p -> {
            Theme t = app.theme();
            p.add(app.label(title, t.title, Theme.TEXT)).left().padBottom(8).row();
            p.add(app.wrapped(text, t.body, Theme.MUTED)).width(480).padBottom(12).row();
            TextField field = new TextField(now, t.field);
            field.setMessageText(hint);
            Table entry = new Table();
            entry.add(field).growX().height(46).padRight(6);
            // On a phone a text field of ours has no "paste" of its own.
            entry.add(app.iconButton(Icons.PASTE, "", t.normal, () -> {
                String copied = Gdx.app.getClipboard().getContents();
                field.setText(copied == null ? "" : copied.strip().split("\\R", 2)[0]);
            })).size(50, 46);
            p.add(entry).width(480).padBottom(14).row();
            Table line = new Table();
            if (where != null) {
                line.add(app.button("Qayerdan olaman?", t.quiet, () -> Gdx.net.openURI(where))).height(44).left();
            }
            line.add().growX();
            line.add(app.button("Bekor qilish", t.normal, app::closeOverlay)).width(130).height(44).padRight(8);
            line.add(app.button(yes, t.primary, () -> {
                Gdx.input.setOnscreenKeyboardVisible(false);
                take.accept(field.getText());
            })).minWidth(130).height(44);
            p.add(line).growX();
        });
    }

    /** Where the player types the address of the Visudo server. */
    static void visudoServer(LauncherApp app) {
        ask(app, "Visudo serveri", "Cloudflare'da ochgan serveringiz manzili. Bo'sh qoldirsangiz, launcher o'zinikini ishlatadi.",
                "https://visudo.nomingiz.workers.dev", app.launcher.settings().server, "https://dash.cloudflare.com", "Saqlash",
                address -> app.jobs.run(() -> {
                    app.launcher.setServer(address);
                    return null;
                }, x -> {
                    app.closeOverlay();
                    app.rebuild();
                    app.say(app.launcher.visudo().online() ? "Visudo serveri ulandi." : "Visudo serveri uzildi.", Theme.GOOD);
                }, message -> app.say(message, Theme.BAD)));
    }

    /** Where the owner types the id of the Microsoft application; without it Microsoft shows no sign-in page. */
    static void application(LauncherApp app) {
        ask(app, "Microsoft ilova raqami", "Microsoft kirish sahifasini faqat ro'yxatdan o'tgan ilovaga ochib beradi. Raqam (Application ID) olingach, "
                + "uni shu yerga yozing, keyin \"Kirish\" to'g'ri o'sha sahifaga olib boradi. Tartibi: docs/MICROSOFT-LOGIN.md.",
                "1a2b3c4d-1111-2222-3333-444455556666", app.launcher.settings().clientId, "https://entra.microsoft.com", "Saqlash", id -> app.jobs.run(() -> {
                    app.launcher.setClientId(id);
                    return null;
                }, x -> {
                    app.closeOverlay();
                    app.rebuild();
                    if (app.launcher.accounts().enabled()) {
                        app.say("Saqlandi. Endi Microsoft bilan kirish mumkin.", Theme.GOOD);
                    }
                }, message -> app.say(message, Theme.BAD)));
    }

    /** Straight to Microsoft's own page. The browser comes back by itself when the player has signed in there. */
    static void microsoft(LauncherApp app) {
        if (!app.launcher.accounts().enabled()) {
            application(app);
            return;
        }
        app.jobs.run(app.launcher.accounts()::page, page -> {
            Progress progress = new Progress();
            Runnable cancel = () -> {
                progress.cancel();
                app.closeOverlay();
            };
            Gdx.net.openURI(page.url());
            app.overlay(cancel, p -> {
                Theme t = app.theme();
                p.add(app.label("Brauzerda davom eting", t.title, Theme.TEXT)).left().padBottom(10).row();
                p.add(app.wrapped("Microsoft sahifasi ochildi. Kirsangiz, launcher o'zi davom etadi. Parolingizni faqat Microsoft ko'radi.",
                        t.body, Theme.MUTED)).width(480).padBottom(16).row();
                Table line = new Table();
                line.add(app.button("Bekor qilish", t.normal, cancel)).width(150).height(44).padRight(8);
                line.add(app.button("Kod bilan", t.normal, () -> {
                    cancel.run();
                    withCode(app);
                })).width(130).height(44).padRight(8);
                line.add(app.button("Sahifani qayta ochish", t.primary, () -> Gdx.net.openURI(page.url()))).minWidth(190).height(44);
                p.add(line).right();
            });
            if (page.waits()) {
                app.jobs.run(() -> app.launcher.accounts().await(page, progress), account -> welcome(app, account), message -> {
                    if (!progress.cancelled()) {
                        app.fail(message);
                    }
                });
            }
        }, app::fail);
    }

    /** The browser has come back with an answer. */
    static void signedIn(LauncherApp app, Callable<Account> work) {
        app.overlay(null, p -> p.add(app.label("Akkaunt tekshirilmoqda...", app.theme().title, Theme.TEXT)).pad(10, 30, 10, 30));
        app.jobs.run(work, account -> welcome(app, account), app::fail);
    }

    private static void welcome(LauncherApp app, Account account) {
        app.platform.front();
        app.wearSkin();
        app.open(new AccountView(app));
        app.say("Xush kelibsiz, " + account.name() + "!", Theme.GOOD);
    }

    /** For signing in on another device: a short code is typed on Microsoft's page. */
    static void withCode(LauncherApp app) {
        app.jobs.run(app.launcher.accounts()::begin, code -> {
            Progress progress = new Progress();
            Runnable cancel = () -> {
                progress.cancel();
                app.closeOverlay();
            };
            app.overlay(cancel, p -> {
                Theme t = app.theme();
                p.add(app.label("Microsoft akkaunt", t.title, Theme.TEXT)).left().padBottom(10).row();
                p.add(app.wrapped("Sahifani oching va shu kodni kiriting. Parolingizni faqat Microsoft sahifasi ko'radi.",
                        t.body, Theme.MUTED)).width(460).padBottom(12).row();
                Label big = app.label(code.userCode(), t.logo, Theme.GOLD);
                big.setAlignment(Align.center);
                p.add(big).padBottom(4).row();
                p.add(app.label(code.page(), t.small, Theme.MUTED)).padBottom(14).row();
                Table line = new Table();
                line.add(app.button("Bekor qilish", t.normal, cancel)).width(150).height(44).padRight(8);
                line.add(app.button("Nusxa olish", t.normal, () -> Gdx.app.getClipboard().setContents(code.userCode()))).width(150).height(44).padRight(8);
                line.add(app.button("Sahifani ochish", t.primary, () -> {
                    Gdx.app.getClipboard().setContents(code.userCode());
                    Gdx.net.openURI(code.filled());
                })).width(180).height(44);
                p.add(line);
            });
            app.jobs.run(() -> app.launcher.accounts().finish(code, progress), account -> welcome(app, account), message -> {
                if (!progress.cancelled()) {
                    app.fail(message);
                }
            });
        }, app::fail);
    }
}
