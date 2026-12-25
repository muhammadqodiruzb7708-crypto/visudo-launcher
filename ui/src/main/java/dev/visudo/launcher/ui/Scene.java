package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import java.time.LocalTime;
import java.util.List;

/** The living background: the courtyard, the player's figure and a sky that follows the clock on the wall. */
final class Scene implements Disposable {
    /** Where the camera goes for each screen; it glides from one to the next. */
    enum Shot {
        HOME(-2.0f, 1.35f, 5.5f, -1.45f, 1.62f),
        WORLDS(0.4f, 2.2f, -5.0f, -0.4f, 6.6f),
        SERVERS(-6.5f, 2.2f, 1.5f, 1.4f, 14.0f),
        CONTENT(0.6f, 2.1f, 3.0f, 4.6f, 1.5f),
        SETTINGS(4.8f, 1.8f, 6.0f, -5.0f, 2.6f);

        final Vector3 eye;
        final float aimX;
        final float aimY;

        Shot(float x, float y, float z, float aimX, float aimY) {
            this.eye = new Vector3(x, y, z);
            this.aimX = aimX;
            this.aimY = aimY;
        }
    }

    // hour, then zenith, horizon and daylight colors, then star strength and lamp strength
    private static final float[][] SKY = {
        {0, 0.020f, 0.032f, 0.095f, 0.085f, 0.120f, 0.240f, 0.20f, 0.25f, 0.44f, 1.0f, 1.00f},
        {5, 0.060f, 0.080f, 0.190f, 0.360f, 0.260f, 0.330f, 0.30f, 0.32f, 0.48f, 0.6f, 0.95f},
        {6.5f, 0.250f, 0.400f, 0.660f, 0.960f, 0.640f, 0.440f, 0.82f, 0.70f, 0.64f, 0.0f, 0.55f},
        {9, 0.270f, 0.520f, 0.880f, 0.680f, 0.850f, 0.960f, 1.06f, 1.03f, 0.98f, 0.0f, 0.20f},
        {16, 0.270f, 0.520f, 0.880f, 0.700f, 0.850f, 0.950f, 1.06f, 1.02f, 0.94f, 0.0f, 0.20f},
        {18.5f, 0.200f, 0.230f, 0.480f, 0.980f, 0.520f, 0.300f, 0.72f, 0.55f, 0.52f, 0.1f, 0.80f},
        {20.5f, 0.040f, 0.060f, 0.170f, 0.230f, 0.180f, 0.340f, 0.28f, 0.30f, 0.50f, 0.8f, 1.00f},
        {24, 0.020f, 0.032f, 0.095f, 0.085f, 0.120f, 0.240f, 0.20f, 0.25f, 0.44f, 1.0f, 1.00f},
    };

