package dev.visudo.launcher.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Signing in with a Microsoft account, always on Microsoft's own page in the browser, so the launcher never sees a
 * password. The page either comes back to the launcher by itself, or the player types a short code there. Then:
 * Microsoft token, Xbox token, Minecraft token, player profile.
 */
public final class MicrosoftLogin {
    private static final String SCOPE = "XboxLive.signin offline_access";
    private static final String JSON = "application/json";
    private static final String FORM = "application/x-www-form-urlencoded";

    /** What the player has to do: open the page and type the code. */
    public record Code(String userCode, String page, String deviceCode, int intervalSeconds, long expiresAt) {
        /** The same page with the code already in its field, where the page understands that. */
        public String filled() {
            return page + (page.contains("?") ? "&" : "?") + "otc=" + Http.encode(userCode);
        }
    }

    /** Addresses of everybody who is asked on the way. */
    record Hosts(String oauth, String xbox, String xsts, String minecraft) {
        static final Hosts REAL = new Hosts("https://login.microsoftonline.com/consumers/oauth2/v2.0/", "https://user.auth.xboxlive.com",
                "https://xsts.auth.xboxlive.com", "https://api.minecraftservices.com");
    }

    /**
     * What we have to know when the browser comes back.
     *
     * @param verifier proves that the answer goes to the launcher that asked
     * @param state a random word that has to come back unchanged
     */
    record Question(String verifier, String state, String redirect, long until) {
        @Override
        public String toString() {
            return "Question";
        }
    }

    /** Microsoft's sign-in page, and the place on this computer where its answer arrives. */
    public static final class Page {
        private static final int PATIENCE_MS = 10 * 60_000;

        private final String url;
        private final Question question;
        private final ServerSocket door;

        private Page(String url, Question question, ServerSocket door) {
            this.url = url;
            this.question = question;
            this.door = door;
        }

        /** To be opened in the browser. */
        public String url() {
            return url;
        }

        /** False on a phone: there the browser calls the app itself. */
        public boolean waits() {
            return door != null;
        }

        Question question() {
            return question;
        }

        /** Waits for the browser to come back to this computer. */
        String answer(Progress progress) throws IOException, LauncherException {
            try (ServerSocket d = door) {
                d.setSoTimeout(300);
                while (System.currentTimeMillis() < question.until()) {
                    progress.check();
                    try (Socket s = d.accept()) {
                        s.setSoTimeout(3000);
                        String line = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.ISO_8859_1)).readLine();
                        // Browsers also ask for a little picture here, or only try whether somebody listens.
                        boolean ours = line != null && line.startsWith("GET /?") && line.contains("state=");
                        String text = "<!DOCTYPE html><html lang=\"uz\"><meta charset=\"utf-8\"><title>Visudo Launcher</title>"
                                + "<body style=\"background:#0b0b0e;color:#f3efe6;font:20px system-ui;text-align:center;padding-top:30vh\">"
                                + "Tayyor. Bu sahifani yopib, Visudo Launcher'ga qayting.";
                        byte[] page = (ours ? text : "").getBytes(StandardCharsets.UTF_8);
                        s.getOutputStream().write(("HTTP/1.1 " + (ours ? "200 OK" : "404 Not Found") + "\r\nContent-Type: text/html; charset=utf-8\r\n"
                                + "Content-Length: " + page.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
                        s.getOutputStream().write(page);
                        s.getOutputStream().flush();
                        if (ours) {
                            return line.split(" ")[1];
                        }
                    } catch (SocketTimeoutException e) {
                        // Nobody yet.
                    }
                }
            }
            throw new LauncherException("Kirish vaqti tugadi, qaytadan urinib ko'ring.");
        }
    }

    private final String clientId;
    private final Hosts hosts;

    MicrosoftLogin(String clientId) {
        this(clientId, Hosts.REAL);
    }

    MicrosoftLogin(String clientId, Hosts hosts) {
        this.clientId = clientId;
        this.hosts = hosts;
    }

    /** @param redirect address that opens our app, or null to catch the answer on this computer */
    Page page(String redirect) throws IOException {
        ServerSocket door = null;
        if (redirect == null) {
            door = new ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"));
            redirect = "http://localhost:" + door.getLocalPort();
        }
        Question q = new Question(word(), word(), redirect, System.currentTimeMillis() + Page.PATIENCE_MS);
        Map<String, String> ask = new LinkedHashMap<>();
        ask.put("client_id", clientId);
        ask.put("response_type", "code");
        ask.put("redirect_uri", q.redirect());
        ask.put("scope", SCOPE);
        ask.put("state", q.state());
        ask.put("code_challenge", challenge(q.verifier()));
        ask.put("code_challenge_method", "S256");
        ask.put("prompt", "select_account");
        return new Page(hosts.oauth() + "authorize?" + Http.form(ask).replace("+", "%20"), q, door);
    }

