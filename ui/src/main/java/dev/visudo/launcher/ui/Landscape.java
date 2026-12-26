package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Mesh;
import java.util.List;
import java.util.Random;

/** Where the player rests: a hill with cherry trees above a lake, and a snow-capped mountain on the far side. */
final class Landscape {
    /** Height of the lake; the hill the player sits on is at 0. */
    static final float WATER = -4.2f;
    private static final int LOW = -4;
    /** Middle of the mountain. */
    private static final float PEAK_X = -4;
    private static final float PEAK_Z = -186;
    private static final float MOUNTAIN_BLOCK = 1.95f;

    private final Voxels land = new Voxels(124, 36, 102, 62, 9, 90);
    private final Random random = new Random(7);

    private Landscape() {
    }

    static List<Mesh> land() {
        Landscape l = new Landscape();
        l.ground();
        l.gate(-1, -37);
        l.pier();
        l.lantern(-7, -8);
        l.lantern(5, -9);
        l.lantern(-13, -11);
        l.lantern(13, -10);
        l.post(4, -7);
        l.post(-6, -5);
        l.cherry(7, -7, 7, 1.15);
        l.cherry(-11, -6, 6, 1.0);
        l.cherry(17, -13, 7, 1.1);
        l.cherry(-20, -14, 7, 1.15);
        l.cherry(25, -24, 6, 1.0);
        l.cherry(-29, -26, 7, 1.1);
        l.cherry(33, -38, 7, 1.1);
        l.cherry(-37, -40, 6, 1.0);
        l.cherry(12, 4, 7, 1.0);
        l.cherry(-14, 5, 7, 1.0);
        for (int i = 0; i < 46; i++) {
            int x = l.random.nextInt(116) - 58;
            int z = -76 - l.random.nextInt(11);
            l.bush(x, z, l.random.nextInt(3) == 0 ? Blocks.FLOWER : Blocks.PINE);
        }
        l.land.light();
        return l.land.mesh(1, 0, 0, 0);
    }

    /** Height of the ground, or {@link #LOW} - 1 where the lake is. */
    static int height(int x, int z) {
        double side = Math.max(0, Math.abs(x + 1) - 15);
        double shore = -12.5 - side * 1.15 + 1.6 * Math.sin(x * 0.31) + 1.1 * Math.sin(x * 0.13 + 2);
        if (z < -70 - 3 * Math.sin(x * 0.11)) {
            double in = -70 - 3 * Math.sin(x * 0.11) - z;
            return LOW + (int) Math.min(5, in * 0.45 + 1.2 + Math.sin(x * 0.2) + Math.sin(x * 0.07 + 1) * 1.4);
        }
        double in = z - shore;
        if (in < 0) {
            return LOW - 1;
        }
        double top = Math.max(0, (Math.abs(x) - 14) * 0.10) + 0.7 * Math.sin(x * 0.27 + z * 0.12) * Math.min(1, Math.max(0, Math.abs(x) - 8) / 8.0);
        return (int) Math.round(Math.min(top, LOW + 0.4 + in * 0.56));
    }

    private void ground() {
        for (int x = -62; x < 62; x++) {
            for (int z = -90; z < 12; z++) {
                int top = height(x, z);
                if (top < LOW) {
                    continue;
                }
                land.box(x, -9, z, x, top - 2, z, Blocks.EARTH);
                boolean beach = top == LOW && z > -70;
                land.set(x, top - 1, z, beach ? Blocks.SAND : z < -70 ? Blocks.FAR_GRASS : Blocks.GRASS);
            }
        }
        // Stepping stones from the bench down to the pier.
        for (int z = -2; z > -14; z--) {
            int x = -2 + (int) Math.round(Math.sin(z * 0.6) * 0.8);
            int top = height(x, z);
            if (top >= LOW && z % 2 == 0) {
                land.set(x, top - 1, z, Blocks.ROCK);
                land.set(x + 1, top - 1, z, Blocks.ROCK);
            }
        }
    }

    /** A red gate standing in the lake. */
    private void gate(int x, int z) {
        for (int side : new int[] {x - 4, x + 4}) {
            land.box(side, LOW - 1, z, side, LOW + 8, z, Blocks.RED);
            land.box(side, LOW - 1, z, side, LOW - 1, z, Blocks.ROCK);
        }
        land.box(x - 5, LOW + 6, z, x + 5, LOW + 6, z, Blocks.RED);
        land.set(x, LOW + 7, z, Blocks.RED);
        // Two lanterns hang from the lower beam.
        land.set(x - 2, LOW + 5, z, Blocks.LAMP);
        land.set(x + 2, LOW + 5, z, Blocks.LAMP);
        land.box(x - 5, LOW + 8, z, x + 5, LOW + 8, z, Blocks.RED);
        land.box(x - 6, LOW + 9, z, x + 6, LOW + 9, z, Blocks.DARK_WOOD);
        land.set(x - 7, LOW + 10, z, Blocks.DARK_WOOD);
        land.set(x + 7, LOW + 10, z, Blocks.DARK_WOOD);
        land.set(x - 6, LOW + 10, z, Blocks.DARK_WOOD);
        land.set(x + 6, LOW + 10, z, Blocks.DARK_WOOD);
    }

