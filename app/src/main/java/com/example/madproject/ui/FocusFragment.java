package com.example.madproject.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.madproject.R;
import com.example.madproject.data.DoomLockStore;
import com.example.madproject.model.AppLimitItem;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.util.List;
import java.util.Locale;

/**
 * DoomLock Focus Mode: interactive countdown timer, preset duration pills, and BottomSheet restricted-apps picker.
 */
public class FocusFragment extends Fragment {

    private static final int[] PRESET_MINUTES = {15, 25, 45, 60};

    private DoomLockStore store;
    private CircularProgressIndicator progressFocus;
    private TextView tvTimerCountdown, tvTimerSubtitle, tvPausedCount, tvSessionCountBadge;
    private TextView[] durationPills;
    private LinearLayout miniBadgesContainer;
    private MaterialButton btnStartPause;

    private CountDownTimer timer;
    private boolean isRunning = false;
    private boolean isPaused = false;
    private int selectedMinutes = 25;
    private long totalMillis = 25 * 60_000L;
    private long remainingMillis = 25 * 60_000L;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_focus, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        store = new DoomLockStore(requireContext());
        selectedMinutes = store.getSelectedFocusMinutes();
        totalMillis = selectedMinutes * 60_000L;
        remainingMillis = totalMillis;

        bindViews(view);
        setupListeners(view);
        updateDurationPills();
        updateTimerUi();
        refreshBlockedAppsCard();
        tvSessionCountBadge.setText(store.getCompletedSessions() + " sessions");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        cancelTimer();
    }

    private void bindViews(View v) {
        progressFocus = v.findViewById(R.id.progressFocus);
        tvTimerCountdown = v.findViewById(R.id.tvTimerCountdown);
        tvTimerSubtitle = v.findViewById(R.id.tvTimerSubtitle);
        tvPausedCount = v.findViewById(R.id.tvPausedCount);
        tvSessionCountBadge = v.findViewById(R.id.tvSessionCountBadge);
        miniBadgesContainer = v.findViewById(R.id.miniBadgesContainer);
        btnStartPause = v.findViewById(R.id.btnStartPause);

        durationPills = new TextView[]{
                v.findViewById(R.id.pill15),
                v.findViewById(R.id.pill25),
                v.findViewById(R.id.pill45),
                v.findViewById(R.id.pill60)
        };
    }

    private void setupListeners(View v) {
        for (int i = 0; i < durationPills.length; i++) {
            final int mins = PRESET_MINUTES[i];
            durationPills[i].setOnClickListener(click -> selectDuration(mins));
        }

        btnStartPause.setOnClickListener(click -> {
            if (isRunning) {
                pauseTimer();
            } else {
                startTimer();
            }
        });

        v.findViewById(R.id.btnEndSession).setOnClickListener(click -> endSession());
        v.findViewById(R.id.cardBlockedApps).setOnClickListener(click ->
                DoomLockSheets.showBlockedAppsSheet(
                        requireContext(),
                        store,
                        store.getAppLimits(),
                        this::refreshBlockedAppsCard));
        v.findViewById(R.id.btnPreviewBlocker).setOnClickListener(click ->
                startActivity(new Intent(requireContext(), BlockerActivity.class)));
    }

    private void selectDuration(int mins) {
        if (isRunning) {
            Toast.makeText(requireContext(), "End or pause the active session first", Toast.LENGTH_SHORT).show();
            return;
        }
        selectedMinutes = mins;
        store.setSelectedFocusMinutes(mins);
        totalMillis = mins * 60_000L;
        remainingMillis = totalMillis;
        isPaused = false;
        btnStartPause.setText(R.string.focus_start);
        btnStartPause.setIconResource(R.drawable.ic_play);
        updateDurationPills();
        updateTimerUi();
    }

    private void updateDurationPills() {
        int activeColor = ContextCompat.getColor(requireContext(), R.color.dl_text_on_dark);
        int secondary = ContextCompat.getColor(requireContext(), R.color.dl_text_secondary);

        for (int i = 0; i < durationPills.length; i++) {
            boolean active = PRESET_MINUTES[i] == selectedMinutes;
            durationPills[i].setBackgroundResource(
                    active ? R.drawable.bg_charcoal_pill : R.drawable.bg_glass_card);
            durationPills[i].setTextColor(active ? activeColor : secondary);
        }
    }

    private void startTimer() {
        cancelTimer();
        isRunning = true;
        isPaused = false;
        store.setFocusSessionActiveUntil(System.currentTimeMillis() + remainingMillis);
        btnStartPause.setText(R.string.focus_pause);
        btnStartPause.setIconResource(R.drawable.ic_pause);
        tvTimerSubtitle.setText("focus active · apps restricted");

        timer = new CountDownTimer(remainingMillis, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                remainingMillis = millisUntilFinished;
                if (isAdded()) updateTimerUi();
            }

            @Override
            public void onFinish() {
                isRunning = false;
                isPaused = false;
                remainingMillis = 0L;
                store.setFocusSessionActiveUntil(0L);
                if (!isAdded()) return;
                store.addFocusMinutes(selectedMinutes);
                store.incrementCompletedSessions();
                com.example.madproject.data.DoomLockApiClient.logFocusSession(
                        requireContext(), selectedMinutes, true);
                tvSessionCountBadge.setText(store.getCompletedSessions() + " sessions");
                btnStartPause.setText(R.string.focus_start);
                btnStartPause.setIconResource(R.drawable.ic_play);
                tvTimerSubtitle.setText("session complete");
                updateTimerUi();
                Toast.makeText(requireContext(), R.string.focus_completed_msg, Toast.LENGTH_LONG).show();
                remainingMillis = totalMillis;
            }
        }.start();
    }

    private void pauseTimer() {
        cancelTimer();
        isRunning = false;
        isPaused = true;
        store.setFocusSessionActiveUntil(0L);
        btnStartPause.setText(R.string.focus_resume);
        btnStartPause.setIconResource(R.drawable.ic_play);
        tvTimerSubtitle.setText("paused");
    }

    private void endSession() {
        cancelTimer();
        store.setFocusSessionActiveUntil(0L);
        if (isRunning || isPaused) {
            int elapsedMin = (int) ((totalMillis - remainingMillis) / 60_000L);
            if (elapsedMin >= 1) {
                store.addFocusMinutes(elapsedMin);
            }
        }
        isRunning = false;
        isPaused = false;
        remainingMillis = totalMillis;
        btnStartPause.setText(R.string.focus_start);
        btnStartPause.setIconResource(R.drawable.ic_play);
        tvTimerSubtitle.setText(R.string.focus_remaining);
        updateTimerUi();
    }

    private void cancelTimer() {
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
    }

    private void updateTimerUi() {
        long totalSec = (remainingMillis + 999L) / 1000L;
        long mins = totalSec / 60L;
        long secs = totalSec % 60L;
        tvTimerCountdown.setText(String.format(Locale.getDefault(), "%02d:%02d", mins, secs));

        int progress = totalMillis <= 0 ? 0 : (int) ((remainingMillis * 1000L) / totalMillis);
        progressFocus.setProgressCompat(progress, true);
    }

    private void refreshBlockedAppsCard() {
        List<AppLimitItem> apps = store.getAppLimits();
        miniBadgesContainer.removeAllViews();
        int count = 0;
        float density = getResources().getDisplayMetrics().density;
        int size = (int) (26 * density);

        for (AppLimitItem item : apps) {
            if (!item.isBlockedInFocus()) continue;
            count++;
            if (miniBadgesContainer.getChildCount() < 4) {
                TextView badge = new TextView(requireContext());
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
                lp.setMarginEnd((int) (4 * density));
                badge.setLayoutParams(lp);
                badge.setGravity(Gravity.CENTER);
                badge.setText(item.getShortCode());
                badge.setTextSize(11f);
                badge.setTypeface(null, android.graphics.Typeface.BOLD);
                badge.setTextColor(Color.WHITE);
                badge.setBackgroundResource(R.drawable.bg_glass_pill);
                badge.setBackgroundTintList(ColorStateList.valueOf(item.getBadgeColor()));
                miniBadgesContainer.addView(badge);
            }
        }
        tvPausedCount.setText(getString(R.string.focus_paused_count_format, count));
    }
}
