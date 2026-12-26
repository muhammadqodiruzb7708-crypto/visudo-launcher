package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import dev.visudo.launcher.core.Look;
import java.util.Random;

/** Block pictures of the menu scene. Drawn here pixel by pixel: nothing is taken from the game. */
final class Blocks {
    static final int SIZE = 16;
    static final int COLUMNS = 8;

    // Tiles
    static final int GOLD_TOP = 0;
    static final int GOLD_SIDE = 1;
    static final int DIRT = 2;
    static final int STONE = 3;
    static final int MOSS_TILE = 4;
    static final int DRY_TOP = 5;
    static final int LANTERN = 6;
    static final int BARK = 7;
    static final int STEEL_TILE = 8;
    static final int STEEL_DARK_TILE = 9;
    static final int SHINE_TILE = 10;
    static final int IRON_TILE = 11;
    static final int GEM_TILE = 12;
    static final int LEAF_TILE = 13;
    static final int CACTUS_TILE = 14;

    // Block kinds: {top, side, bottom}
    static final byte AIR = 0;
    static final int[][] KINDS = {
        null,
        {GOLD_TOP, GOLD_SIDE, DIRT},
        {DRY_TOP, GOLD_SIDE, DIRT},
        {DIRT, DIRT, DIRT},
        {STONE, STONE, STONE},
        {MOSS_TILE, STONE, STONE},
        {LANTERN, LANTERN, LANTERN},
        {BARK, BARK, BARK},
        {STEEL_TILE, STEEL_TILE, STEEL_TILE},
        {STEEL_DARK_TILE, STEEL_DARK_TILE, STEEL_DARK_TILE},
        {SHINE_TILE, SHINE_TILE, SHINE_TILE},
        {IRON_TILE, IRON_TILE, IRON_TILE},
        {GEM_TILE, GEM_TILE, GEM_TILE},
        {LEAF_TILE, LEAF_TILE, LEAF_TILE},
        {CACTUS_TILE, CACTUS_TILE, CACTUS_TILE},
    };
    static final byte GOLD = 1;
    static final byte DRY = 2;
    static final byte EARTH = 3;
    static final byte ROCK = 4;
    static final byte MOSS = 5;
    static final byte LAMP = 6;
    static final byte DARK_WOOD = 7;
    static final byte STEEL = 8;
    static final byte STEEL_DARK = 9;
    static final byte SHINE = 10;
    static final byte IRON = 11;
    static final byte GEM = 12;
    static final byte LEAF = 13;
    static final byte CACTUS = 14;

    /** Light of its own, 0 for ordinary blocks. */
    static float shine(byte block) {
        return block == LAMP ? 2.2f : block == SHINE ? 1.25f : block == GEM ? 1.7f : 0;
    }

    private Blocks() {
    }

    /** @param ground its color is in the tiles that lie on top */
    static Texture atlas(Look.Ground ground) {
        int top = switch (ground) {
            case HILLS -> 0x5fa83aff;
            case FLAT -> 0x74a84aff;
            case SNOW -> 0xe8eef6ff;
            case SAND -> 0xdcbf86ff;
            default -> 0xc9912fff;
        };
        int other = switch (ground) {
            case HILLS -> 0x4f9434ff;
            case FLAT -> 0x679c42ff;
            case SNOW -> 0xd6e0edff;
            case SAND -> 0xcfae74ff;
            default -> 0xa56a2aff;
        };
        int earth = ground == Look.Ground.SAND ? 0xc6a56cff : 0x5a3626ff;
        float rough = ground == Look.Ground.SNOW ? 0.03f : ground == Look.Ground.FIELD ? 0.16f : 0.10f;
        Pixmap p = new Pixmap(SIZE * COLUMNS, SIZE * COLUMNS, Pixmap.Format.RGBA8888);
        Random r = new Random(7);
        noise(p, r, GOLD_TOP, top, rough);
        noise(p, r, DRY_TOP, other, rough);
        noise(p, r, DIRT, earth, 0.12f);
        noise(p, r, GOLD_SIDE, earth, 0.12f);
        for (int x = 0; x < SIZE; x++) {
            for (int y = 0; y < (ground == Look.Ground.HILLS ? 11 : ground == Look.Ground.SNOW ? 8 : 4) + r.nextInt(4); y++) {
                dot(p, GOLD_SIDE, x, y, shade(ground == Look.Ground.FIELD ? 0xb67c2aff : other, 0.9f + r.nextFloat() * 0.18f));
            }
        }
        noise(p, r, STONE, 0x575862ff, 0.10f);
        noise(p, r, MOSS_TILE, 0x6b6a45ff, 0.16f);
        noise(p, r, STEEL_TILE, 0xd8d2ccff, 0.05f);
        noise(p, r, STEEL_DARK_TILE, 0x9a8f93ff, 0.08f);
        noise(p, r, SHINE_TILE, 0xfff2d2ff, 0.02f);
        noise(p, r, IRON_TILE, 0x3a3440ff, 0.10f);
        noise(p, r, GEM_TILE, 0xffc233ff, 0.05f);
        noise(p, r, LEAF_TILE, ground == Look.Ground.SNOW ? 0x35594aff : 0x3f7f2eff, 0.20f);
        noise(p, r, CACTUS_TILE, 0x4c8a3fff, 0.12f);
        for (int y = 0; y < SIZE; y++) {
            float stripe = 0.86f + r.nextFloat() * 0.2f;
            for (int x = 0; x < SIZE; x++) {
                dot(p, BARK, x, y, shade(0x33272aff, stripe * (y % 5 == 4 && x % 7 < 4 ? 0.78f : 1) + r.nextFloat() * 0.06f));
                int edge = Math.min(Math.min(x, y), Math.min(15 - x, 15 - y));
                dot(p, LANTERN, x, y, edge == 0 || x == 7 && edge < 3 || y == 7 && edge < 3 ? 0x2c2226ff : edge < 3 ? 0xffa53cff : 0xffe2a0ff);
            }
        }
        // Cracks and old scratches.
        for (int i = 0; i < 26; i++) {
            dot(p, STONE, r.nextInt(16), r.nextInt(16), 0x35353eff);
            dot(p, STEEL_TILE, r.nextInt(16), r.nextInt(16), 0xb7a9a6ff);
        }
        Texture t = new Texture(p);
        t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        p.dispose();
        return t;
    }

    private static void noise(Pixmap p, Random r, int tile, int color, float amount) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                dot(p, tile, x, y, shade(color, 1 - amount + r.nextFloat() * amount * 2));
            }
        }
    }

    private static void dot(Pixmap p, int tile, int x, int y, int color) {
        p.drawPixel(tile % COLUMNS * SIZE + x, tile / COLUMNS * SIZE + y, color);
    }

    static int shade(int rgba, float k) {
        Color c = new Color(rgba);
        return Color.rgba8888(Math.min(1, c.r * k), Math.min(1, c.g * k), Math.min(1, c.b * k), 1);
    }
}
