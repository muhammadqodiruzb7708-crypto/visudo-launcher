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

/** Colors, fonts and the black glass every control is made of. Made again whenever the size of the window changes the scale. */
final class Theme implements Disposable {
    static final Color TEXT = new Color(0xf4f1e8ff);
    static final Color MUTED = new Color(0xbdb9b4ff);
    /** Text on the bright glass of the main button. */
    static final Color INK = new Color(0x0d0c0fff);
    static final Color ACCENT = new Color(0xffd08aff);
    static final Color GOLD = new Color(0xffc46eff);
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
    /** Plain white, to be colored. */
    final Drawable white;
    /** The owner's logo without its word. */
    final Drawable mark;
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

        panel = glass.new Pane(0x0b0a0eb0, 0x050407c8, 0xffffff70, 26, 16, 14).glow(0x00000080, 30);
        card = glass.new Pane(0x17151ab8, 0x0c0b0fc4, 0xffffff38, 18, 14, 8);
        veil = solid(0x030204a0);
        white = solid(0xffffffff);
        tag = glass.new Pane(0x08070a90, 0x08070aa0, 0xffffff30, 9, 8, 2);
        chip = glass.new Pane(0x100e13b0, 0x08070ac0, 0xffffff50, 19, 14, 5);

        normal = button(glass.new Pane(0x2c292fa8, 0x141217bc, 0xffffff58, 16, 14, 6),
                glass.new Pane(0x4b464e94, 0x262229ac, 0xffd9a0c0, 16, 14, 6),
                glass.new Pane(0x0a090cc8, 0x141217c8, 0xffd9a090, 16, 14, 6), TEXT);
        primary = button(glass.new Pane(0xfffaf0e6, 0xd6cfc6e0, 0xffffffff, 18, 14, 6).glow(0xffd9a048, 18),
                glass.new Pane(0xffffffee, 0xf2e6d4ea, 0xffffffff, 18, 14, 6).glow(0xffd9a080, 22),
                glass.new Pane(0xc9c2bae6, 0xaaa39ce6, 0xffffffb0, 18, 14, 6).glow(0xffd9a030, 10), INK);
        quiet = button(null, glass.new Pane(0x3a363e70, 0x221f2670, 0xffffff40, 14, 12, 6),
                glass.new Pane(0x18161b90, 0x18161b90, 0xffffff40, 14, 12, 6), MUTED);
        quiet.overFontColor = TEXT;
        tab = button(glass.new Pane(0x252229a4, 0x100e13b4, 0xffffff30, 17, 14, 5), glass.new Pane(0x46414a88, 0x26222998, 0xffffff80, 17, 14, 5),
                glass.new Pane(0x18161bb0, 0x18161bb0, 0xffffff80, 17, 14, 5), MUTED);
        tab.checked = glass.new Pane(0xfaf4ead8, 0xd6cfc6d8, 0xffffffff, 17, 14, 5);
        tab.checkedFontColor = INK;
        // Lines of the version list.
        line = new TextButton.TextButtonStyle(tab);
        line.fontColor = TEXT;
        chipButton = button(glass.new Pane(0x1f1c22a0, 0x0c0b0fb4, 0xffffff58, 18, 14, 5), glass.new Pane(0x3c373fa8, 0x1e1b21b4, 0xffd27ad0, 18, 14, 5),
                glass.new Pane(0x08070ad0, 0x08070ad0, 0xffd27ad0, 18, 14, 5), GOLD);
        chipButton.disabledFontColor = MUTED;

        field = new TextField.TextFieldStyle(body, TEXT, solid(0xffffffff), solid(0xc98f3ca0), glass.new Pane(0x050406b8, 0x0c0b0eb0, 0xffffff38, 15, 14, 8));
        field.focusedBackground = glass.new Pane(0x050406d0, 0x0c0b0ec8, 0xffd08ad0, 15, 14, 8);
        field.messageFont = body;
        field.messageFontColor = new Color(0xa39e99ff);
        field.cursor.setMinWidth(2);

        scroll = new ScrollPane.ScrollPaneStyle();
        scroll.vScrollKnob = glass.new Pane(0xffffff90, 0xffffff90, 0xffffff40, 3, 0, 0).size(6, 30);

        slider = new Slider.SliderStyle(glass.new Pane(0x050406c0, 0x0c0b0ec0, 0xffffff38, 5, 0, 0).size(0, 10),
                glass.new Pane(0xffffffff, 0xe8e0d6ff, 0xffffffff, 13, 0, 0).glow(0x00000060, 6).size(26, 26));
        slider.knobBefore = glass.new Pane(0xffd99ae8, 0xe0954ae8, 0xffffff80, 5, 0, 0).size(0, 10);

        progress = new ProgressBar.ProgressBarStyle(glass.new Pane(0x050406a0, 0x0c0b0ea0, 0xffffff38, 4, 0, 0).size(0, 8), null);
        progress.knobBefore = glass.new Pane(0xfff0d0f0, 0xffc46ef0, 0xffffffa0, 4, 0, 0).glow(0xffc46e60, 10).size(8, 8);
        Texture sign = own(new Texture(Gdx.files.classpath("visudo/logo.png"), true));
        sign.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        mark = new TextureRegionDrawable(sign);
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
        s.disabledFontColor = new Color(0x8f8a86ff);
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
