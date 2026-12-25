package dev.visudo.launcher.ui;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import dev.visudo.launcher.core.Account;
import dev.visudo.launcher.core.Os;
import dev.visudo.launcher.core.Settings;
import java.util.Locale;

/** Memory, Java, versions, account. Every change is saved at once. */
final class SettingsView extends View {
    SettingsView(LauncherApp app) {
        super(app);
    }

    @Override
    Scene.Shot shot() {
        return Scene.Shot.SETTINGS;
    }

    @Override
    void build(Table root) {
        Theme t = app.theme();
        Settings s = app.launcher.settings();
        root.pad(20, 40, 24, 40);
        app.header(root, "Sozlamalar");
        Table list = new Table();
        list.top().left();

        if (!app.platform.touch()) {
            computer(list, s);
        }
        Table versions = card(list, "Sinov versiyalari", "Snapshot, beta va alfa versiyalar ham ro'yxatlarda ko'rinadi.");
        versions.add(toggle(s.snapshots, () -> {
            s.snapshots = !s.snapshots;
            Dialogs.save(app);
            app.rebuild();
        })).width(130).height(40).left().expandX();

        Account a = app.launcher.accounts().current();
        Table account = card(list, "Akkaunt", a == null ? "Kirilmagan" : a.name());
        if (a == null) {
            account.add(app.button("Akkauntga kirish", t.primary, () -> Dialogs.login(app))).height(42).left().expandX();
        } else {
            account.add(app.button("Chiqish", t.normal, () -> app.jobs.run(() -> {
                app.launcher.accounts().signOut();
                return null;
            }, x -> {
                app.wearSkin();
                app.rebuild();
            }, app::fail))).height(42).left().expandX();
        }
        root.add(app.scroll(list)).grow();
    }

    /** Settings that only mean something where the game itself runs. */
    private void computer(Table list, Settings s) {
        Theme t = app.theme();
        Table memory = card(list, "O'yin xotirasi", "Avtomatik qiymat kompyuterga qarab tanlanadi. Ko'p modli yig'mada ko'paytiring.");
        int most = Math.max(Settings.MIN_MEMORY + 512, Os.memoryMb() * 3 / 4 / 256 * 256);
        Slider slider = new Slider(Settings.MIN_MEMORY, most, 256, false, t.slider);
        slider.setValue(s.effectiveMemory());
        Label amount = app.label("", t.button, Theme.GOLD);
        Runnable show = () -> amount.setText(String.format(Locale.ROOT, "%.1f GB", s.effectiveMemory() / 1024f) + (s.memoryMb == 0 ? " (avto)" : ""));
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
        card.add(app.label(title, t.button, Theme.TEXT)).left().colspan(3).row();
        card.add(app.wrapped(text, t.small, Theme.MUTED)).growX().left().colspan(3).padBottom(8).row();
        list.add(card).growX().padBottom(8).padRight(10).row();
        return card;
    }

    private TextButton toggle(boolean on, Runnable action) {
        return app.button(on ? "Yoqilgan" : "O'chirilgan", on ? app.theme().primary : app.theme().normal, action);
    }
}
