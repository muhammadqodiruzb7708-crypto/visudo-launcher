package dev.visudo.launcher.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Keeps the signed-in account between starts. */
public final class Accounts {
    /** Where the browser comes back to on a phone: this address opens our app. */
    static final String APP = "visudo://login";

    private final Path file;
    /** Kept in a file because a phone may close the launcher while its browser is in front. */
    private final Path waiting;
    private final boolean app;
    private volatile MicrosoftLogin login = new MicrosoftLogin("");
    private volatile boolean enabled;
    private volatile Account current;

    /** @param app true where the browser can hand the answer to our app; else it is caught on this computer */
    Accounts(Path dir, boolean app) {
        this.file = dir.resolve("account.json");
        this.waiting = dir.resolve("login.json");
        this.app = app;
        Account saved = Json.load(file, Account.class, null);
        this.current = saved == null || saved.uuid() == null || saved.refreshToken() == null ? null : saved;
    }

    void use(String clientId) {
        use(new MicrosoftLogin(clientId), !clientId.isEmpty());
    }

    void use(MicrosoftLogin with, boolean on) {
        login = with;
        enabled = on;
    }

    /** False when there is no Microsoft application id, so nobody can sign in. */
    public boolean enabled() {
        return enabled;
    }

    public Account current() {
        return current;
    }

    // --- straight on Microsoft's page ---

    /** Microsoft's own sign-in page. Open it in the browser and then wait with {@link #await}. */
    public MicrosoftLogin.Page page() throws IOException {
        MicrosoftLogin.Page page = login.page(app ? APP : null);
        FileTools.writePrivate(waiting, Json.GSON.toJson(page.question()));
        return page;
    }

    /** On a computer: waits until the browser comes back. On a phone the app is called with {@link #returned} instead. */
    public Account await(MicrosoftLogin.Page page, Progress progress) throws IOException, LauncherException {
        return returned(page.answer(progress));
    }

    public static boolean isAnswer(String address) {
        return address != null && address.startsWith(APP);
    }

    /** The browser is back with an answer: signs in with it. */
    public Account returned(String address) throws IOException, LauncherException {
        MicrosoftLogin.Question question = Json.load(waiting, MicrosoftLogin.Question.class, null);
        Files.deleteIfExists(waiting);
        return keep(login.finish(question, address));
    }

    // --- with a code, for a page on another device ---

    public MicrosoftLogin.Code begin() throws IOException, LauncherException {
        return login.begin();
    }

    public Account finish(MicrosoftLogin.Code code, Progress progress) throws IOException, LauncherException {
        return keep(login.finish(code, progress));
    }

    public void signOut() throws IOException {
        current = null;
        Files.deleteIfExists(file);
    }

    /** The account with a working token. Without internet the last checked account is used: single player still works. */
    Account ready() throws IOException, LauncherException {
        Account a = current;
        if (a == null) {
            throw new LauncherException("Avval Microsoft akkauntingiz bilan kiring.");
        }
        if (a.fresh()) {
            return a;
        }
        try {
            return keep(login.refresh(a));
        } catch (IOException e) {
            return a;
        }
    }

    private Account keep(Account a) throws IOException {
        // The file holds tokens: it is created empty and private before anything is written into it.
        Files.createDirectories(file.getParent());
        FileTools.writePrivate(file, Json.GSON.toJson(a));
        current = a;
        return a;
    }
}
