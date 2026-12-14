package com.example.madproject.data;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import com.example.madproject.R;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.lang.ref.WeakReference;

/**
 * Silently refreshes university portal marks (quizzes, exams, assignments) using the
 * persisted WebView CookieManager session without navigating the student to the portal.
 */
public final class PortalSyncManager {

    private static final long SYNC_TIMEOUT_MS = 15000L;

    public interface SyncCallback {
        void onSuccess(int syncedCount);
        void onSessionExpired(long reauthDueAtMs);
        void onError(String message);
    }

    private PortalSyncManager() {
    }

    /**
     * JavaScript snippet that detects login walls and extracts quiz/exam/assignment/course marks
     * from standard university portal HTML tables or gradebook cards.
     */
    public static String extractMarksScript() {
        return "(function() {"
                + "try {"
                + "  var url = window.location.href || '';"
                + "  var pw = document.querySelector('input[type=\"password\"]');"
                + "  var pwVisible = !!(pw && pw.offsetParent !== null);"
                + "  var lowerUrl = url.toLowerCase();"
                + "  var looksLikeLoginUrl = lowerUrl.indexOf('login') !== -1 || lowerUrl.indexOf('signin') !== -1 || lowerUrl.indexOf('sso') !== -1;"
                + "  var items = [];"
                + "  var rows = document.querySelectorAll('table tr, .grade-item, .course-item, [class*=\"grade\"], [class*=\"mark\"], [class*=\"quiz\"], [class*=\"exam\"], [class*=\"assignment\"]');"
                + "  var seen = {};"
                + "  for (var i = 0; i < rows.length; i++) {"
                + "    var el = rows[i];"
                + "    var text = (el.innerText || '').trim();"
                + "    if (!text || text.length < 3 || text.length > 260) continue;"
                + "    var cells = el.querySelectorAll('td, th');"
                + "    var title = '';"
                + "    var scoreText = '';"
                + "    if (cells.length >= 2) {"
                + "      title = (cells[0].innerText || '').trim();"
                + "      for (var c = 1; c < cells.length; c++) {"
                + "        var ct = (cells[c].innerText || '').trim();"
                + "        if (/\\d/.test(ct)) { scoreText = ct; break; }"
                + "      }"
                + "    } else {"
                + "      var lines = text.split(/\\n+/);"
                + "      title = (lines[0] || '').trim();"
                + "      scoreText = lines.slice(1).join(' ').trim();"
                + "    }"
                + "    if (!title || !scoreText) continue;"
                + "    var ratio = scoreText.match(/(\\d+(?:\\.\\d+)?)\\s*\\/\\s*(\\d+(?:\\.\\d+)?)/);"
                + "    var pct = scoreText.match(/(\\d+(?:\\.\\d+)?)\\s*%/);"
                + "    var earned = 0, max = 0;"
                + "    if (ratio) {"
                + "      earned = parseFloat(ratio[1]);"
                + "      max = parseFloat(ratio[2]);"
                + "    } else if (pct) {"
                + "      earned = parseFloat(pct[1]);"
                + "      max = 100;"
                + "    } else {"
                + "      continue;"
                + "    }"
                + "    if (!max || max <= 0) continue;"
                + "    var key = title + '|' + earned + '/' + max;"
                + "    if (seen[key]) continue;"
                + "    seen[key] = true;"
                + "    items.push({"
                + "      courseName: title.substring(0, 80),"
                + "      section: 'University Portal',"
                + "      earnedPoints: earned,"
                + "      maxPoints: max,"
                + "      gradedCount: 1,"
                + "      pendingCount: 0,"
                + "      nextDeadlineTitle: '',"
                + "      nextDeadlineAt: '',"
                + "      alternateLink: url"
                + "    });"
                + "    if (items.length >= 30) break;"
                + "  }"
                + "  var isLoginPage = pwVisible || (looksLikeLoginUrl && items.length === 0);"
                + "  return JSON.stringify({ isLoginPage: isLoginPage, url: url, courses: items });"
                + "} catch (e) {"
                + "  return JSON.stringify({ isLoginPage: false, url: '', courses: [], error: String(e) });"
                + "}"
                + "})();";
    }

