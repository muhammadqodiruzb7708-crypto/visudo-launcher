package dev.visudo.launcher.tools;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import javax.imageio.ImageIO;

/** Turns the owner's logo (kept as text, because only text files live in this repository) into every form the builds need. */
public final class IconMaker {
    /** The sign without the word below it, as parts of the picture's size. */
    private static final double SIGN_HEIGHT = 0.745;

    private IconMaker() {
    }

    public static void main(String[] args) throws IOException {
        Path out = Path.of(args[0]);
        Files.createDirectories(out.resolve("visudo"));
        BufferedImage logo = ImageIO.read(new ByteArrayInputStream(Base64.getMimeDecoder().decode(Files.readAllBytes(Path.of(args[1])))));
        BufferedImage sign = logo.getSubimage(0, 0, logo.getWidth(), (int) (logo.getHeight() * SIGN_HEIGHT));
        ImageIO.write(tile(sign, 256, 0.82), "png", out.resolve("visudo/icon.png").toFile());
        ImageIO.write(clear(sign), "png", out.resolve("visudo/logo.png").toFile());
        // Android cuts its own shape out of the picture: only the middle two thirds are always seen.
        ImageIO.write(tile(sign, 432, 0.56), "png", out.resolve("android.png").toFile());
        ico(sign, out.resolve("icon.ico"));
    }

    /** The sign in the middle of a black square. */
    private static BufferedImage tile(BufferedImage sign, int size, double part) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, size, size);
        int w = (int) Math.round(size * part);
        int h = w * sign.getHeight() / sign.getWidth();
        // Halved step by step: one big step would leave out most of the picture.
        BufferedImage from = opaque(sign, sign.getWidth(), sign.getHeight());
        while (from.getWidth() / 2 > w) {
            from = opaque(from, from.getWidth() / 2, from.getHeight() / 2);
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(from, (size - w) / 2, (size - h) / 2, w, h, null);
        g.dispose();
        return image;
    }

    private static BufferedImage opaque(BufferedImage from, int w, int h) {
        BufferedImage to = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = to.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(from, 0, 0, w, h, null);
        g.dispose();
        return to;
    }

    /** The sign alone, its black ground made transparent. */
    private static BufferedImage clear(BufferedImage sign) {
        BufferedImage from = opaque(sign, sign.getWidth(), sign.getHeight());
        BufferedImage to = new BufferedImage(from.getWidth(), from.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < from.getHeight(); y++) {
            for (int x = 0; x < from.getWidth(); x++) {
                int light = from.getRGB(x, y) & 255;
                int alpha = Math.min(255, light * 10);
                // The dark half would drown in the black glass: it gets a little lighter there.
                int shown = Math.min(255, 34 + light * 221 / 255);
                to.setRGB(x, y, alpha << 24 | shown << 16 | shown << 8 | shown);
            }
        }
        return to;
    }

    /** Small sizes as plain pixels, the large one as PNG: the form every Windows version reads. */
    private static void ico(BufferedImage sign, Path file) throws IOException {
        int[] sizes = {16, 32, 48, 256};
        byte[][] data = new byte[sizes.length][];
        for (int i = 0; i < sizes.length; i++) {
            data[i] = sizes[i] == 256 ? png(tile(sign, 256, 0.82)) : bitmap(tile(sign, sizes[i], 0.92));
        }
        int offset = 6 + 16 * sizes.length;
        int total = offset;
        for (byte[] d : data) {
            total += d.length;
        }
        ByteBuffer b = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN);
        b.putShort((short) 0).putShort((short) 1).putShort((short) sizes.length);
        for (int i = 0; i < sizes.length; i++) {
            b.put((byte) sizes[i]).put((byte) sizes[i]).put((byte) 0).put((byte) 0);
            b.putShort((short) 1).putShort((short) 32).putInt(data[i].length).putInt(offset);
            offset += data[i].length;
        }
        for (byte[] d : data) {
            b.put(d);
        }
        Files.write(file, b.array());
    }

    private static byte[] png(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static byte[] bitmap(BufferedImage image) {
        int n = image.getWidth();
        int maskRow = (n + 31) / 32 * 4;
        ByteBuffer b = ByteBuffer.allocate(40 + n * n * 4 + maskRow * n).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(40).putInt(n).putInt(n * 2).putShort((short) 1).putShort((short) 32);
        b.position(40);
        for (int y = n - 1; y >= 0; y--) {
            for (int x = 0; x < n; x++) {
                b.putInt(image.getRGB(x, y));
            }
        }
        return b.array();
    }
}
