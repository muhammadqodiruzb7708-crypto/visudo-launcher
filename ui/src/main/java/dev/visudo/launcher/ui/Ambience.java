package dev.visudo.launcher.ui;

import java.util.Arrays;
import java.util.Queue;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * The sound of the picture, made while it plays: every screen has chords, an instrument and noises of its own, and
 * flows into the next one. Nothing is recorded or taken from a known piece, so nothing here belongs to anybody else.
 */
final class Ambience {
    static final int RATE = 32000;

    private static final int TABLE = 4096;
    private static final float[] SINE = wave(1);
    /** Soft, like a choir far away. */
    private static final float[] PAD = wave(1, 0.42f, 0.20f, 0.07f, 0.05f);
    /** A phone's speaker cannot play the root itself; its overtones let the ear add it. */
    private static final float[] LOW = wave(1, 0.7f, 0.45f, 0.22f, 0.10f);
    /** Pipes of a church organ: the octaves and the fifth above them. */
    private static final float[] PIPES = wave(1, 0.75f, 0.42f, 0.55f, 0, 0.26f, 0, 0.34f);

    /** What a single note is played on. */
    private enum Tool {
        BELL(SINE, 2.003f, 0.24f, 4.07f, 0.12f, 1.1f, 0.003f, 1, 1),
        GLASS(SINE, 2.76f, 0.34f, 5.4f, 0.14f, 0.9f, 0.002f, 1, 1),
        MARIMBA(SINE, 3.93f, 0.34f, 9.2f, 0.10f, 0.15f, 0.002f, 1, 0.35f),
        HARP(PAD, 2.001f, 0.35f, 3.01f, 0.16f, 0.42f, 0.003f, 1, 0.55f),
        SONAR(SINE, 1.006f, 0.6f, 2.01f, 0.10f, 0.55f, 0.012f, 1, 1.3f),
        BLIP(SINE, 2, 0.3f, 3, 0.1f, 0.022f, 0.002f, 1, 0.7f),
        ORGAN(PIPES, 1.003f, 0.8f, 0.5f, 0.5f, 0.55f, 0.05f, 1, 0.9f),
        FLUTE(PAD, 1.004f, 0.5f, 2.002f, 0.12f, 0.75f, 0.16f, 1, 1),
        REED(LOW, 1.007f, 0.9f, 0.5f, 0.6f, 0.65f, 0.05f, 1, 0.8f),
        METAL(SINE, 1.483f, 0.8f, 2.31f, 0.6f, 0.95f, 0.001f, 1, 0.8f),
        BOOM(LOW, 1.01f, 0.7f, 2.02f, 0.3f, 0.45f, 0.004f, 0.35f, 0.9f),
        WOOD(SINE, 2.42f, 0.5f, 5.1f, 0.2f, 0.011f, 0.0008f, 1, 0.12f),
        BIRD(SINE, 2, 0.08f, 3, 0, 0.035f, 0.012f, 4.5f, 0.6f),
        CRICKET(SINE, 1.02f, 0.5f, 2, 0.05f, 0.007f, 0.004f, 1, 0.2f);

        final float[] wave;
        final float second;
        final float secondLoud;
        final float third;
        final float thirdLoud;
        /** Loudness left after one value. */
        final float fade;
        final float rise;
        /** How the pitch moves from one value to the next. */
        final float glide;
        final float wet;

        /**
         * @param half seconds until it is half as loud
         * @param rise seconds until it is fully there
         * @param bend how many times higher the note is after one second
         * @param wet how much of it goes into the echo
         */
        Tool(float[] wave, float second, float secondLoud, float third, float thirdLoud, float half, float rise, float bend, float wet) {
            this.wave = wave;
            this.second = second;
            this.secondLoud = secondLoud;
            this.third = third;
            this.thirdLoud = thirdLoud;
            this.fade = (float) Math.pow(0.5, 1 / (half * RATE));
            this.rise = 1 / (rise * RATE);
            this.glide = (float) Math.pow(bend, 1.0 / RATE);
            this.wet = wet;
        }
    }