    /**
     * Parses the JSON string returned by {@link #extractMarksScript()} (accounting for evaluateJavascript quoting).
     */
    public static JSONObject parseScriptResult(String rawValue) {
        if (rawValue == null || "null".equals(rawValue)) return null;
        try {
            String unquoted = rawValue;
            if (unquoted.startsWith("\"") && unquoted.endsWith("\"")) {
                unquoted = new org.json.JSONTokener(unquoted).nextValue().toString();
            }
            return new JSONObject(unquoted);
        } catch (JSONException ignored) {
            return null;
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    public static void syncInBackground(Activity activity, SyncCallback callback) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        DoomLockStore store = new DoomLockStore(activity);
        if (!store.isPortalConnected() || store.isPortalSessionExpired()) {
            return;
        }

        String portalUrl = store.getPortalUrl(activity.getString(R.string.university_portal_url));
        if (!isSafeHttpUrl(portalUrl)) return;

        ViewGroup root = activity.findViewById(android.R.id.content);
        if (root == null) return;

        WebView webView = new WebView(activity);
        webView.setVisibility(View.INVISIBLE);
        ViewGroup.LayoutParams lp = new ViewGroup.LayoutParams(1, 1);
        root.addView(webView, lp);

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);

        WeakReference<Activity> activityRef = new WeakReference<>(activity);
        Handler handler = new Handler(Looper.getMainLooper());
        final boolean[] finished = {false};

        Runnable cleanup = () -> {
            if (webView.getParent() instanceof ViewGroup) {
                ((ViewGroup) webView.getParent()).removeView(webView);
            }
            webView.destroy();
        };

        Runnable timeoutRunnable = () -> {
            if (finished[0]) return;
            finished[0] = true;
            cleanup.run();
            if (callback != null) callback.onError("Portal sync timed out");
        };
        handler.postDelayed(timeoutRunnable, SYNC_TIMEOUT_MS);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String target = request != null && request.getUrl() != null
                        ? request.getUrl().toString()
                        : "";
                return !isSafeHttpUrl(target);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (finished[0]) return;
                Activity act = activityRef.get();
                if (act == null || act.isFinishing() || act.isDestroyed()) {
                    finished[0] = true;
                    handler.removeCallbacks(timeoutRunnable);
                    cleanup.run();
                    return;
                }

                view.evaluateJavascript(extractMarksScript(), value -> {
                    if (finished[0]) return;
                    finished[0] = true;
                    handler.removeCallbacks(timeoutRunnable);

                    JSONObject parsed = parseScriptResult(value);
                    cleanup.run();

                    if (parsed == null) {
                        if (callback != null) callback.onError("Could not read portal response");
                        return;
                    }

                    if (parsed.optBoolean("isLoginPage", false)) {
                        long dueAt = store.markPortalSessionExpired();
                        if (callback != null) callback.onSessionExpired(dueAt);
                        return;
                    }

                    JSONArray courses = parsed.optJSONArray("courses");
                    if (courses != null && courses.length() > 0) {
                        store.savePortalMarksJson(courses);
                        if (callback != null) callback.onSuccess(courses.length());
                    } else {
                        if (callback != null) callback.onSuccess(0);
                    }
                });
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame() && !finished[0]) {
                    finished[0] = true;
                    handler.removeCallbacks(timeoutRunnable);
                    cleanup.run();
                    if (callback != null) {
                        callback.onError("Portal unreachable");
                    }
                }
            }
        });

        webView.loadUrl(portalUrl);
    }

    public static boolean isSafeHttpUrl(String url) {
        if (url == null) return false;
        String trimmed = url.trim().toLowerCase(java.util.Locale.US);
        return trimmed.startsWith("https://") || trimmed.startsWith("http://");
    }
}
