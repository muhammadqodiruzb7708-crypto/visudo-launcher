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

/** The living background: a golden field under a black hole, the player and Patrick on their bench, and light that follows the clock on the wall. */
final class Scene implements Glass.Backdrop, Disposable {
    /** Where the camera goes for each screen, and what it looks at; it glides from one to the next. */
    enum Shot {
        HOME(-1.50f, 1.62f, 5.0f, -1.28f, 2.02f, -2),
        ACCOUNT(-1.45f, 1.45f, 5.3f, -1.25f, 1.25f, -2),
        SERVERS(9f, 2.6f, -14f, 27f, 9.5f, -44),
        CONTENT(-4.5f, 2.2f, 4.5f, 6.5f, 6.0f, -8),
        SETTINGS(5.0f, 1.9f, 2.0f, -9f, 4.8f, -12);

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
        {0, 0.012f, 0.018f, 0.050f, 0.075f, 0.085f, 0.150f, 0.30f, 0.27f, 0.34f, 1.0f, 1.00f},
        {5, 0.030f, 0.050f, 0.120f, 0.230f, 0.200f, 0.250f, 0.38f, 0.33f, 0.36f, 0.7f, 0.95f},
        {7, 0.110f, 0.200f, 0.380f, 0.690f, 0.560f, 0.470f, 0.78f, 0.67f, 0.56f, 0.10f, 0.55f},
        {10, 0.105f, 0.235f, 0.440f, 0.560f, 0.690f, 0.730f, 0.98f, 0.89f, 0.76f, 0.05f, 0.25f},
        {16, 0.100f, 0.220f, 0.415f, 0.590f, 0.670f, 0.680f, 0.96f, 0.84f, 0.68f, 0.05f, 0.25f},
        {18.5f, 0.085f, 0.095f, 0.210f, 0.560f, 0.300f, 0.210f, 0.70f, 0.48f, 0.40f, 0.35f, 0.80f},
        {20.5f, 0.022f, 0.030f, 0.085f, 0.150f, 0.115f, 0.190f, 0.36f, 0.30f, 0.38f, 0.9f, 1.00f},
        {24, 0.012f, 0.018f, 0.050f, 0.075f, 0.085f, 0.150f, 0.30f, 0.27f, 0.34f, 1.0f, 1.00f},
    };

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
            // From where to where the air gets thicker, and how thick at most.
            uniform vec3 u_haze;
            void main() {
                vec3 t = texture2D(u_texture, v_uv).rgb;
                vec3 c = t * (u_day * v_light.x + u_lamp * v_light.y);
                float air = smoothstep(u_haze.x, u_haze.y, v_far) * u_haze.z;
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

    private static final String GRASS_VERTEX = """
            attribute vec3 a_position;
            attribute vec2 a_texCoord0;
            attribute float a_bend;
            uniform mat4 u_camera;
            uniform vec3 u_eye;
            uniform float u_time;
            varying vec2 v_uv;
            varying float v_far;
            varying float v_gust;
            void main() {
                v_uv = a_texCoord0;
                vec3 p = a_position;
                // Gusts run over the field from left to right; every tuft also trembles by itself.
                float gust = sin(p.x * 0.23 - u_time * 1.15 + sin(p.z * 0.17) * 1.6);
                float tremble = sin(u_time * 2.7 + p.x * 2.1 + p.z * 1.7);
                p.x += a_bend * (0.20 + 0.17 * gust + 0.045 * tremble);
                p.y -= a_bend * (0.05 + 0.05 * gust);
                v_gust = gust * step(0.01, a_bend);
                v_far = length(p - u_eye);
                gl_Position = u_camera * vec4(p, 1.0);
            }
            """;
    private static final String GRASS_FRAGMENT = """
            #ifdef GL_ES
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            #endif
            varying vec2 v_uv;
            varying float v_far;
            varying float v_gust;
            uniform sampler2D u_texture;
            uniform vec3 u_day;
            uniform vec3 u_fog;
            void main() {
                vec4 t = texture2D(u_texture, v_uv);
                if (t.a < 0.5) discard;
                vec3 c = t.rgb * u_day * (1.0 + 0.13 * v_gust);
                c = mix(c, u_fog, smoothstep(18.0, 95.0, v_far) * 0.58);
                gl_FragColor = vec4(c, 1.0);
            }
            """;

    private static final int SPARKS = 26;
    /** Seeds and dust in the wind. */
    private static final int DUST = 70;
    private static final int HEARTS = 7;
    private static final int CROWS = 5;
    /** The figure far out in the field: body, head and two eyes. */
    private static final int STRANGER = 5;
    private static final int BILLBOARDS = SPARKS + DUST + HEARTS + CROWS + STRANGER;
    /** So long the hole takes to swallow the picture. */
    static final float DIVE_SECONDS = 0.75f;
    /** Where the two friends sit on the bench. */
    private static final float PLAYER_X = 0.36f;
    private static final float RABBIT_X = -0.42f;
    private static final float HEART_SECONDS = 1.9f;
    private static final float BENCH_PIXEL = 0.055f;

    final Avatar avatar = new Avatar();
    private final PerspectiveCamera camera = new PerspectiveCamera(46, 1, 1);
    final Sky sky = new Sky();
    private final ShaderProgram block = compile(BLOCK_VERTEX, BLOCK_FRAGMENT);
    private final ShaderProgram figure = compile(FIGURE_VERTEX, FIGURE_FRAGMENT);
    private final ShaderProgram flat = compile(FLAT_VERTEX, FLAT_FRAGMENT);
    private final Texture atlas = Blocks.atlas();
    private final Texture tufts = tuftPicture();
    private final Texture blob = shadowPicture();
    private final Texture sprites = spritePicture();
    private final Texture boards = boardPicture();
    private final ShaderProgram grass = compile(GRASS_VERTEX, GRASS_FRAGMENT);
    private final Patrick patrick = new Patrick();
    private final Boxes bench = new Boxes.Builder(128, 32)
            .box(-24, 6.4f, -5, 48, 2, 10, 0, 0, 0).box(-21, 0, -3.5f, 3, 7, 7, 0, 14, 0).box(18, 0, -3.5f, 3, 7, 7, 0, 14, 0)
            .at(0, 0, 0);
    private final List<Mesh> land = Landscape.land();
    private final List<Mesh> sword = Landscape.sword();
    private final List<Mesh> field = Landscape.grass();
    private final Mesh quad = new Mesh(false, 4, 0, VertexAttribute.Position(), VertexAttribute.TexCoords(0), VertexAttribute.ColorUnpacked());
    private final Mesh billboards = new Mesh(false, BILLBOARDS * 6, 0, VertexAttribute.Position(), VertexAttribute.TexCoords(0), VertexAttribute.ColorUnpacked());
    private final float[] boardData = new float[BILLBOARDS * 6 * 9];
    private int boardSize;
    private final float[] heartAge = new float[HEARTS];
    private float nextHeart = 1.5f;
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
    private boolean diving;
    private float dive;
    /** All of the tall grass is much to draw; slow phones get only the near half. */
    private boolean rich = true;
    /** Where the stranger stands, how long it has been there, and when it goes. */
    private final Vector3 stranger = new Vector3();
    private float strangerAge;
    private float strangerStays = -9;
    private float strangerSeen;
    private final Random chance = new Random();
    /** The sword was touched and still glows: 1 fading to 0. */
    private float struck;

    /** @param fixedHour an hour to stay at (for pictures), or a negative number to follow the clock */
    Scene(float fixedHour) {
        this.fixedHour = fixedHour;
        java.util.Arrays.fill(heartAge, HEART_SECONDS);
        aimCamera(16, 9);
    }

    void go(Shot next) {
        shot = next;
    }

    void rich(boolean on) {
        rich = on;
    }

    boolean rich() {
        return rich;
    }

    /** Lets the black hole swallow the picture, or gives it back. */
    void dive(boolean in) {
        diving = in;
        if (!in) {
            dive = 0;
        }
    }

    /** 0..1: how much of the picture is gone. */
    float dive() {
        return dive;
    }

    /** Glides the camera and moves the figures. Pointer coordinates run from -1 to 1. */
    void update(float dt, float x, float y) {
        time += dt;
        struck = Math.max(0, struck - dt * 0.7f);
        quiet = Math.abs(x - pointerX) + Math.abs(y - pointerY) > 0.004f ? 0 : quiet + dt;
        pointerX = x;
        pointerY = y;
        float ease = 1 - (float) Math.exp(-3.0f * dt);
        eye.lerp(tmp.set(shot.eye).add(x * 0.16f, y * 0.07f, 0), ease);
        aim.lerp(shot.aim, ease);
        dive = diving ? Math.min(1, dive + dt / DIVE_SECONDS) : 0;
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
            nextHeart = 0.7f;
        }
        watchStranger(dt, x, y);
    }

