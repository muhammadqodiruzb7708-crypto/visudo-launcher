package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ProgressBar;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

/** Colors, fonts and the look of every control. Made again whenever the size of the window changes the scale. */
final class Theme implements Disposable {
    static final Color TEXT = new Color(0xf4f1e8ff);
    static final Color MUTED = new Color(0xb4bac9ff);
    static final Color ACCENT = new Color(0x4fd8cdff);
    static final Color GOLD = new Color(0xffd27aff);
    static final Color BAD = new Color(0xff8f83ff);
    static final Color GOOD = new Color(0x8fe08aff);

    private final Array<Disposable> owned = new Array<>();
    final BitmapFont logo;
    final BitmapFont title;
    final BitmapFont button;
    /** Names of worlds, servers and mods: a plain font, because every letter and digit must be clear. */
    final BitmapFont name;
    final BitmapFont body;
    final BitmapFont small;

    final Drawable panel;
    final Drawable card;
    final Drawable cardOver;
    final Drawable veil;
    final Drawable chip;
    final TextButton.TextButtonStyle normal;
    final TextButton.TextButtonStyle primary;
    final TextButton.TextButtonStyle quiet;
    final TextButton.TextButtonStyle tab;
    /** Lines of the version list; digits need the plain font. */
    final TextButton.TextButtonStyle line;
    final TextButton.TextButtonStyle chipButton;
    final TextField.TextFieldStyle field;
    final ScrollPane.ScrollPaneStyle scroll;
    final Slider.SliderStyle slider;
    final ProgressBar.ProgressBarStyle progress;

    Theme(float scale) {
        FreeTypeFontGenerator pixel = own(new FreeTypeFontGenerator(Gdx.files.classpath("visudo/fonts/PixelifySans.ttf")));
        FreeTypeFontGenerator plain = own(new FreeTypeFontGenerator(Gdx.files.classpath("visudo/fonts/FiraSans.ttf")));
        logo = font(pixel, 62, scale, true);
        title = font(pixel, 30, scale, true);
        button = font(pixel, 21, scale, true);
        name = font(plain, 20, scale, false);
        body = font(plain, 17, scale, false);
        small = font(plain, 14, scale, true);

        panel = box(0x0d1222e0, 0x2a3552ff, 0, 0, 14);
        card = box(0x18203ae6, 0x2b3658ff, 0, 0, 10);
        cardOver = box(0x212c4eee, 0x4fd8cdff, 0, 0, 10);
        veil = box(0x060914b8, 0x060914b8, 0, 0, 0);
        chip = box(0x0a0f1ee6, 0x35426aff, 0, 0, 6);

        normal = button(box(0x222c49f0, 0x0a0e1aff, 0x3c4a74ff, 0x161d33ff, 12),
                box(0x2e3b62ff, 0xf4f1e8ff, 0x5266a0ff, 0x1d2743ff, 12), box(0x171f36ff, 0xf4f1e8ff, 0x10162aff, 0x2e3b62ff, 12), TEXT);
        primary = button(box(0x138f86ff, 0x06302eff, 0x37c4b8ff, 0x0b5f5aff, 12),
                box(0x18a89dff, 0xf4f1e8ff, 0x5fe0d5ff, 0x0d746dff, 12), box(0x0c6761ff, 0xf4f1e8ff, 0x084844ff, 0x138f86ff, 12), Color.WHITE);
        quiet = button(box(0x00000000, 0x00000000, 0, 0, 8), box(0x2a355888, 0x4a5a8aff, 0, 0, 8), box(0x18203aff, 0x4a5a8aff, 0, 0, 8), MUTED);
        quiet.overFontColor = TEXT;
        tab = button(box(0x10172bcc, 0x2a3552ff, 0, 0, 10), box(0x212c4eff, 0x4a5a8aff, 0, 0, 10), box(0x212c4eff, 0x4fd8cdff, 0, 0, 10), MUTED);
        tab.checked = box(0x1a5b62ff, 0x4fd8cdff, 0, 0, 10);
        tab.checkedFontColor = TEXT;
        line = new TextButton.TextButtonStyle(tab);
        line.font = name;
        line.fontColor = TEXT;
        chipButton = button(box(0x0a0f1ee6, 0x4a5a8aff, 0, 0, 8), box(0x18203aff, 0xffd27aff, 0, 0, 8), box(0x060914ff, 0xffd27aff, 0, 0, 8), GOLD);
        chipButton.font = small;

        field = new TextField.TextFieldStyle(body, TEXT, box(0xf4f1e8ff, 0xf4f1e8ff, 0, 0, 0), box(0x2b7f8fff, 0x2b7f8fff, 0, 0, 0),
                box(0x0a0f1ef0, 0x35426aff, 0, 0, 10));
        field.focusedBackground = box(0x0a0f1eff, 0x4fd8cdff, 0, 0, 10);
        field.messageFont = body;
        field.messageFontColor = new Color(0x7f89a3ff);
        field.cursor.setMinWidth(2);

        scroll = new ScrollPane.ScrollPaneStyle();
        scroll.vScroll = box(0x0a0f1e88, 0x0a0f1e88, 0, 0, 0);
        scroll.vScroll.setMinWidth(8);
        scroll.vScrollKnob = box(0x4a5a8aff, 0x4a5a8aff, 0, 0, 0);
        scroll.vScrollKnob.setMinWidth(8);

        slider = new Slider.SliderStyle(box(0x0a0f1eff, 0x35426aff, 0, 0, 0), box(0x37c4b8ff, 0x06302eff, 0x8ff0e7ff, 0x138f86ff, 0));
        slider.background.setMinHeight(10);
        slider.knob.setMinWidth(16);
        slider.knob.setMinHeight(26);
        slider.knobBefore = box(0x138f86ff, 0x35426aff, 0, 0, 0);
        slider.knobBefore.setMinHeight(10);

        progress = new ProgressBar.ProgressBarStyle(box(0x0a0f1eff, 0x35426aff, 0, 0, 0), null);
        progress.background.setMinHeight(18);
        progress.knobBefore = box(0x138f86ff, 0x0a0f1eff, 0x37c4b8ff, 0x0b5f5aff, 0);
        progress.knobBefore.setMinHeight(18);
        progress.knobBefore.setMinWidth(8);
    }

