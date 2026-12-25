package dev.visudo.launcher.core;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** A running game. */
public final class GameSession {
    private static final int LOG_TAIL = 256 * 1024;

    private final String game;
    private final Path log;
    private final Process process;
    private volatile boolean stopped;

    private GameSession(String game, Path log, Process process) {
        this.game = game;
        this.log = log;
        this.process = process;
    }

    static GameSession start(String game, List<String> command, Path dir) throws IOException {
        Path log = dir.resolve("visudo-game.log");
        ProcessBuilder b = new ProcessBuilder(command).directory(dir.toFile())
                .redirectErrorStream(true).redirectOutput(log.toFile());
        // Machine-wide Java options would silently override the settings of the game.
        b.environment().keySet().removeAll(List.of("_JAVA_OPTIONS", "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "CLASSPATH"));
        return new GameSession(game, log, b.start());
    }

    public String game() {
        return game;
    }

    public Path log() {
        return log;
    }

    public boolean running() {
        return process.isAlive();
    }

    public void stop() {
        stopped = true;
        process.destroy();
    }

    /** Null while running and after a normal end; otherwise advice for the player. */
    public String problem() {
        if (process.isAlive() || stopped || process.exitValue() == 0) {
            return null;
        }
        try {
            return CrashAdvice.of(tail());
        } catch (IOException e) {
            return CrashAdvice.of("");
        }
    }

    int exitCode() throws InterruptedException {
        return process.waitFor();
    }

    String tail() throws IOException {
        if (!Files.exists(log)) {
            return "";
        }
        try (RandomAccessFile f = new RandomAccessFile(log.toFile(), "r")) {
            long from = Math.max(0, f.length() - LOG_TAIL);
            byte[] data = new byte[(int) (f.length() - from)];
            f.seek(from);
            f.readFully(data);
            return new String(data, StandardCharsets.UTF_8);
        }
    }
}
