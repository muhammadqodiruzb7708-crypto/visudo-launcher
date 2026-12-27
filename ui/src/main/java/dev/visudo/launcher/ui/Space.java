package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/** The other side of the black hole: a sun, and every saved world as an earth of its own on its way around it. */
final class Space implements Glass.Backdrop, Disposable {
    /** What kind of place a planet is. */
    enum Kind {
        EARTH, HARDCORE, SERVER, EMPTY
    }

    /** @param seed the same number always gives the same seas and lands */
    record Planet(String name, long seed, Kind kind) {
    }

    static final int MOST = 7;

    private static final String VERTEX = """
            attribute vec3 a_position;
            attribute vec2 a_texCoord0;
            uniform mat4 u_camera;
            varying vec2 v_at;
            void main() {
                v_at = a_texCoord0;
                gl_Position = u_camera * vec4(a_position, 1.0);
            }
            """;
    private static final String HEAD = """
            #ifdef GL_ES
            precision highp float;
            #endif
            varying vec2 v_at;
            uniform float u_time;
            float hash(vec3 p) {
                p = fract(p * 0.1031);
                p += dot(p, p.zyx + 31.32);
                return fract((p.x + p.y) * p.z);
            }
            float noise(vec3 p) {
                vec3 i = floor(p);
                vec3 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                return mix(mix(mix(hash(i), hash(i + vec3(1.0, 0.0, 0.0)), f.x),
                               mix(hash(i + vec3(0.0, 1.0, 0.0)), hash(i + vec3(1.0, 1.0, 0.0)), f.x), f.y),
                           mix(mix(hash(i + vec3(0.0, 0.0, 1.0)), hash(i + vec3(1.0, 0.0, 1.0)), f.x),
                               mix(hash(i + vec3(0.0, 1.0, 1.0)), hash(i + vec3(1.0, 1.0, 1.0)), f.x), f.y), f.z);
            }
            // The ball is wrapped in the squares of a cube, so that its surface is made of blocks.
            vec3 blocks(vec3 m, float n) {
                vec3 a = abs(m);
                vec3 c = m / max(a.x, max(a.y, a.z));
                return normalize((floor(c * n) + 0.5) / n);
            }
            """;
    private static final String PLANET_FRAGMENT = HEAD + """
            uniform vec3 u_right;
            uniform vec3 u_up;
            uniform vec3 u_to;
            uniform vec3 u_sun;
            uniform vec3 u_seed;
            // Turn of the planet, squares along a side, kind, how bright (chosen or not).
            uniform vec4 u_kind;
            float land(vec3 q) {
                return noise(q * 1.6 + u_seed) * 0.55 + noise(q * 3.7 + u_seed * 1.7) * 0.28 + noise(q * 8.0 + u_seed) * 0.17;
            }
            void main() {
                float r = length(v_at);
                vec3 air = u_kind.z < 0.5 ? vec3(0.36, 0.66, 1.0) : u_kind.z < 1.5 ? vec3(1.0, 0.30, 0.16) : u_kind.z < 2.5 ? vec3(0.62, 0.45, 1.0) : vec3(0.6, 0.66, 0.75);
                float edge = fwidth_(r);
                vec3 n = u_right * v_at.x + u_up * v_at.y + u_to * sqrt(max(0.0, 1.0 - r * r));
                float day = dot(n, u_sun);
                if (r > 1.0 + edge) {
                    float glow = exp(-(r - 1.0) * 13.0) * smoothstep(1.5, 1.0, r) * smoothstep(-0.55, 0.7, day) * (u_kind.z > 2.5 ? 0.25 : 0.85);
                    gl_FragColor = vec4(air * glow * u_kind.w, glow * 0.55);
                    return;
                }
                float c = cos(u_kind.x);
                float s = sin(u_kind.x);
                vec3 m = vec3(n.x * c - n.z * s, n.y, n.x * s + n.z * c);
                vec3 q = blocks(m, u_kind.y);
                float grain = 0.90 + 0.20 * hash(floor(q * 211.0));
                float h = land(q);
                float pole = abs(q.y) + (noise(q * 6.0) - 0.5) * 0.16;
                vec3 col;
                float lamps = 0.0;
                float wet = 0.0;
                if (u_kind.z > 2.5) {
                    // Not made yet: bare grey rock with a net of light.
                    col = vec3(0.30, 0.33, 0.38) * (0.6 + 0.7 * h);
                } else if (u_kind.z > 0.5 && u_kind.z < 1.5) {
                    col = h < 0.46 ? vec3(0.95, 0.32, 0.06) : h < 0.53 ? vec3(0.24, 0.10, 0.09) : vec3(0.15, 0.12, 0.14);
                    lamps = h < 0.46 ? 0.75 : 0.0;
                } else {
                    float dry = noise(q * 2.3 + u_seed * 2.3);
                    vec3 green = dry > 0.60 ? vec3(0.80, 0.68, 0.38) : dry > 0.42 ? vec3(0.36, 0.62, 0.22) : vec3(0.17, 0.42, 0.19);
                    wet = step(h, 0.485);
                    col = h < 0.42 ? vec3(0.06, 0.20, 0.50) : h < 0.485 ? vec3(0.13, 0.38, 0.68) : h < 0.503 ? vec3(0.86, 0.78, 0.52)
                            : h < 0.63 ? green : h < 0.68 ? vec3(0.45, 0.44, 0.44) : vec3(0.93, 0.95, 0.98);
                    if (u_kind.z > 1.5) col = mix(col, col.brg, 0.55);
                    if (pole > 0.86) { col = vec3(0.90, 0.95, 1.0); wet = 0.0; }
                    lamps = (1.0 - wet) * step(0.90, hash(floor(q * 97.0) + 3.0)) * step(pole, 0.8);
                }
                col *= grain;
                float light = smoothstep(-0.12, 0.75, day);
                vec3 lit = vec3(1.12, 1.02, 0.90) * light + vec3(0.085, 0.100, 0.150) * (0.7 + 1.1 * max(0.0, dot(n, u_to)));
                vec3 warm = vec3(1.0, 0.45, 0.20) * smoothstep(0.0, 0.12, day) * smoothstep(0.34, 0.10, day) * 0.22;
                vec3 shine = vec3(1.0, 0.92, 0.75) * wet * pow(max(0.0, dot(reflect(-u_sun, n), u_to)), 24.0) * 0.7;
                col = col * (lit + warm) + shine + vec3(1.0, 0.66, 0.28) * lamps * (1.0 - light) * 0.85;
                if (u_kind.z < 0.5 || u_kind.z > 1.5 && u_kind.z < 2.5) {
                    float a = u_kind.x * 0.35 + u_time * 0.004;
                    vec3 w = blocks(vec3(m.x * cos(a) - m.z * sin(a), m.y, m.x * sin(a) + m.z * cos(a)), u_kind.y * 0.8);
                    float cloud = noise(w * vec3(2.6, 5.0, 2.6) + u_seed.zxy) * 0.62 + noise(w * vec3(6.0, 11.0, 6.0) + u_seed) * 0.38;
                    col = mix(col, vec3(1.0, 0.98, 0.96) * (light + 0.02), step(0.575, cloud) * 0.86);
                }
                float rim = pow(1.0 - max(0.0, dot(n, u_to)), 3.0);
                col += air * rim * smoothstep(-0.3, 0.6, day) * 0.75;
                gl_FragColor = vec4(col * u_kind.w, clamp((1.0 + edge - r) / (2.0 * edge), 0.0, 1.0));
            }
            """.replace("fwidth_(r)", "u_pixel").replace("uniform vec3 u_right;", "uniform vec3 u_right;\nuniform float u_pixel;");
    private static final String SUN_FRAGMENT = HEAD + """
            void main() {
                float r = length(v_at) * 3.2;
                float angle = atan(v_at.y, v_at.x);
                float rays = noise(vec3(cos(angle) * 3.0, sin(angle) * 3.0, u_time * 0.12)) * 0.6 + noise(vec3(cos(angle) * 9.0, sin(angle) * 9.0, u_time * 0.2)) * 0.4;
                vec3 c = vec3(1.0, 0.62, 0.26) * exp(-(r - 1.0) * (1.5 + rays * 1.6)) * smoothstep(3.2, 1.2, r) * 0.9;
                if (r < 1.0) {
                    vec3 n = vec3(v_at * 3.2, sqrt(1.0 - r * r));
                    float a = u_time * 0.06;
                    vec3 q = blocks(vec3(n.x * cos(a) - n.z * sin(a), n.y, n.x * sin(a) + n.z * cos(a)), 11.0);
                    float h = noise(q * 3.5 + u_time * 0.10) * 0.6 + noise(q * 9.0 - u_time * 0.16) * 0.4;
                    c = mix(vec3(1.0, 0.55, 0.16), vec3(1.0, 0.97, 0.84), smoothstep(0.30, 0.62, h)) * (0.92 + 0.35 * n.z);
                }
                gl_FragColor = vec4(c, r < 1.0 ? 1.0 : 0.0);
            }
            """;
    private static final String LINE_FRAGMENT = """
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying vec2 v_at;
            uniform float u_time;
            void main() {
                float a = (1.0 - abs(v_at.y)) * (0.35 + 0.65 * v_at.x);
                gl_FragColor = vec4(vec3(0.72, 0.82, 1.0) * a * u_time, 0.0);
            }
            """;

