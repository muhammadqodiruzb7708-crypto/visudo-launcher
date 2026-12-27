package dev.visudo.launcher.ui;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;
import dev.visudo.launcher.core.Look;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Changes everything behind and in the menu. The picture beside the page shows each choice at once. */
final class LookView extends View {
    /** A photo of a phone is not larger; anything else is not a picture. */
    private static final long LARGEST = 40L << 20;

    private enum Part {
        SKY("Osmon", Icons.SKY), GROUND("Yer", Icons.GROUND), SEAT("O'rindiq", Icons.SEAT), PET("Hayvon", Icons.PET), AIR("Havo", Icons.AIR), COLOR("Rang", Icons.LOOK);

        final String title;
        final String sign;

        Part(String title, String sign) {
            this.title = title;
            this.sign = sign;
        }
    }

    private Part part = Part.SKY;

    LookView(LauncherApp app) {
        super(app);
    }

    @Override
    boolean besideFigure() {
        return true;
    }

    @Override
    Scene.Shot shot() {
        return part == Part.SKY ? Scene.Shot.SKY : Scene.Shot.HOME;
    }

    @Override
    void build(Table root) {
        Theme t = app.theme();
        Look look = app.launcher.settings().look;
        Table head = app.header(root, "Ko'rinish");
        head.add(app.iconButton(Icons.GIFT, "Tasodifiy", t.normal, this::surprise)).height(40).padRight(8);
        head.add(app.iconButton(Icons.RESET, "", t.normal, this::reset)).size(44, 40);

        Table parts = new Table();
        for (Part p : Part.values()) {
            TextButton b = app.button(p.title, p == part ? t.primary : t.normal, () -> {
                part = p;
                app.open(this);
            });
            b.clearChildren();
            b.pad(6, 4, 5, 4);
            b.add(app.sign(p.sign, t.icon, p == part ? Theme.INK : Theme.ACCENT)).padBottom(2).row();
            b.add(app.label(p.title, t.small, p == part ? Theme.INK : Theme.TEXT));
            parts.add(b).height(54).growX().uniformX().padRight(6);
        }
        root.add(parts).growX().padBottom(10).row();

        Table list = new Table();
        list.top().left();
        switch (part) {
            case SKY -> {
                choose(list, "Osmonda", Look.Sky.values(), look.sky, v -> look.sky = v);
                if (look.sky == Look.Sky.PICTURE) {
                    file(list, "Rasm", "Galereyangizdagi istalgan rasm: anime, do'stlar, manzara. Foni shaffof PNG eng chiroyli chiqadi.", "sky", "PNG yoki JPG");
                    choose(list, "Rasm qayerda", new Wide[] {Wide.HANGS, Wide.FILLS}, look.wide ? Wide.FILLS : Wide.HANGS, v -> look.wide = v == Wide.FILLS);
                }
                choose(list, "Vaqt", Look.Time.values(), look.time, v -> look.time = v);
            }
            case GROUND -> {
                choose(list, "Yer", Look.Ground.values(), look.ground, v -> look.ground = v);
                choose(list, "Qilich", new Shown[] {Shown.YES, Shown.NO}, look.sword ? Shown.YES : Shown.NO, v -> look.sword = v == Shown.YES);
            }
            case SEAT -> choose(list, "Nimada o'tiradi", Look.Seat.values(), look.seat, v -> look.seat = v);
            case PET -> {
                choose(list, "Yoningizda", Look.Pet.values(), look.pet, v -> look.pet = v);
                name(list, look);
                choose(list, "Ismlar", new Shown[] {Shown.YES, Shown.NO}, look.names ? Shown.YES : Shown.NO, v -> look.names = v == Shown.YES);
                file(list, "Ovozi", "Bosilganda chiqadigan ovoz. O'zingiz yoqtirgan memni yoki o'z ovozingizni qo'ying, boshidan 4 soniyasi olinadi.",
                        "voice-" + look.pet.name().toLowerCase(Locale.ROOT), "MP3 yoki WAV");
            }
            case AIR -> choose(list, "Havoda", Look.Air.values(), look.air, v -> look.air = v);
            default -> {
                choose(list, "Asosiy rang", Look.Paint.values(), look.paint, v -> look.paint = v);
                choose(list, "Shisha", Look.Glass.values(), look.glass, v -> look.glass = v);
            }
        }
        root.add(app.scroll(list)).grow();
    }

    private enum Shown implements Look.Choice {
        YES("Ko'rinsin"), NO("Yashirin");

        private final String title;

        Shown(String title) {
            this.title = title;
        }

        @Override
        public String title() {
            return title;
        }
    }

    private enum Wide implements Look.Choice {
        HANGS("Osmonda turadi"), FILLS("Butun orqa fon");

        private final String title;

        Wide(String title) {
            this.title = title;
        }

        @Override
        public String title() {
            return title;
        }
    }

