package com.example.madproject.ui;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.madproject.R;
import com.example.madproject.data.DoomLockStore;
import com.example.madproject.ui.views.MoodShapeView;
import com.google.android.material.materialswitch.MaterialSwitch;

/**
 * Mindful screen-time check-in screen matching the geometric mood reflection design.
 */
public class MoodCheckInActivity extends AppCompatActivity {

    public static final String EXTRA_APP_NAME = "extra_app_name";

    private static final String[] REASONS = {
            "\uD83D\uDE34  Procrastinate",
            "\uD83E\uDD13  Learn new things",
            "\u270C\uFE0F  Entertainment",
            "\uD83D\uDCAC  Socializing"
    };

    private DoomLockStore store;
    private MoodShapeView moodShapeView;
    private TextView tvMoodLabel;
    private SeekBar seekMood;
    private LinearLayout reasonsContainer;
    private int selectedReasonIndex = 1;
    private String targetApp = "Instagram";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mood_checkin);

        store = new DoomLockStore(this);
        String extraApp = getIntent().getStringExtra(EXTRA_APP_NAME);
        if (extraApp != null && !extraApp.trim().isEmpty()) {
            targetApp = extraApp;
        }

        moodShapeView = findViewById(R.id.moodShapeView);
        tvMoodLabel = findViewById(R.id.tvMoodLabel);
        seekMood = findViewById(R.id.seekMood);
        reasonsContainer = findViewById(R.id.reasonsContainer);

        TextView tvPrompt = findViewById(R.id.tvMoodPrompt);
        TextView tvWhy = findViewById(R.id.tvMoodWhyTitle);
        TextView tvApply = findViewById(R.id.tvApplyApp);
        MaterialSwitch switchApply = findViewById(R.id.switchApplyApp);

        tvPrompt.setText(getString(R.string.mood_prompt_format, store.getUserName(), targetApp));
        tvWhy.setText(getString(R.string.mood_why_format, targetApp));
        tvApply.setText(getString(R.string.mood_apply_format, targetApp));

        switchApply.setOnCheckedChangeListener((btn, checked) ->
                switchApply.setTrackTintList(ColorStateList.valueOf(ContextCompat.getColor(this,
                        checked ? R.color.dl_bg_charcoal : R.color.dl_surface_subtle))));

        setupSlider();
        renderReasonChips();

        findViewById(R.id.btnMoodSkip).setOnClickListener(v -> finish());
        findViewById(R.id.btnMoodOk).setOnClickListener(v -> {
            String moodLabel = moodShapeView.getMoodLabel();
            String reason = REASONS[selectedReasonIndex];
            store.saveMoodCheckIn(moodLabel, reason);
            com.example.madproject.data.DoomLockApiClient.logMoodCheckIn(
                    this, targetApp, moodLabel, reason);
            Toast.makeText(this, R.string.mood_saved_toast, Toast.LENGTH_SHORT).show();
            finish();
        });
    }

    private void setupSlider() {
        applyMoodProgress(seekMood.getProgress());
        seekMood.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                applyMoodProgress(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void applyMoodProgress(int progress) {
        float fraction = progress / 100f;
        moodShapeView.setMood(fraction);
        tvMoodLabel.setText(moodShapeView.getMoodLabel());

        int thumbColor;
        if (fraction < 0.34f) {
            thumbColor = Color.parseColor("#8ADCEB");
        } else if (fraction < 0.67f) {
            thumbColor = Color.parseColor("#9A8FFF");
        } else {
            thumbColor = Color.parseColor("#F27CA7");
        }
        seekMood.setThumbTintList(ColorStateList.valueOf(thumbColor));
    }

    private void renderReasonChips() {
        reasonsContainer.removeAllViews();
        float d = getResources().getDisplayMetrics().density;

        for (int i = 0; i < REASONS.length; i++) {
            final int idx = i;
            boolean selected = (i == selectedReasonIndex);
            TextView chip = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    (int) (42 * d));
            lp.setMarginEnd((int) (10 * d));
            chip.setLayoutParams(lp);
            chip.setGravity(android.view.Gravity.CENTER);
            chip.setPadding((int) (18 * d), 0, (int) (18 * d), 0);
            chip.setText(REASONS[i]);
            chip.setTextSize(13f);
            chip.setTypeface(null, android.graphics.Typeface.BOLD);
            chip.setBackgroundResource(selected ? R.drawable.bg_charcoal_pill : R.drawable.bg_glass_pill);
            chip.setTextColor(ContextCompat.getColor(this,
                    selected ? R.color.dl_text_on_dark : R.color.dl_text_primary));
            chip.setOnClickListener(v -> {
                selectedReasonIndex = idx;
                renderReasonChips();
            });
            reasonsContainer.addView(chip);
        }
    }
}