    private static final float SUN = 1.6f;
    private static final int RING = 96;
    /** Zenith, horizon, daylight and the rest, in the order of the scene's own table: deep space. */
    private static final float[] DARK = {0.010f, 0.013f, 0.034f, 0.030f, 0.024f, 0.056f, 0, 0, 0, 2, 0};
    /** From here the hole looks smaller. */
    private static final float GROWN = 0.62f;
    private static final Vector3 UP = new Vector3(0, 1, 0);

    private final Sky sky;
    private final PerspectiveCamera camera = new PerspectiveCamera(46, 1, 1);
    private final ShaderProgram planet = Scene.compile(VERTEX, PLANET_FRAGMENT);
    private final ShaderProgram sun = Scene.compile(VERTEX, SUN_FRAGMENT);
    private final ShaderProgram line = Scene.compile(VERTEX, LINE_FRAGMENT);
    private final Mesh quad = new Mesh(false, 4, 0, VertexAttribute.Position(), VertexAttribute.TexCoords(0));
    private final Mesh ring = new Mesh(false, (RING + 1) * 2, 0, VertexAttribute.Position(), VertexAttribute.TexCoords(0));
    private final float[] corners = new float[20];
    private final float[] ringData = new float[(RING + 1) * 2 * 5];

    private List<Planet> planets = List.of();
    private int chosen = -1;
    /** Flying towards the chosen planet: 0 not at all, 1 waiting above the clouds, 2 falling through them. */
    private int flight;
    private float flightTime;
    private float fall;
    private float time;
    private float age;
    private float pointerX;
    private float pointerY;
    private final Vector3 eye = new Vector3(0, 13, 21);
    private final Vector3 aim = new Vector3();
    private final Vector3 wantEye = new Vector3();
    private final Vector3 wantAim = new Vector3();
    private final Vector3 center = new Vector3();
    private final Vector3 right = new Vector3();
    private final Vector3 up = new Vector3();
    private final Vector3 to = new Vector3();
    private final Vector3 tmp = new Vector3();

