package dev.visudo.launcher.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The buttons over the game on phones. People come from different games and hold the phone differently, so there are
 * several ready layouts and looks. The result is a layout file of the engine (Amethyst-Android, version 8), which the
 * player can still change button by button inside the game.
 */
public final class Controls {
    public static final int MIN_SIZE = 70;
    public static final int MIN_OPACITY = 20;

    /** Where the buttons are. */
    public enum Layout {
        MQAH("Visudo MQAH", "Hamma narsa qo'l ostida: yirik qo'yish va buzish tepada, 1-9 raqamlari, F tugmalari, xarita va chunk ko'rish."),
        JOYSTICK("Joystik", "Chapda joystik, o'ngda urish, qo'yish va sakrash."),
        CLASSIC("Klassik", "Eski telefon Minecraft'idagi kabi strelkalar, o'rtasida egilish."),
        BEDROCK("Bedrock uslubi", "Urish tugmasi yo'q: ekranga bosish qo'yadi, bosib turish sindiradi."),
        PVP("PvP", "Katta urish tugmasi ikki tomonda, bosib turib nishonni ham burish mumkin."),
        BUILD("Qurilish", "Qo'yish katta, blokni tanlash va katakni almashtirish yonida."),
        LEFT_HANDED("Chapaqay", "Joystik o'ngda, amallar chapda."),
        MINIMAL("Kam tugma", "Faqat joystik, sakrash va sumka. Qolgani ekranga bosish bilan.");

        private final String title;
        private final String text;

        Layout(String title, String text) {
            this.title = title;
            this.text = text;
        }

        public String title() {
            return title;
        }

        public String text() {
            return text;
        }
    }

    /** What the buttons look like. Colors are ARGB. */
    public enum Style {
        GLASS("Shisha", 0x2EFFFFFF, 0x8CFFFFFF, 1, 45, false),
        DARK("Qorong'i", 0x80101418, 0x40FFFFFF, 1, 45, false),
        COLOR("Rangli", 0x8C000000, 0xB0FFFFFF, 1, 45, true),
        NEON("Neon", 0x2E000000, 0xFF000000, 2, 60, true),
        PIXEL("Piksel", 0xA0707070, 0xFF202020, 2, 0, false),
        OUTLINE("Kontur", 0x0AFFFFFF, 0x99FFFFFF, 1.5f, 100, false),
        RED("Qizil", 0x10000000, 0xFFF01818, 1, 38, false);

        private final String title;
        private final int fill;
        private final int stroke;
        private final float strokeWidth;
        private final int radius;
        private final boolean byRole;

        Style(String title, int fill, int stroke, float strokeWidth, int radius, boolean byRole) {
            this.title = title;
            this.fill = fill;
            this.stroke = stroke;
            this.strokeWidth = strokeWidth;
            this.radius = radius;
            this.byRole = byRole;
        }

        public String title() {
            return title;
        }

        private int fill(Role role) {
            return byRole ? fill & 0xFF000000 | role.color : fill;
        }

        private int stroke(Role role) {
            return this == NEON ? 0xFF000000 | role.color : stroke;
        }
    }

    private enum Role {
        MOVE(0x35C4BF), JUMP(0x4F8DF7), ATTACK(0xF0524F), USE(0x43B96A), OTHER(0xE3A93C);

        private final int color;

        Role(int color) {
            this.color = color;
        }
    }

    /** One button ready to be drawn on a screen of a known size. Lengths are in dp from the top left corner. */
    public record Item(String label, boolean joystick, float x, float y, float width, float height, float radius,
                       int fill, int stroke, float strokeWidth) {
    }

    /** Side of the screen that the distance is counted from. */
    private enum Side {
        START, END
    }

    private static final class Button {
        final String label;
        final Role role;
        final int[] keys;
        Side side;
        float x;
        Side level;
        float y;
        float width;
        float height;
        boolean toggle;
        boolean swipe;
        boolean aim;
        boolean round;
        boolean inGame = true;
        boolean inMenu;
        /** The distances are parts of the screen (0..1) and lead to the button's upper left corner. */
        boolean parts;

