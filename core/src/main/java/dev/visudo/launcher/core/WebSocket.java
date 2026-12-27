package dev.visudo.launcher.core;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.TreeMap;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/** The client side of a WebSocket (RFC 6455). Android has none of its own, and this little is all that is needed. */
final class WebSocket implements Closeable {
    /** One message: either text or bytes, the other one is null. */
    record Message(String text, byte[] bytes) {
    }

    private static final int CONNECT_MS = 10_000;
    /** The other side says something at least every half minute, see {@link Tunnel}. */
    private static final int SILENCE_MS = 90_000;
    private static final int MOST = 1 << 20;
    private static final String MAGIC = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Socket socket;
    private final DataInputStream in;
    private final OutputStream out;
    private final byte[] mask = new byte[4];

    /**
     * @param url an http or https address
     * @param bearer secret for the Authorization header; it never appears in an error text
     */
    WebSocket(String url, String bearer) throws IOException, LauncherException {
        URI uri = URI.create(url);
        boolean secure = "https".equals(uri.getScheme());
        int port = uri.getPort() > 0 ? uri.getPort() : secure ? 443 : 80;
        socket = secure ? secure(uri.getHost(), port) : plain(uri.getHost(), port);
        try {
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(SILENCE_MS);
            in = new DataInputStream(new BufferedInputStream(socket.getInputStream(), 64 * 1024));
            out = new BufferedOutputStream(socket.getOutputStream(), 64 * 1024);
            byte[] nonce = new byte[16];
            RANDOM.nextBytes(nonce);
            String key = Base64.getEncoder().encodeToString(nonce);
            String path = uri.getRawPath() + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
            String request = "GET " + path + " HTTP/1.1\r\nHost: " + uri.getHost() + (uri.getPort() > 0 ? ":" + port : "")
                    + "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 13\r\nSec-WebSocket-Key: " + key
                    + "\r\nUser-Agent: " + Http.USER_AGENT + "\r\nAuthorization: Bearer " + bearer + "\r\n\r\n";
            out.write(request.getBytes(StandardCharsets.ISO_8859_1));
            out.flush();
            answer(key);
        } catch (IOException | LauncherException | RuntimeException e) {
            socket.close();
            throw e;
        }
    }

    private static Socket plain(String host, int port) throws IOException {
        Socket s = new Socket();
        s.connect(new InetSocketAddress(host, port), CONNECT_MS);
        return s;
    }

    private static Socket secure(String host, int port) throws IOException {
        SSLSocket s = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(plain(host, port), host, port, true);
        try {
            // Without this a plain SSL socket would take a certificate of any other address too.
            SSLParameters p = s.getSSLParameters();
            p.setEndpointIdentificationAlgorithm("HTTPS");
            s.setSSLParameters(p);
            s.setSoTimeout(CONNECT_MS);
            s.startHandshake();
            return s;
        } catch (IOException | RuntimeException e) {
            s.close();
            throw e;
        }
    }

    private void answer(String key) throws IOException, LauncherException {
        String status = line();
        Map<String, String> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String l; !(l = line()).isEmpty(); ) {
            int colon = l.indexOf(':');
            if (colon > 0) {
                headers.put(l.substring(0, colon).strip(), l.substring(colon + 1).strip());
            }
        }
        String[] parts = status.split(" ");
        int code = parts.length > 1 && parts[1].matches("\\d{3}") ? Integer.parseInt(parts[1]) : 0;
        if (code != 101) {
            byte[] body = body(headers);
            String error = null;
            try {
                error = Json.str(Json.object(new String(body, StandardCharsets.UTF_8)), "error", null);
            } catch (IOException e) {
                // No answer of our server.
            }
            if (error != null && code < 500) {
                throw new LauncherException(error);
            }
            throw new IOException("Visudo server: HTTP " + code);
        }
        if (!accept(key).equals(headers.get("Sec-WebSocket-Accept"))) {
            throw new IOException("Visudo server: no WebSocket");
        }
    }

    private byte[] body(Map<String, String> headers) throws IOException {
        String length = headers.get("Content-Length");
        if (length == null || !length.matches("\\d{1,4}")) {
            return new byte[0];
        }
        byte[] b = new byte[Integer.parseInt(length)];
        in.readFully(b);
        return b;
    }

    static String accept(String key) {
        try {
            return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + MAGIC).getBytes(StandardCharsets.ISO_8859_1)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private String line() throws IOException {
        StringBuilder b = new StringBuilder();
        for (int c; (c = in.read()) != '\n'; ) {
            if (c < 0 || b.length() > 8192) {
                throw new EOFException("Visudo server closed the connection");
            }
            if (c != '\r') {
                b.append((char) c);
            }
        }
        return b.toString();
    }

    void send(String text) throws IOException {
        byte[] b = text.getBytes(StandardCharsets.UTF_8);
        frame(1, b, b.length);
    }

    void send(byte[] data, int length) throws IOException {
        frame(2, data, length);
    }

    /** The bytes are changed on the way out: a client has to mask what it sends. */
    private synchronized void frame(int kind, byte[] data, int length) throws IOException {
        out.write(0x80 | kind);
        if (length < 126) {
            out.write(0x80 | length);
        } else if (length < 65536) {
            out.write(0x80 | 126);
            out.write(length >> 8);
            out.write(length);
        } else {
            out.write(0x80 | 127);
            for (int i = 7; i >= 0; i--) {
                out.write(i > 3 ? 0 : length >> (8 * i));
            }
        }
        RANDOM.nextBytes(mask);
        out.write(mask);
        for (int i = 0; i < length; i++) {
            data[i] ^= mask[i & 3];
        }
        out.write(data, 0, length);
        out.flush();
    }

    /** The next message, or null when the other side has said goodbye. */
    Message read() throws IOException {
        byte[] whole = null;
        int kind = 0;
        while (true) {
            int first = in.read();
            if (first < 0) {
                return null;
            }
            int second = in.readUnsignedByte();
            long length = second & 127;
            if (length == 126) {
                length = in.readUnsignedShort();
            } else if (length == 127) {
                length = in.readLong();
            }
            if ((second & 128) != 0 || length < 0 || length > MOST || whole != null && whole.length + length > MOST) {
                throw new IOException("Visudo server: a broken message");
            }
            byte[] b = new byte[(int) length];
            in.readFully(b);
            int op = first & 15;
            if (op == 8) {
                return null;
            }
            if (op == 9) {
                frame(10, b, b.length);
                continue;
            }
            if (op == 10) {
                continue;
            }
            if (op != 0) {
                kind = op;
                whole = b;
            } else if (whole != null) {
                byte[] both = java.util.Arrays.copyOf(whole, whole.length + b.length);
                System.arraycopy(b, 0, both, whole.length, b.length);
                whole = both;
            }
            if ((first & 128) != 0 && whole != null) {
                return kind == 1 ? new Message(new String(whole, StandardCharsets.UTF_8), null) : new Message(null, whole);
            }
        }
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