    private static final String SKY_VERTEX = """
            attribute vec4 a_position;
            uniform mat4 u_back;
            varying vec3 v_ray;
            void main() {
                vec4 far = u_back * vec4(a_position.xy, 1.0, 1.0);
                vec4 near = u_back * vec4(a_position.xy, -1.0, 1.0);
                v_ray = far.xyz / far.w - near.xyz / near.w;
                gl_Position = vec4(a_position.xy, 0.0, 1.0);
            }
            """;
    private static final String SKY_FRAGMENT = """
            #ifdef GL_ES
            precision highp float;
            #endif
            varying vec3 v_ray;
            uniform vec3 u_zenith;
            uniform vec3 u_horizon;
            uniform float u_stars;
            uniform float u_time;
            uniform vec3 u_disc;
            uniform vec3 u_discColor;
            float hash(vec2 p) {
                vec3 q = fract(vec3(p.xyx) * 0.1031);
                q += dot(q, q.yzx + 33.33);
                return fract((q.x + q.y) * q.z);
            }
            void main() {
                vec3 d = normalize(v_ray);
                float up = clamp(d.y, 0.0, 1.0);
                vec3 c = mix(u_horizon, u_zenith, pow(up, 0.55));
                vec2 cell = vec2(atan(d.x, -d.z) * 60.0, d.y * 62.0);
                vec2 id = floor(cell);
                vec2 at = fract(cell) - 0.5;
                float r = hash(id);
                float size = 0.07 + 0.10 * hash(id + 7.0);
                float star = step(0.965, r) * step(max(abs(at.x), abs(at.y)), size);
                star *= 0.65 + 0.35 * sin(u_time * 1.7 + r * 900.0);
                c += u_stars * star * smoothstep(0.02, 0.35, up) * vec3(0.95, 0.95, 1.0);
                vec3 side = normalize(cross(u_disc, vec3(0.0, 1.0, 0.0)));
                vec3 top = cross(side, u_disc);
                float ahead = dot(d, u_disc);
                vec2 q = abs(vec2(dot(d, side), dot(d, top))) / max(ahead, 0.001);
                float m = max(q.x, q.y);
                c = mix(c, u_discColor, step(0.0, ahead) * (step(m, 0.055) + 0.20 * smoothstep(0.22, 0.05, m) * step(0.055, m)));
                gl_FragColor = vec4(c, 1.0);
            }
            """;
    private static final String BLOCK_VERTEX = """
            attribute vec3 a_position;
            attribute vec2 a_texCoord0;
            attribute vec2 a_light;
            uniform mat4 u_camera;
            uniform vec3 u_eye;
            varying vec2 v_uv;
            varying vec2 v_light;
            varying float v_far;
            void main() {
                v_uv = a_texCoord0;
                v_light = a_light;
                v_far = length(a_position - u_eye);
                gl_Position = u_camera * vec4(a_position, 1.0);
            }
            """;
    private static final String BLOCK_FRAGMENT = """
            #ifdef GL_ES
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            #endif
            varying vec2 v_uv;
            varying vec2 v_light;
            varying float v_far;
            uniform sampler2D u_texture;
            uniform vec3 u_day;
            uniform vec3 u_lamp;
            uniform vec3 u_fog;
            void main() {
                vec3 t = texture2D(u_texture, v_uv).rgb;
                vec3 c = t * (u_day * v_light.x + u_lamp * v_light.y);
                c = mix(c, u_fog, smoothstep(30.0, 72.0, v_far) * 0.92);
                gl_FragColor = vec4(c, 1.0);
            }
            """;
    private static final String FIGURE_VERTEX = """
            attribute vec3 a_position;
            attribute vec3 a_normal;
            attribute vec2 a_texCoord0;
            uniform mat4 u_camera;
            uniform mat4 u_model;
            uniform vec3 u_day;
            uniform vec3 u_lamp;
            varying vec2 v_uv;
            varying vec3 v_color;
            void main() {
                v_uv = a_texCoord0;
                vec3 n = normalize((u_model * vec4(a_normal, 0.0)).xyz);
                float sky = 0.66 + 0.24 * n.y + 0.14 * n.z - 0.06 * n.x;
                float warm = max(0.0, dot(n, normalize(vec3(-0.75, 0.25, 0.62)))) + 0.55 * max(0.0, dot(n, normalize(vec3(0.8, 0.3, -0.4))));
                v_color = u_day * sky + u_lamp * (0.16 + 0.62 * warm);
                gl_Position = u_camera * u_model * vec4(a_position, 1.0);
            }
            """;
    private static final String FIGURE_FRAGMENT = """
            #ifdef GL_ES
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            #endif
            varying vec2 v_uv;
            varying vec3 v_color;
            uniform sampler2D u_texture;
            void main() {
                vec4 t = texture2D(u_texture, v_uv);
                if (t.a < 0.5) discard;
                gl_FragColor = vec4(t.rgb * v_color, 1.0);
            }
            """;
    private static final String FLAT_VERTEX = """
            attribute vec3 a_position;
            attribute vec2 a_texCoord0;
            attribute vec4 a_color;
            uniform mat4 u_camera;
            varying vec2 v_uv;
            varying vec4 v_color;
            void main() {
                v_uv = a_texCoord0;
                v_color = a_color;
                gl_Position = u_camera * vec4(a_position, 1.0);
            }
            """;
    private static final String FLAT_FRAGMENT = """
            #ifdef GL_ES
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            #endif
            varying vec2 v_uv;
            varying vec4 v_color;
            uniform sampler2D u_texture;
            void main() {
                gl_FragColor = texture2D(u_texture, v_uv) * v_color;
            }
            """;

    private static final int SPARKS = 26;

