package dev.visudo.launcher.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import com.badlogic.gdx.utils.Disposable;

/**
 * The frosted glass every panel is made of. Each frame the scene is drawn into a picture, a small blurred copy of it
 * is made, and a pane shows the part of that copy that lies behind it, tinted, with a lit edge.
 */
final class Glass implements Disposable {
    /** The blurred copy is this much smaller; the blur hides the difference and costs almost nothing. */
    private static final int SHRINK = 8;
    private static final int ROUNDS = 2;

    private static final String FULL_VERTEX = """
            attribute vec4 a_position;
            varying vec2 v_uv;
            void main() {
                v_uv = a_position.xy * 0.5 + 0.5;
                gl_Position = vec4(a_position.xy, 0.0, 1.0);
            }
            """;
    private static final String COPY_FRAGMENT = """
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying vec2 v_uv;
            uniform sampler2D u_texture;
            void main() {
                gl_FragColor = vec4(texture2D(u_texture, v_uv).rgb, 1.0);
            }
            """;
    private static final String BLUR_FRAGMENT = """
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying vec2 v_uv;
            uniform sampler2D u_texture;
            uniform vec2 u_step;
            void main() {
                vec3 c = texture2D(u_texture, v_uv).rgb * 0.227;
                c += (texture2D(u_texture, v_uv + u_step * 1.385).rgb + texture2D(u_texture, v_uv - u_step * 1.385).rgb) * 0.316;
                c += (texture2D(u_texture, v_uv + u_step * 3.231).rgb + texture2D(u_texture, v_uv - u_step * 3.231).rgb) * 0.0705;
                gl_FragColor = vec4(c, 1.0);
            }
            """;
    private static final String PANE_VERTEX = """
            attribute vec4 a_position;
            attribute vec4 a_color;
            attribute vec2 a_texCoord0;
            uniform mat4 u_projTrans;
            varying vec2 v_at;
            varying float v_alpha;
            void main() {
                v_at = a_position.xy;
                v_alpha = a_color.a * (255.0 / 254.0);
                gl_Position = u_projTrans * a_position;
            }
            """;
    private static final String PANE_FRAGMENT = """
            #ifdef GL_ES
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            #endif
            varying vec2 v_at;
            varying float v_alpha;
            uniform sampler2D u_texture;
            uniform vec2 u_screen;
            uniform vec4 u_box;
            uniform float u_radius;
            uniform float u_pixel;
            uniform vec4 u_top;
            uniform vec4 u_bottom;
            uniform vec4 u_edge;
            uniform vec4 u_glow;
            uniform float u_spread;
            void main() {
                vec2 p = v_at - u_box.xy;
                vec2 q = abs(p) - u_box.zw + u_radius;
                float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - u_radius;
                float inside = clamp(0.5 - d / u_pixel, 0.0, 1.0);
                float high = clamp(p.y / u_box.w * 0.5 + 0.5, 0.0, 1.0);

                vec3 c = texture2D(u_texture, v_at / u_screen).rgb;
                float grey = dot(c, vec3(0.299, 0.587, 0.114));
                // Black glass: what shines through loses most of its color.
                c = mix(vec3(grey), c, 0.55);
                vec4 tint = mix(u_bottom, u_top, high);
                c = mix(c, tint.rgb, tint.a);
                // Light falls from the upper left: the edge is bright there and fades towards the lower right.
                float line = clamp(1.0 - abs(d + u_pixel) / (u_pixel * 1.1), 0.0, 1.0);
                float lit = clamp(0.62 + 0.38 * (p.y / u_box.w - p.x / u_box.z) * 0.75, 0.22, 1.0);
                c = mix(c, u_edge.rgb, u_edge.a * line * lit);

                float around = u_spread > 0.0 ? exp(-max(d, 0.0) * 3.2 / u_spread) * u_glow.a : 0.0;
                around *= clamp(1.0 - d / u_spread, 0.0, 1.0);
                float a = inside + (1.0 - inside) * around;
                gl_FragColor = vec4(mix(u_glow.rgb, c, a > 0.0 ? inside / a : 0.0), a * v_alpha);
            }
            """;

    private final ShaderProgram copy = compile(FULL_VERTEX, COPY_FRAGMENT);
    private final ShaderProgram blur = compile(FULL_VERTEX, BLUR_FRAGMENT);
    private final ShaderProgram pane = compile(PANE_VERTEX, PANE_FRAGMENT);
    private final Mesh screen = new Mesh(true, 4, 0, VertexAttribute.Position());
    private FrameBuffer sharp;
    private FrameBuffer[] soft;
    private float width = 1;
    private float height = 1;
    private float pixel = 1;
    /** Size of the scene's picture compared to the screen. */
    private float detail = 1;

    Glass() {
        screen.setVertices(new float[] {-1, -1, 0, 1, -1, 0, 1, 1, 0, -1, 1, 0});
    }

    /** Size of the stage in its own units, and how many of them one pixel of the screen takes. */
    void measure(float stageWidth, float stageHeight, float unitsPerPixel) {
        width = stageWidth;
        height = stageHeight;
        pixel = unitsPerPixel;
    }

