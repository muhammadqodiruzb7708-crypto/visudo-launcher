package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import dev.visudo.launcher.core.Look;

/** A sky without the hole: the sun, a large moon, the stars of our galaxy, northern lights, or a picture of the player's own. */
final class OpenSky implements Disposable {
    private static final int LARGEST = 2048;
    private static final String FRAGMENT = """
            #ifdef GL_ES
            precision highp float;
            #endif
            varying vec3 v_ray;
            varying vec2 v_screen;
            uniform vec3 u_zenith;
            uniform vec3 u_horizon;
            uniform float u_stars;
            uniform float u_time;
            // Where the main thing hangs.
            uniform vec3 u_hole;
            // 1 stars, 2 sun, 3 moon, 4 northern lights, 5 picture, 6 picture over everything.
            uniform float u_kind;
            uniform vec2 u_wave;
            uniform sampler2D u_picture;
            uniform float u_aspect;
            // The part of the picture that fits into the window.
            uniform vec2 u_fit;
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
            float cloud(vec2 p) {
                return noise(p) * 0.5 + noise(p * 2.1 + 7.0) * 0.3 + noise(p * 4.3 + 3.0) * 0.2;
            }
            float star(vec3 d, float fine, float rare) {
                vec2 cell = vec2(atan(d.x, -d.z) * fine, d.y * fine * 1.03);
                vec2 id = floor(cell);
                vec2 at = fract(cell) - 0.5;
                float h = hash(id);
                return step(rare, h) * step(max(abs(at.x), abs(at.y)), 0.05 + 0.10 * hash(id + 7.0)) * (0.6 + 0.4 * sin(u_time * 1.7 + h * 900.0));
            }
            void main() {
                vec3 d = normalize(v_ray);
                vec3 side = normalize(cross(u_hole, vec3(0.0, 1.0, 0.0)));
                vec3 top = cross(side, u_hole);
                float ahead = dot(d, u_hole);
                vec2 q = vec2(dot(d, side), dot(d, top)) / max(ahead, 0.02);
                float r = length(q);
                // The same wave the hole has: it runs outwards and shakes everything it meets.
                float ring = r / 0.088 - u_wave.x;
                float shake = u_wave.y * exp(-ring * ring * 0.9) * sin(ring * 4.5);
                d = normalize(d + (side * q.x + top * q.y) / max(r, 0.05) * shake * 0.05);
                q *= 1.0 + shake * 0.10;

                float up = clamp(abs(d.y), 0.0, 1.0);
                vec3 c = mix(u_horizon, u_zenith, pow(up, 0.55));
                float sky = smoothstep(0.02, 0.30, d.y);
                if (u_kind > 5.5) {
                    // Fills the picture, however its sides are.
                    vec2 uv = (v_screen - 0.5) * u_fit + 0.5;
                    uv.y = 1.0 - uv.y;
                    vec4 t = texture2D(u_picture, uv);
                    gl_FragColor = vec4(mix(c, t.rgb, t.a), 1.0);
                    return;
                }
                bool night = u_kind < 1.5 || u_kind > 2.5;
                float veil = noise(vec2(d.x * 5.0 + u_time * 0.004, d.y * 26.0)) * noise(vec2(d.x * 13.0 - u_time * 0.006, d.y * 60.0 + 9.0));
                c += (u_horizon * 0.55 + 0.05) * veil * smoothstep(0.03, 0.22, d.y) * smoothstep(0.75, 0.25, d.y) * (night ? 0.45 : 0.9);
                float shown = min(u_stars, 1.0) * sky;
                c += shown * star(d, 60.0, 0.955) * vec3(0.95, 0.95, 1.0);
                if (u_kind < 1.5) {
                    // The band of the galaxy, across the sky, with its dark lanes.
                    vec3 axis = normalize(vec3(0.62, 0.62, 0.48));
                    float off = dot(d, axis);
                    float along = atan(dot(d, normalize(cross(axis, vec3(0.0, 1.0, 0.0)))), -d.z);
                    float body = exp(-off * off * 26.0);
                    float lanes = smoothstep(0.35, 0.70, cloud(vec2(along * 3.2, off * 9.0)));
                    float core = exp(-dot(q, q) * 7.0);
                    vec3 tint = mix(vec3(0.20, 0.24, 0.55), vec3(0.62, 0.30, 0.55), cloud(vec2(along * 1.7 + 4.0, off * 4.0)));
                    c += shown * body * (0.25 + 0.75 * lanes) * (tint * 0.50 + vec3(0.80, 0.62, 0.46) * core * 0.34);
                    c += shown * star(d, 130.0, 0.93 - body * 0.06) * 0.75 + shown * star(d.zyx, 28.0, 0.975) * vec3(1.0, 0.92, 0.80);
                    // Once in a while one falls.
                    float turn = floor(u_time / 5.0);
                    float t = fract(u_time / 5.0) * 5.0;
                    vec2 from = vec2(hash(vec2(turn, 1.0)) * 1.4 - 0.9, 0.10 + hash(vec2(turn, 2.0)) * 0.28);
                    vec2 way = normalize(vec2(-1.0, -0.42));
                    vec2 p = q - from - way * t * 0.9;
                    float line = dot(p, -way);
                    float beside = abs(dot(p, vec2(-way.y, way.x)));
                    c += shown * step(t, 0.9) * smoothstep(0.24, 0.0, line) * step(0.0, line) * smoothstep(0.0035, 0.0, beside) * vec3(1.0, 0.95, 0.85);
                } else if (u_kind < 2.5) {
                    // A square sun, as it should be in a world of blocks.
                    vec2 turned = vec2(q.x * 0.966 + q.y * 0.259, q.y * 0.966 - q.x * 0.259);
                    float square = max(abs(turned.x), abs(turned.y));
                    float pixel = floor(square / 0.0125) * 0.0125;
                    float rays = 0.5 + 0.5 * sin(atan(q.y, q.x) * 10.0 + u_time * 0.12);
                    float glow = exp(-r * 3.4) * 0.55 + exp(-r * 9.0) * 0.5 + rays * exp(-r * 4.6) * 0.20;
                    c += vec3(1.0, 0.72, 0.38) * glow;
                    c = mix(c, mix(vec3(1.0, 0.99, 0.90), vec3(1.0, 0.83, 0.42), smoothstep(0.05, 0.10, pixel)), step(square, 0.10));
                } else if (u_kind < 3.5) {
                    float size = 0.150;
                    float k = r / size;
                    c += vec3(0.60, 0.68, 0.85) * exp(-max(k - 1.0, 0.0) * 2.2) * 0.34;
                    if (k < 1.0) {
                        vec2 at = floor(q / size * 26.0 + 0.5) / 26.0;
                        float round_ = sqrt(max(0.0, 1.0 - dot(at, at)));
                        float light = 0.35 + 0.65 * clamp(dot(vec3(at, round_), normalize(vec3(-0.45, 0.42, 0.75))), 0.0, 1.0);
                        float sea = smoothstep(0.42, 0.62, cloud(at * 1.7 + 3.0));
                        float spots = smoothstep(0.70, 0.86, noise(at * 5.5 + 11.0));
                        c = mix(vec3(0.93, 0.93, 0.90), vec3(0.62, 0.64, 0.68), sea * 0.8 + spots * 0.4) * light;
                    }
                } else if (u_kind < 4.5) {
                    float turn = atan(d.x, -d.z);
                    vec3 glow = vec3(0.0);
                    for (int i = 0; i < 4; i++) {
                        float n = float(i);
                        float foot = 0.13 + n * 0.085 + 0.075 * (noise(vec2(turn * 2.2 + n * 5.0 + u_time * 0.05, n)) - 0.5) + 0.03 * sin(turn * 6.0 + u_time * 0.21 + n);
                        float high = d.y - foot;
                        float folds = 0.45 + 0.55 * noise(vec2(turn * 26.0 + sin(d.y * 7.0) * 1.2 + u_time * (0.25 + n * 0.07), n * 3.0));
                        float curtain = smoothstep(0.0, 0.018, high) * exp(-high * (5.5 + n)) * folds * smoothstep(0.25, 0.65, noise(vec2(turn * 1.9 - u_time * 0.03, n * 9.0)));
                        glow += mix(vec3(0.16, 0.95, 0.52), vec3(0.50, 0.25, 0.95), smoothstep(0.03, 0.32, high)) * curtain;
                    }
                    c += glow * 0.85;
                } else if (ahead > 0.0) {
                    float half_ = 0.32;
                    vec2 uv = vec2(q.x / (half_ * u_aspect), q.y / half_) * 0.5 + 0.5;
                    vec2 edge = smoothstep(vec2(0.0), vec2(0.06 / u_aspect, 0.06), uv) * smoothstep(vec2(0.0), vec2(0.06 / u_aspect, 0.06), 1.0 - uv);
                    vec4 t = texture2D(u_picture, vec2(uv.x, 1.0 - uv.y));
                    float a = t.a * edge.x * edge.y;
                    vec2 out_ = max(abs(vec2(q.x / u_aspect, q.y)) - half_, 0.0);
                    c += (u_horizon * 0.4 + 0.08) * exp(-length(out_) * 12.0) * (1.0 - a);
                    c = mix(c, t.rgb, a);
                }
                gl_FragColor = vec4(c, 1.0);
            }
            """;

