package com.example.madproject.model;

/**
 * Represents a tracked application with daily usage, configurable limit, and focus restriction state.
 */
public class AppLimitItem {

    private final String packageName;
    private final String appName;
    private final String category;
    private final String shortCode;
    private final int badgeColor;
    private int usedMinutesToday;
    private int dailyLimitMinutes;
    private boolean limitEnabled;
    private boolean blockedInFocus;

    public AppLimitItem(
            String packageName,
            String appName,
            String category,
            String shortCode,
            int badgeColor,
            int usedMinutesToday,
            int dailyLimitMinutes,
            boolean limitEnabled,
            boolean blockedInFocus) {
        this.packageName = packageName;
        this.appName = appName;
        this.category = category;
        this.shortCode = shortCode;
        this.badgeColor = badgeColor;
        this.usedMinutesToday = usedMinutesToday;
        this.dailyLimitMinutes = dailyLimitMinutes;
        this.limitEnabled = limitEnabled;
        this.blockedInFocus = blockedInFocus;
    }

    public String getPackageName() {
        return packageName;
    }

    public String getAppName() {
        return appName;
    }

    public String getCategory() {
        return category;
    }

    public String getShortCode() {
        return shortCode;
    }

    public int getBadgeColor() {
        return badgeColor;
    }

    public int getUsedMinutesToday() {
        return usedMinutesToday;
    }

    public void setUsedMinutesToday(int usedMinutesToday) {
        this.usedMinutesToday = usedMinutesToday;
    }

    public int getDailyLimitMinutes() {
        return dailyLimitMinutes;
    }

    public void setDailyLimitMinutes(int dailyLimitMinutes) {
        this.dailyLimitMinutes = dailyLimitMinutes;
    }

    public boolean isLimitEnabled() {
        return limitEnabled;
    }

    public void setLimitEnabled(boolean limitEnabled) {
        this.limitEnabled = limitEnabled;
    }

    public boolean isBlockedInFocus() {
        return blockedInFocus;
    }

    public void setBlockedInFocus(boolean blockedInFocus) {
        this.blockedInFocus = blockedInFocus;
    }
}
