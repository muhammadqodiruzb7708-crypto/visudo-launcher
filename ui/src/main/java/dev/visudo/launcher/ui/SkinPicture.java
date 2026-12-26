package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.utils.StreamUtils;
import dev.visudo.launcher.core.LauncherException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Makes a skin fit for the game: the old half-height pictures get their own left arm and leg, and nobody can be seen
 * through, because the game itself does both only for skins that Mojang sends.
 */
final class SkinPicture {
    /** From x, y; how far to go; width and height. Every piece is turned over like in a mirror. */
    private static final int[][] LEFT = {
        {4, 16, 16, 32, 4, 4}, {8, 16, 16, 32, 4, 4}, {0, 20, 24, 32, 4, 12}, {4, 20, 16, 32, 4, 12}, {8, 20, 8, 32, 4, 12}, {12, 20, 16, 32, 4, 12},
        {44, 16, -8, 32, 4, 4}, {48, 16, -8, 32, 4, 4}, {40, 20, 0, 32, 4, 12}, {44, 20, -8, 32, 4, 12}, {48, 20, -16, 32, 4, 12}, {52, 20, -8, 32, 4, 12},
    };
    private static final int[][] BODY = {{0, 0, 32, 16}, {0, 16, 64, 32}, {16, 48, 48, 64}};

    private SkinPicture() {
    }

    static byte[] ready(byte[] picture) throws LauncherException, IOException {
        Pixmap from = open(picture);
        Pixmap p = new Pixmap(64, 64, Pixmap.Format.RGBA8888);
        try {
            if (from.getWidth() != 64 || from.getHeight() != 64 && from.getHeight() != 32) {
                throw new LauncherException("Skin 64x64 yoki 64x32 o'lchamli PNG rasm bo'lishi kerak.");
            }
            p.setBlending(Pixmap.Blending.None);
            p.drawPixmap(from, 0, 0);
            if (from.getHeight() == 32) {
                for (int[] c : LEFT) {
                    for (int y = 0; y < c[5]; y++) {
                        for (int x = 0; x < c[4]; x++) {
                            p.drawPixel(c[0] + c[2] + c[4] - 1 - x, c[1] + c[3] + y, from.getPixel(c[0] + x, c[1] + y));
                        }
                    }
                }
                if (solid(from)) {
                    // Very old pictures cannot be transparent: that is no hat but nothing.
                    p.setColor(0);
                    p.fillRectangle(32, 0, 32, 16);
                }
            }
            for (int[] b : BODY) {
                for (int y = b[1]; y < b[3]; y++) {
                    for (int x = b[0]; x < b[2]; x++) {
                        p.drawPixel(x, y, p.getPixel(x, y) | 255);
                    }
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            PixmapIO.PNG png = new PixmapIO.PNG();
            try {
                png.setFlipY(false);
                png.write(out, p);
            } finally {
                StreamUtils.closeQuietly(png::dispose);
            }
            return out.toByteArray();
        } finally {
            from.dispose();
            p.dispose();
        }
    }

    /** Thin arms leave these dots empty. */
    static boolean thinArms(byte[] picture) throws LauncherException {
        Pixmap p = open(picture);
        try {
            return p.getWidth() == 64 && p.getHeight() == 64 && (p.getPixel(54, 24) & 255) == 0;
        } finally {
            p.dispose();
        }
    }

    private static boolean solid(Pixmap p) {
        for (int y = 0; y < 16; y++) {
            for (int x = 32; x < 64; x++) {
                if ((p.getPixel(x, y) & 255) < 128) {
                    return false;
                }
            }
        }
        return true;
    }

    private static Pixmap open(byte[] picture) throws LauncherException {
        try {
            return new Pixmap(picture, 0, picture.length);
        } catch (RuntimeException e) {
            throw new LauncherException("Bu rasmni ochib bo'lmadi. Skin 64x64 o'lchamli PNG bo'lishi kerak.", e);
        }
    }
}
