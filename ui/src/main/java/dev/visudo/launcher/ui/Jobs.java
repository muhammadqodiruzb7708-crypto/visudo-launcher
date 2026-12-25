package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import dev.visudo.launcher.core.LauncherException;
import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javax.net.ssl.SSLException;

/** Runs slow work away from the screen and brings the result back to it. */
final class Jobs {
    private final ExecutorService pool = Executors.newFixedThreadPool(6, r -> {
        Thread t = new Thread(r, "job");
        t.setDaemon(true);
        return t;
    });

    /** Exactly one of the two callbacks runs, on the screen's thread. A cancelled job calls neither. */
    <T> void run(Callable<T> work, Consumer<T> done, Consumer<String> failed) {
        pool.execute(() -> {
            try {
                T result = work.call();
                Gdx.app.postRunnable(() -> done.accept(result));
            } catch (CancellationException e) {
                // The player asked for it.
            } catch (Exception | LinkageError | OutOfMemoryError e) {
                Gdx.app.error("visudo", "job failed", e);
                String message = explain(e);
                Gdx.app.postRunnable(() -> failed.accept(message));
            }
        });
    }

    static String explain(Throwable e) {
        if (e instanceof LauncherException) {
            return e.getMessage();
        }
        if (e instanceof UnknownHostException || e instanceof ConnectException || e instanceof SocketTimeoutException) {
            return "Internetga ulanib bo'lmadi. Tarmoqni tekshirib, qaytadan urinib ko'ring.";
        }
        if (e instanceof SSLException) {
            return "Xavfsiz ulanish o'rnatilmadi. Qurilmaning sana va vaqti to'g'riligini tekshiring.";
        }
        if (e instanceof IOException && String.valueOf(e.getMessage()).contains("No space left")) {
            return "Diskda joy qolmagan.";
        }
        return "Xatolik: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
    }
}