        Button(String label, Role role, int... keys) {
            this.label = label;
            this.role = role;
            this.keys = keys;
        }

        /** Distances from the sides of the screen to the nearest edge of the button. */
        Button at(Side side, float x, Side level, float y, float width, float height) {
            this.side = side;
            this.x = x;
            this.level = level;
            this.y = y;
            this.width = width;
            this.height = height;
            return this;
        }

        /** A place on a picture of the whole screen, {@link #MQAH_WIDTH} by {@link #MQAH_HEIGHT}. */
        Button on(float x, float y, float width, float height) {
            parts = true;
            return at(Side.START, x / MQAH_WIDTH, Side.START, y / MQAH_HEIGHT, width / MQAH_DENSITY, height / MQAH_DENSITY);
        }

        Button left(float x, float bottom, float size) {
            return at(Side.START, x, Side.END, bottom, size, size);
        }

        Button right(float x, float bottom, float size) {
            return at(Side.END, x, Side.END, bottom, size, size);
        }

        Button toggle() {
            toggle = true;
            return this;
        }

        Button swipe() {
            swipe = true;
            return this;
        }

        /** The finger on the button can also turn the head. */
        Button aim() {
            aim = true;
            return this;
        }

        Button round() {
            round = true;
            return this;
        }

        Button alsoInMenu() {
            inMenu = true;
            return this;
        }

        Button onlyInMenu() {
            inGame = false;
            inMenu = true;
            return this;
        }
    }

    // Key codes of GLFW, and the engine's own ones below zero.
    private static final int W = 87;
    private static final int A = 65;
    private static final int S = 83;
    private static final int D = 68;
    private static final int SPACE = 32;
    private static final int SHIFT = 340;
    private static final int CTRL = 341;
    private static final int F3 = 292;
    private static final int ESCAPE = 256;
    private static final int KEYBOARD = -1;
    private static final int ATTACK = -3;
    private static final int USE = -4;
    private static final int MOUSE = -5;
    private static final int PICK = -6;
    private static final int SCROLL_UP = -7;
    private static final int SCROLL_DOWN = -8;
    private static final int MENU = -9;

    /** The owner's own layout was drawn on a phone with this many pixels, three of them to one dp. */
    private static final float MQAH_WIDTH = 2576;
    private static final float MQAH_HEIGHT = 1201;
    private static final float MQAH_DENSITY = 3;

    private static final float TOP = 6;
    private static final float BAR_WIDTH = 64;
    private static final float BAR_HEIGHT = 34;
    /** The gap that the engine leaves between the buttons of an open drawer. */
    private static final float DRAWER_GAP = 2;

    private final Style style;
    private final float scale;
    private final float opacity;
    private final List<Button> buttons = new ArrayList<>();
    private final List<Button> more = new ArrayList<>();
    private Button joystick;
    private Button drawer;
    /** The drawer opens towards the ground and not to the left. */
    private boolean downwards;

    /**
     * @param size percent of the usual size
     * @param opacity percent
     */
    public Controls(Layout layout, Style style, int size, int opacity) {
        this.style = style;
        this.scale = size / 100f;
        this.opacity = Math.max(MIN_OPACITY, Math.min(100, opacity)) / 100f;
        if (layout == Layout.MQAH) {
            mqah();
            return;
        }
        bars();
        switch (layout) {
            case MQAH -> { }
            case JOYSTICK, LEFT_HANDED -> joystickLayout();
            case CLASSIC -> {
                arrows();
                actions();
            }
            case BEDROCK -> {
                arrows();
                buttons.add(jump().right(34, 58, 70));
                buttons.add(bag().right(116, 14, 52));
            }
            case PVP -> pvp();
            case BUILD -> build();
            case MINIMAL -> {
                joystick(24, 22, 130);
                buttons.add(jump().right(34, 40, 70));
                buttons.add(bag().right(116, 14, 52));
            }
        }
        if (layout == Layout.LEFT_HANDED) {
            // Everything changes sides except the two bars at the top.
            buttons.stream().filter(b -> b.level == Side.END && b.inGame).forEach(Controls::mirror);
            mirror(joystick);
        }
    }

