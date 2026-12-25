package dev.visudo.launcher.core;

import java.io.IOException;
import java.nio.file.Path;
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

    static GameSession start(String game, List<String> command, Path dir) throws IOException {
        Path log = dir.resolve("visudo-game.log");
        ProcessBuilder b = new ProcessBuilder(command).directory(dir.toFile())
                .redirectErrorStream(true).redirectOutput(log.toFile());
        // Machine-wide Java options would silently override the settings of the game.
        b.environment().keySet().removeAll(List.of("_JAVA_OPTIONS", "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "CLASSPATH"));
        return new ProcessSession(game, log, b.start());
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
