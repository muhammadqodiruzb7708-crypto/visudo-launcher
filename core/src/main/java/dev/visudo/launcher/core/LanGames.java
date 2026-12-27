package dev.visudo.launcher.core;

import java.io.Closeable;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.MulticastSocket;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hears the worlds that players in the same network have opened to LAN. The game calls them out every second and a
 * half to everybody who listens; this is one more listener, so that a friend's world shows up without opening the game.
 */
public final class LanGames implements Closeable {
    /** @param address where to join, "192.168.1.5:54321"
     *  @param name owner and world, as the game calls them out */
    public record Game(String address, String name) {
    }

    private static final int PORT = 4445;
    private static final String GROUP = "224.0.2.60";
    /** Forgotten after this long without a call. */
    private static final long SILENCE_MS = 6000;
    private static final Pattern MOTD = Pattern.compile("\\[MOTD\\](.*?)\\[/MOTD\\]", Pattern.DOTALL);
    private static final Pattern PORT_TAG = Pattern.compile("\\[AD\\](\\d{1,5})\\[/AD\\]");

    private final Map<Game, Long> heard = new LinkedHashMap<>();
    private final MulticastSocket socket;

    LanGames() throws IOException {
        socket = new MulticastSocket(null);
        try {
            // The game itself listens on this port too.
            socket.setReuseAddress(true);
            socket.bind(new InetSocketAddress(PORT));
            socket.setSoTimeout(1000);
            InetSocketAddress group = new InetSocketAddress(InetAddress.getByName(GROUP), PORT);
            int joined = 0;
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                try {
                    if (n.isUp() && n.supportsMulticast()) {
                        socket.joinGroup(group, n);
                        joined++;
                    }
                } catch (SocketException e) {
                    // A tunnel or a sleeping card; the others are enough.
                }
            }
            if (joined == 0) {
                throw new IOException("no network");
            }
        } catch (IOException | RuntimeException e) {
            socket.close();
            throw e;
        }
        Thread t = new Thread(this::listen, "lan");
        t.setDaemon(true);
        t.start();
    }

    private void listen() {
        byte[] buffer = new byte[1024];
        while (!socket.isClosed()) {
            try {
                DatagramPacket p = new DatagramPacket(buffer, buffer.length);
                socket.receive(p);
                Game g = parse(p.getAddress().getHostAddress(), new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8));
                if (g != null) {
                    synchronized (heard) {
                        heard.keySet().removeIf(o -> o.address().equals(g.address()));
                        heard.put(g, System.currentTimeMillis());
                    }
                }
            } catch (SocketTimeoutException e) {
                // Nobody called; ask again whether to go on.
            } catch (IOException e) {
                return;
            }
        }
    }

    /** Null when it is no call of the game. The text comes from the network and is only ever shown. */
    static Game parse(String host, String text) {
        Matcher port = PORT_TAG.matcher(text);
        if (!port.find()) {
            return null;
        }
        int number = Integer.parseInt(port.group(1));
        if (number < 1 || number > 65535) {
            return null;
        }
        Matcher motd = MOTD.matcher(text);
        String name = motd.find() ? ServerPing.clean(motd.group(1)).replace('\n', ' ') : "";
        return new Game((host.contains(":") ? "[" + host + "]" : host) + ":" + number, name.length() > 80 ? name.substring(0, 80) : name);
    }

    public List<Game> now() {
        synchronized (heard) {
            long old = System.currentTimeMillis() - SILENCE_MS;
            heard.values().removeIf(t -> t < old);
            List<Game> out = new ArrayList<>(heard.keySet());
            out.sort(java.util.Comparator.comparing(Game::address));
            return out;
        }
    }

    @Override
    public void close() {
        socket.close();
    }
}
