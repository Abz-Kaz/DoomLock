package com.example.madproject.ui.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import com.example.madproject.util.UsageHelper;

/**
 * Interactive 7-day capsule bar chart styled for DoomLock's charcoal report card with lavender highlight.
 */
public class WeeklyBarChartView extends View {

    public interface OnDaySelectedListener {
        void onDaySelected(int index, int minutes);
    }

    private static final String[] DAYS = {"S", "M", "T", "W", "T", "F", "S"};

    private int[] minutesPerDay = new int[]{165, 198, 174, 210, 152, 182, 189};
    private int selectedIndex = 5;
    private OnDaySelectedListener listener;

    private final Paint inactiveBarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint activeBarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowBarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selectedLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tooltipBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tooltipTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public WeeklyBarChartView(Context context) {
        super(context);
        init();
    }

    public WeeklyBarChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public WeeklyBarChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float density = getResources().getDisplayMetrics().density;

        inactiveBarPaint.setColor(Color.parseColor("#2E313E"));
        glowBarPaint.setColor(Color.argb(56, 154, 143, 255));

        labelPaint.setColor(Color.parseColor("#8C90A0"));
        labelPaint.setTextSize(12f * density);
        labelPaint.setTextAlign(Paint.Align.CENTER);

        selectedLabelPaint.setColor(Color.parseColor("#FFFFFF"));
        selectedLabelPaint.setTextSize(12f * density);
        selectedLabelPaint.setFakeBoldText(true);
        selectedLabelPaint.setTextAlign(Paint.Align.CENTER);

        tooltipBgPaint.setColor(Color.WHITE);

        tooltipTextPaint.setColor(Color.parseColor("#181920"));
        tooltipTextPaint.setTextSize(11.5f * density);
        tooltipTextPaint.setFakeBoldText(true);
        tooltipTextPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setWeeklyData(int[] data, int defaultSelected) {
        if (data != null && data.length == 7) {
            this.minutesPerDay = data;
            this.selectedIndex = Math.max(0, Math.min(6, defaultSelected));
            invalidate();
        }
    }

    public void setOnDaySelectedListener(OnDaySelectedListener listener) {
        this.listener = listener;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP && getWidth() > 0) {
            float slot = (float) getWidth() / 7f;
            int idx = Math.max(0, Math.min(6, (int) (event.getX() / slot)));
            selectedIndex = idx;
            invalidate();
            if (listener != null) {
                listener.onDaySelected(idx, minutesPerDay[idx]);
            }
            performClick();
            return true;
        }
        return event.getAction() == MotionEvent.ACTION_DOWN || super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;

        float density = getResources().getDisplayMetrics().density;
        float topPadding = 34f * density;
        float bottomPadding = 26f * density;
        float chartBottom = h - bottomPadding;
        float maxBarHeight = Math.max(24f * density, chartBottom - topPadding);

        int maxVal = 60;
        for (int val : minutesPerDay) {
            if (val > maxVal) maxVal = val;
        }

        float slot = (float) w / 7f;
        float barWidth = Math.min(20f * density, slot * 0.42f);
        float radius = barWidth / 2f;

        for (int i = 0; i < 7; i++) {
            float cx = slot * i + slot / 2f;
            float frac = Math.max(0.18f, (float) minutesPerDay[i] / (float) maxVal);
            float barH = maxBarHeight * frac;
            float top = chartBottom - barH;
            float left = cx - barWidth / 2f;
            float right = cx + barWidth / 2f;

            if (i == selectedIndex) {
                rect.set(left - 3f * density, top - 3f * density,
                        right + 3f * density, chartBottom + 2f * density);
                canvas.drawRoundRect(rect, radius + 3f * density, radius + 3f * density, glowBarPaint);

                activeBarPaint.setShader(new LinearGradient(
                        0f, top, 0f, chartBottom,
                        Color.parseColor("#A59BFF"),
                        Color.parseColor("#6C5CE7"),
                        Shader.TileMode.CLAMP
                ));
                rect.set(left, top, right, chartBottom);
                canvas.drawRoundRect(rect, radius, radius, activeBarPaint);

                String label = UsageHelper.formatMinutes(minutesPerDay[i]);
                float textW = tooltipTextPaint.measureText(label);
                float pillW = textW + 18f * density;
                float pillH = 22f * density;
                float pillCx = Math.max(pillW / 2f + 4f * density,
                        Math.min(w - pillW / 2f - 4f * density, cx));
                float pillBottom = Math.max(pillH + 2f * density, top - 8f * density);
                float pillTop = pillBottom - pillH;
                rect.set(pillCx - pillW / 2f, pillTop, pillCx + pillW / 2f, pillBottom);
                canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, tooltipBgPaint);

                Paint.FontMetrics fm = tooltipTextPaint.getFontMetrics();
                float textY = rect.centerY() - (fm.ascent + fm.descent) / 2f;
                canvas.drawText(label, pillCx, textY, tooltipTextPaint);

                canvas.drawText(DAYS[i], cx, h - 6f * density, selectedLabelPaint);
            } else {
                rect.set(left, top, right, chartBottom);
                canvas.drawRoundRect(rect, radius, radius, inactiveBarPaint);
                canvas.drawText(DAYS[i], cx, h - 6f * density, labelPaint);
            }
        }
    }
}