    /** Draws the scene in fewer pixels from now on, for slow phones. */
    void coarse() {
        detail = Math.max(0.55f, detail - 0.2f);
    }

    /** Whatever lies behind the glass. */
    interface Backdrop {
        void render(int width, int height);
    }

    /** Draws the scene to the screen and keeps its blurred copy for the panes. */
    void behind(Backdrop scene, int screenWidth, int screenHeight) {
        int w = Math.round(screenWidth * detail);
        int h = Math.round(screenHeight * detail);
        if (sharp == null || sharp.getWidth() != w || sharp.getHeight() != h) {
            free();
            sharp = new FrameBuffer(Pixmap.Format.RGB888, w, h, true);
            int sw = Math.max(16, w / SHRINK);
            int sh = Math.max(16, h / SHRINK);
            soft = new FrameBuffer[] {new FrameBuffer(Pixmap.Format.RGB888, sw, sh, false), new FrameBuffer(Pixmap.Format.RGB888, sw, sh, false)};
            for (FrameBuffer f : new FrameBuffer[] {sharp, soft[0], soft[1]}) {
                f.getColorBufferTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
                f.getColorBufferTexture().setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge);
            }
        }
        sharp.begin();
        scene.render(w, h);
        sharp.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDisable(GL20.GL_CULL_FACE);

        float sw = soft[0].getWidth();
        float sh = soft[0].getHeight();
        // The first pass also shrinks: its wide steps reach every part of the big picture.
        pass(sharp.getColorBufferTexture(), soft[0], 0.6f / sw, 0.6f / sh);
        for (int i = 0; i < ROUNDS; i++) {
            pass(soft[0].getColorBufferTexture(), soft[1], (1 + i) / sw, 0);
            pass(soft[1].getColorBufferTexture(), soft[0], 0, (1 + i) / sh);
        }

        Gdx.gl.glViewport(0, 0, screenWidth, screenHeight);
        sharp.getColorBufferTexture().bind(0);
        copy.bind();
        copy.setUniformi("u_texture", 0);
        screen.render(copy, GL20.GL_TRIANGLE_FAN);
    }

    private void pass(Texture from, FrameBuffer to, float dx, float dy) {
        to.begin();
        from.bind(0);
        blur.bind();
        blur.setUniformi("u_texture", 0);
        blur.setUniformf("u_step", dx, dy);
        screen.render(blur, GL20.GL_TRIANGLE_FAN);
        to.end();
    }

    /**
     * One kind of glass. The tint runs from the top color to the bottom one; its alpha says how much of the blurred
     * scene it hides.
     */
    final class Pane extends BaseDrawable {
        private final Color top;
        private final Color bottom;
        private final Color edge;
        private Color glow = new Color(0, 0, 0, 0);
        private float spread;
        private final float radius;

        Pane(int top, int bottom, int edge, float radius, float padX, float padY) {
            this.top = new Color(top);
            this.bottom = new Color(bottom);
            this.edge = new Color(edge);
            this.radius = radius;
            setPadding(padY, padX, padY, padX);
        }

        /** Light or shadow around the pane; it takes no part in the layout. */
        Pane glow(int color, float reach) {
            glow = new Color(color);
            spread = reach;
            return this;
        }

        Pane size(float minWidth, float minHeight) {
            setMinWidth(minWidth);
            setMinHeight(minHeight);
            return this;
        }

        @Override
        public void draw(Batch batch, float x, float y, float w, float h) {
            if (soft == null || w <= 0 || h <= 0) {
                return;
            }
            ShaderProgram before = batch.getShader();
            // Changing the shader draws what is waiting, so the numbers below belong to this pane alone.
            batch.setShader(pane);
            pane.setUniformf("u_screen", width, height);
            pane.setUniformf("u_box", x + w / 2, y + h / 2, w / 2, h / 2);
            pane.setUniformf("u_radius", Math.min(radius, Math.min(w, h) / 2));
            pane.setUniformf("u_pixel", pixel);
            pane.setUniformf("u_top", top);
            pane.setUniformf("u_bottom", bottom);
            pane.setUniformf("u_edge", edge);
            pane.setUniformf("u_glow", glow);
            pane.setUniformf("u_spread", spread);
            float m = spread + pixel;
            batch.draw(soft[0].getColorBufferTexture(), x - m, y - m, w + 2 * m, h + 2 * m);
            batch.setShader(before);
        }
    }

    private static ShaderProgram compile(String vertex, String fragment) {
        ShaderProgram s = new ShaderProgram(vertex, fragment);
        if (!s.isCompiled()) {
            throw new IllegalStateException("shader: " + s.getLog());
        }
        return s;
    }

    private void free() {
        if (sharp != null) {
            sharp.dispose();
            soft[0].dispose();
            soft[1].dispose();
            sharp = null;
            soft = null;
        }
    }

    @Override
    public void dispose() {
        free();
        copy.dispose();
        blur.dispose();
        pane.dispose();
        screen.dispose();
    }
}