    final Avatar avatar = new Avatar();
    private final PerspectiveCamera camera = new PerspectiveCamera(46, 1, 1);
    private final ShaderProgram sky = compile(SKY_VERTEX, SKY_FRAGMENT);
    private final ShaderProgram block = compile(BLOCK_VERTEX, BLOCK_FRAGMENT);
    private final ShaderProgram figure = compile(FIGURE_VERTEX, FIGURE_FRAGMENT);
    private final ShaderProgram flat = compile(FLAT_VERTEX, FLAT_FRAGMENT);
    private final Texture atlas = Blocks.atlas();
    private final Texture clouds = cloudPicture();
    private final Texture blob = shadowPicture();
    private final Texture white = whitePicture();
    private final List<Mesh> courtyard = Courtyard.build();
    private final Mesh fullScreen = new Mesh(true, 4, 0, VertexAttribute.Position());
    private final Mesh quad = new Mesh(false, 4, 0, VertexAttribute.Position(), VertexAttribute.TexCoords(0), VertexAttribute.ColorUnpacked());
    private final Mesh sparks = new Mesh(false, SPARKS * 6, 0, VertexAttribute.Position(), VertexAttribute.TexCoords(0), VertexAttribute.ColorUnpacked());
    private final float[] sparkData = new float[SPARKS * 6 * 9];
    private final Vector3 eye = new Vector3(Shot.HOME.eye);
    private final Vector3 aim = new Vector3(Shot.HOME.aimX, Shot.HOME.aimY, -2);
    private final Vector3 tmp = new Vector3();
    private final float[] now = new float[11];
    private final float fixedHour;
    private Shot shot = Shot.HOME;
    private float time;

    /** @param fixedHour an hour to stay at (for pictures), or a negative number to follow the clock */
    Scene(float fixedHour) {
        this.fixedHour = fixedHour;
        fullScreen.setVertices(new float[] {-1, -1, 0, 1, -1, 0, 1, 1, 0, -1, 1, 0});
        aimCamera(16, 9);
    }

    void go(Shot next) {
        shot = next;
    }

    /** Glides the camera and moves the figure. Pointer coordinates run from -1 to 1. */
    void update(float dt, float pointerX, float pointerY) {
        time += dt;
        float ease = 1 - (float) Math.exp(-3.2f * dt);
        eye.lerp(tmp.set(shot.eye).add(pointerX * 0.16f, pointerY * 0.07f, 0), ease);
        aim.lerp(tmp.set(shot.aimX, shot.aimY, shot == Shot.SERVERS || shot == Shot.WORLDS ? -27 : -2), ease);
        // Turn the figure's head to the pointer: project the head to the screen and compare.
        tmp.set(0, 1.7f, 0);
        camera.project(tmp, 0, 0, 2, 2);
        avatar.update(dt, (pointerX - (tmp.x - 1)) * 1.1f, (pointerY - (tmp.y - 1)) * 1.1f);
    }

    /** True when the point of the screen (-1..1) is on the figure. */
    boolean touchesFigure(float x, float y) {
        if (shot != Shot.HOME) {
            return false;
        }
        Vector3 feet = camera.project(new Vector3(0, 0, 0), 0, 0, 2, 2).sub(1, 1, 0);
        Vector3 top = camera.project(new Vector3(0, 2, 0), 0, 0, 2, 2).sub(1, 1, 0);
        float half = (top.y - feet.y) * 0.3f * camera.viewportHeight / camera.viewportWidth;
        return y > feet.y && y < top.y && Math.abs(x - feet.x) < half;
    }

    void render(int width, int height) {
        paintSky(hour());
        aimCamera(width, height);
        GL20 gl = Gdx.gl;
        gl.glClear(GL20.GL_DEPTH_BUFFER_BIT | GL20.GL_COLOR_BUFFER_BIT);
        gl.glDisable(GL20.GL_BLEND);
        gl.glDisable(GL20.GL_DEPTH_TEST);
        gl.glDisable(GL20.GL_CULL_FACE);
        drawSky();
        drawClouds();

        gl.glEnable(GL20.GL_DEPTH_TEST);
        gl.glDepthMask(true);
        gl.glDepthFunc(GL20.GL_LEQUAL);
        gl.glEnable(GL20.GL_CULL_FACE);
        gl.glCullFace(GL20.GL_BACK);
        gl.glDisable(GL20.GL_BLEND);
        float flicker = now[10] * (1 + 0.035f * MathUtils.sin(time * 7.3f) + 0.03f * MathUtils.sin(time * 11.9f + 1));
        atlas.bind(0);
        block.bind();
        block.setUniformi("u_texture", 0);
        block.setUniformMatrix("u_camera", camera.combined);
        block.setUniformf("u_eye", camera.position);
        block.setUniformf("u_day", now[6], now[7], now[8]);
        block.setUniformf("u_lamp", 1.30f * flicker, 0.80f * flicker, 0.38f * flicker);
        block.setUniformf("u_fog", now[3], now[4], now[5]);
        for (Mesh m : courtyard) {
            m.render(block, GL20.GL_TRIANGLES);
        }
        drawShadow();

        gl.glDisable(GL20.GL_CULL_FACE);
        figure.bind();
        figure.setUniformMatrix("u_camera", camera.combined);
        figure.setUniformf("u_day", now[6], now[7], now[8]);
        figure.setUniformf("u_lamp", 0.85f * flicker, 0.55f * flicker, 0.28f * flicker);
        avatar.render(figure, 0, 0, 0, -16);
        drawSparks();
        gl.glDisable(GL20.GL_DEPTH_TEST);
        gl.glDepthMask(true);
    }

