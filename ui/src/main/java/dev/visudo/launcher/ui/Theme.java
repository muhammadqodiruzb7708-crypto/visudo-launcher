package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ProgressBar;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

/** Colors, fonts and the glass every control is made of. Made again whenever the size of the window changes the scale. */
final class Theme implements Disposable {
    static final Color TEXT = new Color(0xf4f1e8ff);
    static final Color MUTED = new Color(0xc3cbdeff);
    /** Text on the bright glass of the main button. */
    static final Color INK = new Color(0x06222cff);
    static final Color ACCENT = new Color(0x7df5e6ff);
    static final Color GOLD = new Color(0xffd27aff);
    static final Color BAD = new Color(0xff8f83ff);
    static final Color GOOD = new Color(0x8fe08aff);

    private final Array<Disposable> owned = new Array<>();
    final BitmapFont logo;
    final BitmapFont title;
    final BitmapFont button;
    final BitmapFont name;
    final BitmapFont body;
    final BitmapFont small;
    final BitmapFont icon;
    final BitmapFont iconBig;

    final Drawable panel;
    final Drawable card;
    final Drawable veil;
    final Drawable chip;
    final Drawable tag;
    final TextButton.TextButtonStyle normal;
    final TextButton.TextButtonStyle primary;
    final TextButton.TextButtonStyle quiet;
    final TextButton.TextButtonStyle tab;
    final TextButton.TextButtonStyle line;
    final TextButton.TextButtonStyle chipButton;
    final TextField.TextFieldStyle field;
    final ScrollPane.ScrollPaneStyle scroll;
    final Slider.SliderStyle slider;
    final ProgressBar.ProgressBarStyle progress;