    Space(Sky sky) {
        this.sky = sky;
    }

    /** Shows these worlds, seen from far away at first. */
    void show(List<Planet> all) {
        planets = List.copyOf(all);
        chosen = -1;
        flight = 0;
        fall = 0;
        age = 0;
        eye.set(-4, 26, 34);
        aim.set(0, 0, 0);
    }

    /** Changes what is shown without starting the picture anew. */
    void planets(List<Planet> all) {
        planets = List.copyOf(all);
        chosen = Math.min(chosen, planets.size() - 1);
    }

    List<Planet> planets() {
        return planets;
    }

    /** Goes near one of them, or back to all with -1. */
    void choose(int index) {
        chosen = index;
        flight = 0;
        fall = 0;
    }

    int chosen() {
        return chosen;
    }

    /** The planet that is looked at, or null. */
    Planet near() {
        return chosen >= 0 && chosen < planets.size() ? planets.get(chosen) : null;
    }

    /** Somebody tapped here (-1..1); the hole hangs behind everything else. */
    Scene.Touched tap(float x, float y) {
        if (chosen < 0 && hit(x, y) < 0 && Sky.hit(camera, x, y, GROWN)) {
            sky.ripple();
            return Scene.Touched.HOLE;
        }
        return Scene.Touched.NOTHING;
    }

