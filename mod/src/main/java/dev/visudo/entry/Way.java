package dev.visudo.entry;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * The way out: after a world or a server the game would show its own menu. Its window is put away at once, the world is
 * saved behind the scenes, and the launcher is there again.
 */
public final class Way {
    private static boolean over = !Wishes.BACK;
    private static boolean been;
    private static Field world;
    private static Object screenOwner;
    private static Field screen;
    private static Method stop;
    private static Method server;
    /** The window is away; counts the ticks since the game had something to say after all. */
    private static boolean away;
    private static int waiting;
    private static final int PATIENCE = 15;

    private Way() {
    }

    /** Called twenty times a second. */
    public static void tick(Object minecraft) {
        Lan.tick(minecraft);
        Skins.tick(minecraft);
        if (over) {
            return;
        }
        try {
            find(minecraft);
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
                window(false);
                System.out.println("[Visudo] back to the launcher");
                stop.invoke(minecraft);
            } else if (away && ++waiting > PATIENCE) {
                away = false;
                window(true);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            // A version that is built differently: the player closes the game as usual.
            over = true;
            System.out.println("[Visudo] no way back in this version: " + e);
        }
    }

    /** The player leaves; from here on the game only saves the world. */
    public static void leave(Object minecraft) {
        if (over || away) {
            return;
        }
        try {
            find(minecraft);
            if (world.get(minecraft) != null && server.invoke(minecraft) != null) {
                away = true;
                System.out.println("[Visudo] leaving the world");
                window(false);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.out.println("[Visudo] the window stays: " + e);
        }
    }

    /** Hides or shows the game's window. On a phone there is none, and the launcher covers the game itself. */
    private static void window(boolean visible) {
        ClassLoader l = Way.class.getClassLoader();
        try {
            Class<?> glfw = l.loadClass("org.lwjgl.glfw.GLFW");
            long w = (Long) glfw.getMethod("glfwGetCurrentContext").invoke(null);
            if (w != 0) {
                glfw.getMethod(visible ? "glfwShowWindow" : "glfwHideWindow", long.class).invoke(null, w);
                return;
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            // Since 26.3 the game draws its window in another way.
        }
        try {
            Class<?> sdl = l.loadClass("org.lwjgl.sdl.SDLVideo");
            long w = (Long) sdl.getMethod("SDL_GL_GetCurrentWindow").invoke(null);
            if (w != 0) {
                sdl.getMethod(visible ? "SDL_ShowWindow" : "SDL_HideWindow", long.class).invoke(null, w);
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            System.out.println("[Visudo] the window stays: " + e);
        }
    }

    private static void find(Object minecraft) throws ReflectiveOperationException {
        if (stop == null) {
            boolean named = minecraft.getClass().getName().equals("net.minecraft.client.Minecraft");
            world = Game.field(minecraft.getClass(), named ? "level" : "field_1687");
            screen = Game.find(minecraft.getClass(), named ? "screen" : "field_1755");
            screenOwner = minecraft;
            if (screen == null) {
                screenOwner = Game.field(minecraft.getClass(), "gui").get(minecraft);
                screen = Game.field(screenOwner.getClass(), "screen");
            }
            server = Game.method(minecraft.getClass(), named ? "getSingleplayerServer" : "method_1576");
            stop = Game.method(minecraft.getClass(), named ? "stop" : "method_1592");
        }
    }

    /** The title screen and the list of servers. */
    static boolean menu(String name) {
        return name.equals("net.minecraft.class_442") || name.equals("net.minecraft.class_500")
                || name.equals("net.minecraft.client.gui.screens.TitleScreen")
                || name.equals("net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen");
    }
}
