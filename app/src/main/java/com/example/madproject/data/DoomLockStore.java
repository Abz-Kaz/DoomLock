package com.example.madproject.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

import com.example.madproject.model.AppLimitItem;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Local persistence for DoomLock user profile, app limits, focus telemetry, and goals.
 */
public final class DoomLockStore {

    private static final String PREFS_NAME = "doomlock_prefs";
    private static final String KEY_SIGNED_IN = "user_signed_in";
    private static final String KEY_USER_ID = "backend_user_id";
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_USER_EMAIL = "user_email";
    private static final String KEY_MONITORING = "monitoring_enabled";
    private static final String KEY_DAILY_GOAL_MIN = "daily_goal_minutes";
    private static final String KEY_FOCUS_TODAY_MIN = "focus_today_minutes";
    private static final String KEY_COMPLETED_SESSIONS = "completed_sessions";
    private static final String KEY_STREAK_DAYS = "streak_days";
    private static final String KEY_SELECTED_FOCUS_MIN = "selected_focus_minutes";
    private static final String KEY_APP_LIMITS_JSON = "app_limits_json";
    private static final String KEY_ACTIVE_DAYS = "active_days_mask";
    private static final String KEY_SCHEDULE_LABEL = "schedule_label";
    private static final String KEY_LAST_MOOD_LABEL = "last_mood_label";
    private static final String KEY_LAST_MOOD_REASON = "last_mood_reason";
    private static final String KEY_FOCUS_ACTIVE_UNTIL = "focus_active_until_ms";
    private static final String KEY_CLASSROOM_COURSES_JSON = "classroom_courses_json";
    private static final String KEY_PORTAL_URL = "portal_url";
    private static final String KEY_PORTAL_SETUP_DONE = "portal_setup_done";
    private static final String KEY_PORTAL_CONNECTED = "portal_connected";
    private static final String KEY_PORTAL_SESSION_EXPIRED = "portal_session_expired";
    private static final String KEY_PORTAL_REAUTH_DUE_AT_MS = "portal_reauth_due_at_ms";
    private static final String KEY_PORTAL_LAST_SYNC_MS = "portal_last_sync_ms";
    private static final String KEY_PORTAL_MARKS_JSON = "portal_marks_json";
    private static final String KEY_DAILY_USAGE_PREFIX = "daily_usage_";
    private static final String KEY_DAILY_FOCUS_PREFIX = "daily_focus_";
    private static final String KEY_DAILY_MOOD_PREFIX = "daily_mood_";

    private static final int DEFAULT_DAILY_GOAL_MIN = 240;
    private static final int DEFAULT_FOCUS_TODAY_MIN = 85;
    private static final int DEFAULT_SESSIONS = 10;
    private static final int DEFAULT_STREAK = 6;

    private final SharedPreferences prefs;

