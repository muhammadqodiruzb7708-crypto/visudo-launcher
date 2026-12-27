package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;
import dev.visudo.launcher.core.Look;
import java.util.Random;

/** What the player and the animal sit on, and what stands around it. The seat is always at the same height. */
final class Furniture implements Disposable {
    private static final float PIXEL = 0.055f;
    private static final int CELLS = 16;

    private static final int WOOD = 0;
    private static final int WOOD_DARK = 1;
    private static final int LEATHER = 2;
    private static final int LEATHER_LIGHT = 3;
    private static final int BLACK = 4;
    private static final int RED = 5;
    private static final int METAL = 6;
    private static final int WHITE = 7;
    private static final int SCREEN = 8;
    private static final int GLOW_A = 9;
    private static final int GLOW_B = 10;
    private static final int BARK = 11;
    private static final int RINGS = 12;
    private static final int FLAME = 13;
    private static final int FLAME_HOT = 14;
    private static final int STONE = 15;
    private static final int[] COLORS = {0x5d4436ff, 0x3b2a22ff, 0x3f5a4aff, 0x55755fff, 0x1b1a20ff, 0xc22f36ff, 0x55565fff, 0xd9d6d0ff,
            0x2b6fd6ff, 0x2fe0d0ff, 0xb35cffff, 0x4b3527ff, 0xb98b5aff, 0xff7a1eff, 0xffd65aff, 0x5a5b62ff};

    private final Look.Seat kind;
    private final Texture boards;
    private final Texture palette;
    private final Boxes still;
    /** Screens, colored lights and flames: they shine by themselves. */
    private final Boxes bright;
    private final Matrix4 base = new Matrix4();
    private final Matrix4 tmp = new Matrix4();

    Furniture(Look.Seat kind) {
        this.kind = kind;
        this.boards = kind == Look.Seat.BENCH ? Scene.boardPicture() : null;
        this.palette = kind == Look.Seat.BENCH ? null : palette();
        this.still = switch (kind) {
            case SOFA -> sofa();
            case STREAM -> stream();
            case LOG -> log();
            default -> new Boxes.Builder(128, 32).box(-24, 6.4f, -5, 48, 2, 10, 0, 0, 0).box(-21, 0, -3.5f, 3, 7, 7, 0, 14, 0)
                    .box(18, 0, -3.5f, 3, 7, 7, 0, 14, 0).at(0, 0, 0);
        };
        this.bright = kind == Look.Seat.STREAM ? screens() : kind == Look.Seat.LOG ? flames() : null;
    }

    private static Boxes.Builder builder() {
        return new Boxes.Builder(CELLS * 8, 8);
    }

    private static Boxes sofa() {
        Boxes.Builder b = builder().plain(-22, 2, -7, 44, 4, 14, LEATHER).plain(-21, 5.6f, -5, 20.6f, 2.8f, 12, LEATHER_LIGHT)
                .plain(0.4f, 5.6f, -5, 20.6f, 2.8f, 12, LEATHER_LIGHT).plain(-22, 2, -12, 44, 20, 5, LEATHER)
                .plain(-20.6f, 9, -7.2f, 20, 11.5f, 2, LEATHER_LIGHT).plain(0.6f, 9, -7.2f, 20, 11.5f, 2, LEATHER_LIGHT)
                .plain(-26, 2, -11, 5, 11.5f, 18, LEATHER).plain(21, 2, -11, 5, 11.5f, 18, LEATHER)
                .plain(-26.4f, 13, -11.4f, 5.8f, 1.4f, 18.8f, LEATHER_LIGHT).plain(20.6f, 13, -11.4f, 5.8f, 1.4f, 18.8f, LEATHER_LIGHT);
        for (int x = -1; x <= 1; x += 2) {
            for (int z = -1; z <= 1; z += 2) {
                b.plain(x * 22 - 1, 0, z * 6 - 2, 2, 2, 2, WOOD_DARK);
            }
        }
        return b.at(0, 0, 0);
    }

