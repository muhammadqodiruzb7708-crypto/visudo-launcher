package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;

/** The player's figure: six boxes with a second layer, dressed in a skin of the usual 64x64 layout. */
final class Avatar implements Disposable {
    static final float PIXEL = 1.875f / 32f;
    /** Height of the bench the figure sits on. */
    static final float SEAT = 0.46f;
    private static final float WAVE_SECONDS = 1.9f;
    private static final float STROKE_SECONDS = 7;

    private Texture skin;
    private Boxes head;
    private Boxes body;
    private Boxes rightArm;
    private Boxes leftArm;
    private Boxes rightLeg;
    private Boxes leftLeg;
    private final Matrix4 base = new Matrix4();
    private final Matrix4 tmp = new Matrix4();
    private float time;
    private float yaw;
    private float pitch;
    private float turn;
    private float wave = WAVE_SECONDS;
    /** 1 sitting on the bench, 0 standing in front of it. */
    private float sitting = 1;
    /** How far the hand is on its way along the rabbit's back, 0..1. */
    private float stroke;
    /** The hand lies still on the rabbit; when somebody taps him he is stroked for this many seconds more. */
    private float strokes;
    private float active;

    Avatar() {
        dress(DefaultSkin.draw(), false);
    }

    /** Takes over the picture. Old 64x32 skins are brought to the new layout. */
    void dress(Pixmap picture, boolean slim) {
        Pixmap p = picture;
        if (picture.getWidth() == picture.getHeight() * 2) {
            int k = picture.getWidth() / 64;
            p = new Pixmap(64 * k, 64 * k, Pixmap.Format.RGBA8888);
            p.setBlending(Pixmap.Blending.None);
            p.drawPixmap(picture, 0, 0);
            p.drawPixmap(picture, 16 * k, 48 * k, 0, 16 * k, 16 * k, 16 * k);
            p.drawPixmap(picture, 32 * k, 48 * k, 40 * k, 16 * k, 16 * k, 16 * k);
            picture.dispose();
        }
        dispose();
        skin = new Texture(p);
        skin.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        p.dispose();
        int arm = slim ? 3 : 4;
        head = limb(0, 24, -4, 0, -4, 8, 8, 8, 0, 0, 32, 0);
        body = limb(0, 24, -4, -12, -2, 8, 12, 4, 16, 16, 16, 32);
        rightArm = limb(-5, 22, slim ? -2 : -3, -10, -2, arm, 12, 4, 40, 16, 40, 32);
        leftArm = limb(5, 22, -1, -10, -2, arm, 12, 4, 32, 48, 48, 48);
        rightLeg = limb(-2, 12, -2, -12, -2, 4, 12, 4, 0, 16, 0, 32);
        leftLeg = limb(2, 12, -2, -12, -2, 4, 12, 4, 16, 48, 0, 48);
    }

    private static Boxes limb(float jointX, float jointY, float x, float y, float z, int w, int h, int d, int u, int v, int u2, int v2) {
        return new Boxes.Builder(64, 64).box(x, y, z, w, h, d, u, v, 0)
                .box(x, y, z, w, h, d, u2, v2, w == 8 && h == 8 ? 0.5f : 0.27f).at(jointX, jointY, 0);
    }

    void wave() {
        if (wave >= WAVE_SECONDS) {
            wave = 0;
        }
    }

    void stroke() {
        strokes = STROKE_SECONDS;
    }

