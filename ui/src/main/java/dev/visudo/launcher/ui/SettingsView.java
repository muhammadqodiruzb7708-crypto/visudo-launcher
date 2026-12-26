package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import dev.visudo.launcher.core.Account;
import dev.visudo.launcher.core.Graphics;
import dev.visudo.launcher.core.Pack;
import dev.visudo.launcher.core.Renderer;
import dev.visudo.launcher.core.Settings;
import dev.visudo.launcher.core.Share;
import dev.visudo.launcher.core.Visudo;
import java.util.List;
import java.util.Locale;

/** Memory, Java, versions, account. Every change is saved at once. */
final class SettingsView extends View {
    SettingsView(LauncherApp app) {
        super(app);
    }

    @Override
    Ambience.Place place() {
        return Ambience.Place.SETTINGS;
    }

    @Override
    Scene.Shot shot() {
        return Scene.Shot.SETTINGS;
    }

    @Override
    void build(Table root) {
        Theme t = app.theme();
        Settings s = app.launcher.settings();
        app.header(root, "Sozlamalar");
        Table list = new Table();
        list.top().left();

        speed(list, s);
        memory(list, s);
        if (app.platform.touch()) {
            phone(list, s);
        } else {
            computer(list, s);
        }
        Table sound = card(list, "Musiqa va shamol", app.platform.touch() ? "Menyuda eshitiladi, o'yin ochilganda jim bo'ladi. O'zingiz musiqa eshitayotgan bo'lsangiz, kuylar to'xtab, faqat tabiat ovozi past eshitiladi."
                : "Menyuda eshitiladi, o'yin ochilganda jim bo'ladi.");
        int[] loud = {0, 30, 60, 100};
        String[] names = {"O'chiq", "Past", "O'rta", "Baland"};
        for (int i = 0; i < loud.length; i++) {
            int one = loud[i];
            sound.add(app.button(names[i], one == s.sound ? t.primary : t.line, () -> {
                s.sound = one;
                Dialogs.save(app);
                app.rebuild();
            })).height(40).minWidth(84).left().padRight(6);
        }
        sound.add().growX();

        Table versions = card(list, "Sinov versiyalari", "Snapshot, beta va alfa versiyalar ham ro'yxatlarda ko'rinadi.");
        versions.add(toggle(s.snapshots, () -> {
            s.snapshots = !s.snapshots;
            Dialogs.save(app);
            app.rebuild();
        })).width(130).height(40).left().expandX();

        Table share = card(list, "LAN'ga ochilgan olamni kim ko'radi", s.share.text()
                + (app.launcher.visudo().online() ? "" : " Visudo serveri hali ochilmagan, hozircha faqat bir Wi-Fi'dagilar ko'radi."));
        for (Share one : Share.values()) {
            share.add(app.button(one.title(), one == s.share ? t.primary : t.line, () -> {
                s.share = one;
                Dialogs.save(app);
                app.rebuild();
            })).height(40).left().padRight(6);
        }
        share.add().growX().row();
        share.add(app.iconButton(s.lan ? Icons.YES : Icons.NO, "Olamlarim o'zi LAN'ga ochilsin", s.lan ? t.primary : t.line, () -> {
            s.lan = !s.lan;
            Dialogs.save(app);
            app.rebuild();
        })).height(40).left().colspan(4).padTop(6);

        Table links = card(list, "Ulanishlar", "Visudo serveri: " + (app.launcher.visudo().online() ? "ulangan" : "yo'q")
                + " · Microsoft ilova raqami: " + (app.launcher.accounts().enabled() ? "bor" : "yo'q"));
        links.add(app.button("Visudo serveri", t.normal, () -> Dialogs.visudoServer(app))).height(42).left().padRight(6);
        links.add(app.button("Ilova raqami", t.normal, () -> Dialogs.application(app))).height(42).left();
        links.add().growX();

        Table skins = card(list, "Visudo skini o'yinda", "Skinni launcherning o'z qismi kiydiradi, internetsiz ham ishlaydi. Modsiz versiyaga Fabric qo'shiladi.");
        skins.add(toggle(s.skins, () -> {
            s.skins = !s.skins;
            Dialogs.save(app);
            app.rebuild();
        })).width(130).height(40).left().expandX();

        Account a = app.launcher.accounts().current();
        Visudo.Profile v = app.launcher.visudo().current();
        Table account = card(list, "Akkaunt", a != null ? a.name() : v != null ? v.name() + " (Visudo)" : "Kirilmagan");
        account.add(app.button("Ochish", a == null && v == null ? t.primary : t.normal, () -> app.open(new AccountView(app))))
                .width(130).height(42).left().expandX();
        root.add(app.scroll(list)).grow();
    }

