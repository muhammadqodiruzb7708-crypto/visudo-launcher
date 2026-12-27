package dev.visudo.launcher.ui;

import dev.visudo.launcher.core.Look;
import java.util.Random;

/** The cries of the animals, made the way a throat makes them: a buzzing string, and a mouth that changes its shape. */
final class Voices {
    private static final int RATE = Ambience.RATE;

    private Voices() {
    }

    /** Null for the rabbit: his voice is a recording. */
    static float[] of(Look.Pet pet) {
        return switch (pet) {
            case CAT -> meow();
            case DOG -> bark();
            case CAPYBARA -> chuckle();
            case GOOSE -> honk();
            default -> null;
        };
    }

    /** One sound of the throat. Every row is {when 0..1, pitch, first formant, second formant, loudness}. */
    private static void cry(float[] to, float start, float seconds, float rough, float bright, float[][] shape) {
        Random r = new Random(3);
        int from = (int) (start * RATE);
        int length = (int) (seconds * RATE);
        Mouth one = new Mouth();
        Mouth two = new Mouth();
        Mouth three = new Mouth();
        double phase = 0;
        float before = 0;
        float shiver = 0;
        for (int i = 0; i < length && from + i < to.length; i++) {
            float k = i / (float) length;
            int row = 0;
            while (row < shape.length - 2 && k > shape[row + 1][0]) {
                row++;
            }
            float[] a = shape[row];
            float[] b = shape[row + 1];
            float m = Math.max(0, Math.min(1, (k - a[0]) / (b[0] - a[0])));
            m = m * m * (3 - 2 * m);
            shiver += ((r.nextFloat() * 2 - 1) - shiver) * 0.004f;
            float pitch = (a[1] + (b[1] - a[1]) * m) * (1 + 0.012f * (float) Math.sin(i * 2 * Math.PI * 6.2 / RATE) + shiver * rough * 1.6f);
            phase += pitch / RATE;
            phase -= Math.floor(phase);
            // Sharp when the folds close, soft when they open.
            float buzz = (float) (phase < 0.35 ? Math.sin(phase / 0.35 * Math.PI) : -0.35 * Math.sin((phase - 0.35) / 0.65 * Math.PI));
            float source = buzz - before * 0.75f + (r.nextFloat() * 2 - 1) * rough * (0.35f + 0.65f * Math.max(0, buzz));
            before = buzz;
            if (i % 16 == 0) {
                float f1 = a[2] + (b[2] - a[2]) * m;
                float f2 = a[3] + (b[3] - a[3]) * m;
                one.tune(f1, 0.16f);
                two.tune(f2, 0.12f);
                three.tune(Math.min(5200, f2 * 1.75f + 900), 0.16f);
            }
            float loud = a[4] + (b[4] - a[4]) * m;
            to[from + i] += (one.through(source) + two.through(source) * 0.75f * bright + three.through(source) * 0.30f * bright) * loud;
        }
    }

    private static float[] meow() {
        float[] v = new float[(int) (RATE * 0.95f)];
        // Mmm - iii - aaa - ooo?
        cry(v, 0, 0.86f, 0.05f, 1, new float[][] {{0, 430, 300, 1100, 0}, {0.10f, 520, 330, 1500, 0.45f}, {0.28f, 690, 520, 2350, 0.9f},
                {0.55f, 740, 980, 1750, 1}, {0.80f, 560, 620, 1150, 0.7f}, {0.93f, 610, 430, 950, 0.28f}, {1, 640, 380, 900, 0}});
        return Clip.level(v);
    }

    private static float[] bark() {
        float[] v = new float[(int) (RATE * 0.80f)];
        float[][] wuf = {{0, 230, 420, 950, 0}, {0.10f, 430, 760, 1450, 1}, {0.45f, 330, 690, 1250, 0.8f}, {1, 150, 380, 820, 0}};
        cry(v, 0, 0.17f, 0.42f, 0.9f, wuf);
        cry(v, 0.27f, 0.15f, 0.42f, 0.9f, wuf);
        // And a question at the end.
        cry(v, 0.50f, 0.26f, 0.12f, 0.7f, new float[][] {{0, 330, 380, 1000, 0}, {0.2f, 420, 520, 1200, 0.42f}, {0.8f, 690, 560, 1500, 0.34f}, {1, 760, 480, 1500, 0}});
        return Clip.level(v);
    }

    private static float[] chuckle() {
        float[] v = new float[(int) (RATE * 1.25f)];
        for (int i = 0; i < 7; i++) {
            float up = i < 4 ? i * 26 : (7 - i) * 26;
            cry(v, i * 0.095f, 0.075f, 0.10f, 0.6f, new float[][] {{0, 330 + up, 380, 900, 0}, {0.3f, 420 + up, 560, 1250, 0.7f}, {1, 340 + up, 400, 900, 0}});
        }
        // Then it breathes out: all is well.
        cry(v, 0.74f, 0.48f, 0.55f, 0.5f, new float[][] {{0, 190, 420, 1000, 0}, {0.25f, 170, 520, 1100, 0.26f}, {1, 120, 340, 800, 0}});
        return Clip.level(v);
    }

    private static float[] honk() {
        float[] v = new float[(int) (RATE * 0.75f)];
        float[][] honk = {{0, 280, 700, 1500, 0}, {0.08f, 345, 980, 1750, 1}, {0.6f, 330, 1050, 1700, 0.95f}, {1, 240, 700, 1300, 0}};
        cry(v, 0, 0.27f, 0.20f, 1.5f, honk);
        cry(v, 0.36f, 0.22f, 0.20f, 1.5f, honk);
        return Clip.level(v);
    }

    /** Lets one tone of the throat through and makes it ring. */
    private static final class Mouth {
        private float f;
        private float narrow;
        private float low;
        private float band;

        void tune(float hertz, float narrow) {
            this.f = (float) (2 * Math.sin(Math.PI * hertz / RATE));
            this.narrow = narrow;
        }

        float through(float in) {
            low += f * band;
            band += f * (in - low - narrow * band);
            return band * narrow;
        }
    }
}
