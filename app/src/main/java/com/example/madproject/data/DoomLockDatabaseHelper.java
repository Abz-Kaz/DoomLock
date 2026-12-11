package com.example.madproject.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.madproject.model.AppLimitItem;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;

/**
 * Always-available on-device SQLite database mirroring DoomLock's PostgreSQL schema.
 * Ensures users can register, sign in, and persist limits, focus sessions, mood check-ins,
 * and daily usage logs anytime—even when the remote backend is offline.
 */
public class DoomLockDatabaseHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "doomlock.db";
    private static final int DB_VERSION = 1;

    private static volatile DoomLockDatabaseHelper instance;

    public static final class UserRecord {
        public final int id;
        public final String name;
        public final String email;

        public UserRecord(int id, String name, String email) {
            this.id = id;
            this.name = name;
            this.email = email;
        }
    }

    public static final class AuthResult {
        public final boolean ok;
        public final UserRecord user;
        public final String error;

        private AuthResult(boolean ok, UserRecord user, String error) {
            this.ok = ok;
            this.user = user;
            this.error = error;
        }

        public static AuthResult success(UserRecord user) {
            return new AuthResult(true, user, null);
        }

        public static AuthResult failure(String error) {
            return new AuthResult(false, null, error);
        }
    }

    public static DoomLockDatabaseHelper getInstance(Context context) {
        if (instance == null) {
            synchronized (DoomLockDatabaseHelper.class) {
                if (instance == null) {
                    instance = new DoomLockDatabaseHelper(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    private DoomLockDatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS users ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "remote_id INTEGER,"
                + "email TEXT UNIQUE NOT NULL,"
                + "name TEXT NOT NULL,"
                + "password_hash TEXT,"
                + "auth_provider TEXT NOT NULL DEFAULT 'local',"
                + "google_sub TEXT,"
                + "daily_goal_minutes INTEGER NOT NULL DEFAULT 240,"
                + "created_at INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE IF NOT EXISTS app_limits ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id INTEGER NOT NULL,"
                + "package_name TEXT NOT NULL,"
                + "app_name TEXT NOT NULL,"
                + "category TEXT,"
                + "daily_limit_minutes INTEGER NOT NULL,"
                + "limit_enabled INTEGER NOT NULL DEFAULT 1,"
                + "blocked_in_focus INTEGER NOT NULL DEFAULT 1,"
                + "updated_at INTEGER NOT NULL,"
                + "UNIQUE(user_id, package_name))");

        db.execSQL("CREATE TABLE IF NOT EXISTS focus_sessions ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id INTEGER NOT NULL,"
                + "duration_minutes INTEGER NOT NULL,"
                + "completed INTEGER NOT NULL DEFAULT 1,"
                + "created_at INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE IF NOT EXISTS mood_checkins ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id INTEGER NOT NULL,"
                + "app_name TEXT,"
                + "mood_label TEXT NOT NULL,"
                + "reason TEXT,"
                + "created_at INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE IF NOT EXISTS daily_usage_logs ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "user_id INTEGER NOT NULL,"
                + "usage_date TEXT NOT NULL,"
                + "package_name TEXT NOT NULL,"
                + "used_minutes INTEGER NOT NULL DEFAULT 0,"
                + "UNIQUE(user_id, usage_date, package_name))");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Future migrations go here
    }

    public synchronized AuthResult registerLocal(String name, String email, String password) {
        if (name == null || name.trim().isEmpty() || email == null || password == null || password.length() < 6) {
            return AuthResult.failure("Name, valid email, and 6+ char password required");
        }
        String cleanEmail = email.trim().toLowerCase(Locale.US);
        SQLiteDatabase db = getWritableDatabase();

        try (Cursor c = db.rawQuery("SELECT id FROM users WHERE email = ?", new String[]{cleanEmail})) {
            if (c.moveToFirst()) {
                return AuthResult.failure("An account with this email already exists. Please sign in.");
            }
        }

        ContentValues cv = new ContentValues();
        cv.put("email", cleanEmail);
        cv.put("name", name.trim());
        cv.put("password_hash", hashPassword(password));
        cv.put("auth_provider", "local");
        cv.put("created_at", System.currentTimeMillis());

        long rowId = db.insert("users", null, cv);
        if (rowId <= 0) {
            return AuthResult.failure("Could not create local account.");
        }
        return AuthResult.success(new UserRecord((int) rowId, name.trim(), cleanEmail));
    }

    public synchronized AuthResult loginLocal(String email, String password) {
        if (email == null || password == null) {
            return AuthResult.failure("Email and password required");
        }
        String cleanEmail = email.trim().toLowerCase(Locale.US);
        SQLiteDatabase db = getReadableDatabase();

        try (Cursor c = db.rawQuery(
                "SELECT id, remote_id, name, email, password_hash FROM users WHERE email = ?",
                new String[]{cleanEmail})) {
            if (!c.moveToFirst()) {
                return AuthResult.failure("No account found for this email. Please create an account first.");
            }
            int id = c.getInt(0);
            int remoteId = c.isNull(1) ? -1 : c.getInt(1);
            String name = c.getString(2);
            String storedEmail = c.getString(3);
            String storedHash = c.getString(4);

            if (storedHash == null || !verifyPassword(password, storedHash)) {
                return AuthResult.failure("Incorrect email or password.");
            }
            int effectiveId = remoteId > 0 ? remoteId : id;
            return AuthResult.success(new UserRecord(effectiveId, name, storedEmail));
        }
    }

    public synchronized UserRecord upsertGoogleUser(String email, String name, String googleSub) {
        String cleanEmail = email == null ? "" : email.trim().toLowerCase(Locale.US);
        String cleanName = (name == null || name.trim().isEmpty()) ? "DoomLock User" : name.trim();
        SQLiteDatabase db = getWritableDatabase();

        try (Cursor c = db.rawQuery("SELECT id, remote_id FROM users WHERE email = ?", new String[]{cleanEmail})) {
            if (c.moveToFirst()) {
                int id = c.getInt(0);
                int remoteId = c.isNull(1) ? -1 : c.getInt(1);
                ContentValues cv = new ContentValues();
                cv.put("name", cleanName);
                cv.put("auth_provider", "google");
                if (googleSub != null) cv.put("google_sub", googleSub);
                db.update("users", cv, "id = ?", new String[]{String.valueOf(id)});
                return new UserRecord(remoteId > 0 ? remoteId : id, cleanName, cleanEmail);
            }
        }

        ContentValues cv = new ContentValues();
        cv.put("email", cleanEmail);
        cv.put("name", cleanName);
        cv.put("auth_provider", "google");
        if (googleSub != null) cv.put("google_sub", googleSub);
        cv.put("created_at", System.currentTimeMillis());
        long rowId = db.insert("users", null, cv);
        return new UserRecord((int) Math.max(1L, rowId), cleanName, cleanEmail);
    }

    public synchronized void mirrorRemoteUser(int remoteId, String name, String email, String provider, String rawPassword) {
        if (email == null || email.trim().isEmpty()) return;
        String cleanEmail = email.trim().toLowerCase(Locale.US);
        String cleanName = (name == null || name.trim().isEmpty()) ? "User" : name.trim();
        SQLiteDatabase db = getWritableDatabase();

        ContentValues cv = new ContentValues();
        cv.put("remote_id", remoteId);
        cv.put("email", cleanEmail);
        cv.put("name", cleanName);
        cv.put("auth_provider", provider == null ? "local" : provider);
        if (rawPassword != null && !rawPassword.isEmpty()) {
            cv.put("password_hash", hashPassword(rawPassword));
        }

        try (Cursor c = db.rawQuery("SELECT id FROM users WHERE email = ?", new String[]{cleanEmail})) {
            if (c.moveToFirst()) {
                db.update("users", cv, "email = ?", new String[]{cleanEmail});
            } else {
                cv.put("created_at", System.currentTimeMillis());
                db.insert("users", null, cv);
            }
        }
    }

    public synchronized void saveAppLimits(int userId, List<AppLimitItem> items) {
        if (userId <= 0 || items == null) return;
        SQLiteDatabase db = getWritableDatabase();
        long now = System.currentTimeMillis();
        db.beginTransaction();
        try {
            for (AppLimitItem item : items) {
                ContentValues cv = new ContentValues();
                cv.put("user_id", userId);
                cv.put("package_name", item.getPackageName());
                cv.put("app_name", item.getAppName());
                cv.put("category", item.getCategory());
                cv.put("daily_limit_minutes", item.getDailyLimitMinutes());
                cv.put("limit_enabled", item.isLimitEnabled() ? 1 : 0);
                cv.put("blocked_in_focus", item.isBlockedInFocus() ? 1 : 0);
                cv.put("updated_at", now);
                db.insertWithOnConflict("app_limits", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public synchronized void logFocusSession(int userId, int durationMinutes, boolean completed) {
        if (userId <= 0) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("user_id", userId);
        cv.put("duration_minutes", durationMinutes);
        cv.put("completed", completed ? 1 : 0);
        cv.put("created_at", System.currentTimeMillis());
        db.insert("focus_sessions", null, cv);
    }

    public synchronized void logMoodCheckIn(int userId, String appName, String moodLabel, String reason) {
        if (userId <= 0 || moodLabel == null) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("user_id", userId);
        cv.put("app_name", appName == null ? "General" : appName);
        cv.put("mood_label", moodLabel);
        cv.put("reason", reason == null ? "" : reason);
        cv.put("created_at", System.currentTimeMillis());
        db.insert("mood_checkins", null, cv);
    }

    private static String hashPassword(String password) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            byte[] digest = sha256(salt, password);
            return toHex(salt) + ":" + toHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to hash password", e);
        }
    }

    private static boolean verifyPassword(String password, String storedHash) {
        if (storedHash == null || !storedHash.contains(":")) return false;
        String[] parts = storedHash.split(":", 2);
        byte[] salt = fromHex(parts[0]);
        byte[] expected = fromHex(parts[1]);
        if (salt == null || expected == null) return false;
        try {
            byte[] actual = sha256(salt, password);
            return MessageDigest.isEqual(actual, expected);
        } catch (Exception e) {
            return false;
        }
    }

    private static byte[] sha256(byte[] salt, String password) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        md.update(salt);
        return md.digest(password.getBytes(StandardCharsets.UTF_8));
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format(Locale.US, "%02x", b));
        }
        return sb.toString();
    }

    private static byte[] fromHex(String hex) {
        if (hex == null || hex.length() % 2 != 0) return null;
        byte[] out = new byte[hex.length() / 2];
        for (int i = 0; i < out.length; i++) {
            int hi = Character.digit(hex.charAt(i * 2), 16);
            int lo = Character.digit(hex.charAt(i * 2 + 1), 16);
            if (hi < 0 || lo < 0) return null;
            out[i] = (byte) ((hi << 4) | lo);
        }
        return out;
    }
}