    /** Now and then somebody stands in the far grass. It never comes closer, and it is gone as soon as one looks at it. */
    private void watchStranger(float dt, float x, float y) {
        strangerAge += dt;
        if (strangerAge < strangerStays) {
            camera.project(tmp.set(stranger).add(0, 1.6f, 0), 0, 0, 2, 2);
            boolean looked = quiet < 0.4f && Math.hypot(x - (tmp.x - 1), y - (tmp.y - 1)) < 0.16;
            if (looked) {
                strangerStays = strangerAge;
            }
        }
        float shown = strangerAge > 0.8f && strangerAge < strangerStays ? 1 : 0;
        strangerSeen += (shown - strangerSeen) * (1 - (float) Math.exp(-(shown > 0 ? 1.4f : 9f) * dt));
        if (strangerAge > Math.max(strangerStays, 0) + 16) {
            float z = -30 - chance.nextFloat() * 16;
            float px = eye.x + (0.02f + chance.nextFloat() * 0.62f) * -(z - eye.z);
            stranger.set(px, Landscape.height(Math.round(px), Math.round(z)) - 0.35f, z);
            strangerAge = 0;
            strangerStays = 9 + chance.nextFloat() * 8;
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

    /** What can be touched in the picture. */
    enum Touched {
        NOTHING, PATRICK, SWORD, HOLE
    }

    /** Somebody tapped the picture at this point (-1..1). */
    Touched tap(float x, float y) {
        if (shot.figure() && hit(x, y, RABBIT_X, Avatar.SEAT, Avatar.SEAT + patrick.top(), 0.42f)) {
            patrick.hop();
            avatar.stroke();
            for (int i = 0; i < 4; i++) {
                if (heartAge[i] >= HEART_SECONDS) {
                    heartAge[i] = -0.12f * i;
                }
            }
            return Touched.PATRICK;
        }
        if (shot.figure() && hit(x, y, PLAYER_X, 0, avatar.top(), 0.27f)) {
            avatar.wave();
        } else if (onSword(x, y)) {
            struck = 1;
            return Touched.SWORD;
        } else if (Sky.hit(camera, x, y, 1)) {
            sky.ripple();
            return Touched.HOLE;
        }
        return Touched.NOTHING;
    }

    private boolean onSword(float x, float y) {
        camera.project(tmp.set(Landscape.SWORD_X, 1, Landscape.SWORD_Z), 0, 0, 2, 2);
        float bottom = tmp.y - 1;
        camera.project(tmp.set(Landscape.SWORD_X, Landscape.SWORD_TOP, Landscape.SWORD_Z), 0, 0, 2, 2);
        float half = (tmp.y - 1 - bottom) * 0.11f * camera.viewportHeight / camera.viewportWidth;
        return y > bottom && y < tmp.y - 1 && Math.abs(x - (tmp.x - 1)) < half;
    }

    /** 0 by day, 1 when the lanterns are lit. */
    float night() {
        return MathUtils.clamp((now[10] - 0.5f) * 2, 0, 1);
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

    @Override
    public void render(int width, int height) {
        paintSky(hour());
        aimCamera(width, height);
        GL20 gl = Gdx.gl;
        gl.glDepthMask(true);
        gl.glClear(GL20.GL_DEPTH_BUFFER_BIT | GL20.GL_COLOR_BUFFER_BIT);
        gl.glDisable(GL20.GL_BLEND);
        gl.glDisable(GL20.GL_DEPTH_TEST);
        gl.glDisable(GL20.GL_CULL_FACE);
        drawSky();

        gl.glEnable(GL20.GL_DEPTH_TEST);
        gl.glDepthFunc(GL20.GL_LEQUAL);
        float flicker = now[10] * (1 + 0.035f * MathUtils.sin(time * 7.3f) + 0.03f * MathUtils.sin(time * 11.9f + 1));
        gl.glEnable(GL20.GL_CULL_FACE);
        gl.glCullFace(GL20.GL_BACK);
        drawBlocks(flicker);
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
        drawGrass();
        drawAir();
        gl.glDisable(GL20.GL_DEPTH_TEST);
        gl.glDepthMask(true);
    }

    private void drawBlocks(float flicker) {
        atlas.bind(0);
        block.bind();
        block.setUniformi("u_texture", 0);
        block.setUniformMatrix("u_camera", camera.combined);
        block.setUniformf("u_eye", camera.position);
        block.setUniformf("u_day", now[6], now[7], now[8]);
        block.setUniformf("u_lamp", 1.30f * flicker, 0.72f * flicker, 0.30f * flicker);
        block.setUniformf("u_fog", now[3], now[4], now[5]);
        block.setUniformf("u_haze", 18, 95, 0.58f);
        for (Mesh m : land) {
            m.render(block, GL20.GL_TRIANGLES);
        }
        // The blade's middle glows like something that is still warm.
        float pulse = 0.55f + 0.25f * MathUtils.sin(time * 0.8f) + 2.6f * struck * struck;
        block.setUniformf("u_lamp", 0.62f * pulse, 0.50f * pulse, 0.36f * pulse);
        block.setUniformf("u_haze", 18, 95, 0.34f);
        for (Mesh m : sword) {
            m.render(block, GL20.GL_TRIANGLES);
        }
    }

    private void drawGrass() {
        tufts.bind(0);
        grass.bind();
        grass.setUniformi("u_texture", 0);
        grass.setUniformMatrix("u_camera", camera.combined);
        grass.setUniformf("u_eye", camera.position);
        grass.setUniformf("u_time", time % 1000);
        grass.setUniformf("u_day", now[6], now[7], now[8]);
        grass.setUniformf("u_fog", now[3], now[4], now[5]);
        for (Mesh m : field) {
            // The near tufts come first in the mesh.
            m.render(grass, GL20.GL_TRIANGLES, 0, rich ? m.getNumIndices() : Math.min(m.getNumIndices(), Landscape.NEAR_TUFTS * 12));
        }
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
        // Falling into the hole: everything turns towards it, and the lens gets wider at the edges.
        float k = dive * dive * (3 - 2 * dive);
        camera.direction.lerp(Sky.HOLE, k).nor();
        camera.up.rotate(camera.direction, k * 38);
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
        sky.draw(camera.invProjectionView, now, time, 0.92f + 0.05f * MathUtils.sin(time * 0.7f), grown());
    }

    /** How many times larger than usual the hole is. */
    private float grown() {
        return 1 + 13 * dive * dive * dive;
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

    /** Everything small that floats: seeds in the wind, crows, hearts above Patrick, and embers after dark. */
    private void drawAir() {
        boardSize = 0;
        if (strangerSeen > 0.02f) {
            float dark = 0.05f;
            float x = stranger.x;
            float y = stranger.y;
            float a = strangerSeen * 0.88f;
            billboard(x, y + 0.75f, stranger.z, 0.75f, 1, 0, 3, dark, dark, dark * 1.4f, a);
            billboard(x, y + 1.95f, stranger.z, 0.45f, 1, 0, 3, dark, dark, dark * 1.4f, a);
        }
        for (int i = 0; i < CROWS; i++) {
            float round = time * (0.055f + i * 0.006f) + i * 1.9f;
            float wide = 9 + i * 2.6f;
            float flap = 0.35f + 0.65f * Math.abs(MathUtils.sin(time * (4.2f + i * 0.4f) + i));
            billboard(9 + MathUtils.cos(round) * wide, 12.5f + i * 0.8f + MathUtils.sin(time * 0.4f + i) * 0.7f, -34 + MathUtils.sin(round) * wide,
                    0.42f, flap, 0.12f * MathUtils.sin(round), 1, 0.06f, 0.05f, 0.07f, 0.95f);
        }
        for (int i = 0; i < DUST; i++) {
            float a = i * 2.399f;
            float along = (time * (0.55f + i % 7 * 0.09f) + i * 1.37f) % 22;
            float x = -11 + along;
            float z = 2.4f - (i * 1.93f) % 17 + MathUtils.cos(time * 0.6f + a) * 0.35f;
            float y = 0.5f + (i * 0.53f) % 3.4f + MathUtils.sin(time * 0.7f + a) * 0.3f;
            float shown = MathUtils.clamp(Math.min(along, 22 - along) * 0.7f, 0, 1) * 0.75f;
            billboard(x, y, z, 0.026f + i % 3 * 0.009f, 0.45f + 0.55f * Math.abs(MathUtils.sin(time * 1.3f + a)), time * 0.6f + a, 0,
                    now[6], now[7], now[8], shown);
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
        if (strangerSeen > 0.05f) {
            // It blinks once in a while.
            float open = strangerAge % 4.3f < 0.14f ? 0 : strangerSeen;
            for (int side = -1; side <= 1; side += 2) {
                billboard(stranger.x + side * 0.2f, stranger.y + 2.0f, stranger.z + 0.1f, 0.13f, 0.55f, 0, 3, 1, 0.97f, 0.92f, open);
            }
        }
        float strength = night();
        for (int i = 0; i < SPARKS && strength > 0; i++) {
            float a = i * 2.399f;
            float x = MathUtils.sin(a) * (2 + i % 9) + MathUtils.sin(time * 0.31f + a) * 0.8f;
            float y = 0.4f + (i * 0.37f) % 2.6f + MathUtils.sin(time * 0.53f + a * 2) * 0.35f;
            float z = -0.8f - (i * 0.9f) % 8 + MathUtils.cos(time * 0.27f + a) * 0.8f;
            billboard(x, y, z, 0.022f, 1, 0, 3, 1, 0.52f, 0.20f, strength * Math.max(0, MathUtils.sin(time * 1.3f + a * 3)) * 0.9f);
        }
        flushBillboards(true);
    }

    /** @param sprite 0 seed, 1 crow, 2 heart, 3 plain */
    private void billboard(float x, float y, float z, float size, float flat, float turn, int sprite, float r, float g, float b, float alpha) {
        if (sprite != 2) {
            alpha *= Sky.beside(tmp.set(x, y, z).sub(camera.position).nor(), grown());
        }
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

    static ShaderProgram compile(String vertex, String fragment) {
        ShaderProgram s = new ShaderProgram(vertex, fragment);
        if (!s.isCompiled()) {
            throw new IllegalStateException("shader: " + s.getLog());
        }
        return s;
    }

    /** Four tufts of dry grass: dark at the root, burning gold at the tips. */
    private static Texture tuftPicture() {
        int w = 26;
        int h = 32;
        Pixmap p = new Pixmap(w * 4, h, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        p.setColor(0);
        p.fill();
        Random r = new Random(4);
        int[] steps = {0x2f1822ff, 0x4d2628ff, 0x7a3d2cff, 0xa8642eff, 0xd1973cff, 0xeec565ff, 0xf8dc93ff};
        for (int i = 0; i < 4; i++) {
            for (int blade = 0; blade < 15; blade++) {
                float x = 3 + r.nextFloat() * (w - 6);
                float lean = (r.nextFloat() - 0.38f) * 11;
                int tall = 13 + r.nextInt(h - 14);
                float light = r.nextFloat() * 1.3f - 0.65f;
                for (int y = 0; y < tall; y++) {
                    float up = y / (float) h;
                    int px = Math.round(x + lean * (y / (float) tall) * (y / (float) tall));
                    if (px < 0 || px >= w) {
                        break;
                    }
                    int color = steps[MathUtils.clamp(Math.round(up * 6.4f + light), 0, steps.length - 1)];
                    p.drawPixel(i * w + px, h - 1 - y, color);
                    if (y < tall * 0.45f && px + 1 < w) {
                        p.drawPixel(i * w + px + 1, h - 1 - y, Blocks.shade(color, 0.86f));
                    }
                }
            }
        }
        return texture(p, Texture.TextureWrap.ClampToEdge, Texture.TextureFilter.Nearest);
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

    /** Small pictures in eight columns: a seed, a crow, a heart and a dot. */
    private static Texture spritePicture() {
        Pixmap p = new Pixmap(64, 32, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        String[] seed = {"........", "...a....", "..aab...", ".aaabb..", "..abb...", "...b....", "........", "........"};
        String[] crow = {"........", "cc....cc", ".cc..cc.", "..cccc..", "...cc...", "...cc...", "........", "........"};
        String[] heart = {"........", ".hh.hh..", "hwhhhhh.", "hhhhhhh.", ".hhhhh..", "..hhh...", "...h....", "........"};
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 8; x++) {
                char a = seed[y / 2].charAt(x);
                p.drawPixel(x, y, a == 'a' ? 0xffe3a0ff : a == 'b' ? 0xd99a45ff : 0xffe3a000);
                p.drawPixel(8 + x, y, crow[y / 2].charAt(x) == 'c' ? 0xffffffff : 0xffffff00);
                char h = heart[y / 2].charAt(x);
                p.drawPixel(16 + x, y, h == 'h' ? 0xd8283fff : h == 'w' ? 0xffb0b8ff : 0xd8283f00);
                p.drawPixel(24 + x, y, 0xffffffff);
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
                p.drawPixel(x, y, Blocks.shade(joint ? 0x33241fff : 0x5d4436ff, row * (0.96f + r.nextFloat() * 0.08f)));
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
        for (Disposable d : new Disposable[] {avatar, patrick, bench, sky, block, figure, flat, grass, atlas, tufts, blob, sprites, boards,
                quad, billboards}) {
            d.dispose();
        }
        land.forEach(Mesh::dispose);
        sword.forEach(Mesh::dispose);
        field.forEach(Mesh::dispose);
    }
}
