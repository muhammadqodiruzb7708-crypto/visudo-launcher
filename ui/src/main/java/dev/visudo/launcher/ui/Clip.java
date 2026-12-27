package dev.visudo.launcher.ui;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.JavaLayerException;
import javazoom.jl.decoder.MP3Decoder;
import javazoom.jl.decoder.OutputBuffer;

/** A short recording as plain numbers, one channel, in the rate {@link Ambience} plays: from an mp3 or a wav file. */
final class Clip {
    static final float MOST_SECONDS = 4;

    private Clip() {
    }

    static float[] read(byte[] file) throws IOException {
        try {
            float[] all = file.length > 12 && file[0] == 'R' && file[1] == 'I' && file[2] == 'F' && file[3] == 'F' ? wav(file) : mp3(file);
            if (all.length == 0) {
                throw new IOException("no sound in this file");
            }
            return level(all);
        } catch (JavaLayerException | RuntimeException e) {
            throw new IOException("not a sound", e);
        }
    }

    private static float[] mp3(byte[] file) throws JavaLayerException {
        Bitstream in = new Bitstream(new ByteArrayInputStream(file));
        MP3Decoder decoder = new MP3Decoder();
        OutputBuffer bytes = null;
        float[] all = new float[(int) (48000 * MOST_SECONDS)];
        int size = 0;
        int rate = 0;
        for (Header h = in.readFrame(); h != null && (rate == 0 || size < rate * MOST_SECONDS); h = in.readFrame()) {
            int channels = h.mode() == Header.SINGLE_CHANNEL ? 1 : 2;
            if (bytes == null) {
                // The decoder keeps the first one it is given.
                bytes = new OutputBuffer(channels, false);
                decoder.setOutputBuffer(bytes);
                rate = h.frequency();
            }
            decoder.decodeFrame(h, in);
            int length = bytes.reset();
            byte[] b = bytes.getBuffer();
            for (int i = 0; i + 1 < length && size < all.length; i += 2 * channels) {
                all[size++] = (short) (b[i] & 255 | b[i + 1] << 8) / 32768f;
            }
            in.closeFrame();
        }
        return rate == 0 ? new float[0] : rate(all, size, rate);
    }

    private static float[] wav(byte[] b) throws IOException {
        int channels = 0;
        int rate = 0;
        for (int at = 12; at + 8 <= b.length; ) {
            int size = number(b, at + 4, 4);
            String name = new String(b, at, 4, java.nio.charset.StandardCharsets.US_ASCII);
            int from = at + 8;
            if (name.equals("fmt ")) {
                int form = number(b, from, 2);
                channels = number(b, from + 2, 2);
                rate = number(b, from + 4, 4);
                if (form != 1 && form != 0xfffe || number(b, from + 14, 2) != 16 || channels < 1 || channels > 8 || rate < 4000 || rate > 192000) {
                    throw new IOException("only 16 bit wav files");
                }
            } else if (name.equals("data") && rate > 0) {
                int frames = (int) Math.min(Math.min(size < 0 ? b.length : size, b.length - from) / (2L * channels), (long) (rate * MOST_SECONDS));
                float[] all = new float[frames];
                for (int i = 0; i < frames; i++) {
                    all[i] = (short) number(b, from + i * 2 * channels, 2) / 32768f;
                }
                return rate(all, frames, rate);
            }
            if (size < 0) {
                break;
            }
            at = from + size + (size & 1);
        }
        return new float[0];
    }

    private static int number(byte[] b, int at, int length) {
        int n = 0;
        for (int i = 0; i < length; i++) {
            n |= (b[at + i] & 255) << 8 * i;
        }
        return n;
    }

    private static float[] rate(float[] from, int size, int rate) {
        int length = (int) Math.min((long) size * Ambience.RATE / rate, (long) (Ambience.RATE * MOST_SECONDS));
        float[] to = new float[length];
        for (int i = 0; i < length; i++) {
            double at = (double) i * rate / Ambience.RATE;
            int k = (int) at;
            float next = k + 1 < size ? from[k + 1] : 0;
            to[i] = from[k] + (next - from[k]) * (float) (at - k);
        }
        return to;
    }

    /** Cuts the silence off and brings every recording to about the same loudness. */
    static float[] level(float[] all) {
        float peak = 0;
        for (float v : all) {
            peak = Math.max(peak, Math.abs(v));
        }
        if (peak < 0.001f) {
            return new float[0];
        }
        int from = 0;
        while (from < all.length && Math.abs(all[from]) < peak * 0.02f) {
            from++;
        }
        int to = all.length;
        while (to > from && Math.abs(all[to - 1]) < peak * 0.01f) {
            to--;
        }
        float[] out = Arrays.copyOfRange(all, from, to);
        int fade = Math.min(out.length, Ambience.RATE / 50);
        for (int i = 0; i < out.length; i++) {
            out[i] *= 0.85f / peak * Math.min(1, (out.length - i) / (float) fade);
        }
        return out;
    }
}
