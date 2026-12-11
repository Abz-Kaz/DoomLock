package com.example.madproject.data;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import com.example.madproject.R;
import com.example.madproject.model.AppLimitItem;
import com.example.madproject.ui.Course;
import com.google.android.gms.auth.GoogleAuthUtil;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.common.api.Scope;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lightweight asynchronous HTTP client syncing DoomLock auth, limits, focus sessions,
 * and mood check-ins to the Express + PostgreSQL backend.
 */
public final class DoomLockApiClient {

    public static final String SCOPE_CLASSROOM_COURSES =
            "https://www.googleapis.com/auth/classroom.courses.readonly";
    public static final String SCOPE_CLASSROOM_COURSEWORK =
            "https://www.googleapis.com/auth/classroom.coursework.me.readonly";
    public static final String SCOPE_CLASSROOM_MATERIALS =
            "https://www.googleapis.com/auth/classroom.courseworkmaterials.readonly";

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final int TIMEOUT_MS = 2500;
    private static final int CLASSROOM_TIMEOUT_MS = 12000;

    public interface HealthCallback {
        void onResult(boolean connected, String engine);
    }

    public interface AuthCallback {
        void onSuccess(int userId, String name, String email);
        void onError(String message);
    }

    public interface ClassroomCallback {
        void onSuccess(List<Course> courses);
        void onError(String message);
    }

    private DoomLockApiClient() {}

