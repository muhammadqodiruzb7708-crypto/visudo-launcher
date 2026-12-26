package dev.visudo.entry;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** The way out: after a server the game would show its own menu, so it is closed and the launcher is there again. */
public final class Way {
    private static boolean over = !Wishes.BACK;
    private static boolean been;
    private static Field world;
    private static Object screenOwner;
    private static Field screen;
    private static Method stop;

    private Way() {
    }

    /** Called twenty times a second. */
    public static void tick(Object minecraft) {
        Lan.tick(minecraft);
        if (over) {
            return;
        }
        try {
            if (stop == null) {
                boolean named = minecraft.getClass().getName().equals("net.minecraft.client.Minecraft");
                world = Game.field(minecraft.getClass(), named ? "level" : "field_1687");
                screen = Game.find(minecraft.getClass(), named ? "screen" : "field_1755");
                screenOwner = minecraft;
                if (screen == null) {
                    screenOwner = Game.field(minecraft.getClass(), "gui").get(minecraft);
                    screen = Game.field(screenOwner.getClass(), "screen");
                }
                stop = Game.method(minecraft.getClass(), named ? "stop" : "method_1592");
            }
            if (world.get(minecraft) != null) {
                been = true;
                return;
            }
            Object now = screen.get(screenOwner);
            String name = now == null ? "" : now.getClass().getName();
            // A message why the server sent the player away stays until it is read; then comes the game's menu.
            been |= name.equals("net.minecraft.class_419") || name.equals("net.minecraft.client.gui.screens.DisconnectedScreen");
            if (been && menu(name)) {
                over = true;
                System.out.println("[Visudo] back to the launcher");
                stop.invoke(minecraft);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            // A version that is built differently: the player closes the game as usual.
            over = true;
            System.out.println("[Visudo] no way back in this version: " + e);
        }
    }

    /** The title screen and the list of servers. */
    static boolean menu(String name) {
        return name.equals("net.minecraft.class_442") || name.equals("net.minecraft.class_500")
                || name.equals("net.minecraft.client.gui.screens.TitleScreen")
                || name.equals("net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen");
    }
}