    /** A screen's own sound. Chords are a root and four notes above it, as numbers of piano keys (69 = 440 Hz). */
    enum Place {
        /** The field: wind, bells without a plan, and very far away the pipes of the hole. */
        HOME(new int[][] {{38, 57, 60, 64, 65}, {34, 58, 62, 65, 69}, {41, 57, 60, 64, 67}, {33, 57, 62, 64, 67},
                {38, 57, 62, 65, 69}, {43, 58, 62, 65, 69}, {40, 58, 62, 64, 67}, {33, 57, 61, 64, 67}},
                11, Tool.BELL, 12, 0.62f, 0.12f, null, 1, 0.90f, 0.10f, 0.30f, 0, 0),
        /** Behind the hole: a slow organ in groups of seven that grows and falls back. */
        WORLDS(new int[][] {{31, 58, 62, 65, 69}, {39, 58, 62, 67, 70}, {34, 57, 62, 65, 72}, {41, 57, 60, 67, 69},
                {31, 58, 62, 69, 70}, {36, 55, 63, 67, 70}, {38, 57, 62, 64, 69}, {38, 57, 62, 66, 69}},
                8.96f, Tool.ORGAN, 12, 0.32f, 0.105f, new int[] {1, 4, 2, 3, 4, 2, -1}, 0, 0.50f, 0.80f, 0.50f, 1, 0),
        /** Something is about to begin: a harp that only climbs. */
        NEW_WORLD(new int[][] {{41, 57, 60, 65, 67}, {36, 60, 64, 67, 71}, {38, 57, 62, 64, 69}, {34, 58, 62, 65, 72}},
                7.2f, Tool.HARP, 12, 0.225f, 0.11f, new int[] {1, 2, 3, 4, 5, 6, 7, 8, -1, -1, -1, -1, -1, -1, -1, -1}, 0, 0.6f, 0.22f, 0.32f, 0.6f, 0),
        /** Friends around a fire. */
        ROOMS(new int[][] {{41, 57, 60, 64, 69}, {36, 55, 60, 64, 67}, {38, 57, 60, 65, 69}, {34, 58, 62, 65, 69}},
                6.4f, Tool.HARP, 0, 0.4f, 0.17f, new int[] {1, -1, 3, 2, -1, 4, 3, -1, 6, -1, 4, 3, -1, 2, -1, -1}, 0.12f, 0.75f, 0, 0.26f, 0, 1),
        /** A radio that listens into the distance. */
        SERVERS(new int[][] {{43, 58, 62, 65, 69}, {40, 59, 62, 64, 67}, {45, 57, 60, 64, 67}, {38, 57, 60, 65, 69}},
                9.6f, Tool.SONAR, 12, 1.2f, 0.17f, new int[] {4, -1, 3, -1, 4, 1, -1, -1}, 0.10f, 0.6f, 0, 0.36f, 0.45f, 0),
        /** A workshop: wooden bars in a light round of twelve. */
        MODS(new int[][] {{38, 57, 60, 65, 67}, {41, 57, 60, 64, 67}, {36, 55, 60, 64, 67}, {43, 58, 62, 65, 67}},
                5.76f, Tool.MARIMBA, 12, 0.16f, 0.17f, new int[] {1, -1, 3, 4, -1, 2, 3, -1, 6, -1, 4, 2}, 0.05f, 0.5f, 0, 0.30f, 0, 0),
        /** The inside of a clock. */
        SETTINGS(new int[][] {{38, 57, 62, 64, 69}, {43, 59, 62, 66, 69}, {40, 59, 62, 64, 67}, {45, 57, 61, 64, 71}},
                8, Tool.GLASS, 24, 1, 0.095f, new int[] {1, -1, 4, 3, -1, 2, -1, 3}, 0.08f, 0.6f, 0, 0.24f, 0, 0),
        /** Who am I? A single voice, close by. */
        ACCOUNT(new int[][] {{34, 58, 62, 65, 69}, {36, 60, 64, 67, 69}, {45, 57, 60, 64, 67}, {38, 57, 62, 65, 69}},
                8.4f, Tool.FLUTE, 12, 0.7f, 0.12f, null, 0.22f, 1.05f, 0, 0.42f, 0, 0),
        /** On the way: always the same three notes, faster and faster. */
        FLIGHT(new int[][] {{38, 57, 62, 65, 69}, {34, 58, 62, 65, 70}, {31, 58, 62, 67, 70}, {33, 57, 61, 64, 69}},
                6, Tool.ORGAN, 12, 0.36f, 0.12f, new int[] {1, 3, 4}, 0.15f, 0.45f, 0.5f, 0.36f, 1, 0);

