package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.utils.FloatArray;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The place the player stands in: a small courtyard in front of a tiled gate. Built from blocks once at start. */
final class Courtyard {
    private static final int W = 72;
    private static final int H = 34;
    private static final int D = 60;
    /** The player stands on the block at this place. */
    private static final int OX = 36;
    private static final int OY = 8;
    private static final int OZ = 44;

    private final byte[] blocks = new byte[W * H * D];
    private final byte[] glow = new byte[W * H * D];
    private final Random random = new Random(26);

    private Courtyard() {
    }

    static List<Mesh> build() {
        Courtyard c = new Courtyard();
        c.ground();
        c.gate();
        c.terrace();
        c.tree(-10, 6, -10, Blocks.FLOWER);
        c.tree(14, 7, -13, Blocks.LEAF);
        c.tree(-17, 7, -17, Blocks.LEAF);
        c.tree(17, 6, -23, Blocks.FLOWER);
        c.tree(-20, 7, -28, Blocks.LEAF);
        c.light();
        return c.mesh();
    }

    /** Coordinates relative to the player's feet; anything outside is ignored. */
    private void set(int x, int y, int z, byte b) {
        int i = index(x + OX, y + OY, z + OZ);
        if (i >= 0) {
            blocks[i] = b;
        }
    }

    private static int index(int x, int y, int z) {
        return x < 0 || y < 0 || z < 0 || x >= W || y >= H || z >= D ? -1 : (y * D + z) * W + x;
    }

    private void box(int x1, int y1, int z1, int x2, int y2, int z2, byte b) {
        for (int y = y1; y <= y2; y++) {
            for (int z = z1; z <= z2; z++) {
                for (int x = x1; x <= x2; x++) {
                    set(x, y, z, b);
                }
            }
        }
    }

    private static int hill(int x, int z) {
        double far = Math.max(0, Math.max(Math.abs(x) - 12, -z - 32));
        return (int) Math.round(far * 0.28 + Math.sin(x * 0.35) * Math.min(1, far / 6) + Math.cos(z * 0.3 + x * 0.1) * Math.min(1, far / 5));
    }

    private void ground() {
        for (int x = -OX; x < W - OX; x++) {
            for (int z = -OZ; z < D - OZ; z++) {
                int top = Math.min(9, hill(x, z)) - 1;
                box(x, -OY, z, x, top - 1, z, Blocks.EARTH);
                boolean road = Math.abs(x) <= 2 + (random.nextInt(5) == 0 ? 1 : 0) && z > -25;
                set(x, top, z, road ? Blocks.ROAD : Blocks.GRASS);
            }
        }
    }

