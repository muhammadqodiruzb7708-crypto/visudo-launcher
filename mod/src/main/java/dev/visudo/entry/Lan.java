package dev.visudo.entry;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.ServerSocket;

/**
 * Opens the world to others by itself, the same way the game's own "Open to LAN" button does. Who may come in is still
 * up to the game: it asks Mojang about every player.
 */
final class Lan {
    /** The world settles first: this many ticks after the player stands in it. */
    private static final int SETTLE = 20;

    private static boolean over = !Wishes.LAN;
    private static int ticks;
    private static Field player;

    private Lan() {
    }

    static void tick(Object minecraft) {
        if (over) {
            return;
        }
        try {
            boolean named = minecraft.getClass().getName().equals("net.minecraft.client.Minecraft");
            if (player == null) {
                player = Game.field(minecraft.getClass(), named ? "player" : "field_1724");
            }
            if (player.get(minecraft) == null || ++ticks < SETTLE) {
                return;
            }
            over = true;
            Object server = Game.method(minecraft.getClass(), named ? "getSingleplayerServer" : "method_1576").invoke(minecraft);
            if (server == null) {
                return;
            }
            Method open = opener(server.getClass(), named ? "publishServer" : "method_3763");
            Class<?> first = open.getParameterTypes()[0];
            // Up to 26.2 the button asks how guests play, later who may see the world.
            Object how = first.getName().endsWith("MultiplayerScope") ? first.getField("LAN").get(null)
                    : Game.method(server.getClass(), named ? "getDefaultGameType" : "method_3790").invoke(server);
            int port;
            try (ServerSocket free = new ServerSocket(0)) {
                port = free.getLocalPort();
            }
            boolean done = (Boolean) open.invoke(server, how, false, port);
            System.out.println("[Visudo] " + (done ? "open to others" : "could not be opened to others"));
        } catch (ReflectiveOperationException | RuntimeException | java.io.IOException e) {
            // A version that is built differently: the player can still press the button.
            over = true;
            System.out.println("[Visudo] no way to open this version to others: " + e);
        }
    }

    private static Method opener(Class<?> server, String name) throws NoSuchMethodException {
        for (Method m : server.getMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (m.getName().equals(name) && p.length == 3 && p[1] == boolean.class && p[2] == int.class) {
                m.setAccessible(true);
                return m;
            }
        }
        throw new NoSuchMethodException(name);
    }
}
