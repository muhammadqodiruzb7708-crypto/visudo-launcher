package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.AudioDevice;

/** Where the sound goes: 16 bit numbers, left and right in turn. */
public interface Speaker {
    /** Waits until there is room for them. False when this speaker is gone, for example with the headphones it belonged to. */
    boolean play(short[] samples) throws InterruptedException;

    void close();

    /** The way libGDX plays sounds. */
    static Speaker usual(int rate) {
        AudioDevice device = Gdx.audio.newAudioDevice(rate, false);
        return new Speaker() {
            @Override
            public boolean play(short[] samples) {
                device.writeSamples(samples, 0, samples.length);
                return true;
            }

            @Override
            public void close() {
                device.dispose();
            }
        };
    }
}
