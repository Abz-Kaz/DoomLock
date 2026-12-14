package com.example.madproject.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.Locale;

/**
 * Extracts active Google Classroom courses from an in-app WebView session
 * without adding a Workspace account to Android AccountManager (avoiding Work Profile prompts).
 */
public final class ClassroomSyncManager {

    public static final String CLASSROOM_URL = "https://classroom.google.com";

    private ClassroomSyncManager() {
    }

    public static String extractClassroomScript() {
        return "(function() {"
                + "try {"
                + "  var url = window.location.href || '';"
                + "  var lower = url.toLowerCase();"
                + "  var pw = document.querySelector('input[type=\"password\"], input[type=\"email\"]');"
                + "  if (lower.indexOf('accounts.google.com') !== -1 || (pw && pw.offsetParent !== null)) {"
                + "    return JSON.stringify({ action: 'LOGIN_REQUIRED', url: url });"
                + "  }"
                + "  function norm(s) { return (s || '').replace(/\\s+/g, ' ').trim(); }"
                + "  var seen = {};"
                + "  var courses = [];"
                + "  var links = document.querySelectorAll('a[href*=\"/c/\"]');"
                + "  for (var i = 0; i < links.length; i++) {"
                + "    var a = links[i];"
                + "    var href = a.href || '';"
                + "    if (href.indexOf('/c/') === -1) continue;"
                + "    var m = href.match(/\\/c\\/([^/?#]+)/);"
                + "    var cid = m ? m[1] : href;"
                + "    var title = norm(a.innerText || a.textContent || a.getAttribute('aria-label') || '');"
                + "    if (!title || title.length < 2 || /^(class|open|view|settings)$/i.test(title)) continue;"
                + "    if (seen[cid]) continue;"
                + "    seen[cid] = true;"
                + "    var lines = title.split(/\\n+/);"
                + "    var courseName = norm(lines[0]);"
                + "    var section = lines.length > 1 ? norm(lines[1]) : 'Google Classroom';"
                + "    courses.push({"
                + "      courseName: courseName.substring(0, 80),"
                + "      section: section,"
                + "      earnedPoints: 0,"
                + "      maxPoints: 0,"
                + "      gradedCount: 0,"
                + "      pendingCount: 0,"
                + "      weaknessScore: 30,"
                + "      nextDeadlineTitle: '',"
                + "      nextDeadlineAt: '',"
                + "      alternateLink: href"
                + "    });"
                + "    if (courses.length >= 13) break;"
                + "  }"
                + "  if (courses.length > 0) {"
                + "    return JSON.stringify({ action: 'DONE', courses: courses });"
                + "  }"
                + "  return JSON.stringify({ action: 'WAITING', url: url });"
                + "} catch (e) {"
                + "  return JSON.stringify({ action: 'ERROR', error: String(e) });"
                + "}"
                + "})();";
    }

    public static JSONObject parseResult(String rawValue) {
        if (rawValue == null || "null".equals(rawValue)) return null;
        try {
            String unquoted = rawValue;
            if (unquoted.startsWith("\"") && unquoted.endsWith("\"")) {
                unquoted = new JSONTokener(unquoted).nextValue().toString();
            }
            return new JSONObject(unquoted);
        } catch (JSONException ignored) {
            return null;
        }
    }

    public static boolean isSafeHttpUrl(String url) {
        if (url == null) return false;
        String trimmed = url.trim().toLowerCase(Locale.US);
        return trimmed.startsWith("https://") || trimmed.startsWith("http://");
    }
}
