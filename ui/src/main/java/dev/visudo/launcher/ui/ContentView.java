package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import dev.visudo.launcher.core.Launcher;
import dev.visudo.launcher.core.Loader;
import dev.visudo.launcher.core.ModSet;
import dev.visudo.launcher.core.Modrinth;
import dev.visudo.launcher.core.Pack;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Mods, resource packs and shaders: from Modrinth, or a file dropped onto the window. */
final class ContentView extends View {
    private static final int PAGE = 20;

    private String version;
    /** The first tab: ready sets of mods. */
    private boolean packs = true;
    /** Null = the list of what is installed, or the ready sets. */
    private Modrinth.Kind kind;
    private String query = "";
    private final List<Modrinth.Project> found = new ArrayList<>();
    private int total = -1;
    private List<Modrinth.Installed> installed = List.of();
    private Loader loader = Loader.NONE;
    /** Null = not asked yet. */
    private List<Modrinth.Update> updates;
    private boolean checking;
    private int undo;
    private String problem;
    private record State(List<Modrinth.Installed> installed, Loader loader, int undo) {
    }

    /** Answers of an older search are thrown away. */
    private int request;

    ContentView(LauncherApp app) {
        super(app);
    }

    @Override
    Ambience.Place place() {
        return Ambience.Place.MODS;
    }

    @Override
    Scene.Shot shot() {
        return Scene.Shot.CONTENT;
    }

    @Override
    void build(Table root) {
        Theme t = app.theme();
        Table head = app.header(root, "Modlar va resurslar");
        head.add(app.label("Versiya", t.small, Theme.MUTED)).padRight(8);
        head.add(app.button(version == null ? "..." : version, t.chipButton, () -> Dialogs.version(app, "Qaysi versiya uchun?", null,
                app.launcher::choices, v -> {
                    version = v;
                    updates = null;
                    refresh();
                }))).height(40).minWidth(100).padRight(8);
        head.add(app.button(loader.title(), t.chipButton, this::chooseLoader)).height(40).minWidth(100).padRight(8);
        if (!app.platform.touch()) {
            head.add(app.button("Papka", t.normal, () -> app.jobs.run(() -> app.launcher.folder(version), app.platform::open, app::fail))).height(40);
        }

        Table tabs = new Table();
        packsTab(tabs);
        tab(tabs, "Modlar", Modrinth.Kind.MOD);
        tab(tabs, "Resurspaklar", Modrinth.Kind.RESOURCE_PACK);
        tab(tabs, "Shaderlar", Modrinth.Kind.SHADER);
        tab(tabs, "O'rnatilgan" + (installed.isEmpty() ? "" : " (" + installed.size() + ")"), null);
        if (kind != null) {
            TextField search = new TextField(query, t.field);
            search.setMessageText("Qidirish");
            search.addListener(new InputListener() {
                @Override
                public boolean keyDown(InputEvent event, int key) {
                    if (key == com.badlogic.gdx.Input.Keys.ENTER) {
                        query = search.getText();
                        find(false);
                        app.rebuild();
                        return true;
                    }
                    return false;
                }
            });
            tabs.add(search).growX().height(42).padLeft(6);
        } else {
            tabs.add().growX();
        }
        root.add(tabs).growX().padBottom(10).row();
        if (kind == null && !packs && (undo > 0 || !installed.isEmpty())) {
            Table line = new Table();
            line.add().growX();
            updateButtons(line);
            root.add(line).growX().padBottom(10).row();
        }

        Table list = new Table();
        list.top();
        if (problem != null) {
            list.add(app.wrapped(problem, t.body, Theme.BAD)).growX().pad(30);
        } else if (packs) {
            packRows(list);
        } else if (kind == null) {
            installedRows(list);
        } else if (total < 0) {
            list.add(app.label("Qidirilmoqda...", t.body, Theme.MUTED)).pad(30);
        } else if (found.isEmpty()) {
            list.add(app.label("Hech narsa topilmadi.", t.body, Theme.MUTED)).pad(30);
        } else {
            foundRows(list);
        }
        root.add(app.scroll(list)).grow().row();
        if (app.platform.touch()) {
            Table file = new Table();
            file.add(app.label("Boshqa saytdan .jar yoki .zip yukladingizmi?", t.small, Theme.MUTED)).padRight(12);
            file.add(app.iconButton(Icons.PLUS, "Fayldan qo'shish", t.chipButton, () -> app.platform.pick(f -> filesDropped(List.of(f))))).height(38);
            root.add(file).left().padTop(8);
        } else {
            root.add(app.label("Boshqa saytdan yuklangan .jar yoki .zip faylni shu oynaga sudrab tashlang.", t.small, Theme.MUTED)).left().padTop(8);
        }

        if (version == null && problem == null) {
            app.jobs.run(app.launcher::playVersion, v -> {
                version = v;
                refresh();
            }, message -> {
                problem = message;
                app.rebuild();
            });
        }
    }

