package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;

/**
 * The sky with a black hole in it. Light is followed around the hole step by step, the way its pull bends it, so the
 * thin disc of hot gas is seen in front of the hole and, lifted by the pull, above and below it as well.
 */
final class Sky implements Disposable {
    static final String VERTEX = """
            attribute vec4 a_position;
            uniform mat4 u_back;
            varying vec3 v_ray;
            varying vec2 v_screen;
            void main() {
                v_screen = a_position.xy * 0.5 + 0.5;
                vec4 far = u_back * vec4(a_position.xy, 1.0, 1.0);
                vec4 near = u_back * vec4(a_position.xy, -1.0, 1.0);
                v_ray = far.xyz / far.w - near.xyz / near.w;
                gl_Position = vec4(a_position.xy, 0.0, 1.0);
            }
            """;
    private static final String FRAGMENT = """
            #ifdef GL_ES
            precision highp float;
            #endif
            varying vec3 v_ray;
            uniform vec3 u_zenith;
            uniform vec3 u_horizon;
            // Above 1.5 there is no ground: stars all around.
            uniform float u_stars;
            uniform float u_time;
            uniform vec3 u_hole;
            // Radius of the dark ball, cosine and sine of the disc's slant, strength of its light.
            uniform vec4 u_shape;
            // A wave that runs outwards through space: where it is now, counted in balls, and how strong.
            uniform vec2 u_wave;
            // The disc's axis; we look at it almost from the edge.
            const vec3 AXIS = vec3(0.0, 0.9865, 0.1639);
            const vec3 ALONG = vec3(0.0, -0.1639, 0.9865);
            // Everything around the hole is measured in its own radius; the dark ball looks this much larger than it is.
            const float BALL = 2.598;
            const float INNER = 2.75;
            const float OUTER = 8.7;
            const float FAR = 9.4;
            float hash(vec2 p) {
                vec3 q = fract(vec3(p.xyx) * 0.1031);
                q += dot(q, q.yzx + 33.33);
                return fract((q.x + q.y) * q.z);
            }
            float noise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
            }
            // From white-hot at the inner edge over gold to a dark ember.
            vec3 heat(float k) {
                vec3 c = mix(vec3(1.0, 0.97, 0.90), vec3(1.0, 0.79, 0.47), smoothstep(0.0, 0.38, k));
                c = mix(c, vec3(0.96, 0.47, 0.24), smoothstep(0.32, 0.72, k));
                return mix(c, vec3(0.50, 0.15, 0.10), smoothstep(0.70, 1.0, k));
            }
            // What the disc shines with where the light has crossed it, and how much it hides.
            vec4 disc(vec3 at) {
                float far = length(at);
                float k = (far - INNER) / (OUTER - INNER);
                if (k <= 0.0 || k >= 1.0) {
                    return vec4(0.0);
                }
                vec2 way = vec2(at.x, dot(at, ALONG)) / far;
                float a = u_time * 0.12;
                vec2 turned = vec2(way.x * cos(a) - way.y * sin(a), way.x * sin(a) + way.y * cos(a));
                // Clouds that are drawn out along the way they run, and fine grooves.
                float b = far * 0.55;
                vec2 wound = vec2(turned.x * cos(b) - turned.y * sin(b), turned.x * sin(b) + turned.y * cos(b));
                float cloud = noise(wound * 2.3 + vec2(far * 0.9, 3.0)) * 0.6 + noise(wound * 4.7 + vec2(9.0, far * 2.3)) * 0.4;
                float groove = noise(vec2(far * 5.0, 1.5)) * 0.6 + noise(vec2(far * 13.0, 8.5)) * 0.4;
                float body = smoothstep(0.0, 0.07, k) * smoothstep(1.0, 0.35, k + (cloud - 0.5) * 0.55);
                float thick = body * (0.35 + 0.75 * cloud + 0.35 * groove);
                // One side races towards us and is brighter.
                float rush = 1.0 + 0.42 * way.x;
                return vec4(heat(clamp(k * 1.05 + (0.5 - cloud) * 0.45 + (0.5 - groove) * 0.16, 0.0, 1.0)) * rush, clamp(thick, 0.0, 1.0));
            }
            void main() {
                vec3 d = normalize(v_ray);
                vec3 side = normalize(cross(u_hole, vec3(0.0, 1.0, 0.0)));
                vec3 top = cross(side, u_hole);
                float ahead = dot(d, u_hole);
                vec2 q = vec2(dot(d, side), dot(d, top)) / max(ahead, 0.02) / u_shape.x;
                q = vec2(q.x * u_shape.y + q.y * u_shape.z, q.y * u_shape.y - q.x * u_shape.z);
                float r = length(q);
                float front = smoothstep(0.02, 0.30, ahead);

                // The wave squeezes and stretches whatever it passes.
                float ring = r - u_wave.x;
                float shake = u_wave.y * exp(-ring * ring * 0.9) * sin(ring * 4.5);
                q *= 1.0 + shake * 0.16 / max(r, 0.6);
                r = length(q);
                // Light passing the hole is bent: what is seen near it comes from further out.
                float pull = (1.6 / max(r * r, 1.0) + shake * 0.30) * front;
                vec3 bent = normalize(d - (side * dot(d, side) + top * dot(d, top)) * pull);
                float up = clamp(abs(bent.y), 0.0, 1.0);
                vec3 c = mix(u_horizon, u_zenith, pow(up, 0.55));
                // Thin streaks of high cloud, bent like everything else.
                float veil = noise(vec2(bent.x * 5.0 + u_time * 0.004, bent.y * 26.0)) * noise(vec2(bent.x * 13.0 - u_time * 0.006, bent.y * 60.0 + 9.0));
                c += (u_horizon * 0.55 + 0.05) * veil * smoothstep(0.03, 0.22, bent.y) * smoothstep(0.75, 0.25, bent.y) * 0.9;
                vec2 cell = vec2(atan(bent.x, -bent.z) * 60.0, bent.y * 62.0);
                vec2 id = floor(cell);
                vec2 at = fract(cell) - 0.5;
                float h = hash(id);
                float star = step(0.955, h) * step(max(abs(at.x), abs(at.y)), 0.05 + 0.10 * hash(id + 7.0));
                star *= 0.65 + 0.35 * sin(u_time * 1.7 + h * 900.0);
                c += min(u_stars, 1.0) * star * max(step(1.5, u_stars), smoothstep(0.02, 0.35, bent.y)) * vec3(0.95, 0.95, 1.0);

                if (u_stars > 1.5) {
                    float dust = noise(vec2(bent.x * 2.3 + 4.0, bent.y * 3.1 + bent.z)) * noise(vec2(bent.z * 4.1, bent.x * 3.7 + bent.y * 6.0));
                    c += mix(vec3(0.05, 0.08, 0.20), vec3(0.20, 0.07, 0.13), noise(bent.xz * 1.9 + 7.0)) * dust * 1.3;
                }
                if (r < 14.0 && ahead > 0.0) {
                    float light = u_shape.w;
                    // A wide glow, longer along the disc, that has faded out completely before it ends.
                    float wide = length(q * vec2(0.62, 1.0));
                    c += light * vec3(0.55, 0.36, 0.23) * exp(-wide * 0.95) * 0.85 * smoothstep(14.0, 8.0, r) * front;
                    float edge = smoothstep(0.985, 1.02, r);
                    c *= edge;
                    if (r * BALL < FAR) {
                        vec3 p = vec3(q * BALL, sqrt(FAR * FAR - r * r * BALL * BALL));
                        vec3 v = vec3(0.0, 0.0, -1.0);
                        float spin = 1.5 * r * r * BALL * BALL;
                        float over = dot(p, AXIS);
                        vec3 shine = vec3(0.0);
                        float open = 1.0;
                        // Light that has gone round the hole more than once would only make a flickering seam.
                        float times = 0.0;
                        for (int i = 0; i < 46; i++) {
                            float far = length(p);
                            if (far < 1.0 || open < 0.02 || far > FAR + 0.6) {
                                break;
                            }
                            float go = 0.135 * far;
                            float f2 = far * far;
                            v -= p * (spin / (f2 * f2 * far) * go);
                            vec3 next = p + v * go;
                            float now = dot(next, AXIS);
                            if (now * over < 0.0 && times < 1.5) {
                                times += 1.0;
                                vec4 hot = disc(mix(p, next, over / (over - now)));
                                // Close to the ball the far side is squeezed into less than a dot: it fades into the ring of light.
                                hot.a *= p.z > 0.0 && v.z < -0.75 ? 1.0 : smoothstep(1.01, 1.12, r);
                                shine += hot.rgb * hot.a * open;
                                open *= 1.0 - hot.a;
                            }
                            over = now;
                            p = next;
                        }
                        c = c * open + shine * light * 1.12;
                    }
                    // The thin ring of light that runs around the ball itself.
                    c += vec3(1.0, 0.90, 0.74) * light * exp(-abs(r - 1.012) * 40.0) * 0.80;
                }
                gl_FragColor = vec4(c, 1.0);
            }
            """;

