package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.MathUtils;
import dev.visudo.launcher.core.Controls;
import java.util.List;

/** Draws the buttons over a small landscape, the way they lie over the game. */
final class ControlsPicture {
    private ControlsPicture() {
    }

    /** @param dpWidth width of the real screen, to know how large the buttons are on it */
    static Texture draw(List<Controls.Item> items, float dpWidth, int width, int height) {
        Pixmap p = new Pixmap(width, height, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        land(p);
        float k = width / dpWidth;
        for (Controls.Item i : items) {
            button(p, i, k);
            if (i.joystick()) {
                float r = i.width() * 0.22f;
                button(p, new Controls.Item("", true, i.x() + i.width() / 2 - r, i.y() + i.height() / 2 - r, r * 2, r * 2, r,
                        0xC0FFFFFF, 0, 0), k);
            }
        }
        Texture t = new Texture(p);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        p.dispose();
        return t;
    }

    /** Sky, hills and grass out of blocks, and the row of nine slots at the bottom. */
    private static void land(Pixmap p) {
        int w = p.getWidth();
        int h = p.getHeight();
        int block = Math.max(2, h / 18);
        for (int x = 0; x < w; x++) {
            int column = x / block;
            int far = (int) (h * (0.46f + 0.05f * MathUtils.sin(column * 0.35f) + 0.04f * MathUtils.sin(column * 0.13f + 2))) / block * block;
            int near = (int) (h * (0.62f + 0.05f * MathUtils.sin(column * 0.21f + 1))) / block * block;
            for (int y = 0; y < h; y++) {
                float shade = 0.95f + 0.05f * ((column * 7 + y / block * 13) % 5) / 4f;
                int color;
                if (y < far) {
                    float f = y / (float) h;
                    color = rgb(0.36f + f * 0.5f, 0.58f + f * 0.4f, 0.86f + f * 0.1f);
                } else if (y < near) {
                    color = rgb(0.33f * shade, 0.52f * shade, 0.44f * shade);
                } else {
                    color = y < near + block ? rgb(0.42f * shade, 0.66f * shade, 0.30f * shade) : rgb(0.31f * shade, 0.49f * shade, 0.24f * shade);
                }
                p.drawPixel(x, y, color);
            }
        }
        int slot = h / 10;
        int left = w / 2 - slot * 9 / 2;
        for (int x = 0; x < slot * 9; x++) {
            for (int y = 0; y < slot; y++) {
                boolean edge = x % slot < 2 || y < 2 || y >= slot - 2 || x >= slot * 9 - 2;
                p.drawPixel(left + x, h - slot - 2 + y, edge ? 0x8a8a8aff : 0x3a3a3aff);
            }
        }
    }

    private static int rgb(float r, float g, float b) {
        return (int) (Math.min(1, r) * 255) << 24 | (int) (Math.min(1, g) * 255) << 16 | (int) (Math.min(1, b) * 255) << 8 | 255;
    }

    private static void button(Pixmap p, Controls.Item i, float k) {
        float cx = (i.x() + i.width() / 2) * k;
        float cy = (i.y() + i.height() / 2) * k;
        float hw = i.width() * k / 2;
        float hh = i.height() * k / 2;
        float r = Math.min(i.radius() * k, Math.min(hw, hh));
        float line = Math.max(1, i.strokeWidth() * k);
        for (int y = Math.max(0, (int) (cy - hh - 1)); y <= Math.min(p.getHeight() - 1, cy + hh + 1); y++) {
            for (int x = Math.max(0, (int) (cx - hw - 1)); x <= Math.min(p.getWidth() - 1, cx + hw + 1); x++) {
                // Distance to the edge of a rounded rectangle, below zero inside.
                float dx = Math.abs(x + 0.5f - cx) - hw + r;
                float dy = Math.abs(y + 0.5f - cy) - hh + r;
                float d = (float) Math.hypot(Math.max(dx, 0), Math.max(dy, 0)) + Math.min(Math.max(dx, dy), 0) - r;
                float inside = MathUtils.clamp(0.5f - d, 0, 1);
                if (inside <= 0) {
                    continue;
                }
                over(p, x, y, i.fill(), inside);
                if (i.strokeWidth() > 0) {
                    over(p, x, y, i.stroke(), inside * MathUtils.clamp(d + line + 0.5f, 0, 1));
                }
            }
        }
    }

    /** @param argb color with its own transparency */
    private static void over(Pixmap p, int x, int y, int argb, float part) {
        float a = (argb >>> 24) / 255f * part;
        int below = p.getPixel(x, y);
        int r = (int) (((below >>> 24) * (1 - a)) + ((argb >> 16) & 255) * a);
        int g = (int) ((((below >> 16) & 255) * (1 - a)) + ((argb >> 8) & 255) * a);
        int b = (int) ((((below >> 8) & 255) * (1 - a)) + (argb & 255) * a);
        p.drawPixel(x, y, r << 24 | g << 16 | b << 8 | 255);
    }
}
