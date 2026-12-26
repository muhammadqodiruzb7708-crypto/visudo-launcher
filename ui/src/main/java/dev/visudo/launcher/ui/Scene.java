package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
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
import dev.visudo.launcher.core.Look;
import java.time.LocalTime;
import java.util.List;
import java.util.Random;

/** The living background: the player and an animal side by side in a wide land, under a sky the player has chosen, in light that follows the clock on the wall. */
final class Scene implements Glass.Backdrop, Disposable {
    /** Where the camera goes for each screen, and what it looks at; it glides from one to the next. */
    enum Shot {
        HOME(-1.50f, 1.62f, 5.0f, -1.28f, 2.02f, -2),
        ACCOUNT(-1.45f, 1.45f, 5.3f, -1.25f, 1.25f, -2),
        SERVERS(9f, 2.6f, -14f, 27f, 9.5f, -44),
        CONTENT(-4.5f, 2.2f, 4.5f, 6.5f, 6.0f, -8),
        SETTINGS(5.0f, 1.9f, 2.0f, -9f, 4.8f, -12),
        SKY(-2.2f, 1.62f, 5.0f, -1.95f, 2.45f, -2);

        final Vector3 eye;
        final Vector3 aim;

        Shot(float x, float y, float z, float aimX, float aimY, float aimZ) {
            this.eye = new Vector3(x, y, z);
            this.aim = new Vector3(aimX, aimY, aimZ);
        }