        private final int[][] chords;
        private final float chordSeconds;
        private final Tool tool;
        private final int higher;
        private final float beat;
        private final float loud;
        private final int[] pattern;
        /** How much there is of the wind, the choir, the pipes, brightness, the hum of space, and the fire. */
        private final float[] mix;

        Place(int[][] chords, float chordSeconds, Tool tool, int higher, float beat, float loud, int[] pattern,
                float wind, float choir, float pipes, float bright, float hum, float fire) {
            this.chords = chords;
            this.chordSeconds = chordSeconds;
            this.tool = tool;
            this.higher = higher;
            this.beat = beat;
            this.loud = loud;
            this.pattern = pattern;
            this.mix = new float[] {wind, choir, pipes, bright, hum, fire};
        }
    }

    private static final int WIND = 0;
    private static final int CHOIR = 1;
    private static final int ORGAN = 2;
    private static final int BRIGHT = 3;
    private static final int HUM = 4;
    private static final int FIRE = 5;

    /** One chord that is coming or going; the next one is already there while the last one still fades. */
    private static final class Chord {
        private int[] notes = Place.HOME.chords[0];
        private final float[] phase = new float[10];
        private float level;
        private float goal;
        private float perSecond;
    }

    /** One note that was struck. */
    private static final class Note {
        private Tool tool = Tool.BELL;
        private final float[] phase = new float[3];
        private float step;
        private float loud;
        private float risen;
        private float side;
        private int wait;
    }

    private static final float BLEND_SECONDS = 4.5f;
    private static final float CHANGE_SECONDS = 1.3f;
    /** Notes every signature is made of; they go with all the chords. */
    private static final int[] SCALE = {62, 65, 67, 69, 72, 74, 77, 79};

    private final Random random;
    private final Queue<Runnable> wishes = new ConcurrentLinkedQueue<>();
    private final float[] mix = Place.HOME.mix.clone();
    private final Chord[] chords = {new Chord(), new Chord(), new Chord(), new Chord()};
    private Chord chord = chords[0];
    private int chordAt;
    private float chordTime;
    private final Note[] notes = new Note[32];
    private float beat;
    private int beats;
    /** Notes left in this small tune, or, below zero, beats of rest. */
    private int tune = -5;
    private int step = 2;

    private volatile Place place = Place.HOME;
    private Place played = Place.HOME;
    private volatile float wantDive;
    private volatile float push;
    private volatile float night;
    /** Somebody else's music is on: only the quiet noises stay. */
    private volatile boolean aside;
    private float melody = 1;
    private float dive;

    private volatile Space.Kind planet;
    private volatile long seed;
    private float signature;
    private float heart;

    private double time;
    private float cricket = 1;
    private float bird = 3;
    private float data = 2;
    private float clock;
    private boolean tock;
    private float pop;
    /** A storm on its way out: 1 when the blast starts, fading to calm. */
    private float surge;
    private float groan = 30;
    private float groanPhase;
    private final Filter[] low = {new Filter(), new Filter()};
    private final Filter[] whistle = {new Filter(), new Filter()};
    private final Filter[] rush = {new Filter(), new Filter()};
    private final Filter rumble = new Filter();
    private final Filter flames = new Filter();
    private final Filter crackle = new Filter();

