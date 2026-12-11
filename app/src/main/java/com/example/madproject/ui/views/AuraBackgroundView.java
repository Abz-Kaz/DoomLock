package com.example.madproject.ui.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

/**
 * Clean light off-white canvas with soft lavender ambient glow.
 */
public class AuraBackgroundView extends View {

    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowTopPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowBottomPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public AuraBackgroundView(Context context) {
        super(context);
    }

    public AuraBackgroundView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public AuraBackgroundView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;

        basePaint.setShader(new LinearGradient(
                0f, 0f, 0f, h,
                new int[]{
                        Color.parseColor("#FFFFFF"),
                        Color.parseColor("#F6F6FB"),
                        Color.parseColor("#F1EFFB")
                },
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP
        ));

        glowTopPaint.setShader(new RadialGradient(
                w * 0.8f, h * 0.12f, Math.max(w, h) * 0.5f,
                new int[]{
                        Color.argb(46, 154, 143, 255),
                        Color.TRANSPARENT
                },
                new float[]{0f, 1f},
                Shader.TileMode.CLAMP
        ));

        glowBottomPaint.setShader(new RadialGradient(
                w * 0.2f, h * 0.88f, Math.max(w, h) * 0.5f,
                new int[]{
                        Color.argb(36, 242, 124, 167),
                        Color.TRANSPARENT
                },
                new float[]{0f, 1f},
                Shader.TileMode.CLAMP
        ));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;

        canvas.drawRect(0, 0, w, h, basePaint);
        canvas.drawRect(0, 0, w, h, glowTopPaint);
        canvas.drawRect(0, 0, w, h, glowBottomPaint);
    }
}
