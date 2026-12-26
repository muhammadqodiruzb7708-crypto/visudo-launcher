package dev.visudo.launcher.core;

/**
 * Finds the sharpness at which the game runs well on this phone. It goes down while the game stutters, but only as long
 * as that helps: where the processor is the slow part, fewer pixels only make the picture worse.
 */
public final class Sharpness {
    static final float LEAST = 0.40f;
    private static final int GOOD = 35;
    private static final int SMOOTH = 57;
    private static final float DOWN = 0.85f;
    private static final float UP = 1.1f;
    /** A step was worth it when there are this many times more pictures afterwards. */
    private static final float WORTH = 1.08f;
    /** Reports to wait at first: the land around the player is still being built. */
    private static final int WARM_UP = 5;
    private static final int LOOK = 3;

    private final float most;
    private float now;
    private float before;
    private int skip = WARM_UP;
    private int sum;
    private int count;
    /** Pictures per second before the last step, or 0 when none is being judged. */
    private float judged;
    private boolean settled;
    private int smooth;

    /**
     * @param most the sharpness the phone would get by itself, 0..1
     * @param last what was found the last time, or 0
     */
    public Sharpness(float most, float last) {
        this.most = most;
        this.now = last > 0 ? Math.max(LEAST, Math.min(most, last)) : most;
    }

    public float now() {
        return now;
    }

    /** What the next start should begin with: a little more when there was power to spare. */
    public float next() {
        return smooth >= 12 && now < most ? Math.min(most, now * UP) : now;
    }

    /** Takes a report. True when the sharpness has changed. */
    public boolean report(int fps) {
        if (skip > 0) {
            skip--;
            return false;
        }
        smooth = fps >= SMOOTH ? smooth + 1 : 0;
        sum += fps;
        if (++count < LOOK) {
            return false;
        }
        float average = sum / (float) count;
        sum = 0;
        count = 0;
        if (judged > 0) {
            boolean worth = average >= judged * WORTH;
            judged = 0;
            if (!worth) {
                settled = true;
                now = before;
                skip = 1;
                return true;
            }
        }
        if (settled || average >= GOOD || now <= LEAST) {
            return false;
        }
        judged = average;
        before = now;
        now = Math.max(LEAST, now * DOWN);
        skip = 1;
        return true;
    }
}