    private <T extends Look.Choice> void choose(Table list, String title, T[] all, T now, Consumer<T> picked) {
        Theme t = app.theme();
        Table card = card(list, title);
        int column = 0;
        for (T one : all) {
            card.add(app.button(one.title(), one == now ? t.primary : t.line, () -> {
                picked.accept(one);
                changed();
            })).height(44).growX().uniformX().padRight(6).padBottom(6);
            if (++column % 3 == 0) {
                card.row();
            }
        }
        for (; column % 3 != 0; column++) {
            card.add().growX().uniformX().padRight(6);
        }
    }

    private void name(Table list, Look look) {
        Theme t = app.theme();
        Table card = card(list, "Ismi");
        TextField field = new TextField(look.petName, t.field);
        field.setMessageText(look.petName());
        field.setMaxLength(Look.LONGEST_NAME);
        field.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                look.petName = field.getText().strip();
                Dialogs.save(app);
            }
        });
        field.setTextFieldListener((f, c) -> {
            if (c == '\n' || c == '\r') {
                app.rebuild();
            }
        });
        card.add(field).growX().height(44).colspan(3).padRight(6);
    }

    private void file(Table list, String title, String text, String name, String kinds) {
        Theme t = app.theme();
        Table card = card(list, title);
        card.add(app.wrapped(text, t.small, Theme.MUTED)).growX().colspan(3).padBottom(8).row();
        boolean there = Files.isRegularFile(app.lookFile(name));
        if (app.platform.touch()) {
            card.add(app.button(there ? "Almashtirish" : "Tanlash", there ? t.normal : t.primary, () -> app.platform.pick(p -> take(p, name)))).height(44).growX().padRight(6);
        } else {
            card.add(app.wrapped(kinds + " faylni shu oynaga sudrab tashlang.", t.small, Theme.ACCENT)).growX().padRight(6);
        }
        if (there) {
            card.add(app.button("O'zinikiga qaytarish", t.quiet, () -> {
                try {
                    Files.deleteIfExists(app.lookFile(name));
                } catch (IOException e) {
                    app.fail("Faylni o'chirib bo'lmadi: " + e.getMessage());
                }
                changed();
            })).height(44).growX().padRight(6);
        }
    }

    @Override
    void filesDropped(List<Path> files) {
        if (files.isEmpty()) {
            return;
        }
        String name = files.get(0).getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".mp3") || name.endsWith(".wav")) {
            part = Part.PET;
            take(files.get(0), "voice-" + app.launcher.settings().look.pet.name().toLowerCase(Locale.ROOT));
        } else {
            part = Part.SKY;
            app.launcher.settings().look.sky = Look.Sky.PICTURE;
            take(files.get(0), "sky");
        }
    }

    /** Checks the file and keeps a copy of our own. */
    private void take(Path from, String name) {
        boolean sound = name.startsWith("voice");
        app.jobs.run(() -> {
            if (Files.size(from) > LARGEST) {
                throw new IOException("Fayl juda katta.");
            }
            byte[] data = Files.readAllBytes(from);
            if (sound) {
                try {
                    Clip.read(data);
                } catch (IOException e) {
                    throw new IOException("Bu faylni o'qib bo'lmadi. MP3 yoki 16 bitli WAV kerak.", e);
                }
            } else if (!picture(data)) {
                throw new IOException("Bu faylni o'qib bo'lmadi. PNG yoki JPG kerak.");
            }
            Path to = app.lookFile(name);
            Files.createDirectories(to.getParent());
            Files.write(to, data);
            return to;
        }, x -> {
            changed();
            if (sound) {
                app.say("Tayyor. Hayvonni bosib eshitib ko'ring.", Theme.GOOD);
            }
        }, app::fail);
    }

    private static boolean picture(byte[] d) {
        return d.length > 8 && ((d[0] & 255) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G' || (d[0] & 255) == 0xff && (d[1] & 255) == 0xd8);
    }

    private void surprise() {
        Look look = app.launcher.settings().look;
        look.sky = any(Files.isRegularFile(app.lookFile("sky")) ? Look.Sky.values() : java.util.Arrays.copyOf(Look.Sky.values(), Look.Sky.values().length - 1));
        look.ground = any(Look.Ground.values());
        look.seat = any(Look.Seat.values());
        look.pet = any(Look.Pet.values());
        look.air = any(Look.Air.values());
        look.paint = any(Look.Paint.values());
        changed();
    }

    private static <T> T any(T[] all) {
        return all[(int) (Math.random() * all.length)];
    }

    private void reset() {
        Look old = app.launcher.settings().look;
        Look fresh = new Look();
        fresh.petName = old.petName;
        app.launcher.settings().look = fresh;
        changed();
    }

    private void changed() {
        Dialogs.save(app);
        app.dress();
        app.open(this);
    }

    private Table card(Table list, String title) {
        Theme t = app.theme();
        Table card = new Table();
        card.setBackground(t.card);
        card.left();
        card.add(app.label(title, t.button, Theme.TEXT)).left().colspan(3).padBottom(8).align(Align.left).row();
        list.add(card).growX().padBottom(8).padRight(10).row();
        return card;
    }
}