    private final float[][] echo = {new float[2203], new float[2819], new float[3253], new float[3691]};
    private final int[] echoAt = new int[4];
    private final float[] echoDull = new float[4];
    private final float[] padDull = new float[2];
    private float[] dry = new float[0];
    private float[] wet = new float[0];

    /** The animal's voice, once it is known, and where it is played at the moment. */
    private volatile float[] voice;
    private int voiceAt = Integer.MAX_VALUE;

    Ambience(long seed) {
        random = new Random(seed);
        for (int i = 0; i < notes.length; i++) {
            notes[i] = new Note();
        }
        chord.level = 1;
        chord.goal = 1;
    }

    // --- asked for by the picture, on its own thread ---

    void place(Place next) {
        place = next;
    }

    /**
     * @param dive how far the fall into the hole is, 0..1
     * @param push how near the end of a flight is, 0..1
     */
    void motion(float dive, float push) {
        wantDive = dive;
        this.push = push;
    }

    /** @param night 0 by day, 1 when the lanterns are lit */
    void night(float night) {
        this.night = night;
    }

    void aside(boolean on) {
        aside = on;
    }

    void voice(float[] samples) {
        voice = samples;
    }

    /** The planet that is looked at, or null. The same seed always has the same tune. */
    void planet(Space.Kind kind, long number) {
        if (kind != planet || number != seed) {
            seed = number;
            planet = kind;
            if (kind != null) {
                wish(() -> signature = 0.25f);
            }
        }
    }

    void squeak() {
        wish(() -> voiceAt = 0);
    }

    /** A button. */
    void tap() {
        wish(() -> {
            strike(Tool.WOOD, 86, 0.30f, 0.5f, 0);
            strike(place.tool == Tool.ORGAN ? Tool.BELL : place.tool, near(chord.notes[4] + 12, 74), 0.05f, 0.5f, 0.01f);
        });
    }

    /** Something heavy fell into the hole: a deep blow, a storm rolls over the field, and the pipes answer. */
    void hole() {
        wish(() -> {
            surge = 1;
            strike(Tool.BOOM, 40, 0.75f, 0.6f, 0);
            strike(Tool.BOOM, 52, 0.40f, 0.6f, 0.02f);
            for (int i = 1; i < 5; i++) {
                strike(Tool.ORGAN, chord.notes[i], 0.16f, 0.3f + i * 0.12f, 0.12f + i * 0.09f);
                strike(Tool.ORGAN, chord.notes[i] + 12, 0.09f, 0.8f - i * 0.12f, 0.55f + i * 0.13f);
            }
        });
    }

    /** The great sword. */
    void sword() {
        wish(() -> {
            strike(Tool.METAL, 74, 0.26f, 0.7f, 0);
            strike(Tool.METAL, 81.3f, 0.17f, 0.6f, 0.004f);
            strike(Tool.METAL, 90.7f, 0.10f, 0.75f, 0.008f);
            strike(Tool.BOOM, 50, 0.25f, 0.7f, 0);
        });
    }

    /** Down into the world. */
    void land() {
        wish(() -> {
            strike(Tool.BOOM, 45, 0.7f, 0.5f, 0.25f);
            for (int i = 1; i < 5; i++) {
                strike(Tool.ORGAN, chord.notes[i] + 12, 0.16f, i * 0.2f, 0.25f);
            }
        });
    }

    private void wish(Runnable what) {
        // Nobody takes them while the speaker is closed.
        if (wishes.size() < 16) {
            wishes.add(what);
        }
    }

    /** What was asked for before anybody could hear it. */
    void forget() {
        wishes.clear();
    }

    // --- on the thread of the sound ---