    /** One planet alone, already being flown to. */
    void fly(Planet p) {
        if (chosen < 0 || chosen >= planets.size() || !planets.get(chosen).equals(p)) {
            show(List.of(p));
            chosen = 0;
            place(0, center);
            view(center, 11f, wantEye, wantAim);
            eye.set(wantEye);
            aim.set(wantAim);
        }
        flight = 1;
        flightTime = 0;
        fall = 0;
    }

    /** The world is ready: down through the clouds. */
    void land() {
        flight = 2;
        flightTime = 0;
    }

    /** 0..1: how much of the picture the clouds already cover. */
    float fallen() {
        return fall;
    }

    private static float size(Planet p) {
        return p.kind() == Kind.EMPTY ? 0.7f : 1.12f + (p.seed() & 7) * 0.03f;
    }

    /** The nearest orbit belongs to the world played last. */
    private float orbit(int i) {
        return 4.1f + i * (planets.size() > 5 ? 1.36f : 1.8f);
    }

    /** All go around together, evenly spread, so that no two ever cover each other for long. */
    private float angle(int i) {
        int n = Math.max(3, planets.size());
        // A step that visits every place before it comes back to the first one.
        int step = n % 2 == 1 ? 2 : n == 6 ? 5 : 3;
        if (n == 7) {
            step = 3;
        }
        // They start behind the sun, where we look at their day side.
        return -0.45f - MathUtils.PI2 * (i * step % n) / n - age * 0.02f;
    }

    private void place(int i, Vector3 out) {
        float r = orbit(i);
        float a = angle(i);
        out.set(MathUtils.cos(a) * r * 1.12f, MathUtils.sin(a * 1.0f + i) * 0.25f, MathUtils.sin(a) * r);
    }

    /** A place from which most of the planet's day side is seen, with the planet left of the middle. */
    private void view(Vector3 planetAt, float far, Vector3 outEye, Vector3 outAim) {
        to.set(planetAt).nor();
        right.set(UP).crs(to).nor();
        outEye.set(planetAt).mulAdd(to, -0.50f * far).mulAdd(right, 0.84f * far).mulAdd(UP, 0.20f * far);
        tmp.set(planetAt).sub(outEye).nor().crs(UP).nor();
        outAim.set(planetAt).mulAdd(tmp, flight > 0 ? 0 : far * 0.20f);
    }

