package dev.visudo.launcher.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * The files of a shared world, cut into pieces that are named after their contents. The game changes a few places in
 * large files, so only the pieces that are really new have to travel.
 */
final class RoomFiles {
    /** @param pieces SHA-256 of every piece, in order */
    record Item(String path, long size, List<String> pieces) {
    }

    interface Fetch {
        byte[] piece(String hash) throws IOException, LauncherException;
    }

    static final int PIECE = 1 << 20;
    /** The same rule as on the server: what the game itself writes into a world. No data packs, they would run commands here. */
    private static final Pattern PATH = Pattern.compile("(?!datapacks/)(?:[A-Za-z0-9_-][A-Za-z0-9._-]{0,80}/){0,8}"
            + "[A-Za-z0-9_-][A-Za-z0-9._-]{0,80}\\.(?:dat|mca|mcc|json|png|nbt)");

    private RoomFiles() {
    }

    static boolean allowed(String path) {
        return PATH.matcher(path).matches();
    }

    /** Lists the world as it is on this device. */
    static List<Item> scan(Path world, Progress progress) throws IOException {
        List<Item> out = new ArrayList<>();
        for (Map.Entry<String, Path> e : files(world).entrySet()) {
            progress.check();
            out.add(new Item(e.getKey(), Files.size(e.getValue()), hashes(e.getValue())));
        }
        return out;
    }

    private static Map<String, Path> files(Path world) throws IOException {
        Map<String, Path> out = new HashMap<>();
        if (!Files.isDirectory(world)) {
            return out;
        }
        Files.walkFileTree(world, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                String path = world.relativize(file).toString().replace('\\', '/');
                if (attrs.isRegularFile() && allowed(path)) {
                    out.put(path, file);
                }
                return FileVisitResult.CONTINUE;
            }
        });
        return out;
    }

    private static List<String> hashes(Path file) throws IOException {
        List<String> out = new ArrayList<>();
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buffer = new byte[PIECE];
            for (int n; (n = fill(in, buffer)) > 0; ) {
                out.add(hash(buffer, n));
            }
        }
        return out;
    }

    private static int fill(InputStream in, byte[] buffer) throws IOException {
        int n = 0;
        for (int more; n < buffer.length && (more = in.read(buffer, n, buffer.length - n)) > 0; ) {
            n += more;
        }
        return n;
    }

    /** One piece of a file on this device, packed for the way. */
    static byte[] packed(Path world, Item item, int number) throws IOException {
        byte[] buffer = new byte[PIECE];
        int n;
        try (InputStream in = Files.newInputStream(FileTools.inside(world, item.path()))) {
            long skip = (long) number * PIECE;
            while (skip > 0) {
                long done = in.skip(skip);
                if (done <= 0) {
                    throw new IOException("the world changed while it was being sent");
                }
                skip -= done;
            }
            n = fill(in, buffer);
        }
        if (!hash(buffer, n).equals(item.pieces().get(number))) {
            throw new IOException("the world changed while it was being sent");
        }
        Deflater deflater = new Deflater(6, true);
        try {
            deflater.setInput(buffer, 0, n);
            deflater.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream(n / 2 + 64);
            byte[] part = new byte[64 * 1024];
            while (!deflater.finished()) {
                out.write(part, 0, deflater.deflate(part));
            }
            return out.toByteArray();
        } finally {
            deflater.end();
        }
    }

    /** Unpacks a piece and makes sure that it is the one that was asked for. */
    private static byte[] unpacked(byte[] data, String hash) throws IOException {
        Inflater inflater = new Inflater(true);
        try {
            byte[] buffer = new byte[PIECE];
            // Without a header the last bytes need one more to be read.
            byte[] input = java.util.Arrays.copyOf(data, data.length + 1);
            inflater.setInput(input);
            int n = 0;
            while (!inflater.finished() && n < PIECE) {
                int more = inflater.inflate(buffer, n, PIECE - n);
                if (more == 0) {
                    break;
                }
                n += more;
            }
            byte[] piece = n == PIECE ? buffer : java.util.Arrays.copyOf(buffer, n);
            if (!hash(piece, n).equals(hash)) {
                throw new IOException("a piece of the world is damaged");
            }
            return piece;
        } catch (DataFormatException e) {
            throw new IOException("a piece of the world is damaged", e);
        } finally {
            inflater.end();
        }
    }

    /** Makes the folder equal to the list. What is here already does not travel again. */
    static void bring(Path world, List<Item> wanted, Fetch fetch, Progress progress) throws IOException, LauncherException {
        Map<String, Path> here = files(world);
        Set<String> names = new HashSet<>();
        for (Item item : wanted) {
            if (!allowed(item.path()) || item.size() < 0 || item.pieces().size() != (item.size() + PIECE - 1) / PIECE) {
                throw new IOException("bad file in the list: " + item.path());
            }
            names.add(item.path());
        }
        for (Map.Entry<String, Path> e : here.entrySet()) {
            if (!names.contains(e.getKey())) {
                Files.delete(e.getValue());
            }
        }
        long all = wanted.stream().mapToLong(Item::size).sum();
        progress.stage("Xona olami yuklanmoqda", all);
        for (Item item : wanted) {
            progress.check();
            Path file = FileTools.inside(world, item.path());
            Path old = here.get(item.path());
            List<String> own = old == null ? List.of() : hashes(old);
            if (old != null && own.equals(item.pieces()) && Files.size(old) == item.size()) {
                progress.add(item.size());
                continue;
            }
            Files.createDirectories(file.getParent());
            Path part = file.resolveSibling(file.getFileName() + ".part");
            try {
                try (OutputStream out = Files.newOutputStream(part)) {
                    for (int i = 0; i < item.pieces().size(); i++) {
                        progress.check();
                        String hash = item.pieces().get(i);
                        byte[] piece = i < own.size() && own.get(i).equals(hash) ? raw(old, i) : unpacked(fetch.piece(hash), hash);
                        out.write(piece);
                        progress.add(piece.length);
                    }
                }
                if (Files.size(part) != item.size()) {
                    throw new IOException("a file of the world has the wrong size: " + item.path());
                }
                Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(part);
            }
        }
    }

    private static byte[] raw(Path file, int number) throws IOException {
        try (FileChannel in = FileChannel.open(file, StandardOpenOption.READ)) {
            in.position((long) number * PIECE);
            java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate((int) Math.min(PIECE, in.size() - in.position()));
            while (b.hasRemaining() && in.read(b) >= 0) {
                // Goes on until it is full.
            }
            return b.array();
        }
    }

    /** True while a game, also one that outlived the launcher, has this world open. */
    static boolean inUse(Path world) throws IOException {
        Path file = world.resolve("session.lock");
        if (!Files.isRegularFile(file)) {
            return false;
        }
        try (FileChannel c = FileChannel.open(file, StandardOpenOption.WRITE); FileLock lock = c.tryLock()) {
            return lock == null;
        } catch (OverlappingFileLockException e) {
            return true;
        }
    }

    static String hash(byte[] data, int length) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        digest.update(data, 0, length);
        return Http.hex(digest.digest());
    }
}
