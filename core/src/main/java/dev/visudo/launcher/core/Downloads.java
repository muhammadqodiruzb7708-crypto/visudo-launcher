package dev.visudo.launcher.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Fetches many files at once and skips the ones that are already there. */
final class Downloads {
    private static final int THREADS = 12;

    record Item(String url, Path target, String sha1, long size) {
        /** Name and size are enough here: the hash was checked when the file was downloaded. */
        boolean present() throws IOException {
            return Files.isRegularFile(target) && (size <= 0 || Files.size(target) == size);
        }
    }

    private Downloads() {
    }

    static void run(String stage, Collection<Item> items, Progress progress) throws IOException {
        Map<Path, Item> missing = new LinkedHashMap<>();
        long bytes = 0;
        for (Item item : items) {
            if (!item.present() && missing.put(item.target(), item) == null) {
                bytes += Math.max(0, item.size());
            }
        }
        if (missing.isEmpty()) {
            return;
        }
        progress.stage(stage, bytes);
        ExecutorService pool = Executors.newFixedThreadPool(THREADS, r -> {
            Thread t = new Thread(r, "download");
            t.setDaemon(true);
            return t;
        });
        try {
            List<Future<?>> running = new ArrayList<>();
            for (Item item : missing.values()) {
                running.add(pool.submit(() -> {
                    progress.check();
                    Http.download(item.url(), item.target(), item.sha1(), progress);
                    return null;
                }));
            }
            for (Future<?> f : running) {
                f.get();
            }
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof CancellationException c) {
                throw c;
            }
            throw cause instanceof IOException io ? io : new IOException(cause);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
        } finally {
            pool.shutdownNow();
        }
    }
}
