package dev.visudo.launcher.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ControlsTest {
    /** Phones from an old small one to a long new one, in dp. */
    private static final float[][] SCREENS = {{640, 360}, {732, 412}, {800, 360}, {873, 393}, {915, 412}, {960, 600}};

    @Test
    void nothingOverlapsOrLeavesTheScreen() {
        for (Controls.Layout layout : Controls.Layout.values()) {
            for (float[] s : SCREENS) {
                for (int size : new int[] {Controls.MIN_SIZE, 100, Controls.maxSize(layout, s[0], s[1])}) {
                    Controls c = new Controls(layout, Controls.Style.GLASS, Math.min(size, Controls.maxSize(layout, s[0], s[1])), 100);
                    String where = layout + " " + s[0] + "x" + s[1] + " " + size + "% ";
                    separate(where, c.items(s[0], s[1]), s);
                    separate(where + "menu ", c.menuItems(s[0], s[1]), s);
                    List<Controls.Item> open = new ArrayList<>(c.menuItems(s[0], s[1]));
                    open.addAll(c.drawerItems(s[0], s[1]));
                    separate(where + "drawer ", open, s);
                }
            }
        }
    }

    private static void separate(String where, List<Controls.Item> items, float[] screen) {
        for (int i = 0; i < items.size(); i++) {
            Controls.Item a = items.get(i);
            assertTrue(a.x() >= 0 && a.y() >= 0 && a.x() + a.width() <= screen[0] && a.y() + a.height() <= screen[1],
                    where + a.label() + " is outside");
            for (Controls.Item b : items.subList(i + 1, items.size())) {
                boolean apart;
                boolean circles = a.radius() * 2 >= a.width() - 0.1 && b.radius() * 2 >= b.width() - 0.1;
                if (circles) {
                    apart = Math.hypot(a.x() + a.radius() - b.x() - b.radius(), a.y() + a.radius() - b.y() - b.radius())
                            >= a.radius() + b.radius();
                } else {
                    apart = a.x() + a.width() <= b.x() || b.x() + b.width() <= a.x()
                            || a.y() + a.height() <= b.y() || b.y() + b.height() <= a.y();
                }
                assertTrue(apart, where + a.label() + " touches " + b.label());
            }
        }
    }

    @Test
    void writesWhatTheEngineReads() throws IOException {
        for (Controls.Style style : Controls.Style.values()) {
            JsonObject o = Json.object(new Controls(Controls.Layout.JOYSTICK, style, 100, 50).json());
            assertEquals(8, Json.num(o, "version", 0));
            assertEquals(1, Json.arr(o, "mJoystickDataList").size());
            for (JsonElement e : Json.arr(o, "mControlDataList")) {
                JsonObject b = e.getAsJsonObject();
                assertEquals(4, Json.arr(b, "keycodes").size());
                assertEquals(0.5, b.get("opacity").getAsDouble());
            }
            // Without a way back to the engine's menu the player could not change the buttons any more.
            assertTrue(Json.arr(o, "mDrawerDataList").toString().contains("-9"));
        }
    }

    @Test
    void theLeftHandedLayoutIsAMirror() {
        List<Controls.Item> right = new Controls(Controls.Layout.JOYSTICK, Controls.Style.DARK, 100, 100).items(800, 360);
        List<Controls.Item> left = new Controls(Controls.Layout.LEFT_HANDED, Controls.Style.DARK, 100, 100).items(800, 360);
        assertEquals(800 - right.get(0).x() - right.get(0).width(), left.get(0).x());
        assertEquals("Pauza", left.get(1).label());
        assertEquals(right.get(1).x(), left.get(1).x());
    }
}
