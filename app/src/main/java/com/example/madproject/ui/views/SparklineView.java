package com.example.madproject.ui.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

/**
 * Smooth lavender sparkline curve with subtle gradient area fill.
 */
public class SparklineView extends View {

    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path linePath = new Path();
    private final Path fillPath = new Path();

    private float[] points = new float[]{0.45f, 0.62f, 0.38f, 0.78f, 0.52f, 0.66f, 0.72f};

    public SparklineView(Context context) {
        super(context);
        init();
    }

    public SparklineView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public SparklineView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float density = getResources().getDisplayMetrics().density;
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(2.5f * density);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setColor(Color.parseColor("#8679F5"));

        dotPaint.setStyle(Paint.Style.FILL);
        dotPaint.setColor(Color.parseColor("#6C5CE7"));
    }

    public void setPoints(float[] values) {
        if (values != null && values.length >= 2) {
            this.points = values;
            invalidate();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (h > 0) {
            fillPaint.setShader(new LinearGradient(
                    0f, 0f, 0f, h,
                    Color.argb(64, 134, 121, 245),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
            ));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0 || points.length < 2) return;

        float density = getResources().getDisplayMetrics().density;
        float pad = 6f * density;
        float usableW = w - pad * 2f;
        float usableH = h - pad * 2f;

        linePath.reset();
        fillPath.reset();

        float prevX = pad;
        float prevY = pad + (1f - points[0]) * usableH;
        linePath.moveTo(prevX, prevY);
        fillPath.moveTo(prevX, h);
        fillPath.lineTo(prevX, prevY);

        for (int i = 1; i < points.length; i++) {
            float x = pad + (usableW * i) / (points.length - 1);
            float y = pad + (1f - Math.max(0.05f, Math.min(0.95f, points[i]))) * usableH;
            float midX = (prevX + x) / 2f;
            linePath.cubicTo(midX, prevY, midX, y, x, y);
            fillPath.cubicTo(midX, prevY, midX, y, x, y);
            prevX = x;
            prevY = y;
        }

        fillPath.lineTo(prevX, h);
        fillPath.close();

        canvas.drawPath(fillPath, fillPaint);
        canvas.drawPath(linePath, linePaint);
        canvas.drawCircle(prevX, prevY, 4f * density, dotPaint);
    }
}