    /** Fills the array with left and right values in turn. */
    void render(float[] out) {
        int frames = out.length / 2;
        if (dry.length != out.length) {
            dry = new float[out.length];
            wet = new float[out.length];
        }
        Arrays.fill(dry, 0);
        Arrays.fill(wet, 0);
        // Everything slow is worked out once per piece.
        float dt = frames / (float) RATE;
        time += dt;
        for (Runnable w = wishes.poll(); w != null; w = wishes.poll()) {
            w.run();
        }
        Place now = place;
        float ease = Math.min(1, dt * 1.6f);
        for (int i = 0; i < mix.length; i++) {
            mix[i] += (now.mix[i] - mix[i]) * ease;
        }
        melody += ((aside ? 0 : 1) - melody) * ease;
        dive += (wantDive - dive) * Math.min(1, dt * 8);
        if (now != played) {
            arrive(now);
        }
        chords(now, dt);
        if (melody > 0.05f) {
            tunes(now, dt);
        }
        noises(now, dt);

        pads(frames, dt);
        notes(frames);
        weather(frames);
        voice(frames);
        for (int i = 0; i < frames; i++) {
            // Four echoes that feed each other: a very large room.
            float wl = wet[2 * i];
            float wr = wet[2 * i + 1];
            float a = echo[0][echoAt[0]];
            float b = echo[1][echoAt[1]];
            float c = echo[2][echoAt[2]];
            float d = echo[3][echoAt[3]];
            float half = (a + b + c + d) * 0.5f;
            echo(0, wl + (a - half) * 0.86f);
            echo(1, wr + (b - half) * 0.86f);
            echo(2, wl * 0.6f + (c - half) * 0.86f);
            echo(3, wr * 0.6f + (d - half) * 0.86f);
            out[2 * i] = soft((dry[2 * i] + (a + c) * 0.42f) * GAIN);
            out[2 * i + 1] = soft((dry[2 * i + 1] + (b + d) * 0.42f) * GAIN);
        }
    }

    private static final float GAIN = 1.4f;

    /** Another screen: its first chord comes at once, with a few notes that say where we are. */
    private void arrive(Place now) {
        played = now;
        chordAt = 0;
        chordTime = 0;
        change(now.chords[0], CHANGE_SECONDS);
        beat = -1.4f;
        beats = 0;
        tune = -1;
        if (melody > 0.05f && now != Place.FLIGHT) {
            for (int i = 0; i < 3; i++) {
                strike(now.tool, now.chords[0][2 + i] + now.higher, now.loud * (0.8f + i * 0.1f), 0.35f + i * 0.15f, 0.10f + i * 0.17f);
            }
        }
    }

    private void change(int[] to, float seconds) {
        chord.goal = 0;
        chord.perSecond = 1 / seconds;
        for (Chord c : chords) {
            if (c.level < chord.level) {
                chord = c;
            }
        }
        chord.notes = to;
        chord.goal = 1;
        chord.perSecond = 1 / seconds;
    }

    private void chords(Place now, float dt) {
        chordTime += dt;
        if (chordTime >= now.chordSeconds) {
            chordTime -= now.chordSeconds;
            chordAt = (chordAt + 1) % now.chords.length;
            change(now.chords[chordAt], Math.min(BLEND_SECONDS, now.chordSeconds * 0.4f));
        }
        for (Chord c : chords) {
            c.level = c.level < c.goal ? Math.min(c.goal, c.level + dt * c.perSecond) : Math.max(c.goal, c.level - dt * c.perSecond);
        }
    }

    private void tunes(Place now, float dt) {
        beat += dt;
        float every = now.beat * (now == Place.FLIGHT ? 1 - 0.55f * push : 1);
        while (beat >= every) {
            beat -= every;
            if (now.pattern == null) {
                wander(now);
            } else {
                int one = now.pattern[beats % now.pattern.length];
                // The organ comes from far away, is great for a while, and goes again.
                float swell = now == Place.WORLDS ? (planet != null ? 0.35f : 0.30f + 0.70f * (float) (0.5 - 0.5 * Math.cos(time * 0.105))) : 1;
                if (one > 0) {
                    int note = chord.notes[1 + (one - 1) % 4] + (one > 4 ? 12 : 0) + now.higher;
                    float accent = beats % now.pattern.length == 0 ? 1.2f : 0.85f + random.nextFloat() * 0.2f;
                    strike(now.tool, note, now.loud * accent * swell, 0.25f + 0.5f * ((beats * 5) % 8) / 7f, 0);
                }
                beats++;
            }
        }
        Space.Kind kind = planet;
        if (kind != null && (now == Place.WORLDS || now == Place.SERVERS)) {
            signature -= dt;
            if (signature <= 0) {
                signature = 9;
                sing(kind);
            }
        }
    }

