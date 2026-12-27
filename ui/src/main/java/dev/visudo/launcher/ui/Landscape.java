package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.math.MathUtils;
import dev.visudo.launcher.core.Look;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The land around the two friends, with stones, trees and lanterns, and an old sword that somebody left in the ground. */
final class Landscape {
    /** Where the sword stands: a step away from the two friends, stuck in the ground. */
    static final float SWORD_X = 2.3f;
    static final float SWORD_Z = -1.9f;
    private static final float SWORD_BLOCK = 0.036f;
    /** This much of the blade is in the ground. */
    private static final float SWORD_DEEP = 0.16f;
    static final float SWORD_TOP = 48 * SWORD_BLOCK - SWORD_DEEP;
    static final int NEAR_TUFTS = 1500;
    private static final int FAR_TUFTS = 1900;

    private final Voxels land = new Voxels(150, 24, 126, 75, 4, 112);
    private final Random random = new Random(12);
    private final Look.Ground ground;

    private Landscape(Look.Ground ground) {
        this.ground = ground;
    }

    static List<Mesh> land(Look.Ground ground) {
        Landscape l = new Landscape(ground);
        for (int x = -75; x < 75; x++) {
            for (int z = -112; z < 14; z++) {
                int top = height(ground, x, z);
                l.land.box(x, -4, z, x, top - 2, z, Blocks.EARTH);
                l.land.set(x, top - 1, z, l.random.nextInt(9) == 0 ? Blocks.DRY : Blocks.GOLD);
            }
        }
        int[][] trees = {{-16, -19, 9}, {-1, -33, 8}, {-31, -38, 10}, {38, -50, 9}, {-13, -58, 8}, {24, -70, 9}};
        for (int[] t : trees) {
            switch (ground) {
                case HILLS, FLAT -> l.greenTree(t[0], t[1], t[2] - 3);
                case SAND -> l.cactus(t[0], t[1], 3 + t[2] % 3);
                case SNOW -> l.fir(t[0], t[1], t[2]);
                default -> l.bareTree(t[0], t[1], t[2]);
            }
        }
        if (ground != Look.Ground.FLAT) {
            l.stones(-8, -9);
            l.stones(13, -17);
            l.stones(-22, -29);
            l.stones(15, -40);
        }
        l.lantern(-7, -8);
        l.lantern(9, -11);
        l.land.light();
        return l.land.mesh(1, 0, 0, 0);
    }

    /** Around the seat it is flat everywhere; further away every ground rolls in its own way. */
    static int height(Look.Ground ground, int x, int z) {
        double away = MathUtils.clamp((Math.hypot(x, z + 1) - 9) / 14, 0, 1);
        double field = 0.9 * Math.sin(x * 0.085 + 1) + 0.6 * Math.sin(z * 0.10 + x * 0.045);
        double rolling = switch (ground) {
            case FLAT -> 0;
            case HILLS -> 3.4 + 3.2 * Math.sin(x * 0.062 + 0.7) * Math.cos(z * 0.055) + 2.2 * Math.sin(z * 0.043 + x * 0.021 + 2);
            case SAND -> 1.4 + 2.2 * Math.abs(Math.sin(x * 0.05 + z * 0.035)) + field * 0.5;
            case SNOW -> 1.2 + field * 1.6;
            default -> field;
        };
        if (ground == Look.Ground.HILLS || ground == Look.Ground.SAND || ground == Look.Ground.SNOW) {
            away = MathUtils.clamp((Math.hypot(x, z + 1) - 11) / 34, 0, 1);
        }
        return (int) Math.round(away * rolling);
    }

    private int height(int x, int z) {
        return height(ground, x, z);
    }

