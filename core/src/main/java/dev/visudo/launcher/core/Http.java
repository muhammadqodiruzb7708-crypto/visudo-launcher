package dev.visudo.launcher.core;

import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import java.util.StringJoiner;

/** Web requests. HttpURLConnection on purpose: java.net.http does not exist on Android. */
public final class Http {
    static final String USER_AGENT = "muhammadqodiruzb7708-crypto/visudo-launcher/" + BuildInfo.VERSION;
    private static final int ATTEMPTS = 4;

    private Http() {
    }

    /** Answer of a request whose error body matters. */
    record Response(int status, String body) {
        boolean ok() {
            return status >= 200 && status < 300;
        }
    }

    /** InputStream.readAllBytes() only exists since Android 13. */
    static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16 * 1024];
        for (int n; (n = in.read(buffer)) >= 0; ) {
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    static String form(Map<String, String> fields) {
        StringJoiner out = new StringJoiner("&");
        fields.forEach((k, v) -> out.add(encode(k) + "=" + encode(v)));
        return out.toString();
    }

    public static String get(String url) throws IOException {
        return new String(getBytes(url), StandardCharsets.UTF_8);
    }

    static JsonObject getObject(String url) throws IOException {
        return Json.object(get(url));
    }

    public static byte[] getBytes(String url) throws IOException {
        return getBytes(url, null);
    }

    static byte[] getBytes(String url, String bearer) throws IOException {
        IOException last = null;
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            pause(attempt);
            try {
                HttpURLConnection c = open(url);
                if (bearer != null) {
                    c.setRequestProperty("Authorization", "Bearer " + bearer);
                }
                try (InputStream in = body(c, url)) {
                    return readAll(in);
                }
            } catch (FileNotFoundException e) {
                throw e;
            } catch (IOException e) {
                last = e;
            }
        }
        throw last;
    }

    static Response send(String method, String url, String contentType, String body, String bearer) throws IOException {
        return send(method, url, contentType, body == null ? null : body.getBytes(StandardCharsets.UTF_8), bearer);
    }

    static Response send(String method, String url, String contentType, byte[] body, String bearer) throws IOException {
        HttpURLConnection c = open(url);
        c.setRequestMethod(method);
        c.setRequestProperty("Accept", "application/json");
        if (bearer != null) {
            c.setRequestProperty("Authorization", "Bearer " + bearer);
        }
        if (body != null) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", contentType);
            try (OutputStream out = c.getOutputStream()) {
                out.write(body);
            }
        }
        int status = c.getResponseCode();
        try (InputStream in = status >= 400 ? c.getErrorStream() : c.getInputStream()) {
            return new Response(status, in == null ? "" : new String(readAll(in), StandardCharsets.UTF_8));
        }
    }

    /** Downloads into a temporary file, checks the hash and only then puts it in place. */
    static void download(String url, Path target, String sha1, Progress progress) throws IOException {
        Files.createDirectories(target.toAbsolutePath().getParent());
        Path part = target.resolveSibling(target.getFileName() + ".part");
        IOException last = null;
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            pause(attempt);
            long got = 0;
            try {
                HttpURLConnection c = open(url);
                MessageDigest digest = sha1();
                try (InputStream in = body(c, url); OutputStream out = Files.newOutputStream(part)) {
                    byte[] buffer = new byte[64 * 1024];
                    for (int n; (n = in.read(buffer)) >= 0; ) {
                        progress.check();
                        out.write(buffer, 0, n);
                        digest.update(buffer, 0, n);
                        got += n;
                        progress.add(n);
                    }
                }
                String actual = hex(digest.digest());
                if (sha1 != null && !sha1.isEmpty() && !sha1.equalsIgnoreCase(actual)) {
                    throw new IOException("the file is damaged (hash differs): " + url);
                }
                Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (FileNotFoundException e) {
                throw e;
            } catch (IOException e) {
                progress.add(-got);
                last = e;
            } finally {
                Files.deleteIfExists(part);
            }
        }
        throw last;
    }

    /** Size of a file on the internet, or 0 when the server does not tell. */
    static long size(String url) throws IOException {
        HttpURLConnection c = open(url);
        c.setRequestMethod("HEAD");
        try {
            return c.getResponseCode() == HttpURLConnection.HTTP_OK ? Math.max(0, c.getContentLengthLong()) : 0;
        } finally {
            c.disconnect();
        }
    }

    static String sha1(Path file) throws IOException {
        MessageDigest digest = sha1();
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buffer = new byte[64 * 1024];
            for (int n; (n = in.read(buffer)) >= 0; ) {
                digest.update(buffer, 0, n);
            }
        }
        return hex(digest.digest());
    }

    static String hex(byte[] data) {
        StringBuilder out = new StringBuilder();
        for (byte b : data) {
            out.append(Character.forDigit(b >> 4 & 15, 16)).append(Character.forDigit(b & 15, 16));
        }
        return out.toString();
    }

    private static MessageDigest sha1() {
        try {
            return MessageDigest.getInstance("SHA-1");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpURLConnection open(String url) throws IOException {
        if (!url.startsWith("https://") && !url.startsWith("http://127.0.0.1:")) {
            // The old launcher files still list a few plain http addresses that answer on https too.
            url = url.replaceFirst("^http://", "https://");
        }
        HttpURLConnection c = (HttpURLConnection) URI.create(url).toURL().openConnection();
        c.setConnectTimeout(15_000);
        c.setReadTimeout(30_000);
        c.setRequestProperty("User-Agent", USER_AGENT);
        return c;
    }

    private static InputStream body(HttpURLConnection c, String url) throws IOException {
        int status = c.getResponseCode();
        if (status == 404) {
            throw new FileNotFoundException(url);
        }
        if (status >= 400) {
            throw new IOException("HTTP " + status + ": " + url);
        }
        return c.getInputStream();
    }

    private static void pause(int attempt) throws IOException {
        if (attempt == 0) {
            return;
        }
        try {
            Thread.sleep(400L << attempt);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
        }
    }
}