    /** Small tunes with long rests, always from the notes of the chord. */
    private void wander(Place now) {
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
        strike(now.tool, chord.notes[1 + (step - 1) % 4] + (step > 4 ? 12 : 0) + now.higher, now.loud * (0.7f + random.nextFloat() * 0.6f),
                0.2f + random.nextFloat() * 0.6f, 0);
        if (--tune == 0) {
            tune = -(5 + random.nextInt(8));
        }
    }

    /** The tune of one planet: its notes, its rhythm and its height all come from the world's own number. */
    private void sing(Space.Kind kind) {
        Random r = new Random(seed * 0x9E3779B97F4A7C15L);
        r.nextInt();
        int length = 4 + r.nextInt(4);
        float at = 0;
        int where = r.nextInt(SCALE.length);
        float pace = 0.17f + r.nextFloat() * 0.16f;
        for (int i = 0; i < length; i++) {
            switch (kind) {
                case HARDCORE -> strike(Tool.REED, SCALE[where] - 24, 0.30f, 0.5f, at);
                case SERVER -> strike(Tool.BLIP, SCALE[where] + 12, 0.30f, 0.3f + 0.4f * (i & 1), at);
                case EMPTY -> strike(Tool.FLUTE, SCALE[where & 3], i < 2 ? 0.13f : 0, 0.5f, at * 2.5f);
                default -> {
                    strike(Tool.GLASS, SCALE[where] + 12, 0.17f, 0.25f + 0.5f * r.nextFloat(), at);
                    strike(Tool.FLUTE, SCALE[where], 0.05f, 0.5f, at);
                }
            }
            at += pace * (1 + r.nextInt(3));
            where = Math.max(0, Math.min(SCALE.length - 1, where + r.nextInt(5) - 2));
        }
    }

    private void noises(Place now, float dt) {
        float field = mix[WIND];
        cricket -= dt;
        if (cricket <= 0) {
            cricket = 0.55f + random.nextFloat() * 1.1f;
            boolean left = random.nextBoolean();
            for (int i = 0; i < 4 && night * field > 0.3f; i++) {
                strike(Tool.CRICKET, left ? 108.4f : 110.2f, 0.050f * night, left ? 0.12f : 0.9f, i * 0.034f);
            }
        }
        bird -= dt;
        if (bird <= 0) {
            bird = 3.5f + random.nextFloat() * 8;
            float side = random.nextFloat();
            float high = 93 + random.nextInt(8);
            int calls = 2 + random.nextInt(4);
            for (int i = 0; i < calls && (1 - night) * field > 0.6f; i++) {
                strike(Tool.BIRD, high + random.nextInt(4), 0.055f, side, i * (0.11f + random.nextFloat() * 0.05f));
            }
        }
        data -= dt;
        if (data <= 0) {
            data = 2.5f + random.nextFloat() * 4;
            int bits = 4 + random.nextInt(7);
            for (int i = 0; i < bits && now == Place.SERVERS; i++) {
                strike(Tool.BLIP, SCALE[random.nextInt(SCALE.length)] + 24, 0.05f, random.nextFloat(), i * 0.075f);
            }
        }
        clock -= dt;
        if (clock <= 0) {
            clock = now == Place.SETTINGS ? 0.5f : now == Place.MODS ? 0.96f : 1;
            tock = !tock;
            if (now == Place.SETTINGS || now == Place.MODS) {
                strike(Tool.WOOD, tock ? 91 : 86, now == Place.SETTINGS ? 0.12f : 0.07f, tock ? 0.35f : 0.65f, 0);
            }
        }
        heart -= dt;
        if (heart <= 0) {
            heart = 1.05f;
            if (planet == Space.Kind.HARDCORE && now == Place.WORLDS) {
                strike(Tool.BOOM, 48, 0.42f, 0.5f, 0);
                strike(Tool.BOOM, 45, 0.30f, 0.5f, 0.24f);
            }
        }
        groan -= dt;
        if (groan < -5) {
            groan = 40 + random.nextInt(40);
        }
    }

