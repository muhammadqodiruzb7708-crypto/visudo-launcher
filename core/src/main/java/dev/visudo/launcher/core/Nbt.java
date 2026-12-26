package dev.visudo.launcher.core;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Reads and writes the game's own data format. Compounds are maps, lists are lists, the rest plain values. */
final class Nbt {
    private static final int MAX_DEPTH = 256;
    private static final int MAX_LENGTH = 16 * 1024 * 1024;

    /** Bytes of the plain types 1 to 6. */
    private static final int[] SIZES = {0, 1, 2, 4, 8, 4, 8};

    private Nbt() {
    }

    static Map<String, Object> read(InputStream raw) throws IOException {
        BufferedInputStream in = new BufferedInputStream(raw);
        in.mark(2);
        boolean gzip = in.read() == 0x1f && in.read() == 0x8b;
        in.reset();
        DataInputStream data = new DataInputStream(gzip ? new BufferedInputStream(new GZIPInputStream(in)) : in);
        if (data.readUnsignedByte() != 10) {
            throw new IOException("not an NBT file");
        }
        data.readUTF();
        return compound(data, 0);
    }

    /** Writes the way the game does: compressed, with a nameless compound around everything. */
    static void write(Path file, Map<String, Object> root) throws IOException {
        Files.createDirectories(file.getParent());
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(file)))) {
            out.writeByte(10);
            out.writeUTF("");
            put(out, root);
        }
    }

    /**
     * Copies a file without some entries of its compound "Data". Everything else stays byte for byte as the game wrote it.
     *
     * @return false when there was nothing to leave out
     */
    static boolean strip(Path file, Set<String> names) throws IOException {
        byte[] all;
        try (InputStream in = new GZIPInputStream(Files.newInputStream(file))) {
            all = Http.readAll(in);
        }
        ByteBuffer b = ByteBuffer.wrap(all);
        ByteArrayOutputStream out = new ByteArrayOutputStream(all.length);
        int from = 0;
        boolean found = false;
        try {
            if (b.get() != 10) {
                throw new IOException("not an NBT file");
            }
            word(b);
            for (int type; (type = b.get()) != 0; ) {
                if (!word(b).equals("Data") || type != 10) {
                    skip(b, type, 1);
                    continue;
                }
                for (int start = b.position(), inner; (inner = b.get()) != 0; start = b.position()) {
                    String name = word(b);
                    skip(b, inner, 2);
                    if (names.contains(name)) {
                        out.write(all, from, start - from);
                        from = b.position();
                        found = true;
                    }
                }
            }
        } catch (BufferUnderflowException | IllegalArgumentException e) {
            throw new IOException("damaged NBT file", e);
        }
        if (!found) {
            return false;
        }
        out.write(all, from, all.length - from);
        Path part = file.resolveSibling(file.getFileName() + ".part");
        try (OutputStream to = new GZIPOutputStream(Files.newOutputStream(part))) {
            to.write(out.toByteArray());
        }
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
        return true;
    }

    private static String word(ByteBuffer b) {
        byte[] text = new byte[b.getShort() & 0xffff];
        b.get(text);
        return new String(text, StandardCharsets.UTF_8);
    }

    private static void skip(ByteBuffer b, int type, int depth) throws IOException {
        if (depth > MAX_DEPTH) {
            throw new IOException("NBT is nested too deep");
        }
        switch (type) {
            case 1, 2, 3, 4, 5, 6 -> jump(b, SIZES[type]);
            case 7 -> jump(b, b.getInt());
            case 8 -> jump(b, b.getShort() & 0xffff);
            case 9 -> {
                int item = b.get();
                int n = b.getInt();
                for (int i = 0; i < n && item != 0; i++) {
                    skip(b, item, depth + 1);
                }
            }
            case 10 -> {
                for (int inner; (inner = b.get()) != 0; ) {
                    word(b);
                    skip(b, inner, depth + 1);
                }
            }
            case 11 -> jump(b, 4L * b.getInt());
            case 12 -> jump(b, 8L * b.getInt());
            default -> throw new IOException("unknown NBT type " + type);
        }
    }

    private static void jump(ByteBuffer b, long bytes) throws IOException {
        if (bytes < 0 || bytes > b.remaining()) {
            throw new IOException("damaged NBT file");
        }
        b.position(b.position() + (int) bytes);
    }

    private static int type(Object o) {
        if (o instanceof Byte) {
            return 1;
        } else if (o instanceof Short) {
            return 2;
        } else if (o instanceof Integer) {
            return 3;
        } else if (o instanceof Long) {
            return 4;
        } else if (o instanceof Float) {
            return 5;
        } else if (o instanceof Double) {
            return 6;
        } else if (o instanceof String) {
            return 8;
        } else if (o instanceof List) {
            return 9;
        } else if (o instanceof Map) {
            return 10;
        }
        throw new IllegalArgumentException("not an NBT value: " + o);
    }

    private static void put(DataOutputStream out, Object o) throws IOException {
        switch (type(o)) {
            case 1 -> out.writeByte((Byte) o);
            case 2 -> out.writeShort((Short) o);
            case 3 -> out.writeInt((Integer) o);
            case 4 -> out.writeLong((Long) o);
            case 5 -> out.writeFloat((Float) o);
            case 6 -> out.writeDouble((Double) o);
            case 8 -> out.writeUTF((String) o);
            case 9 -> {
                List<?> list = (List<?>) o;
                out.writeByte(list.isEmpty() ? 0 : type(list.get(0)));
                out.writeInt(list.size());
                for (Object item : list) {
                    put(out, item);
                }
            }
            default -> {
                for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
                    out.writeByte(type(e.getValue()));
                    out.writeUTF((String) e.getKey());
                    put(out, e.getValue());
                }
                out.writeByte(0);
            }
        }
    }

    private static Map<String, Object> compound(DataInput in, int depth) throws IOException {
        if (depth > MAX_DEPTH) {
            throw new IOException("NBT is nested too deep");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        for (int type; (type = in.readUnsignedByte()) != 0; ) {
            String name = in.readUTF();
            out.put(name, value(in, type, depth + 1));
        }
        return out;
    }

    private static Object value(DataInput in, int type, int depth) throws IOException {
        switch (type) {
            case 1: return in.readByte();
            case 2: return in.readShort();
            case 3: return in.readInt();
            case 4: return in.readLong();
            case 5: return in.readFloat();
            case 6: return in.readDouble();
            case 7: {
                byte[] a = new byte[length(in)];
                in.readFully(a);
                return a;
            }
            case 8: return in.readUTF();
            case 9: {
                if (depth > MAX_DEPTH) {
                    throw new IOException("NBT is nested too deep");
                }
                int item = in.readUnsignedByte();
                int n = length(in);
                List<Object> list = new ArrayList<>();
                for (int i = 0; i < n && item != 0; i++) {
                    list.add(value(in, item, depth + 1));
                }
                return list;
            }
            case 10: return compound(in, depth);
            case 11: {
                int n = length(in);
                List<Object> list = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    list.add(in.readInt());
                }
                return list;
            }
            case 12: {
                int n = length(in);
                List<Object> list = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    list.add(in.readLong());
                }
                return list;
            }
            default: throw new IOException("unknown NBT type " + type);
        }
    }

    private static int length(DataInput in) throws IOException {
        int n = in.readInt();
        if (n < 0 || n > MAX_LENGTH) {
            throw new IOException("bad NBT length " + n);
        }
        return n;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> map(Map<String, Object> from, String key) {
        return from.get(key) instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    }

    static String text(Map<String, Object> from, String key, String fallback) {
        return from.get(key) instanceof String s ? s : fallback;
    }

    static long number(Map<String, Object> from, String key, long fallback) {
        return from.get(key) instanceof Number n ? n.longValue() : fallback;
    }
}