    private void tab(Table tabs, String text, Modrinth.Kind which) {
        TextButton b = app.button(text, app.theme().tab, () -> {
            packs = false;
            kind = which;
            refresh();
        });
        b.setProgrammaticChangeEvents(false);
        b.setChecked(!packs && kind == which);
        tabs.add(b).height(42).padRight(6);
    }

    private void packsTab(Table tabs) {
        TextButton b = app.button("Tayyor", app.theme().tab, () -> {
            packs = true;
            kind = null;
            refresh();
        });
        b.setProgrammaticChangeEvents(false);
        b.setChecked(packs);
        tabs.add(b).height(42).padRight(6);
    }

    private static String sign(Pack pack) {
        return switch (pack) {
            case FAST -> Icons.FAST;
            case COMFORT -> Icons.COMFORT;
            case BEAUTY -> Icons.BEAUTY;
            case FRIENDS -> Icons.FRIENDS;
        };
    }

    /** Sets that go together, each with one button. */
    private void packRows(Table list) {
        Theme t = app.theme();
        boolean phone = app.launcher.onPhone();
        Table friend = new Table();
        friend.setBackground(t.card);
        friend.add(app.sign(Icons.GIFT, t.iconBig, Theme.ACCENT)).width(44).padLeft(4).padRight(12);
        Table words = new Table();
        words.add(app.label("Do'stdan olish", t.name, Theme.TEXT)).left().row();
        words.add(app.wrapped("Do'stingiz yuborgan to'plam bir bosishda o'rnatiladi. O'zingiznikini O'rnatilgan bo'limidan yuborasiz.", t.small, Theme.MUTED)).growX().left();
        friend.add(words).growX().minWidth(0);
        friend.add(app.button("Qo'yish", t.normal, this::ask)).width(140).height(44).padLeft(10);
        list.add(friend).growX().padBottom(8).padRight(10).row();
        for (Pack pack : Pack.values()) {
            Table row = new Table();
            row.setBackground(t.card);
            row.add(app.sign(sign(pack), t.iconBig, Theme.ACCENT)).width(44).padLeft(4).padRight(12);
            Table text = new Table();
            text.add(app.label(pack.title(), t.name, Theme.TEXT)).left().row();
            text.add(app.wrapped(pack.text(), t.small, Theme.TEXT)).growX().left().row();
            text.add(app.wrapped(pack.names(phone), t.small, Theme.MUTED)).growX().left();
            row.add(text).growX().minWidth(0);
            int have = pack.have(installed, phone);
            int all = pack.size(phone);
            if (have > 0) {
                row.add(app.label(have + "/" + all, t.body, new Color(Theme.GOOD))).padLeft(10);
            }
            row.add(app.button(have == all ? "Bor" : have > 0 ? "To'ldirish" : "O'rnatish", have > 0 ? t.normal : t.primary, () -> {
                if (have < all && version != null) {
                    install(pack);
                }
            })).width(140).height(44).padLeft(10);
            list.add(row).growX().padBottom(8).padRight(10).row();
        }
    }

    private void install(Pack pack) {
        String to = version;
        Dialogs.busy(app, pack.title(), p -> app.launcher.install(pack, to, p), missing -> {
            refresh();
            app.say(missing.isEmpty() ? pack.title() + " to'plami tayyor." : pack.title() + " qo'shildi. " + to + " uchun hali chiqmagan: "
                    + String.join(", ", missing) + ".", missing.isEmpty() ? Theme.GOOD : Theme.GOLD);
        });
    }