    private void strike(Tool tool, float note, float loud, float side, float delay) {
        Note free = notes[0];
        for (Note n : notes) {
            if (n.loud < free.loud) {
                free = n;
            }
        }
        free.tool = tool;
        Arrays.fill(free.phase, 0);
        free.step = step(note);
        free.loud = loud;
        free.risen = 0;
        free.side = side;
        free.wait = (int) (delay * RATE);
    }

    private static int near(int note, int highest) {
        while (note > highest) {
            note -= 12;
        }
        return note;
    }

    private void pads(int frames, float dt) {
        float choir = mix[CHOIR] * 0.075f * melody;
        float swell = 1 + 0.35f * (float) Math.sin(time * 0.21) + 3.2f * dive * dive;
        float pipes = mix[ORGAN] * 0.085f * swell * melody;
        float deep = (0.15f * mix[CHOIR] + 0.14f * mix[ORGAN] * swell) * melody;
        for (Chord c : chords) {
            if (c.level <= 0.0005f) {
                continue;
            }
            float[] phase = c.phase;
            float loud = c.level * (2 - c.level);
            float root = STEPS[c.notes[0]];
            float a = deep * loud;
            for (int i = 0; i < frames; i++) {
                dry[2 * i] += turn(phase, 0, root, LOW) * a;
                dry[2 * i + 1] += turn(phase, 1, root * 1.0031f, LOW) * a;
            }
            for (int n = 1; n < 5; n++) {
                float s = STEPS[c.notes[n]];
                float p = choir * loud;
                float q = pipes * loud;
                for (int i = 0; i < frames; i++) {
                    int l = (int) (phase[2 * n] += s * 0.9983f) & TABLE - 1;
                    int r = (int) (phase[2 * n + 1] += s * 1.0019f) & TABLE - 1;
                    dry[2 * i] += PAD[l] * p + PIPES[l] * q;
                    dry[2 * i + 1] += PAD[r] * p + PIPES[r] * q;
                }
            }
            fold(phase);
        }
        float bright = Math.min(0.9f, mix[BRIGHT] + 0.4f * dive);
        float groaning = groan < 0 ? (float) Math.sin(-groan / 5 * Math.PI) * (0.06f + 0.10f * mix[HUM]) * melody : 0;
        float groanStep = step(37 - (groan < 0 ? -groan * 0.45f : 0));
        for (int i = 0; i < frames; i++) {
            float l = padDull[0] += (dry[2 * i] - padDull[0]) * bright;
            float r = padDull[1] += (dry[2 * i + 1] - padDull[1]) * bright;
            dry[2 * i] = l;
            dry[2 * i + 1] = r;
            wet[2 * i] = l * 0.5f;
            wet[2 * i + 1] = r * 0.5f;
            if (groaning > 0) {
                groanPhase += groanStep;
                float g = LOW[(int) groanPhase & TABLE - 1] * groaning;
                wet[2 * i] += g;
                wet[2 * i + 1] += g * 0.8f;
            }
        }
        groanPhase %= TABLE;
    }

    private void notes(int frames) {
        for (Note n : notes) {
            if (n.loud < 0.0002f) {
                n.loud = 0;
                continue;
            }
            Tool t = n.tool;
            int from = Math.min(frames, n.wait);
            n.wait -= from;
            float[] p = n.phase;
            for (int i = from; i < frames; i++) {
                n.risen = Math.min(1, n.risen + t.rise);
                float tone = (turn(p, 0, n.step, t.wave) + t.secondLoud * turn(p, 1, n.step * t.second, t.wave)
                        + t.thirdLoud * turn(p, 2, n.step * t.third, t.wave)) * n.loud * n.risen;
                n.loud *= t.fade;
                n.step *= t.glide;
                float l = tone * (1 - n.side);
                float r = tone * n.side;
                dry[2 * i] += l;
                dry[2 * i + 1] += r;
                wet[2 * i] += (r + l * 0.4f) * t.wet;
                wet[2 * i + 1] += (l + r * 0.4f) * t.wet;
            }
            fold(p);
        }
    }

