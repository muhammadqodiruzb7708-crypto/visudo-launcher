package dev.visudo.launcher.android;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import dev.visudo.launcher.core.Arrival;
import dev.visudo.launcher.core.BuildInfo;
import java.util.Random;

/** The fall through the clouds that goes on after the menu's planet, over the game until the world can be seen. */
@SuppressLint("ViewConstructor")
final class CloudsView extends View {
    /** Drawn seldom: the phone has the game to load. */
    private static final int FRAME_MS = 33;
    private static final int CLOUDS = 22;
    private static final int FADE_MS = 900;
    /** After the player has joined, the first picture usually needs about this long; the demo greets with a window of its own. */
    private static final int JOINED_MS = BuildInfo.DEMO ? 2500 : 12_000;
    /** After so long the player may look behind the clouds, whatever goes on there. */
    private static final int PATIENCE_MS = 40_000;

    private final String title;
    private final String version;
    private final Arrival arrival;
    private final Paint paint = new Paint();
    private final TextPaint big = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint small = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final float dp = getResources().getDisplayMetrics().density;
    /** Per cloud: place across, start, depth (0 far .. 1 near), and the blocks it is made of. */
    private final float[][] clouds = new float[CLOUDS][];
    private final boolean[][] blocks = new boolean[CLOUDS][];
    private final long start = SystemClock.uptimeMillis();
    private long joined;
    private long leaving;
    private float shown = 0.4f;

    CloudsView(Context context, String title, String version, Arrival arrival) {
        super(context);
        this.title = title;
        this.version = version;
        this.arrival = arrival;
        Random r = new Random(5);
        for (int i = 0; i < CLOUDS; i++) {
            float near = i / (float) CLOUDS;
            clouds[i] = new float[] {r.nextFloat() * 1.3f - 0.15f, r.nextFloat(), near * near};
            blocks[i] = new boolean[7 * 3];
            for (int k = 0; k < blocks[i].length; k++) {
                int x = k % 7;
                boolean middle = k / 7 == 1;
                blocks[i][k] = middle ? x > 0 && x < 6 || r.nextBoolean() : x > 0 && x < 6 && r.nextInt(5) > 1;
            }
        }
        big.setColor(0xFF10131A);
        big.setTextSize(24 * dp);
        big.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        small.setColor(0xCC10131A);
        small.setTextSize(13 * dp);
    }

    void show() {
        ((Activity) getContext()).addContentView(this, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setElevation(100 * dp);
        bringToFront();
    }

    private void leave() {
        if (leaving == 0) {
            leaving = SystemClock.uptimeMillis();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        if (joined == 0 && arrival.joined()) {
            joined = now;
        }
        if (arrival.seen() || arrival.failed() || joined > 0 && now - joined > JOINED_MS) {
            leave();
        }
        float gone = leaving == 0 ? 0 : (now - leaving) / (float) FADE_MS;
        if (gone >= 1) {
            ((ViewGroup) getParent()).post(() -> {
                if (getParent() != null) {
                    ((ViewGroup) getParent()).removeView(this);
                }
            });
            return;
        }
        setAlpha(1 - gone);
        float w = getWidth();
        float h = getHeight();
        paint.setShader(new LinearGradient(0, 0, 0, h, 0xFF5C93C9, 0xFFDCE9F4, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        float time = (now - start) / 1000f;
        for (int i = 0; i < CLOUDS; i++) {
            float near = clouds[i][2];
            float block = h * (0.035f + 0.15f * near);
            float tall = block * 1.4f;
            float way = h + tall * 4;
            // We fall, so the clouds rise; faster while the world opens up.
            float y = h + tall - (clouds[i][1] * way + time * h * (0.10f + 0.75f * near)) % way;
            float x = clouds[i][0] * w - block * 3.5f + (float) Math.sin(time * 0.2f + i) * 6 * dp;
            int alpha = (int) (255 * (0.55f + 0.35f * near));
            for (int k = 0; k < blocks[i].length; k++) {
                if (!blocks[i][k]) {
                    continue;
                }
                // Whole pixels, so that neither gaps nor seams show between the blocks.
                int left = Math.round(x + k % 7 * block);
                int right = Math.round(x + (k % 7 + 1) * block);
                // One flat layer of blocks seen from above and a little from the side.
                int top = Math.round(y + k / 7 * tall * 0.5f);
                int bottom = Math.round(y + (k / 7 + 1) * tall * 0.5f);
                paint.setColor(alpha << 24 | 0xFFFFFF);
                canvas.drawRect(left, top, right, bottom, paint);
                if (k + 7 >= blocks[i].length || !blocks[i][k + 7]) {
                    paint.setColor(alpha << 24 | 0xC9D6E4);
                    canvas.drawRect(left, bottom, right, bottom + Math.round(tall * 0.22f), paint);
                }
            }
        }
        // White at first: the menu's picture ended in white.
        float white = Math.max(0, 1 - time / 0.9f);
        if (white > 0) {
            paint.setColor((int) (255 * white) << 24 | 0xEDF2FA);
            canvas.drawRect(0, 0, w, h, paint);
        }
        words(canvas, w, h, now);
        postInvalidateDelayed(leaving > 0 ? 16 : FRAME_MS);
    }

    private void words(Canvas canvas, float w, float h, long now) {
        float wide = Math.min(w - 60 * dp, 460 * dp);
        float x = (w - wide) / 2;
        float y = h - 52 * dp;
        float tag = small.measureText(version);
        canvas.drawText(TextUtils.ellipsize(title, big, wide - tag - 16 * dp, TextUtils.TruncateAt.END).toString(), x, y, big);
        canvas.drawText(version, x + wide - tag, y, small);
        float wanted = 0.4f + 0.6f * arrival.progress();
        shown += (Math.max(shown, wanted) - shown) * 0.08f;
        paint.setColor(0x33101318);
        canvas.drawRoundRect(x, y + 10 * dp, x + wide, y + 15 * dp, 3 * dp, 3 * dp, paint);
        paint.setColor(0xFF10131A);
        canvas.drawRoundRect(x, y + 10 * dp, x + wide * shown, y + 15 * dp, 3 * dp, 3 * dp, paint);
        String below = now - start > PATIENCE_MS ? arrival.stage() + "  ·  O'yinni ko'rish uchun ekranni bosing" : arrival.stage();
        canvas.drawText(below, x, y + 34 * dp, small);
    }

    /** Nothing below may be pressed by accident. */
    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN && SystemClock.uptimeMillis() - start > PATIENCE_MS) {
            leave();
        }
        return leaving == 0;
    }
}
