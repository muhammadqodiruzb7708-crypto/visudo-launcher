package dev.visudo.entry;

/** Tells the launcher how many pictures a second there are, but only while the player is really moving. */
final class Pace {
    private static final double SECONDS = 5;

    private static long since;
    private static int pictures;
    private static double moved;
    private static double[] last;
    private static float lastYaw;

    private Pace() {
    }

    static void picture(double[] at, float yaw) {
        long now = System.nanoTime();
        if (last == null) {
            since = now;
        } else {
            pictures++;
            moved += Math.abs(at[0] - last[0]) + Math.abs(at[2] - last[2]) + Math.abs(yaw - lastYaw) * 0.05;
        }
        last = at;
        lastYaw = yaw;
        double seconds = (now - since) / 1e9;
        if (seconds >= SECONDS) {
            // Somebody who stands still may be away, and then the game slows itself down on purpose.
            if (moved > 1) {
                System.out.println("[Visudo] pace " + Math.round(pictures / seconds));
            }
            since = now;
            pictures = 0;
            moved = 0;
        }
    }
}