    private void speed(Table list, Settings s) {
        Theme t = app.theme();
        boolean touch = app.platform.touch();
        Table fast = card(list, "Tez rejim", "O'yinni tezlashtiradigan modlar har bir versiyaga bir marta o'zi qo'yiladi: " + Pack.FAST.names(touch)
                + ". Modsiz versiyaga Fabric ham qo'shiladi.");
        fast.add(toggle(s.fast, () -> {
            s.fast = !s.fast;
            Dialogs.save(app);
            app.rebuild();
        })).width(130).height(40).left().expandX();

        Table looks = card(list, "O'yin ko'rinishi", "\"Eng tez\" FPS ni ko'taradi, \"Chiroyli\" uzoqroqni ko'rsatadi. Keyin o'yin ichida ham o'zgartira olasiz.");
        for (Graphics g : Graphics.values()) {
            looks.add(app.button(g.title(), g == s.graphics ? t.primary : t.line, () -> {
                s.graphics = g;
                Dialogs.save(app);
                app.rebuild();
            })).height(40).left().padRight(6);
        }
        looks.add().growX();

        Table far = card(list, "Uzoq ufq", "Olam 256 chunk'gacha ko'rinadi: uzoq yerlar kattaroq bloklar bilan yengil chiziladi (Distant Horizons modi). "
                + (touch ? "Telefonda videokartaga bog'liq: ochilmasa yoki sekinlashsa, o'chiring." : "Videokarta kerak. Yangi olamda uzoq yerlar o'ynagan sari asta-sekin paydo bo'ladi."));
        for (int chunks : app.launcher.horizons()) {
            far.add(app.button(chunks == 0 ? "O'chiq" : Integer.toString(chunks), chunks == s.horizon ? t.primary : t.line, () -> {
                s.horizon = chunks;
                Dialogs.save(app);
                app.rebuild();
            })).height(40).minWidth(84).left().padRight(6);
        }
        far.add().growX();

        Table flight = card(list, "Olamga kirish animatsiyasi", "Kamera osmondan tushib, atrofingizda aylanadi va ko'zingizga kiradi. Yursangiz, darrov to'xtaydi. "
                + "Fabric yoki Quilt bor versiyalarda ishlaydi.");
        flight.add(toggle(s.flight, () -> {
            s.flight = !s.flight;
            Dialogs.save(app);
            app.rebuild();
        })).width(130).height(40).left().expandX();

        if (touch) {
            Table sharp = card(list, "Tasvir aniqligi", "FPS ga eng ko'p shu ta'sir qiladi. \"Avto\" o'yin vaqtida FPS ni o'lchaydi: "
                    + "past bo'lsa va foydasi tegsa, aniqlikni o'zi kamaytiradi hamda eslab qoladi. Fabric yoki Quilt bor versiyalarda ishlaydi.");
            for (int r : new int[] {0, 35, 50, 75, 100}) {
                sharp.add(app.button(r == 0 ? "Avto" : r + "%", r == s.resolution ? t.primary : t.line, () -> {
                    s.resolution = r;
                    Dialogs.save(app);
                    app.rebuild();
                })).height(40).minWidth(84).left().padRight(6);
            }
            sharp.add().growX();
        }
    }