    /** The largest size (percent) at which this layout does not run into itself on a screen of this size in dp. */
    public static int maxSize(Layout layout, float width, float height) {
        if (layout == Layout.MQAH) {
            // Its buttons stand shoulder to shoulder, so it can only be as large as it was drawn.
            float fits = Math.min(width / (MQAH_WIDTH / MQAH_DENSITY), height / (MQAH_HEIGHT / MQAH_DENSITY));
            return Math.max(MIN_SIZE, Math.min(140, (int) (fits * 20) * 5));
        }
        return Math.max(MIN_SIZE, Math.min(140, (int) (Math.min(width / 640, height / 300) * 20) * 5));
    }

    private static void mirror(Button b) {
        b.side = b.side == Side.START ? Side.END : Side.START;
    }

    // --- parts of the layouts ---

    private void bars() {
        buttons.add(new Button("Pauza", Role.OTHER, ESCAPE).at(Side.START, 8, Side.START, TOP, BAR_WIDTH, BAR_HEIGHT).alsoInMenu());
        buttons.add(new Button("Chat", Role.OTHER, 84).at(Side.START, 14 + BAR_WIDTH, Side.START, TOP, BAR_WIDTH, BAR_HEIGHT));
        drawer = new Button("Ko'proq", Role.OTHER).at(Side.END, 8, Side.START, TOP, BAR_WIDTH, BAR_HEIGHT).alsoInMenu();
        more.add(new Button("Sozlash", Role.OTHER, MENU));
        more.add(new Button("Ko'rinish", Role.OTHER, 294));
        more.add(new Button("Odamlar", Role.OTHER, 258).toggle());
        more.add(new Button("Sichqon", Role.OTHER, MOUSE));
        more.add(new Button("F3", Role.OTHER, F3));
        more.add(new Button("F1", Role.OTHER, 290));
        // In the game's own menus a tap is the click itself, so only a few keys are needed there.
        buttons.add(new Button("Klavish", Role.OTHER, KEYBOARD)
                .at(Side.START, 8, Side.START, TOP + BAR_HEIGHT + 6, BAR_WIDTH, BAR_HEIGHT).onlyInMenu());
        buttons.add(new Button("Shift", Role.MOVE, SHIFT).left(12, 12, 50).toggle().onlyInMenu());
        buttons.add(new Button("O'ng", Role.USE, USE).right(12, 12, 50).onlyInMenu());
    }

    private static Button jump() {
        return new Button("Sakrash", Role.JUMP, SPACE).round().aim();
    }

    private static Button attack() {
        return new Button("Urish", Role.ATTACK, ATTACK).round().aim();
    }

    private static Button use() {
        return new Button("Qo'yish", Role.USE, USE).round().aim();
    }

    private static Button bag() {
        return new Button("Sumka", Role.OTHER, 69);
    }

    private static Button sneak() {
        return new Button("Egilish", Role.MOVE, SHIFT).toggle();
    }

    private static Button sprint() {
        return new Button("Tez", Role.MOVE, CTRL).toggle();
    }

    private static Button drop() {
        return new Button("Tashla", Role.OTHER, 81);
    }

    private static Button otherHand() {
        return new Button("Chap qo'l", Role.OTHER, 70);
    }

    private void joystick(float x, float bottom, float size) {
        joystick = new Button("", Role.MOVE).left(x, bottom, size).round();
    }

    private void joystickLayout() {
        joystick(24, 22, 130);
        buttons.add(sneak().left(162, 14, 54));
        buttons.add(sprint().left(24, 160, 48));
        actions();
        buttons.add(drop().right(24, 176, 50));
        buttons.add(otherHand().right(152, 78, 50));
    }

    /** Jump, hit, place and the inventory, for the right thumb. */
    private void actions() {
        buttons.add(jump().right(20, 20, 72));
        buttons.add(attack().right(82, 84, 64));
        buttons.add(use().right(18, 108, 60));
        buttons.add(bag().right(102, 16, 52));
    }

