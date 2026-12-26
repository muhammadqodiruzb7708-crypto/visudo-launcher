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
    static final int LANTERN = 7;
    static final int BLOSSOM = 8;
    static final int BLOSSOM_DEEP = 9;
    static final int PETAL_GRASS = 10;
    static final int SAND_TILE = 11;
    static final int RED_WOOD = 12;
    static final int BARK = 13;
    static final int SNOW_TILE = 14;
    static final int ASH_TILE = 15;
    static final int FAR_WOOD_TILE = 16;
    static final int PINE_TILE = 17;
    static final int FAR_GRASS_TILE = 18;

    // Block kinds: {top, side, bottom}
    static final byte AIR = 0;
    static final int[][] KINDS = {
        null,
        {GRASS_TOP, GRASS_SIDE, DIRT},
        {DIRT, DIRT, DIRT},
        {STONE, STONE, STONE},
        {PLANKS, PLANKS, PLANKS},
        {LOG_TOP, LOG_SIDE, LOG_TOP},
        {LANTERN, LANTERN, LANTERN},
        {BLOSSOM, BLOSSOM, BLOSSOM},
        {BLOSSOM_DEEP, BLOSSOM_DEEP, BLOSSOM_DEEP},
        {PETAL_GRASS, GRASS_SIDE, DIRT},
        {SAND_TILE, SAND_TILE, SAND_TILE},
        {RED_WOOD, RED_WOOD, RED_WOOD},
        {BARK, BARK, BARK},
        {SNOW_TILE, SNOW_TILE, SNOW_TILE},
        {ASH_TILE, ASH_TILE, ASH_TILE},
        {FAR_WOOD_TILE, FAR_WOOD_TILE, FAR_WOOD_TILE},
        {PINE_TILE, PINE_TILE, PINE_TILE},
        {FAR_GRASS_TILE, FAR_GRASS_TILE, FAR_GRASS_TILE},
    };
    static final byte GRASS = 1;
    static final byte EARTH = 2;
    static final byte ROCK = 3;
    static final byte WOOD = 4;
    static final byte LOG = 5;
    static final byte LAMP = 6;
    static final byte FLOWER = 7;
    static final byte PINK = 8;
    static final byte PETALS = 9;
    static final byte SAND = 10;
    static final byte RED = 11;
    static final byte DARK_WOOD = 12;
    static final byte SNOW = 13;
    static final byte ASH = 14;
    static final byte FAR_WOOD = 15;
    static final byte PINE = 16;
    static final byte FAR_GRASS = 17;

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
        noise(p, r, SAND_TILE, 0xdccb9aff, 0.06f);
        noise(p, r, RED_WOOD, 0xd0402bff, 0.05f);
        noise(p, r, SNOW_TILE, 0xeef3fbff, 0.03f);
        noise(p, r, ASH_TILE, 0x5f6c94ff, 0.07f);
        noise(p, r, FAR_WOOD_TILE, 0x4c6f78ff, 0.10f);
        noise(p, r, PINE_TILE, 0x3c6b4eff, 0.18f);
        noise(p, r, FAR_GRASS_TILE, 0x6fa45aff, 0.08f);
        noise(p, r, PETAL_GRASS, 0x5b9a3cff, 0.10f);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                // Blossom is many small flowers: light ones, deep ones, and a few gaps between them.
                int kind = r.nextInt(20);
                dot(p, BLOSSOM, x, y, shade(kind < 9 ? 0xf8bfd3ff : kind < 15 ? 0xf3a8c4ff : kind < 18 ? 0xffe3ecff : 0xd97fa4ff, 0.97f + r.nextFloat() * 0.06f));
                dot(p, BLOSSOM_DEEP, x, y, shade(kind < 9 ? 0xeb94b5ff : kind < 15 ? 0xdd7fa4ff : kind < 18 ? 0xf8bfd3ff : 0xb9608aff, 0.97f + r.nextFloat() * 0.06f));
                if (r.nextInt(5) == 0) {
                    dot(p, PETAL_GRASS, x, y, r.nextBoolean() ? 0xf8c6d8ff : 0xf0a4c0ff);
                }
            }
            float stripe = 0.86f + r.nextFloat() * 0.2f;
            for (int x = 0; x < SIZE; x++) {
                dot(p, BARK, x, y, shade(0x4a332cff, stripe * (y % 5 == 4 && x % 7 < 4 ? 0.78f : 1) + r.nextFloat() * 0.06f));
            }
        }
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int edge = Math.min(Math.min(x, y), Math.min(15 - x, 15 - y));
                dot(p, LANTERN, x, y, edge == 0 || x == 7 && edge < 3 || y == 7 && edge < 3 ? 0x5b4630ff : edge < 3 ? 0xffc65cff : 0xfff0b8ff);
            }
        }
        Texture t = new Texture(p);
        t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        p.dispose();
        return t;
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