    private void pier() {
        land.box(-2, LOW, -22, 0, LOW, -12, Blocks.WOOD);
        for (int z : new int[] {-22, -17}) {
            for (int x : new int[] {-3, 1}) {
                land.set(x, LOW, z, Blocks.LOG);
                land.set(x, LOW + 1, z, Blocks.LAMP);
            }
        }
    }

    private void lantern(int x, int z) {
        int y = height(x, z);
        land.set(x, y, z, Blocks.ROCK);
        land.set(x, y + 1, z, Blocks.LAMP);
        land.set(x, y + 2, z, Blocks.ROCK);
    }

    private void post(int x, int z) {
        int y = height(x, z);
        land.box(x, y, z, x, y + 1, z, Blocks.DARK_WOOD);
        land.set(x, y + 2, z, Blocks.LAMP);
    }

    /** A cherry tree: a leaning dark trunk and several round clouds of blossom. */
    private void cherry(int x, int z, int height, double size) {
        int base = height(x, z);
        if (base < LOW) {
            return;
        }
        int lean = random.nextBoolean() ? 1 : -1;
        for (int y = 0; y <= height; y++) {
            int at = x + (y > height * 0.55 ? lean : 0);
            land.set(at, base + y, z, Blocks.DARK_WOOD);
        }
        blossom(x + lean, base + height, z, 3.5 * size);
        blossom(x + lean * 4, base + height - 1, z + 1, 2.7 * size);
        blossom(x - lean * 3, base + height - 1, z - 1, 2.8 * size);
        blossom(x, base + height - 1, z + 3, 2.4 * size);
        blossom(x + lean, base + height + 2, z - 1, 2.6 * size);
        // Fallen petals under the tree.
        for (int i = 0; i < 44; i++) {
            int px = x + (int) Math.round(random.nextGaussian() * 3.2);
            int pz = z + (int) Math.round(random.nextGaussian() * 3.2);
            int top = height(px, pz);
            if (top > LOW && land.get(px, top - 1, pz) == Blocks.GRASS) {
                land.set(px, top - 1, pz, Blocks.PETALS);
            }
        }
    }

    private void blossom(int x, int y, int z, double r) {
        int n = (int) Math.ceil(r);
        for (int dy = -n; dy <= n; dy++) {
            for (int dx = -n; dx <= n; dx++) {
                for (int dz = -n; dz <= n; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz + dy * dy * 2.1);
                    if (d < r - random.nextDouble() * 0.8 && land.get(x + dx, y + dy, z + dz) == Blocks.AIR) {
                        land.set(x + dx, y + dy, z + dz, dy > 0 || random.nextInt(4) > 0 ? Blocks.FLOWER : Blocks.PINK);
                    }
                }
            }
        }
    }

    private void bush(int x, int z, byte leaves) {
        int base = height(x, z);
        if (base < LOW) {
            return;
        }
        int tall = leaves == Blocks.PINE ? 4 + random.nextInt(3) : 3;
        for (int y = 0; y < tall; y++) {
            double r = leaves == Blocks.PINE ? (tall - y) * 0.42 : 1.9 - Math.abs(y - 1) * 0.6;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (dx * dx + dz * dz <= r * r) {
                        land.set(x + dx, base + y, z + dz, leaves);
                    }
                }
            }
        }
    }

    // --- the mountain ---

    /** The half of the mountain that faces the lake, from smaller steps than the land would allow at that size. */
    static List<Mesh> mountain() {
        int w = 172;
        int d = 82;
        Voxels v = new Voxels(w, 42, d, w / 2, 1, 6);
        for (int x = -w / 2; x < w / 2; x++) {
            for (int z = -6; z < d - 6; z++) {
                double angle = Math.atan2(x, z + 0.01);
                double r = Math.hypot(x, z);
                // Slopes that get gentler towards the foot, with ribs running down, and a worn-off top.
                double rib = 1 + 0.045 * Math.sin(angle * 11 + 1) + 0.03 * Math.sin(angle * 23 + r * 0.05);
                double top = 40 * Math.exp(-r * rib / 25.5) - 1.4;
                double rim = 31 + Math.sin(angle * 5) * 0.8 - Math.max(0, 4 - r) * 0.5;
                int y = (int) Math.round(Math.min(top, rim));
                if (y < 0) {
                    continue;
                }
                double snow = 17.5 + 3.4 * Math.sin(angle * 9 + 0.6) + 2.1 * Math.sin(angle * 19 + 2) + 1.2 * Math.sin(angle * 41);
                for (int k = Math.max(0, y - 6); k <= y; k++) {
                    v.set(x, k, z, k > snow ? Blocks.SNOW : k > 6 + 1.5 * Math.sin(angle * 13) ? Blocks.ASH : Blocks.FAR_WOOD);
                }
            }
        }
        return v.mesh(MOUNTAIN_BLOCK, PEAK_X, WATER, PEAK_Z);
    }
}
