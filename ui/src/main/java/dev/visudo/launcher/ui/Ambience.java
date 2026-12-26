package dev.visudo.launcher.ui;

import java.util.Arrays;
import java.util.Random;

/**
 * The sound of the picture, made while it plays: slow dark chords, a few bells, the wind over the field, and the deep
 * hum on the other side of the black hole. Nothing is recorded, so nothing here belongs to anybody else.
 */
final class Ambience {
    static final int RATE = 32000;

    private static final int TABLE = 4096;
    private static final float[] SINE = wave(1);
    /** Soft, like a choir far away. */
    private static final float[] PAD = wave(1, 0.42f, 0.20f, 0.07f, 0.05f);
    /** A phone's speaker cannot play the root itself; its overtones let the ear add it. */
    private static final float[] LOW = wave(1, 0.7f, 0.45f, 0.22f, 0.10f);

    /** The root, then four notes above it, as numbers of piano keys (69 = 440 Hz). */
    private static final int[][] CHORDS = {
            {38, 57, 60, 64, 65}, {34, 58, 62, 65, 69}, {41, 57, 60, 64, 67}, {33, 57, 62, 64, 67},
            {38, 57, 62, 65, 69}, {43, 58, 62, 65, 69}, {40, 58, 62, 64, 67}, {33, 57, 61, 64, 67}};
    private static final float CHORD_SECONDS = 11;
    private static final float BLEND_SECONDS = 4.5f;
    private static final float BEAT_SECONDS = 0.62f;
    private static final int BELLS = 6;

    private final Random random;
    private final float[][] phases = new float[2][10];
    private float chordTime;
    private int chord;

    /** Three tones make one bell. */
    private final float[][] bellPhase = new float[BELLS][3];
    private final float[] bellStep = new float[BELLS];
    private final float[] bellLoud = new float[BELLS];
    private final float[] bellSide = new float[BELLS];
    private int nextBell;
    private float beat;
    /** Bells left in this small tune, or, below zero, beats of rest. */
    private int tune = -6;
    private int step = 2;

    private double wind;
    private final Filter[] low = {new Filter(), new Filter()};
    private final Filter[] whistle = {new Filter(), new Filter()};
    private final Filter[] rush = {new Filter(), new Filter()};
    private final Filter rumble = new Filter();
    private float groan = 25;
    private float groanPhase;

    private final float[][] echo = {new float[2203], new float[2819], new float[3253], new float[3691]};
    private final int[] echoAt = new int[4];
    private final float[] echoDull = new float[4];
    private final float[] padDull = new float[2];

    private volatile float wantSpace;
    private volatile float wantDive;
    private float space;
    private float dive;

    Ambience(long seed) {
        random = new Random(seed);
    }

    /**
     * @param space true among the planets
     * @param dive how far the fall into the hole is, 0..1
     */
    void mood(boolean space, float dive) {
        wantSpace = space ? 1 : 0;
        wantDive = dive;
    }

