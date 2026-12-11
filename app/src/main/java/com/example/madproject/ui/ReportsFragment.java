package com.example.madproject.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;

import com.example.madproject.R;
import com.example.madproject.data.DoomLockStore;
import com.example.madproject.model.AppLimitItem;
import com.example.madproject.ui.views.SparklineView;
import com.example.madproject.ui.views.WeeklyBarChartView;
import com.example.madproject.util.UsageHelper;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * DoomLock Weekly Report: interactive 7-day usage bar chart, daily average sparkline, goal progress, and badges.
 */
public class ReportsFragment extends Fragment {

    private static final String[] DAY_NAMES = {
            "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"
    };

    private DoomLockStore store;
    private WeeklyBarChartView weeklyBarChart;
    private SparklineView sparklineAvg;
    private CircularProgressIndicator progressGoalReport;
    private TextView tvTotalWeek, tvAvgPerDay, tvGoalPercent, tvSelectedDayHint;
    private TextView tvBadgeStreak, tvBadgeSessions;
    private TopAppAdapter breakdownAdapter;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_reports, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        store = new DoomLockStore(requireContext());

        tvTotalWeek = view.findViewById(R.id.tvTotalWeek);
        tvAvgPerDay = view.findViewById(R.id.tvAvgPerDay);
        tvGoalPercent = view.findViewById(R.id.tvGoalPercent);
        tvSelectedDayHint = view.findViewById(R.id.tvSelectedDayHint);
        tvBadgeStreak = view.findViewById(R.id.tvBadgeStreak);
        tvBadgeSessions = view.findViewById(R.id.tvBadgeSessions);
        weeklyBarChart = view.findViewById(R.id.weeklyBarChart);
        sparklineAvg = view.findViewById(R.id.sparklineAvg);
        progressGoalReport = view.findViewById(R.id.progressGoalReport);

        RecyclerView rvReportApps = view.findViewById(R.id.rvReportApps);
        breakdownAdapter = new TopAppAdapter(null);
        rvReportApps.setAdapter(breakdownAdapter);

        view.findViewById(R.id.tvViewAllBadges).setOnClickListener(v ->
                Toast.makeText(requireContext(),
                        "Complete focus sessions and stay under daily limits to unlock badges!",
                        Toast.LENGTH_SHORT).show());

        weeklyBarChart.setOnDaySelectedListener((index, minutes) ->
                tvSelectedDayHint.setText(DAY_NAMES[index] + ": " + UsageHelper.formatMinutes(minutes)));
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshReport();
    }

    private void refreshReport() {
        List<AppLimitItem> apps = store.getAppLimits();
        if (UsageHelper.hasUsageAccess(requireContext())) {
            List<String> pkgs = new ArrayList<>(apps.size());
            for (AppLimitItem item : apps) pkgs.add(item.getPackageName());
            Map<String, Integer> liveMap = UsageHelper.getTrackedMinutesToday(requireContext(), pkgs);
            for (AppLimitItem item : apps) {
                Integer mins = liveMap.get(item.getPackageName());
                if (mins != null) item.setUsedMinutesToday(mins);
            }
        }

        int todayMinutes = 0;
        for (AppLimitItem item : apps) todayMinutes += item.getUsedMinutesToday();

        int[] week = store.getWeeklyMinutesSummary(todayMinutes);
        int todayIdx = Math.max(0, Math.min(6,
                Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY));
        weeklyBarChart.setWeeklyData(week, todayIdx);
        tvSelectedDayHint.setText(DAY_NAMES[todayIdx] + ": " + UsageHelper.formatMinutes(week[todayIdx]));

        int weekTotal = 0;
        float[] spark = new float[7];
        int maxDay = 1;
        for (int m : week) {
            weekTotal += m;
            if (m > maxDay) maxDay = m;
        }
        for (int i = 0; i < 7; i++) {
            spark[i] = (float) week[i] / (float) maxDay;
        }
        sparklineAvg.setPoints(spark);

        int avgDay = weekTotal / 7;
        tvTotalWeek.setText(UsageHelper.formatMinutes(weekTotal));
        tvAvgPerDay.setText(UsageHelper.formatMinutes(avgDay));

        int goalMin = Math.max(60, store.getDailyGoalMinutes());
        int goalPct = Math.min(100, Math.max(25, 100 - ((avgDay * 100) / (goalMin * 2)) + 30));
        progressGoalReport.setProgressCompat(goalPct, true);
        tvGoalPercent.setText(goalPct + "%");

        tvBadgeStreak.setText(store.getStreakDays() + "-day streak");
        tvBadgeSessions.setText(store.getCompletedSessions() + " sessions");

        List<AppLimitItem> sorted = new ArrayList<>(apps);
        Collections.sort(sorted, (a, b) -> Integer.compare(b.getUsedMinutesToday(), a.getUsedMinutesToday()));
        breakdownAdapter.submitList(sorted.subList(0, Math.min(4, sorted.size())));
    }
}