    private static Boxes stream() {
        // The player's chair on the right, the desk with the animal on the left.
        Boxes.Builder b = builder().plain(0.5f, 6, -5, 12.5f, 2.4f, 10.5f, BLACK).plain(1.4f, 8, -7.5f, 10.7f, 21, 2.6f, BLACK)
                .plain(2.6f, 9, -5.4f, 2, 17, 0.8f, RED).plain(8.9f, 9, -5.4f, 2, 17, 0.8f, RED).plain(3.6f, 23.5f, -5.2f, 6.3f, 4, 1.4f, RED)
                .plain(-0.6f, 11.4f, -4, 1.8f, 1.2f, 8, BLACK).plain(12.3f, 11.4f, -4, 1.8f, 1.2f, 8, BLACK)
                .plain(-0.2f, 7, -1, 1, 5, 2, METAL).plain(12.7f, 7, -1, 1, 5, 2, METAL)
                .plain(6, 1.6f, -0.8f, 1.6f, 5, 1.6f, METAL).plain(1, 0.8f, -0.9f, 11.6f, 1.2f, 1.8f, METAL).plain(5.9f, 0.8f, -5.6f, 1.8f, 1.2f, 11.2f, METAL)
                // Desk.
                .plain(-38, 7.4f, -9, 36, 1, 16, WOOD).plain(-37, 0, -8, 1.6f, 7.4f, 13.5f, BLACK).plain(-5, 0, -8, 1.6f, 7.4f, 13.5f, BLACK)
                // Two monitors, turned a little by their place.
                .plain(-36.5f, 12, -7.6f, 16, 10, 0.9f, BLACK).plain(-19, 12, -7.6f, 16, 10, 0.9f, BLACK)
                .plain(-29.5f, 8.4f, -7.8f, 2, 4, 1, METAL).plain(-32, 8.4f, -8.4f, 7, 0.5f, 3.4f, METAL)
                .plain(-12, 8.4f, -7.8f, 2, 4, 1, METAL).plain(-14.5f, 8.4f, -8.4f, 7, 0.5f, 3.4f, METAL)
                // Keyboard, mouse and the microphone on its arm.
                .plain(-28, 8.4f, 1.5f, 13, 0.7f, 4.4f, BLACK).plain(-30.6f, 8.4f, 2.4f, 1.5f, 0.6f, 2.4f, WHITE)
                .plain(-36.6f, 8.4f, -2, 1, 9.5f, 1, METAL).plain(-36.6f, 17.3f, -2, 1, 1, 7, METAL).plain(-37, 14.4f, 3.6f, 1.9f, 3.6f, 1.9f, BLACK)
                // The computer under the desk.
                .plain(-15, 0, -7, 7, 7, 10, BLACK);
        return b.at(0, 0, 0);
    }

    private static Boxes screens() {
        Boxes.Builder b = builder().plain(-35.9f, 12.6f, -6.8f, 14.8f, 8.8f, 0.2f, SCREEN).plain(-18.4f, 12.6f, -6.8f, 14.8f, 8.8f, 0.2f, SCREEN)
                .plain(-38, 7.1f, 6.6f, 36, 0.4f, 0.5f, GLOW_B).plain(-14.4f, 0.8f, 2.9f, 0.6f, 5.4f, 0.3f, GLOW_A).plain(-9.2f, 0.8f, 2.9f, 0.6f, 5.4f, 0.3f, GLOW_B)
                .plain(-34.4f, 18, -6.7f, 5, 2, 0.2f, WHITE).plain(-34.4f, 14, -6.7f, 10, 0.7f, 0.2f, GLOW_A).plain(-34.4f, 15.6f, -6.7f, 7.6f, 0.7f, 0.2f, GLOW_A)
                .plain(-16.8f, 14, -6.7f, 1.6f, 3, 0.2f, GLOW_B).plain(-14.4f, 14, -6.7f, 1.6f, 5, 0.2f, GLOW_B).plain(-12, 14, -6.7f, 1.6f, 4, 0.2f, GLOW_A)
                .plain(-9.6f, 14, -6.7f, 1.6f, 6.4f, 0.2f, GLOW_A);
        for (int k = 0; k < 12; k++) {
            for (int row = 0; row < 3; row++) {
                b.plain(-27.6f + k * 1.02f, 9, 2 + row * 1.2f, 0.75f, 0.35f, 0.85f, (k + row) % 5 < 2 ? GLOW_A : GLOW_B);
            }
        }
        return b.at(0, 0, 0);
    }