    /** Where the hole hangs, how large it is, and how much its disc leans. */
    static final Vector3 HOLE = new Vector3(0.30f, 0.335f, -1).nor();
    static final float RADIUS = 0.088f;
    private static final float SLANT = 0.40f;
    private static final float WAVE_SECONDS = 3.2f;

    private final ShaderProgram shader = Scene.compile(VERTEX, FRAGMENT);
    private final Mesh screen = new Mesh(true, 4, 0, VertexAttribute.Position());
    private float wave = WAVE_SECONDS;
    private float before;

    Sky() {
        screen.setVertices(new float[] {-1, -1, 0, 1, -1, 0, 1, 1, 0, -1, 1, 0});
    }

    /** 0 for something small in front of the dark ball, 1 for everywhere else: there it would look like dirt on it. */
    static float beside(Vector3 direction, float grown) {
        float far = direction.dst(HOLE) / (RADIUS * grown);
        return Math.max(0, Math.min(1, (far - 1.05f) / 0.5f));
    }

    /** True when this point of the picture (-1..1) lies on the dark ball or close around it. */
    static boolean hit(Camera camera, float x, float y, float grown) {
        Vector3 direction = new Vector3(x, y, 1).prj(camera.invProjectionView).sub(camera.position).nor();
        return direction.dst(HOLE) < Math.max(0.09f, RADIUS * grown * 1.35f);
    }