    private void send() {
        String from = version;
        app.jobs.run(() -> app.launcher.letter(from), letter -> {
            boolean shared = app.platform.share(letter.text());
            if (!shared) {
                Gdx.app.getClipboard().setContents(letter.text());
            }
            String left = letter.names().isEmpty() ? "" : " Fayldan qo'shilganlari kirmadi: " + String.join(", ", letter.names()) + ".";
            if (!shared || !left.isEmpty()) {
                app.say((shared ? "" : "Xabar nusxalandi, do'stingizga yuboring.") + left, left.isEmpty() ? Theme.GOOD : Theme.GOLD);
            }
        }, app::fail);
    }

    /** Asks for the friend's message; one that was copied just now is already there. */
    private void ask() {
        String copied = Gdx.app.getClipboard().getContents();
        if (ModSet.isIn(copied)) {
            take(copied);
            return;
        }
        app.overlay(app::closeOverlay, p -> {
            Theme t = app.theme();
            p.add(app.label("Do'stdan olish", t.title, Theme.TEXT)).left().padBottom(10).row();
            p.add(app.wrapped("Do'stingiz yuborgan xabarni nusxalab, shu tugmani qayta bosing yoki havolani shu yerga yozing.", t.body, Theme.MUTED))
                    .width(460).padBottom(12).row();
            TextField link = new TextField("", t.field);
            link.setMessageText("visudo://set/...");
            p.add(link).width(460).height(44).padBottom(14).row();
            Table line = new Table();
            line.add(app.button("Bekor qilish", t.normal, app::closeOverlay)).width(160).height(44).padRight(8);
            line.add(app.button("Davom etish", t.primary, () -> {
                app.closeOverlay();
                take(link.getText());
            })).width(160).height(44);
            p.add(line).right();
        });
    }

    /** Shows what is in a friend's message, and installs it if the player agrees. */
    void take(String text) {
        Dialogs.busy(app, "To'plam ochilmoqda", p -> app.launcher.offer(text), offer -> {
            ModSet set = offer.set();
            String names = String.join(", ", offer.items().stream().limit(12).map(ModSet.Item::title).toList())
                    + (offer.items().size() > 12 ? " va yana " + (offer.items().size() - 12) + " ta" : "");
            String unfit = offer.unfit().isEmpty() ? "" : "\n\nBu qurilmada ishlamaydi yoki topilmadi, tashlab ketiladi: " + String.join(", ", offer.unfit()) + ".";
            String aside = offer.aside() == null ? "" : "\n\nHozirgi " + offer.aside().title() + " modlaringiz o'chmaydi, chetga olib qo'yiladi.";
            Dialogs.confirm(app, set.version() + (set.loader() == Loader.NONE ? "" : "  ·  " + set.loader().title()) + "  ·  " + offer.items().size() + " ta",
                    names + "." + unfit + aside + "\n\nFayllar Modrinth'dan olinadi. Faqat tanishingiz yuborgan to'plamni o'rnating.", "O'rnatish",
                    () -> Dialogs.busy(app, "To'plam o'rnatilmoqda", p -> app.launcher.install(offer, p), missing -> {
                        packs = false;
                        kind = null;
                        version = set.version();
                        updates = null;
                        refresh();
                        app.say(missing.isEmpty() ? "To'plam tayyor: " + set.version() + "." : "O'rnatildi. " + set.version() + " uchun topilmadi: "
                                + String.join(", ", missing) + ".", missing.isEmpty() ? Theme.GOOD : Theme.GOLD);
                    }));
        });
    }

    /** Takes everything installed along to another version. The list shows first how much of it exists there. */
    private void takeAlong() {
        String from = version;
        app.jobs.run(() -> app.launcher.fits(from), fits -> {
            Map<String, String> byLine = new LinkedHashMap<>();
            for (Launcher.Fit f : fits) {
                byLine.put(f.version() + "   ·   " + f.works() + "/" + f.all() + " mos", f.version());
            }
            Dialogs.version(app, "Qaysi versiyaga ko'chirilsin?", null, () -> List.copyOf(byLine.keySet()), line -> {
                String to = byLine.get(line);
                Dialogs.busy(app, to + " ga ko'chirilmoqda", p -> app.launcher.takeAlong(from, to, p), missing -> {
                    version = to;
                    updates = null;
                    refresh();
                    app.say(missing.isEmpty() ? "Hammasi " + to + " ga ko'chirildi." : to + " uchun topilmadi: " + String.join(", ", missing) + ".",
                            missing.isEmpty() ? Theme.GOOD : Theme.GOLD);
                });
            });
        }, app::fail);
    }

