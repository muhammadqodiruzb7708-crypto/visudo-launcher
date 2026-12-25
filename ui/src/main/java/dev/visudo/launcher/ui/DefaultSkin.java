package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Pixmap;
import java.util.Random;

/** Our own figure, shown until the player signs in: a do'ppi (skullcap) and a striped chopon (robe). */
final class DefaultSkin {
    private static final int SKIN = 0xd9a078ff;
    private static final int HAIR = 0x2a1c16ff;
    private static final int SHIRT = 0xf1ece0ff;
    private static final int TROUSERS = 0x2b3350ff;
    private static final int BOOTS = 0x4a2f20ff;
    private static final int SASH = 0xc23a3aff;
    private static final int[] STRIPES = {0x1f5fa8ff, 0x1f5fa8ff, 0x2fb7b0ff, 0xf0d9a0ff, 0x2fb7b0ff, 0x1f5fa8ff, 0x1f5fa8ff, 0x8c2f55ff};

    private final Pixmap p = new Pixmap(64, 64, Pixmap.Format.RGBA8888);
    private final Random random = new Random(3);

    private DefaultSkin() {
        p.setBlending(Pixmap.Blending.None);
        p.setColor(0);
        p.fill();
    }

    static Pixmap draw() {
        DefaultSkin s = new DefaultSkin();
        s.head();
        s.body();
        s.limb(40, 16, SKIN, SKIN);
        s.limb(32, 48, SKIN, SKIN);
        s.limb(0, 16, TROUSERS, BOOTS);
        s.limb(16, 48, TROUSERS, BOOTS);
        s.robeSleeve(40, 32);
        s.robeSleeve(48, 48);
        s.robeSkirt(0, 32, true);
        s.robeSkirt(0, 48, false);
        return s.p;
    }

    private void head() {
        fill(8, 0, 8, 8, HAIR);
        fill(16, 0, 8, 8, SKIN);
        fill(0, 8, 32, 8, SKIN);
        // Hair: back and sides, short.
        fill(24, 8, 8, 6, HAIR);
        fill(0, 8, 8, 3, HAIR);
        fill(16, 8, 8, 3, HAIR);
        fill(0, 11, 3, 2, HAIR);
        fill(21, 11, 3, 2, HAIR);
        fill(8, 8, 8, 2, HAIR);
        // Face
        fill(9, 11, 2, 1, 0x6b4630ff);
        fill(13, 11, 2, 1, 0x6b4630ff);
        dot(9, 12, 0xffffffff);
        dot(10, 12, 0x3b2416ff);
        dot(13, 12, 0x3b2416ff);
        dot(14, 12, 0xffffffff);
        fill(11, 13, 2, 1, 0xc58a64ff);
        fill(11, 14, 2, 1, 0x9c5a48ff);
        // Do'ppi on the second layer: black with a white pattern.
        fill(40, 0, 8, 8, 0x15161cff);
        for (int i = 0; i < 8; i++) {
            dot(40 + i, i, 0xf3f0e6ff);
            dot(47 - i, i, 0xf3f0e6ff);
        }
        fill(43, 3, 2, 2, 0x35c4bfff);
        for (int x = 32; x < 64; x++) {
            dot(x, 8, x % 4 == 1 || x % 4 == 2 ? 0xf3f0e6ff : 0x15161cff);
            dot(x, 9, 0x15161cff);
        }
    }

    private void body() {
        fill(16, 16, 24, 16, SHIRT);
        // Robe over the shirt, open at the chest.
        for (int x = 16; x < 40; x++) {
            for (int y = 36; y < 48; y++) {
                boolean front = x >= 20 && x < 28;
                int fromMiddle = front ? Math.min(Math.abs(x - 23), Math.abs(x - 24)) : 9;
                if (!front || fromMiddle > Math.max(0, 1 - (y - 36) / 4)) {
                    dot(x, y, stripe(x));
                }
            }
        }
        fill(20, 32, 8, 4, 0x1f5fa8ff);
        fill(16, 44, 24, 2, SASH);
        fill(24, 46, 1, 2, SASH);
        for (int x = 16; x < 40; x += 3) {
            dot(x, 44, 0xf0c95dff);
        }
    }

    /** @param cuff color of the lowest pixels: hands or boots */
    private void limb(int u, int v, int color, int cuff) {
        fill(u + 4, v, 8, 4, color);
        fill(u, v + 4, 16, 12, color);
        fill(u, v + 13, 16, 3, cuff);
        fill(u + 8, v, 4, 4, cuff);
    }

    private void robeSleeve(int u, int v) {
        fill(u + 4, v, 4, 4, 0x1f5fa8ff);
        for (int x = 0; x < 16; x++) {
            for (int y = 4; y < 14; y++) {
                dot(u + x, v + y, y == 13 ? 0xf0d9a0ff : stripe(x));
            }
        }
    }

    private void robeSkirt(int u, int v, boolean right) {
        for (int x = 0; x < 16; x++) {
            // Open between the legs, at the front.
            boolean gap = x >= 4 && x < 8 && (right ? x == 7 : x == 4);
            for (int y = 4; y < 11; y++) {
                if (!gap) {
                    dot(u + x, v + y, y == 10 ? 0xf0d9a0ff : stripe(x));
                }
            }
        }
    }

    private static int stripe(int x) {
        return STRIPES[Math.floorMod(x, STRIPES.length)];
    }

    private void fill(int x, int y, int w, int h, int color) {
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < h; j++) {
                dot(x + i, y + j, color);
            }
        }
    }

    private void dot(int x, int y, int color) {
        p.drawPixel(x, y, Blocks.shade(color, 0.96f + random.nextFloat() * 0.07f));
    }
}
