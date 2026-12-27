package dev.visudo.launcher.android;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import dev.visudo.launcher.ui.Speaker;

/** The phone's speaker. Unlike libGDX's own it notices when the phone has taken it away, and never waits for ever. */
final class PhoneSpeaker implements Speaker {
    /** Longer than any phone needs to empty the buffer. */
    private static final long STUCK_MS = 2000;
    private static final int BUFFER_MS = 120;

    private final AudioTrack track;

    PhoneSpeaker(int rate) {
        int frame = 4;
        int size = Math.max(rate * frame * BUFFER_MS / 1000,
                AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT));
        track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setBufferSizeInBytes(size)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build();
        track.play();
    }

    @Override
    public boolean play(short[] samples) throws InterruptedException {
        int at = 0;
        long moved = System.nanoTime();
        while (at < samples.length) {
            int done = track.write(samples, at, samples.length - at, AudioTrack.WRITE_NON_BLOCKING);
            if (done < 0) {
                return false;
            }
            at += done;
            if (done > 0) {
                moved = System.nanoTime();
            } else if ((System.nanoTime() - moved) / 1_000_000 > STUCK_MS) {
                return false;
            } else {
                Thread.sleep(5);
            }
        }
        return true;
    }

    @Override
    public void close() {
        track.release();
    }
}
