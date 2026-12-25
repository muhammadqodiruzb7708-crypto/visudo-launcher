package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.FloatArray;

/** The player's figure: six boxes with a second layer, dressed in a skin of the usual 64x64 layout. */
final class Avatar implements Disposable {
    private static final float PIXEL = 1.875f / 32f;
    private static final float WAVE_SECONDS = 1.9f;

    private record Part(Mesh mesh, float x, float y) {
    }

    private Texture skin;
    private Part head;
    private Part body;
    private Part rightArm;
    private Part leftArm;
    private Part rightLeg;
    private Part leftLeg;
    private final Matrix4 base = new Matrix4();
    private final Matrix4 local = new Matrix4();
    private float time;
    private float yaw;
    private float pitch;
    private float wave = WAVE_SECONDS;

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
        head = part(0, 24, -4, 0, -4, 8, 8, 8, 0, 0, 32, 0);
        body = part(0, 24, -4, -12, -2, 8, 12, 4, 16, 16, 16, 32);
        rightArm = part(-5, 22, slim ? -2 : -3, -10, -2, arm, 12, 4, 40, 16, 40, 32);
        leftArm = part(5, 22, -1, -10, -2, arm, 12, 4, 32, 48, 48, 48);
        rightLeg = part(-2, 12, -2, -12, -2, 4, 12, 4, 0, 16, 0, 32);
        leftLeg = part(2, 12, -2, -12, -2, 4, 12, 4, 16, 48, 0, 48);
    }

    void wave() {
        if (wave >= WAVE_SECONDS) {
            wave = 0;
        }
    }

    /** @param lookX where the pointer is relative to the figure, -1 left .. 1 right
     *  @param lookY -1 down .. 1 up */
    void update(float dt, float lookX, float lookY) {
        time += dt;
        wave += dt;
        float ease = 1 - (float) Math.exp(-7 * dt);
        yaw += (MathUtils.clamp(lookX, -1, 1) * 48 - yaw) * ease;
        pitch += (MathUtils.clamp(-lookY, -1, 1) * 26 - pitch) * ease;
    }

    void render(ShaderProgram shader, float x, float y, float z, float turn) {
        skin.bind(0);
        shader.setUniformi("u_texture", 0);
        float breath = MathUtils.sin(time * 1.9f);
        base.setToTranslation(x, y, z).rotate(0, 1, 0, turn + yaw * 0.25f).scale(PIXEL, PIXEL, PIXEL);
        draw(shader, body, 0, 0, 0);
        draw(shader, rightLeg, 0, 0, -0.5f);
        draw(shader, leftLeg, 0, 0, 0.5f);
        draw(shader, head, pitch + breath * 0.8f, yaw * 0.75f, 0);
        float swing = MathUtils.sin(time * 1.1f) * 2.2f;
        draw(shader, leftArm, swing, 0, 3.5f + breath * 1.4f);
        if (wave < WAVE_SECONDS) {
            float k = MathUtils.clamp(Math.min(wave, WAVE_SECONDS - wave) * 4.5f, 0, 1);
            k = k * k * (3 - 2 * k);
            draw(shader, rightArm, -swing * (1 - k), 0, -3.5f - k * (146 + MathUtils.sin(wave * 13) * 15));
        } else {
            draw(shader, rightArm, -swing, 0, -3.5f - breath * 1.4f);
        }
    }

    private void draw(ShaderProgram shader, Part part, float rx, float ry, float rz) {
        local.set(base).translate(part.x(), part.y(), 0).rotate(0, 0, 1, rz).rotate(0, 1, 0, ry).rotate(1, 0, 0, rx);
        shader.setUniformMatrix("u_model", local);
        part.mesh().render(shader, GL20.GL_TRIANGLES);
    }

    private static Part part(float px, float py, float x, float y, float z, int w, int h, int d, int u, int v, int u2, int v2) {
        FloatArray a = new FloatArray();
        box(a, x, y, z, w, h, d, u, v, 0);
        box(a, x, y, z, w, h, d, u2, v2, w == 8 && h == 8 ? 0.5f : 0.27f);
        int vertices = a.size / 8;
        short[] indices = new short[vertices / 4 * 6];
        for (int q = 0, i = 0; q < vertices; q += 4) {
            for (int k : new int[] {0, 1, 2, 2, 3, 0}) {
                indices[i++] = (short) (q + k);
            }
        }
        Mesh m = new Mesh(true, vertices, indices.length, VertexAttribute.Position(), VertexAttribute.Normal(), VertexAttribute.TexCoords(0));
        m.setVertices(a.items, 0, a.size);
        m.setIndices(indices);
        return new Part(m, px, py);
    }

    private static void box(FloatArray a, float x, float y, float z, int w, int h, int d, int u, int v, float grow) {
        float x1 = x - grow;
        float y1 = y - grow;
        float z1 = z - grow;
        float x2 = x + w + grow;
        float y2 = y + h + grow;
        float z2 = z + d + grow;
        // The figure faces +z; its right hand is at -x.
        quad(a, 0, 0, 1, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, u + d, v + d, w, h);
        quad(a, 0, 0, -1, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, u + d + w + d, v + d, w, h);
        quad(a, -1, 0, 0, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, u, v + d, d, h);
        quad(a, 1, 0, 0, x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2, u + d + w, v + d, d, h);
        quad(a, 0, 1, 0, x1, y2, z2, x2, y2, z2, x2, y2, z1, x1, y2, z1, u + d, v, w, d);
        quad(a, 0, -1, 0, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, u + d + w, v, w, d);
    }

    private static void quad(FloatArray a, float nx, float ny, float nz, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, int u, int v, int w, int h) {
        float e = 0.01f;
        float u1 = (u + e) / 64f;
        float u2 = (u + w - e) / 64f;
        float v1 = (v + e) / 64f;
        float v2 = (v + h - e) / 64f;
        a.addAll(ax, ay, az, nx, ny, nz, u1, v2);
        a.addAll(bx, by, bz, nx, ny, nz, u2, v2);
        a.addAll(cx, cy, cz, nx, ny, nz, u2, v1);
        a.addAll(dx, dy, dz, nx, ny, nz, u1, v1);
    }

    @Override
    public void dispose() {
        if (skin != null) {
            skin.dispose();
            for (Part p : new Part[] {head, body, rightArm, leftArm, rightLeg, leftLeg}) {
                p.mesh().dispose();
            }
            skin = null;
        }
    }
}