    /** @param address where Microsoft's page has sent the browser, with the answer in it */
    Account finish(Question q, String address) throws IOException, LauncherException {
        Map<String, String> answer = new LinkedHashMap<>();
        for (String part : address.substring(address.indexOf('?') + 1).split("[&#]")) {
            int at = part.indexOf('=');
            if (at > 0) {
                answer.put(part.substring(0, at), URLDecoder.decode(part.substring(at + 1), "UTF-8"));
            }
        }
        if (q == null || System.currentTimeMillis() > q.until() || !q.state().equals(answer.get("state"))) {
            throw new LauncherException("Bu kirish so'rovi eskirgan. \"Kirish\" tugmasini qaytadan bosing.");
        }
        String code = answer.get("code");
        if (code == null) {
            String why = answer.getOrDefault("error", "");
            throw new LauncherException(why.equals("access_denied") ? "Kirish bekor qilindi."
                    : "Microsoft login rad etdi: " + firstLine(answer.getOrDefault("error_description", why)));
        }
        Map<String, String> form = new LinkedHashMap<>();
        form.put("client_id", clientId);
        form.put("grant_type", "authorization_code");
        form.put("code", code);
        form.put("redirect_uri", q.redirect());
        form.put("code_verifier", q.verifier());
        form.put("scope", SCOPE);
        Http.Response r = Http.send("POST", hosts.oauth() + "token", FORM, Http.form(form), null);
        JsonObject o = Json.object(r.body());
        if (!r.ok()) {
            throw new LauncherException("Microsoft login xatosi: " + firstLine(Json.str(o, "error_description", "HTTP " + r.status())));
        }
        return exchange(o);
    }