    private void aimCamera(int width, int height) {
        camera.viewportWidth = width;
        camera.viewportHeight = height;
        // Narrow windows see less to the sides; widen the lens so that the figure stays in view.
        float aspect = (float) width / height;
        camera.fieldOfView = aspect >= 1.6f ? 46 : Math.min(74, 46 * (float) Math.pow(1.6f / aspect, 0.8));
        camera.near = 0.1f;
        camera.far = 140;
        camera.position.set(eye);
        camera.up.set(0, 1, 0);
        camera.direction.set(aim).sub(eye).nor();
        camera.update();
    }

    private float hour() {
        if (fixedHour >= 0) {
            return fixedHour;
        }
        LocalTime t = LocalTime.now();
        return t.getHour() + t.getMinute() / 60f;
    }

    private void paintSky(float hour) {
        int i = 0;
        while (i < SKY.length - 2 && hour >= SKY[i + 1][0]) {
            i++;
        }
        float k = (hour - SKY[i][0]) / (SKY[i + 1][0] - SKY[i][0]);
        for (int c = 0; c < now.length; c++) {
            now[c] = MathUtils.lerp(SKY[i][c + 1], SKY[i + 1][c + 1], k);
        }
    }

    private void drawSky() {
        float hour = hour();
        boolean day = hour >= 6 && hour < 19;
        // The sun crosses the sky behind the gate during the day, the moon during the night.
        float along = day ? (hour - 6) / 13 : (hour >= 19 ? hour - 19 : hour + 5) / 11;
        tmp.set(MathUtils.lerp(-0.95f, 0.95f, along), 0.16f + 0.62f * MathUtils.sin(along * MathUtils.PI), -1).nor();
        sky.bind();
        sky.setUniformMatrix("u_back", camera.invProjectionView);
        sky.setUniformf("u_zenith", now[0], now[1], now[2]);
        sky.setUniformf("u_horizon", now[3], now[4], now[5]);
        sky.setUniformf("u_stars", now[9]);
        sky.setUniformf("u_time", time % 1000);
        sky.setUniformf("u_disc", tmp);
        if (day) {
            sky.setUniformf("u_discColor", 1f, 0.95f, 0.76f);
        } else {
            sky.setUniformf("u_discColor", 0.86f, 0.89f, 0.97f);
        }
        fullScreen.render(sky, GL20.GL_TRIANGLE_FAN);
    }

    private void drawClouds() {
        float r = 130;
        float y = 34;
        float u = time * 0.0016f;
        float alpha = 0.34f;
        float red = now[3] * 0.4f + now[6] * 0.55f;
        float green = now[4] * 0.4f + now[7] * 0.55f;
        float blue = now[5] * 0.4f + now[8] * 0.55f;
        quad.setVertices(new float[] {
            -r, y, r, u, 1.6f, red, green, blue, 0,
            r, y, r, u + 1.6f, 1.6f, red, green, blue, 0,
            r, y, -r, u + 1.6f, 0, red, green, blue, alpha,
            -r, y, -r, u, 0, red, green, blue, alpha,
        });
        flatQuad(clouds);
    }

    private void drawShadow() {
        float r = 0.62f;
        float y = 0.012f;
        quad.setVertices(new float[] {
            -r, y, r, 0, 1, 0, 0, 0, 0.55f,
            r, y, r, 1, 1, 0, 0, 0, 0.55f,
            r, y, -r, 1, 0, 0, 0, 0, 0.55f,
            -r, y, -r, 0, 0, 0, 0, 0, 0.55f,
        });
        Gdx.gl.glDepthMask(false);
        flatQuad(blob);
        Gdx.gl.glDepthMask(true);
    }