    /** Fills the array with left and right values in turn. */
    void render(float[] out) {
        int frames = out.length / 2;
        // Everything slow is worked out once per piece.
        float dt = frames / (float) RATE;
        space += (wantSpace - space) * Math.min(1, dt * 1.2f);
        dive += (wantDive - dive) * Math.min(1, dt * 8);
        wind += dt;
        double gusts = 0.5 + 0.28 * Math.sin(wind * 0.37) + 0.17 * Math.sin(wind * 0.83 + 1.3) + 0.12 * Math.sin(wind * 0.191 + 4);
        float gust = (float) Math.max(0, Math.min(1, gusts));
        float air = (1 - space) * (0.20f + 0.62f * gust * gust);
        for (int c = 0; c < 2; c++) {
            float side = c == 0 ? 0.94f : 1.06f;
            low[c].tune((210 + 420 * gust) * side, 0.9f);
            whistle[c].tune((820 + 760 * gust) * side, 0.16f);
            rush[c].tune((160 + 2600 * dive * dive) * side, 0.7f);
        }
        rumble.tune(74, 0.6f);
        chordTime += dt;
        if (chordTime >= CHORD_SECONDS) {
            chordTime -= CHORD_SECONDS;
            chord = (chord + 1) % CHORDS.length;
            // The notes that were coming in go on as the ones that are there.
            float[] old = phases[0];
            phases[0] = phases[1];
            phases[1] = old;
        }
        float in = smooth((chordTime - (CHORD_SECONDS - BLEND_SECONDS)) / BLEND_SECONDS);
        bells(dt);
        groan -= dt;
        if (groan < -5) {
            groan = 45 + random.nextInt(40);
        }
        float groaning = groan < 0 ? (float) Math.sin(-groan / 5 * Math.PI) : 0;
        float groanStep = step(37 - (groan < 0 ? -groan * 0.45f : 0));
        float dull = 0.10f + 0.20f * (1 - space);

        for (int i = 0; i < frames; i++) {
            float now = i / (float) frames * dt;
            float l = 0;
            float r = 0;
            for (int which = 0; which < 2; which++) {
                float loud = which == 0 ? 1 - in : in;
                if (loud <= 0.0005f) {
                    continue;
                }
                int[] notes = CHORDS[(chord + which) % CHORDS.length];
                float[] phase = phases[which];
                float root = turn(phase, 0, STEPS[notes[0]], LOW) * 0.20f * loud;
                float deep = turn(phase, 1, STEPS[notes[0]] * 1.0031f, LOW) * 0.20f * loud;
                l += root;
                r += deep;
                for (int n = 1; n < 5; n++) {
                    float s = STEPS[notes[n]];
                    l += turn(phase, n * 2, s * 0.9983f, PAD) * 0.075f * loud;
                    r += turn(phase, n * 2 + 1, s * 1.0019f, PAD) * 0.075f * loud;
                }
            }
            padDull[0] += (l - padDull[0]) * dull;
            padDull[1] += (r - padDull[1]) * dull;
            l = padDull[0];
            r = padDull[1];
            float wetL = l * 0.5f;
            float wetR = r * 0.5f;

            for (int b = 0; b < BELLS; b++) {
                if (bellLoud[b] < 0.0004f) {
                    continue;
                }
                float[] p = bellPhase[b];
                float tone = (turn(p, 0, bellStep[b], SINE) + 0.24f * turn(p, 1, bellStep[b] * 2.003f, SINE)
                        + bellLoud[b] * 1.4f * turn(p, 2, bellStep[b] * 4.07f, SINE)) * bellLoud[b];
                bellLoud[b] *= 0.99996f;
                l += tone * (1 - bellSide[b]) * 0.5f;
                r += tone * bellSide[b] * 0.5f;
                wetL += tone * bellSide[b];
                wetR += tone * (1 - bellSide[b]);
            }
            if (groaning > 0) {
                groanPhase += groanStep * (1 + 0.012f * SINE[(int) ((wind + now) * TABLE * 4.3) & TABLE - 1]);
                float g = LOW[(int) groanPhase & TABLE - 1] * groaning * (0.10f + 0.10f * space);
                wetL += g;
                wetR += g * 0.8f;
            }

            float noise = random.nextFloat() * 2 - 1;
            float other = random.nextFloat() * 2 - 1;
            float left = noise * 0.75f + other * 0.35f;
            float right = other * 0.75f + noise * 0.35f;
            float windL = (low[0].band(left) + 0.30f * gust * whistle[0].band(left)) * air;
            float windR = (low[1].band(right) + 0.30f * gust * whistle[1].band(right)) * air;
            float hum = rumble.low(noise) * space * 0.8f;
            l += windL + hum + rush[0].band(left) * dive * 0.9f;
            r += windR + hum + rush[1].band(right) * dive * 0.9f;

            // Four echoes that feed each other: a very large room.
            float a = echo[0][echoAt[0]];
            float b = echo[1][echoAt[1]];
            float c = echo[2][echoAt[2]];
            float d = echo[3][echoAt[3]];
            float half = (a + b + c + d) * 0.5f;
            echo(0, wetL + (a - half) * 0.86f);
            echo(1, wetR + (b - half) * 0.86f);
            echo(2, wetL * 0.6f + (c - half) * 0.86f);
            echo(3, wetR * 0.6f + (d - half) * 0.86f);
            out[2 * i] = soft(l + (a + c) * 0.42f);
            out[2 * i + 1] = soft(r + (b + d) * 0.42f);
        }
        // Small numbers stay exact.
        for (float[] phase : phases) {
            fold(phase);
        }
        for (float[] phase : bellPhase) {
            fold(phase);
        }
        groanPhase %= TABLE;
    }

