package com.example.madproject.ui.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

/**
 * Compact vertical spectrum bar visualizer used inside glass telemetry cards.
 */
public class SpectrumBarView extends View {

    private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float[] values = new float[]{
            0.22f, 0.35f, 0.28f, 0.45f, 0.62f, 0.50f, 0.78f, 0.90f,
            0.66f, 0.48f, 0.72f, 0.95f, 0.84f, 0.58f, 0.40f, 0.68f,
            0.88f, 0.74f, 0.52f, 0.34f, 0.46f, 0.64f, 0.79f, 0.42f,
            0.30f, 0.24f, 0.38f, 0.52f
    };
    private int activeCount = 19;

    public SpectrumBarView(Context context) {
        super(context);
        init();
    }

    public SpectrumBarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public SpectrumBarView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        dimPaint.setColor(Color.argb(65, 132, 169, 155));
    }

    public void setProgressFraction(float fraction) {
        float clamped = Math.max(0.1f, Math.min(1f, fraction));
        activeCount = Math.round(values.length * clamped);
        invalidate();
    }

    public void setValues(float[] newValues) {
        if (newValues != null && newValues.length > 0) {
            values = newValues;
            invalidate();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (h > 0) {
            activePaint.setShader(new LinearGradient(
                    0f, 0f, 0f, h,
                    Color.parseColor("#34F5A8"),
                    Color.parseColor("#0F7A56"),
                    Shader.TileMode.CLAMP
            ));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0 || values.length == 0) return;

        float slot = (float) w / values.length;
        float barW = Math.max(4f, slot * 0.42f);
        float radius = barW / 2f;

        for (int i = 0; i < values.length; i++) {
            float normalized = Math.max(0.14f, Math.min(1f, values[i]));
            float barH = h * normalized;
            float left = i * slot + (slot - barW) / 2f;
            float top = h - barH;
            Paint p = i < activeCount ? activePaint : dimPaint;
            canvas.drawRoundRect(left, top, left + barW, h, radius, radius, p);
        }
    }
}