    private void chooseLoader() {
        if (version == null) {
            return;
        }
        Dialogs.pick(app, "Mod yuklovchi", version + " uchun. Har bir mod aniq bir yuklovchi uchun yoziladi. Almashtirsangiz, hozirgi modlar "
                + "o'chmaydi, faqat chetga olib qo'yiladi.", app.launcher.loaders(), Loader::title, loader, picked -> {
                    if (picked != loader) {
                        Dialogs.busy(app, picked.title(), p -> {
                            app.launcher.setLoader(version, picked, p);
                            return null;
                        }, x -> {
                            updates = null;
                            refresh();
                        });
                    }
                });
    }

    private void updateButtons(Table to) {
        Theme t = app.theme();
        if (undo > 0) {
            to.add(app.button("Oxirgi yangilashni qaytarish", t.normal, () -> Dialogs.confirm(app, "Orqaga qaytarish",
                    "Oxirgi yangilashda almashgan " + undo + " ta fayl eski holiga qaytadi.", "Qaytarish", () -> Dialogs.busy(app, "Qaytarilmoqda", p -> {
                        app.launcher.undoUpdate(version);
                        return null;
                    }, x -> {
                        updates = null;
                        refresh();
                    })))).height(42).padRight(6);
        }
        if (installed.isEmpty()) {
            return;
        }
        to.add(app.iconButton(Icons.COPY, "Boshqa versiyaga", t.normal, this::takeAlong)).height(42).padRight(6);
        to.add(app.iconButton(Icons.SEND, "Do'stga yuborish", t.normal, this::send)).height(42).padRight(6);
        if (updates == null || updates.isEmpty()) {
            to.add(app.button(checking ? "Tekshirilmoqda..." : updates == null ? "Yangilanish bormi?" : "Hammasi yangi", t.normal, this::check)).height(42);
        } else {
            to.add(app.button("Yangilash (" + updates.size() + ")", t.primary, () -> {
                List<Modrinth.Update> all = updates;
                Dialogs.busy(app, "Yangilanmoqda", p -> {
                    app.launcher.update(version, all, p);
                    return null;
                }, x -> {
                    updates = null;
                    refresh();
                    app.say("Yangilandi: " + all.size() + " ta. Yoqmasa, eski holiga qaytarish mumkin.", Theme.GOOD);
                });
            })).height(42);
        }
    }

    private void check() {
        if (checking) {
            return;
        }
        checking = true;
        String asked = version;
        app.rebuild();
        app.jobs.run(() -> app.launcher.updates(asked), found -> {
            checking = false;
            updates = asked.equals(version) ? found : null;
            app.rebuild();
        }, message -> {
            checking = false;
            app.fail(message);
        });
    }

    private void foundRows(Table list) {
        Theme t = app.theme();
        Set<String> have = new HashSet<>();
        installed.forEach(i -> have.add(i.projectId()));
        for (Modrinth.Project p : found) {
            Table row = new Table();
            row.setBackground(t.card);
            Table text = new Table();
            Table line = new Table();
            line.add(app.shortened(p.title(), t.name, Theme.TEXT)).minWidth(0).left();
            line.add(app.shortened(p.author() + "  ·  " + count(p.downloads()), t.small, Theme.ACCENT)).minWidth(0).padLeft(10).left();
            line.add().growX();
            text.add(line).growX().minWidth(0).left().row();
            text.add(app.shortened(p.summary().replace('\n', ' '), t.small, Theme.MUTED)).growX().minWidth(0).left();
            row.add(text).growX().minWidth(0);
            if (have.contains(p.id())) {
                row.add(app.label("O'rnatilgan", t.body, new Color(Theme.GOOD))).width(130).padLeft(10);
            } else {
                row.add(app.button("O'rnatish", t.primary, () -> install(p))).width(140).height(42).padLeft(10);
            }
            list.add(row).growX().padBottom(7).padRight(10).row();
        }
        if (found.size() < total) {
            list.add(app.button("Yana ko'rsatish", t.normal, () -> find(true))).height(42).width(220).pad(6);
        }
    }

