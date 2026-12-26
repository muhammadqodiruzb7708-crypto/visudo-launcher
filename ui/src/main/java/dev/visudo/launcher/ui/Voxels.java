package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.utils.FloatArray;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** A box full of blocks that turns itself into meshes: only faces in sight, with soft corners and lamp light baked in. */
final class Voxels {
    private final int w;
    private final int h;
    private final int d;
    private final int ox;
    private final int oy;
    private final int oz;
    private final byte[] blocks;
    private final byte[] glow;

    /** Size of the box, and which of its cells has the coordinates 0, 0, 0. */
    Voxels(int w, int h, int d, int ox, int oy, int oz) {
        this.w = w;
        this.h = h;
        this.d = d;
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        this.blocks = new byte[w * h * d];
        this.glow = new byte[w * h * d];
    }

    /** Anything outside the box is ignored. */
    void set(int x, int y, int z, byte b) {
        int i = index(x + ox, y + oy, z + oz);
        if (i >= 0) {
            blocks[i] = b;
        }
    }

    byte get(int x, int y, int z) {
        int i = index(x + ox, y + oy, z + oz);
        return i < 0 ? Blocks.AIR : blocks[i];
    }

    void box(int x1, int y1, int z1, int x2, int y2, int z2, byte b) {
        for (int y = y1; y <= y2; y++) {
            for (int z = z1; z <= z2; z++) {
                for (int x = x1; x <= x2; x++) {
                    set(x, y, z, b);
                }
            }
        }
    }

    private int index(int x, int y, int z) {
        return x < 0 || y < 0 || z < 0 || x >= w || y >= h || z >= d ? -1 : (y * d + z) * w + x;
    }

    /** Lamp light spreads from block to block and loses one step each time. */
    void light() {
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        for (int y = 0; y < h; y++) {
            for (int z = 0; z < d; z++) {
                for (int x = 0; x < w; x++) {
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
    /** Light on the top, bottom, front, back, right and left of a block: the sun stands to the left. */
    private static final float[] FACE_LIGHT = {1f, 0.5f, 0.82f, 0.62f, 0.66f, 0.80f};

    List<Mesh> mesh(float scale, float atX, float atY, float atZ) {
        List<Mesh> out = new ArrayList<>();
        FloatArray v = new FloatArray();
        for (int y = 0; y < h; y++) {
            for (int z = 0; z < d; z++) {
                for (int x = 0; x < w; x++) {
                    byte b = blocks[index(x, y, z)];
                    if (b == Blocks.AIR) {
                        continue;
                    }
                    for (int f = 0; f < 6; f++) {
                        int[] s = FACES[f];
                        int next = index(x + s[0], y + s[1], z + s[2]);
                        // Undersides and backs at the border of the box are never in sight.
                        if (next < 0 ? f != 0 : blocks[next] != Blocks.AIR) {
                            continue;
                        }
                        face(v, x, y, z, f, Blocks.KINDS[b][f == 0 ? 0 : f == 1 ? 2 : 1], b == Blocks.LAMP, scale, atX, atY, atZ);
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

    private void face(FloatArray v, int x, int y, int z, int f, int tile, boolean lamp,
                      float scale, float atX, float atY, float atZ) {
        int[] s = FACES[f];
        float cell = 1f / Blocks.COLUMNS;
        float inset = cell / Blocks.SIZE * 0.05f;
        for (int corner = 0; corner < 4; corner++) {
            int a = corner == 1 || corner == 2 ? 1 : -1;
            int b = corner >= 2 ? 1 : -1;
            v.add((x - ox + 0.5f * (s[0] + a * s[3] + b * s[6])) * scale + atX);
            v.add((y - oy + 0.5f + 0.5f * (s[1] + a * s[4] + b * s[7])) * scale + atY);
            v.add((z - oz + 0.5f * (s[2] + a * s[5] + b * s[8])) * scale + atZ);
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
            // Blossom lets the light through: its undersides glow instead of going dark.
            float bright = tile == Blocks.BLOSSOM || tile == Blocks.BLOSSOM_DEEP ? 0.42f + 0.62f * FACE_LIGHT[f] * (0.55f + 0.45f * ao) : FACE_LIGHT[f] * ao;
            v.add(tile == Blocks.SNOW_TILE ? bright * 1.38f : bright);
            v.add(lamp ? 2.2f : w * w * 1.15f * ao * (0.6f + 0.4f * FACE_LIGHT[f]));
        }
    }
}
