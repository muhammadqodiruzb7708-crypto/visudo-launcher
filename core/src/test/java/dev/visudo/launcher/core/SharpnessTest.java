package dev.visudo.launcher.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class SharpnessTest {
    private static int changes(Sharpness s, int reports, ToDoubleFunction<Sharpness> fps) {
        int changes = 0;
        for (int i = 0; i < reports; i++) {
            changes += s.report((int) Math.round(fps.applyAsDouble(s))) ? 1 : 0;
        }
        return changes;
    }

    @Test
    void goesDownUntilTheGameIsFluent() {
        Sharpness s = new Sharpness(1, 0);
        // Pictures cost as much as they have pixels.
        changes(s, 100, x -> 22 / (x.now() * x.now()));
        assertTrue(s.now() < 0.85f && s.now() > 0.6f, "found " + s.now());
        float found = s.now();
        assertEquals(0, changes(s, 100, x -> 22 / (x.now() * x.now())), "and stays there");
        assertEquals(found, new Sharpness(1, s.next()).now());
    }

    @Test
    void leavesThePictureAloneWhenPixelsAreNotTheReason() {
        Sharpness s = new Sharpness(0.7f, 0);
        assertEquals(2, changes(s, 100, x -> 20), "one try and back");
        assertEquals(0.7f, s.now());
    }

    @Test
    void neverBelowTheLimitAndUpAgainNextTime() {
        Sharpness s = new Sharpness(1, 0.1f);
        assertEquals(Sharpness.LEAST, s.now());
        assertFalse(changes(s, 40, x -> 60) > 0);
        assertTrue(s.next() > s.now());
        assertEquals(1, new Sharpness(1, 3).now());
    }
}
