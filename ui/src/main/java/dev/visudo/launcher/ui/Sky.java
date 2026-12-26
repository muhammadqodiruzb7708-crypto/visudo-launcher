package dev.visudo.launcher.ui;

import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;

/** The sky with a black hole in it: the hole bends the stars around itself, and hot gas runs around it in a thin disc. */
final class Sky implements Disposable {
    private static final String VERTEX = """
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
            // From white-hot at the inner edge over gold to a dark ember, with a cold rim.
            vec3 heat(float k) {
                vec3 c = mix(vec3(1.0, 0.97, 0.90), vec3(1.0, 0.78, 0.46), smoothstep(0.0, 0.35, k));
                c = mix(c, vec3(0.93, 0.42, 0.34), smoothstep(0.3, 0.75, k));
                return mix(c, vec3(0.34, 0.60, 0.68), smoothstep(0.72, 1.0, k));
            }
            void main() {
                vec3 d = normalize(v_ray);
                vec3 side = normalize(cross(u_hole, vec3(0.0, 1.0, 0.0)));
                vec3 top = cross(side, u_hole);
                float ahead = dot(d, u_hole);
                vec2 q = vec2(dot(d, side), dot(d, top)) / max(ahead, 0.001) / u_shape.x;
                q = vec2(q.x * u_shape.y + q.y * u_shape.z, q.y * u_shape.y - q.x * u_shape.z);
                float r = ahead > 0.0 ? length(q) : 1000.0;

                // Light passing the hole is bent: what is seen near it comes from further out.
                float pull = 1.6 / max(r * r, 1.0);
                vec3 bent = normalize(d - (side * dot(d, side) + top * dot(d, top)) * pull * step(0.0, ahead));
                float up = clamp(abs(bent.y), 0.0, 1.0);
                vec3 c = mix(u_horizon, u_zenith, pow(up, 0.55));
                // Thin streaks of high cloud, drawn towards the hole.
                float veil = noise(vec2(d.x * 5.0 + u_time * 0.004, d.y * 26.0)) * noise(vec2(d.x * 13.0 - u_time * 0.006, d.y * 60.0 + 9.0));
                c += (u_horizon * 0.55 + 0.05) * veil * smoothstep(0.03, 0.22, d.y) * smoothstep(0.75, 0.25, d.y) * 0.9;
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
                if (r < 14.0) {
                    float light = u_shape.w;
                    // A wide glow, longer along the disc.
                    float wide = length(q * vec2(0.55, 1.0));
                    c += light * vec3(0.55, 0.40, 0.30) * exp(-wide * 0.85) * 0.9;
                    // The far side of the disc, lifted over and under the ball by its pull: brush strokes that run around it.
                    float angle = atan(q.y, q.x);
                    float oval = r * (1.0 - 0.10 * cos(2.0 * angle - 0.5));
                    float halo = (oval - 1.0) / 1.15;
                    // Counted on a circle, so that there is no seam where the angle starts again.
                    vec2 way = vec2(cos(angle - r * 0.9 + u_time * 0.10), sin(angle - r * 0.9 + u_time * 0.10));
                    float swirl = noise(way * 2.6 + r * 4.0) * 0.55 + noise(way * 5.0 + vec2(r * 11.0, 7.0)) * 0.45;
                    float band = smoothstep(0.0, 0.05, halo) * smoothstep(1.0, 0.55, halo + swirl * 0.42);
                    // One side races towards us and is brighter.
                    float rush = 1.0 + 0.30 * q.x / max(r, 0.001);
                    c = mix(c, heat(clamp(halo * 0.95 + swirl * 0.42 - 0.10, 0.0, 1.0)) * rush * light, band * (0.60 + 0.40 * swirl));
                    // The ball itself and the thin ring of light around it.
                    c *= smoothstep(0.975, 1.02, r);
                    c += vec3(1.0, 0.93, 0.80) * light * exp(-abs(r - 1.05) * 24.0) * 0.95;
                    // The near side of the disc crosses in front of the ball, thin because it is seen almost from its edge.
                    float x = abs(q.x);
                    float thick = 0.030 + 0.150 * exp(-x * 0.42);
                    float y = (q.y + 0.05 * exp(-x * 0.5)) / thick;
                    float flow = noise(vec2(q.x * 1.3 - u_time * 0.25, q.y * 24.0)) * 0.6 + noise(vec2(q.x * 3.1 - u_time * 0.5, q.y * 60.0 + 5.0)) * 0.4;
                    float front = exp(-y * y) * smoothstep(8.2, 1.0, x + flow * 1.5);
                    c = mix(c, heat(clamp(x * 0.10 + abs(y) * 0.30 + (flow - 0.5) * 0.5, 0.0, 1.0)) * rush * light * 1.05, clamp(front * (0.75 + 0.6 * flow), 0.0, 1.0));
                    c += vec3(1.0, 0.92, 0.78) * light * exp(-y * y * 9.0) * smoothstep(6.4, 0.6, x) * 0.55;
                }
                gl_FragColor = vec4(c, 1.0);
            }
            """;

    /** Where the hole hangs, how large it is, and how much its disc leans. */
    static final Vector3 HOLE = new Vector3(0.30f, 0.335f, -1).nor();
    private static final float RADIUS = 0.088f;
    private static final float SLANT = 0.40f;

    private final ShaderProgram shader = Scene.compile(VERTEX, FRAGMENT);
    private final Mesh screen = new Mesh(true, 4, 0, VertexAttribute.Position());

    Sky() {
        screen.setVertices(new float[] {-1, -1, 0, 1, -1, 0, 1, 1, 0, -1, 1, 0});
    }

    /**
     * @param now zenith and horizon colors, then the strength of the stars at 9
     * @param light strength of the disc
     * @param grown how many times larger than usual the hole is
     */
    void draw(Matrix4 back, float[] now, float time, float light, float grown) {
        shader.bind();
        shader.setUniformMatrix("u_back", back);
        shader.setUniformf("u_zenith", now[0], now[1], now[2]);
        shader.setUniformf("u_horizon", now[3], now[4], now[5]);
        shader.setUniformf("u_stars", now[9]);
        shader.setUniformf("u_time", time % 1000);
        shader.setUniformf("u_hole", HOLE);
        shader.setUniformf("u_shape", RADIUS * grown, (float) Math.cos(SLANT), (float) Math.sin(SLANT), light);
        screen.render(shader, GL20.GL_TRIANGLE_FAN);
    }

    @Override
    public void dispose() {
        shader.dispose();
        screen.dispose();
    }
}
