package com.example.madproject.service;

import android.accessibilityservice.AccessibilityService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.accessibility.AccessibilityEvent;

import com.example.madproject.data.DoomLockStore;
import com.example.madproject.model.AppLimitItem;
import com.example.madproject.ui.BlockerActivity;
import com.example.madproject.util.UsageHelper;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Monitors foreground app transitions and redirects restricted apps to BlockerActivity
 * when a Focus Session is active or an app's daily limit has been reached.
 */
public class DoomLockAccessibilityService extends AccessibilityService {

    private static final long REDIRECT_COOLDOWN_MS = 2500L;

    private DoomLockStore store;
    private String lastRedirectPkg = "";
    private long lastRedirectAt = 0L;

    @Override
    public void onCreate() {
        super.onCreate();
        store = new DoomLockStore(this);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return;
        }
        CharSequence pkgSeq = event.getPackageName();
        if (pkgSeq == null) return;
        String pkg = pkgSeq.toString();

        if (pkg.equals(getPackageName()) || pkg.equals("com.android.systemui")) {
            return;
        }
        if (store == null) {
            store = new DoomLockStore(this);
        }
        if (!store.isMonitoringEnabled()) {
            return;
        }

        List<AppLimitItem> tracked = store.getAppLimits();
        AppLimitItem matched = null;
        for (AppLimitItem item : tracked) {
            if (pkg.equals(item.getPackageName())) {
                matched = item;
                break;
            }
        }
        if (matched == null) return;

        boolean focusActive = store.isFocusSessionActive();
        if (focusActive && matched.isBlockedInFocus()) {
            redirectToBlocker(pkg, matched.getAppName(),
                    matched.getAppName() + " is paused during your active Focus session.",
                    false);
            return;
        }

        if (matched.isLimitEnabled() && UsageHelper.hasUsageAccess(this)) {
            Map<String, Integer> usageMap = UsageHelper.getTrackedMinutesToday(
                    this, Collections.singletonList(pkg));
            Integer usedMins = usageMap.get(pkg);
            if (usedMins != null && usedMins >= matched.getDailyLimitMinutes()) {
                redirectToBlocker(pkg, matched.getAppName(),
                        matched.getAppName() + " reached your " + matched.getDailyLimitMinutes()
                                + " min daily limit (" + usedMins + " min used today).",
                        true);
            }
        }
    }

    private void redirectToBlocker(String pkg, String appName, String reason, boolean limitReached) {
        long now = System.currentTimeMillis();
        if (pkg.equals(lastRedirectPkg) && (now - lastRedirectAt) < REDIRECT_COOLDOWN_MS) {
            return;
        }
        lastRedirectPkg = pkg;
        lastRedirectAt = now;

        Intent intent = new Intent(this, BlockerActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra(BlockerActivity.EXTRA_BLOCKED_APP, appName);
        intent.putExtra(BlockerActivity.EXTRA_BLOCK_REASON, reason);
        intent.putExtra(BlockerActivity.EXTRA_LIMIT_REACHED, limitReached);
        startActivity(intent);
    }

    @Override
    public void onInterrupt() {
        // No ongoing state to release
    }

    public static boolean isServiceEnabled(Context context) {
        String enabled = Settings.Secure.getString(
                context.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (TextUtils.isEmpty(enabled)) return false;

        ComponentName expected = new ComponentName(context, DoomLockAccessibilityService.class);
        String flat = expected.flattenToString();
        String shortFlat = expected.flattenToShortString();
        for (String entry : enabled.split(":")) {
            if (entry.equalsIgnoreCase(flat) || entry.equalsIgnoreCase(shortFlat)) {
                return true;
            }
        }
        return false;
    }
}
