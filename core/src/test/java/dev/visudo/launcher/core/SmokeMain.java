package dev.visudo.launcher.core;

import java.nio.file.Path;

/** Starts the real game in demo mode and leaves it running. Not a unit test: run it with "gradle :core:smoke". */
public final class SmokeMain {
    private SmokeMain() {
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[1]);
        Launcher launcher = new Launcher(root, root.resolve("official"), Os.CURRENT, null);
        String version = args[0].equals("latest") ? launcher.versions().latestRelease() : args[0];
        Progress progress = new Progress();
        Thread watch = new Thread(() -> {
            String last = "";
            while (true) {
                String now = progress.stage();
                if (!now.equals(last)) {
                    System.out.println(now + " (" + progress.total() / 1024 / 1024 + " MB)");
                    last = now;
                }
                try {
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });
        watch.setDaemon(true);
        watch.start();
        long start = System.currentTimeMillis();
        GameSession session = launcher.play(version, progress);
        System.out.println("started " + version + " after " + (System.currentTimeMillis() - start) + " ms, log " + session.log());
        while (session.running()) {
            Thread.sleep(500);
        }
        System.out.println("ended, advice: " + session.problem());
    }
}