    public DoomLockStore(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    // ---------- Auth / Profile ----------

    public boolean isSignedIn() {
        return prefs.getBoolean(KEY_SIGNED_IN, false);
    }

    public void signIn(String name, String email) {
        String cleanName = (name == null || name.trim().isEmpty())
                ? deriveNameFromEmail(email)
                : name.trim();
        prefs.edit()
                .putBoolean(KEY_SIGNED_IN, true)
                .putString(KEY_USER_NAME, cleanName)
                .putString(KEY_USER_EMAIL, email == null ? "student@university.edu" : email.trim())
                .apply();
    }

    public void signOut() {
        prefs.edit()
                .putBoolean(KEY_SIGNED_IN, false)
                .remove(KEY_USER_ID)
                .apply();
    }

    public int getBackendUserId() {
        return prefs.getInt(KEY_USER_ID, -1);
    }

    public void setBackendUserId(int userId) {
        prefs.edit().putInt(KEY_USER_ID, userId).apply();
    }

    public String getUserName() {
        return prefs.getString(KEY_USER_NAME, "Abz");
    }

    public String getUserEmail() {
        return prefs.getString(KEY_USER_EMAIL, "abz@university.edu");
    }

    public String getUserInitial() {
        String name = getUserName().trim();
        return name.isEmpty() ? "D" : String.valueOf(Character.toUpperCase(name.charAt(0)));
    }

    private String deriveNameFromEmail(String email) {
        if (email == null || !email.contains("@")) return "Abz";
        String prefix = email.substring(0, email.indexOf('@')).replace('.', ' ').trim();
        if (prefix.isEmpty()) return "Abz";
        return Character.toUpperCase(prefix.charAt(0)) + prefix.substring(1);
    }

    // ---------- Monitoring & Goals ----------

    public boolean isMonitoringEnabled() {
        return prefs.getBoolean(KEY_MONITORING, true);
    }

    public void setMonitoringEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_MONITORING, enabled).apply();
    }

    public int getDailyGoalMinutes() {
        return prefs.getInt(KEY_DAILY_GOAL_MIN, DEFAULT_DAILY_GOAL_MIN);
    }

    public void setDailyGoalMinutes(int minutes) {
        prefs.edit().putInt(KEY_DAILY_GOAL_MIN, Math.max(30, minutes)).apply();
    }

    // ---------- Focus Telemetry ----------

    public int getFocusMinutesToday() {
        return prefs.getInt(KEY_FOCUS_TODAY_MIN, DEFAULT_FOCUS_TODAY_MIN);
    }

    public void addFocusMinutes(int minutes) {
        String todayKey = formatDateKey(Calendar.getInstance());
        int dayTotal = prefs.getInt(KEY_DAILY_FOCUS_PREFIX + todayKey, getFocusMinutesToday());
        prefs.edit()
                .putInt(KEY_FOCUS_TODAY_MIN, getFocusMinutesToday() + minutes)
                .putInt(KEY_DAILY_FOCUS_PREFIX + todayKey, dayTotal + minutes)
                .apply();
    }

    public int getFocusMinutesForDate(String dateKey) {
        String todayKey = formatDateKey(Calendar.getInstance());
        if (todayKey.equals(dateKey)) {
            return prefs.getInt(KEY_DAILY_FOCUS_PREFIX + dateKey, getFocusMinutesToday());
        }
        return prefs.getInt(KEY_DAILY_FOCUS_PREFIX + dateKey, 0);
    }

    public int getCompletedSessions() {
        return prefs.getInt(KEY_COMPLETED_SESSIONS, DEFAULT_SESSIONS);
    }

    public void incrementCompletedSessions() {
        prefs.edit().putInt(KEY_COMPLETED_SESSIONS, getCompletedSessions() + 1).apply();
    }

    public int getStreakDays() {
        return prefs.getInt(KEY_STREAK_DAYS, DEFAULT_STREAK);
    }

    public int getSelectedFocusMinutes() {
        return prefs.getInt(KEY_SELECTED_FOCUS_MIN, 25);
    }

    public void setSelectedFocusMinutes(int minutes) {
        prefs.edit().putInt(KEY_SELECTED_FOCUS_MIN, minutes).apply();
    }

    // ---------- App Limits ----------

    public List<AppLimitItem> getAppLimits() {
        String raw = prefs.getString(KEY_APP_LIMITS_JSON, null);
        if (raw == null || raw.isEmpty()) {
            List<AppLimitItem> defaults = createDefaultAppLimits();
            saveAppLimits(defaults);
            return defaults;
        }
        try {
            JSONArray array = new JSONArray(raw);
            List<AppLimitItem> result = new ArrayList<>(array.length());
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                result.add(new AppLimitItem(
                        obj.getString("pkg"),
                        obj.getString("name"),
                        obj.getString("cat"),
                        obj.getString("code"),
                        obj.getInt("color"),
                        obj.getInt("used"),
                        obj.getInt("limit"),
                        obj.getBoolean("enabled"),
                        obj.optBoolean("focus", true)
                ));
            }
            return result;
        } catch (JSONException e) {
            List<AppLimitItem> defaults = createDefaultAppLimits();
            saveAppLimits(defaults);
            return defaults;
        }
    }

    public void saveAppLimits(List<AppLimitItem> items) {
        JSONArray array = new JSONArray();
        for (AppLimitItem item : items) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("pkg", item.getPackageName());
                obj.put("name", item.getAppName());
                obj.put("cat", item.getCategory());
                obj.put("code", item.getShortCode());
                obj.put("color", item.getBadgeColor());
                obj.put("used", item.getUsedMinutesToday());
                obj.put("limit", item.getDailyLimitMinutes());
                obj.put("enabled", item.isLimitEnabled());
                obj.put("focus", item.isBlockedInFocus());
                array.put(obj);
            } catch (JSONException ignored) {
                // Skip malformed entry
            }
        }
        prefs.edit().putString(KEY_APP_LIMITS_JSON, array.toString()).apply();
    }

    public int getTotalDailyLimitMinutes() {
        int total = 0;
        for (AppLimitItem item : getAppLimits()) {
            if (item.isLimitEnabled()) {
                total += item.getDailyLimitMinutes();
            }
        }
        return total;
    }

    public int getEnabledLimitCount() {
        int count = 0;
        for (AppLimitItem item : getAppLimits()) {
            if (item.isLimitEnabled()) count++;
        }
        return count;
    }

    public int getBlockedInFocusCount() {
        int count = 0;
        for (AppLimitItem item : getAppLimits()) {
            if (item.isBlockedInFocus()) count++;
        }
        return count;
    }

    public int[] getWeeklyMinutesSummary(int todayMinutes) {
        // S, M, T, W, T, F, S baseline minutes matching proposal report scale
        int[] week = new int[]{165, 198, 174, 210, 152, 182, 189};
        int dayIdx = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;
        if (dayIdx >= 0 && dayIdx < week.length && todayMinutes > 0) {
            week[dayIdx] = todayMinutes;
        }
        return week;
    }

    private List<AppLimitItem> createDefaultAppLimits() {
        List<AppLimitItem> list = new ArrayList<>();
        list.add(new AppLimitItem("com.instagram.android", "Instagram", "Social", "I",
                Color.parseColor("#E1306C"), 65, 30, true, true));
        list.add(new AppLimitItem("com.google.android.youtube", "YouTube", "Video", "Y",
                Color.parseColor("#FF3B30"), 48, 45, true, true));
        list.add(new AppLimitItem("com.zhiliaoapp.musically", "TikTok", "Video", "T",
                Color.parseColor("#00C7BE"), 32, 20, true, true));
        list.add(new AppLimitItem("com.snapchat.android", "Snapchat", "Social", "S",
                Color.parseColor("#F5B731"), 24, 15, true, true));
        list.add(new AppLimitItem("com.reddit.frontpage", "Reddit", "Social", "R",
                Color.parseColor("#FF6B35"), 19, 30, true, false));
        list.add(new AppLimitItem("com.twitter.android", "X / Twitter", "News & Social", "X",
                Color.parseColor("#38BDF8"), 12, 20, false, false));
        return list;
    }

    // ---------- Weekly Schedule & Mood Check-in ----------

    public boolean[] getActiveDaysMask() {
        String raw = prefs.getString(KEY_ACTIVE_DAYS, "1111100");
        boolean[] mask = new boolean[7];
        for (int i = 0; i < 7; i++) {
            mask[i] = i < raw.length() ? raw.charAt(i) == '1' : i < 5;
        }
        return mask;
    }

    public void setActiveDaysMask(boolean[] mask) {
        StringBuilder sb = new StringBuilder(7);
        for (int i = 0; i < 7; i++) {
            sb.append(i < mask.length && mask[i] ? '1' : '0');
        }
        prefs.edit().putString(KEY_ACTIVE_DAYS, sb.toString()).apply();
    }

    public String getScheduleLabel() {
        return prefs.getString(KEY_SCHEDULE_LABEL, "Weekdays");
    }

    public void setScheduleLabel(String label) {
        prefs.edit().putString(KEY_SCHEDULE_LABEL, label).apply();
    }

    public void saveMoodCheckIn(String moodLabel, String reason) {
        String todayKey = formatDateKey(Calendar.getInstance());
        String summary = (reason == null || reason.isEmpty()) ? moodLabel : moodLabel + " · " + reason;
        prefs.edit()
                .putString(KEY_LAST_MOOD_LABEL, moodLabel)
                .putString(KEY_LAST_MOOD_REASON, reason)
                .putString(KEY_DAILY_MOOD_PREFIX + todayKey, summary)
                .apply();
    }

    public String getLastMoodSummary() {
        String mood = prefs.getString(KEY_LAST_MOOD_LABEL, "");
        String reason = prefs.getString(KEY_LAST_MOOD_REASON, "");
        if (mood.isEmpty()) return "";
        return reason.isEmpty() ? mood : mood + " · " + reason;
    }

    public String getMoodSummaryForDate(String dateKey) {
        String todayKey = formatDateKey(Calendar.getInstance());
        String saved = prefs.getString(KEY_DAILY_MOOD_PREFIX + dateKey, "");
        if (!saved.isEmpty()) return saved;
        return todayKey.equals(dateKey) ? getLastMoodSummary() : "";
    }

    public static String formatDateKey(Calendar cal) {
        return String.format(java.util.Locale.US, "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH));
    }

    public void saveDailyUsageSnapshot(String dateKey, java.util.Map<String, Integer> usageByPkg) {
        if (dateKey == null || usageByPkg == null) return;
        JSONObject obj = new JSONObject();
        for (java.util.Map.Entry<String, Integer> entry : usageByPkg.entrySet()) {
            try {
                obj.put(entry.getKey(), entry.getValue());
            } catch (JSONException ignored) {
                // Skip malformed entry
            }
        }
        prefs.edit().putString(KEY_DAILY_USAGE_PREFIX + dateKey, obj.toString()).apply();
    }

    public java.util.Map<String, Integer> getDailyUsageSnapshot(String dateKey) {
        java.util.Map<String, Integer> map = new java.util.HashMap<>();
        String raw = prefs.getString(KEY_DAILY_USAGE_PREFIX + dateKey, "");
        if (raw.isEmpty()) return map;
        try {
            JSONObject obj = new JSONObject(raw);
            java.util.Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String pkg = keys.next();
                map.put(pkg, obj.optInt(pkg, 0));
            }
        } catch (JSONException ignored) {
            // Return empty map if malformed
        }
        return map;
    }

    public boolean isFocusSessionActive() {
        return prefs.getLong(KEY_FOCUS_ACTIVE_UNTIL, 0L) > System.currentTimeMillis();
    }

    public void setFocusSessionActiveUntil(long epochMs) {
        prefs.edit().putLong(KEY_FOCUS_ACTIVE_UNTIL, Math.max(0L, epochMs)).apply();
    }

    // ---------- Google Classroom Cache ----------

    public void saveClassroomCoursesJson(JSONArray courses) {
        prefs.edit().putString(KEY_CLASSROOM_COURSES_JSON,
                courses == null ? "[]" : courses.toString()).apply();
    }

    public List<com.example.madproject.ui.Course> getClassroomCourses() {
        List<com.example.madproject.ui.Course> list = new ArrayList<>();
        String raw = prefs.getString(KEY_CLASSROOM_COURSES_JSON, "");
        if (raw.isEmpty()) return list;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) {
                    list.add(com.example.madproject.ui.Course.fromClassroomJson(obj));
                }
            }
        } catch (JSONException ignored) {
            // Return empty list if cache is malformed
        }
        java.util.Collections.sort(list,
                (a, b) -> Double.compare(b.getWeaknessScore(), a.getWeaknessScore()));
        return list;
    }

    public com.example.madproject.ui.Course getWeakestClassroomCourse() {
        List<com.example.madproject.ui.Course> courses = getClassroomCourses();
        return courses.isEmpty() ? null : courses.get(0);
    }

    // ---------- University Portal Session & Marks ----------

    public String getPortalUrl(String fallbackUrl) {
        String saved = prefs.getString(KEY_PORTAL_URL, "");
        return saved.trim().isEmpty() ? fallbackUrl : saved.trim();
    }

    public boolean isPortalSetupDone() {
        return prefs.getBoolean(KEY_PORTAL_SETUP_DONE, false);
    }

    public boolean isPortalConnected() {
        return prefs.getBoolean(KEY_PORTAL_CONNECTED, false);
    }

    public boolean isPortalSessionExpired() {
        return prefs.getBoolean(KEY_PORTAL_SESSION_EXPIRED, false);
    }

    public long getPortalReauthDueAtMs() {
        return prefs.getLong(KEY_PORTAL_REAUTH_DUE_AT_MS, 0L);
    }

    public long getPortalLastSyncMs() {
        return prefs.getLong(KEY_PORTAL_LAST_SYNC_MS, 0L);
    }

    /**
     * Returns true at initial setup, or when an expired session has reached the scheduled closest Friday.
     */
    public boolean shouldPromptPortalLogin() {
        if (!isPortalSetupDone()) {
            return true;
        }
        return isPortalSessionExpired() && System.currentTimeMillis() >= getPortalReauthDueAtMs();
    }

    public void markPortalConnected(String portalUrl) {
        SharedPreferences.Editor editor = prefs.edit()
                .putBoolean(KEY_PORTAL_SETUP_DONE, true)
                .putBoolean(KEY_PORTAL_CONNECTED, true)
                .putBoolean(KEY_PORTAL_SESSION_EXPIRED, false)
                .putLong(KEY_PORTAL_REAUTH_DUE_AT_MS, 0L)
                .putLong(KEY_PORTAL_LAST_SYNC_MS, System.currentTimeMillis());
        if (portalUrl != null && !portalUrl.trim().isEmpty()) {
            editor.putString(KEY_PORTAL_URL, portalUrl.trim());
        }
        editor.apply();
    }

    public void markPortalSkipped() {
        prefs.edit()
                .putBoolean(KEY_PORTAL_SETUP_DONE, true)
                .putBoolean(KEY_PORTAL_CONNECTED, false)
                .apply();
    }

    /**
     * Marks the portal session expired and schedules the re-login prompt for the closest Friday.
     */
    public long markPortalSessionExpired() {
        long existingDue = getPortalReauthDueAtMs();
        long dueAt = (isPortalSessionExpired() && existingDue > 0L)
                ? existingDue
                : computeClosestFridayStartMs(System.currentTimeMillis());
        prefs.edit()
                .putBoolean(KEY_PORTAL_CONNECTED, false)
                .putBoolean(KEY_PORTAL_SESSION_EXPIRED, true)
                .putLong(KEY_PORTAL_REAUTH_DUE_AT_MS, dueAt)
                .apply();
        return dueAt;
    }

    /**
     * Schedules re-login for next Friday (used when user defers a Friday re-login prompt).
     */
    public long deferPortalReauthToNextFriday() {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, 1);
        long dueAt = computeClosestFridayStartMs(cal.getTimeInMillis());
        prefs.edit()
                .putBoolean(KEY_PORTAL_CONNECTED, false)
                .putBoolean(KEY_PORTAL_SESSION_EXPIRED, true)
                .putLong(KEY_PORTAL_REAUTH_DUE_AT_MS, dueAt)
                .apply();
        return dueAt;
    }

    /**
     * Computes 00:00:00.000 of the closest upcoming Friday (or today if today is Friday).
     */
    public static long computeClosestFridayStartMs(long fromEpochMs) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(fromEpochMs);
        int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
        int daysUntilFriday = (Calendar.FRIDAY - dayOfWeek + 7) % 7;
        cal.add(Calendar.DAY_OF_YEAR, daysUntilFriday);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    public void savePortalMarksJson(JSONArray marksArray) {
        String raw = marksArray == null ? "[]" : marksArray.toString();
        prefs.edit()
                .putString(KEY_PORTAL_MARKS_JSON, raw)
                .putLong(KEY_PORTAL_LAST_SYNC_MS, System.currentTimeMillis())
                .apply();

        // Also update the course priority cache if portal marks contain course-level items
        if (marksArray != null && marksArray.length() > 0) {
            saveClassroomCoursesJson(marksArray);
        }
    }

    public JSONArray getPortalMarksJson() {
        String raw = prefs.getString(KEY_PORTAL_MARKS_JSON, "[]");
        try {
            return new JSONArray(raw);
        } catch (JSONException ignored) {
            return new JSONArray();
        }
    }

    /**
     * Returns synced university portal subjects sorted from 100% down to 0%.
     */
    public List<com.example.madproject.ui.Course> getPortalMarksSortedHighToLow() {
        List<com.example.madproject.ui.Course> list = new ArrayList<>();
        JSONArray arr = getPortalMarksJson();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.optJSONObject(i);
            if (obj != null) {
                list.add(com.example.madproject.ui.Course.fromClassroomJson(obj));
            }
        }
        // Sort 100% -> 0% (weaknessScore = 100 - pct, so ascending weaknessScore = 100% down to 0%)
        java.util.Collections.sort(list,
                (a, b) -> Double.compare(a.getWeaknessScore(), b.getWeaknessScore()));
        return list;
    }
}
