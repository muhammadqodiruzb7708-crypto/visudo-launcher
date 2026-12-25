package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import java.util.Random;

/** Block pictures of the menu scene. Drawn here pixel by pixel: nothing is taken from the game. */
final class Blocks {
    static final int SIZE = 16;
    static final int COLUMNS = 8;

    // Tiles
    static final int GRASS_TOP = 0;
    static final int GRASS_SIDE = 1;
    static final int DIRT = 2;
    static final int STONE = 3;
    static final int PLANKS = 4;
    static final int LOG_SIDE = 5;
    static final int LOG_TOP = 6;
    static final int LEAVES = 7;
    static final int BRICK = 8;
    static final int TILE_BLUE = 9;
    static final int TILE_STAR = 10;
    static final int DOME = 11;
    static final int LANTERN = 12;
    static final int CARPET = 13;
    static final int PATH = 14;
    static final int BLOSSOM = 15;
    static final int DARK = 16;

    // Block kinds: {top, side, bottom}
    static final byte AIR = 0;
    static final int[][] KINDS = {
        null,
        {GRASS_TOP, GRASS_SIDE, DIRT},
        {DIRT, DIRT, DIRT},
        {STONE, STONE, STONE},
        {PLANKS, PLANKS, PLANKS},
        {LOG_TOP, LOG_SIDE, LOG_TOP},
        {LEAVES, LEAVES, LEAVES},
        {BRICK, BRICK, BRICK},
        {TILE_BLUE, TILE_BLUE, TILE_BLUE},
        {TILE_STAR, TILE_STAR, TILE_STAR},
        {DOME, DOME, DOME},
        {LANTERN, LANTERN, LANTERN},
        {CARPET, CARPET, CARPET},
        {PATH, DIRT, DIRT},
        {BLOSSOM, BLOSSOM, BLOSSOM},
        {DARK, DARK, DARK},
    };
    static final byte GRASS = 1;
    static final byte EARTH = 2;
    static final byte ROCK = 3;
    static final byte WOOD = 4;
    static final byte LOG = 5;
    static final byte LEAF = 6;
    static final byte BRICKS = 7;
    static final byte BLUE = 8;
    static final byte STAR = 9;
    static final byte DOMES = 10;
    static final byte LAMP = 11;
    static final byte RUG = 12;
    static final byte ROAD = 13;
    static final byte FLOWER = 14;
    static final byte VOID = 15;

    private Blocks() {
    }

    static Texture atlas() {
        Pixmap p = new Pixmap(SIZE * COLUMNS, SIZE * COLUMNS, Pixmap.Format.RGBA8888);
        Random r = new Random(7);
        noise(p, r, GRASS_TOP, 0x5b9a3cff, 0.10f);
        noise(p, r, DIRT, 0x7a5638ff, 0.12f);
        noise(p, r, GRASS_SIDE, 0x7a5638ff, 0.12f);
        for (int x = 0; x < SIZE; x++) {
            for (int y = 0; y < 3 + r.nextInt(3); y++) {
                dot(p, GRASS_SIDE, x, y, shade(0x5b9a3cff, 0.92f + r.nextFloat() * 0.14f));
            }
        }
        noise(p, r, STONE, 0x81858cff, 0.08f);
        planks(p, r);
        for (int x = 0; x < SIZE; x++) {
            float stripe = 0.82f + r.nextFloat() * 0.28f;
            for (int y = 0; y < SIZE; y++) {
                dot(p, LOG_SIDE, x, y, shade(0x5e4630ff, stripe + r.nextFloat() * 0.06f));
                int ring = Math.max(Math.abs(x * 2 - 15), Math.abs(y * 2 - 15)) / 2;
                dot(p, LOG_TOP, x, y, ring >= 7 ? 0x5e4630ff : shade(0xb08a58ff, ring % 2 == 0 ? 0.88f : 1.04f));
            }
        }
        noise(p, r, LEAVES, 0x3f7f35ff, 0.26f);
        noise(p, r, BLOSSOM, 0xe9a6bcff, 0.16f);
        noise(p, r, PATH, 0xa68a5cff, 0.09f);
        noise(p, r, DARK, 0x1a1d2cff, 0.10f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int row = y / 4;
                boolean joint = y % 4 == 3 || (x + row % 2 * 4) % 8 == 7;
                dot(p, BRICK, x, y, shade(joint ? 0xb79a6cff : 0xd6b47cff, 0.94f + r.nextFloat() * 0.10f));
                dot(p, TILE_BLUE, x, y, tileBlue(x, y, r));
                dot(p, TILE_STAR, x, y, tileStar(x, y));
                dot(p, DOME, x, y, shade(x % 4 == 3 ? 0x1d8f97ff : y % 8 == 7 ? 0x9fe3dcff : 0x2bb3b5ff, 0.94f + r.nextFloat() * 0.10f));
                int edge = Math.min(Math.min(x, y), Math.min(15 - x, 15 - y));
                dot(p, LANTERN, x, y, edge == 0 || x == 7 && edge < 3 || y == 7 && edge < 3 ? 0x5b4630ff : edge < 3 ? 0xffc65cff : 0xfff0b8ff);
                dot(p, CARPET, x, y, carpet(x, y));
            }
        }
        Texture t = new Texture(p);
        t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        p.dispose();
        return t;
    }

    private static int tileBlue(int x, int y, Random r) {
        if (x % 8 == 7 || y % 8 == 7) {
            return 0x143d7aff;
        }
        return shade((x / 8 + y / 8) % 2 == 0 ? 0x1f63b8ff : 0x2a8fc4ff, 0.95f + r.nextFloat() * 0.08f);
    }

    /** An eight-pointed star, the pattern seen on old buildings all over Uzbekistan. */
    private static int tileStar(int x, int y) {
        int dx = Math.abs(x * 2 - 15);
        int dy = Math.abs(y * 2 - 15);
        boolean square = Math.max(dx, dy) <= 9;
        boolean diamond = dx + dy <= 13;
        if (dx + dy <= 4) {
            return 0xf4c95dff;
        }
        if (square && diamond) {
            return 0xf2efe2ff;
        }
        return square || diamond ? 0x35c4bfff : 0x17498fff;
    }

    private static int carpet(int x, int y) {
        int edge = Math.min(Math.min(x, y), Math.min(15 - x, 15 - y));
        if (edge == 0) {
            return 0x5a1420ff;
        }
        if (edge == 1) {
            return 0xe6c98aff;
        }
        int d = Math.abs(x * 2 - 15) + Math.abs(y * 2 - 15);
        return d < 6 ? 0xe6c98aff : d < 12 ? 0x24407cff : 0xa3263aff;
    }

    private static void planks(Pixmap p, Random r) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                boolean joint = y % 4 == 3 || x == (y / 4 * 5 + 3) % 16;
                dot(p, PLANKS, x, y, shade(joint ? 0x7c5a35ff : 0xab8250ff, 0.93f + r.nextFloat() * 0.12f));
            }
        }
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
