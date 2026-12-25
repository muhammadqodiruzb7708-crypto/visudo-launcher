package dev.visudo.launcher.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

/** Keeps the signed-in account between starts. */
public final class Accounts {
    private final Path file;
    private final MicrosoftLogin login;
    private final boolean enabled;
    private volatile Account current;

    Accounts(Path file, String clientId) {
        this.file = file;
        this.enabled = !clientId.isEmpty();
        this.login = new MicrosoftLogin(clientId);
        Account saved = Json.load(file, Account.class, null);
        this.current = saved == null || saved.uuid() == null || saved.refreshToken() == null ? null : saved;
    }

    /** False when this build has no Microsoft application id, so nobody can sign in. */
    public boolean enabled() {
        return enabled;
    }

    public Account current() {
        return current;
    }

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
        Path part = file.resolveSibling("account.json.part");
        Files.deleteIfExists(part);
        if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            Files.createFile(part, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        }
        Files.writeString(part, Json.GSON.toJson(a));
        Files.move(part, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        current = a;
        return a;
    }
}