    private static Boxes log() {
        Boxes.Builder b = builder().plain(-23, 0.6f, -3.6f, 46, 7.2f, 7.2f, BARK).plain(-23, 1.6f, -4.6f, 46, 5.2f, 9.2f, BARK).plain(-22.6f, 7.4f, -2.6f, 45, 0.9f, 5.2f, BARK)
                .plain(-23.4f, 1.8f, -3.4f, 0.6f, 5, 6.8f, RINGS).plain(22.8f, 1.8f, -3.4f, 0.6f, 5, 6.8f, RINGS)
                .plain(17, 8, -1, 2.4f, 4, 2.4f, BARK).plain(17.4f, 12, -0.6f, 1.6f, 0.3f, 1.6f, RINGS);
        // The fire, a step in front of them on the right.
        for (int i = 0; i < 9; i++) {
            float a = i * MathUtils.PI2 / 9;
            b.plain(FIRE_X + MathUtils.cos(a) * 6 - 1.3f, 0, FIRE_Z + MathUtils.sin(a) * 5 - 1.2f, 2.6f, 1.5f + i % 3 * 0.4f, 2.4f, STONE);
        }
        return b.plain(FIRE_X - 4.5f, 0.3f, FIRE_Z - 0.8f, 9, 1.6f, 1.6f, WOOD_DARK).plain(FIRE_X - 0.8f, 1, FIRE_Z - 4, 1.6f, 1.6f, 8, WOOD_DARK).at(0, 0, 0);
    }

    private static final float FIRE_X = 35;
    private static final float FIRE_Z = -6;

    private static Boxes flames() {
        return builder().plain(-2.4f, 0, -2, 4.8f, 3.4f, 4, FLAME).plain(-1.6f, 3, -1.4f, 3, 3, 2.8f, FLAME).plain(-0.4f, 5.8f, -0.7f, 1.4f, 2.4f, 1.4f, FLAME)
                .plain(-1.4f, 0.2f, -2.2f, 2.8f, 2.8f, 4.4f, FLAME_HOT).plain(-0.8f, 2.8f, -1.6f, 1.5f, 1.8f, 3.2f, FLAME_HOT).at(FIRE_X, 1.4f, FIRE_Z);
    }

    /** How far its own fire lights up the surroundings, 0 where there is none. */
    float fire(float time) {
        return kind == Look.Seat.LOG ? 0.9f + 0.10f * MathUtils.sin(time * 9.1f) + 0.07f * MathUtils.sin(time * 14.3f + 1) : 0;
    }

    boolean burns() {
        return kind == Look.Seat.LOG;
    }

    /** The two of them would sit in the back of the sofa otherwise. */
    void render(ShaderProgram shader, float time, float[] day) {
        (boards != null ? boards : palette).bind(0);
        base.idt().scale(PIXEL, PIXEL, PIXEL);
        still.draw(shader, base, tmp, 0, 0, 0);
        if (bright != null) {
            float k = burns() ? 1.15f + 0.15f * MathUtils.sin(time * 11) : 1.25f + 0.05f * MathUtils.sin(time * 2.1f);
            shader.setUniformf("u_day", k, k, k);
            if (burns()) {
                float grow = 1 + 0.16f * MathUtils.sin(time * 8.3f) + 0.10f * MathUtils.sin(time * 13.7f + 2);
                base.translate(FIRE_X, 1.4f, FIRE_Z).scale(1, grow, 1).rotate(0, 1, 0, MathUtils.sin(time * 3.1f) * 14).translate(-FIRE_X, -1.4f, -FIRE_Z);
            }
            bright.draw(shader, base, tmp, 0, 0, 0);
            shader.setUniformf("u_day", day[6], day[7], day[8]);
        }
    }

    private static Texture palette() {
        Pixmap p = new Pixmap(CELLS * 8, 8, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        Random r = new Random(9);
        for (int c = 0; c < CELLS; c++) {
            boolean smooth = c == SCREEN || c == GLOW_A || c == GLOW_B || c == FLAME || c == FLAME_HOT;
            for (int x = 0; x < 8; x++) {
                for (int y = 0; y < 8; y++) {
                    float k = smooth ? 1 : 0.92f + r.nextFloat() * 0.16f;
                    if (c == RINGS && (Math.max(Math.abs(x - 3.5f), Math.abs(y - 3.5f)) > 3 || Math.max(Math.abs(x - 3.5f), Math.abs(y - 3.5f)) == 1.5f)) {
                        k = 0.7f;
                    } else if (c == BARK && y % 3 == 0 && x % 5 > 0) {
                        k = 0.78f;
                    } else if (c == SCREEN) {
                        k = 0.55f + 0.06f * (7 - y);
                    }
                    p.drawPixel(c * 8 + x, y, Blocks.shade(COLORS[c], k));
                }
            }
        }
        Texture t = new Texture(p);
        t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        p.dispose();
        return t;
    }

    @Override
    public void dispose() {
        still.dispose();
        if (bright != null) {
            bright.dispose();
        }
        if (boards != null) {
            boards.dispose();
        }
        if (palette != null) {
            palette.dispose();
        }
    }
}
