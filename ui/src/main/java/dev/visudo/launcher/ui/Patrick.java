package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import java.util.Random;

/** Patrick, a brown rabbit, the first of the animals. He likes being stroked. */
final class Patrick extends Pet {
    private static final int BROWN = 0x8b5a34ff;
    private static final int DEEP = 0x6d4326ff;
    private static final int CREAM = 0xe9cfa6ff;
    private static final int INNER = 0xe3a08cff;
    private static final int NOSE = 0xd9776fff;

    private final Texture[] fur = new Texture[Face.values().length];
    private final Boxes body = new Boxes.Builder(64, 48).box(-4, 0, -6, 8, 7, 10, 0, 0, 0).box(-3, 1, 4, 6, 5, 1, 0, 26, 0).at(0, 0, 0);
    private final Boxes head = new Boxes.Builder(64, 48).box(-3.5f, -2, -2, 7, 6, 6, 36, 0, 0).box(-2, -2, 4, 4, 3, 1, 36, 12, 0).at(0, 8, 3.5f);
    private final Boxes rightEar = ear();
    private final Boxes leftEar = ear();
    private final Boxes rightFoot = new Boxes.Builder(64, 48).box(-1.5f, 0, -1, 3, 2, 6, 0, 17, 0).at(-3.4f, 0, 0);
    private final Boxes leftFoot = new Boxes.Builder(64, 48).box(-1.5f, 0, -1, 3, 2, 6, 0, 17, 0).at(3.4f, 0, 0);
    private final Boxes rightPaw = new Boxes.Builder(64, 48).box(-1, -4, -1, 2, 4, 2, 18, 17, 0).at(-1.8f, 4, 4.8f);
    private final Boxes leftPaw = new Boxes.Builder(64, 48).box(-1, -4, -1, 2, 4, 2, 18, 17, 0).at(1.8f, 4, 4.8f);
    private final Boxes tail = new Boxes.Builder(64, 48).box(-2, -2, -2, 4, 4, 3, 26, 17, 0).at(0, 3, -6.5f);
    private final Matrix4 base = new Matrix4();
    private final Matrix4 headBase = new Matrix4();
    private final Matrix4 tmp = new Matrix4();
    private final Matrix4 earBase = new Matrix4();

    Patrick() {
        for (Face f : Face.values()) {
            fur[f.ordinal()] = new Texture(picture(f));
        }
    }

    private static Boxes ear() {
        return new Boxes.Builder(64, 48).box(-1.5f, 0, -0.5f, 3, 8, 1, 50, 14, 0).at(0, 0, 0);
    }

    @Override
    float top() {
        return 19.5f * PIXEL + jump();
    }

    @Override
    void render(ShaderProgram shader, float x, float y, float z, float turn) {
        fur[face().ordinal()].bind(0);
        float fright = fright();
        float joy = joy();
        shader.setUniformi("u_texture", 0);
        float breath = MathUtils.sin(time * 3.1f) * 0.012f;
        float air = jump();
        base.setToTranslation(x, y + air, z).rotate(0, 1, 0, turn)
                .scale(PIXEL * (1 + pressed * 0.02f), PIXEL * (1 + breath - pressed * 0.055f + air * 0.12f + fright * 0.06f), PIXEL);
        body.draw(shader, base, tmp, 0, 0, 0);
        float kick = air * 80;
        rightFoot.draw(shader, base, tmp, kick, 0, 0);
        leftFoot.draw(shader, base, tmp, kick, 0, 0);
        rightPaw.draw(shader, base, tmp, -kick, 0, 0);
        leftPaw.draw(shader, base, tmp, -kick, 0, 0);
        tail.draw(shader, base, tmp, 0, MathUtils.sin(time * (9 + 14 * joy)) * 10 * Math.max(joy * 1.6f, MathUtils.clamp(MathUtils.sin(time * 0.7f) * 3 - 1.6f, 0, 1)), 0);

        // He leans his head into the hand and closes his eyes a little: the ears go back.
        float nod = 9 * pressed + MathUtils.sin(time * 0.9f) * 1.5f;
        headBase.set(base).translate(0, 8, 3.5f).rotate(0, 1, 0, look * (1 - pressed)).rotate(1, 0, 0, nod).rotate(0, 0, 1, -7 * pressed + joy * MathUtils.sin(mood * 9) * 8 * (1 - fright))
                .translate(0, -8, -3.5f);
        head.draw(shader, headBase, tmp, 0, 0, 0);
        float twitch = MathUtils.clamp(MathUtils.sin(time * 1.7f) * 12 - 11, 0, 1) * MathUtils.sin(time * 34) * 14;
        earBase.set(headBase).translate(-1.9f, 11.8f, 3.2f);
        rightEar.draw(shader, earBase, tmp, -9 - pressed * 30 + twitch + fright * 16, 8, 9 + pressed * 9 - fright * 8 + joy * MathUtils.sin(mood * 16) * 6);
        earBase.set(headBase).translate(1.9f, 11.8f, 3.2f);
        leftEar.draw(shader, earBase, tmp, -9 - pressed * 24 + fright * 16, -8, -9 - pressed * 6 + fright * 8 + joy * MathUtils.sin(mood * 16 + 1) * 6);
    }

