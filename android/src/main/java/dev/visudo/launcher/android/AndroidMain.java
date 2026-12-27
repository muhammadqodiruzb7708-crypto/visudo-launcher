package dev.visudo.launcher.android;

import android.app.ActivityManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.database.Cursor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.widget.Toast;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;
import dev.visudo.launcher.core.Launcher;
import dev.visudo.launcher.core.Os;
import dev.visudo.launcher.ui.LauncherApp;
import dev.visudo.launcher.ui.Platform;
import dev.visudo.launcher.ui.Speaker;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.kdt.pojavlaunch.Engine;

/** Start on phones and tablets: the menu. The game opens over it, see {@link PhoneEngine}. */
public final class AndroidMain extends AndroidApplication {
    private static final int PICK = 71;

    private Launcher launcher;
    private LauncherApp app;
    private volatile Consumer<Path> picked;
    /** Without it the phone drops calls to everybody in the network, to save power. */
    private WifiManager.MulticastLock multicast;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Path root = getFilesDir().toPath().resolve("launcher");
        Os os = new Os("android", Os.archOf(Build.SUPPORTED_ABIS[0]), Build.VERSION.RELEASE);
        launcher = new Launcher(root, root.resolve("official"), os, new PhoneEngine(this));

        AndroidApplicationConfiguration c = new AndroidApplicationConfiguration();
        c.depth = 24;
        // Smoothed edges would read a little past each block picture and leave dark specks on the ground.
        c.numSamples = 0;
        c.useImmersiveMode = true;
        c.useAccelerometer = false;
        c.useCompass = false;
        app = new LauncherApp(launcher, new Phone(), -1);
        initialize(app, c);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        if (state == null && (getIntent().getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) {
            receive(getIntent());
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        receive(intent);
    }

    /** A set of mods that a friend has sent: a link that was tapped, or a message handed over to us. */
    private void receive(Intent intent) {
        String text = Intent.ACTION_VIEW.equals(intent.getAction()) ? intent.getDataString()
                : Intent.ACTION_SEND.equals(intent.getAction()) ? intent.getStringExtra(Intent.EXTRA_TEXT) : null;
        if (text != null) {
            app.received(text);
        }
    }

    private final class Phone implements Platform {
        @Override
        public void open(Path path) {
            // The files are private to the app; the log is the only one that is ever shown to somebody.
            runOnUiThread(() -> {
                if (Engine.log().isFile()) {
                    Engine.shareLog(AndroidMain.this);
                } else {
                    Toast.makeText(AndroidMain.this, "Jurnal hali yo'q: avval o'yinni oching", Toast.LENGTH_LONG).show();
                }
            });
        }

        @Override
        public boolean touch() {
            return true;
        }

        @Override
        public void pick(Consumer<Path> done) {
            picked = done;
            Intent ask = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
            runOnUiThread(() -> {
                try {
                    startActivityForResult(ask, PICK);
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(AndroidMain.this, "Bu telefonda fayl tanlash oynasi yo'q", Toast.LENGTH_LONG).show();
                }
            });
        }

        @Override
        public boolean share(String text) {
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
            // We take such messages too, but nobody sends one to themselves.
            Intent choose = Intent.createChooser(send, "Do'stga yuborish")
                    .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, new ComponentName[] {getComponentName()});
            runOnUiThread(() -> startActivity(choose));
            return true;
        }

        @Override
        public Speaker speaker(int rate) {
            return new PhoneSpeaker(rate);
        }

        /** Counts who is playing something long: we are always one of them. */
        @Override
        public boolean playsMusic() {
            int others = -1;
            for (AudioPlaybackConfiguration one : ((AudioManager) getSystemService(AUDIO_SERVICE)).getActivePlaybackConfigurations()) {
                if (one.getAudioAttributes().getUsage() == AudioAttributes.USAGE_MEDIA) {
                    others++;
                }
            }
            return others > 0;
        }

        @Override
        public void lan(boolean listening) {
            if (multicast == null) {
                WifiManager wifi = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
                if (wifi == null) {
                    return;
                }
                multicast = wifi.createMulticastLock("visudo-lan");
                multicast.setReferenceCounted(false);
            }
            if (listening) {
                multicast.acquire();
            } else {
                multicast.release();
            }
        }

        @Override
        public int memoryMb() {
            ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
            ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(info);
            return (int) (info.totalMem >> 20);
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        Consumer<Path> done = picked;
        if (request != PICK || result != RESULT_OK || data == null || data.getData() == null || done == null) {
            return;
        }
        picked = null;
        Uri from = data.getData();
        // The file may lie in the cloud: copying it is no work for the screen's own thread.
        new Thread(() -> {
            try {
                Path copy = copy(from);
                Gdx.app.postRunnable(() -> done.accept(copy));
            } catch (IOException | RuntimeException e) {
                Gdx.app.error("visudo", "picked file", e);
                runOnUiThread(() -> Toast.makeText(this, "Faylni o'qib bo'lmadi", Toast.LENGTH_LONG).show());
            }
        }, "pick").start();
    }

    private Path copy(Uri from) throws IOException {
        String name = "fayl.zip";
        try (Cursor c = getContentResolver().query(from, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && c.getString(0) != null) {
                name = c.getString(0);
            }
        }
        try (InputStream in = getContentResolver().openInputStream(from)) {
            if (in == null) {
                throw new IOException("empty");
            }
            return launcher.receive(name, in);
        }
    }
}