    private void greenTree(int x, int z, int tall) {
        int y = height(x, z);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -2; dy <= 3; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (dx * dx + dy * dy * 1.4 + dz * dz < 9.5 + random.nextInt(3)) {
                        land.set(x + dx, y + tall + dy, z + dz, Blocks.LEAF);
                    }
                }
            }
        }
        land.box(x, y, z, x, y + tall, z, Blocks.DARK_WOOD);
    }

    private void fir(int x, int z, int tall) {
        int y = height(x, z);
        for (int i = 2; i <= tall; i++) {
            int wide = Math.max(0, (tall - i) / 2 + (i % 2 == 0 ? 1 : 0));
            for (int dx = -wide; dx <= wide; dx++) {
                for (int dz = -wide; dz <= wide; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) <= wide) {
                        land.set(x + dx, y + i, z + dz, i % 2 == 1 ? Blocks.GOLD : Blocks.LEAF);
                    }
                }
            }
        }
        land.box(x, y, z, x, y + 2, z, Blocks.DARK_WOOD);
    }

    private void cactus(int x, int z, int tall) {
        int y = height(x, z);
        land.box(x, y, z, x, y + tall, z, Blocks.CACTUS);
        land.box(x + 1, y + tall / 2, z, x + 2, y + tall / 2, z, Blocks.CACTUS);
        land.box(x + 2, y + tall / 2, z, x + 2, y + tall / 2 + 1, z, Blocks.CACTUS);
    }

    private void stones(int x, int z) {
        int base = height(x, z);
        for (int i = 0; i < 5; i++) {
            int px = x + random.nextInt(4) - 2;
            int pz = z + random.nextInt(3) - 1;
            land.box(px, base, pz, px, base + (i == 0 ? 2 : random.nextInt(2)), pz, random.nextInt(3) == 0 ? Blocks.MOSS : Blocks.ROCK);
        }
    }

    private void lantern(int x, int z) {
        int y = height(x, z);
        land.box(x, y, z, x, y + 1, z, Blocks.DARK_WOOD);
        land.set(x, y + 2, z, Blocks.LAMP);
    }

    /** A dead tree: a crooked trunk that splits into thin arms. */
    private void bareTree(int x, int z, int tall) {
        int y = height(x, z);
        int at = x;
        for (int i = 0; i < tall; i++) {
            land.set(at, y + i, z, Blocks.DARK_WOOD);
            if (i > 2 && random.nextInt(4) == 0) {
                at += random.nextBoolean() ? 1 : -1;
                land.set(at, y + i, z, Blocks.DARK_WOOD);
            }
            if (i > tall / 2 - 1 && random.nextInt(3) > 0) {
                int side = random.nextBoolean() ? 1 : -1;
                int long_ = 2 + random.nextInt(3);
                for (int k = 1; k <= long_; k++) {
                    land.set(at + side * k, y + i + k / 2, z + (k == long_ ? side : 0), Blocks.DARK_WOOD);
                }
            }
        }
    }

    /** The sword, out of smaller blocks: a worn pale blade with a shining middle, a dark guard with a golden stone. */
    static List<Mesh> sword() {
        Voxels v = new Voxels(17, 50, 5, 8, 0, 2);
        Random r = new Random(5);
        for (int y = 0; y < 31; y++) {
            for (int x = -2; x <= 2; x++) {
                boolean edge = Math.abs(x) == 2;
                if (edge && (y < 2 || r.nextInt(17) == 0)) {
                    continue;
                }
                byte b = x == 1 ? Blocks.SHINE : edge ? Blocks.STEEL_DARK : Blocks.STEEL;
                v.set(x, y, 0, b);
                if (!edge) {
                    v.set(x, y, 1, b);
                    v.set(x, y, -1, Blocks.STEEL_DARK);
                }
            }
        }
        v.box(-7, 31, -1, 7, 33, 1, Blocks.IRON);
        v.box(-7, 34, 0, -6, 34, 0, Blocks.IRON);
        v.box(6, 34, 0, 7, 34, 0, Blocks.IRON);
        v.box(-1, 31, 2, 1, 33, 2, Blocks.GEM);
        v.box(-1, 34, -1, 1, 44, 1, Blocks.DARK_WOOD);
        for (int y = 35; y < 44; y += 3) {
            v.box(-1, y, 1, 1, y, 1, Blocks.IRON);
        }
        v.box(-2, 45, -1, 2, 47, 1, Blocks.IRON);
        v.set(0, 46, 2, Blocks.GEM);
        return v.mesh(SWORD_BLOCK, SWORD_X, -SWORD_DEEP, SWORD_Z);
    }

    /**
     * The tall grass: crossed pictures, thick near the camera and in larger clumps far away.
     * Per corner: place, picture, and how far the wind can move it.
     */
    static List<Mesh> grass(Look.Ground ground) {
        Random r = new Random(11);
        List<float[]> tufts = new ArrayList<>();
        float tall = switch (ground) {
            case HILLS -> 0.50f;
            case FLAT -> 0.34f;
            case SNOW, SAND -> 0.55f;
            default -> 1;
        };
        // Only a few stalks stand in the snow and in the desert.
        int near = ground == Look.Ground.SNOW ? 160 : ground == Look.Ground.SAND ? 90 : NEAR_TUFTS;
        int all = ground == Look.Ground.SNOW ? 360 : ground == Look.Ground.SAND ? 240 : NEAR_TUFTS + FAR_TUFTS;
        while (tufts.size() < near) {
            float x = -15 + r.nextFloat() * 30;
            float z = -15 + r.nextFloat() * 19;
            boolean bench = Math.abs(x) < 2.35f && z > -1.1f && z < 5;
            boolean sword = Math.hypot(x - SWORD_X, z - SWORD_Z) < 1.3 || Math.abs(x - SWORD_X + 1.0f) < 1.3f && z > SWORD_Z && z < 3;
            // In front of the camera only low blades, so that nothing hides the two on the bench.
            boolean front = z > -1 && Math.abs(x - 0.2f) < 3.4f;
            if (!bench) {
                front |= sword;
                tufts.add(new float[] {x, z, ((front ? 0.22f : 0.42f) + r.nextFloat() * (front ? 0.14f : 0.42f)) * (front ? Math.max(tall, 0.7f) : tall)});
            }
        }
        while (tufts.size() < all) {
            float z = -15 - (float) Math.pow(r.nextFloat(), 1.4) * 62;
            float x = (r.nextFloat() - 0.5f) * (34 - z * 1.25f);
            tufts.add(new float[] {x, z, (0.8f + r.nextFloat() * 0.6f - z * 0.006f) * tall});
        }
        List<Mesh> out = new ArrayList<>();
        int stride = 6;
        int per = 2 * 4;
        int most = 60000 / per;
        for (int from = 0; from < tufts.size(); from += most) {
            List<float[]> part = tufts.subList(from, Math.min(tufts.size(), from + most));
            float[] v = new float[part.size() * per * stride];
            short[] indices = new short[part.size() * 2 * 6];
            int n = 0;
            int k = 0;
            for (float[] t : part) {
                float y = height(ground, Math.round(t[0]), Math.round(t[1])) - 0.04f;
                int picture = r.nextInt(4);
                float turn = r.nextFloat() * MathUtils.PI;
                for (int cross = 0; cross < 2; cross++) {
                    float dx = MathUtils.cos(turn + cross * MathUtils.HALF_PI) * t[2];
                    float dz = MathUtils.sin(turn + cross * MathUtils.HALF_PI) * t[2];
                    int first = n / stride;
                    for (int c = 0; c < 4; c++) {
                        float u = c == 1 || c == 2 ? 1 : 0;
                        float up = c >= 2 ? 1 : 0;
                        v[n++] = t[0] + dx * (u * 2 - 1);
                        v[n++] = y + up * t[2] * 2;
                        v[n++] = t[1] + dz * (u * 2 - 1);
                        v[n++] = (picture + (u > 0 ? 0.998f : 0.002f)) / 4f;
                        v[n++] = 1 - up;
                        v[n++] = up * t[2];
                    }
                    for (int i : new int[] {0, 1, 2, 2, 3, 0}) {
                        indices[k++] = (short) (first + i);
                    }
                }
            }
            Mesh m = new Mesh(true, n / stride, k, VertexAttribute.Position(), VertexAttribute.TexCoords(0),
                    new VertexAttribute(com.badlogic.gdx.graphics.VertexAttributes.Usage.Generic, 1, "a_bend"));
            m.setVertices(v);
            m.setIndices(indices);
            out.add(m);
        }
        return out;
    }
}