    private static String word() {
        byte[] b = new byte[32];
        new SecureRandom().nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    static String challenge(String verifier) {
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(
                    MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    Code begin() throws IOException, LauncherException {
        Http.Response r = Http.send("POST", hosts.oauth() + "devicecode", FORM,
                Http.form(Map.of("client_id", clientId, "scope", SCOPE)), null);
        JsonObject o = Json.object(r.body());
        if (!r.ok()) {
            throw new LauncherException("Microsoft login rad etdi: " + firstLine(Json.str(o, "error_description", "HTTP " + r.status())));
        }
        return new Code(Json.str(o, "user_code", ""), Json.str(o, "verification_uri", "https://www.microsoft.com/link"),
                Json.str(o, "device_code", ""), (int) Json.num(o, "interval", 5),
                System.currentTimeMillis() + Json.num(o, "expires_in", 900) * 1000);
    }

    /** Waits until the player has finished on the web page. */
    Account finish(Code code, Progress progress) throws IOException, LauncherException {
        int interval = Math.max(1, code.intervalSeconds());
        while (System.currentTimeMillis() < code.expiresAt()) {
            for (int i = 0; i < interval * 5; i++) {
                progress.check();
                sleep(200);
            }
            Http.Response r = Http.send("POST", hosts.oauth() + "token", FORM, Http.form(Map.of(
                    "client_id", clientId,
                    "grant_type", "urn:ietf:params:oauth:grant-type:device_code",
                    "device_code", code.deviceCode())), null);
            JsonObject o = Json.object(r.body());
            if (r.ok()) {
                return exchange(o);
            }
            switch (Json.str(o, "error", "")) {
                case "authorization_pending" -> { }
                case "slow_down" -> interval += 5;
                case "authorization_declined", "access_denied" -> throw new LauncherException("Kirish bekor qilindi.");
                case "expired_token" -> throw new LauncherException("Kodning vaqti tugadi, qaytadan urinib ko'ring.");
                default -> throw new LauncherException("Microsoft login xatosi: " + firstLine(Json.str(o, "error_description", "")));
            }
        }
        throw new LauncherException("Kodning vaqti tugadi, qaytadan urinib ko'ring.");
    }

    /** Gets a new game token without asking the player. */
    Account refresh(Account old) throws IOException, LauncherException {
        Map<String, String> form = new LinkedHashMap<>();
        form.put("client_id", clientId);
        form.put("grant_type", "refresh_token");
        form.put("refresh_token", old.refreshToken());
        form.put("scope", SCOPE);
        Http.Response r = Http.send("POST", hosts.oauth() + "token", FORM, Http.form(form), null);
        if (r.status() >= 500) {
            throw new IOException("Microsoft answered " + r.status());
        }
        if (!r.ok()) {
            throw new LauncherException("Akkauntga qaytadan kirish kerak.");
        }
        return exchange(Json.object(r.body()));
    }

    private Account exchange(JsonObject microsoft) throws IOException, LauncherException {
        JsonObject xblProperties = new JsonObject();
        xblProperties.addProperty("AuthMethod", "RPS");
        xblProperties.addProperty("SiteName", "user.auth.xboxlive.com");
        xblProperties.addProperty("RpsTicket", "d=" + Json.str(microsoft, "access_token", ""));
        JsonObject xbl = xbox(hosts.xbox() + "/user/authenticate", xblProperties, "http://auth.xboxlive.com");

        JsonObject xstsProperties = new JsonObject();
        JsonArray tokens = new JsonArray();
        tokens.add(Json.str(xbl, "Token", ""));
        xstsProperties.addProperty("SandboxId", "RETAIL");
        xstsProperties.add("UserTokens", tokens);
        JsonObject xsts = xbox(hosts.xsts() + "/xsts/authorize", xstsProperties, "rp://api.minecraftservices.com/");
        JsonArray claims = Json.arr(Json.obj(xsts, "DisplayClaims"), "xui");
        String userHash = claims.isEmpty() ? "" : Json.str(claims.get(0).getAsJsonObject(), "uhs", "");

        JsonObject login = new JsonObject();
        login.addProperty("identityToken", "XBL3.0 x=" + userHash + ";" + Json.str(xsts, "Token", ""));
        Http.Response r = Http.send("POST", hosts.minecraft() + "/authentication/login_with_xbox", JSON, login.toString(), null);
        if (r.status() == 403) {
            throw new LauncherException("Bu launcherga Minecraft API ruxsati hali berilmagan (Microsoft arizasi tasdiqlanishi kerak).");
        }
        requireOk(r, "Minecraft");
        JsonObject game = Json.object(r.body());
        String token = Json.str(game, "access_token", "");

        Http.Response p = Http.send("GET", hosts.minecraft() + "/minecraft/profile", null, (String) null, token);
        if (p.status() == 404) {
            throw new LauncherException("Bu akkauntda Minecraft: Java Edition yo'q yoki o'yinchi nomi hali tanlanmagan.");
        }
        requireOk(p, "Minecraft profil");
        JsonObject profile = Json.object(p.body());
        String skin = null;
        boolean slim = false;
        for (JsonElement e : Json.arr(profile, "skins")) {
            if (Json.str(e.getAsJsonObject(), "state", "").equals("ACTIVE")) {
                skin = Json.str(e.getAsJsonObject(), "url", null);
                slim = Json.str(e.getAsJsonObject(), "variant", "").equalsIgnoreCase("SLIM");
            }
        }
        return new Account(Json.str(profile, "name", ""), Json.str(profile, "id", ""), token,
                System.currentTimeMillis() + Json.num(game, "expires_in", 0) * 1000,
                Json.str(microsoft, "refresh_token", ""), skin, slim);
    }

    private static JsonObject xbox(String url, JsonObject properties, String relyingParty) throws IOException, LauncherException {
        JsonObject body = new JsonObject();
        body.add("Properties", properties);
        body.addProperty("RelyingParty", relyingParty);
        body.addProperty("TokenType", "JWT");
        Http.Response r = Http.send("POST", url, JSON, body.toString(), null);
        if (r.status() == 401 && !r.body().isBlank()) {
            throw new LauncherException(switch (Long.toString(Json.num(Json.object(r.body()), "XErr", 0))) {
                case "2148916233" -> "Bu Microsoft akkauntda Xbox profili yo'q. Avval xbox.com saytida yarating.";
                case "2148916235" -> "Xbox Live bu akkauntning mamlakatida ishlamaydi.";
                case "2148916238" -> "Bu bolalar akkaunti: uni kattalar Microsoft oilasiga qo'shishi kerak.";
                default -> "Xbox Live kirishga ruxsat bermadi.";
            });
        }
        requireOk(r, "Xbox Live");
        return Json.object(r.body());
    }

    private static void requireOk(Http.Response r, String who) throws IOException {
        if (!r.ok()) {
            throw new IOException(who + ": HTTP " + r.status());
        }
    }

    private static String firstLine(String s) {
        return s.split("\\R", 2)[0];
    }

    private static void sleep(long ms) throws IOException {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
        }
    }
}
