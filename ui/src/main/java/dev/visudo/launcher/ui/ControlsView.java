package dev.visudo.launcher.ui;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;
import dev.visudo.launcher.core.Controls;
import dev.visudo.launcher.core.Settings;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/** Buttons over the game: ready layouts and looks, with a picture of what they will be. */
final class ControlsView extends View {
    /** The text font has no arrows. */
    private static final Map<String, String> ARROWS = Map.of("▲", Icons.UP, "▼", Icons.DOWNWARD, "◄", Icons.BACK, "►", Icons.FORWARD,
            "◤", Icons.UP_LEFT, "◥", Icons.UP_RIGHT, "◆", Icons.DIAMOND, "♤", Icons.SPADE);

    private Texture picture;

    ControlsView(LauncherApp app) {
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
        Table body = new Table();
        app.header(root, "Tugmalar").add(app.iconButton(Icons.RESET, "Asliga qaytarish", t.normal, () -> Dialogs.confirm(app,
                "Asliga qaytarilsinmi?", "O'yin ichida tugmalarga kiritgan o'zgarishlaringiz ham bekor bo'ladi.", "Qaytarish", () -> {
                    s.buttonSize = 100;
                    s.buttonOpacity = 100;
                    s.buttonRevision++;
                    changed();
                }))).height(42);

        Table choices = new Table();
        choices.top().left();
        choices.add(app.label("Joylashuv", t.button, Theme.TEXT)).left().padBottom(6).row();
        for (Controls.Layout l : Controls.Layout.values()) {
            TextButton b = app.button(l.title(), l == s.buttons ? t.primary : t.line, () -> {
                s.buttons = l;
                if (l == Controls.Layout.MQAH) {
                    // It was drawn in red; any other look can be picked afterwards.
                    s.buttonStyle = Controls.Style.RED;
                }
                changed();
            });
            choices.add(b).growX().height(38).padBottom(5).padRight(10).row();
        }
        Table side = new Table();
        side.add(app.scroll(choices)).grow();
        body.add(side).width(210).growY().padRight(14);

        Table right = new Table();
        right.top();
        float width = Math.min(1000, app.width() - 48) - 32 - 224;
        float dpHeight = dpHeight();
        float dpWidth = dpHeight * Gdx.graphics.getWidth() / Gdx.graphics.getHeight();
        int most = most(s);
        float height = Math.min(width * dpHeight / dpWidth, app.height() - 226);
        right.add(preview(s, dpWidth, dpHeight, height * dpWidth / dpHeight, height)).size(height * dpWidth / dpHeight, height).padBottom(6).row();
        right.add(app.wrapped(s.buttons.text(), t.small, Theme.MUTED)).growX().padBottom(8).row();

        Table styles = new Table();
        for (Controls.Style style : Controls.Style.values()) {
            TextButton.TextButtonStyle look = new TextButton.TextButtonStyle(style == s.buttonStyle ? t.primary : t.line);
            // Seven of them have to fit next to each other on short phones too.
            look.font = t.small;
            styles.add(app.button(style.title(), look, () -> {
                s.buttonStyle = style;
                changed();
            })).height(36).growX().uniformX().minWidth(0).padRight(5);
        }
        right.add(styles).growX().padBottom(8).row();
        Table sliders = new Table();
        slider(sliders, "O'lcham", Controls.MIN_SIZE, most, s.buttonSize, v -> s.buttonSize = v);
        slider(sliders, "Quyuqlik", Controls.MIN_OPACITY, 100, s.buttonOpacity, v -> s.buttonOpacity = v);
        right.add(sliders).growX().row();
        body.add(right).grow();
        root.add(body).grow();
    }

    private static boolean phone() {
        return Gdx.app.getType() == Application.ApplicationType.Android;
    }

    private static float dpHeight() {
        return phone() ? Gdx.graphics.getHeight() / Gdx.graphics.getDensity() : 400;
    }

    private static int most(Settings s) {
        float dp = dpHeight();
        return Controls.maxSize(s.buttons, dp * Gdx.graphics.getWidth() / Gdx.graphics.getHeight(), dp);
    }

    private void changed() {
        Settings s = app.launcher.settings();
        s.buttonSize = Math.min(s.buttonSize, most(s));
        Dialogs.save(app);
        app.rebuild();
    }

    private void slider(Table to, String title, int from, int most, int value, IntConsumer set) {
        Theme t = app.theme();
        Slider slider = new Slider(from, Math.max(from + 5, most), 5, false, t.slider);
        slider.setValue(value);
        Label amount = app.label(value + "%", t.small, Theme.GOLD);
        slider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                int v = Math.min(most, (int) slider.getValue());
                set.accept(v);
                amount.setText(v + "%");
                if (!slider.isDragging()) {
                    // The picture is drawn again; not from inside the slider's own event.
                    Gdx.app.postRunnable(ControlsView.this::changed);
                }
            }
        });
        to.add(app.label(title, t.small, Theme.TEXT)).padRight(8);
        to.add(slider).growX().height(28).padRight(6);
        to.add(amount).width(44).padRight(12);
    }

    private Group preview(Settings s, float dpWidth, float dpHeight, float width, float height) {
        List<Controls.Item> items = new Controls(s.buttons, s.buttonStyle, s.buttonSize, s.buttonOpacity).items(dpWidth, dpHeight);
        float k = width / dpWidth;
        if (picture != null) {
            picture.dispose();
        }
        picture = ControlsPicture.draw(items, dpWidth, Math.round(width * app.pixels()), Math.round(height * app.pixels()));
        Group group = new Group();
        group.setSize(width, height);
        Image image = new Image(picture);
        image.setSize(width, height);
        group.addActor(image);
        for (Controls.Item i : items) {
            Table text = new Table();
            boolean drawn = ARROWS.keySet().stream().anyMatch(i.label()::contains);
            // Two words only stand below each other where there is room for it.
            String[] parts = drawn || i.height() > 46 ? i.label().split(" ") : new String[] {i.label()};
            for (String part : parts) {
                if (ARROWS.containsKey(part)) {
                    Image sign = app.sign(ARROWS.get(part), app.theme().icon, Theme.TEXT);
                    float size = 16 * k;
                    text.add(sign).size(size * sign.getPrefWidth() / Math.max(sign.getPrefWidth(), sign.getPrefHeight()),
                            size * sign.getPrefHeight() / Math.max(sign.getPrefWidth(), sign.getPrefHeight())).pad(1);
                } else {
                    Label l = app.label(part, app.theme().small, Theme.TEXT);
                    // The game writes on its buttons in 14 sp; the small font here is 13 units high.
                    l.setFontScale(l.getFontScaleX() * 14 * k / 13);
                    // Like there, a word too long for its button is written smaller.
                    float room = (i.width() - 6) * k;
                    if (l.getPrefWidth() > room) {
                        l.setFontScale(l.getFontScaleX() * room / l.getPrefWidth());
                    }
                    l.setAlignment(Align.center);
                    text.add(l);
                }
                if (parts.length > 1 && i.height() > 40) {
                    text.row();
                }
            }
            text.getColor().a = s.buttonOpacity / 100f;
            text.setBounds(i.x() * k, height - (i.y() + i.height()) * k, i.width() * k, i.height() * k);
            group.addActor(text);
        }
        return group;
    }

    @Override
    void closed() {
        if (picture != null) {
            picture.dispose();
            picture = null;
        }
    }
}