    /** Arrows with corners; a finger can slide from one to the next. */
    private void arrows() {
        float cell = 52;
        float step = 56;
        float x = 16;
        float y = 14;
        buttons.add(new Button("◤", Role.MOVE, W, A).left(x, y + 2 * step, cell).swipe());
        buttons.add(new Button("▲", Role.MOVE, W).left(x + step, y + 2 * step, cell).swipe());
        buttons.add(new Button("◥", Role.MOVE, W, D).left(x + 2 * step, y + 2 * step, cell).swipe());
        buttons.add(new Button("◄", Role.MOVE, A).left(x, y + step, cell).swipe());
        buttons.add(sneak().left(x + step, y + step, cell));
        buttons.add(new Button("►", Role.MOVE, D).left(x + 2 * step, y + step, cell).swipe());
        buttons.add(new Button("▼", Role.MOVE, S).left(x + step, y, cell).swipe());
    }

    /** Visudo MQAH: the layout the owner plays with, button by button. */
    private void mqah() {
        buttons.add(new Button("Esc", Role.OTHER, ESCAPE).on(12, 8, 205, 204).alsoInMenu());
        buttons.add(new Button("F5", Role.OTHER, 294).on(1, 248, 126, 126));
        buttons.add(new Button("F3", Role.OTHER, F3).on(129, 248, 126, 126));
        buttons.add(new Button("F3+F4", Role.OTHER, F3, 293).on(265, 270, 217, 126));
        buttons.add(new Button("Qo'yish", Role.USE, USE).on(236, 1, 254, 254).aim());
        buttons.add(new Button("Buzish", Role.ATTACK, ATTACK).on(505, 1, 384, 384).aim());
        buttons.add(new Button("Proyeksiya", Role.OTHER, 77).on(911, 1, 216, 126));
        buttons.add(new Button("Chunk ko'rish", Role.OTHER, F3, 71).on(1129, 1, 216, 126));
        buttons.add(new Button("Mini xarita", Role.OTHER, 90).on(1432, 1, 216, 126));
        buttons.add(new Button("Klaviatura", Role.OTHER, KEYBOARD).on(911, 131, 216, 126).alsoInMenu());
        buttons.add(new Button("5", Role.OTHER, 53).on(1134, 131, 126, 126));
        buttons.add(new Button("6", Role.OTHER, 54).on(1262, 131, 126, 126));
        buttons.add(new Button("7", Role.OTHER, 55).on(1390, 131, 126, 126));
        buttons.add(new Button("8", Role.OTHER, 56).on(1521, 131, 126, 126));
        buttons.add(new Button("Qo'yish", Role.USE, USE).on(1657, 1, 254, 254).aim());
        buttons.add(new Button("O'tirish", Role.MOVE, SHIFT).on(1928, 1, 489, 401).toggle());
        buttons.add(new Button("T", Role.OTHER, 84).on(911, 261, 216, 126));
        buttons.add(new Button("Q", Role.OTHER, 81).on(1132, 261, 126, 126));
        buttons.add(new Button("9", Role.OTHER, 57).on(1558, 268, 126, 126));
        buttons.add(new Button("R", Role.OTHER, 82).on(1689, 279, 216, 126));
        buttons.add(new Button("♤", Role.OTHER, SCROLL_UP).on(2035, 439, 126, 126));
        buttons.add(new Button("F", Role.OTHER, 70).on(2179, 439, 126, 126));
        buttons.add(new Button("Visudo", Role.OTHER, MENU).on(2320, 441, 254, 254));
        buttons.add(new Button("¥", Role.OTHER, SCROLL_DOWN).on(2035, 578, 126, 126));
        buttons.add(new Button("C", Role.OTHER, 67).on(2179, 592, 126, 126));
        buttons.add(new Button("3", Role.OTHER, 51).on(1649, 733, 126, 126));
        buttons.add(new Button("4", Role.OTHER, 52).on(1788, 726, 126, 126));
        buttons.add(new Button("E", Role.OTHER, 69).on(1932, 720, 126, 126).alsoInMenu());
        buttons.add(new Button("Sakrash", Role.JUMP, SPACE).on(2072, 726, 254, 254).aim());
        buttons.add(new Button("1", Role.OTHER, 49).on(1589, 865, 126, 126));
        buttons.add(new Button("2", Role.OTHER, 50).on(1717, 865, 126, 126));
        buttons.add(new Button("Ctrl", Role.MOVE, CTRL).on(1846, 865, 216, 126).toggle());
        buttons.add(new Button("Tab", Role.OTHER, 258).on(2023, 996, 204, 204));
        buttons.add(new Button("▲", Role.MOVE, W).on(268, 521, 186, 186).swipe());
        buttons.add(new Button("◄", Role.MOVE, A).on(50, 740, 186, 186).swipe());
        buttons.add(new Button("◆", Role.MOVE, SHIFT).on(268, 740, 186, 186).toggle());
        buttons.add(new Button("►", Role.MOVE, D).on(487, 740, 186, 186).swipe());
        buttons.add(new Button("▼", Role.MOVE, S).on(268, 959, 186, 186).swipe());
        drawer = new Button("V", Role.OTHER).on(1411, 261, 126, 126).round().alsoInMenu();
        downwards = true;
        more.add(new Button("Sozlash", Role.OTHER, MENU));
        more.add(new Button("Sichqon", Role.OTHER, MOUSE));
        more.add(new Button("F1", Role.OTHER, 290));
        more.add(new Button("Tanlash", Role.OTHER, PICK));
        more.add(new Button("O'ng", Role.USE, USE));
    }

