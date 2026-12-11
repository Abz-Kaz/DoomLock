package com.example.madproject.ui.views;

import android.animation.ArgbEvaluator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

/**
 * Playful geometric mood character that morphs between cyan triangle (tired),
 * lavender hexagon (okay), and pink heptagon with glasses (happy).
 */
public class MoodShapeView extends View {

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outerOutlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint facePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glassesPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shapePath = new Path();
    private final Path outerPath = new Path();
    private final Path mouthPath = new Path();
    private final RectF ovalRect = new RectF();
    private final ArgbEvaluator argbEvaluator = new ArgbEvaluator();

    private float mood = 0.85f; // 0f = tired/upset, 0.5f = neutral, 1f = happy

    public MoodShapeView(Context context) {
        super(context);
        init();
    }

    public MoodShapeView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public MoodShapeView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float d = getResources().getDisplayMetrics().density;

        fillPaint.setStyle(Paint.Style.FILL);

        outerOutlinePaint.setStyle(Paint.Style.STROKE);
        outerOutlinePaint.setStrokeWidth(2f * d);
        outerOutlinePaint.setColor(Color.argb(215, 255, 255, 255));

        facePaint.setColor(Color.parseColor("#181920"));
        facePaint.setStrokeCap(Paint.Cap.ROUND);
        facePaint.setStrokeWidth(2.6f * d);

        glassesPaint.setStyle(Paint.Style.STROKE);
        glassesPaint.setColor(Color.WHITE);
        glassesPaint.setStrokeWidth(2f * d);
    }

    public void setMood(float value) {
        this.mood = Math.max(0f, Math.min(1f, value));
        invalidate();
    }

    public float getMood() {
        return mood;
    }

    public String getMoodLabel() {
        if (mood < 0.34f) return "Feel tired and upset";
        if (mood < 0.67f) return "Feeling okay";
        return "Happy!";
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;

        float d = getResources().getDisplayMetrics().density;
        float cx = w / 2f;
        float cy = h / 2f;
        float radius = Math.min(w, h) * 0.38f;

        int cyan = Color.parseColor("#8ADCEB");
        int lavender = Color.parseColor("#9A8FFF");
        int pink = Color.parseColor("#F27CA7");

        int color;
        int sides;
        if (mood < 0.5f) {
            color = (int) argbEvaluator.evaluate(mood / 0.5f, cyan, lavender);
        } else {
            color = (int) argbEvaluator.evaluate((mood - 0.5f) / 0.5f, lavender, pink);
        }
        if (mood < 0.34f) {
            sides = 3; // Triangle
        } else if (mood < 0.67f) {
            sides = 6; // Hexagon
        } else {
            sides = 7; // Heptagon
        }
        fillPaint.setColor(color);

        buildPolygon(shapePath, cx, cy, radius, sides);
        buildPolygon(outerPath, cx, cy, radius + 9f * d, sides);

        canvas.drawPath(outerPath, outerOutlinePaint);
        canvas.drawPath(shapePath, fillPaint);

        // Facial expression
        float eyeY = sides == 3 ? cy + 8f * d : cy - 4f * d;
        float eyeOffsetX = sides == 3 ? 13f * d : 16f * d;

        facePaint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(cx - eyeOffsetX, eyeY, 3.2f * d, facePaint);
        canvas.drawCircle(cx + eyeOffsetX, eyeY, 3.2f * d, facePaint);

        if (sides == 7) {
            // Cute glasses on happy heptagon
            float lensR = 12.5f * d;
            canvas.drawCircle(cx - eyeOffsetX, eyeY + 1f * d, lensR, glassesPaint);
            canvas.drawCircle(cx + eyeOffsetX, eyeY + 1f * d, lensR, glassesPaint);
            canvas.drawLine(cx - eyeOffsetX + lensR, eyeY + 1f * d,
                    cx + eyeOffsetX - lensR, eyeY + 1f * d, glassesPaint);
        } else if (sides == 3) {
            // Worried eyebrows on triangle
            facePaint.setStyle(Paint.Style.STROKE);
            canvas.drawLine(cx - eyeOffsetX - 6f * d, eyeY - 9f * d,
                    cx - eyeOffsetX + 4f * d, eyeY - 12f * d, facePaint);
            canvas.drawLine(cx + eyeOffsetX - 4f * d, eyeY - 12f * d,
                    cx + eyeOffsetX + 6f * d, eyeY - 9f * d, facePaint);
        }

        // Mouth
        facePaint.setStyle(Paint.Style.STROKE);
        mouthPath.reset();
        float mouthY = eyeY + 13f * d;
        if (mood < 0.34f) {
            ovalRect.set(cx - 8f * d, mouthY, cx + 8f * d, mouthY + 10f * d);
            canvas.drawArc(ovalRect, 195f, 150f, false, facePaint);
        } else if (mood < 0.67f) {
            canvas.drawLine(cx - 8f * d, mouthY + 2f * d, cx + 8f * d, mouthY + 2f * d, facePaint);
        } else {
            ovalRect.set(cx - 9f * d, mouthY - 5f * d, cx + 9f * d, mouthY + 7f * d);
            canvas.drawArc(ovalRect, 15f, 150f, false, facePaint);
        }
    }

    private void buildPolygon(Path path, float cx, float cy, float radius, int sides) {
        path.reset();
        double startAngle = -Math.PI / 2.0;
        for (int i = 0; i < sides; i++) {
            double angle = startAngle + (2.0 * Math.PI * i) / sides;
            float x = cx + (float) (radius * Math.cos(angle));
            float y = cy + (float) (radius * Math.sin(angle));
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.close();
    }
}
