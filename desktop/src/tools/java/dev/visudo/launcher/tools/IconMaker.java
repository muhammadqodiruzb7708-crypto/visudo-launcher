package dev.visudo.launcher.tools;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Draws the program's icon (a white V on a blue tile) and writes it in every form the builds need. */
public final class IconMaker {
    private static final String[] PICTURE = {
        "dddddddddddddddd",
        "dbbbbbbccbbbbbbd",
        "dbbbbbccccbbbbbd",
        "dbwwwbbccbbwwwbd",
        "dbwwwsbbbbbwwwsd",
        "dbbwwwsbbbwwwssd",
        "dbbwwwsbbbwwwsbd",
        "dcbbwwwsbwwwssbd",
        "dcbbwwwsbwwwsbcd",
        "dbbbbwwwwwwssbbd",
        "dbbbbwwwwwwsbbbd",
        "dbbbbbwwwwssbbbd",
        "dbbbbbbwwssbbbbd",
        "dbbbbbccsscbbbbd",
        "dbbbbbbccbbbbbbd",
        "dddddddddddddddd",
    };

    private IconMaker() {
    }

    public static void main(String[] args) throws IOException {
        Path out = Path.of(args[0]);
        Files.createDirectories(out.resolve("visudo"));
        ImageIO.write(draw(256, 0), "png", out.resolve("visudo/icon.png").toFile());
        ico(out.resolve("icon.ico"));
    }

    static BufferedImage draw(int size, int margin) {
        BufferedImage grid = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                grid.setRGB(x, y, switch (PICTURE[y].charAt(x)) {
                    case 'd' -> 0xff123a75;
                    case 'c' -> 0xff35c4bf;
                    case 'w' -> 0xfff6f2e6;
                    case 's' -> 0xff0e2c5c;
                    default -> 0xff1f63b8;
                });
            }
        }
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.drawImage(grid, margin, margin, size - 2 * margin, size - 2 * margin, null);
        g.dispose();
        return image;
    }

    /** Small sizes as plain pixels, the large one as PNG: the form every Windows version reads. */
    private static void ico(Path file) throws IOException {
        int[] sizes = {16, 32, 48, 256};
        byte[][] data = new byte[sizes.length][];
        for (int i = 0; i < sizes.length; i++) {
            data[i] = sizes[i] == 256 ? png(draw(256, 0)) : bitmap(draw(sizes[i], 0));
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