    private static void fold(float[] phase) {
        for (int i = 0; i < phase.length; i++) {
            phase[i] %= TABLE;
        }
    }

    /** Small tunes with long rests, always from the notes of the chord. */
    private void bells(float dt) {
        beat += dt;
        if (beat < BEAT_SECONDS) {
            return;
        }
        beat -= BEAT_SECONDS;
        if (tune < 0) {
            if (++tune == 0) {
                tune = 3 + random.nextInt(5);
            }
            return;
        }
        if (random.nextFloat() < 0.35f) {
            return;
        }
        step = Math.max(1, Math.min(8, step + random.nextInt(5) - 2));
        int[] notes = CHORDS[chordTime > CHORD_SECONDS - BLEND_SECONDS / 2 ? (chord + 1) % CHORDS.length : chord];
        int note = notes[1 + (step - 1) % 4] + (step > 4 ? 24 : 12);
        nextBell = (nextBell + 1) % BELLS;
        Arrays.fill(bellPhase[nextBell], 0);
        bellStep[nextBell] = step(note);
        bellLoud[nextBell] = (0.08f + random.nextFloat() * 0.06f) * (1 - 0.5f * space);
        bellSide[nextBell] = 0.2f + random.nextFloat() * 0.6f;
        if (--tune == 0) {
            tune = -(6 + random.nextInt(9));
        }
    }

    private void echo(int line, float value) {
        echoDull[line] += (value - echoDull[line]) * 0.38f;
        echo[line][echoAt[line]] = echoDull[line];
        echoAt[line] = (echoAt[line] + 1) % echo[line].length;
    }

    private static float turn(float[] phase, int i, float step, float[] wave) {
        float p = phase[i] += step;
        return wave[(int) p & TABLE - 1];
    }

    private static final float[] STEPS = steps();

    private static float[] steps() {
        float[] all = new float[128];
        for (int i = 0; i < all.length; i++) {
            all[i] = step(i);
        }
        return all;
    }

    /** How far to go in the table for one value. */
    private static float step(float note) {
        return (float) (440 * Math.pow(2, (note - 69) / 12) * TABLE / RATE);
    }

    private static float[] wave(float... overtones) {
        float[] table = new float[TABLE];
        float sum = 0;
        for (float o : overtones) {
            sum += o;
        }
        for (int i = 0; i < TABLE; i++) {
            double v = 0;
            for (int n = 0; n < overtones.length; n++) {
                v += overtones[n] * Math.sin(2 * Math.PI * i * (n + 1) / TABLE);
            }
            table[i] = (float) (v / sum);
        }
        return table;
    }

    private static float smooth(float x) {
        float k = Math.max(0, Math.min(1, x));
        return k * k * (3 - 2 * k);
    }

    /** Loud moments are rounded off, never cut. */
    private static float soft(float x) {
        return x / (1 + Math.abs(x) * 0.6f);
    }

    /** Lets one part of a noise through. */
    private static final class Filter {
        private float f;
        private float narrow;
        private float lowPart;
        private float bandPart;

        /** @param narrow the smaller, the more it sings */
        void tune(float hertz, float narrow) {
            this.f = (float) (2 * Math.sin(Math.PI * hertz / RATE));
            this.narrow = narrow;
        }

        float band(float in) {
            low(in);
            return bandPart * narrow;
        }

        float low(float in) {
            lowPart += f * bandPart;
            bandPart += f * (in - lowPart - narrow * bandPart);
            return lowPart;
        }
    }
}
