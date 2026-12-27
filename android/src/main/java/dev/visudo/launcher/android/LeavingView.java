package dev.visudo.launcher.android;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import java.util.Random;

/** The way back: the sky of the menu lies over the game from the moment the player leaves until the world is saved. */
@SuppressLint("ViewConstructor")
final class LeavingView extends View {
    private static final int STARS = 90;
    private static final int FRAME_MS = 33;
    /** Only long savings are worth a word. */
    private static final int WORD_MS = 900;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp = getResources().getDisplayMetrics().density;
    private final float[] stars = new float[STARS * 3];
    private final long start = SystemClock.uptimeMillis();

    LeavingView(Context context) {
        super(context);
        Random r = new Random(2);
        for (int i = 0; i < stars.length; i++) {
            stars[i] = r.nextFloat();
        }
        paint.setTextSize(15 * dp);
        paint.setTextAlign(Paint.Align.CENTER);
    }

    void show() {
        ((Activity) getContext()).addContentView(this, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setElevation(200 * dp);
        bringToFront();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float time = (SystemClock.uptimeMillis() - start) / 1000f;
        canvas.drawColor(0xFF07060D);
        for (int i = 0; i < stars.length; i += 3) {
            float near = 0.3f + stars[i + 2];
            // The stars run towards us: we are on the way back.
            float k = (stars[i + 1] + time * 0.35f * near) % 1;
            double turn = stars[i] * Math.PI * 2;
            float far = k * k * getWidth() * 0.75f;
            paint.setColor((int) (220 * Math.min(1, k * 3)) << 24 | 0xF4F1E8);
            float size = dp * (0.5f + 1.6f * k * near);
            float x = getWidth() / 2f + (float) Math.cos(turn) * far;
            float y = getHeight() / 2f + (float) Math.sin(turn) * far;
            canvas.drawRect(x - size, y - size, x + size, y + size, paint);
        }
        if (time * 1000 > WORD_MS) {
            paint.setColor((int) (200 * Math.min(1, time - WORD_MS / 1000f)) << 24 | 0xFFD08A);
            canvas.drawText("Olam saqlanmoqda", getWidth() / 2f, getHeight() - 40 * dp, paint);
        }
        postInvalidateDelayed(FRAME_MS);
    }

    /** Nothing below may be pressed by accident. */
    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        return true;
    }
}
