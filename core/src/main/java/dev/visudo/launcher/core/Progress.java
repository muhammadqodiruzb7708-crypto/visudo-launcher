package dev.visudo.launcher.core;

import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicLong;

/** State of a running job. Written by worker threads, read by the screen every frame. */
public final class Progress {
    private volatile boolean starting;
    private volatile String stage = "";
    private volatile long total;
    private final AtomicLong done = new AtomicLong();
    private volatile boolean cancelled;

    public void stage(String text, long totalBytes) {
        done.set(0);
        total = totalBytes;
        stage = text;
    }

    public void stage(String text) {
        stage(text, 0);
    }

    public void add(long bytes) {
        done.addAndGet(bytes);
    }

    public String stage() {
        return stage;
    }

    public long done() {
        return done.get();
    }

    public long total() {
        return total;
    }

    /** 0..1, or -1 when the size of the work is not known. */
    public float fraction() {
        long all = total;
        return all <= 0 ? -1 : Math.min(1f, (float) done.get() / all);
    }

    /** Everything is there; only the game itself still has to open. */
    void starting() {
        starting = true;
    }

    public boolean isStarting() {
        return starting;
    }

    public void cancel() {
        cancelled = true;
    }

    public boolean cancelled() {
        return cancelled;
    }

    public void check() {
        if (cancelled) {
            throw new CancellationException("cancelled");
        }
    }
}
