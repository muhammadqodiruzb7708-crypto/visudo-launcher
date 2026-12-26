package dev.visudo.launcher.core;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

/** A game running as a program of its own, on a computer. */
final class ProcessSession implements GameSession {
    private final String game;
    private final Path log;
    private final Process process;
    private volatile boolean stopped;

    private ProcessSession(String game, Path log, Process process) {
        this.game = game;
        this.log = log;
        this.process = process;
    }

    /** How long the game gets to put its files away after the world is saved. */
    private static final long CLOSE_MS = 1000;
    /** The game writes this in every version when the player goes back to the title screen. */
    private static final String LEFT = "Stopping singleplayer server as player logged out";

    /** @param world folder of the world to go into, if the game shall be closed when the player leaves it, or null */
    static GameSession start(String game, List<String> command, Path dir, Path world) throws IOException {
        Path log = dir.resolve("visudo-game.log");
        ProcessBuilder b = new ProcessBuilder(command).directory(dir.toFile())
                .redirectErrorStream(true).redirectOutput(log.toFile());
        // Machine-wide Java options would silently override the settings of the game.
        b.environment().keySet().removeAll(List.of("_JAVA_OPTIONS", "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "CLASSPATH"));
        ProcessSession s = new ProcessSession(game, log, b.start());
        if (world != null) {
            Thread t = new Thread(() -> s.watch(world.resolve("session.lock")), "world");
            t.setDaemon(true);
            t.start();
        }
        return s;
    }

    /**
     * Closes the game once the player has left the world, so that they are back in the launcher and not in the game's
     * own menu. The log tells when they leave; that everything is saved shows when the game lets go of the world's lock.
     */
    private void watch(Path lock) {
        try (RandomAccessFile file = new RandomAccessFile(log.toFile(), "r")) {
            StringBuilder line = new StringBuilder();
            byte[] buffer = new byte[8192];
            while (process.isAlive()) {
                int n = file.read(buffer);
                if (n <= 0) {
                    Thread.sleep(200);
                    continue;
                }
                for (int i = 0; i < n; i++) {
                    if (buffer[i] != '\n') {
                        line.append((char) (buffer[i] & 0xff));
                    } else if (line.indexOf(LEFT) >= 0) {
                        while (process.isAlive() && !free(lock)) {
                            Thread.sleep(300);
                        }
                        Thread.sleep(CLOSE_MS);
                        stop();
                        return;
                    } else {
                        line.setLength(0);
                    }
                }
            }
        } catch (IOException e) {
            // The player then closes the game from its own menu.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static boolean free(Path lock) throws IOException {
        try (FileChannel c = FileChannel.open(lock, StandardOpenOption.WRITE); FileLock l = c.tryLock()) {
            return l != null;
        }
    }

    @Override
    public String game() {
        return game;
    }

    @Override
    public Path log() {
        return log;
    }

    @Override
    public boolean running() {
        return process.isAlive();
    }

    @Override
    public void stop() {
        stopped = true;
        process.destroy();
    }

    @Override
    public String problem() {
        return process.isAlive() || stopped || process.exitValue() == 0 ? null : CrashAdvice.of(log);
    }
}