    void update(float dt, float x, float y) {
        time += dt;
        age += dt;
        flightTime += dt;
        pointerX += (x - pointerX) * (1 - (float) Math.exp(-4 * dt));
        pointerY += (y - pointerY) * (1 - (float) Math.exp(-4 * dt));
        float speed = 2.6f;
        if (chosen >= 0 && chosen < planets.size()) {
            place(chosen, center);
            float size = size(planets.get(chosen));
            float far = 3.9f * size;
            if (flight == 1) {
                // Closer and closer, but never there before the world is ready.
                far = (1.75f + 3.4f * (float) Math.exp(-flightTime * 0.16f)) * size;
                speed = 1.5f;
            } else if (flight == 2) {
                float k = MathUtils.clamp(flightTime / 0.9f, 0, 1);
                far = MathUtils.lerp(2.0f, 1.12f, k * k) * size;
                fall = MathUtils.clamp((k - 0.25f) / 0.75f, 0, 1);
                speed = 9;
            }
            view(center, far, wantEye, wantAim);
        } else {
            // A young system with few worlds is looked at from nearer.
            float k = MathUtils.clamp((orbit(Math.max(1, planets.size()) - 1) + 2.2f) / 14.5f, 0.56f, 1);
            wantEye.set(pointerX * 1.1f, (13.2f + pointerY * 0.7f) * k, 20.5f * k);
            wantAim.set(0.2f, -0.6f, 1.5f * k);
        }
        float ease = 1 - (float) Math.exp(-speed * dt);
        eye.lerp(wantEye, ease);
        aim.lerp(wantAim, ease);
    }

    /** Puts the place above a planet, 0..1 from the lower left, into the vector; z is how clearly the name may be seen. */
    void nameOf(int i, Vector3 out) {
        place(i, center);
        float shown = MathUtils.clamp(age * 1.2f - 0.5f - i * 0.12f, 0, 1);
        if (chosen >= 0) {
            shown = 0;
        }
        up.set(camera.up);
        out.set(center).mulAdd(up, size(planets.get(i)) * 1.18f);
        camera.project(out, 0, 0, 1, 1);
        out.z = shown;
    }

    /** The planet at this point of the screen (-1..1), or -1. */
    int hit(float x, float y) {
        int best = -1;
        float nearest = Float.MAX_VALUE;
        for (int i = 0; i < planets.size(); i++) {
            place(i, center);
            float far = center.dst(camera.position);
            camera.project(tmp.set(center), 0, 0, 2, 2);
            float dx = (x - (tmp.x - 1)) * camera.viewportWidth / camera.viewportHeight;
            float dy = y - (tmp.y - 1);
            // Small planets are easier to hit than they look.
            float reach = Math.max(0.13f, size(planets.get(i)) * 1.25f / far / (float) Math.tan(Math.toRadians(camera.fieldOfView / 2)));
            float d = (float) Math.hypot(dx, dy);
            if (d < reach && d / reach < nearest) {
                nearest = d / reach;
                best = i;
            }
        }
        return best;
    }

    @Override
    public void render(int width, int height) {
        camera.viewportWidth = width;
        camera.viewportHeight = height;
        float aspect = (float) width / height;
        camera.fieldOfView = aspect >= 1.6f ? 46 : Math.min(74, 46 * (float) Math.pow(1.6f / aspect, 0.8));
        camera.near = 0.05f;
        camera.far = 200;
        camera.position.set(eye);
        camera.up.set(UP);
        camera.direction.set(aim).sub(eye).nor();
        camera.update();
        GL20 gl = Gdx.gl;
        gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
        gl.glDisable(GL20.GL_DEPTH_TEST);
        gl.glDisable(GL20.GL_CULL_FACE);
        gl.glDisable(GL20.GL_BLEND);
        sky.draw(camera.invProjectionView, DARK, time, 0.55f, GROWN);
        gl.glEnable(GL20.GL_BLEND);
        gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        for (int i = 0; i < planets.size(); i++) {
            ring(i);
        }
        List<Integer> order = new ArrayList<>();
        for (int i = -1; i < planets.size(); i++) {
            order.add(i);
        }
        // Far ones first; -1 is the sun.
        order.sort(Comparator.comparingDouble(i -> -distance(i)));
        for (int i : order) {
            if (i < 0) {
                sun();
            } else {
                planet(i);
            }
        }
        gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        gl.glDisable(GL20.GL_BLEND);
    }

