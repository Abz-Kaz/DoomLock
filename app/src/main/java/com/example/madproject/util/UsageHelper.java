package com.example.madproject.util;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.os.Process;

import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Helper utilities for checking Usage Access permission and reading daily app usage statistics.
 */
public final class UsageHelper {

    private static final String INSTAGRAM_PKG = "com.instagram.android";

    private UsageHelper() {}

    public static boolean hasUsageAccess(Context context) {
        AppOpsManager appOps = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
        if (appOps == null) return false;
        @SuppressWarnings("deprecation")
        int mode = appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    public static long getInstagramMillisToday(Context context) {
        Map<String, Long> map = queryTodayForegroundMillis(context);
        Long ms = map.get(INSTAGRAM_PKG);
        return ms == null ? 0L : ms;
    }

    /**
     * Returns today's foreground minutes for each requested package name.
     */
    public static Map<String, Integer> getTrackedMinutesToday(Context context, List<String> packages) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return getTrackedMinutesForRange(context, packages, cal.getTimeInMillis(), System.currentTimeMillis());
    }

    /**
     * Returns foreground minutes for each requested package name on a specific calendar day.
     */
    public static Map<String, Integer> getTrackedMinutesForDay(
            Context context, List<String> packages, Calendar day) {
        Calendar start = (Calendar) day.clone();
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);

        Calendar end = (Calendar) start.clone();
        end.add(Calendar.DAY_OF_MONTH, 1);

        long now = System.currentTimeMillis();
        long startMs = start.getTimeInMillis();
        long endMs = Math.min(now, end.getTimeInMillis());
        if (endMs <= startMs) {
            return new HashMap<>();
        }
        return getTrackedMinutesForRange(context, packages, startMs, endMs);
    }

    public static Map<String, Integer> getTrackedMinutesForRange(
            Context context, List<String> packages, long startMs, long endMs) {
        Map<String, Long> millisMap = queryForegroundMillisRange(context, startMs, endMs);
        Map<String, Integer> result = new HashMap<>();
        for (String pkg : packages) {
            Long ms = millisMap.get(pkg);
            int mins = ms == null ? 0 : (int) TimeUnit.MILLISECONDS.toMinutes(ms);
            result.put(pkg, mins);
        }
        return result;
    }

    private static Map<String, Long> queryTodayForegroundMillis(Context context) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return queryForegroundMillisRange(context, cal.getTimeInMillis(), System.currentTimeMillis());
    }

    private static Map<String, Long> queryForegroundMillisRange(
            Context context, long start, long end) {
        Map<String, Long> totals = new HashMap<>();
        UsageStatsManager usm =
                (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
        if (usm == null || end <= start) return totals;

        UsageEvents events = usm.queryEvents(start, end);
        if (events == null) return totals;

        Map<String, Long> resumedAt = new HashMap<>();
        UsageEvents.Event event = new UsageEvents.Event();

        while (events.hasNextEvent()) {
            events.getNextEvent(event);
            String pkg = event.getPackageName();
            if (pkg == null) continue;

            if (event.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) {
                resumedAt.put(pkg, event.getTimeStamp());
            } else if (event.getEventType() == UsageEvents.Event.ACTIVITY_PAUSED) {
                Long startTs = resumedAt.remove(pkg);
                if (startTs != null && event.getTimeStamp() > startTs) {
                    long prev = totals.containsKey(pkg) ? totals.get(pkg) : 0L;
                    totals.put(pkg, prev + (event.getTimeStamp() - startTs));
                }
            }
        }

        for (Map.Entry<String, Long> entry : resumedAt.entrySet()) {
            long prev = totals.containsKey(entry.getKey()) ? totals.get(entry.getKey()) : 0L;
            totals.put(entry.getKey(), prev + Math.max(0L, end - entry.getValue()));
        }
        return totals;
    }

    public static String formatMinutes(int totalMinutes) {
        int hours = totalMinutes / 60;
        int mins = totalMinutes % 60;
        if (hours > 0) {
            return String.format(Locale.getDefault(), "%dh %02dm", hours, mins);
        }
        return String.format(Locale.getDefault(), "%dm", mins);
    }
}