    /** The unfolded fur in half pixels: twice as fine as the boxes are measured, so that the face has room for detail. */
    private static Pixmap picture(Face face) {
        Pixmap p = new Pixmap(128, 96, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        Random r = new Random(4);
        fill(p, r, 0, 0, 128, 96, BROWN);
        // Body 8x7x10 at 0,0: darker along the back, light below.
        fill(p, r, 20, 0, 16, 20, DEEP);
        fill(p, r, 36, 0, 16, 20, CREAM);
        for (int x = 0; x < 72; x++) {
            fill(p, r, x, 20, 1, 2 + r.nextInt(3), DEEP);
            int light = 29 + r.nextInt(3);
            fill(p, r, x, light, 1, 34 - light, 0xb98a5cff);
        }
        // Chest 6x5x1 at 0,26.
        fill(p, r, 0, 52, 28, 12, CREAM);
        // Feet 3x2x6 at 0,17 and paws 2x4x2 at 18,17: light toes.
        fill(p, r, 0, 34, 36, 16, 0x9a683eff);
        fill(p, r, 12, 46, 6, 4, CREAM);
        for (int x : new int[] {13, 15}) {
            p.drawPixel(x, 48, 0xb48a5cff);
            p.drawPixel(x, 49, 0xb48a5cff);
        }
        fill(p, r, 36, 34, 16, 12, 0x9a683eff);
        fill(p, r, 36, 43, 16, 3, CREAM);
        // Tail 4x4x3 at 26,17.
        fill(p, r, 52, 34, 28, 14, 0xf4e6cdff);
        // Head 7x6x6 at 36,0: the front is 14 wide and 12 high at 84,12; the muzzle covers its lower middle.
        fill(p, r, 84, 0, 14, 12, DEEP);
        fill(p, r, 84, 12, 14, 12, BROWN);
        fill(p, r, 84, 12, 14, 2, DEEP);
        fill(p, r, 90, 12, 2, 6, 0xc79a69ff);
        fill(p, r, 84, 20, 14, 4, 0xd9b888ff);
        eye(p, 85, 14, 85, face);
        eye(p, 94, 14, 94, face);
        if (face == Face.LAUGHING) {
            fill(p, r, 84, 19, 3, 1, 0xe08f7cff);
            fill(p, r, 95, 19, 3, 1, 0xe08f7cff);
        }
        // The sides of the head carry the corner of the eye.
        fill(p, r, 72, 20, 12, 4, 0xb98a5cff);
        fill(p, r, 98, 20, 12, 4, 0xb98a5cff);
        // Muzzle 4x3x1 at 36,12: the front is at 74,26.
        fill(p, r, 72, 24, 20, 8, CREAM);
        for (int x = 76; x <= 79; x++) {
            p.drawPixel(x, 26, x == 76 || x == 79 ? 0xe5988dff : NOSE);
        }
        p.drawPixel(77, 27, NOSE);
        p.drawPixel(78, 27, NOSE);
        int mouth = 0x9a6a4cff;
        p.drawPixel(77, 28, mouth);
        p.drawPixel(78, 28, mouth);
        p.drawPixel(76, 29, mouth);
        p.drawPixel(79, 29, mouth);
        p.drawPixel(75, 28, mouth);
        p.drawPixel(80, 28, mouth);
        if (face == Face.LAUGHING || face == Face.STARTLED) {
            // An open mouth: round when he is startled, wide with two teeth when he laughs.
            boolean wide = face == Face.LAUGHING;
            for (int x = wide ? 75 : 77; x <= (wide ? 80 : 78); x++) {
                for (int y = 28; y <= (wide && (x == 75 || x == 80) ? 28 : 30); y++) {
                    p.drawPixel(x, y, 0x5a2320ff);
                }
            }
            if (wide) {
                p.drawPixel(77, 28, 0xfffaf0ff);
                p.drawPixel(78, 28, 0xfffaf0ff);
                p.drawPixel(77, 30, 0xd9606aff);
                p.drawPixel(78, 30, 0xd9606aff);
            }
        }
        // Ears 3x8x1 at 50,14: the front is pink inside.
        fill(p, r, 100, 28, 16, 18, DEEP);
        fill(p, r, 102, 30, 6, 16, BROWN);
        fill(p, r, 103, 32, 4, 13, INNER);
        fill(p, r, 104, 31, 2, 1, INNER);
        return p;
    }

    /** Big dark eyes with a spark of light. */
    private static void eye(Pixmap p, int x, int y, int spark, Face face) {
        if (face == Face.BLINK || face == Face.LAUGHING) {
            int low = face == Face.BLINK ? y + 2 : y + 1;
            p.drawPixel(x, low + (face == Face.BLINK ? 0 : 1), 0x2a1812ff);
            p.drawPixel(x + 1, low, 0x2a1812ff);
            p.drawPixel(x + 2, low + (face == Face.BLINK ? 0 : 1), 0x2a1812ff);
            return;
        }
        if (face == Face.STARTLED) {
            for (int i = -1; i < 4; i++) {
                for (int j = -1; j < 5; j++) {
                    p.drawPixel(x + i, y + j, 0xfffaf0ff);
                }
            }
            for (int i = 0; i < 3; i++) {
                for (int j = 1; j < 4; j++) {
                    p.drawPixel(x + i, y + j, 0x17100eff);
                }
            }
            p.drawPixel(x, y + 1, 0xffffffff);
            return;
        }
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 4; j++) {
                p.drawPixel(x + i, y + j, j == 3 ? 0x4a2a1aff : 0x17100eff);
            }
        }
        p.drawPixel(spark, y, 0xffffffff);
        p.drawPixel(spark + 1, y, 0xffffffff);
        p.drawPixel(spark, y + 1, 0xffffffff);
        p.drawPixel(x + 2, y + 2, 0x8a5a3cff);
    }

    @Override
    public void dispose() {
        for (Texture t : fur) {
            t.dispose();
        }
        for (Boxes b : new Boxes[] {body, head, rightEar, leftEar, rightFoot, leftFoot, rightPaw, leftPaw, tail}) {
            b.dispose();
        }
    }
}