    private void flatQuad(Texture texture) {
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        texture.bind(0);
        flat.bind();
        flat.setUniformi("u_texture", 0);
        flat.setUniformMatrix("u_camera", camera.combined);
        quad.render(flat, GL20.GL_TRIANGLE_FAN);
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    /** Small lights that drift through the yard after dark. */
    private void drawSparks() {
        float strength = MathUtils.clamp((now[10] - 0.5f) * 2, 0, 1);
        if (strength <= 0) {
            return;
        }
        int n = 0;
        for (int i = 0; i < SPARKS; i++) {
            float a = i * 2.399f;
            float x = MathUtils.sin(a) * (2 + i % 9) + MathUtils.sin(time * 0.31f + a) * 0.8f;
            float y = 0.5f + (i * 0.37f) % 2.6f + MathUtils.sin(time * 0.53f + a * 2) * 0.35f;
            float z = -1.5f - (i * 1.7f) % 13 + MathUtils.cos(time * 0.27f + a) * 0.8f;
            float s = 0.022f;
            float light = strength * Math.max(0, MathUtils.sin(time * 1.3f + a * 3)) * 0.9f;
            Vector3 right = tmp.set(camera.direction).crs(camera.up).nor().scl(s);
            float[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, -1}, {1, 1}, {-1, 1}};
            for (float[] c : corners) {
                sparkData[n++] = x + right.x * c[0];
                sparkData[n++] = y + s * c[1];
                sparkData[n++] = z + right.z * c[0];
                sparkData[n++] = 0.5f;
                sparkData[n++] = 0.5f;
                sparkData[n++] = 1f;
                sparkData[n++] = 0.83f;
                sparkData[n++] = 0.42f;
                sparkData[n++] = light;
            }
        }
        sparks.setVertices(sparkData, 0, n);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        Gdx.gl.glDepthMask(false);
        white.bind(0);
        flat.bind();
        flat.setUniformi("u_texture", 0);
        flat.setUniformMatrix("u_camera", camera.combined);
        sparks.render(flat, GL20.GL_TRIANGLES);
        Gdx.gl.glDepthMask(true);
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    private static ShaderProgram compile(String vertex, String fragment) {
        ShaderProgram s = new ShaderProgram(vertex, fragment);
        if (!s.isCompiled()) {
            throw new IllegalStateException("shader: " + s.getLog());
        }
        return s;
    }

    private static Texture cloudPicture() {
        int n = 64;
        Pixmap p = new Pixmap(n, n, Pixmap.Format.RGBA8888);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                double k = 2 * Math.PI / n;
                double v = Math.sin(x * k * 3 + 1) + Math.sin(y * k * 5 + x * k * 2) + Math.sin(x * k * 7 - y * k * 3 + 2) + Math.sin(y * k * 9 + 4) * 0.6;
                p.drawPixel(x, y, v > 0.95 ? 0xffffffff : 0xffffff00);
            }
        }
        return texture(p, Texture.TextureWrap.Repeat, Texture.TextureFilter.Nearest);
    }

    private static Texture shadowPicture() {
        int n = 64;
        Pixmap p = new Pixmap(n, n, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                double d = Math.hypot(x - 31.5, y - 31.5) / 31.5;
                double a = Math.max(0, 1 - d);
                p.drawPixel(x, y, 0xffffff00 | (int) (255 * a * a * (3 - 2 * a)));
            }
        }
        return texture(p, Texture.TextureWrap.ClampToEdge, Texture.TextureFilter.Linear);
    }

    private static Texture whitePicture() {
        Pixmap p = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        p.drawPixel(0, 0, 0xffffffff);
        return texture(p, Texture.TextureWrap.ClampToEdge, Texture.TextureFilter.Nearest);
    }

    private static Texture texture(Pixmap p, Texture.TextureWrap wrap, Texture.TextureFilter filter) {
        Texture t = new Texture(p);
        t.setWrap(wrap, wrap);
        t.setFilter(filter, filter);
        p.dispose();
        return t;
    }

    @Override
    public void dispose() {
        avatar.dispose();
        for (Disposable d : new Disposable[] {sky, block, figure, flat, atlas, clouds, blob, white, fullScreen, quad, sparks}) {
            d.dispose();
        }
        courtyard.forEach(Mesh::dispose);
    }
}
