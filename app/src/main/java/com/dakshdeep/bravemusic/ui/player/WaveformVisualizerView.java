package com.dakshdeep.bravemusic.ui.player;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class WaveformVisualizerView extends View {

    private static final int BAR_COUNT = 44;
    private static final float[] BASE_WEIGHTS = {
            0.22f, 0.38f, 0.28f, 0.62f, 0.45f, 0.85f, 0.52f, 0.34f, 0.72f, 0.94f,
            0.48f, 0.66f, 0.30f, 0.88f, 0.56f, 0.40f, 0.78f, 0.96f, 0.64f, 0.35f,
            0.74f, 0.50f, 0.86f, 0.42f, 0.68f, 0.92f, 0.44f, 0.58f, 0.76f, 0.36f,
            0.84f, 0.54f, 0.62f, 0.32f, 0.79f, 0.46f, 0.64f, 0.38f, 0.52f, 0.28f,
            0.45f, 0.30f, 0.22f, 0.18f
    };

    private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inactivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler animHandler = new Handler(Looper.getMainLooper());

    private float progressFraction = 0.42f;
    private boolean isPlaying = false;
    private float phase = 0f;

    private final Runnable animRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isPlaying) return;
            phase += 0.26f;
            invalidate();
            animHandler.postDelayed(this, 60L);
        }
    };

    public WaveformVisualizerView(@NonNull Context context) {
        super(context);
        init();
    }

    public WaveformVisualizerView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public WaveformVisualizerView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        activePaint.setColor(Color.WHITE);
        activePaint.setStyle(Paint.Style.FILL);
        inactivePaint.setColor(0x5594A3B8);
        inactivePaint.setStyle(Paint.Style.FILL);
    }

    public void setAccentColor(@ColorInt int color) {
        activePaint.setColor(color);
        invalidate();
    }

    public void setProgressFraction(float fraction) {
        this.progressFraction = Math.max(0f, Math.min(1f, fraction));
        invalidate();
    }

    public void setPlaying(boolean playing) {
        if (this.isPlaying == playing) return;
        this.isPlaying = playing;
        animHandler.removeCallbacks(animRunnable);
        if (playing) {
            animHandler.post(animRunnable);
        } else {
            invalidate();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        animHandler.removeCallbacks(animRunnable);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth() - getPaddingLeft() - getPaddingRight();
        int height = getHeight() - getPaddingTop() - getPaddingBottom();
        if (width <= 0 || height <= 0) return;

        float step = (float) width / BAR_COUNT;
        float barWidth = Math.max(2f, step * 0.48f);
        float radius = barWidth / 2f;
        float centerY = getPaddingTop() + height / 2f;
        int activeCutoff = Math.round(BAR_COUNT * progressFraction);

        for (int i = 0; i < BAR_COUNT; i++) {
            float w = BASE_WEIGHTS[i % BASE_WEIGHTS.length];
            if (isPlaying) {
                float wave = (float) (0.78 + 0.28 * Math.sin(phase + i * 0.55f));
                w = Math.max(0.15f, Math.min(1.0f, w * wave));
            }
            float halfH = Math.max(barWidth, (height * 0.48f) * w);
            float left = getPaddingLeft() + i * step + (step - barWidth) / 2f;
            Paint p = i <= activeCutoff ? activePaint : inactivePaint;
            canvas.drawRoundRect(left, centerY - halfH, left + barWidth, centerY + halfH, radius, radius, p);
        }
    }
}