    private void weather(int frames) {
        double gusts = 0.5 + 0.28 * Math.sin(time * 0.37) + 0.17 * Math.sin(time * 0.83 + 1.3) + 0.12 * Math.sin(time * 0.191 + 4);
        float gust = (float) Math.max(0, Math.min(1, gusts));
        surge = Math.max(0, surge - frames / (float) RATE * 0.42f);
        // The storm is loud over the field but silent in space, where there is no wind to begin with.
        float storm = surge * surge * mix[WIND];
        float air = mix[WIND] * (0.28f + 0.62f * gust * gust) + storm * 1.6f;
        float hurry = Math.max(Math.max(dive, place == Place.FLIGHT ? 0.35f + 0.5f * push : 0), storm * 0.7f);
        for (int c = 0; c < 2; c++) {
            float side = c == 0 ? 0.94f : 1.06f;
            low[c].tune((330 + 520 * gust) * side, 0.85f);
            whistle[c].tune((900 + 900 * gust) * side, 0.14f);
            rush[c].tune((180 + 2600 * hurry * hurry) * side, 0.7f);
        }
        rumble.tune(84, 0.6f);
        flames.tune(300, 0.9f);
        crackle.tune(2300, 0.5f);
        float whoosh = place == Place.FLIGHT ? hurry * 0.35f : hurry * 0.9f;
        float hums = mix[HUM] * 0.75f;
        float fire = mix[FIRE];
        for (int i = 0; i < frames; i++) {
            float noise = random.nextFloat() * 2 - 1;
            float other = random.nextFloat() * 2 - 1;
            float left = noise * 0.75f + other * 0.35f;
            float right = other * 0.75f + noise * 0.35f;
            float hum = rumble.low(noise) * hums;
            float l = hum;
            float r = hum;
            if (air > 0.002f) {
                l += (low[0].band(left) + 0.42f * gust * whistle[0].band(left)) * air;
                r += (low[1].band(right) + 0.42f * gust * whistle[1].band(right)) * air;
            }
            if (whoosh > 0.002f) {
                l += rush[0].band(left) * whoosh;
                r += rush[1].band(right) * whoosh;
            }
            if (fire > 0.002f) {
                if (random.nextInt(4200) == 0) {
                    pop = (0.35f + random.nextFloat() * 1.6f) * (random.nextInt(6) == 0 ? 1.4f : 0.7f);
                }
                pop *= 0.985f;
                float burn = (flames.band(other) * 0.20f + crackle.band(noise * pop) * 0.75f) * fire;
                l += burn;
                r += burn * 0.85f;
            }
            dry[2 * i] += l;
            dry[2 * i + 1] += r;
        }
    }

    private void voice(int frames) {
        float[] v = voice;
        for (int i = 0; v != null && i < frames && voiceAt < v.length; i++) {
            float s = v[voiceAt++] * 0.75f;
            dry[2 * i] += s;
            dry[2 * i + 1] += s;
            wet[2 * i] += s * 0.12f;
            wet[2 * i + 1] += s * 0.12f;
        }
    }

    /** Small numbers stay exact. */
    private static void fold(float[] phase) {
        for (int i = 0; i < phase.length; i++) {
            phase[i] %= TABLE;
        }
    }

    private void echo(int line, float value) {
        echoDull[line] += (value - echoDull[line]) * 0.42f;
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

    /** Loud moments are rounded off, never cut. */
    private static float soft(float x) {
        return (float) (x / Math.sqrt(1 + x * x));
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
