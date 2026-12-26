package dev.visudo.launcher.core;

import java.io.BufferedInputStream;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Reads and writes the game's own data format. Compounds are maps, lists are lists, the rest plain values. */
final class Nbt {
    private static final int MAX_DEPTH = 256;
    private static final int MAX_LENGTH = 16 * 1024 * 1024;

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
