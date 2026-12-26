package dev.visudo.entry;

/**
 * The way into the world: down from high above, once around the player, then into their eyes. It only moves the camera;
 * the player can walk off at any moment and it ends.
 */
public final class Entry {
    /** The launcher waits for this line, see Arrival in core. */
    private static final String SEEN = "[Visudo] in the world";

    private static final double HOLD = 0.35;
    private static final double SETTLED = 1.0;
    private static final double SKY_ENDS = 3.0;
    private static final double ROUND_ENDS = 5.2;
    private static final double END = 6.6;
    private static final double HEIGHT = 34;
    private static final double ROUND = 4.6;
    /** With less room than this around the player the camera only comes from behind. */
    private static final double NARROW = 1.7;
    /** Degrees around the player: 180 is in front of the face, 0 behind the head. */
    private static final double FRONT = 158;
    private static final double BEHIND = 12;
    /** How much the camera climbs on its way out from the head, per block. */
    private static final double RISE = 0.22;
    /** Whoever walks further than this wants to play. */
    private static final double WALKED = 0.35;

    private static Game game;
    private static boolean over = !Wishes.FLIGHT;
    private static boolean told;
    private static boolean paced = Wishes.PACE;
    private static boolean flying;
    private static boolean hudBefore;
    private static long last;
    private static double time;
    private static double[] start;
    private static boolean roof;
    private static double free;

    private Entry() {
    }

    /** Called for every picture, right after the game has put the camera into the player's head. */
    public static void frame(Object camera) {
        if (over && told) {
            pace(camera);
            return;
        }
        try {
            if (game == null) {
                game = new Game(camera);
            }
            if (!game.inWorld()) {
                return;
            }
            if (!flying) {
                if (game.screenOpen()) {
                    return;
                }
                if (!told) {
                    told = true;
                    System.out.println(SEEN);
                }
                if (over) {
                    return;
                }
                begin(camera);
            }
            fly(camera);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // A version that is built differently: it is simply entered the usual way.
            System.out.println("[Visudo] no flight in this version: " + e);
            told = true;
            paced = false;
            end();
        }
    }