    /** Somebody has touched the hole: a wave runs out from it. */
    void ripple() {
        wave = 0;
    }

    /** Lets the wave run on. */
    void roll(float time) {
        wave = Math.min(WAVE_SECONDS, wave + Math.max(0, Math.min(0.1f, time - before)));
        before = time;
    }

    float waveAt() {
        return 0.6f + wave / WAVE_SECONDS * 13;
    }

    float waveStrength() {
        float k = wave / WAVE_SECONDS;
        return (1 - k) * (1 - k) * Math.min(1, wave * 6) * (wave < WAVE_SECONDS ? 1.6f : 0);
    }

    /**
     * @param now zenith and horizon colors, then the strength of the stars at 9
     * @param time seconds; they may only start again after many hours, because everything would jump
     * @param light strength of the disc
     * @param grown how many times larger than usual the hole is
     */
    void draw(Matrix4 back, float[] now, float time, float light, float grown) {
        roll(time);
        float k = wave / WAVE_SECONDS;
        float flash = 1 - Math.min(1, k * 3.5f);
        shader.bind();
        shader.setUniformMatrix("u_back", back);
        shader.setUniformf("u_zenith", now[0], now[1], now[2]);
        shader.setUniformf("u_horizon", now[3], now[4], now[5]);
        shader.setUniformf("u_stars", now[9]);
        shader.setUniformf("u_time", time % 40000);
        shader.setUniformf("u_hole", HOLE);
        shader.setUniformf("u_shape", RADIUS * grown, (float) Math.cos(SLANT), (float) Math.sin(SLANT), light * (1 + flash * flash * 1.5f));
        shader.setUniformf("u_wave", waveAt(), waveStrength());
        screen.render(shader, GL20.GL_TRIANGLE_FAN);
    }

    @Override
    public void dispose() {
        shader.dispose();
        screen.dispose();
    }
}
