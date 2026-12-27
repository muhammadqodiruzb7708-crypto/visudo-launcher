package dev.visudo.launcher.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Signing in through the browser, with everybody on the way played by a small server here. */
class MicrosoftLoginTest {
    @TempDir
    Path dir;
    private HttpServer others;
    private MicrosoftLogin login;
    private volatile Map<String, String> asked = Map.of();

    @BeforeEach
    void others() throws Exception {
        others = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        answer("/token", "{\"access_token\":\"M\",\"refresh_token\":\"R\"}");
        answer("/user/authenticate", "{\"Token\":\"X\"}");
        answer("/xsts/authorize", "{\"Token\":\"S\",\"DisplayClaims\":{\"xui\":[{\"uhs\":\"H\"}]}}");
        answer("/authentication/login_with_xbox", "{\"access_token\":\"G\",\"expires_in\":86400}");
        answer("/minecraft/profile", "{\"id\":\"0123\",\"name\":\"Ali_uz\"}");
        others.start();
        String root = "http://127.0.0.1:" + others.getAddress().getPort();
        login = new MicrosoftLogin("app-id", new MicrosoftLogin.Hosts(root + "/", root, root, root));
    }

    @AfterEach
    void stop() {
        others.stop(0);
    }

    private void answer(String path, String body) {
        others.createContext(path, e -> {
            String sent = new String(e.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (path.equals("/token")) {
                asked = query(sent);
            }
            byte[] b = body.getBytes(StandardCharsets.UTF_8);
            e.sendResponseHeaders(200, b.length);
            e.getResponseBody().write(b);
            e.close();
        });
    }

    private static Map<String, String> query(String text) {
        Map<String, String> out = new HashMap<>();
        for (String p : text.split("&")) {
            String[] both = p.split("=", 2);
            out.put(both[0], URLDecoder.decode(both[1], StandardCharsets.UTF_8));
        }
        return out;
    }

    @Test
    void theBrowserComesBackToThisComputer() throws Exception {
        Accounts accounts = new Accounts(dir, false);
        accounts.use(login, true);
        MicrosoftLogin.Page page = accounts.page();
        assertTrue(page.waits());
        Map<String, String> q = query(URI.create(page.url()).getRawQuery());
        assertEquals("app-id", q.get("client_id"));
        assertEquals("XboxLive.signin offline_access", q.get("scope"));
        assertTrue(q.get("redirect_uri").matches("http://localhost:\\d+"));

        CompletableFuture<Account> account = CompletableFuture.supplyAsync(() -> {
            try {
                return accounts.await(page, new Progress());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        String back = q.get("redirect_uri").replace("localhost", "127.0.0.1");
        assertThrows(java.io.IOException.class, () -> Http.getBytes(back + "/favicon.ico"));
        assertTrue(Http.get(back + "/?code=C%2F1&state=" + q.get("state")).contains("Tayyor"));
        assertEquals("Ali_uz", account.get().name());
        assertEquals("C/1", asked.get("code"));
        assertEquals(q.get("redirect_uri"), asked.get("redirect_uri"));
        assertEquals(q.get("code_challenge"), MicrosoftLogin.challenge(asked.get("code_verifier")));
        assertEquals("Ali_uz", new Accounts(dir, false).current().name());
        assertFalse(Files.exists(dir.resolve("login.json")));
    }

    @Test
    void theBrowserOpensTheAppEvenAfterItWasClosed() throws Exception {
        Accounts before = new Accounts(dir, true);
        before.use(login, true);
        MicrosoftLogin.Page page = before.page();
        assertFalse(page.waits());
        Map<String, String> q = query(URI.create(page.url()).getRawQuery());
        assertEquals("visudo://login", q.get("redirect_uri"));

        Accounts after = new Accounts(dir, true);
        after.use(login, true);
        String answer = "visudo://login?code=C&state=" + q.get("state");
        assertTrue(Accounts.isAnswer(answer));
        assertEquals("Ali_uz", after.returned(answer).name());
        assertThrows(LauncherException.class, () -> after.returned(answer), "only once");
    }

    @Test
    void anAnswerNobodyAskedForIsRefused() throws Exception {
        Accounts accounts = new Accounts(dir, true);
        accounts.use(login, true);
        assertThrows(LauncherException.class, () -> accounts.returned("visudo://login?code=C&state=x"));
        accounts.page();
        assertThrows(LauncherException.class, () -> accounts.returned("visudo://login?code=C&state=x"));
        String state = query(URI.create(accounts.page().url()).getRawQuery()).get("state");
        LauncherException e = assertThrows(LauncherException.class, () -> accounts.returned("visudo://login?error=access_denied&state=" + state));
        assertEquals("Kirish bekor qilindi.", e.getMessage());
        assertTrue(asked.isEmpty());
    }
}
