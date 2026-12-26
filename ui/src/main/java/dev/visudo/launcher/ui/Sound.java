package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.AudioDevice;

/** Plays {@link Ambience} on a thread of its own. The speaker is only kept open while there is something to hear. */
final class Sound {
    private static final int FRAMES = 1024;
    private static final float IN_SECONDS = 2.5f;
    private static final float OUT_SECONDS = 0.5f;
    /** The player's own music may be over by then. */
    private static final long ASK_AGAIN_MS = 3000;

    private final Platform platform;
    private final Ambience ambience = new Ambience(System.nanoTime());
    private float wanted;
    private boolean over;

    Sound(Platform platform) {
        this.platform = platform;
        Thread t = new Thread(this::play, "sound");
        t.setDaemon(true);
        t.start();
    }

    void mood(boolean space, float dive) {
        ambience.mood(space, dive);
    }

    /** @param loud 0..1; 0 fades out and lets go of the speaker */
    synchronized void loud(float loud) {
        if (loud != wanted) {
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
        while (!over) {
            if (wanted <= 0) {
                wait();
            } else if (platform.playsMusic()) {
                wait(ASK_AGAIN_MS);
            } else {
                return true;
            }
        }
        return false;
    }

    private void play() {
        try {
            while (waitForWork()) {
                AudioDevice device = Gdx.audio.newAudioDevice(Ambience.RATE, false);
                try {
                    play(device);
                } finally {
                    device.dispose();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            // A menu without sound is still a menu.
            Gdx.app.error("visudo", "sound", e);
        }
    }

    private void play(AudioDevice device) throws InterruptedException {
        float[] piece = new float[FRAMES * 2];
        float loud = 0;
        long start = System.nanoTime();
        long played = 0;
        while (true) {
            float to = wanted();
            if (to <= 0 && loud <= 0) {
                return;
            }
            ambience.render(piece);
            for (int i = 0; i < FRAMES; i++) {
                loud = loud < to ? Math.min(to, loud + 1 / (IN_SECONDS * Ambience.RATE)) : Math.max(to, loud - 1 / (OUT_SECONDS * Ambience.RATE));
                piece[2 * i] *= loud;
                piece[2 * i + 1] *= loud;
            }
            device.writeSamples(piece, 0, piece.length);
            // Without a speaker nothing holds us back, and the thread would run as fast as it can.
            played += FRAMES;
            long early = played * 1000 / Ambience.RATE - (System.nanoTime() - start) / 1_000_000;
            if (early > 1000) {
                Thread.sleep(early - 500);
            }
        }
    }
}
