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
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import java.time.LocalTime;
import java.util.List;
import java.util.Random;

/** The living background: a hill above a lake, the player and Patrick on their bench, and a sky that follows the clock on the wall. */
final class Scene implements Disposable {
    /** Where the camera goes for each screen, and what it looks at; it glides from one to the next. */
    enum Shot {
        HOME(-1.50f, 1.72f, 5.0f, -1.30f, 1.66f, -2),
        ACCOUNT(-1.45f, 1.45f, 5.3f, -1.25f, 1.25f, -2),
        WORLDS(-2.0f, 3.4f, 2.5f, 1.5f, 4.6f, -30),
        SERVERS(1.6f, 1.5f, -5.2f, -3f, 0.6f, -37),
        CONTENT(-4.5f, 2.6f, 4.5f, 6.5f, 5.0f, -8),
        SETTINGS(5.0f, 2.2f, 2.0f, -9f, 4.2f, -12);

        final Vector3 eye;
        final Vector3 aim;

        Shot(float x, float y, float z, float aimX, float aimY, float aimZ) {
            this.eye = new Vector3(x, y, z);
            this.aim = new Vector3(aimX, aimY, aimZ);
        }

        boolean figure() {
            return this == HOME || this == ACCOUNT;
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
                float up = clamp(abs(d.y), 0.0, 1.0);
                vec3 c = mix(u_horizon, u_zenith, pow(up, 0.62));
                vec2 cell = vec2(atan(d.x, -d.z) * 60.0, d.y * 62.0);
                vec2 id = floor(cell);
                vec2 at = fract(cell) - 0.5;
                float r = hash(id);
                float size = 0.07 + 0.10 * hash(id + 7.0);
                float star = step(0.965, r) * step(max(abs(at.x), abs(at.y)), size);
                star *= 0.65 + 0.35 * sin(u_time * 1.7 + r * 900.0);
                c += u_stars * star * smoothstep(0.02, 0.35, d.y) * vec3(0.95, 0.95, 1.0);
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
            varying float v_y;
            void main() {
                v_uv = a_texCoord0;
                v_light = a_light;
                v_y = a_position.y;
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
            varying float v_y;
            uniform sampler2D u_texture;
            uniform vec3 u_day;
            uniform vec3 u_lamp;
            uniform vec3 u_fog;
            // From where to where the air gets thicker, how thick at most, and how much more of it lies above the water.
            uniform vec4 u_haze;
            void main() {
                vec3 t = texture2D(u_texture, v_uv).rgb;
                vec3 c = t * (u_day * v_light.x + u_lamp * v_light.y);
                float air = smoothstep(u_haze.x, u_haze.y, v_far) * u_haze.z;
                air = max(air, u_haze.w * (1.0 - smoothstep(-4.0, 20.0, v_y)));
                c = mix(c, u_fog, air);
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

    private static final String WATER_VERTEX = """
            attribute vec3 a_position;
            uniform mat4 u_camera;
            varying vec3 v_at;
            void main() {
                v_at = a_position;
                gl_Position = u_camera * vec4(a_position, 1.0);
            }
            """;
    private static final String WATER_FRAGMENT = """
            #ifdef GL_ES
            precision highp float;
            #endif
            varying vec3 v_at;
            uniform vec3 u_eye;
            uniform vec3 u_near;
            uniform vec3 u_horizon;
            uniform vec3 u_day;
            uniform float u_time;
            float hash(vec2 p) {
                vec3 q = fract(vec3(p.xyx) * 0.1031);
                q += dot(q, q.yzx + 33.33);
                return fract((q.x + q.y) * q.z);
            }
            void main() {
                vec3 to = v_at - u_eye;
                float far = length(to);
                // Looking steeply down one sees the water, flat across it one sees the mirror.
                float mirror = clamp(1.0 - abs(to.y) / far * 2.6, 0.0, 1.0);
                vec3 c = mix(u_near, u_horizon, mirror * 0.55);
                float a = mix(0.90, 0.36, mirror);
                // Short strokes of light that wander: whole blocks, like everything else here.
                vec2 cell = floor(vec2(v_at.x * 1.1 + sin(u_time * 0.25 + v_at.z * 0.2) * 0.8, v_at.z * 2.6 + u_time * 0.35));
                float r = hash(vec2(floor(cell.x / 3.0), cell.y));
                float glint = step(0.90, r) * (0.5 + 0.5 * sin(u_time * 1.4 + r * 400.0)) * smoothstep(95.0, 12.0, far);
                c += u_day * glint * 0.30;
                gl_FragColor = vec4(c, clamp(a + glint * 0.35, 0.0, 1.0));
            }
            """;

    private static final int SPARKS = 26;
    private static final int PETALS = 84;
    private static final int HEARTS = 7;
    private static final int BILLBOARDS = SPARKS + PETALS + HEARTS;
    /** Where the two friends sit on the bench. */
    private static final float PLAYER_X = 0.36f;
    private static final float RABBIT_X = -0.42f;
    private static final float HEART_SECONDS = 1.9f;
    private static final float BENCH_PIXEL = 0.055f;

    final Avatar avatar = new Avatar();
    private final PerspectiveCamera camera = new PerspectiveCamera(46, 1, 1);
    private final ShaderProgram sky = compile(SKY_VERTEX, SKY_FRAGMENT);
    private final ShaderProgram block = compile(BLOCK_VERTEX, BLOCK_FRAGMENT);
    private final ShaderProgram figure = compile(FIGURE_VERTEX, FIGURE_FRAGMENT);
    private final ShaderProgram flat = compile(FLAT_VERTEX, FLAT_FRAGMENT);
    private final Texture atlas = Blocks.atlas();
    private final Texture clouds = cloudPicture();
    private final Texture blob = shadowPicture();
    private final Texture sprites = spritePicture();
    private final Texture boards = boardPicture();
    private final ShaderProgram water = compile(WATER_VERTEX, WATER_FRAGMENT);
    private final Patrick patrick = new Patrick();
    private final Boxes bench = new Boxes.Builder(128, 32)
            .box(-24, 6.4f, -5, 48, 2, 10, 0, 0, 0).box(-21, 0, -3.5f, 3, 7, 7, 0, 14, 0).box(18, 0, -3.5f, 3, 7, 7, 0, 14, 0)
            .at(0, 0, 0);
    private final Mesh plants = plants();
    private final List<Mesh> land = Landscape.land();
    private final List<Mesh> mountain = Landscape.mountain();
    private final Mesh lake = new Mesh(true, 4, 0, VertexAttribute.Position());
    private final Mesh fullScreen = new Mesh(true, 4, 0, VertexAttribute.Position());
    private final Mesh quad = new Mesh(false, 4, 0, VertexAttribute.Position(), VertexAttribute.TexCoords(0), VertexAttribute.ColorUnpacked());
    private final Mesh billboards = new Mesh(false, BILLBOARDS * 6, 0, VertexAttribute.Position(), VertexAttribute.TexCoords(0), VertexAttribute.ColorUnpacked());
    private final float[] boardData = new float[BILLBOARDS * 6 * 9];
    private int boardSize;
    private final float[] heartAge = new float[HEARTS];
    private float nextHeart = 1.5f;
    private final Matrix4 mirror = new Matrix4();
    private final Matrix4 still = new Matrix4();
    private final Matrix4 tmpMatrix = new Matrix4();
    private final Vector3 eye = new Vector3(Shot.HOME.eye);
    private final Vector3 aim = new Vector3(Shot.HOME.aim);
    private final Vector3 tmp = new Vector3();
    private final float[] now = new float[11];
    private final float fixedHour;
    private Shot shot = Shot.HOME;
    private float time;
    private float pointerX;
    private float pointerY;
    private float quiet = 10;
    /** The mirror in the lake costs a second look at everything; slow phones go without it. */
    private boolean mirrored = true;

    /** @param fixedHour an hour to stay at (for pictures), or a negative number to follow the clock */
    Scene(float fixedHour) {
        this.fixedHour = fixedHour;
        fullScreen.setVertices(new float[] {-1, -1, 0, 1, -1, 0, 1, 1, 0, -1, 1, 0});
        float y = Landscape.WATER;
        lake.setVertices(new float[] {-400, y, 0, 400, y, 0, 400, y, -420, -400, y, -420});
        java.util.Arrays.fill(heartAge, HEART_SECONDS);
        aimCamera(16, 9);
    }

    void go(Shot next) {
        shot = next;
    }

    void mirrored(boolean on) {
        mirrored = on;
    }

    boolean mirrored() {
        return mirrored;
    }

    /** Glides the camera and moves the figures. Pointer coordinates run from -1 to 1. */
    void update(float dt, float x, float y) {
        time += dt;
        quiet = Math.abs(x - pointerX) + Math.abs(y - pointerY) > 0.004f ? 0 : quiet + dt;
        pointerX = x;
        pointerY = y;
        float ease = 1 - (float) Math.exp(-3.0f * dt);
        eye.lerp(tmp.set(shot.eye).add(x * 0.16f, y * 0.07f, 0), ease);
        aim.lerp(shot.aim, ease);
        // Turn the heads to the pointer: project them to the screen and compare.
        camera.project(tmp.set(PLAYER_X, 1.35f, 0), 0, 0, 2, 2);
        float calm = MathUtils.clamp(quiet - 2.5f, 0, 1);
        avatar.update(dt, (x - (tmp.x - 1)) * 1.1f, (y - (tmp.y - 1)) * 1.1f, calm, shot == Shot.ACCOUNT);
        camera.project(tmp.set(RABBIT_X, 1.0f, 0), 0, 0, 2, 2);
        patrick.update(dt, avatar.petting(), (x - (tmp.x - 1)) * (1 - calm));
        for (int i = 0; i < HEARTS; i++) {
            heartAge[i] += dt;
        }
        nextHeart -= dt;
        if (nextHeart <= 0 && avatar.petting() > 0.8f) {
            heart();
            nextHeart = 3.2f;
        }
    }

    private void heart() {
        for (int i = 0; i < HEARTS; i++) {
            if (heartAge[i] >= HEART_SECONDS) {
                heartAge[i] = 0;
                return;
            }
        }
    }

    /** Somebody tapped the picture at this point (-1..1). */
    void tap(float x, float y) {
        if (!shot.figure()) {
            return;
        }
        if (hit(x, y, RABBIT_X, Avatar.SEAT, Avatar.SEAT + patrick.top(), 0.42f)) {
            patrick.hop();
            for (int i = 0; i < 4; i++) {
                if (heartAge[i] >= HEART_SECONDS) {
                    heartAge[i] = -0.12f * i;
                }
            }
        } else if (hit(x, y, PLAYER_X, 0, avatar.top(), 0.27f)) {
            avatar.wave();
        }
    }

    private boolean hit(float x, float y, float at, float low, float high, float wide) {
        camera.project(tmp.set(at, low, avatar.forward()), 0, 0, 2, 2);
        float bottom = tmp.y - 1;
        camera.project(tmp.set(at, high, avatar.forward()), 0, 0, 2, 2);
        float top = tmp.y - 1;
        float half = (top - bottom) / (high - low) * wide * camera.viewportHeight / camera.viewportWidth;
        return y > bottom && y < top && Math.abs(x - (tmp.x - 1)) < half;
    }

    /** Puts the place for a name, 0..1 from the lower left, into the vector; z is how clearly it may be seen. */
    void nameOf(boolean rabbit, Vector3 out) {
        if (rabbit) {
            out.set(RABBIT_X, Avatar.SEAT + patrick.top() + 0.10f, 0);
        } else {
            out.set(PLAYER_X, avatar.top() + 0.15f, avatar.forward());
        }
        camera.project(out, 0, 0, 1, 1);
        out.z = MathUtils.clamp(1.6f - Math.abs(eye.x - shot.eye.x) * 1.5f - Math.abs(eye.z - shot.eye.z), 0, 1) * (shot.figure() ? 1 : 0);
    }

    void render(int width, int height) {
        paintSky(hour());
        aimCamera(width, height);
        GL20 gl = Gdx.gl;
        gl.glDepthMask(true);
        gl.glClear(GL20.GL_DEPTH_BUFFER_BIT | GL20.GL_COLOR_BUFFER_BIT);
        gl.glDisable(GL20.GL_BLEND);
        gl.glDisable(GL20.GL_DEPTH_TEST);
        gl.glDisable(GL20.GL_CULL_FACE);
        drawSky();
        drawClouds();

        gl.glEnable(GL20.GL_DEPTH_TEST);
        gl.glDepthFunc(GL20.GL_LEQUAL);
        float flicker = now[10] * (1 + 0.035f * MathUtils.sin(time * 7.3f) + 0.03f * MathUtils.sin(time * 11.9f + 1));
        gl.glEnable(GL20.GL_CULL_FACE);
        if (mirrored) {
            // The same world upside down below the surface; the water is then laid over it.
            mirror.setToTranslation(0, 2 * Landscape.WATER, 0).scale(1, -1, 1);
            gl.glCullFace(GL20.GL_FRONT);
            drawBlocks(tmpMatrix.set(camera.combined).mul(mirror), flicker);
            gl.glCullFace(GL20.GL_BACK);
            gl.glClear(GL20.GL_DEPTH_BUFFER_BIT);
        }
        drawWater();
        gl.glCullFace(GL20.GL_BACK);
        drawBlocks(camera.combined, flicker);
        drawShadows();

        gl.glDisable(GL20.GL_CULL_FACE);
        figure.bind();
        figure.setUniformMatrix("u_camera", camera.combined);
        figure.setUniformf("u_day", now[6], now[7], now[8]);
        figure.setUniformf("u_lamp", 0.85f * flicker, 0.55f * flicker, 0.28f * flicker);
        figure.setUniformi("u_texture", 0);
        boards.bind(0);
        bench.draw(figure, still.idt().scale(BENCH_PIXEL, BENCH_PIXEL, BENCH_PIXEL), tmpMatrix, 0, 0, 0);
        avatar.render(figure, PLAYER_X, 0, 0);
        patrick.render(figure, RABBIT_X, Avatar.SEAT, -0.02f, 14);
        sprites.bind(0);
        figure.setUniformMatrix("u_model", still.idt());
        plants.render(figure, GL20.GL_TRIANGLES);
        drawAir();
        gl.glDisable(GL20.GL_DEPTH_TEST);
        gl.glDepthMask(true);
    }

    private void drawBlocks(Matrix4 view, float flicker) {
        atlas.bind(0);
        block.bind();
        block.setUniformi("u_texture", 0);
        block.setUniformMatrix("u_camera", view);
        block.setUniformf("u_eye", camera.position);
        block.setUniformf("u_day", now[6], now[7], now[8]);
        block.setUniformf("u_lamp", 1.30f * flicker, 0.80f * flicker, 0.38f * flicker);
        block.setUniformf("u_fog", now[3], now[4], now[5]);
        block.setUniformf("u_haze", 0, 1, 0.16f, 0.62f);
        for (Mesh m : mountain) {
            m.render(block, GL20.GL_TRIANGLES);
        }
        block.setUniformf("u_haze", 30, 120, 0.55f, 0);
        for (Mesh m : land) {
            m.render(block, GL20.GL_TRIANGLES);
        }
    }

    private void drawWater() {
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        Gdx.gl.glDisable(GL20.GL_CULL_FACE);
        water.bind();
        water.setUniformMatrix("u_camera", camera.combined);
        water.setUniformf("u_eye", camera.position);
        water.setUniformf("u_near", now[6] * 0.16f + now[0] * 0.25f, now[7] * 0.34f + now[1] * 0.25f, now[8] * 0.42f + now[2] * 0.25f);
        water.setUniformf("u_horizon", now[3], now[4], now[5]);
        water.setUniformf("u_day", now[6], now[7], now[8]);
        water.setUniformf("u_time", time % 1000);
        lake.render(water, GL20.GL_TRIANGLE_FAN);
        Gdx.gl.glDisable(GL20.GL_BLEND);
        Gdx.gl.glEnable(GL20.GL_CULL_FACE);
    }

    private void aimCamera(int width, int height) {
        camera.viewportWidth = width;
        camera.viewportHeight = height;
        // Narrow windows see less to the sides; widen the lens so that the figure stays in view.
        float aspect = (float) width / height;
        camera.fieldOfView = aspect >= 1.6f ? 46 : Math.min(74, 46 * (float) Math.pow(1.6f / aspect, 0.8));
        camera.near = 0.1f;
        camera.far = 420;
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

    private void drawShadows() {
        Gdx.gl.glDepthMask(false);
        shadow(PLAYER_X * 0.3f, 0.012f, avatar.forward() * 0.6f, 1.75f, 0.75f, 0.50f);
        Gdx.gl.glDepthMask(true);
    }

    private void shadow(float x, float y, float z, float wide, float deep, float dark) {
        quad.setVertices(new float[] {
            x - wide, y, z + deep, 0, 1, 0, 0, 0, dark,
            x + wide, y, z + deep, 1, 1, 0, 0, 0, dark,
            x + wide, y, z - deep, 1, 0, 0, 0, 0, dark,
            x - wide, y, z - deep, 0, 0, 0, 0, 0, dark,
        });
        flatQuad(blob);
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

    /** Everything small that floats: petals in the wind, hearts above Patrick, and fireflies after dark. */
    private void drawAir() {
        boardSize = 0;
        for (int i = 0; i < PETALS; i++) {
            float a = i * 2.399f;
            float speed = 0.34f + i % 7 * 0.05f;
            float fall = (time * speed + i * 1.37f) % 9.5f;
            float x = -13 + (i * 3.17f) % 24 + fall * 0.62f + MathUtils.sin(time * 0.9f + a) * 0.45f;
            float z = 2.4f - (i * 1.93f) % 17 + MathUtils.cos(time * 0.6f + a) * 0.35f;
            float y = 8.2f - fall;
            float ground = z > -6 ? 0.03f : -4;
            float shown = MathUtils.clamp(Math.min(fall, y - ground) * 2, 0, 1);
            // A petal turns over while it falls: seen from the side it is only a line.
            float flat = 0.35f + 0.65f * Math.abs(MathUtils.sin(time * (1.3f + i % 5 * 0.2f) + a));
            float light = 0.35f + 0.65f * now[7];
            billboard(x, y, z, 0.052f + i % 3 * 0.012f, flat, time * 0.8f + a, i % 2, light, light * 0.97f, light, shown);
        }
        for (int i = 0; i < HEARTS; i++) {
            float age = heartAge[i] / HEART_SECONDS;
            if (age > 0 && age < 1) {
                float sway = MathUtils.sin(age * 7 + i * 2) * 0.07f;
                billboard(RABBIT_X - 0.16f + i * 0.09f + sway, Avatar.SEAT + patrick.top() * 0.8f + age * 0.75f, 0.22f,
                        0.055f + 0.02f * MathUtils.sin(Math.min(1, age * 5) * MathUtils.PI / 2), 1, sway, 2, 1, 1, 1, Math.min(1, (1 - age) * 2.5f));
            }
        }
        flushBillboards(false);
        float strength = MathUtils.clamp((now[10] - 0.5f) * 2, 0, 1);
        for (int i = 0; i < SPARKS && strength > 0; i++) {
            float a = i * 2.399f;
            float x = MathUtils.sin(a) * (2 + i % 9) + MathUtils.sin(time * 0.31f + a) * 0.8f;
            float y = 0.4f + (i * 0.37f) % 2.6f + MathUtils.sin(time * 0.53f + a * 2) * 0.35f;
            float z = -0.8f - (i * 0.9f) % 8 + MathUtils.cos(time * 0.27f + a) * 0.8f;
            billboard(x, y, z, 0.022f, 1, 0, 3, 1, 0.83f, 0.42f, strength * Math.max(0, MathUtils.sin(time * 1.3f + a * 3)) * 0.9f);
        }
        flushBillboards(true);
    }

    /** @param sprite 0 and 1 petals, 2 heart, 3 plain */
    private void billboard(float x, float y, float z, float size, float flat, float turn, int sprite, float r, float g, float b, float alpha) {
        if (alpha <= 0) {
            return;
        }
        float cos = MathUtils.cos(turn) * size;
        float sin = MathUtils.sin(turn) * size;
        Vector3 right = tmp.set(camera.direction).crs(camera.up).nor();
        for (int i = 0; i < 6; i++) {
            int c = i < 3 ? i : i == 3 ? 0 : i - 2;
            float u = c == 1 || c == 2 ? 1 : 0;
            float v = c >= 2 ? 1 : 0;
            float dx = (u * 2 - 1);
            float dy = (v * 2 - 1) * flat;
            float along = dx * cos - dy * sin;
            float up = dx * sin + dy * cos;
            boardData[boardSize++] = x + right.x * along;
            boardData[boardSize++] = y + up;
            boardData[boardSize++] = z + right.z * along;
            boardData[boardSize++] = (sprite + (sprite == 3 ? 0.5f : u)) / 8f;
            boardData[boardSize++] = sprite == 3 ? 0.25f : (1 - v) / 2f;
            boardData[boardSize++] = r;
            boardData[boardSize++] = g;
            boardData[boardSize++] = b;
            boardData[boardSize++] = alpha;
        }
    }

    private void flushBillboards(boolean glowing) {
        if (boardSize == 0) {
            return;
        }
        billboards.setVertices(boardData, 0, boardSize);
        boardSize = 0;
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, glowing ? GL20.GL_ONE : GL20.GL_ONE_MINUS_SRC_ALPHA);
        Gdx.gl.glDepthMask(false);
        sprites.bind(0);
        flat.bind();
        flat.setUniformi("u_texture", 0);
        flat.setUniformMatrix("u_camera", camera.combined);
        billboards.render(flat, GL20.GL_TRIANGLES);
        Gdx.gl.glDepthMask(true);
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    /** Grass and small flowers on the hill: two crossed pictures each. */
    private static Mesh plants() {
        Random r = new Random(11);
        int count = 230;
        float[] v = new float[count * 2 * 6 * 8];
        int n = 0;
        for (int i = 0; i < count; ) {
            float x = -13 + r.nextFloat() * 26;
            float z = -9 + r.nextFloat() * 11.5f;
            int bx = Math.round(x);
            int bz = Math.round(z);
            boolean bench = Math.abs(x) < 1.7f && z > -0.8f && z < 1.4f;
            boolean path = Math.abs(x + 1.5f) < 1.8f && z < -1;
            if (bench || path || Landscape.height(bx, bz) < -3) {
                continue;
            }
            float y = Landscape.height(bx, bz);
            int sprite = r.nextInt(5) == 0 ? 6 + r.nextInt(2) : 4 + r.nextInt(2);
            float size = 0.24f + r.nextFloat() * 0.16f;
            float turn = r.nextFloat() * MathUtils.PI;
            for (int cross = 0; cross < 2; cross++) {
                float dx = MathUtils.cos(turn + cross * MathUtils.HALF_PI) * size;
                float dz = MathUtils.sin(turn + cross * MathUtils.HALF_PI) * size;
                for (int k = 0; k < 6; k++) {
                    int c = k < 3 ? k : k == 3 ? 0 : k - 2;
                    float u = c == 1 || c == 2 ? 1 : 0;
                    float up = c >= 2 ? 1 : 0;
                    v[n++] = x + dx * (u * 2 - 1);
                    v[n++] = y + up * size * 2;
                    v[n++] = z + dz * (u * 2 - 1);
                    v[n++] = 0;
                    v[n++] = 1;
                    v[n++] = 0;
                    v[n++] = (sprite - 4 + (u > 0 ? 0.999f : 0.001f)) / 4f;
                    v[n++] = 1 - up * 0.499f;
                }
            }
            i++;
        }
        Mesh m = new Mesh(true, n / 8, 0, VertexAttribute.Position(), VertexAttribute.Normal(), VertexAttribute.TexCoords(0));
        m.setVertices(v);
        return m;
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

    /** Small pictures: petals, a heart and a dot in the upper half, plants in the lower one. */
    private static Texture spritePicture() {
        Pixmap p = new Pixmap(64, 32, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        // Eight columns of 8 in the upper half, stretched over 16 rows.
        String[] petal = {"........", "..aab...", ".aaabb..", ".aaaabb.", "..aaabb.", "...aab..", "........", "........"};
        String[] heart = {"........", ".hh.hh..", "hwhhhhh.", "hhhhhhh.", ".hhhhh..", "..hhh...", "...h....", "........"};
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 8; x++) {
                char a = petal[y / 2].charAt(x);
                p.drawPixel(x, y, a == 'a' ? 0xffd9e6ff : a == 'b' ? 0xf5a9c6ff : 0xffffff00);
                p.drawPixel(8 + x, y, a == 'a' ? 0xf9bfd4ff : a == 'b' ? 0xe88fb2ff : 0xffffff00);
                char h = heart[y / 2].charAt(x);
                p.drawPixel(16 + x, y, h == 'h' ? 0xf0476cff : h == 'w' ? 0xffc2cfff : 0xf0476c00);
                p.drawPixel(24 + x, y, 0xffffffff);
            }
        }
        String[][] plants = {
            {"................", "................", "................", "................", "................", "................", "...........g....",
             "....g.....gg....", "....gg....g..g..", ".g..dg...gg.gg..", ".gg..gg..gd.gd..", "..gd.dg.gg.gg...", "..dg..gggd.gd...", "...gg.dgg.gg.g..",
             "...dgg.gggd.gg..", "....dgggdgggd..."},
            {"................", "................", "................", "................", "................", "................", "................",
             "................", "................", ".....g....g.....", ".g...gg..gg..g..", ".gg...g..g..gg..", "..gg.dgggd.gg...", "...dg.gggg.gd...",
             "...ggg.dgd.gg...", "....dgggggggd..."},
            {"................", "................", "................", "................", "................", ".....w..........", "....www...w.....",
             ".....y...www....", "....www...y.....", ".....g...www....", ".....g....g.....", "..g..gg...g.g...", "..gg..g..gg.g...", "...gd.gg.gdgg...",
             "...dgg.gggggd...", "....dgggdggd...."},
            {"................", "................", "................", "................", "................", "................", "..........v.....",
             "...v.....vvv....", "..vvv.....v.....", "...v......g.....", "...g..v...g.....", "...g.vvv.gg.....", "...gg.v..g......", "....g.g.gg.g....",
             "....dgggggd.....", ".....dgggd......"},
        };
        for (int i = 0; i < 4; i++) {
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int color = switch (plants[i][y].charAt(x)) {
                        case 'g' -> 0x6aae45ff;
                        case 'd' -> 0x4c8534ff;
                        case 'w' -> 0xfdf6f9ff;
                        case 'y' -> 0xf6c945ff;
                        case 'v' -> 0xb48be0ff;
                        default -> 0;
                    };
                    p.drawPixel(i * 16 + x, 16 + y, color);
                }
            }
        }
        return texture(p, Texture.TextureWrap.ClampToEdge, Texture.TextureFilter.Nearest);
    }

    /** Wood of the bench: long boards, darker at the joints. */
    private static Texture boardPicture() {
        Pixmap p = new Pixmap(128, 32, Pixmap.Format.RGBA8888);
        Random r = new Random(3);
        for (int y = 0; y < 32; y++) {
            float row = 0.92f + r.nextFloat() * 0.14f;
            for (int x = 0; x < 128; x++) {
                boolean joint = y < 12 ? y % 5 == 4 : x % 7 == 6;
                p.drawPixel(x, y, Blocks.shade(joint ? 0x7a4f31ff : 0xb5794aff, row * (0.96f + r.nextFloat() * 0.08f)));
            }
        }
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
        for (Disposable d : new Disposable[] {avatar, patrick, bench, sky, block, figure, flat, water, atlas, clouds, blob, sprites, boards,
                fullScreen, quad, lake, plants, billboards}) {
            d.dispose();
        }
        land.forEach(Mesh::dispose);
        mountain.forEach(Mesh::dispose);
    }
}
