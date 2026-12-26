package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import dev.visudo.launcher.core.Look;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

/**
 * Plays {@link Ambience} on a thread of its own. Everything, the animals' voices too, goes through one single speaker: a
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

    /**
     * The cry of an animal: the player's own recording, else the one it was born with.
     *
     * @param own may be null or missing
     */
    void pet(Look.Pet pet, Path own) {
        Thread t = new Thread(() -> {
            float[] cry = null;
            try {
                if (own != null && Files.isRegularFile(own)) {
                    cry = Clip.read(Files.readAllBytes(own));
                }
            } catch (IOException e) {
                Gdx.app.error("visudo", "own voice", e);
            }
            try {
                if (cry == null) {
                    cry = pet == Look.Pet.RABBIT ? Clip.read(Base64.getMimeDecoder().decode(Gdx.files.classpath(VOICE).readBytes())) : Voices.of(pet);
                }
            } catch (IOException | RuntimeException e) {
                Gdx.app.error("visudo", "voice", e);
            }
            ambience.voice(cry);
        }, "voice");
        t.setDaemon(true);
        t.start();
    }
}
