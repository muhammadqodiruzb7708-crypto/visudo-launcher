package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import dev.visudo.launcher.core.Look;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The other animals. Each is a handful of boxes; their pictures are laid out and painted here. */
final class Critter extends Pet {
    /** Units of the boxes along a side of the picture, which is twice as fine. */
    private static final int SHEET = 128;
    private static final int DARK = 0x17100eff;
    private static final int WHITE = 0xfffaf0ff;

    /** What a part does when the animal moves. */
    private enum Role {
        BODY, HEAD, RIGHT_EAR, LEFT_EAR, PAW, TAIL, TAIL_TIP, RIGHT_WING, LEFT_WING
    }

    private record Box(float x, float y, float z, int w, int h, int d, int color, int belly, int u, int v) {
    }

    private static final class Part {
        final Role role;
        final float x;
        final float y;
        final float z;
        final List<Box> boxes = new ArrayList<>();
        Boxes mesh;

        Part(Role role, float x, float y, float z) {
            this.role = role;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    private final Look.Pet kind;
    private final List<Part> parts = new ArrayList<>();
    private final Texture[] fur = new Texture[Face.values().length];
    private final Matrix4 base = new Matrix4();
    private final Matrix4 headBase = new Matrix4();
    private final Matrix4 tmp = new Matrix4();
    private final Matrix4 limb = new Matrix4();
    private float neckY;
    private float neckZ;
    private float tall;
    private int shelfX;
    private int shelfY;
    private int shelfHigh;
    /** The front of the face, for painting: the head, and the muzzle or beak. */
    private Box face;
    private Box muzzle;
    private Box chest;

    Critter(Look.Pet kind) {
        this.kind = kind;
        switch (kind) {
            case CAT -> cat();
            case DOG -> dog();
            case CAPYBARA -> capybara();
            default -> goose();
        }
        for (Part p : parts) {
            Boxes.Builder b = new Boxes.Builder(SHEET, SHEET);
            for (Box o : p.boxes) {
                b.box(o.x, o.y, o.z, o.w, o.h, o.d, o.u, o.v, 0);
            }
            p.mesh = b.at(0, 0, 0);
        }
        for (Face f : Face.values()) {
            fur[f.ordinal()] = new Texture(paint(f));
        }
    }

    // --- the animals ---

    private void cat() {
        int grey = 0x8c8a93ff;
        int stripe = 0x6a6872ff;
        int white = 0xf1ece4ff;
        Part body = part(Role.BODY, 0, 0, 0);
        box(body, -3.5f, 0, -6, 7, 6, 8, grey, white);
        chest = box(body, -3, 0, 1, 6, 8, 4, grey, white);
        head(0, 8, 3.5f, 14);
        Part head = part(Role.HEAD, 0, 0, 0);
        face = box(head, -4, -1, -2, 8, 6, 6, grey, white);
        muzzle = box(head, -1.5f, -1, 4, 3, 2, 1, white, white);
        for (int side = -1; side <= 1; side += 2) {
            Part ear = part(side < 0 ? Role.RIGHT_EAR : Role.LEFT_EAR, side * 2.6f, 5, 1);
            box(ear, -1.5f, 0, -0.5f, 3, 1, 1, stripe, 0xe3a08cff);
            box(ear, side < 0 ? -1.5f : -0.5f, 1, -0.5f, 2, 1, 1, stripe, 0xe3a08cff);
            Part paw = part(Role.PAW, side * 1.8f, 4, 4.6f);
            box(paw, -1, -4, -1, 2, 4, 2, grey, white);
            Part foot = part(Role.PAW, side * 3.4f, 0, 0);
            box(foot, -1, 0, -3, 2, 3, 5, stripe, white);
        }
        Part tail = part(Role.TAIL, 0, 1.5f, -5.5f);
        box(tail, -1, -1, -5, 2, 2, 5, grey, stripe);
        Part tip = part(Role.TAIL_TIP, 0, 1.5f, -10);
        box(tip, -1, -1, -1, 2, 6, 2, stripe, white);
    }

    private void dog() {
        int fox = 0xc98a45ff;
        int deep = 0xa66c31ff;
        int cream = 0xf3e2c4ff;
        Part body = part(Role.BODY, 0, 0, 0);
        box(body, -4, 0, -6, 8, 7, 8, fox, cream);
        chest = box(body, -3.5f, 0, 1, 7, 9, 4, fox, cream);
        head(0, 8.5f, 3.5f, 15.5f);
        Part head = part(Role.HEAD, 0, 0, 0);
        face = box(head, -4, -1, -2, 8, 7, 6, fox, cream);
        muzzle = box(head, -2, -1, 4, 4, 3, 2, cream, cream);
        for (int side = -1; side <= 1; side += 2) {
            Part ear = part(side < 0 ? Role.RIGHT_EAR : Role.LEFT_EAR, side * 2.7f, 6, 1);
            box(ear, -1.5f, 0, -0.5f, 3, 1, 1, deep, 0xe8b793ff);
            box(ear, -1, 1, -0.5f, 2, 1, 1, deep, 0xe8b793ff);
            Part paw = part(Role.PAW, side * 2.1f, 4, 4.4f);
            box(paw, -1.5f, -4, -1, 3, 4, 3, fox, cream);
            Part foot = part(Role.PAW, side * 3.8f, 0, 0);
            box(foot, -1.5f, 0, -3, 3, 3, 6, deep, cream);
        }
        Part tail = part(Role.TAIL, 0, 6, -5.5f);
        box(tail, -1.5f, 0, -1.5f, 3, 4, 3, fox, cream);
        box(tail, -1.5f, 3, 0.5f, 3, 2, 3, cream, cream);
    }

    private void capybara() {
        int brown = 0x93683eff;
        int deep = 0x7a5432ff;
        int light = 0xb48a5cff;
        Part body = part(Role.BODY, 0, 0, 0);
        chest = box(body, -5, 0, -8, 10, 8, 13, brown, light);
        head(0, 7.5f, 4, 15.5f);
        Part head = part(Role.HEAD, 0, 0, 0);
        face = box(head, -3, -1, -2, 6, 6, 6, brown, light);
        muzzle = box(head, -2.5f, -1, 4, 5, 4, 3, deep, light);
        // A tangerine: it has been there for hours.
        box(head, -1.5f, 5, -0.5f, 3, 2, 3, 0xf08a24ff, 0xe37a18ff);
        box(head, -0.5f, 7, 0.5f, 1, 1, 1, 0x4f8a3aff, 0x4f8a3aff);
        for (int side = -1; side <= 1; side += 2) {
            Part ear = part(side < 0 ? Role.RIGHT_EAR : Role.LEFT_EAR, side * 3, 4.4f, -0.6f);
            box(ear, -0.5f, 0, -0.5f, 1, 2, 1, deep, deep);
            Part paw = part(Role.PAW, side * 3, 2, 4);
            box(paw, -1, -2, -1, 2, 2, 3, deep, deep);
            Part foot = part(Role.PAW, side * 4.6f, 0, -4);
            box(foot, -1, 0, -2, 2, 2, 5, deep, deep);
        }
    }

    private void goose() {
        int white = 0xf4f1eaff;
        int shade = 0xd9d5ccff;
        int orange = 0xee8f22ff;
        Part body = part(Role.BODY, 0, 0, 0);
        chest = box(body, -3.5f, 1, -6, 7, 6, 10, white, shade);
        head(0, 6, 3, 18);
        Part head = part(Role.HEAD, 0, 0, 0);
        box(head, -1, -2, -1, 2, 8, 2, white, shade);
        face = box(head, -1.5f, 6, -1.5f, 3, 4, 5, white, white);
        muzzle = box(head, -1, 6, 3.5f, 2, 2, 3, orange, 0xc9701aff);
        Part right = part(Role.RIGHT_WING, -3.5f, 6, 2);
        box(right, -1, -4, -7, 1, 4, 8, shade, shade);
        Part left = part(Role.LEFT_WING, 3.5f, 6, 2);
        box(left, 0, -4, -7, 1, 4, 8, shade, shade);
        for (int side = -1; side <= 1; side += 2) {
            Part foot = part(Role.PAW, side * 1.8f, 1, 1);
            box(foot, -1, -1, -1, 2, 1, 4, orange, orange);
        }
        Part tail = part(Role.TAIL, 0, 5, -6);
        box(tail, -2, 0, -2, 4, 2, 3, white, shade);
    }

    private void head(float x, float y, float z, float top) {
        neckY = y;
        neckZ = z;
        tall = top;
    }

    private Part part(Role role, float x, float y, float z) {
        Part p = new Part(role, x, y, z);
        parts.add(p);
        return p;
    }

    /** Adds a box to a limb and finds a free place for it on the sheet. */
    private Box box(Part to, float x, float y, float z, int w, int h, int d, int color, int belly) {
        int wide = 2 * (w + d);
        int high = h + d;
        if (shelfX + wide > SHEET) {
            shelfX = 0;
            shelfY += shelfHigh;
            shelfHigh = 0;
        }
        Box b = new Box(x, y, z, w, h, d, color, belly, shelfX, shelfY);
        shelfX += wide;
        shelfHigh = Math.max(shelfHigh, high);
        to.boxes.add(b);
        return b;
    }

    // --- pictures ---

    private Pixmap paint(Face f) {
        Pixmap p = new Pixmap(SHEET * 2, SHEET * 2, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        Random r = new Random(4);
        for (Part part : parts) {
            for (Box b : part.boxes) {
                int u = b.u * 2;
                int v = b.v * 2;
                int side = b.d * 2;
                fill(p, r, u, v, 4 * (b.w + b.d), 2 * (b.h + b.d), b.color);
                fill(p, r, u + side + b.w * 2, v, b.w * 2, side, b.belly);
                // Light creeps up from below, in an uneven edge.
                for (int x = 0; x < 4 * (b.w + b.d); x++) {
                    int up = Math.min(b.h, 1 + r.nextInt(3));
                    fill(p, r, u + x, v + side + b.h * 2 - up, 1, up, Blocks.shade(b.belly, 0.9f));
                    if (b.h > 3) {
                        fill(p, r, u + x, v + side, 1, 1 + r.nextInt(2), Blocks.shade(b.color, 0.86f));
                    }
                }
            }
        }
        switch (kind) {
            case CAT -> catFace(p, r, f);
            case DOG -> dogFace(p, r, f);
            case CAPYBARA -> capybaraFace(p, f);
            default -> gooseFace(p, f);
        }
        return p;
    }

    /** The left edge of a box's front on the sheet, in its own fine dots. */
    private static int frontX(Box b) {
        return (b.u + b.d) * 2;
    }

    private static int frontY(Box b) {
        return (b.v + b.d) * 2;
    }

    private void catFace(Pixmap p, Random r, Face f) {
        int x = frontX(face);
        int y = frontY(face);
        fill(p, r, frontX(chest) + 2, frontY(chest) + 2, 8, 14, 0xf1ece4ff);
        // Stripes on the forehead and the back.
        for (int i : new int[] {5, 8, 10}) {
            fill(p, r, x + i, y, 1, i == 8 ? 4 : 3, 0x5c5a64ff);
        }
        for (int i = 2; i < 14; i += 4) {
            fill(p, r, (face.u + face.d) * 2, face.v * 2 + i - 2, 16, 1, 0x6a6872ff);
        }
        fill(p, r, x + 4, y + 8, 8, 4, 0xf1ece4ff);
        eyes(p, x + 2, x + 11, y + 4, 0x9fd06aff, f);
        int mx = frontX(muzzle);
        int my = frontY(muzzle);
        fill(p, r, mx, my, 6, 4, 0xf8f4ecff);
        p.drawPixel(mx + 2, my, 0xe88f97ff);
        p.drawPixel(mx + 3, my, 0xe88f97ff);
        mouth(p, mx, my + 1, f);
        for (int i = 0; i < 2; i++) {
            p.drawPixel(x + 1, y + 8 + i * 2, 0xffffffff);
            p.drawPixel(x + 14, y + 8 + i * 2, 0xffffffff);
        }
    }

    private void dogFace(Pixmap p, Random r, Face f) {
        int x = frontX(face);
        int y = frontY(face);
        fill(p, r, frontX(chest) + 2, frontY(chest) + 3, 10, 15, 0xf3e2c4ff);
        fill(p, r, x, y + 9, 16, 5, 0xf3e2c4ff);
        // Two light spots above the eyes: they do half of the talking.
        fill(p, r, x + 3, y + 3, 2, 1, 0xf3e2c4ff);
        fill(p, r, x + 11, y + 3, 2, 1, 0xf3e2c4ff);
        eyes(p, x + 2, x + 11, y + 5, 0x6a3f1eff, f);
        int mx = frontX(muzzle);
        int my = frontY(muzzle);
        fill(p, r, mx, my, 8, 6, 0xf7ead2ff);
        for (int i = 2; i < 6; i++) {
            p.drawPixel(mx + i, my, 0x241a18ff);
            if (i > 2 && i < 5) {
                p.drawPixel(mx + i, my + 1, 0x241a18ff);
            }
        }
        mouth(p, mx + 1, my + 2, f);
        if (f == Face.LAUGHING) {
            fill(p, r, mx + 3, my + 4, 2, 2, 0xe8737fff);
        }
    }

    private void capybaraFace(Pixmap p, Face f) {
        // Its eyes sit high and at the sides. Nothing on earth can startle it.
        boolean shut = f == Face.BLINK || f == Face.LAUGHING;
        int y = frontY(face) + 2;
        int left = face.u * 2 + face.d * 2 - 4;
        int right = (face.u + face.d + face.w) * 2 + 1;
        for (int at : new int[] {left, right, frontX(face), frontX(face) + 10}) {
            boolean front = at >= frontX(face) && at < right;
            int wide = front ? 2 : 3;
            for (int i = 0; i < wide; i++) {
                p.drawPixel(at + i, y, shut ? 0x7a5432ff : 0x5c3d24ff);
                p.drawPixel(at + i, y + 1, DARK);
                if (!shut) {
                    p.drawPixel(at + i, y + 2, i == 0 && !front ? WHITE : DARK);
                }
            }
        }
        int mx = frontX(muzzle);
        int my = frontY(muzzle);
        p.drawPixel(mx + 2, my + 2, DARK);
        p.drawPixel(mx + 3, my + 2, DARK);
        p.drawPixel(mx + 6, my + 2, DARK);
        p.drawPixel(mx + 7, my + 2, DARK);
        for (int i = 3; i < 7; i++) {
            p.drawPixel(mx + i, my + 6, 0x4a301cff);
        }
        p.drawPixel(mx + 2, my + (f == Face.LAUGHING ? 5 : 6), 0x4a301cff);
        p.drawPixel(mx + 7, my + (f == Face.LAUGHING ? 5 : 6), 0x4a301cff);
    }

    private void gooseFace(Pixmap p, Face f) {
        int y = frontY(face) + 2;
        // Eyes on both sides of the head, and a brow that means trouble.
        int right = face.u * 2 + face.d * 2 - 4;
        int left = (face.u + face.d + face.w) * 2 + 2;
        for (int at : new int[] {right, left}) {
            boolean shut = f == Face.BLINK;
            for (int i = 0; i < 2; i++) {
                p.drawPixel(at + i, y + 1, shut ? 0xd9d5ccff : DARK);
                p.drawPixel(at + i, y + 2, DARK);
            }
            if (!shut) {
                p.drawPixel(at, y + 1, WHITE);
            }
            if (f == Face.STARTLED || f == Face.LAUGHING) {
                int in = at == right ? 1 : -1;
                p.drawPixel(at + (at == right ? 0 : 1), y - 1, 0x4a4640ff);
                p.drawPixel(at + (at == right ? 0 : 1) + in, y, 0x4a4640ff);
            }
        }
        int fx = frontX(face);
        p.drawPixel(fx, y + 1, DARK);
        p.drawPixel(fx, y + 2, DARK);
        p.drawPixel(fx + 5, y + 1, DARK);
        p.drawPixel(fx + 5, y + 2, DARK);
        int mx = frontX(muzzle);
        int my = frontY(muzzle);
        for (int i = 0; i < 4; i++) {
            p.drawPixel(mx + i, my + 2, f == Face.STARTLED || f == Face.LAUGHING ? 0x5a2320ff : 0xb86412ff);
        }
    }

    private static void eyes(Pixmap p, int right, int left, int y, int color, Face f) {
        for (int x : new int[] {right, left}) {
            if (f == Face.BLINK || f == Face.LAUGHING) {
                int bend = f == Face.BLINK ? 0 : 1;
                p.drawPixel(x, y + 2 + bend, DARK);
                p.drawPixel(x + 1, y + 2, DARK);
                p.drawPixel(x + 2, y + 2 + bend, DARK);
                continue;
            }
            boolean wide = f == Face.STARTLED;
            for (int i = wide ? -1 : 0; i < (wide ? 4 : 3); i++) {
                for (int j = wide ? -1 : 0; j < 4; j++) {
                    p.drawPixel(x + i, y + j, wide ? WHITE : color);
                }
            }
            for (int j = wide ? 1 : 0; j < (wide ? 3 : 4); j++) {
                p.drawPixel(x + 1, y + j, DARK);
            }
            p.drawPixel(x, y, WHITE);
        }
    }

    /** Six dots wide: a small w, or wide open. */
    private static void mouth(Pixmap p, int x, int y, Face f) {
        int line = 0x7a5a4cff;
        if (f == Face.STARTLED || f == Face.LAUGHING) {
            for (int i = 1; i < 5; i++) {
                for (int j = 0; j < 3; j++) {
                    p.drawPixel(x + i, y + j, j == 2 && f == Face.LAUGHING ? 0xe8737fff : 0x5a2320ff);
                }
            }
            return;
        }
        p.drawPixel(x + 1, y, line);
        p.drawPixel(x + 2, y + 1, line);
        p.drawPixel(x + 3, y + 1, line);
        p.drawPixel(x + 4, y, line);
    }

    // --- moving ---

    @Override
    float top() {
        return tall * PIXEL + jump();
    }

    @Override
    void render(ShaderProgram shader, float x, float y, float z, float turn) {
        fur[face().ordinal()].bind(0);
        shader.setUniformi("u_texture", 0);
        boolean calm = kind == Look.Pet.CAPYBARA;
        float fright = calm ? 0 : fright();
        float joy = joy() * (calm ? 0.35f : 1);
        float air = jump() * (calm ? 0.25f : 1);
        float breath = MathUtils.sin(time * (calm ? 1.7f : 2.9f)) * 0.012f;
        base.setToTranslation(x, y + air, z).rotate(0, 1, 0, turn)
                .scale(PIXEL * (1 + pressed * 0.02f), PIXEL * (1 + breath - pressed * 0.045f + air * 0.12f + fright * 0.06f), PIXEL);
        float nod = 8 * pressed + MathUtils.sin(time * 0.9f) * 1.5f;
        float tilt = -6 * pressed + joy * MathUtils.sin(mood * 9) * 8 * (1 - fright);
        if (kind == Look.Pet.DOG) {
            // It has heard something and does not understand it.
            tilt += 17 * MathUtils.clamp(MathUtils.sin(time * 0.43f) * 5 - 3.6f, 0, 1);
        }
        headBase.set(base).translate(0, neckY, neckZ).rotate(0, 1, 0, look * (1 - pressed)).rotate(1, 0, 0, nod - fright * 10).rotate(0, 0, 1, tilt);
        float twitch = MathUtils.clamp(MathUtils.sin(time * 1.7f) * 12 - 11, 0, 1) * MathUtils.sin(time * 34) * 14;
        float wag = kind == Look.Pet.DOG ? MathUtils.sin(time * (6 + 14 * joy)) * (10 + 26 * joy) : MathUtils.sin(time * 1.3f) * 16;
        float flap = kind == Look.Pet.GOOSE && mood < 1.5f ? Math.abs(MathUtils.sin(mood * 17)) * 95 * MathUtils.clamp(1.5f - mood, 0, 1) : 2;
        for (Part p : parts) {
            switch (p.role) {
                case HEAD -> draw(shader, p, headBase, 0, 0, 0);
                case RIGHT_EAR -> draw(shader, p, headBase, -pressed * 24 + twitch, 0, 8 * pressed + fright * 14);
                case LEFT_EAR -> draw(shader, p, headBase, -pressed * 24, 0, -8 * pressed - fright * 14);
                case PAW -> draw(shader, p, base, -air * 80, 0, 0);
                case TAIL -> draw(shader, p, base, 0, wag, 0);
                case TAIL_TIP -> {
                    // The end hangs on the tail and curls by itself.
                    tmp.set(base).translate(0, 1.5f, -5.5f).rotate(0, 1, 0, wag);
                    limb.set(tmp).translate(0, 0, -4.5f);
                    p.mesh.draw(shader, limb, tmp, 0, 0, MathUtils.sin(time * 1.9f) * 18);
                }
                case RIGHT_WING -> draw(shader, p, base, 0, 0, -flap);
                case LEFT_WING -> draw(shader, p, base, 0, 0, flap);
                default -> draw(shader, p, base, 0, 0, 0);
            }
        }
    }

    private void draw(ShaderProgram shader, Part p, Matrix4 on, float rx, float ry, float rz) {
        tmp.set(on).translate(p.x, p.y, p.z);
        limb.set(tmp);
        p.mesh.draw(shader, limb, tmp, rx, ry, rz);
    }

    @Override
    public void dispose() {
        for (Texture t : fur) {
            t.dispose();
        }
        parts.forEach(p -> p.mesh.dispose());
    }
}