    /** A tall portal with a pointed arch, a dome behind it and a tower on each side. */
    private void gate() {
        int z = -27;
        box(-9, -1, z - 1, 9, -1, z + 2, Blocks.BRICKS);
        box(-8, 0, z - 1, 8, 13, z, Blocks.BRICKS);
        for (int y = 0; y <= 13; y++) {
            for (int x = -8; x <= 8; x++) {
                int ax = Math.abs(x);
                boolean frame = ax == 8 || y == 13 || ax == 6 || y == 11 && ax < 6;
                if (ax == 7 || y == 12) {
                    set(x, y, z, Blocks.STAR);
                } else if (frame) {
                    set(x, y, z, Blocks.BLUE);
                } else if (y >= 7) {
                    set(x, y, z, (x + y) % 2 == 0 ? Blocks.BLUE : Blocks.STAR);
                }
                // Opening: straight up to 5, then narrowing to a point.
                if (y <= 5 ? ax <= 3 : ax <= 3 - (y - 5)) {
                    set(x, y, z, Blocks.AIR);
                    set(x, y, z - 1, Blocks.VOID);
                }
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            int cx = side * 11;
            for (int y = 0; y <= 15; y++) {
                byte b = y % 5 == 4 ? Blocks.BLUE : Blocks.BRICKS;
                box(cx - 1, y, z - 1, cx + 1, y, z + 1, b);
            }
            box(cx - 2, 16, z - 2, cx + 2, 16, z + 2, Blocks.STAR);
            box(cx - 1, 17, z - 1, cx + 1, 18, z + 1, Blocks.DOMES);
            set(cx, 19, z, Blocks.DOMES);
        }
        double r = 6.4;
        for (int y = 0; y <= 8; y++) {
            for (int x = -7; x <= 7; x++) {
                for (int dz = -7; dz <= 7; dz++) {
                    double h = y < 3 ? 0 : (y - 3) * 1.12;
                    if (x * x + dz * dz + h * h <= r * r) {
                        set(x, 14 + y, z - 8 + dz, y == 0 ? Blocks.STAR : Blocks.DOMES);
                    }
                }
            }
        }
        box(-7, 0, z - 15, 7, 13, z - 2, Blocks.BRICKS);
        set(0, 23, z - 8, Blocks.LAMP);
        // Lamps in the opening and in front of the gate.
        set(-3, 0, z + 1, Blocks.LAMP);
        set(3, 0, z + 1, Blocks.LAMP);
        for (int side = -1; side <= 1; side += 2) {
            for (int zz : new int[] {-21, -13}) {
                box(side * 4, 0, zz, side * 4, 1, zz, Blocks.LOG);
                set(side * 4, 2, zz, Blocks.LAMP);
            }
        }
    }

    /** A low wooden platform with a carpet, where tea is served; the player stands in front of it. */
    private void terrace() {
        box(5, 0, -9, 10, 0, -5, Blocks.WOOD);
        for (int x : new int[] {5, 10}) {
            box(x, 1, -9, x, 3, -9, Blocks.LOG);
        }
        box(6, 1, -9, 9, 1, -9, Blocks.WOOD);
        box(5, 4, -9, 10, 4, -7, Blocks.WOOD);
        box(6, 0, -8, 9, 0, -6, Blocks.RUG);
        set(5, 3, -8, Blocks.LAMP);
        set(-5, 0, -5, Blocks.LOG);
        set(-5, 1, -5, Blocks.LAMP);
    }

    private void tree(int x, int height, int z, byte leaves) {
        int base = Math.min(9, hill(x, z));
        for (int y = -3; y <= 2; y++) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz + y * y * 1.7);
                    if (d < 3.1 - random.nextDouble() * 0.9) {
                        set(x + dx, base + height + y, z + dz, leaves);
                    }
                }
            }
        }
        box(x, base, z, x, base + height, z, Blocks.LOG);
    }

    /** Lamp light spreads from block to block and loses one step each time. */
    private void light() {
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        for (int y = 0; y < H; y++) {
            for (int z = 0; z < D; z++) {
                for (int x = 0; x < W; x++) {
                    if (blocks[index(x, y, z)] == Blocks.LAMP) {
                        glow[index(x, y, z)] = 13;
                        queue.add(new int[] {x, y, z});
                    }
                }
            }
        }
        int[][] sides = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        while (!queue.isEmpty()) {
            int[] p = queue.poll();
            int level = glow[index(p[0], p[1], p[2])] - 1;
            for (int[] s : sides) {
                int i = index(p[0] + s[0], p[1] + s[1], p[2] + s[2]);
                if (i >= 0 && blocks[i] == Blocks.AIR && glow[i] < level) {
                    glow[i] = (byte) level;
                    queue.add(new int[] {p[0] + s[0], p[1] + s[1], p[2] + s[2]});
                }
            }
        }
    }

    // Normal, then the two directions that span the face (counter-clockwise seen from outside).
    private static final int[][] FACES = {
        {0, 1, 0, 1, 0, 0, 0, 0, -1}, {0, -1, 0, 1, 0, 0, 0, 0, 1},
        {0, 0, 1, 1, 0, 0, 0, 1, 0}, {0, 0, -1, -1, 0, 0, 0, 1, 0},
        {1, 0, 0, 0, 0, -1, 0, 1, 0}, {-1, 0, 0, 0, 0, 1, 0, 1, 0},
    };
    private static final float[] FACE_LIGHT = {1f, 0.5f, 0.82f, 0.62f, 0.72f, 0.72f};

    private List<Mesh> mesh() {
        List<Mesh> out = new ArrayList<>();
        FloatArray v = new FloatArray();
        for (int y = 0; y < H; y++) {
            for (int z = 0; z < D; z++) {
                for (int x = 0; x < W; x++) {
                    byte b = blocks[index(x, y, z)];
                    if (b == Blocks.AIR) {
                        continue;
                    }
                    for (int f = 0; f < 6; f++) {
                        int[] s = FACES[f];
                        int next = index(x + s[0], y + s[1], z + s[2]);
                        if (next < 0 || blocks[next] != Blocks.AIR) {
                            continue;
                        }
                        face(v, x, y, z, f, Blocks.KINDS[b][f == 0 ? 0 : f == 1 ? 2 : 1], b == Blocks.LAMP);
                        if (v.size >= 60000 * 7) {
                            out.add(finish(v));
                        }
                    }
                }
            }
        }
        if (v.size > 0) {
            out.add(finish(v));
        }
        return out;
    }

    private static Mesh finish(FloatArray v) {
        int vertices = v.size / 7;
        short[] indices = new short[vertices / 4 * 6];
        for (int q = 0, i = 0; q < vertices; q += 4) {
            for (int k : new int[] {0, 1, 2, 2, 3, 0}) {
                indices[i++] = (short) (q + k);
            }
        }
        Mesh m = new Mesh(true, vertices, indices.length, VertexAttribute.Position(), VertexAttribute.TexCoords(0),
                new VertexAttribute(com.badlogic.gdx.graphics.VertexAttributes.Usage.Generic, 2, "a_light"));
        m.setVertices(v.items, 0, v.size);
        m.setIndices(indices);
        v.clear();
        return m;
    }

    private void face(FloatArray v, int x, int y, int z, int f, int tile, boolean lamp) {
        int[] s = FACES[f];
        float cell = 1f / Blocks.COLUMNS;
        float inset = cell / Blocks.SIZE * 0.02f;
        for (int corner = 0; corner < 4; corner++) {
            int a = corner == 1 || corner == 2 ? 1 : -1;
            int b = corner >= 2 ? 1 : -1;
            v.add(x - OX + 0.5f * (s[0] + a * s[3] + b * s[6]));
            v.add(y - OY + 0.5f + 0.5f * (s[1] + a * s[4] + b * s[7]));
            v.add(z - OZ + 0.5f * (s[2] + a * s[5] + b * s[8]));
            v.add((tile % Blocks.COLUMNS) * cell + (a > 0 ? cell - inset : inset));
            v.add((tile / Blocks.COLUMNS) * cell + (b > 0 ? inset : cell - inset));
            // Soft shadows in corners, and the lamp light of the four cells that meet at this corner.
            int open = 0;
            float warm = 0;
            for (int i = 0; i < 4; i++) {
                int da = (i & 1) == 0 ? 0 : a;
                int db = (i & 2) == 0 ? 0 : b;
                int c = index(x + s[0] + da * s[3] + db * s[6], y + s[1] + da * s[4] + db * s[7], z + s[2] + da * s[5] + db * s[8]);
                if (c < 0 || blocks[c] == Blocks.AIR) {
                    open++;
                    warm += c < 0 ? 0 : glow[c];
                } else if (blocks[c] == Blocks.LAMP) {
                    open++;
                    warm += 13;
                }
            }
            float ao = 0.46f + 0.135f * open;
            float w = open == 0 ? 0 : warm / open / 13f;
            v.add(FACE_LIGHT[f] * ao);
            v.add(lamp ? 2.2f : w * w * 1.15f * ao * (0.6f + 0.4f * FACE_LIGHT[f]));
        }
    }
}
