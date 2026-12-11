package com.example.madproject.ui;

import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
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
import androidx.recyclerview.widget.RecyclerView;

import com.example.madproject.R;
import com.example.madproject.data.DoomLockStore;
import com.example.madproject.model.AppLimitItem;
import com.example.madproject.util.UsageHelper;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * DoomLock Home Dashboard: charcoal header with interactive weekly calendar timeline,
 * bento usage metrics, mindful check-in launch card, and top distracting apps.
 */
public class DashboardFragment extends Fragment {

    private DoomLockStore store;

    private TextView tvAvatarInitial, tvGreeting, tvUserName, tvDataSource;
    private View dotDataSource, cardPermissionBanner;
    private LinearLayout weekStripContainer;
    private TextView tvWeekLabel, btnPrevWeek, btnNextWeek;
    private TextView tvUsageLabel, tvFocusLabel, tvTopAppsLabel;
    private TextView tvShieldState;
    private CircularProgressIndicator progressUsage;
    private TextView tvUsedTime, tvLimitTime, tvUsageDelta;
    private TextView tvFocusToday, tvStreakDays, tvQuickFocusDuration, tvMoodSummary;
    private TopAppAdapter topAppAdapter;
    private List<AppLimitItem> currentApps = new ArrayList<>();

    private int weekOffset = 0;
    private Calendar selectedDate = Calendar.getInstance();

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_dashboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        store = new DoomLockStore(requireContext());
        bindViews(view);
        setupListeners(view);
        buildWeekStrip();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshDashboard();
    }

    private void bindViews(View v) {
        tvAvatarInitial = v.findViewById(R.id.tvAvatarInitial);
        tvGreeting = v.findViewById(R.id.tvGreeting);
        tvUserName = v.findViewById(R.id.tvUserName);
        tvDataSource = v.findViewById(R.id.tvDataSource);
        dotDataSource = v.findViewById(R.id.dotDataSource);
        cardPermissionBanner = v.findViewById(R.id.cardPermissionBanner);

        weekStripContainer = v.findViewById(R.id.weekStripContainer);
        tvWeekLabel = v.findViewById(R.id.tvWeekLabel);
        btnPrevWeek = v.findViewById(R.id.btnPrevWeek);
        btnNextWeek = v.findViewById(R.id.btnNextWeek);
        tvUsageLabel = v.findViewById(R.id.tvUsageLabel);
        tvFocusLabel = v.findViewById(R.id.tvFocusLabel);
        tvTopAppsLabel = v.findViewById(R.id.tvTopAppsLabel);
        tvShieldState = v.findViewById(R.id.tvShieldState);
        progressUsage = v.findViewById(R.id.progressUsage);
        tvUsedTime = v.findViewById(R.id.tvUsedTime);
        tvLimitTime = v.findViewById(R.id.tvLimitTime);
        tvUsageDelta = v.findViewById(R.id.tvUsageDelta);
        tvFocusToday = v.findViewById(R.id.tvFocusToday);
        tvStreakDays = v.findViewById(R.id.tvStreakDays);
        tvQuickFocusDuration = v.findViewById(R.id.tvQuickFocusDuration);
        tvMoodSummary = v.findViewById(R.id.tvMoodSummary);

        RecyclerView rvTopApps = v.findViewById(R.id.rvTopApps);
        topAppAdapter = new TopAppAdapter(item ->
                DoomLockSheets.showAppLimitSheet(requireContext(), item, () -> {
                    store.saveAppLimits(currentApps);
                    refreshDashboard();
                }));
        rvTopApps.setAdapter(topAppAdapter);
    }

    private void setupListeners(View v) {
        View.OnClickListener openProfile = click -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openProfileAndSettingsMenu();
            }
        };
        v.findViewById(R.id.btnAvatar).setOnClickListener(openProfile);
        v.findViewById(R.id.btnSettings).setOnClickListener(openProfile);

        v.findViewById(R.id.btnBell).setOnClickListener(click ->
                DoomLockSheets.showRemindersSheet(requireContext(), currentApps));

        btnPrevWeek.setOnClickListener(click -> {
            weekOffset--;
            selectedDate.add(Calendar.DAY_OF_MONTH, -7);
            buildWeekStrip();
            refreshDashboard();
        });

        btnNextWeek.setOnClickListener(click -> {
            if (weekOffset >= 0) return;
            weekOffset++;
            selectedDate.add(Calendar.DAY_OF_MONTH, 7);
            Calendar today = Calendar.getInstance();
            if (isAfterDay(selectedDate, today)) {
                selectedDate = today;
            }
            buildWeekStrip();
            refreshDashboard();
        });

        v.findViewById(R.id.btnGrantPermission).setOnClickListener(click ->
                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));

        v.findViewById(R.id.tileShield).setOnClickListener(click -> {
            boolean next = !store.isMonitoringEnabled();
            store.setMonitoringEnabled(next);
            updateShieldLabel(next);
            Toast.makeText(requireContext(),
                    next ? R.string.dash_monitoring_on : R.string.dash_monitoring_off,
                    Toast.LENGTH_SHORT).show();
        });

        v.findViewById(R.id.cardFocusToday).setOnClickListener(click -> switchTab(MainActivity.TAB_FOCUS));
        v.findViewById(R.id.btnSeeAllApps).setOnClickListener(click -> switchTab(MainActivity.TAB_LIMITS));
        v.findViewById(R.id.btnStartFocusSession).setOnClickListener(click -> switchTab(MainActivity.TAB_FOCUS));

        v.findViewById(R.id.cardMoodCheckIn).setOnClickListener(click -> {
            Intent intent = new Intent(requireContext(), MoodCheckInActivity.class);
            if (!currentApps.isEmpty()) {
                intent.putExtra(MoodCheckInActivity.EXTRA_APP_NAME, currentApps.get(0).getAppName());
            }
            startActivity(intent);
        });
    }

    private void switchTab(int tabIndex) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).switchToTab(tabIndex);
        }
    }

    private void buildWeekStrip() {
        weekStripContainer.removeAllViews();
        String[] letters = {"S", "M", "T", "W", "T", "F", "S"};
        Calendar today = Calendar.getInstance();
        String todayKey = DoomLockStore.formatDateKey(today);
        String selectedKey = DoomLockStore.formatDateKey(selectedDate);

        Calendar weekStart = Calendar.getInstance();
        int todayIdx = weekStart.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;
        weekStart.add(Calendar.DAY_OF_MONTH, -todayIdx + (weekOffset * 7));

        btnNextWeek.setEnabled(weekOffset < 0);
        btnNextWeek.setTextColor(ContextCompat.getColor(requireContext(),
                weekOffset < 0 ? R.color.dl_text_on_dark : R.color.dl_text_on_dark_muted));

        Calendar cal = (Calendar) weekStart.clone();
        for (int i = 0; i < 7; i++) {
            final Calendar dayCal = (Calendar) cal.clone();
            String dayKey = DoomLockStore.formatDateKey(dayCal);
            boolean isSelected = dayKey.equals(selectedKey);
            boolean isFuture = isAfterDay(dayCal, today);
            boolean isToday = dayKey.equals(todayKey);

            LinearLayout dayCol = new LinearLayout(requireContext());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            dayCol.setLayoutParams(params);
            dayCol.setOrientation(LinearLayout.VERTICAL);
            dayCol.setGravity(Gravity.CENTER);
            dayCol.setPadding(0, 8, 0, 8);
            dayCol.setAlpha(isFuture ? 0.35f : 1f);
            if (isSelected) {
                dayCol.setBackgroundResource(R.drawable.bg_glass_card);
            }

            TextView tvDay = new TextView(requireContext());
            tvDay.setText(letters[i]);
            tvDay.setTextSize(11f);
            tvDay.setTextColor(ContextCompat.getColor(requireContext(),
                    isSelected ? R.color.dl_text_secondary : R.color.dl_text_on_dark_muted));
            tvDay.setGravity(Gravity.CENTER);

            TextView tvNum = new TextView(requireContext());
            tvNum.setText(String.valueOf(dayCal.get(Calendar.DAY_OF_MONTH)));
            tvNum.setTextSize(13f);
            tvNum.setTypeface(null, android.graphics.Typeface.BOLD);
            tvNum.setTextColor(ContextCompat.getColor(requireContext(),
                    isSelected ? R.color.dl_text_primary
                            : (isToday ? R.color.dl_mint_ok : R.color.dl_text_on_dark)));
            tvNum.setGravity(Gravity.CENTER);

            dayCol.addView(tvDay);
            dayCol.addView(tvNum);

            if (!isFuture) {
                dayCol.setClickable(true);
                dayCol.setFocusable(true);
                dayCol.setOnClickListener(v -> {
                    selectedDate = (Calendar) dayCal.clone();
                    buildWeekStrip();
                    refreshDashboard();
                });
            }

            weekStripContainer.addView(dayCol);
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
    }

    private void refreshDashboard() {
        tvAvatarInitial.setText(store.getUserInitial());
        tvUserName.setText(store.getUserName());
        tvGreeting.setText(resolveGreeting());

        String todayKey = DoomLockStore.formatDateKey(Calendar.getInstance());
        String selectedKey = DoomLockStore.formatDateKey(selectedDate);
        boolean viewingToday = todayKey.equals(selectedKey);

        updateSelectedDayHeaders(viewingToday);

        boolean hasAccess = UsageHelper.hasUsageAccess(requireContext());
        cardPermissionBanner.setVisibility(hasAccess ? View.GONE : View.VISIBLE);
        tvDataSource.setText(hasAccess ? R.string.dash_live_badge : R.string.dash_demo_badge);
        dotDataSource.setBackgroundColor(ContextCompat.getColor(requireContext(),
                hasAccess ? R.color.dl_mint_ok : R.color.dl_amber));

        updateShieldLabel(store.isMonitoringEnabled());

        currentApps = store.getAppLimits();
        List<AppLimitItem> displayApps = new ArrayList<>(currentApps.size());
        for (AppLimitItem item : currentApps) {
            displayApps.add(new AppLimitItem(
                    item.getPackageName(),
                    item.getAppName(),
                    item.getCategory(),
                    item.getShortCode(),
                    item.getBadgeColor(),
                    item.getUsedMinutesToday(),
                    item.getDailyLimitMinutes(),
                    item.isLimitEnabled(),
                    item.isBlockedInFocus()));
        }

        if (hasAccess) {
            List<String> pkgs = new ArrayList<>(displayApps.size());
            for (AppLimitItem item : displayApps) pkgs.add(item.getPackageName());
            Map<String, Integer> liveMap = viewingToday
                    ? UsageHelper.getTrackedMinutesToday(requireContext(), pkgs)
                    : UsageHelper.getTrackedMinutesForDay(requireContext(), pkgs, selectedDate);

            int liveSum = 0;
            for (Integer v : liveMap.values()) {
                if (v != null) liveSum += v;
            }

            if (liveSum > 0 || viewingToday) {
                store.saveDailyUsageSnapshot(selectedKey, liveMap);
                for (AppLimitItem item : displayApps) {
                    Integer mins = liveMap.get(item.getPackageName());
                    item.setUsedMinutesToday(mins == null ? 0 : mins);
                }
            } else {
                Map<String, Integer> cachedMap = store.getDailyUsageSnapshot(selectedKey);
                for (AppLimitItem item : displayApps) {
                    Integer mins = cachedMap.get(item.getPackageName());
                    item.setUsedMinutesToday(mins == null ? 0 : mins);
                }
            }
        } else if (!viewingToday) {
            Map<String, Integer> cachedMap = store.getDailyUsageSnapshot(selectedKey);
            if (!cachedMap.isEmpty()) {
                for (AppLimitItem item : displayApps) {
                    Integer mins = cachedMap.get(item.getPackageName());
                    item.setUsedMinutesToday(mins == null ? 0 : mins);
                }
            } else {
                applyDemoDayVariation(displayApps, selectedDate);
            }
        } else {
            Map<String, Integer> todaySnap = new HashMap<>();
            for (AppLimitItem item : displayApps) {
                todaySnap.put(item.getPackageName(), item.getUsedMinutesToday());
            }
            store.saveDailyUsageSnapshot(todayKey, todaySnap);
        }

        int totalUsedMin = 0;
        for (AppLimitItem item : displayApps) {
            totalUsedMin += item.getUsedMinutesToday();
        }

        int goalMin = store.getDailyGoalMinutes();
        int percent = goalMin <= 0 ? 0 : Math.min(100, (totalUsedMin * 100) / goalMin);

        progressUsage.setProgressCompat(percent, true);
        int ringColor = percent >= 100 ? R.color.dl_coral
                : (percent >= 80 ? R.color.dl_mood_pink : R.color.dl_lavender);
        progressUsage.setIndicatorColor(ContextCompat.getColor(requireContext(), ringColor));

        tvUsedTime.setText(UsageHelper.formatMinutes(totalUsedMin));
        tvLimitTime.setText(getString(R.string.dash_goal_format, UsageHelper.formatMinutes(goalMin)));
        tvUsageDelta.setText(percent + "%");
        tvUsageDelta.setTextColor(ContextCompat.getColor(requireContext(), ringColor));

        tvFocusToday.setText(UsageHelper.formatMinutes(store.getFocusMinutesForDate(selectedKey)));
        tvStreakDays.setText(getString(R.string.dash_streak_days_format, store.getStreakDays()));
        tvQuickFocusDuration.setText(store.getSelectedFocusMinutes() + " min");

        String moodNote = store.getMoodSummaryForDate(selectedKey);
        if (moodNote.isEmpty()) {
            tvMoodSummary.setText(viewingToday
                    ? getString(R.string.dash_checkin_subtitle)
                    : "No mood check-in logged on this day");
        } else {
            tvMoodSummary.setText(moodNote);
        }

        List<AppLimitItem> sorted = new ArrayList<>(displayApps);
        Collections.sort(sorted, (a, b) -> Integer.compare(b.getUsedMinutesToday(), a.getUsedMinutesToday()));
        topAppAdapter.submitList(sorted.subList(0, Math.min(3, sorted.size())));
    }

    private void updateSelectedDayHeaders(boolean viewingToday) {
        if (viewingToday) {
            tvWeekLabel.setText(weekOffset == 0 ? getString(R.string.dash_this_week) : "Today");
            tvUsageLabel.setText(R.string.dash_usage_label);
            tvFocusLabel.setText(R.string.dash_focus_today_label);
            tvTopAppsLabel.setText(R.string.dash_top_apps);
            return;
        }
        String dayName = new SimpleDateFormat("EEE, MMM d", Locale.getDefault())
                .format(selectedDate.getTime());
        String shortDay = new SimpleDateFormat("EEE", Locale.getDefault())
                .format(selectedDate.getTime());
        tvWeekLabel.setText("Logs · " + dayName);
        tvUsageLabel.setText("Screen time · " + shortDay);
        tvFocusLabel.setText("Focus · " + shortDay);
        tvTopAppsLabel.setText("Top apps · " + shortDay);
    }

    private void applyDemoDayVariation(List<AppLimitItem> apps, Calendar date) {
        int daySeed = date.get(Calendar.DAY_OF_YEAR);
        double factor = 0.65 + ((daySeed % 5) * 0.12);
        for (int i = 0; i < apps.size(); i++) {
            AppLimitItem item = apps.get(i);
            int varied = Math.max(0, (int) Math.round(item.getUsedMinutesToday() * factor) - (i * 2));
            item.setUsedMinutesToday(varied);
        }
    }

    private boolean isAfterDay(Calendar a, Calendar b) {
        int ay = a.get(Calendar.YEAR), ad = a.get(Calendar.DAY_OF_YEAR);
        int by = b.get(Calendar.YEAR), bd = b.get(Calendar.DAY_OF_YEAR);
        return ay > by || (ay == by && ad > bd);
    }

    private void updateShieldLabel(boolean active) {
        tvShieldState.setText(active ? "Streak · Shield ON" : "Streak · Shield OFF");
    }

    private String resolveGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour < 12) return "Good morning";
        if (hour < 17) return "Good afternoon";
        return "Good evening";
    }
}