    /**
     * @param lookX where the pointer is relative to the figure, -1 left .. 1 right
     * @param lookY -1 down .. 1 up
     * @param calm 0 while somebody moves the pointer, up to 1 when nobody has for a while: then it looks around, or at the rabbit it strokes
     * @param stand true to get up and show the whole skin
     */
    void update(float dt, float lookX, float lookY, float calm, boolean stand) {
        time += dt;
        wave += dt;
        float ease = 1 - (float) Math.exp(-5 * dt);
        sitting += ((stand ? 0 : 1) - sitting) * ease;
        float rabbit = calm * sitting;
        yaw += (MathUtils.lerp(MathUtils.clamp(lookX, -1, 1) * 46, MathUtils.lerp(5 + MathUtils.sin(time * 0.23f) * 16, -34, active), rabbit) - yaw) * ease;
        pitch += (MathUtils.lerp(MathUtils.clamp(-lookY, -1, 1) * 24, MathUtils.lerp(-4, 17, active), rabbit) - pitch) * ease;
        turn += ((stand ? -14 + MathUtils.sin(time * 0.45f) * 26 : -7) - turn) * ease;
        // Forward slowly with the fur, then back a little above it.
        float phase = time * 0.42f % 1;
        stroke = phase < 0.62f ? phase / 0.62f : 1 - (phase - 0.62f) / 0.38f;
        strokes -= dt;
        active += ((strokes > 0 ? 1 : 0) - active) * (1 - (float) Math.exp(-3 * dt));
        stroke = MathUtils.lerp(0.62f, stroke * stroke * (3 - 2 * stroke), active);
    }

    /** 0..1: how hard the hand presses on the rabbit right now. */
    float petting() {
        float phase = time * 0.42f % 1;
        return active * sitting * (phase < 0.62f ? MathUtils.sin(phase / 0.62f * MathUtils.PI) : 0);
    }

    /** Height of the top of the head, for the name above it. */
    float top() {
        return 32 * PIXEL + sitting * (SEAT - 12 * PIXEL);
    }

    float forward() {
        return (1 - sitting) * 0.75f;
    }

    void render(ShaderProgram shader, float x, float y, float z) {
        skin.bind(0);
        shader.setUniformi("u_texture", 0);
        float breath = MathUtils.sin(time * 1.9f);
        float rest = sitting;
        base.setToTranslation(x, y + rest * (SEAT - 10.2f * PIXEL), z + forward()).rotate(0, 1, 0, turn)
                .rotate(0, 0, 1, 3.5f * rest).scale(PIXEL, PIXEL, PIXEL);
        body.draw(shader, base, tmp, 0, 0, 0);
        // Seen from the front, legs that point straight at the camera would vanish: they hang down a little.
        float knee = -70 * rest;
        float dangle = MathUtils.sin(time * 1.4f) * 3 * rest;
        rightLeg.draw(shader, base, tmp, knee + dangle, 0, -0.5f - 6 * rest);
        leftLeg.draw(shader, base, tmp, knee - dangle, 0, 0.5f + 6 * rest);
        head.draw(shader, base, tmp, pitch + breath * 0.8f, yaw, 0);

        float swing = MathUtils.sin(time * 1.1f) * 2.2f;
        leftArm.draw(shader, base, tmp, swing * (1 - rest) - 32 * rest, 0, 3.5f + breath * 1.4f);
        float k = 0;
        if (wave < WAVE_SECONDS) {
            k = MathUtils.clamp(Math.min(wave, WAVE_SECONDS - wave) * 4.5f, 0, 1);
            k = k * k * (3 - 2 * k);
        }
        // The hand strokes from the rabbit's forehead to its back.
        float lift = time * 0.42f % 1 >= 0.62f ? 7 * active : 0;
        float petX = MathUtils.lerp(-24, 12, stroke) * rest;
        float petZ = -(78 + lift + MathUtils.sin(stroke * MathUtils.PI) * 4) * rest;
        rightArm.draw(shader, base, tmp, (petX - swing * (1 - rest)) * (1 - k), 0,
                MathUtils.lerp(petZ - (3.5f + breath * 1.4f) * (1 - rest), -(149 + MathUtils.sin(wave * 13) * 15), k));
    }

    @Override
    public void dispose() {
        if (skin != null) {
            skin.dispose();
            for (Boxes b : new Boxes[] {head, body, rightArm, leftArm, rightLeg, leftLeg}) {
                b.dispose();
            }
            skin = null;
        }
    }
}
