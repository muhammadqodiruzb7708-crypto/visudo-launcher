package dev.visudo.entry;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** The few things of the game that the flight needs, found by name in whichever version runs. */
final class Game {
    private final Object minecraft;
    private final Field player;
    private final Field world;
    /** Up to 26.1 the screen is a field of the game, later one of its gui. */
    private final Object screenOwner;
    private final Field screen;
    private final Object hudOwner;
    private final Field hudHidden;
    private final Field position;
    private final Field yaw;
    private final Field pitch;
    private final Field detached;
    private final Method setPosition;
    private final Method setRotation;
    private final Field x;
    private final Field y;
    private final Field z;
    private final Constructor<?> block;
    private final Method stateAt;
    private final Method solid;
    private final Method air;

    Game(Object camera) throws ReflectiveOperationException {
        Class<?> c = camera.getClass();
        ClassLoader l = c.getClassLoader();
        boolean named = c.getName().equals("net.minecraft.client.Camera");
        Class<?> game = l.loadClass(named ? "net.minecraft.client.Minecraft" : "net.minecraft.class_310");
        minecraft = method(game, named ? "getInstance" : "method_1551").invoke(null);
        player = field(game, named ? "player" : "field_1724");
        world = field(game, named ? "level" : "field_1687");
        Object options = field(game, named ? "options" : "field_1690").get(minecraft);
        Field ownScreen = find(game, named ? "screen" : "field_1755");
        Field ownHud = find(options.getClass(), named ? "hideGui" : "field_1842");
        Object gui = ownScreen != null && ownHud != null ? null : field(game, "gui").get(minecraft);
        screenOwner = ownScreen != null ? minecraft : gui;
        screen = ownScreen != null ? ownScreen : field(gui.getClass(), "screen");
        hudOwner = ownHud != null ? options : field(gui.getClass(), "hud").get(gui);
        hudHidden = ownHud != null ? ownHud : field(hudOwner.getClass(), "isHidden");
        position = field(c, named ? "position" : "field_18712");
        yaw = field(c, named ? "yRot" : "field_18718");
        pitch = field(c, named ? "xRot" : "field_18717");
        detached = field(c, named ? "detached" : "field_18719");
        setPosition = method(c, named ? "setPosition" : "method_19327", double.class, double.class, double.class);
        setRotation = method(c, named ? "setRotation" : "method_19325", float.class, float.class);
        Class<?> vector = position.getType();
        x = field(vector, named ? "x" : "field_1352");
        y = field(vector, named ? "y" : "field_1351");
        z = field(vector, named ? "z" : "field_1350");
        Class<?> at = l.loadClass(named ? "net.minecraft.core.BlockPos" : "net.minecraft.class_2338");
        block = at.getConstructor(int.class, int.class, int.class);
        stateAt = method(l.loadClass(named ? "net.minecraft.world.level.BlockGetter" : "net.minecraft.class_1922"),
                named ? "getBlockState" : "method_8320", at);
        // Glass, leaves and grass may be flown through. Before 1.16 the question had another name: then nothing is in the way.
        solid = findMethod(stateAt.getReturnType(), named ? "canOcclude" : "method_26225");
        air = findMethod(stateAt.getReturnType(), named ? "isAir" : "method_26215");
    }

    boolean inWorld() throws ReflectiveOperationException {
        return player.get(minecraft) != null && world.get(minecraft) != null;
    }

    boolean screenOpen() throws ReflectiveOperationException {
        return screen.get(screenOwner) != null;
    }

    boolean hudHidden() throws ReflectiveOperationException {
        return hudHidden.getBoolean(hudOwner);
    }

    void hideHud(boolean hidden) throws ReflectiveOperationException {
        hudHidden.setBoolean(hudOwner, hidden);
    }

    double[] position(Object camera) throws ReflectiveOperationException {
        Object p = position.get(camera);
        return new double[] {x.getDouble(p), y.getDouble(p), z.getDouble(p)};
    }

    float yaw(Object camera) throws ReflectiveOperationException {
        return yaw.getFloat(camera);
    }

    float pitch(Object camera) throws ReflectiveOperationException {
        return pitch.getFloat(camera);
    }

    /** @param outside true to draw the player as well */
    void place(Object camera, double px, double py, double pz, float newYaw, float newPitch, boolean outside) throws ReflectiveOperationException {
        // The place depends on the direction in no version, but the view is worked out from the direction last set.
        setRotation.invoke(camera, newYaw, newPitch);
        setPosition.invoke(camera, px, py, pz);
        detached.setBoolean(camera, outside);
    }

    /** @param leaves true when leaves, water and the like are in the way as well */
    boolean blocked(double px, double py, double pz, boolean leaves) throws ReflectiveOperationException {
        Method question = leaves ? air : solid;
        if (question == null) {
            return false;
        }
        Object at = block.newInstance((int) Math.floor(px), (int) Math.floor(py), (int) Math.floor(pz));
        return (Boolean) question.invoke(stateAt.invoke(world.get(minecraft), at)) != leaves;
    }

    private static Field field(Class<?> c, String name) throws NoSuchFieldException {
        Field f = find(c, name);
        if (f == null) {
            throw new NoSuchFieldException(c.getName() + "." + name);
        }
        return f;
    }

    private static Field find(Class<?> c, String name) {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            for (Field f : k.getDeclaredFields()) {
                if (f.getName().equals(name)) {
                    f.setAccessible(true);
                    return f;
                }
            }
        }
        return null;
    }

    private static Method method(Class<?> c, String name, Class<?>... parameters) throws NoSuchMethodException {
        Method m = findMethod(c, name, parameters);
        if (m == null) {
            throw new NoSuchMethodException(c.getName() + "." + name);
        }
        return m;
    }

    private static Method findMethod(Class<?> c, String name, Class<?>... parameters) {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            for (Method m : k.getDeclaredMethods()) {
                if (m.getName().equals(name) && java.util.Arrays.equals(m.getParameterTypes(), parameters)) {
                    m.setAccessible(true);
                    return m;
                }
            }
        }
        return null;
    }
}
