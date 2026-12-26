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
    private final boolean direct;
    private final Arrival arrival = new Arrival();
    private volatile boolean stopped;
    private volatile boolean leaving;

    private ProcessSession(String game, Path log, Process process, boolean direct) {
        this.game = game;
        this.log = log;
        this.process = process;
        this.direct = direct;
    }

    /** How long the game gets to put its files away after the world is saved. */
    private static final long CLOSE_MS = 600;
    private static final int LOOK_MS = 40;
    /** The game writes this in every version when the player goes back to the title screen. */
    private static final String LEFT = "Stopping singleplayer server as player logged out";

    /**
     * @param direct whether the game goes on into a world or a server by itself
     * @param world folder of the world to go into, if the game shall be closed when the player leaves it, or null
     */
    static GameSession start(String game, List<String> command, Path dir, boolean direct, Path world) throws IOException {
        Path log = dir.resolve("visudo-game.log");
        ProcessBuilder b = new ProcessBuilder(command).directory(dir.toFile())
                .redirectErrorStream(true).redirectOutput(log.toFile());
        // Machine-wide Java options would silently override the settings of the game.
        b.environment().keySet().removeAll(List.of("_JAVA_OPTIONS", "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "CLASSPATH"));
        ProcessSession s = new ProcessSession(game, log, b.start(), direct);
        Thread t = new Thread(() -> s.watch(world == null ? null : world.resolve("session.lock")), "world");
        t.setDaemon(true);
        t.start();
        return s;
    }

    /**
     * Reads along in the game's log, and closes the game once the player has left the world, so that they are back in the launcher and not in the game's
     * own menu. The log tells when they leave; that everything is saved shows when the game lets go of the world's lock.
     *
     * @param lock the lock file of the world, or null when the game stays open afterwards
     */
    private void watch(Path lock) {
        try (RandomAccessFile file = new RandomAccessFile(log.toFile(), "r")) {
            StringBuilder line = new StringBuilder();
            byte[] buffer = new byte[8192];
            while (process.isAlive()) {
                int n = file.read(buffer);
                if (n <= 0) {
                    Thread.sleep(arrival.joined() ? LOOK_MS : 150);
                    continue;
                }
                for (int i = 0; i < n; i++) {
                    if (buffer[i] != '\n') {
                        line.append((char) (buffer[i] & 0xff));
                        continue;
                    }
                    arrival.read(line.toString());
                    leaving |= arrival.left();
                    if (lock != null && line.indexOf(LEFT) >= 0) {
                        leaving = true;
                        while (process.isAlive() && !free(lock)) {
                            Thread.sleep(LOOK_MS);
                        }
                        Thread.sleep(CLOSE_MS);
                        stop();
                        return;
                    }
                    line.setLength(0);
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
    public Arrival arrival() {
        return arrival;
    }

    @Override
    public boolean direct() {
        return direct;
    }

    @Override
    public boolean running() {
        return process.isAlive();
    }

    @Override
    public boolean leaving() {
        return leaving;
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