    Label.LabelStyle label(BitmapFont font, Color color) {
        return new Label.LabelStyle(font, color);
    }

    private TextButton.TextButtonStyle button(Drawable up, Drawable over, Drawable down, Color text) {
        TextButton.TextButtonStyle s = new TextButton.TextButtonStyle(up, down, null, button);
        s.over = over;
        s.focused = over;
        s.disabled = box(0x151b2ce0, 0x0a0e1aff, 0, 0, 12);
        s.fontColor = text;
        s.disabledFontColor = new Color(0x737c93ff);
        return s;
    }

    /** A flat box with a two pixel frame and, when given, a light upper and a dark lower edge inside it. */
    private Drawable box(int fill, int frame, int light, int dark, int padding) {
        int n = 12;
        Pixmap p = new Pixmap(n, n, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                int edge = Math.min(Math.min(x, y), Math.min(n - 1 - x, n - 1 - y));
                int c = fill;
                if (edge < 2) {
                    c = frame;
                } else if (light != 0 && (y < 4 || x < 4) && x < n - 4) {
                    c = light;
                } else if (dark != 0 && (y >= n - 4 || x >= n - 4)) {
                    c = dark;
                }
                p.drawPixel(x, y, c);
            }
        }
        Texture t = own(new Texture(p));
        t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        p.dispose();
        NinePatchDrawable d = new NinePatchDrawable(new NinePatch(t, 4, 4, 4, 4));
        d.setPadding(padding * 0.7f, padding * 1.4f, padding * 0.7f, padding * 1.4f);
        d.setMinWidth(0);
        d.setMinHeight(0);
        return d;
    }

    private BitmapFont font(FreeTypeFontGenerator g, int size, float scale, boolean shadow) {
        FreeTypeFontGenerator.FreeTypeFontParameter p = new FreeTypeFontGenerator.FreeTypeFontParameter();
        p.size = Math.max(8, Math.round(size * scale));
        p.incremental = true;
        p.characters = FreeTypeFontGenerator.DEFAULT_CHARS;
        p.minFilter = Texture.TextureFilter.Linear;
        p.magFilter = Texture.TextureFilter.Linear;
        if (shadow) {
            p.shadowOffsetX = Math.max(1, Math.round(size * scale / 14));
            p.shadowOffsetY = p.shadowOffsetX;
            p.shadowColor = new Color(0, 0, 0, 0.55f);
        }
        BitmapFont f = own(g.generateFont(p));
        f.getData().setScale(1 / scale);
        f.setUseIntegerPositions(false);
        f.getData().markupEnabled = false;
        return f;
    }

    private <T extends Disposable> T own(T d) {
        owned.add(d);
        return d;
    }

    @Override
    public void dispose() {
        // Fonts first: they still use their generators.
        for (int i = owned.size - 1; i >= 0; i--) {
            owned.get(i).dispose();
        }
    }
}