    private void pvp() {
        joystick(24, 18, 124);
        buttons.add(attack().left(24, 150, 60));
        buttons.add(sprint().left(156, 14, 52));
        buttons.add(jump().right(20, 16, 66));
        buttons.add(attack().right(20, 92, 82));
        buttons.add(use().right(110, 66, 62));
        buttons.add(sneak().right(94, 10, 52));
        buttons.add(bag().right(152, 10, 50));
        buttons.add(otherHand().right(178, 72, 50));
        buttons.add(drop().right(20, 180, 48));
    }

    private void build() {
        arrows();
        buttons.add(new Button("▲ Tepa", Role.JUMP, SPACE).round().aim().right(16, 78, 62));
        buttons.add(new Button("▼ Past", Role.MOVE, SHIFT).round().aim().right(16, 12, 62));
        buttons.add(use().right(86, 58, 80));
        buttons.add(attack().right(16, 146, 60));
        buttons.add(new Button("Tanlash", Role.OTHER, PICK).right(94, 146, 54));
        buttons.add(new Button("◄", Role.OTHER, SCROLL_UP).right(174, 80, 44));
        buttons.add(new Button("►", Role.OTHER, SCROLL_DOWN).right(174, 32, 44));
        buttons.add(bag().right(86, 6, 48));
    }

    // --- results ---

    /** What the player will see while playing, for a picture in the settings. */
    public List<Item> items(float width, float height) {
        List<Item> out = new ArrayList<>();
        if (joystick != null) {
            out.add(item(joystick, width, height, true));
        }
        for (Button b : buttons) {
            if (b.inGame) {
                out.add(item(b, width, height, false));
            }
        }
        out.add(item(drawer, width, height, false));
        return out;
    }

    /** What is over the game's own menus. */
    List<Item> menuItems(float width, float height) {
        List<Item> out = new ArrayList<>(buttons.stream().filter(b -> b.inMenu).map(b -> item(b, width, height, false)).toList());
        out.add(item(drawer, width, height, false));
        return out;
    }

    /** The row that opens from the "more" button. */
    List<Item> drawerItems(float width, float height) {
        List<Item> out = new ArrayList<>();
        Item d = item(drawer, width, height, false);
        for (int i = 0; i < more.size(); i++) {
            float along = (downwards ? d.height + DRAWER_GAP : -d.width - DRAWER_GAP) * (i + 1);
            out.add(new Item(more.get(i).label, false, downwards ? d.x : d.x + along, downwards ? d.y + along : d.y, d.width, d.height,
                    d.radius, d.fill, d.stroke, d.strokeWidth));
        }
        return out;
    }

