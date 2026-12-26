package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.FloatArray;

/** One limb of a figure: boxes that move together around a joint. The picture is unfolded the way skins are. */
final class Boxes implements Disposable {
    private final Mesh mesh;
    private final float x;
    private final float y;
    private final float z;

    private Boxes(Mesh mesh, float x, float y, float z) {
        this.mesh = mesh;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /** Collects the boxes of one limb. Sizes are in pixels of the picture. */
    static final class Builder {
        private final FloatArray a = new FloatArray();
        private final float width;
        private final float height;

        Builder(int pictureWidth, int pictureHeight) {
            width = pictureWidth;
            height = pictureHeight;
        }

        /** @param u, v the upper left corner of the unfolded box in the picture
         *  @param grow makes the box larger to all sides without touching the picture */
        Builder box(float x, float y, float z, int w, int h, int d, int u, int v, float grow) {
            float x1 = x - grow;
            float y1 = y - grow;
            float z1 = z - grow;
            float x2 = x + w + grow;
            float y2 = y + h + grow;
            float z2 = z + d + grow;
            // Figures face +z; their right hand is at -x.
            quad(0, 0, 1, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, u + d, v + d, w, h);
            quad(0, 0, -1, x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1, u + d + w + d, v + d, w, h);
            quad(-1, 0, 0, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, u, v + d, d, h);
            quad(1, 0, 0, x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2, u + d + w, v + d, d, h);
            quad(0, 1, 0, x1, y2, z2, x2, y2, z2, x2, y2, z1, x1, y2, z1, u + d, v, w, d);
            quad(0, -1, 0, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, u + d + w, v, w, d);
            return this;
        }

        /** A box of any size in one color: every side shows the same square of the picture, which has {@code width} / 8 of them in a row. */
        Builder plain(float x, float y, float z, float w, float h, float d, int cell) {
            int u = cell * 8 % (int) width;
            int v = cell * 8 / (int) width * 8;
            float x2 = x + w;
            float y2 = y + h;
            float z2 = z + d;
            quad(0, 0, 1, x, y, z2, x2, y, z2, x2, y2, z2, x, y2, z2, u, v, 8, 8);
            quad(0, 0, -1, x2, y, z, x, y, z, x, y2, z, x2, y2, z, u, v, 8, 8);
            quad(-1, 0, 0, x, y, z, x, y, z2, x, y2, z2, x, y2, z, u, v, 8, 8);
            quad(1, 0, 0, x2, y, z2, x2, y, z, x2, y2, z, x2, y2, z2, u, v, 8, 8);
            quad(0, 1, 0, x, y2, z2, x2, y2, z2, x2, y2, z, x, y2, z, u, v, 8, 8);
            quad(0, -1, 0, x, y, z, x2, y, z, x2, y, z2, x, y, z2, u, v, 8, 8);
            return this;
        }

        private void quad(float nx, float ny, float nz, float ax, float ay, float az, float bx, float by, float bz,
                          float cx, float cy, float cz, float dx, float dy, float dz, int u, int v, int w, int h) {
            float e = 0.01f;
            float u1 = (u + e) / width;
            float u2 = (u + w - e) / width;
            float v1 = (v + e) / height;
            float v2 = (v + h - e) / height;
            a.addAll(ax, ay, az, nx, ny, nz, u1, v2);
            a.addAll(bx, by, bz, nx, ny, nz, u2, v2);
            a.addAll(cx, cy, cz, nx, ny, nz, u2, v1);
            a.addAll(dx, dy, dz, nx, ny, nz, u1, v1);
        }

        /** @param x, y, z where the joint is, in pixels from the figure's own origin */
        Boxes at(float x, float y, float z) {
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
            return new Boxes(m, x, y, z);
        }
    }

    /** Draws the limb turned around its joint: first x, then y, then z, in degrees. */
    void draw(ShaderProgram shader, Matrix4 figure, Matrix4 tmp, float rx, float ry, float rz) {
        tmp.set(figure).translate(x, y, z).rotate(0, 0, 1, rz).rotate(0, 1, 0, ry).rotate(1, 0, 0, rx);
        shader.setUniformMatrix("u_model", tmp);
        mesh.render(shader, GL20.GL_TRIANGLES);
    }

    @Override
    public void dispose() {
        mesh.dispose();
    }
}
