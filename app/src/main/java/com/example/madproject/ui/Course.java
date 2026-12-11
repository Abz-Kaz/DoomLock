package com.example.madproject.ui;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class Course {

    public enum Priority { HIGH, MEDIUM, LOW }

    private final String name;
    private final String reason;
    private final Priority priority;
    private final String alternateLink;
    private final int materialCount;
    private final String latestMaterialTitle;
    private final String latestMaterialLink;
    private final int upcomingDeadlinesCount;
    private final String nextDeadlineTitle;
    private final String nextDeadlineAt;
    private final double weaknessScore;

    public Course(String name, String reason, Priority priority) {
        this(name, reason, priority, "https://classroom.google.com",
                0, "", "", 0, "", "", priority == Priority.HIGH ? 40.0 : (priority == Priority.MEDIUM ? 20.0 : 0.0));
    }

    public Course(String name, String reason, Priority priority, String alternateLink) {
        this(name, reason, priority, alternateLink,
                0, "", "", 0, "", "", priority == Priority.HIGH ? 40.0 : (priority == Priority.MEDIUM ? 20.0 : 0.0));
    }

    public Course(
            String name,
            String reason,
            Priority priority,
            String alternateLink,
            int materialCount,
            String latestMaterialTitle,
            String latestMaterialLink,
            int upcomingDeadlinesCount,
            String nextDeadlineTitle,
            String nextDeadlineAt,
            double weaknessScore) {
        this.name = name;
        this.reason = reason;
        this.priority = priority;
        this.alternateLink = (alternateLink == null || alternateLink.isEmpty())
                ? "https://classroom.google.com"
                : alternateLink;
        this.materialCount = materialCount;
        this.latestMaterialTitle = latestMaterialTitle == null ? "" : latestMaterialTitle;
        this.latestMaterialLink = latestMaterialLink == null ? "" : latestMaterialLink;
        this.upcomingDeadlinesCount = upcomingDeadlinesCount;
        this.nextDeadlineTitle = nextDeadlineTitle == null ? "" : nextDeadlineTitle;
        this.nextDeadlineAt = nextDeadlineAt == null ? "" : nextDeadlineAt;
        this.weaknessScore = weaknessScore;
    }

    public String getName() { return name; }
    public String getReason() { return reason; }
    public Priority getPriority() { return priority; }
    public String getAlternateLink() { return alternateLink; }
    public int getMaterialCount() { return materialCount; }
    public String getLatestMaterialTitle() { return latestMaterialTitle; }
    public String getLatestMaterialLink() { return latestMaterialLink; }
    public int getUpcomingDeadlinesCount() { return upcomingDeadlinesCount; }
    public String getNextDeadlineTitle() { return nextDeadlineTitle; }
    public String getNextDeadlineAt() { return nextDeadlineAt; }
    public double getWeaknessScore() { return weaknessScore; }

    public boolean isWeakSubject() {
        return priority == Priority.HIGH || weaknessScore >= 25.0;
    }

    public static Course fromClassroomJson(JSONObject obj) {
        String name = obj.optString("courseName", "Untitled Course");
        String section = obj.optString("section", "");
        double earned = obj.optDouble("earnedPoints", 0.0);
        double max = obj.optDouble("maxPoints", 0.0);
        int graded = obj.optInt("gradedCount", 0);
        int pending = obj.optInt("pendingCount", 0);
        int materialCount = obj.optInt("materialCount", 0);
        String latestMaterialTitle = obj.optString("latestMaterialTitle", "");
        String latestMaterialLink = obj.optString("latestMaterialLink", "");
        int upcomingDeadlinesCount = obj.optInt("upcomingDeadlinesCount", 0);
        String nextDeadlineTitle = obj.optString("nextDeadlineTitle", "");
        String nextDeadlineAt = obj.optString("nextDeadlineAt", "");
        double weaknessScore = obj.optDouble("weaknessScore", 0.0);
        String link = obj.optString("alternateLink", "https://classroom.google.com");

        if (weaknessScore <= 0.0) {
            if (max > 0) {
                double ratio = Math.max(0.0, Math.min(1.0, earned / max));
                weaknessScore += (1.0 - ratio) * 100.0;
            }
            weaknessScore += pending * 10.0 + upcomingDeadlinesCount * 12.0 + (materialCount > 0 ? 3.0 : 0.0);
        }

        StringBuilder reason = new StringBuilder();
        if (max > 0) {
            int pct = (int) Math.round((earned / max) * 100.0);
            reason.append(String.format(Locale.US, "%d%% (%.0f/%.0f)", pct, earned, max));
        } else if (graded > 0) {
            reason.append(graded).append(" graded");
        } else if (!section.isEmpty()) {
            reason.append(section);
        } else {
            reason.append("Active in Classroom");
        }

        if (!nextDeadlineTitle.isEmpty()) {
            String dueLabel = formatShortDue(nextDeadlineAt);
            reason.append(" · Due").append(dueLabel.isEmpty() ? "" : " " + dueLabel)
                    .append(": ").append(nextDeadlineTitle);
        } else if (pending > 0) {
            reason.append(" · ").append(pending).append(" pending");
        }

        if (materialCount > 0) {
            reason.append(" · ").append(materialCount)
                    .append(materialCount == 1 ? " material" : " materials");
        }

        Priority priority = Priority.LOW;
        if (weaknessScore >= 30.0
                || (max > 0 && (earned / max) < 0.70)
                || pending >= 3
                || upcomingDeadlinesCount >= 2) {
            priority = Priority.HIGH;
        } else if (pending > 0
                || upcomingDeadlinesCount > 0
                || materialCount > 0
                || (max > 0 && (earned / max) < 0.85)) {
            priority = Priority.MEDIUM;
        }

        return new Course(
                name,
                reason.toString(),
                priority,
                link,
                materialCount,
                latestMaterialTitle,
                latestMaterialLink,
                upcomingDeadlinesCount,
                nextDeadlineTitle,
                nextDeadlineAt,
                weaknessScore);
    }

    private static String formatShortDue(String iso) {
        if (iso == null || iso.isEmpty() || "null".equalsIgnoreCase(iso)) return "";
        try {
            String normalized = iso.replaceAll("\\.\\d+Z$", "Z");
            SimpleDateFormat parser = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
            parser.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date date = parser.parse(normalized);
            if (date == null) return "";
            if (date.getTime() < System.currentTimeMillis()) {
                return "(Overdue)";
            }
            SimpleDateFormat out = new SimpleDateFormat("MMM d", Locale.getDefault());
            return out.format(date);
        } catch (Exception ignored) {
            return "";
        }
    }
}