    Theme(float scale, Glass glass) {
        FreeTypeFontGenerator pixel = own(new FreeTypeFontGenerator(Gdx.files.classpath("visudo/fonts/PixelifySans.ttf")));
        FreeTypeFontGenerator medium = own(new FreeTypeFontGenerator(Gdx.files.classpath("visudo/fonts/Manrope-Medium.ttf")));
        FreeTypeFontGenerator bold = own(new FreeTypeFontGenerator(Gdx.files.classpath("visudo/fonts/Manrope-Bold.ttf")));
        FreeTypeFontGenerator signs = own(new FreeTypeFontGenerator(Gdx.files.classpath("visudo/fonts/Lucide.ttf")));
        logo = font(pixel, 58, scale, FreeTypeFontGenerator.DEFAULT_CHARS, true);
        title = font(bold, 26, scale, FreeTypeFontGenerator.DEFAULT_CHARS, false);
        button = font(bold, 17, scale, FreeTypeFontGenerator.DEFAULT_CHARS, false);
        name = font(bold, 17, scale, FreeTypeFontGenerator.DEFAULT_CHARS, false);
        body = font(medium, 16, scale, FreeTypeFontGenerator.DEFAULT_CHARS, false);
        small = font(medium, 13, scale, FreeTypeFontGenerator.DEFAULT_CHARS, false);
        icon = font(signs, 20, scale, Icons.ALL, false);
        iconBig = font(signs, 30, scale, Icons.ALL, false);

        panel = glass.new Pane(0x16213fa8, 0x0a1026c8, 0xffffff90, 26, 16, 14).glow(0x00000070, 30);
        card = glass.new Pane(0x1e2c4e90, 0x121b34a8, 0xffffff50, 18, 14, 8);
        veil = solid(0x05081580);
        tag = glass.new Pane(0x0a0f2090, 0x0a0f20a0, 0xffffff30, 9, 8, 2);
        chip = glass.new Pane(0x0e1730b0, 0x0a1126c0, 0xffffff60, 19, 14, 5);

        normal = button(glass.new Pane(0x4a5d9280, 0x222f5598, 0xffffff70, 16, 14, 6),
                glass.new Pane(0x6d84c090, 0x33457aa8, 0xffffffc0, 16, 14, 6),
                glass.new Pane(0x151f3ec0, 0x1b2850c0, 0xffffffa0, 16, 14, 6), TEXT);
        primary = button(glass.new Pane(0x7df5e6d8, 0x27bccad8, 0xffffffd0, 18, 14, 6).glow(0x2fe0d060, 16),
                glass.new Pane(0xa8fff4e0, 0x45d6e2e0, 0xffffffff, 18, 14, 6).glow(0x2fe0d090, 20),
                glass.new Pane(0x27bccae0, 0x1b93a8e0, 0xffffffb0, 18, 14, 6).glow(0x2fe0d040, 10), INK);
        quiet = button(null, glass.new Pane(0x4a5d9270, 0x2a386270, 0xffffff50, 14, 12, 6),
                glass.new Pane(0x1a254590, 0x1a254590, 0xffffff50, 14, 12, 6), MUTED);
        quiet.overFontColor = TEXT;
        tab = button(glass.new Pane(0x33426d78, 0x18224090, 0xffffff40, 17, 14, 5), glass.new Pane(0x566ba288, 0x2a386298, 0xffffff90, 17, 14, 5),
                glass.new Pane(0x1a2545b0, 0x1a2545b0, 0xffffff90, 17, 14, 5), MUTED);
        tab.checked = glass.new Pane(0xeaf4ffd8, 0xc4d6f0d8, 0xffffffff, 17, 14, 5);
        tab.checkedFontColor = INK;
        // Lines of the version list.
        line = new TextButton.TextButtonStyle(tab);
        line.fontColor = TEXT;
        chipButton = button(glass.new Pane(0x2c3b66a0, 0x141d38b0, 0xffffff70, 18, 14, 5), glass.new Pane(0x4a5d92a8, 0x222f55b0, 0xffd27ad0, 18, 14, 5),
                glass.new Pane(0x0e1730d0, 0x0e1730d0, 0xffd27ad0, 18, 14, 5), GOLD);
        chipButton.disabledFontColor = MUTED;

        field = new TextField.TextFieldStyle(body, TEXT, solid(0xffffffff), solid(0x3fb8c8a0), glass.new Pane(0x070c1cb8, 0x0c1329b0, 0xffffff40, 15, 14, 8));
        field.focusedBackground = glass.new Pane(0x070c1cd0, 0x0c1329c8, 0x7df5e6d0, 15, 14, 8);
        field.messageFont = body;
        field.messageFontColor = new Color(0xa9b4cdff);
        field.cursor.setMinWidth(2);

        scroll = new ScrollPane.ScrollPaneStyle();
        scroll.vScrollKnob = glass.new Pane(0xffffff90, 0xffffff90, 0xffffff40, 3, 0, 0).size(6, 30);

        slider = new Slider.SliderStyle(glass.new Pane(0x070c1cc0, 0x0c1329c0, 0xffffff40, 5, 0, 0).size(0, 10),
                glass.new Pane(0xffffffff, 0xdce9f5ff, 0xffffffff, 13, 0, 0).glow(0x00000060, 6).size(26, 26));
        slider.knobBefore = glass.new Pane(0x7df5e6e8, 0x27bccae8, 0xffffff80, 5, 0, 0).size(0, 10);

        progress = new ProgressBar.ProgressBarStyle(glass.new Pane(0x070c1cc0, 0x0c1329c0, 0xffffff40, 7, 0, 0).size(0, 14), null);
        progress.knobBefore = glass.new Pane(0x7df5e6e8, 0x27bccae8, 0xffffffa0, 7, 0, 0).glow(0x2fe0d050, 8).size(14, 14);
    }

    Label.LabelStyle label(BitmapFont font, Color color) {
        return new Label.LabelStyle(font, color);
    }

    private TextButton.TextButtonStyle button(Drawable up, Drawable over, Drawable down, Color text) {
        TextButton.TextButtonStyle s = new TextButton.TextButtonStyle(up, down, null, button);
        s.over = over;
        s.focused = over;
        s.disabled = up;
        s.fontColor = text;
        s.disabledFontColor = new Color(0x8f99b2ff);
        return s;
    }

    private Drawable solid(int color) {
        Pixmap p = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        p.drawPixel(0, 0, color);
        Texture t = own(new Texture(p));
        p.dispose();
        TextureRegionDrawable d = new TextureRegionDrawable(t);
        d.setMinWidth(0);
        d.setMinHeight(0);
        return d;
    }

    private BitmapFont font(FreeTypeFontGenerator g, int size, float scale, String characters, boolean shadow) {
        FreeTypeFontGenerator.FreeTypeFontParameter p = new FreeTypeFontGenerator.FreeTypeFontParameter();
        p.size = Math.max(8, Math.round(size * scale));
        p.incremental = true;
        p.characters = characters;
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
