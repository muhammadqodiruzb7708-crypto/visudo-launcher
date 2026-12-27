package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import dev.visudo.launcher.core.Look;
import java.util.Random;

/** The animal beside the player. Tapped, it cries out, jumps up with wide eyes, and then laughs. */
abstract class Pet implements Disposable {
    static final float PIXEL = 0.050f;
    private static final float HOP_SECONDS = 0.55f;
    /** How long the fright lasts, and when the laughing is over. */
    private static final float FRIGHT_SECONDS = 0.42f;
    private static final float JOY_SECONDS = 2.3f;

    enum Face {
        USUAL, BLINK, STARTLED, LAUGHING
    }

    float time;
    float pressed;
    float look;
    /** Seconds since it was tapped. */
    float mood = JOY_SECONDS;
    private float hop = HOP_SECONDS;

    static Pet of(Look.Pet kind) {
        return kind == Look.Pet.RABBIT ? new Patrick() : new Critter(kind);
    }

    void hop() {
        if (hop >= HOP_SECONDS) {
            hop = 0;
        }
        mood = 0;
    }

    final Face face() {
        if (mood < FRIGHT_SECONDS) {
            return Face.STARTLED;
        } else if (mood < JOY_SECONDS || pressed > 0.75f) {
            return Face.LAUGHING;
        }
        // Every few seconds, sometimes twice.
        float beat = time % 4.3f;
        return beat < 0.13f || time % 12.9f > 4.6f && beat > 0.3f && beat < 0.42f ? Face.BLINK : Face.USUAL;
    }

    /** 1 right after it was tapped, down to 0 when it has calmed down. */
    final float joy() {
        return MathUtils.clamp((JOY_SECONDS - mood) / 0.5f, 0, 1);
    }

    final float fright() {
        return mood < FRIGHT_SECONDS ? 1 - mood / FRIGHT_SECONDS : 0;
    }

    /** @param petting 0..1, how hard a hand presses
     *  @param lookX -1..1, where the pointer is */
    final void update(float dt, float petting, float lookX) {
        time += dt;
        hop += dt;
        mood += dt;
        float ease = 1 - (float) Math.exp(-6 * dt);
        pressed += (petting - pressed) * ease;
        look += (MathUtils.clamp(lookX, -1, 1) * 22 - look) * ease;
    }

    final float jump() {
        return hop < HOP_SECONDS ? MathUtils.sin(hop / HOP_SECONDS * MathUtils.PI) * 0.40f : joy() * Math.abs(MathUtils.sin(mood * 11)) * 0.045f;
    }

    /** Height of the highest point above the seat. */
    abstract float top();

    abstract void render(ShaderProgram shader, float x, float y, float z, float turn);

    static void fill(Pixmap p, Random r, int x, int y, int w, int h, int color) {
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < h; j++) {
                p.drawPixel(x + i, y + j, Blocks.shade(color, 0.94f + r.nextFloat() * 0.12f));
            }
        }
    }
}