    private static void pace(Object camera) {
        if (!paced) {
            return;
        }
        try {
            if (!game.screenOpen()) {
                Pace.picture(game.position(camera), game.yaw(camera));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            paced = false;
        }
    }

    private static void begin(Object camera) throws ReflectiveOperationException {
        flying = true;
        last = System.nanoTime();
        hudBefore = game.hudHidden();
        game.hideHud(true);
        start = game.position(camera);
        roof = reach(start, 0, 1, 0, HEIGHT, false) < HEIGHT;
        if (roof) {
            // In a house or a cave there is no way down from the sky.
            time = SKY_ENDS;
        }
    }

    private static void fly(Object camera) throws ReflectiveOperationException {
        long now = System.nanoTime();
        // A slow phone draws few pictures while the land is being built; the flight must not jump over them.
        time += Math.min(0.10, (now - last) / 1e9);
        last = now;
        double[] eye = game.position(camera);
        float yaw = game.yaw(camera);
        float pitch = game.pitch(camera);
        boolean walked = Math.hypot(eye[0] - start[0], eye[2] - start[2]) > WALKED;
        if (game.screenOpen() && time < SETTLED) {
            // The game itself still had something to show: the flight waits until that is closed.
            game.hideHud(hudBefore);
            flying = false;
            time = 0;
            return;
        }
        if (time >= END || walked || game.screenOpen()) {
            end();
            return;
        }
        double yawRad = Math.toRadians(yaw);
        if (time < SKY_ENDS) {
            double k = smooth((time - HOLD) / (SKY_ENDS - HOLD));
            double turn = yawRad + Math.toRadians(150 - 95 * k);
            double far = mix(24, 7, k);
            double up = mix(HEIGHT, 7, k * k * 0.55 + k * 0.45);
            look(camera, eye, eye[0] + Math.sin(turn) * far, eye[1] + up, eye[2] - Math.cos(turn) * far, 0, true);
            return;
        }
        if (free == 0) {
            free = room(eye, yawRad);
            if (free < NARROW) {
                time = ROUND_ENDS;
                free = Math.max(0.3, Math.min(ROUND, reach(eye, Math.sin(yawRad + Math.toRadians(BEHIND)), RISE,
                        -Math.cos(yawRad + Math.toRadians(BEHIND)), ROUND, true) - 0.4));
            }
        }
        if (time < ROUND_ENDS) {
            // From in front of the face around to the back.
            double k = smooth((time - SKY_ENDS) / (ROUND_ENDS - SKY_ENDS));
            double turn = yawRad + Math.toRadians(mix(FRONT, BEHIND, k));
            double dx = Math.sin(turn);
            double dz = -Math.cos(turn);
            double up = mix(-0.10, RISE, k);
            look(camera, eye, eye[0] + dx * free, eye[1] + up * free, eye[2] + dz * free, 0.35, true);
            return;
        }
        double k = smooth((time - ROUND_ENDS) / (END - ROUND_ENDS));
        double turn = yawRad + Math.toRadians(BEHIND * (1 - k));
        double level = Math.toRadians(pitch) * k;
        double dx = Math.sin(turn) * Math.cos(level);
        double dz = -Math.cos(turn) * Math.cos(level);
        double up = mix(RISE, Math.sin(level), k);
        double wanted = free * (1 - k * k);
        double far = Math.min(wanted, Math.max(0.1, reach(eye, dx, up, dz, wanted + 0.4, true) - 0.3));
        double px = eye[0] + dx * far;
        double py = eye[1] + up * far;
        double pz = eye[2] + dz * far;
        float[] at = direction(px, py, pz, eye[0], eye[1] + 0.35 * (1 - k), eye[2]);
        // The last part of the way the camera already looks where the player looks.
        float mixed = (float) smooth(k * 1.6);
        game.place(camera, px, py, pz, at[0] + wrap(yaw - at[0]) * mixed, at[1] + (pitch - at[1]) * mixed, far > 0.75);
    }

    private static void look(Object camera, double[] eye, double px, double py, double pz, double above, boolean outside)
            throws ReflectiveOperationException {
        float[] d = direction(px, py, pz, eye[0], eye[1] + above, eye[2]);
        game.place(camera, px, py, pz, d[0], d[1], outside);
    }

    /** Yaw and pitch from one place to another, the way the game counts them. */
    static float[] direction(double x, double y, double z, double toX, double toY, double toZ) {
        double dx = toX - x;
        double dy = toY - y;
        double dz = toZ - z;
        return new float[] {(float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))};
    }

    /** The largest circle around the player that runs into nothing. */
    private static double room(double[] eye, double yaw) throws ReflectiveOperationException {
        double least = ROUND + 0.4;
        for (int i = 0; i <= 12; i++) {
            double k = i / 12.0;
            double turn = yaw + Math.toRadians(mix(FRONT, BEHIND, k));
            least = Math.min(least, reach(eye, Math.sin(turn), mix(-0.10, RISE, k), -Math.cos(turn), least, true));
        }
        return least - 0.4;
    }

    /** How far one can go in a direction before something is in the way. */
    private static double reach(double[] from, double dx, double dy, double dz, double most, boolean leaves)
            throws ReflectiveOperationException {
        for (double d = 0.4; d < most; d += 0.4) {
            if (game.blocked(from[0] + dx * d, from[1] + dy * d, from[2] + dz * d, leaves)) {
                return d;
            }
        }
        return most;
    }

    private static void end() {
        over = true;
        if (flying) {
            try {
                game.hideHud(hudBefore);
            } catch (ReflectiveOperationException e) {
                System.out.println("[Visudo] " + e);
            }
        }
    }

    static double smooth(double k) {
        double c = Math.max(0, Math.min(1, k));
        return c * c * (3 - 2 * c);
    }

    private static double mix(double a, double b, double k) {
        return a + (b - a) * k;
    }

    static float wrap(float degrees) {
        float d = degrees % 360;
        return d > 180 ? d - 360 : d < -180 ? d + 360 : d;
    }
}
