package dev.visudo.entry;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/** Where the game keeps what its players wear, found by name and shape in whichever version runs. */
final class Wardrobe {
    private final Object minecraft;
    private final boolean named;
    private final ClassLoader loader;
    private final Method connection;
    private Field players;
    private Field profile;
    private Method nameOf;

    /** Up to 1.20.1: a map with pictures and a word for the arms. */
    private Field pictures;
    private Field arms;
    private Object skinKey;
    /** Since 1.20.2: something that answers with a whole set of clothes. */
    private Field clothes;

    Wardrobe(Object minecraft) throws ReflectiveOperationException {
        this.minecraft = minecraft;
        this.named = minecraft.getClass().getName().equals("net.minecraft.client.Minecraft");
        this.loader = minecraft.getClass().getClassLoader();
        this.connection = Game.method(minecraft.getClass(), named ? "getConnection" : "method_1562");
    }

    Collection<?> players() throws ReflectiveOperationException {
        Object c = connection.invoke(minecraft);
        if (c == null) {
            return Collections.emptyList();
        }
        if (players == null) {
            players = Game.field(c.getClass(), named ? "playerInfoMap" : "field_3693");
        }
        return ((Map<?, ?>) players.get(c)).values();
    }

    String name(Object player) throws ReflectiveOperationException {
        if (profile == null) {
            profile = Game.field(player.getClass(), named ? "profile" : "field_3741");
            nameOf = Game.findMethod(profile.getType(), "getName");
            if (nameOf == null) {
                nameOf = Game.method(profile.getType(), "name");
            }
            clothes = Game.find(player.getClass(), named ? "skinLookup" : "field_45607");
            if (clothes == null) {
                pictures = Game.field(player.getClass(), "field_3742");
                arms = Game.field(player.getClass(), "field_3745");
                skinKey = loader.loadClass("com.mojang.authlib.minecraft.MinecraftProfileTexture$Type").getField("SKIN").get(null);
            }
        }
        return (String) nameOf.invoke(profile.get(player));
    }

    /** Hands the picture to the graphics card; returns the name the game knows it by. */
    Object sew(String player, Skins.Skin skin) throws ReflectiveOperationException {
        Class<?> image = loader.loadClass(named ? "com.mojang.blaze3d.platform.NativeImage" : "net.minecraft.class_1011");
        Object picture = Game.method(image, named ? "read" : "method_4309", java.io.InputStream.class).invoke(null, Skins.stream(skin));
        Class<?> id = identifier();
        Constructor<?> make = id.getDeclaredConstructor(String.class, String.class);
        make.setAccessible(true);
        Object name = make.newInstance("visudo", "skins/" + player.toLowerCase(Locale.ROOT));
        Object manager = Game.method(minecraft.getClass(), named ? "getTextureManager" : "method_1531").invoke(minecraft);
        Supplier<String> label = () -> "visudo skin";
        Class<?> texture;
        try {
            texture = loader.loadClass(named ? "net.minecraft.client.renderer.texture.DynamicTexture" : "net.minecraft.class_1043");
        } catch (ClassNotFoundException e) {
            // Since 26.4 the pictures are given to the card first, and the manager only gets somebody who has them.
            Class<?> resources = loader.loadClass("net.minecraft.client.renderer.texture.TextureResources");
            Object uploaded = Game.method(resources, "from2dImage", Supplier.class, image).invoke(null, label, picture);
            Constructor<?> provider = loader.loadClass("net.minecraft.client.renderer.texture.ExternalTextureProvider").getDeclaredConstructor(resources);
            provider.setAccessible(true);
            Object has = provider.newInstance(uploaded);
            two(manager.getClass(), "registerProvider", id, has).invoke(manager, name, has);
            Game.method(image, "close").invoke(picture);
            return name;
        }
        Object made = null;
        for (Constructor<?> c : texture.getDeclaredConstructors()) {
            Class<?>[] p = c.getParameterTypes();
            if (p.length == 1 && p[0] == image) {
                made = c.newInstance(picture);
            } else if (p.length == 2 && p[0] == Supplier.class && p[1] == image) {
                made = c.newInstance(label, picture);
            }
        }
        if (made == null) {
            throw new NoSuchMethodException("texture");
        }
        two(manager.getClass(), named ? "register" : "method_4616", id, made).invoke(manager, name, made);
        return name;
    }