    private ShaderProgram shader;
    private Mesh screen;
    private Texture picture;

    /** Takes the player's picture; false when it cannot be read. */
    boolean picture(FileHandle file) {
        if (picture != null) {
            picture.dispose();
            picture = null;
        }
        if (file == null || !file.exists()) {
            return false;
        }
        try {
            Pixmap p = new Pixmap(file);
            int large = Math.max(p.getWidth(), p.getHeight());
            if (large > LARGEST) {
                float k = LARGEST / (float) large;
                Pixmap small = new Pixmap(Math.max(1, Math.round(p.getWidth() * k)), Math.max(1, Math.round(p.getHeight() * k)), Pixmap.Format.RGBA8888);
                small.setBlending(Pixmap.Blending.None);
                small.setFilter(Pixmap.Filter.BiLinear);
                small.drawPixmap(p, 0, 0, p.getWidth(), p.getHeight(), 0, 0, small.getWidth(), small.getHeight());
                p.dispose();
                p = small;
            }
            picture = new Texture(p);
            picture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            p.dispose();
            return true;
        } catch (RuntimeException e) {
            Gdx.app.error("visudo", "picture", e);
            return false;
        }
    }

    void draw(Look.Sky kind, boolean wide, Matrix4 back, float[] now, float time, float waveAt, float wave, Vector3 place, float screenAspect) {
        if (shader == null) {
            shader = Scene.compile(Sky.VERTEX, FRAGMENT);
            screen = new Mesh(true, 4, 0, VertexAttribute.Position());
            screen.setVertices(new float[] {-1, -1, 0, 1, -1, 0, 1, 1, 0, -1, 1, 0});
        }
        boolean own = kind == Look.Sky.PICTURE && picture != null;
        shader.bind();
        shader.setUniformMatrix("u_back", back);
        shader.setUniformf("u_zenith", now[0], now[1], now[2]);
        shader.setUniformf("u_horizon", now[3], now[4], now[5]);
        shader.setUniformf("u_stars", now[9]);
        shader.setUniformf("u_time", time % 40000);
        shader.setUniformf("u_hole", place);
        shader.setUniformf("u_wave", waveAt, wave);
        // Without a picture there are at least stars.
        shader.setUniformf("u_kind", own ? wide ? 6 : 5 : kind == Look.Sky.PICTURE ? 1 : kind.ordinal());
        if (own) {
            picture.bind(0);
            float aspect = (float) picture.getWidth() / picture.getHeight();
            shader.setUniformf("u_aspect", aspect);
            // Cut to the shape of the window, never pulled out of shape.
            shader.setUniformf("u_fit", Math.min(1, screenAspect / aspect), Math.min(1, aspect / screenAspect));
        }
        shader.setUniformi("u_picture", 0);
        screen.render(shader, GL20.GL_TRIANGLE_FAN);
    }

    @Override
    public void dispose() {
        if (shader != null) {
            shader.dispose();
            screen.dispose();
        }
        if (picture != null) {
            picture.dispose();
        }
    }
}