    private void memory(Table list, Settings s) {
        Theme t = app.theme();
        boolean touch = app.platform.touch();
        Table memory = card(list, "O'yin xotirasi", touch ? "Avtomatik qiymat telefonga qarab tanlanadi. Juda ko'p bersangiz, Android o'yinni yopib qo'yishi mumkin."
                : "Avtomatik qiymat kompyuterga qarab tanlanadi. Ko'p modli yig'mada ko'paytiring.");
        int most = Math.max(Settings.MIN_MEMORY + 512, app.platform.memoryMb() * (touch ? 2 : 3) / 4 / 256 * 256);
        Slider slider = new Slider(Settings.MIN_MEMORY, most, 256, false, t.slider);
        slider.setValue(s.effectiveMemory());
        Label amount = app.label("", t.button, Theme.GOLD);
        Runnable show = () -> amount.setText(touch && s.memoryMb == 0 ? "Avto"
                : String.format(Locale.ROOT, "%.1f GB", s.effectiveMemory() / 1024f) + (s.memoryMb == 0 ? " (avto)" : ""));
        show.run();
        slider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                s.memoryMb = (int) slider.getValue();
                show.run();
                if (!slider.isDragging()) {
                    Dialogs.save(app);
                }
            }
        });
        memory.add(slider).growX().height(30);
        memory.add(amount).width(150).padLeft(14);
        memory.add(app.button("Avto", t.normal, () -> {
            s.memoryMb = 0;
            Dialogs.save(app);
            app.rebuild();
        })).height(40).padLeft(6);

    }

    private void phone(Table list, Settings s) {
        Theme t = app.theme();
        Table buttons = card(list, "Tugmalar", "Hozir: " + s.buttons.title() + ", " + s.buttonStyle.title().toLowerCase(Locale.ROOT)
                + ". O'yin ichida \"Ko'proq\" → \"Sozlash\" orqali har birini alohida ham o'zgartirasiz.");
        buttons.add(app.iconButton(Icons.BUTTONS, "Turini tanlash", t.primary, () -> app.open(new ControlsView(app)))).height(42).left().expandX();

        Table draw = card(list, "Grafika", "O'yin qora ekran bo'lib qolsa yoki yopilib ketsa, boshqasini tanlab ko'ring.");
        draw.add(app.button(s.renderer.title(), t.chipButton, () -> Dialogs.pick(app, "Grafika", "Avtomatik rejim versiyaga qarab tanlaydi.",
                List.of(Renderer.values()), Renderer::title, s.renderer, picked -> {
                    s.renderer = picked;
                    Dialogs.save(app);
                    app.rebuild();
                }))).height(42).minWidth(180).left().expandX();

        Table log = card(list, "Oxirgi o'yin jurnali", "O'yin ochilmasa, shu faylni yuboring: sababi unda yoziladi. Akkaunt kaliti fayldan o'chiriladi.");
        log.add(app.button("Jurnalni yuborish", t.normal, () -> app.platform.open(app.launcher.root()))).height(42).left().expandX();

        Table engine = card(list, "Dvigatel", "O'yinni telefonda Amethyst-Android ochadi. U ochiq kodli dastur, litsenziyasi LGPL-3.0.");
        engine.add(app.button("Kodini ko'rish", t.normal, () -> Gdx.net.openURI("https://github.com/AngelAuraMC/Amethyst-Android")))
                .height(42).left().expandX();
    }

    private void computer(Table list, Settings s) {
        Theme t = app.theme();
        Table java = card(list, "O'z Java dasturingiz", "Bo'sh qoldiring: har bir versiyaga kerakli Java o'zi yuklanadi.");
        TextField path = new TextField(s.javaPath, t.field);
        path.setMessageText("Avtomatik");
        path.setTextFieldListener((field, c) -> {
            s.javaPath = field.getText().strip();
            Dialogs.save(app);
        });
        java.add(path).growX().height(42);

        Table files = card(list, "Fayllar", app.launcher.root().toString());
        files.add(app.button("Papkani ochish", t.normal, () -> app.platform.open(app.launcher.root()))).height(42).left().expandX();
    }

    private Table card(Table list, String title, String text) {
        Theme t = app.theme();
        Table card = new Table();
        card.setBackground(t.card);
        card.left();
        card.add(app.label(title, t.button, Theme.TEXT)).left().colspan(6).row();
        card.add(app.wrapped(text, t.small, Theme.MUTED)).growX().left().colspan(6).padBottom(8).row();
        list.add(card).growX().padBottom(8).padRight(10).row();
        return card;
    }

    private TextButton toggle(boolean on, Runnable action) {
        return app.button(on ? "Yoqilgan" : "O'chirilgan", on ? app.theme().primary : app.theme().normal, action);
    }
}