    private Class<?> identifier() throws ClassNotFoundException {
        if (!named) {
            return loader.loadClass("net.minecraft.class_2960");
        }
        try {
            return loader.loadClass("net.minecraft.resources.Identifier");
        } catch (ClassNotFoundException e) {
            return loader.loadClass("net.minecraft.resources.ResourceLocation");
        }
    }

    private static Method two(Class<?> c, String name, Class<?> first, Object second) throws NoSuchMethodException {
        for (Method m : c.getDeclaredMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (m.getName().equals(name) && p.length == 2 && p[0] == first && p[1].isInstance(second)) {
                m.setAccessible(true);
                return m;
            }
        }
        throw new NoSuchMethodException(c.getName() + "." + name);
    }

    @SuppressWarnings("unchecked")
    void wear(Object player, Object picture, boolean slim) throws ReflectiveOperationException {
        if (clothes == null) {
            Map<Object, Object> all = (Map<Object, Object>) pictures.get(player);
            if (all.get(skinKey) != picture) {
                all.put(skinKey, picture);
            }
            arms.set(player, slim ? "slim" : "default");
            return;
        }
        Object now = clothes.get(player);
        if (!(now instanceof Worn)) {
            clothes.set(player, new Worn((Supplier<?>) now, picture, slim));
        }
    }

    /** Everything as before, a cape too, but with another skin. */
    private static final class Worn implements Supplier<Object> {
        private final Supplier<?> before;
        private final Object picture;
        private final boolean slim;
        private Object last;
        private Object made;

        Worn(Supplier<?> before, Object picture, boolean slim) {
            this.before = before;
            this.picture = picture;
            this.slim = slim;
        }

        @Override
        public Object get() {
            Object usual = before.get();
            if (usual != last) {
                last = usual;
                try {
                    made = other(usual);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    System.out.println("[Visudo] skin: " + e);
                    made = usual;
                }
            }
            return made;
        }

        private Object other(Object usual) throws ReflectiveOperationException {
            Constructor<?> make = usual.getClass().getDeclaredConstructors()[0];
            Class<?>[] kinds = make.getParameterTypes();
            Object[] parts = new Object[kinds.length];
            int i = 0;
            for (Field f : usual.getClass().getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                    continue;
                }
                f.setAccessible(true);
                Object value = f.get(usual);
                if (i == 0) {
                    value = kinds[0].isInstance(picture) ? picture : asset(kinds[0]);
                } else if (kinds[i].isEnum()) {
                    for (Object arm : kinds[i].getEnumConstants()) {
                        if (((Enum<?>) arm).name().equals(slim ? "SLIM" : "WIDE")) {
                            value = arm;
                        }
                    }
                }
                parts[i++] = value;
            }
            make.setAccessible(true);
            return make.newInstance(parts);
        }

        /** Since 1.21.9 the picture's name is wrapped together with the address it came from. */
        private Object asset(Class<?> kind) throws ReflectiveOperationException {
            Class<?> home = kind.getDeclaringClass() != null ? kind.getDeclaringClass() : kind;
            for (Class<?> c : home.getDeclaredClasses()) {
                if (!kind.isAssignableFrom(c) || c.isInterface()) {
                    continue;
                }
                for (Constructor<?> k : c.getDeclaredConstructors()) {
                    Class<?>[] p = k.getParameterTypes();
                    if (p.length == 2 && p[0].isInstance(picture) && p[1] == String.class) {
                        k.setAccessible(true);
                        return k.newInstance(picture, "");
                    }
                }
            }
            throw new NoSuchMethodException("asset");
        }
    }
}
