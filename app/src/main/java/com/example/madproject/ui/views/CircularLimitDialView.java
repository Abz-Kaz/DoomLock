package com.example.madproject.ui.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.Locale;

/**
 * Interactive circular screen-time limit dial inspired by the clean lavender ring control.
 */
public class CircularLimitDialView extends View {

    public interface OnLimitChangedListener {
        void onLimitChanged(int totalMinutes, boolean fromUser);
    }

    private static final int MAX_MINUTES = 480; // 8 hours full circle
    private static final int MIN_MINUTES = 15;

    private int currentMinutes = 180; // 03:00 default
    private OnLimitChangedListener listener;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobHaloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint allowLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint timeValuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint unitLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcRect = new RectF();

    public CircularLimitDialView(Context context) {
        super(context);
        init();
    }

    public CircularLimitDialView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public CircularLimitDialView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float d = getResources().getDisplayMetrics().density;

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(4.5f * d);
        trackPaint.setColor(Color.parseColor("#E7E4FC"));

        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeWidth(5.5f * d);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setColor(Color.parseColor("#8D80F6"));

        tickPaint.setStyle(Paint.Style.STROKE);
        tickPaint.setStrokeWidth(3f * d);
        tickPaint.setStrokeCap(Paint.Cap.ROUND);
        tickPaint.setColor(Color.parseColor("#8D80F6"));

        knobHaloPaint.setStyle(Paint.Style.FILL);
        knobHaloPaint.setColor(Color.argb(46, 134, 121, 245));

        knobPaint.setStyle(Paint.Style.FILL);
        knobPaint.setColor(Color.parseColor("#8679F5"));

        allowLabelPaint.setColor(Color.parseColor("#7D818E"));
        allowLabelPaint.setTextSize(14f * d);
        allowLabelPaint.setTextAlign(Paint.Align.CENTER);

        timeValuePaint.setColor(Color.parseColor("#181920"));
        timeValuePaint.setTextSize(42f * d);
        timeValuePaint.setFakeBoldText(true);
        timeValuePaint.setTextAlign(Paint.Align.CENTER);

        unitLabelPaint.setColor(Color.parseColor("#7D818E"));
        unitLabelPaint.setTextSize(12f * d);
        unitLabelPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setMinutes(int minutes) {
        this.currentMinutes = Math.max(MIN_MINUTES, Math.min(MAX_MINUTES, minutes));
        invalidate();
    }

    public int getMinutes() {
        return currentMinutes;
    }

    public void setOnLimitChangedListener(OnLimitChangedListener listener) {
        this.listener = listener;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            if (getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            updateFromTouch(event.getX(), event.getY());
            return true;
        } else if (action == MotionEvent.ACTION_UP) {
            performClick();
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void updateFromTouch(float x, float y) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        double angle = Math.toDegrees(Math.atan2(y - cy, x - cx)) + 90.0;
        if (angle < 0) angle += 360.0;

        int rawMinutes = (int) Math.round((angle / 360.0) * MAX_MINUTES);
        int snapped = ((rawMinutes + 2) / 5) * 5;
        int clamped = Math.max(MIN_MINUTES, Math.min(MAX_MINUTES, snapped));
        if (clamped != currentMinutes) {
            currentMinutes = clamped;
            invalidate();
            if (listener != null) {
                listener.onLimitChanged(currentMinutes, true);
            }
        }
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
        float radius = Math.min(w, h) / 2f - 22f * d;

        arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius);

        // Background track
        canvas.drawOval(arcRect, trackPaint);

        // Top 12 o'clock tick
        canvas.drawLine(cx, cy - radius - 5f * d, cx, cy - radius + 5f * d, tickPaint);

        // Progress arc
        float sweep = (currentMinutes / (float) MAX_MINUTES) * 360f;
        canvas.drawArc(arcRect, -90f, sweep, false, progressPaint);

        // Draggable knob
        double rad = Math.toRadians(-90f + sweep);
        float kx = cx + (float) (radius * Math.cos(rad));
        float ky = cy + (float) (radius * Math.sin(rad));
        canvas.drawCircle(kx, ky, 15f * d, knobHaloPaint);
        canvas.drawCircle(kx, ky, 8.5f * d, knobPaint);

        // Center text readout
        int hrs = currentMinutes / 60;
        int mins = currentMinutes % 60;
        String formatted = String.format(Locale.getDefault(), "%02d:%02d", hrs, mins);

        canvas.drawText("Allow", cx, cy - 30f * d, allowLabelPaint);
        canvas.drawText(formatted, cx, cy + 15f * d, timeValuePaint);
        canvas.drawText("hours", cx - 28f * d, cy + 36f * d, unitLabelPaint);
        canvas.drawText("min", cx + 30f * d, cy + 36f * d, unitLabelPaint);
    }
}