    public static void checkHealth(Context context, HealthCallback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            boolean ok = true;
            String engine = "sqlite (always-on)";
            try {
                JSONObject resp = request(appCtx, "GET", "/health", null);
                if (resp != null && resp.optBoolean("ok", false)) {
                    engine = resp.optString("database", "postgresql");
                }
            } catch (Exception ignored) {
                // Ensure local SQLite database is initialized and ready
                DoomLockDatabaseHelper.getInstance(appCtx).getReadableDatabase();
            }
            final boolean fOk = ok;
            final String fEngine = engine;
            new Handler(Looper.getMainLooper()).post(() -> {
                if (callback != null) callback.onResult(fOk, fEngine);
            });
        });
    }

    public static void authenticateGoogle(
            Context context,
            String idToken,
            String email,
            String name,
            String googleSub,
            AuthCallback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                if (idToken != null) body.put("idToken", idToken);
                if (email != null) body.put("email", email);
                if (name != null) body.put("name", name);
                if (googleSub != null) body.put("googleSub", googleSub);

                JSONObject resp = request(appCtx, "POST", "/api/auth/google", body);
                handleAuthResponse(appCtx, resp, "google", null, callback);
            } catch (Exception e) {
                if (email == null || email.trim().isEmpty()) {
                    postAuthError(callback, "Google account email is required.");
                    return;
                }
                DoomLockDatabaseHelper.UserRecord user =
                        DoomLockDatabaseHelper.getInstance(appCtx).upsertGoogleUser(email, name, googleSub);
                new DoomLockStore(appCtx).setBackendUserId(user.id);
                postAuthSuccess(callback, user.id, user.name, user.email);
            }
        });
    }

    public static void authenticateLocal(
            Context context,
            boolean register,
            String name,
            String email,
            String password,
            AuthCallback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                if (name != null) body.put("name", name);
                body.put("email", email);
                body.put("password", password);

                String path = register ? "/api/auth/register" : "/api/auth/login";
                JSONObject resp = request(appCtx, "POST", path, body);
                handleAuthResponse(appCtx, resp, "local", password, callback);
            } catch (Exception e) {
                DoomLockDatabaseHelper db = DoomLockDatabaseHelper.getInstance(appCtx);
                DoomLockDatabaseHelper.AuthResult localResult = register
                        ? db.registerLocal(name, email, password)
                        : db.loginLocal(email, password);
                if (localResult.ok && localResult.user != null) {
                    new DoomLockStore(appCtx).setBackendUserId(localResult.user.id);
                    postAuthSuccess(callback, localResult.user.id, localResult.user.name, localResult.user.email);
                } else {
                    postAuthError(callback, localResult.error != null ? localResult.error : "Authentication failed.");
                }
            }
        });
    }

    private static void handleAuthResponse(
            Context ctx, JSONObject resp, String provider, String rawPassword, AuthCallback callback) {
        if (resp == null) {
            postAuthError(callback, "Empty response from server.");
            return;
        }
        String err = resp.optString("error", "");
        if (!err.isEmpty()) {
            postAuthError(callback, err);
            return;
        }
        JSONObject user = resp.optJSONObject("user");
        if (user == null || !user.has("id")) {
            postAuthError(callback, "Invalid server response.");
            return;
        }
        int id = user.optInt("id", -1);
        String name = user.optString("name", "User");
        String email = user.optString("email", "");
        new DoomLockStore(ctx).setBackendUserId(id);
        DoomLockDatabaseHelper.getInstance(ctx).mirrorRemoteUser(id, name, email, provider, rawPassword);
        postAuthSuccess(callback, id, name, email);
    }

    private static void postAuthSuccess(AuthCallback callback, int id, String name, String email) {
        new Handler(Looper.getMainLooper()).post(() -> {
            if (callback != null) callback.onSuccess(id, name, email);
        });
    }

    private static void postAuthError(AuthCallback callback, String msg) {
        new Handler(Looper.getMainLooper()).post(() -> {
            if (callback != null) callback.onError(msg);
        });
    }

    public static void syncAppLimits(Context context, List<AppLimitItem> items) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            int userId = new DoomLockStore(appCtx).getBackendUserId();
            if (userId <= 0 || items == null) return;
            DoomLockDatabaseHelper.getInstance(appCtx).saveAppLimits(userId, items);
            try {
                JSONArray arr = new JSONArray();
                for (AppLimitItem item : items) {
                    JSONObject obj = new JSONObject();
                    obj.put("packageName", item.getPackageName());
                    obj.put("appName", item.getAppName());
                    obj.put("category", item.getCategory());
                    obj.put("dailyLimitMinutes", item.getDailyLimitMinutes());
                    obj.put("limitEnabled", item.isLimitEnabled());
                    obj.put("blockedInFocus", item.isBlockedInFocus());
                    arr.put(obj);
                }
                JSONObject body = new JSONObject();
                body.put("limits", arr);
                request(appCtx, "PUT", "/api/limits/" + userId, body);
            } catch (Exception ignored) {
                // Local SQLite already persisted
            }
        });
    }

    public static void logFocusSession(Context context, int durationMinutes, boolean completed) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            int userId = new DoomLockStore(appCtx).getBackendUserId();
            if (userId <= 0) return;
            DoomLockDatabaseHelper.getInstance(appCtx).logFocusSession(userId, durationMinutes, completed);
            try {
                JSONObject body = new JSONObject();
                body.put("userId", userId);
                body.put("durationMinutes", durationMinutes);
                body.put("completed", completed);
                request(appCtx, "POST", "/api/focus-sessions", body);
            } catch (Exception ignored) {
                // Local SQLite already persisted
            }
        });
    }

    public static void logMoodCheckIn(Context context, String appName, String moodLabel, String reason) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            int userId = new DoomLockStore(appCtx).getBackendUserId();
            if (userId <= 0) return;
            DoomLockDatabaseHelper.getInstance(appCtx).logMoodCheckIn(userId, appName, moodLabel, reason);
            try {
                JSONObject body = new JSONObject();
                body.put("userId", userId);
                body.put("appName", appName);
                body.put("moodLabel", moodLabel);
                body.put("reason", reason);
                request(appCtx, "POST", "/api/mood-checkins", body);
            } catch (Exception ignored) {
                // Local SQLite already persisted
            }
        });
    }

    public static boolean hasClassroomPermissions(Context context) {
        GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(context);
        return account != null
                && account.getAccount() != null
                && GoogleSignIn.hasPermissions(
                        account,
                        new Scope(SCOPE_CLASSROOM_COURSES),
                        new Scope(SCOPE_CLASSROOM_COURSEWORK),
                        new Scope(SCOPE_CLASSROOM_MATERIALS));
    }

    public static void syncClassroomWithGoogleAccount(Context context, ClassroomCallback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            try {
                DoomLockStore store = new DoomLockStore(appCtx);
                GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(appCtx);
                if (account == null || account.getAccount() == null) {
                    postClassroomError(callback, "Link your Google account to sync Google Classroom.");
                    return;
                }
                String scopeStr = "oauth2:" + SCOPE_CLASSROOM_COURSES
                        + " " + SCOPE_CLASSROOM_COURSEWORK
                        + " " + SCOPE_CLASSROOM_MATERIALS;
                String accessToken = GoogleAuthUtil.getToken(appCtx, account.getAccount(), scopeStr);

                int userId = store.getBackendUserId();
                JSONArray syncedArr = null;
                if (userId > 0) {
                    try {
                        JSONObject body = new JSONObject();
                        body.put("userId", userId);
                        body.put("accessToken", accessToken);
                        JSONObject resp = request(appCtx, "POST", "/api/classroom/sync", body, CLASSROOM_TIMEOUT_MS);
                        if (resp != null && resp.optString("error", "").isEmpty() && resp.has("courses")) {
                            syncedArr = resp.optJSONArray("courses");
                        }
                    } catch (Exception ignored) {
                        // Fall back to direct Google Classroom REST API if backend is offline
                    }
                }

                if (syncedArr == null) {
                    syncedArr = syncDirectlyFromGoogleClassroom(accessToken);
                }

                store.saveClassroomCoursesJson(syncedArr);
                List<Course> parsed = parseCourses(syncedArr);
                postClassroomSuccess(callback, parsed);
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Google Classroom sync failed.";
                postClassroomError(callback, msg);
            }
        });
    }

    private static JSONArray syncDirectlyFromGoogleClassroom(String accessToken) throws Exception {
        JSONObject coursesData = fetchGoogleApiJson(
                "https://classroom.googleapis.com/v1/courses?courseStates=ACTIVE&pageSize=15",
                accessToken);
        JSONArray activeCourses = coursesData.optJSONArray("courses");
        JSONArray result = new JSONArray();
        if (activeCourses == null) return result;

        long nowMs = System.currentTimeMillis();
        for (int i = 0; i < activeCourses.length(); i++) {
            JSONObject course = activeCourses.optJSONObject(i);
            if (course == null) continue;
            String courseId = course.optString("id", "");
            String encodedId = java.net.URLEncoder.encode(courseId, "UTF-8");

            double earnedPoints = 0.0;
            double maxPoints = 0.0;
            int gradedCount = 0;
            int pendingCount = 0;
            int materialCount = 0;
            String latestMaterialTitle = "";
            String latestMaterialLink = "";
            int upcomingDeadlinesCount = 0;
            String nextDeadlineTitle = "";
            String nextDeadlineAt = "";
            boolean hasOverdue = false;

            try {
                JSONObject workData = safeFetchGoogleApiJson(
                        "https://classroom.googleapis.com/v1/courses/" + encodedId + "/courseWork?pageSize=50",
                        accessToken);
                JSONObject subData = safeFetchGoogleApiJson(
                        "https://classroom.googleapis.com/v1/courses/" + encodedId + "/courseWork/-/studentSubmissions?userId=me&pageSize=100",
                        accessToken);
                JSONObject matData = safeFetchGoogleApiJson(
                        "https://classroom.googleapis.com/v1/courses/" + encodedId + "/courseWorkMaterials?pageSize=20",
                        accessToken);

                java.util.Map<String, JSONObject> workById = new java.util.HashMap<>();
                JSONArray works = workData != null ? workData.optJSONArray("courseWork") : null;
                if (works != null) {
                    for (int w = 0; w < works.length(); w++) {
                        JSONObject work = works.optJSONObject(w);
                        if (work != null) {
                            workById.put(work.optString("id", ""), work);
                        }
                    }
                }

                long earliestDueMs = Long.MAX_VALUE;
                JSONArray subs = subData != null ? subData.optJSONArray("studentSubmissions") : null;
                if (subs != null) {
                    for (int s = 0; s < subs.length(); s++) {
                        JSONObject sub = subs.optJSONObject(s);
                        if (sub == null) continue;
                        JSONObject work = workById.get(sub.optString("courseWorkId", ""));
                        double workMax = work != null ? work.optDouble("maxPoints", 0.0) : 0.0;
                        String state = sub.optString("state", "");
                        if (sub.has("assignedGrade") && !sub.isNull("assignedGrade") && workMax > 0.0) {
                            earnedPoints += sub.optDouble("assignedGrade", 0.0);
                            maxPoints += workMax;
                            gradedCount++;
                        } else if ("NEW".equals(state) || "CREATED".equals(state) || "RECLAIMED_BY_STUDENT".equals(state)) {
                            pendingCount++;
                            JSONObject dueDate = work != null ? work.optJSONObject("dueDate") : null;
                            if (dueDate != null) {
                                long dueMs = parseDueDateUtcMs(dueDate, work.optJSONObject("dueTime"));
                                if (dueMs > 0) {
                                    upcomingDeadlinesCount++;
                                    if (dueMs < nowMs) hasOverdue = true;
                                    if (dueMs < earliestDueMs) {
                                        earliestDueMs = dueMs;
                                        nextDeadlineTitle = work.optString("title", "Assignment due");
                                        nextDeadlineAt = formatIsoUtc(dueMs);
                                    }
                                }
                            }
                        }
                    }
                }

                JSONArray materials = matData != null ? matData.optJSONArray("courseWorkMaterial") : null;
                if (materials != null && materials.length() > 0) {
                    materialCount = materials.length();
                    JSONObject latest = materials.optJSONObject(0);
                    if (latest != null) {
                        latestMaterialTitle = latest.optString("title", "New study material");
                        latestMaterialLink = latest.optString("alternateLink", "");
                    }
                }
            } catch (Exception ignored) {
                // Keep course metadata even if coursework/materials fail
            }

            double weaknessScore = 0.0;
            if (maxPoints > 0.0) {
                double ratio = Math.max(0.0, Math.min(1.0, earnedPoints / maxPoints));
                weaknessScore += (1.0 - ratio) * 100.0;
            }
            weaknessScore += pendingCount * 10.0 + upcomingDeadlinesCount * 12.0;
            if (hasOverdue) weaknessScore += 20.0;
            if (materialCount > 0) weaknessScore += 3.0;

            JSONObject obj = new JSONObject();
            obj.put("courseId", courseId);
            obj.put("courseName", course.optString("name", "Untitled Course"));
            obj.put("section", course.optString("section", ""));
            obj.put("earnedPoints", earnedPoints);
            obj.put("maxPoints", maxPoints);
            obj.put("gradedCount", gradedCount);
            obj.put("pendingCount", pendingCount);
            obj.put("materialCount", materialCount);
            obj.put("latestMaterialTitle", latestMaterialTitle);
            obj.put("latestMaterialLink", latestMaterialLink);
            obj.put("upcomingDeadlinesCount", upcomingDeadlinesCount);
            obj.put("nextDeadlineTitle", nextDeadlineTitle);
            obj.put("nextDeadlineAt", nextDeadlineAt);
            obj.put("weaknessScore", Math.round(weaknessScore * 100.0) / 100.0);
            obj.put("alternateLink", course.optString("alternateLink", "https://classroom.google.com"));
            result.put(obj);
        }
        return result;
    }

    private static JSONObject safeFetchGoogleApiJson(String urlStr, String accessToken) {
        try {
            return fetchGoogleApiJson(urlStr, accessToken);
        } catch (Exception e) {
            return null;
        }
    }

    private static JSONObject fetchGoogleApiJson(String urlStr, String accessToken) throws Exception {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(CLASSROOM_TIMEOUT_MS);
        conn.setReadTimeout(CLASSROOM_TIMEOUT_MS);
        conn.setRequestProperty("Authorization", "Bearer " + accessToken);

        int code = conn.getResponseCode();
        InputStream stream = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
        StringBuilder sb = new StringBuilder();
        if (stream != null) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
            }
        }
        conn.disconnect();
        JSONObject json = sb.length() > 0 ? new JSONObject(sb.toString()) : new JSONObject();
        if (code < 200 || code >= 300) {
            JSONObject err = json.optJSONObject("error");
            String msg = err != null ? err.optString("message", "Google Classroom error (" + code + ")")
                    : "Google Classroom error (" + code + ")";
            throw new Exception(msg);
        }
        return json;
    }

    private static long parseDueDateUtcMs(JSONObject dueDate, JSONObject dueTime) {
        int year = dueDate.optInt("year", 0);
        int month = dueDate.optInt("month", 0);
        int day = dueDate.optInt("day", 0);
        if (year <= 0 || month <= 0 || day <= 0) return 0L;
        int hours = dueTime != null ? dueTime.optInt("hours", 23) : 23;
        int mins = dueTime != null ? dueTime.optInt("minutes", 59) : 59;
        java.util.Calendar cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
        cal.set(year, month - 1, day, hours, mins, 0);
        cal.set(java.util.Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    private static String formatIsoUtc(long epochMs) {
        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat(
                "yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US);
        fmt.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        return fmt.format(new java.util.Date(epochMs));
    }

    public static void fetchClassroomCourses(Context context, ClassroomCallback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            try {
                DoomLockStore store = new DoomLockStore(appCtx);
                int userId = store.getBackendUserId();
                if (userId <= 0) {
                    postClassroomSuccess(callback, store.getClassroomCourses());
                    return;
                }
                JSONObject resp = request(appCtx, "GET", "/api/classroom/" + userId, null, TIMEOUT_MS);
                if (resp != null && resp.has("courses")) {
                    JSONArray arr = resp.optJSONArray("courses");
                    store.saveClassroomCoursesJson(arr);
                    postClassroomSuccess(callback, parseCourses(arr));
                    return;
                }
                postClassroomSuccess(callback, store.getClassroomCourses());
            } catch (Exception e) {
                postClassroomSuccess(callback, new DoomLockStore(appCtx).getClassroomCourses());
            }
        });
    }

    private static List<Course> parseCourses(JSONArray arr) {
        List<Course> list = new ArrayList<>();
        if (arr == null) return list;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.optJSONObject(i);
            if (obj != null) list.add(Course.fromClassroomJson(obj));
        }
        java.util.Collections.sort(list,
                (a, b) -> Double.compare(b.getWeaknessScore(), a.getWeaknessScore()));
        return list;
    }

    private static void postClassroomSuccess(ClassroomCallback callback, List<Course> courses) {
        if (callback == null) return;
        new Handler(Looper.getMainLooper()).post(() -> callback.onSuccess(courses));
    }

    private static void postClassroomError(ClassroomCallback callback, String message) {
        if (callback == null) return;
        new Handler(Looper.getMainLooper()).post(() -> callback.onError(message));
    }

    private static void saveUserIdIfPresent(Context ctx, JSONObject resp) {
        if (resp == null) return;
        JSONObject user = resp.optJSONObject("user");
        if (user != null && user.has("id")) {
            new DoomLockStore(ctx).setBackendUserId(user.optInt("id", -1));
        }
    }

    private static JSONObject request(Context ctx, String method, String path, JSONObject body)
            throws Exception {
        return request(ctx, method, path, body, TIMEOUT_MS);
    }

    private static JSONObject request(
            Context ctx, String method, String path, JSONObject body, int timeoutMs)
            throws Exception {
        String baseUrl = resolveBaseUrl(ctx).replaceAll("/+$", "");
        URL url = new URL(baseUrl + path);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(timeoutMs);
        conn.setReadTimeout(timeoutMs);
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

        if (body != null) {
            conn.setDoOutput(true);
            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload);
            }
        }

        int code = conn.getResponseCode();
        InputStream stream = code >= 200 && code < 300
                ? conn.getInputStream()
                : conn.getErrorStream();
        if (stream == null) return null;

        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        } finally {
            conn.disconnect();
        }
        return sb.length() > 0 ? new JSONObject(sb.toString()) : null;
    }

    private static String resolveBaseUrl(Context ctx) {
        boolean isEmulator = Build.FINGERPRINT.startsWith("generic")
                || Build.FINGERPRINT.startsWith("unknown")
                || Build.FINGERPRINT.contains("emulator")
                || Build.MODEL.contains("google_sdk")
                || Build.MODEL.contains("Emulator")
                || Build.MODEL.contains("Android SDK built for");
        return isEmulator ? "http://10.0.2.2:3000" : ctx.getString(R.string.api_base_url);
    }
}
