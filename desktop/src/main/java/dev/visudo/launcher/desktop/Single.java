package dev.visudo.launcher.desktop;

import dev.visudo.launcher.core.Os;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.function.Consumer;

/**
 * Only one launcher at a time works on a data folder. The first one waits on this computer's own address; a second one
 * hands it the link it was started with and ends. The way there is in a file only this user can read, so that neither
 * other users nor web pages can send us anything.
 */
final class Single implements AutoCloseable {
    private static final int MOST = 16 * 1024;
    private static final int KEY = 32;
    private static final int PATIENCE_MS = 1500;
    private static final int YES = 'V';

    private final Path file;
    private final ServerSocket door;
    private final byte[] key;

    private Single(Path file, ServerSocket door, byte[] key) {
        this.file = file;
        this.door = door;
        this.key = key;
    }

    /** Null when another launcher is open and has taken the text. */
    static Single start(Path root, String text) {
        Path file = root.resolve("open.txt");
        if (hand(file, text)) {
            return null;
        }
        byte[] key = new byte[KEY];
        new SecureRandom().nextBytes(key);
        try {
            ServerSocket door = new ServerSocket(0, 8, InetAddress.getLoopbackAddress());
            Files.createDirectories(root);
            Files.deleteIfExists(file);
            if (Os.CURRENT.name().equals("windows")) {
                // The folder already belongs to this user alone.
                Files.createFile(file);
            } else {
                Files.createFile(file, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
            }
            Files.writeString(file, door.getLocalPort() + " " + HexFormat.of().formatHex(key));
            return new Single(file, door, key);
        } catch (IOException | RuntimeException e) {
            // Then links open a second window; nothing else is lost.
            return new Single(file, null, key);
        }
    }

    private static boolean hand(Path file, String text) {
        try {
            String[] way = Files.readString(file).trim().split(" ");
            byte[] key = HexFormat.of().parseHex(way[1]);
            try (Socket s = new Socket()) {
                s.setSoTimeout(PATIENCE_MS);
                s.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), Integer.parseInt(way[0])), PATIENCE_MS);
                s.getOutputStream().write(key);
                s.getOutputStream().write(text.getBytes(StandardCharsets.UTF_8));
                s.shutdownOutput();
                return s.getInputStream().read() == YES;
            }
        } catch (IOException | RuntimeException e) {
            // No file, or the launcher that wrote it is gone.
            return false;
        }
    }

    /** Calls back, on another thread, whenever somebody tries to open the launcher again. */
    void listen(Consumer<String> opened) {
        if (door == null) {
            return;
        }
        Thread t = new Thread(() -> {
            while (!door.isClosed()) {
                try (Socket s = door.accept()) {
                    s.setSoTimeout(PATIENCE_MS);
                    InputStream in = s.getInputStream();
                    if (!MessageDigest.isEqual(key, in.readNBytes(KEY))) {
                        continue;
                    }
                    String text = new String(in.readNBytes(MOST), StandardCharsets.UTF_8);
                    s.getOutputStream().write(YES);
                    opened.accept(text.startsWith("visudo://") ? text : "");
                } catch (IOException e) {
                    // Closed, or somebody who does not speak like us.
                }
            }
        }, "single");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void close() {
        try {
            if (door != null) {
                door.close();
                Files.deleteIfExists(file);
            }
        } catch (IOException e) {
            // The next start sees that nobody answers.
        }
    }
}
