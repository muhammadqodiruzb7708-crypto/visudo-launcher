package dev.visudo.launcher.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Signing in with a Microsoft account. The player types a short code on Microsoft's own page, so the
 * launcher never sees a password. Then: Microsoft token, Xbox token, Minecraft token, player profile.
 */
public final class MicrosoftLogin {
    private static final String OAUTH = "https://login.microsoftonline.com/consumers/oauth2/v2.0/";
    private static final String SCOPE = "XboxLive.signin offline_access";
    private static final String JSON = "application/json";
    private static final String FORM = "application/x-www-form-urlencoded";

    /** What the player has to do: open the page and type the code. */
    public record Code(String userCode, String page, String deviceCode, int intervalSeconds, long expiresAt) {
    }

    private final String clientId;

    MicrosoftLogin(String clientId) {
        this.clientId = clientId;
    }

    Code begin() throws IOException, LauncherException {
        Http.Response r = Http.send("POST", OAUTH + "devicecode", FORM,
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
            Http.Response r = Http.send("POST", OAUTH + "token", FORM, Http.form(Map.of(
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
        Http.Response r = Http.send("POST", OAUTH + "token", FORM, Http.form(form), null);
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
        JsonObject xbl = xbox("https://user.auth.xboxlive.com/user/authenticate", xblProperties, "http://auth.xboxlive.com");

        JsonObject xstsProperties = new JsonObject();
        JsonArray tokens = new JsonArray();
        tokens.add(Json.str(xbl, "Token", ""));
        xstsProperties.addProperty("SandboxId", "RETAIL");
        xstsProperties.add("UserTokens", tokens);
        JsonObject xsts = xbox("https://xsts.auth.xboxlive.com/xsts/authorize", xstsProperties, "rp://api.minecraftservices.com/");
        JsonArray claims = Json.arr(Json.obj(xsts, "DisplayClaims"), "xui");
        String userHash = claims.isEmpty() ? "" : Json.str(claims.get(0).getAsJsonObject(), "uhs", "");

        JsonObject login = new JsonObject();
        login.addProperty("identityToken", "XBL3.0 x=" + userHash + ";" + Json.str(xsts, "Token", ""));
        Http.Response r = Http.send("POST", "https://api.minecraftservices.com/authentication/login_with_xbox", JSON, login.toString(), null);
        if (r.status() == 403) {
            throw new LauncherException("Bu launcherga Minecraft API ruxsati hali berilmagan (Microsoft arizasi tasdiqlanishi kerak).");
        }
        requireOk(r, "Minecraft");
        JsonObject game = Json.object(r.body());
        String token = Json.str(game, "access_token", "");

        Http.Response p = Http.send("GET", "https://api.minecraftservices.com/minecraft/profile", null, null, token);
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
        return s.lines().findFirst().orElse("");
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
