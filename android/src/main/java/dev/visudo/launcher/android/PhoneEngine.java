package dev.visudo.launcher.android;

import android.app.Activity;
import android.content.Context;
import dev.visudo.launcher.core.Engine;
import dev.visudo.launcher.core.GameSession;
import dev.visudo.launcher.core.LauncherException;
import dev.visudo.launcher.core.Renderer;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.kdt.pojavlaunch.GameStart;

/** Runs the game with Amethyst-Android, in a process of its own. */
final class PhoneEngine implements Engine {
    /** Settings of the first start: a phone is slower than the computers the game's own choices are made for. */
    private static final String FIRST_OPTIONS = """
            renderDistance:5
            simulationDistance:5
            particles:1
            graphicsMode:0
            fancyGraphics:false
            onboardAccessibility:false
            """;

    private final Activity activity;

    PhoneEngine(Activity activity) {
        this.activity = activity;
    }

    @Override
    public String firstOptions() {
        return FIRST_OPTIONS;
    }

    @Override
    public String newest() {
        return "1.21.11";
    }

    @Override
    public String missingJava(int needed) throws LauncherException {
        int java = java(needed);
        return net.kdt.pojavlaunch.Engine.hasJava(java) ? null : net.kdt.pojavlaunch.Engine.javaUrl(java);
    }

    private static int java(int needed) throws LauncherException {
        int java = net.kdt.pojavlaunch.Engine.javaFor(needed);
        if (java == 0) {
            throw new LauncherException("Bu versiyaga Java " + needed + " kerak, telefon uchun u hali yo'q.");
        }
        return java;
    }

    @Override
    public void installJava(int needed, Path archive) throws IOException {
        net.kdt.pojavlaunch.Engine.installJava(net.kdt.pojavlaunch.Engine.javaFor(needed), archive.toFile());
    }

    @Override
    public GameSession start(Start start) throws IOException {
        net.kdt.pojavlaunch.Engine.unpack(activity);
        Path version = net.kdt.pojavlaunch.Engine.versionFile().toPath();
        Files.createDirectories(version.getParent());
        Files.write(version, start.json().getBytes(StandardCharsets.UTF_8));
        if (start.logConfig() != null) {
            Files.copy(start.logConfig(), net.kdt.pojavlaunch.Engine.runDir().toPath().resolve(start.logConfig().getFileName()),
                    StandardCopyOption.REPLACE_EXISTING);
        }
        Files.createDirectories(start.dir());
        Path controls = net.kdt.pojavlaunch.Engine.controls(start.controls().name()).toPath();
        if (!Files.exists(controls)) {
            Files.createDirectories(controls.getParent());
            Files.write(controls, start.controls().json().getBytes(StandardCharsets.UTF_8));
        }
        GameStart game = new GameStart(start.dir().toString(), start.jar().toString(),
                net.kdt.pojavlaunch.Engine.javaFor(start.java()), start.memoryMb(), name(start.renderer()),
                start.endsWithWorld(), start.resolution(), controls.toString(),
                GameCompanion.class.getName(), new GameCompanion.Note(start.title(), start.game(), start.resolution() == 0, start.tunnel()).json(),
                start.arguments().toArray(new String[0]));
        long now = System.currentTimeMillis();
        activity.runOnUiThread(() -> net.kdt.pojavlaunch.Engine.start(activity, game));
        return new Session(activity.getApplicationContext(), start.game(), now);
    }

    private static String name(Renderer renderer) {
        return switch (renderer) {
            case KRYPTON -> net.kdt.pojavlaunch.Engine.KRYPTON;
            case ZINK -> net.kdt.pojavlaunch.Engine.ZINK;
            default -> net.kdt.pojavlaunch.Engine.MOBILE_GLUES;
        };
    }

    private static final class Session implements GameSession {
        /** The game's process appears a moment after it is asked for. */
        private static final long START_MS = 8000;

        private final Context context;
        private final String game;
        private final long started;
        private boolean seen;
        private boolean ended;

        Session(Context context, String game, long started) {
            this.context = context;
            this.game = game;
            this.started = started;
        }

        @Override
        public String game() {
            return game;
        }

        @Override
        public Path log() {
            File log = net.kdt.pojavlaunch.Engine.log();
            return log.toPath();
        }

        @Override
        public synchronized boolean running() {
            if (ended) {
                return false;
            }
            if (net.kdt.pojavlaunch.Engine.running(context)) {
                seen = true;
                return true;
            }
            ended = seen || System.currentTimeMillis() - started > START_MS;
            return !ended;
        }

        @Override
        public void stop() {
            // The player closes the game from its own menu.
        }

        @Override
        public String problem() {
            if (running()) {
                return null;
            }
            String reason = net.kdt.pojavlaunch.Engine.failure(context, started);
            if (reason == null) {
                return null;
            }
            if (reason.equals("low memory")) {
                return "Telefon xotirasi yetmadi. Boshqa ilovalarni yoping yoki eskiroq versiyani tanlang.";
            }
            return GameSession.advice(log()) + " (" + reason + ")";
        }
    }
}