        boolean figure() {
            return this == HOME || this == ACCOUNT || this == SKY;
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
            // The blast from the hole: ground x and z it starts from, how far its front has run, and how strong it is.
            uniform vec4 u_blast;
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
                if (u_blast.w > 0.0) {
                    // Its pressure front shoves every blade away from the hole as it passes, dragging a storm behind it.
                    vec2 away = p.xz - u_blast.xy;
                    float dist = length(away);
                    vec2 dir = dist > 0.001 ? away / dist : vec2(0.0, 1.0);
                    float band = exp(-pow((dist - u_blast.z) * 0.16, 2.0));
                    float wake = smoothstep(u_blast.z + 2.0, u_blast.z - 22.0, dist) * 0.5;
                    float shove = (band + wake) * u_blast.w;
                    p.x += a_bend * dir.x * shove * 3.1;
                    p.z += a_bend * dir.y * shove * 3.1;
                    p.y -= a_bend * shove * 1.1;
                    gust = max(gust, shove * 1.5);
                }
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
    /** What falls or floats in the air when the player wants that. */
    private static final int FALLING = 170;
    /** Straw that a blast tears out of the field. */
    private static final int STRAW = 110;
    private static final int BILLBOARDS = SPARKS + DUST + HEARTS + CROWS + STRANGER + FALLING + STRAW;
    /** So long the hole takes to swallow the picture. */
    static final float DIVE_SECONDS = 0.75f;
    /** Where the two friends sit on the bench. */
    private static final float PLAYER_X = 0.36f;
    private static final float RABBIT_X = -0.42f;
    private static final float HEART_SECONDS = 1.9f;

    final Avatar avatar = new Avatar();
    private final PerspectiveCamera camera = new PerspectiveCamera(46, 1, 1);
    final Sky sky = new Sky();
    private final ShaderProgram block = compile(BLOCK_VERTEX, BLOCK_FRAGMENT);
    private final ShaderProgram figure = compile(FIGURE_VERTEX, FIGURE_FRAGMENT);
    private final ShaderProgram flat = compile(FLAT_VERTEX, FLAT_FRAGMENT);
    private Texture atlas;
    private Texture tufts;
    private final Texture blob = shadowPicture();
    private final Texture sprites = spritePicture();
    private final ShaderProgram grass = compile(GRASS_VERTEX, GRASS_FRAGMENT);
    private Pet pet;
    private Furniture seat;
    private final OpenSky open = new OpenSky();
    /** What is worn at the moment; a copy, because the player's own changes while the picture stays. */
    private Look worn;
    private List<Mesh> land;
    private final List<Mesh> sword = Landscape.sword();
    private List<Mesh> field;
    private final Mesh quad = new Mesh(false, 4, 0, VertexAttribute.Position(), VertexAttribute.TexCoords(0), VertexAttribute.ColorUnpacked());
    private final Mesh billboards = new Mesh(false, BILLBOARDS * 6, 0, VertexAttribute.Position(), VertexAttribute.TexCoords(0), VertexAttribute.ColorUnpacked());
    private final float[] boardData = new float[BILLBOARDS * 6 * 9];
    private int boardSize;
    private final float[] heartAge = new float[HEARTS];
    private float nextHeart = 1.5f;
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
    /** The hole was touched: seconds since the blast, or a large number when there is none. */
    private float blast = 99;
    private static final float BLAST_SECONDS = 2.8f;
    /** Where on the ground, under the hole, the wave starts. */
    private static final float BLAST_X = 14;
    private static final float BLAST_Z = -42;
    private static final float BLAST_SPEED = 46;

    /** @param fixedHour an hour to stay at (for pictures), or a negative number to follow the clock */
    Scene(float fixedHour, Look look, FileHandle picture) {
        this.fixedHour = fixedHour;
        wear(look, picture);
        java.util.Arrays.fill(heartAge, HEART_SECONDS);
        aimCamera(16, 9);
    }

    /** Changes what is different from before; everything else goes on without a break. */
    void wear(Look look, FileHandle picture) {
        Look old = worn;
        if (old == null || old.ground != look.ground) {
            if (old != null) {
                atlas.dispose();
                tufts.dispose();
                land.forEach(Mesh::dispose);
                field.forEach(Mesh::dispose);
            }
            atlas = Blocks.atlas(look.ground);
            tufts = tuftPicture(look.ground);
            land = Landscape.land(look.ground);
            field = Landscape.grass(look.ground);
        }
        if (old == null || old.pet != look.pet) {
            if (old != null) {
                pet.dispose();
            }
            pet = Pet.of(look.pet);
        }
        if (old == null || old.seat != look.seat) {
            if (old != null) {
                seat.dispose();
            }
            seat = new Furniture(look.seat);
        }
        if (look.sky == Look.Sky.PICTURE) {
            open.picture(picture);
        }
        worn = new Look();
        worn.ground = look.ground;
        worn.pet = look.pet;
        worn.seat = look.seat;
        worn.sky = look.sky;
        worn.air = look.air;
        worn.time = look.time;
        worn.wide = look.wide;
        worn.sword = look.sword;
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
        blast += dt;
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
        pet.update(dt, avatar.petting(), (x - (tmp.x - 1)) * (1 - calm));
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
            stranger.set(px, Landscape.height(worn.ground, Math.round(px), Math.round(z)) - 0.35f, z);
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
        NOTHING, PET, SWORD, HOLE
    }

    /** Somebody tapped the picture at this point (-1..1). */
    Touched tap(float x, float y) {
        if (shot.figure() && hit(x, y, RABBIT_X, Avatar.SEAT, Avatar.SEAT + pet.top(), 0.42f)) {
            pet.hop();
            avatar.stroke();
            for (int i = 0; i < 4; i++) {
                if (heartAge[i] >= HEART_SECONDS) {
                    heartAge[i] = -0.12f * i;
                }
            }
            return Touched.PET;
        }
        if (shot.figure() && hit(x, y, PLAYER_X, 0, avatar.top(), 0.27f)) {
            avatar.wave();
        } else if (worn.sword && onSword(x, y)) {
            struck = 1;
            return Touched.SWORD;
        } else if (Sky.hit(camera, x, y, 1)) {
            sky.ripple();
            blast = 0;
            return Touched.HOLE;
        }
        return Touched.NOTHING;
    }

    private boolean onSword(float x, float y) {
        camera.project(tmp.set(Landscape.SWORD_X, 0.1f, Landscape.SWORD_Z), 0, 0, 2, 2);
        float bottom = tmp.y - 1;
        camera.project(tmp.set(Landscape.SWORD_X, Landscape.SWORD_TOP, Landscape.SWORD_Z), 0, 0, 2, 2);
        float half = (tmp.y - 1 - bottom) * 0.24f * camera.viewportHeight / camera.viewportWidth;
        return y > bottom && y < tmp.y - 1 && Math.abs(x - (tmp.x - 1)) < half;
    }

    /** 0 by day, 1 when the lanterns are lit. */
    float night() {
        return MathUtils.clamp((0.75f - now[6]) / 0.35f, 0, 1);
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
            out.set(RABBIT_X, Avatar.SEAT + pet.top() + 0.10f, 0);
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
        seat.render(figure, time, now);
        avatar.render(figure, PLAYER_X, 0, 0);
        pet.render(figure, RABBIT_X, Avatar.SEAT, -0.02f, 14);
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
        if (!worn.sword) {
            return;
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
        grass.setUniformf("u_blast", BLAST_X, BLAST_Z, BLAST_SPEED * blast, blastStrength());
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
        float shake = blastStrength();
        if (shake > 0) {
            camera.position.add(MathUtils.sin(time * 31) * 0.03f * shake, MathUtils.sin(time * 27 + 2) * 0.02f * shake, shake * 0.06f);
        }
        camera.up.set(0, 1, 0);
        camera.direction.set(aim).sub(eye).nor();
        // Falling into the hole: everything turns towards it, and the lens gets wider at the edges.
        float k = dive * dive * (3 - 2 * dive);
        camera.direction.lerp(Sky.HOLE, k).nor();
        camera.up.rotate(camera.direction, k * 38);
        camera.update();
    }

    private float hour() {
        float hour = worn.time.hour();
        if (hour < 0) {
            LocalTime t = LocalTime.now();
            hour = fixedHour >= 0 ? fixedHour : t.getHour() + t.getMinute() / 60f;
        }
        // Stars cannot be seen at noon, nor the sun at midnight.
        if (worn.sky.night() && hour > 4.5f && hour < 21) {
            hour = 22;
        } else if (worn.sky == Look.Sky.SUN) {
            hour = MathUtils.clamp(hour, 7.5f, 18);
        }
        return hour;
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
        // Over green hills and under the sun the day is a friendly one.
        float day = MathUtils.clamp((now[6] - 0.45f) / 0.45f, 0, 1);
        float vivid = day * (worn.sky == Look.Sky.SUN || worn.ground == Look.Ground.HILLS ? 0.85f : worn.ground == Look.Ground.SAND || worn.ground == Look.Ground.FLAT ? 0.55f : 0);
        float[] blue = {0.10f, 0.34f, 0.80f, 0.56f, 0.78f, 0.96f, 1.02f, 0.98f, 0.92f};
        for (int c = 0; c < blue.length; c++) {
            now[c] = MathUtils.lerp(now[c], blue[c], vivid);
        }
        now[10] = Math.max(now[10], seat.fire(time));
    }

    private void drawSky() {
        if (worn.sky != Look.Sky.HOLE && dive == 0) {
            sky.roll(time);
            open.draw(worn.sky, worn.wide, camera.invProjectionView, now, time, sky.waveAt(), sky.waveStrength(), Sky.HOLE,
                    camera.viewportWidth / camera.viewportHeight);
            return;
        }
        // Whatever is in the sky, the way to the worlds leads through the hole: then it opens there.
        float how = worn.sky == Look.Sky.HOLE ? grown() : 0.05f + 14 * dive * dive;
        sky.draw(camera.invProjectionView, now, time, 0.92f + 0.05f * MathUtils.sin(time * 0.7f), how);
    }

    /** 0..1: rises at once when the hole is touched, holds while the wave runs, then fades. */
    private float blastStrength() {
        if (blast >= BLAST_SECONDS) {
            return 0;
        }
        return smooth(blast / 0.1f) * (1 - smooth((blast - 1.3f) / (BLAST_SECONDS - 1.3f)));
    }

    private static float smooth(float x) {
        float k = MathUtils.clamp(x, 0, 1);
        return k * k * (3 - 2 * k);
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

    /** Everything small that floats: seeds in the wind, crows, hearts above the animal, and embers after dark. */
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
                billboard(RABBIT_X - 0.16f + i * 0.09f + sway, Avatar.SEAT + pet.top() * 0.8f + age * 0.75f, 0.22f,
                        0.055f + 0.02f * MathUtils.sin(Math.min(1, age * 5) * MathUtils.PI / 2), 1, sway, 2, 1, 1, 1, Math.min(1, (1 - age) * 2.5f));
            }
        }
        fall();
        straw();
        flushBillboards(false);
        if (strangerSeen > 0.05f) {
            // It blinks once in a while.
            float open = strangerAge % 4.3f < 0.14f ? 0 : strangerSeen;
            for (int side = -1; side <= 1; side += 2) {
                billboard(stranger.x + side * 0.2f, stranger.y + 2.0f, stranger.z + 0.1f, 0.13f, 0.55f, 0, 3, 1, 0.97f, 0.92f, open);
            }
        }
        if (worn.air == Look.Air.FIREFLIES) {
            for (int i = 0; i < FALLING / 2; i++) {
                float a = i * 2.399f;
                float x = -7 + (i * 0.7549f) % 1 * 15 + MathUtils.sin(time * 0.37f + a) * 1.1f;
                float y = 0.35f + (i * 0.37f) % 1 * 2.4f + MathUtils.sin(time * 0.61f + a * 2) * 0.35f;
                float z = 1.6f - (i * 0.5698f) % 1 * 12 + MathUtils.cos(time * 0.43f + a) * 0.9f;
                float on = Math.max(0, MathUtils.sin(time * 1.1f + a * 5));
                billboard(x, y, z, 0.026f, 1, 0, 3, 0.72f, 1, 0.34f, on * 0.95f);
                billboard(x, y, z, 0.075f, 1, 0, 3, 0.35f, 0.6f, 0.12f, on * 0.16f);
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

    private void fall() {
        Look.Air air = worn.air;
        if (air == Look.Air.CALM || air == Look.Air.FIREFLIES) {
            return;
        }
        boolean rain = air == Look.Air.RAIN;
        boolean snow = air == Look.Air.SNOW;
        float speed = rain ? 9 : snow ? 0.75f : 0.6f;
        for (int i = 0; i < FALLING; i++) {
            float a = i * 2.399f;
            float own = 0.75f + (i * 0.618f) % 1 * 0.5f;
            float high = 7.5f;
            float y = high - (time * speed * own + i * 1.71f) % high;
            float x = -8 + (i * 0.7549f % 1 * 17 + time * (rain ? 0.5f : 0.45f) * own) % 17 + (rain ? 0 : MathUtils.sin(time * 0.9f * own + a) * 0.45f);
            float z = 2.8f - (i * 0.5698f) % 1 * 15;
            float turn = rain ? 0.06f : time * own * 1.4f + a;
            float flat = rain ? 16 : snow ? 1 : 0.25f + 0.75f * Math.abs(MathUtils.sin(time * 1.9f * own + a));
            float light = (now[6] + now[7] + now[8]) / 3;
            float shown = Math.min(1, y * 2) * Math.min(1, (high - y) * 1.5f);
            if (rain) {
                billboard(x, y, z, 0.0055f, flat, turn, 3, 0.62f, 0.72f, 0.86f, 0.42f * shown);
            } else if (snow) {
                billboard(x, y, z, 0.018f + i % 4 * 0.006f, flat, turn, 3, 0.3f + light, 0.3f + light, 0.34f + light, 0.9f * shown);
            } else if (air == Look.Air.PETALS) {
                float pale = i % 3 * 0.07f;
                billboard(x, y, z, 0.036f, flat, turn, 3, light * 1.05f, light * (0.66f + pale), light * (0.78f + pale), 0.95f * shown);
            } else {
                float red = i % 4 * 0.12f;
                billboard(x, y, z, 0.044f, flat, turn, 3, light * 0.95f, light * (0.30f + red), light * 0.10f, 0.95f * shown);
            }
        }
    }

    /** The blast tears straw out of the field and throws it past the camera. */
    private void straw() {
        float strength = blastStrength();
        if (strength <= 0) {
            return;
        }
        boolean snow = worn.ground == Look.Ground.SNOW;
        boolean sand = worn.ground == Look.Ground.SAND;
        boolean green = worn.ground == Look.Ground.HILLS || worn.ground == Look.Ground.FLAT;
        for (int i = 0; i < STRAW; i++) {
            float a = i * 2.399f;
            float x = -9 + (i * 0.7549f) % 1 * 20;
            float z = -26 + (i * 0.5698f) % 1 * 27;
            // Each one starts when the front reaches it.
            float t = blast - (float) Math.hypot(x - BLAST_X, z - BLAST_Z) / BLAST_SPEED;
            if (t <= 0) {
                continue;
            }
            float own = 0.7f + (i * 0.618f) % 1 * 0.6f;
            float px = x - t * 4.6f * own;
            float py = 0.4f + (i * 0.37f) % 1 + t * 2.6f * own - t * t * 0.75f + MathUtils.sin(t * 7 + a) * 0.12f;
            float pz = z + t * 11 * own;
            float light = i % 3 * 0.12f + 0.75f;
            billboard(px, py, pz, snow || sand ? 0.030f : 0.075f, snow || sand ? 1 : 0.16f, t * 6 * own + a, 3,
                    now[6] * light * (green ? 0.45f : 1), now[7] * light * (snow ? 1 : green ? 0.72f : 0.74f), now[8] * light * (snow ? 1.05f : sand ? 0.5f : 0.28f),
                    strength * Math.min(1, t * 6));
        }
    }

    /** @param sprite 0 seed, 1 crow, 2 heart, 3 plain */
    private void billboard(float x, float y, float z, float size, float flat, float turn, int sprite, float r, float g, float b, float alpha) {
        if (sprite != 2 && worn.sky == Look.Sky.HOLE) {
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
    private static Texture tuftPicture(Look.Ground ground) {
        int w = 26;
        int h = 32;
        Pixmap p = new Pixmap(w * 4, h, Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);
        p.setColor(0);
        p.fill();
        Random r = new Random(4);
        int[] steps = switch (ground) {
            case HILLS -> new int[] {0x244a1eff, 0x2f6126ff, 0x3f7f2eff, 0x529a38ff, 0x6cb748ff, 0x8fd160ff, 0xb4e684ff};
            case FLAT -> new int[] {0x3c5a2aff, 0x4a6f32ff, 0x5b873dff, 0x6c9c47ff, 0x82b257ff, 0x9cc66cff, 0xb8d98aff};
            case SNOW -> new int[] {0x7d7488ff, 0x94899aff, 0xaaa0a8ff, 0xc3b9baff, 0xd8d0ccff, 0xe9e5e2ff, 0xf6f5f5ff};
            case SAND -> new int[] {0x6e5236ff, 0x846643ff, 0x9a7b50ff, 0xaf905fff, 0xc4a673ff, 0xd6bb89ff, 0xe5cfa2ff};
            default -> new int[] {0x2f1822ff, 0x4d2628ff, 0x7a3d2cff, 0xa8642eff, 0xd1973cff, 0xeec565ff, 0xf8dc93ff};
        };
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
        if (ground == Look.Ground.HILLS) {
            // Small flowers among the blades.
            int[] petals = {0xffffffff, 0xffd84aff, 0xf2f2ffff, 0xe98ad0ff};
            for (int i = 0; i < 3; i++) {
                int x = i * w + 6 + r.nextInt(w - 12);
                int y = 3 + r.nextInt(6);
                for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    p.drawPixel(x + d[0], y + d[1], petals[r.nextInt(petals.length)]);
                }
                p.drawPixel(x, y, 0xffb52eff);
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
    static Texture boardPicture() {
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
        for (Disposable d : new Disposable[] {avatar, pet, seat, sky, open, block, figure, flat, grass, atlas, tufts, blob, sprites,
                quad, billboards}) {
            d.dispose();
        }
        land.forEach(Mesh::dispose);
        sword.forEach(Mesh::dispose);
        field.forEach(Mesh::dispose);
    }
}