    private double distance(int i) {
        if (i < 0) {
            return camera.position.len();
        }
        place(i, center);
        return center.dst(camera.position);
    }

    /** A square that faces the camera. */
    private void face(Vector3 at, float half, float far) {
        to.set(camera.position).sub(at).nor();
        right.set(UP).crs(to).nor();
        up.set(to).crs(right).nor();
        int n = 0;
        for (int c = 0; c < 4; c++) {
            float u = c == 1 || c == 2 ? 1 : -1;
            float v = c >= 2 ? 1 : -1;
            corners[n++] = at.x + (right.x * u + up.x * v) * half;
            corners[n++] = at.y + (right.y * u + up.y * v) * half;
            corners[n++] = at.z + (right.z * u + up.z * v) * half;
            corners[n++] = u * far;
            corners[n++] = v * far;
        }
        quad.setVertices(corners);
    }

    private void sun() {
        face(tmp.setZero(), SUN * 3.2f, 1);
        sun.bind();
        sun.setUniformMatrix("u_camera", camera.combined);
        sun.setUniformf("u_time", time % 1000);
        quad.render(sun, GL20.GL_TRIANGLE_FAN);
    }

    private void planet(int i) {
        Planet p = planets.get(i);
        place(i, center);
        float size = size(p);
        float far = center.dst(camera.position);
        if (far < size * 1.02f || center.sub(camera.position).dot(camera.direction) < 0) {
            return;
        }
        place(i, center);
        // Seen from nearby a ball looks a little larger than its middle section.
        float seen = size * far / (float) Math.sqrt(far * far - size * size);
        face(center, seen * 1.5f, 1.5f);
        planet.bind();
        planet.setUniformMatrix("u_camera", camera.combined);
        planet.setUniformf("u_time", time % 1000);
        planet.setUniformf("u_right", right);
        planet.setUniformf("u_up", up);
        planet.setUniformf("u_to", to);
        planet.setUniformf("u_pixel", (float) (far * Math.tan(Math.toRadians(camera.fieldOfView / 2)) / camera.viewportHeight / seen) * 1.4f);
        planet.setUniformf("u_sun", tmp.set(center).scl(-1).nor());
        Random r = new Random(p.seed());
        planet.setUniformf("u_seed", 5 + r.nextFloat() * 60, 5 + r.nextFloat() * 60, 5 + r.nextFloat() * 60);
        boolean dim = chosen >= 0 && i != chosen;
        planet.setUniformf("u_kind", time * 0.11f + i, 20, p.kind().ordinal(), dim ? 0.55f : 1);
        quad.render(planet, GL20.GL_TRIANGLE_FAN);
    }

    /** The way of a planet: a thin line that is brightest right behind it. */
    private void ring(int i) {
        float r = orbit(i);
        float a = angle(i);
        float half = chosen >= 0 ? 0.014f : 0.036f;
        int n = 0;
        for (int s = 0; s <= RING; s++) {
            float k = s / (float) RING;
            float b = a + k * MathUtils.PI2;
            float y = MathUtils.sin(b + i) * 0.25f;
            for (int side = -1; side <= 1; side += 2) {
                ringData[n++] = MathUtils.cos(b) * (r + side * half) * 1.12f;
                ringData[n++] = y;
                ringData[n++] = MathUtils.sin(b) * (r + side * half);
                ringData[n++] = 1 - k;
                ringData[n++] = side;
            }
        }
        ring.setVertices(ringData);
        line.bind();
        line.setUniformMatrix("u_camera", camera.combined);
        line.setUniformf("u_time", flight > 0 ? 0.12f : 0.42f);
        ring.render(line, GL20.GL_TRIANGLE_STRIP);
    }

    @Override
    public void dispose() {
        planet.dispose();
        sun.dispose();
        line.dispose();
        quad.dispose();
        ring.dispose();
    }
}