    private void installedRows(Table list) {
        Theme t = app.theme();
        if (installed.isEmpty()) {
            list.add(app.label("Bu versiyaga hali hech narsa o'rnatilmagan.", t.body, Theme.MUTED)).pad(30);
        }
        for (Modrinth.Installed i : installed) {
            Table row = new Table();
            row.setBackground(t.card);
            row.add(app.shortened(i.title(), t.name, Theme.TEXT)).growX().minWidth(0).left();
            String newer = updates == null ? null : updates.stream().filter(u -> u.old().equals(i)).map(Modrinth.Update::number).findFirst().orElse(null);
            if (newer != null) {
                row.add(app.shortened("yangi: " + newer, t.small, new Color(Theme.GOLD))).minWidth(0).maxWidth(260).padLeft(10);
            }
            row.add(app.label(kindName(i.kind()), t.small, Theme.ACCENT)).padLeft(10);
            row.add(app.button("O'chirish", t.normal, () -> Dialogs.confirm(app, "O'chirish", i.title() + " " + version + " dan olib tashlanadi.",
                    "O'chirish", () -> app.jobs.run(() -> {
                        app.launcher.uninstall(version, i);
                        return app.launcher.installed(version);
                    }, now -> {
                        installed = now;
                        updates = null;
                        app.rebuild();
                    }, app::fail)))).height(40).padLeft(12);
            list.add(row).growX().padBottom(7).padRight(10).row();
        }
    }

    private static String kindName(String kind) {
        return switch (kind) {
            case "MOD" -> "mod";
            case "RESOURCE_PACK" -> "resurspak";
            default -> "shader";
        };
    }

    static String count(long n) {
        return n >= 1_000_000 ? String.format(Locale.ROOT, "%.1f mln", n / 1e6) : n >= 1000 ? n / 1000 + " ming" : Long.toString(n);
    }

    private void refresh() {
        problem = null;
        String asked = version;
        app.jobs.run(() -> new State(app.launcher.installed(asked), app.launcher.loader(asked), app.launcher.undoSize(asked)), now -> {
            if (asked.equals(version)) {
                installed = now.installed();
                loader = now.loader();
                undo = now.undo();
                app.rebuild();
            }
        }, app::fail);
        if (kind != null) {
            find(false);
        }
        app.rebuild();
    }

    private void find(boolean more) {
        int mine = ++request;
        int offset = more ? found.size() : 0;
        if (!more) {
            found.clear();
            total = -1;
        }
        Modrinth.Kind which = kind;
        String text = query;
        app.jobs.run(() -> app.launcher.search(which, text, version, offset, PAGE), page -> {
            if (mine == request) {
                found.addAll(page.projects());
                total = page.total();
                app.rebuild();
            }
        }, message -> {
            if (mine == request) {
                problem = message;
                app.rebuild();
            }
        });
    }

    private void install(Modrinth.Project p) {
        Modrinth.Kind which = kind;
        Dialogs.busy(app, p.title(), progress -> app.launcher.install(which, p, version, progress), added -> after(which, added));
    }

    @Override
    void filesDropped(List<Path> files) {
        if (version == null) {
            return;
        }
        Dialogs.busy(app, "Fayl qo'shilmoqda", progress -> {
            List<Modrinth.Installed> added = new ArrayList<>();
            for (Path f : files) {
                added.add(app.launcher.addFile(f, version, progress));
            }
            return added;
        }, added -> after(null, added));
    }

    private void after(Modrinth.Kind which, List<Modrinth.Installed> added) {
        boolean running = app.launcher.running(version);
        updates = null;
        String names = String.join(", ", added.stream().map(Modrinth.Installed::title).toList());
        String note = !running ? "" : which == Modrinth.Kind.RESOURCE_PACK
                ? " O'yindagi resurspaklar ro'yxatida hozir ko'rinadi." : " O'yinni qayta ochganda ishlaydi.";
        refresh();
        app.say("Qo'shildi: " + names + "." + note, Theme.GOOD);
    }
}
