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
import dev.visudo.launcher.core.Look;

/** Colors, fonts and the black glass every control is made of. Made again whenever the size of the window changes the scale. */
final class Theme implements Disposable {
    static final Color TEXT = new Color(0xf4f1e8ff);
    static final Color MUTED = new Color(0xbdb9b4ff);
    /** Text on the bright glass of the main button. */
    static final Color INK = new Color(0x0d0c0fff);
    /** These two are the player's choice, see {@link #dye}. */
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

    private final Look look;

    /** @param color as 0xrrggbbaa: a warm one of ours becomes the chosen color, everything grey stays as it is */
    private int dye(int color) {
        if (look.paint == Look.Paint.GOLD) {
            return color;
        }
        int r = color >>> 24;
        int g = color >>> 16 & 255;
        int b = color >>> 8 & 255;
        if (r - b < 24) {
            return color;
        }
        // As far from white as the warm color was.
        float strong = Math.min(1, (r - b) / 117f);
        int rgb = look.paint.rgb();
        int nr = Math.round(r + ((rgb >> 16 & 255) - r) * strong);
        int ng = Math.round(g + ((rgb >> 8 & 255) - g) * strong);
        int nb = Math.round(b + ((rgb & 255) - b) * strong);
        return nr << 24 | ng << 16 | nb << 8 | color & 255;
    }

    /** The dark glass itself, thicker, thinner or colored. */
    private int smoke(int color) {
        int alpha = color & 255;
        int r = color >>> 24;
        int g = color >>> 16 & 255;
        int b = color >>> 8 & 255;
        switch (look.glass) {
            case CLEAR -> alpha = alpha * 52 / 100;
            case SOLID -> alpha = Math.min(255, alpha + (255 - alpha) * 8 / 10);
            case DYED -> {
                int rgb = look.paint.rgb();
                r = Math.round(r + (rgb >> 16 & 255) * 0.16f);
                g = Math.round(g + (rgb >> 8 & 255) * 0.16f);
                b = Math.round(b + (rgb & 255) * 0.16f);
            }
            default -> { }
        }
        return Math.min(255, r) << 24 | Math.min(255, g) << 16 | Math.min(255, b) << 8 | alpha;
    }

    Theme(float scale, Glass glass, Look look) {
        this.look = look;
        ACCENT.set(dye(0xffd08aff));
        GOLD.set(dye(0xffc46eff));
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

        panel = glass.new Pane(smoke(0x0b0a0eb0), smoke(0x050407c8), dye(0xffffff70), 26, 16, 14).glow(dye(0x00000080), 30);
        card = glass.new Pane(smoke(0x17151ab8), smoke(0x0c0b0fc4), dye(0xffffff38), 18, 14, 8);
        veil = solid(0x030204a0);
        white = solid(0xffffffff);
        tag = glass.new Pane(smoke(0x08070a90), smoke(0x08070aa0), dye(0xffffff30), 9, 8, 2);
        chip = glass.new Pane(smoke(0x100e13b0), smoke(0x08070ac0), dye(0xffffff50), 19, 14, 5);

        normal = button(glass.new Pane(smoke(0x2c292fa8), smoke(0x141217bc), dye(0xffffff58), 16, 14, 6),
                glass.new Pane(smoke(0x4b464e94), smoke(0x262229ac), dye(0xffd9a0c0), 16, 14, 6),
                glass.new Pane(smoke(0x0a090cc8), smoke(0x141217c8), dye(0xffd9a090), 16, 14, 6), TEXT);
        primary = button(glass.new Pane(dye(0xfffaf0e6), dye(0xd6cfc6e0), 0xffffffff, 18, 14, 6).glow(dye(0xffd9a048), 18),
                glass.new Pane(dye(0xffffffee), dye(0xf2e6d4ea), 0xffffffff, 18, 14, 6).glow(dye(0xffd9a080), 22),
                glass.new Pane(dye(0xc9c2bae6), dye(0xaaa39ce6), dye(0xffffffb0), 18, 14, 6).glow(dye(0xffd9a030), 10), INK);
        quiet = button(null, glass.new Pane(smoke(0x3a363e70), smoke(0x221f2670), dye(0xffffff40), 14, 12, 6),
                glass.new Pane(smoke(0x18161b90), smoke(0x18161b90), dye(0xffffff40), 14, 12, 6), MUTED);
        quiet.overFontColor = TEXT;
        tab = button(glass.new Pane(smoke(0x252229a4), smoke(0x100e13b4), dye(0xffffff30), 17, 14, 5), glass.new Pane(smoke(0x46414a88), smoke(0x26222998), dye(0xffffff80), 17, 14, 5),
                glass.new Pane(smoke(0x18161bb0), smoke(0x18161bb0), dye(0xffffff80), 17, 14, 5), MUTED);
        tab.checked = glass.new Pane(dye(0xfaf4ead8), dye(0xd6cfc6d8), 0xffffffff, 17, 14, 5);
        tab.checkedFontColor = INK;
        // Lines of the version list.
        line = new TextButton.TextButtonStyle(tab);
        line.fontColor = TEXT;
        chipButton = button(glass.new Pane(smoke(0x1f1c22a0), smoke(0x0c0b0fb4), dye(0xffffff58), 18, 14, 5), glass.new Pane(smoke(0x3c373fa8), smoke(0x1e1b21b4), dye(0xffd27ad0), 18, 14, 5),
                glass.new Pane(smoke(0x08070ad0), smoke(0x08070ad0), dye(0xffd27ad0), 18, 14, 5), GOLD);
        chipButton.disabledFontColor = MUTED;

        field = new TextField.TextFieldStyle(body, TEXT, solid(0xffffffff), solid(dye(0xc98f3ca0)), glass.new Pane(smoke(0x050406b8), smoke(0x0c0b0eb0), dye(0xffffff38), 15, 14, 8));
        field.focusedBackground = glass.new Pane(smoke(0x050406d0), smoke(0x0c0b0ec8), dye(0xffd08ad0), 15, 14, 8);
        field.messageFont = body;
        field.messageFontColor = new Color(0xa39e99ff);
        field.cursor.setMinWidth(2);

        scroll = new ScrollPane.ScrollPaneStyle();
        scroll.vScrollKnob = glass.new Pane(dye(0xffffff90), dye(0xffffff90), dye(0xffffff40), 3, 0, 0).size(6, 30);

        slider = new Slider.SliderStyle(glass.new Pane(smoke(0x050406c0), smoke(0x0c0b0ec0), dye(0xffffff38), 5, 0, 0).size(0, 10),
                glass.new Pane(0xffffffff, dye(0xe8e0d6ff), 0xffffffff, 13, 0, 0).glow(dye(0x00000060), 6).size(26, 26));
        slider.knobBefore = glass.new Pane(dye(0xffd99ae8), dye(0xe0954ae8), dye(0xffffff80), 5, 0, 0).size(0, 10);

        progress = new ProgressBar.ProgressBarStyle(glass.new Pane(smoke(0x050406a0), smoke(0x0c0b0ea0), dye(0xffffff38), 4, 0, 0).size(0, 8), null);
        progress.knobBefore = glass.new Pane(dye(0xfff0d0f0), dye(0xffc46ef0), dye(0xffffffa0), 4, 0, 0).glow(dye(0xffc46e60), 10).size(8, 8);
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