    private Item item(Button b, float screenWidth, float screenHeight, boolean stick) {
        float w = b.width * scale;
        float h = b.height * scale;
        float x = b.parts ? b.x * screenWidth : b.side == Side.START ? b.x * scale : screenWidth - b.x * scale - w;
        float y = b.parts ? b.y * screenHeight : b.level == Side.START ? b.y * scale : screenHeight - b.y * scale - h;
        return new Item(b.label, stick, x, y, w, h, Math.min(w, h) / 2 * radius(b) / 100,
                fade(style.fill(b.role)), fade(style.stroke(b.role)), style.strokeWidth);
    }

    private int radius(Button b) {
        return b.round && style != Style.PIXEL ? 100 : style.radius;
    }

    private int fade(int color) {
        return Math.round((color >>> 24) * opacity) << 24 | color & 0xFFFFFF;
    }

    /** The engine's layout file. */
    public String json() {
        JsonObject o = new JsonObject();
        o.addProperty("version", 8);
        o.addProperty("scaledAt", 100);
        JsonArray list = new JsonArray();
        buttons.forEach(b -> list.add(json(b)));
        o.add("mControlDataList", list);
        JsonArray children = new JsonArray();
        for (Button b : more) {
            b.inMenu = true;
            b.parts = drawer.parts;
            children.add(json(b.at(drawer.side, drawer.x, drawer.level, drawer.y, drawer.width, drawer.height)));
        }
        JsonObject d = new JsonObject();
        d.add("buttonProperties", children);
        d.addProperty("orientation", downwards ? "DOWN" : "LEFT");
        d.add("properties", json(drawer));
        JsonArray drawers = new JsonArray();
        drawers.add(d);
        o.add("mDrawerDataList", drawers);
        JsonArray sticks = new JsonArray();
        if (joystick != null) {
            JsonObject stick = json(joystick);
            // Pushing it further up keeps the player running.
            stick.addProperty("forwardLock", true);
            stick.addProperty("absolute", false);
            sticks.add(stick);
        }
        o.add("mJoystickDataList", sticks);
        return Json.GSON.toJson(o);
    }

    private JsonObject json(Button b) {
        JsonObject o = new JsonObject();
        o.addProperty("name", b.label);
        JsonArray keys = new JsonArray();
        for (int i = 0; i < 4; i++) {
            keys.add(i < b.keys.length ? b.keys[i] : 0);
        }
        o.add("keycodes", keys);
        o.addProperty("dynamicX", b.parts ? part(b.x, "width") : place(b.side, b.x, "width"));
        o.addProperty("dynamicY", b.parts ? part(b.y, "height") : place(b.level, b.y, "height"));
        o.addProperty("width", b.width * scale);
        o.addProperty("height", b.height * scale);
        o.addProperty("isToggle", b.toggle);
        o.addProperty("isSwipeable", b.swipe);
        o.addProperty("passThruEnabled", b.aim);
        o.addProperty("displayInGame", b.inGame);
        o.addProperty("displayInMenu", b.inMenu);
        o.addProperty("opacity", opacity);
        o.addProperty("bgColor", style.fill(b.role));
        o.addProperty("strokeColor", style.stroke(b.role));
        o.addProperty("strokeWidth", style.strokeWidth);
        o.addProperty("cornerRadius", radius(b));
        return o;
    }

    private static String part(float share, String length) {
        return String.format(Locale.ROOT, "${screen_%s} * %.5f", length, share);
    }

    /** The engine works these formulas out on the phone; px() turns dp into its pixels. */
    private String place(Side side, float distance, String length) {
        String d = String.format(Locale.ROOT, "px(%.2f)", distance * scale);
        return side == Side.START ? d : "${screen_" + length + "} - ${" + length + "} - " + d;
    }
}
