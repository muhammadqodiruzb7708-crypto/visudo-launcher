package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.Base64;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.JavaLayerException;
import javazoom.jl.decoder.MP3Decoder;
import javazoom.jl.decoder.OutputBuffer;

/**
 * Plays {@link Ambience} on a thread of its own. Everything, Patrick's voice too, goes through one single speaker: a
 * second one beside it made phones silence the first. It is only kept open while there is something to hear.
 */
final class Sound {
    private static final int FRAMES = 512;
    private static final float IN_SECONDS = 1.2f;
    private static final float OUT_SECONDS = 0.35f;
    /** How long to wait before a speaker that failed is tried again. */
    private static final long AGAIN_MS = 1500;
    private static final long ASK_MS = 3000;
    private static final String VOICE = "visudo/patrick.mp3.base64";

    private final Platform platform;
    final Ambience ambience = new Ambience(System.nanoTime());
    private float wanted;
    private boolean over;

    Sound(Platform platform) {
        this.platform = platform;
        Thread t = new Thread(this::play, "sound");
        t.setDaemon(true);
        t.start();
    }

    /** @param loud 0..1; 0 fades out and lets go of the speaker */
    synchronized void loud(float loud) {
        if (loud != wanted) {
            if (wanted <= 0) {
                ambience.forget();
            }
            wanted = loud;
            notifyAll();
        }
    }

    synchronized void dispose() {
        over = true;
        notifyAll();
    }

    private synchronized float wanted() {
        return over ? 0 : wanted;
    }

    /** False when it is all over. */
    private synchronized boolean waitForWork() throws InterruptedException {
        while (!over && wanted <= 0) {
            wait();
        }
        return !over;
    }

    private void play() {
        try {
            ambience.voice(voice());
            while (waitForWork()) {
                boolean fine = false;
                try {
                    Speaker speaker = platform.speaker(Ambience.RATE);
                    try {
                        fine = play(speaker);
                    } finally {
                        speaker.close();
                    }
                } catch (RuntimeException e) {
                    Gdx.app.error("visudo", "sound", e);
                }
                if (!fine) {
                    // Other headphones, a call, a sleeping phone: the next speaker may work again.
                    Thread.sleep(AGAIN_MS);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Until nobody wants to hear it any more; false when the speaker is gone. */
    private boolean play(Speaker speaker) throws InterruptedException {
        float[] piece = new float[FRAMES * 2];
        short[] numbers = new short[FRAMES * 2];
        float loud = 0;
        long start = System.nanoTime();
        long played = 0;
        long ask = 0;
        while (true) {
            float to = wanted();
            if (to <= 0 && loud <= 0) {
                return true;
            }
            long now = (System.nanoTime() - start) / 1_000_000;
            if (now >= ask) {
                // The player's own music comes first; ours steps back, but it is never simply gone.
                ambience.aside(platform.playsMusic());
                ask = now + ASK_MS;
            }
            ambience.render(piece);
            for (int i = 0; i < piece.length; i += 2) {
                loud = loud < to ? Math.min(to, loud + 1 / (IN_SECONDS * Ambience.RATE)) : Math.max(to, loud - 1 / (OUT_SECONDS * Ambience.RATE));
                numbers[i] = number(piece[i] * loud);
                numbers[i + 1] = number(piece[i + 1] * loud);
            }
            if (!speaker.play(numbers)) {
                return false;
            }
            // Without a real speaker nothing holds us back, and the thread would run as fast as it can.
            played += FRAMES;
            long early = played * 1000 / Ambience.RATE - (System.nanoTime() - start) / 1_000_000;
            if (early > 1000) {
                Thread.sleep(early - 500);
            }
        }
    }

    private static short number(float value) {
        return (short) (Math.max(-1, Math.min(1, value)) * 32767);
    }

    /** Patrick's voice as plain numbers, or null when it cannot be read. */
    private static float[] voice() {
        try {
            Bitstream in = new Bitstream(new ByteArrayInputStream(Base64.getMimeDecoder().decode(Gdx.files.classpath(VOICE).readBytes())));
            MP3Decoder decoder = new MP3Decoder();
            OutputBuffer bytes = null;
            float[] all = new float[Ambience.RATE * 3];
            int size = 0;
            float before = 0;
            for (Header h = in.readFrame(); h != null; h = in.readFrame()) {
                int channels = h.mode() == Header.SINGLE_CHANNEL ? 1 : 2;
                if (bytes == null) {
                    // The decoder keeps the first one it is given.
                    bytes = new OutputBuffer(channels, false);
                    decoder.setOutputBuffer(bytes);
                }
                decoder.decodeFrame(h, in);
                int length = bytes.reset();
                byte[] b = bytes.getBuffer();
                int times = Math.max(1, Ambience.RATE / h.frequency());
                for (int i = 0; i + 1 < length; i += 2 * channels) {
                    float value = (short) (b[i] & 255 | b[i + 1] << 8) / 32768f;
                    for (int k = 1; k <= times && size < all.length; k++) {
                        all[size++] = before + (value - before) * k / times;
                    }
                    before = value;
                }
                in.closeFrame();
            }
            return Arrays.copyOf(all, size);
        } catch (JavaLayerException | RuntimeException e) {
            Gdx.app.error("visudo", "voice", e);
            return null;
        }
    }
}
