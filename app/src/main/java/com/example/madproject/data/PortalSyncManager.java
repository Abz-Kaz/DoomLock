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
import org.json.JSONTokener;

import java.lang.ref.WeakReference;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Automates navigation to the university portal's Marks Report section, iterates through
 * up to 13 subjects and all examination types, computes 0%-100% subject averages, and syncs
 * silently in the background using persisted WebView cookies.
 */
public final class PortalSyncManager {

    public static final int MAX_PORTAL_COURSES = 13;
    private static final long SYNC_TIMEOUT_MS = 60000L;
    private static final long STEP_POLL_DELAY_MS = 1400L;

    public interface SyncCallback {
        void onSuccess(int syncedCount);
        void onSessionExpired(long reauthDueAtMs);
        void onError(String message);
    }

    private PortalSyncManager() {
    }

    /**
     * Multi-step JS driver:
     * 1) Detects login screen (LOGIN_REQUIRED).
     * 2) Checks headings/URL (NOT sidebar text) to see if we are on Marks Report. If not,
     *    finds "Marks Report" in the left menu (including collapsed mobile menus & iframes) and clicks it.
     * 3) Selects the course dropdown (preferring id/name matching course/subject, or largest option list)
     *    and iterates up to MAX_PORTAL_COURSES (13) subjects, summing Obtained & Total marks across all
     *    examination types for each subject.
     */
    public static String stepMarksSyncScript(int courseIndex) {
        return "(function() {"
                + "try {"
                + "  var MAX_COURSES = " + MAX_PORTAL_COURSES + ";"
                + "  var docs = [document];"
                + "  var iframes = document.querySelectorAll('iframe');"
                + "  for (var f = 0; f < iframes.length; f++) {"
                + "    try { if (iframes[f].contentDocument) docs.push(iframes[f].contentDocument); } catch (e) {}"
                + "  }"
                + "  function qAll(sel) {"
                + "    var out = [];"
                + "    for (var d = 0; d < docs.length; d++) {"
                + "      var list = docs[d].querySelectorAll(sel);"
                + "      for (var i = 0; i < list.length; i++) out.push(list[i]);"
                + "    }"
                + "    return out;"
                + "  }"
                + "  var url = window.location.href || '';"
                + "  var pws = qAll('input[type=\"password\"]');"
                + "  for (var p = 0; p < pws.length; p++) {"
                + "    if (pws[p].offsetParent !== null) {"
                + "      return JSON.stringify({ action: 'LOGIN_REQUIRED', url: url });"
                + "    }"
                + "  }"
                + "  function norm(s) { return (s || '').replace(/\\s+/g, ' ').trim(); }"
                + "  function txtOf(el) { return norm(el ? (el.innerText || el.textContent || '') : ''); }"
                + "  function num(s) {"
                + "    var m = (s || '').replace(/,/g, '').match(/-?\\d+(?:\\.\\d+)?/);"
                + "    return m ? parseFloat(m[0]) : NaN;"
                + "  }"
                + "  function extractCurrentCourseMarks(fallbackName) {"
                + "    var tables = qAll('table');"
                + "    var obtainedSum = 0, totalSum = 0, examTypes = 0;"
                + "    for (var t = 0; t < tables.length; t++) {"
                + "      var rows = tables[t].querySelectorAll('tr');"
                + "      if (rows.length < 2) continue;"
                + "      var obtIdx = -1, totIdx = -1, nameIdx = 0;"
                + "      var headerCells = rows[0].querySelectorAll('th, td');"
                + "      for (var h = 0; h < headerCells.length; h++) {"
                + "        var ht = txtOf(headerCells[h]).toLowerCase();"
                + "        if (ht.indexOf('obtain') !== -1 || ht === 'obt' || ht.indexOf('obt.') !== -1 || ht.indexOf('scored') !== -1) obtIdx = h;"
                + "        else if (ht.indexOf('total') !== -1 || ht.indexOf('max') !== -1 || ht.indexOf('full') !== -1) totIdx = h;"
                + "        else if (ht.indexOf('exam') !== -1 || ht.indexOf('type') !== -1 || ht.indexOf('assess') !== -1 || ht.indexOf('title') !== -1) nameIdx = h;"
                + "      }"
                + "      if (obtIdx === -1 && totIdx === -1) continue;"
                + "      var tableObt = 0, tableTot = 0, tableRows = 0;"
                + "      var summaryObt = NaN, summaryTot = NaN;"
                + "      for (var r = 1; r < rows.length; r++) {"
                + "        var cells = rows[r].querySelectorAll('td, th');"
                + "        if (cells.length <= Math.max(obtIdx, totIdx)) continue;"
                + "        var label = txtOf(cells[nameIdx]).toLowerCase();"
                + "        var o = obtIdx >= 0 ? num(txtOf(cells[obtIdx])) : NaN;"
                + "        var tot = totIdx >= 0 ? num(txtOf(cells[totIdx])) : NaN;"
                + "        if (isNaN(o) || isNaN(tot) || tot <= 0) continue;"
                + "        if (/^(grand\\s*)?total$|^overall$|^sum$/.test(label)) {"
                + "          summaryObt = o; summaryTot = tot;"
                + "        } else {"
                + "          tableObt += o; tableTot += tot; tableRows++;"
                + "        }"
                + "      }"
                + "      if (tableRows > 0 && tableTot > 0) {"
                + "        obtainedSum += tableObt; totalSum += tableTot; examTypes += tableRows;"
                + "      } else if (!isNaN(summaryObt) && !isNaN(summaryTot) && summaryTot > 0) {"
                + "        obtainedSum += summaryObt; totalSum += summaryTot; examTypes += 1;"
                + "      }"
                + "    }"
                + "    if (totalSum <= 0) {"
                + "      return {"
                + "        courseName: fallbackName || 'Subject',"
                + "        section: '0% · No marks posted yet',"
                + "        earnedPoints: 0,"
                + "        maxPoints: 0,"
                + "        gradedCount: 0,"
                + "        pendingCount: 0,"
                + "        weaknessScore: 50,"
                + "        nextDeadlineTitle: '',"
                + "        nextDeadlineAt: '',"
                + "        alternateLink: url"
                + "      };"
                + "    }"
                + "    var pct = Math.max(0, Math.min(100, Math.round((obtainedSum / totalSum) * 1000) / 10));"
                + "    return {"
                + "      courseName: fallbackName || 'Subject',"
                + "      section: pct + '% · ' + examTypes + ' exam types (' + Math.round(obtainedSum * 10) / 10 + '/' + Math.round(totalSum * 10) / 10 + ')',"
                + "      earnedPoints: obtainedSum,"
                + "      maxPoints: totalSum,"
                + "      gradedCount: examTypes,"
                + "      pendingCount: 0,"
                + "      weaknessScore: Math.round((100 - pct) * 10) / 10,"
                + "      nextDeadlineTitle: '',"
                + "      nextDeadlineAt: '',"
                + "      alternateLink: url"
                + "    };"
                + "  }"
                + "  var lowerUrl = url.toLowerCase();"
                + "  var headings = qAll('h1, h2, h3, h4, .page-title, .content-header, .breadcrumb');"
                + "  var headingHasMarks = false;"
                + "  for (var hd = 0; hd < headings.length; hd++) {"
                + "    var hTxt = txtOf(headings[hd]).toLowerCase();"
                + "    if (hTxt.indexOf('marks report') !== -1 || hTxt.indexOf('mark report') !== -1 || hTxt.indexOf('exam marks') !== -1) {"
                + "      headingHasMarks = true; break;"
                + "    }"
                + "  }"
                + "  var onMarksPage = lowerUrl.indexOf('mark') !== -1 || lowerUrl.indexOf('result') !== -1 || headingHasMarks;"
                + "  if (!onMarksPage) {"
                + "    var links = qAll('a, button, li, span');"
                + "    var target = null;"
                + "    for (var i = 0; i < links.length; i++) {"
                + "      var t = txtOf(links[i]);"
                + "      var href = (links[i].getAttribute && links[i].getAttribute('href')) ? links[i].getAttribute('href').toLowerCase() : '';"
                + "      if (/^marks\\s*report$/i.test(t) || /marks\\s*report/i.test(t) || href.indexOf('mark') !== -1) { target = links[i]; break; }"
                + "    }"
                + "    if (!target) {"
                + "      for (var j = 0; j < links.length; j++) {"
                + "        var t2 = txtOf(links[j]);"
                + "        if (/^marks$/i.test(t2)) { target = links[j]; break; }"
                + "      }"
                + "    }"
                + "    if (target) {"
                + "      var clickable = target.closest ? (target.closest('a, button') || target) : target;"
                + "      var navHref = clickable.getAttribute ? (clickable.getAttribute('href') || '') : '';"
                + "      clickable.click();"
                + "      if (navHref && navHref !== '#' && navHref.indexOf('javascript:') !== 0 && clickable.tagName === 'A') {"
                + "        window.location.href = clickable.href;"
                + "      }"
                + "      return JSON.stringify({ action: 'NAVIGATING_TO_MARKS', url: url });"
                + "    }"
                + "    var toggle = document.querySelector('[data-toggle=\"push-menu\"], [data-widget=\"pushmenu\"], .sidebar-toggle, .navbar-toggler, button[aria-label*=\"menu\" i]');"
                + "    if (toggle) { toggle.click(); }"
                + "    return JSON.stringify({ action: 'WAITING_FOR_MARKS_PAGE', url: url });"
                + "  }"
                + "  var selects = qAll('select');"
                + "  var courseSelect = null, courseOptions = [], bestScore = -1;"
                + "  for (var s = 0; s < selects.length; s++) {"
                + "    var opts = selects[s].options;"
                + "    var validOpts = [];"
                + "    for (var o = 0; o < opts.length; o++) {"
                + "      var txt = norm(opts[o].text);"
                + "      var val = (opts[o].value || '').trim();"
                + "      if (!txt || !val || /^(-+|select|choose|all)/i.test(txt)) continue;"
                + "      validOpts.push({ index: o, value: val, text: txt });"
                + "      if (validOpts.length >= MAX_COURSES) break;"
                + "    }"
                + "    if (validOpts.length === 0) continue;"
                + "    var selAttr = ((selects[s].id || '') + ' ' + (selects[s].name || '') + ' ' + (selects[s].className || '')).toLowerCase();"
                + "    var score = validOpts.length;"
                + "    if (/course|subject|class/.test(selAttr)) score += 100;"
                + "    if (/semester|session|term|year/.test(selAttr)) score -= 50;"
                + "    if (score > bestScore) {"
                + "      bestScore = score; courseSelect = selects[s]; courseOptions = validOpts;"
                + "    }"
                + "  }"
                + "  if (courseSelect && courseOptions.length > 0) {"
                + "    var selectedOpt = courseSelect.options[courseSelect.selectedIndex];"
                + "    var currentName = selectedOpt ? norm(selectedOpt.text) : '';"
                + "    var extracted = (currentName && !/^(-+|select|choose)/i.test(currentName)) ? extractCurrentCourseMarks(currentName) : null;"
                + "    if (" + courseIndex + " < courseOptions.length) {"
                + "      var nextOpt = courseOptions[" + courseIndex + "];"
                + "      courseSelect.selectedIndex = nextOpt.index;"
                + "      courseSelect.value = nextOpt.value;"
                + "      courseSelect.dispatchEvent(new Event('change', { bubbles: true }));"
                + "      var btns = qAll('input[type=\"submit\"], button[type=\"submit\"], button');"
                + "      for (var b = 0; b < btns.length; b++) {"
                + "        var bt = norm(btns[b].value || btns[b].innerText || btns[b].textContent);"
                + "        if (/^(show|view|search|get|load|submit)/i.test(bt)) { btns[b].click(); break; }"
                + "      }"
                + "      return JSON.stringify({"
                + "        action: 'SCANNING_COURSE',"
                + "        totalCourses: courseOptions.length,"
                + "        nextIndex: " + (courseIndex + 1) + ","
                + "        nextCourseName: nextOpt.text,"
                + "        extractedCourse: extracted"
                + "      });"
                + "    }"
                + "    return JSON.stringify({ action: 'DONE', totalCourses: courseOptions.length, extractedCourse: extracted });"
                + "  }"
                + "  var courseLinks = [];"
                + "  var candidates = qAll('.course-card, .subject-card, a[href*=\"mark\" i], a[href*=\"course\" i], button[data-course]');"
                + "  for (var k = 0; k < candidates.length; k++) {"
                + "    var cTxt = txtOf(candidates[k]);"
                + "    if (cTxt.length >= 3 && cTxt.length <= 90 && !/marks\\s*report/i.test(cTxt)) {"
                + "      courseLinks.push({ el: candidates[k], name: cTxt });"
                + "      if (courseLinks.length >= MAX_COURSES) break;"
                + "    }"
                + "  }"
                + "  if (courseLinks.length > 0 && " + courseIndex + " <= courseLinks.length) {"
                + "    var ext2 = " + courseIndex + " > 0 ? extractCurrentCourseMarks(courseLinks[" + Math.max(0, courseIndex - 1) + "].name) : null;"
                + "    if (" + courseIndex + " < courseLinks.length) {"
                + "      var item = courseLinks[" + courseIndex + "];"
                + "      item.el.click();"
                + "      return JSON.stringify({ action: 'SCANNING_COURSE', totalCourses: courseLinks.length, nextIndex: " + (courseIndex + 1) + ", nextCourseName: item.name, extractedCourse: ext2 });"
                + "    }"
                + "    return JSON.stringify({ action: 'DONE', totalCourses: courseLinks.length, extractedCourse: ext2 });"
                + "  }"
                + "  var single = extractCurrentCourseMarks('University Portal Marks');"
                + "  if (single && single.maxPoints > 0) {"
                + "    return JSON.stringify({ action: 'DONE_ALL', courses: [single] });"
                + "  }"
                + "  return JSON.stringify({ action: 'WAITING_FOR_MARKS_PAGE', url: url });"
                + "} catch (e) {"
                + "  return JSON.stringify({ action: 'ERROR', error: String(e) });"
                + "}"
                + "})();";
    }

    public static JSONObject parseScriptResult(String rawValue) {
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
        root.addView(webView, new ViewGroup.LayoutParams(1, 1));

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);

        WeakReference<Activity> activityRef = new WeakReference<>(activity);
        Handler handler = new Handler(Looper.getMainLooper());
        final boolean[] finished = {false};
        final int[] courseIndex = {0};
        final int[] waitingRetries = {0};
        final Map<String, JSONObject> collectedCourses = new LinkedHashMap<>();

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
            if (!collectedCourses.isEmpty()) {
                JSONArray arr = new JSONArray(collectedCourses.values());
                store.savePortalMarksJson(arr);
                if (callback != null) callback.onSuccess(arr.length());
            } else if (callback != null) {
                callback.onError("Portal sync timed out");
            }
        };
        handler.postDelayed(timeoutRunnable, SYNC_TIMEOUT_MS);

        final Runnable[] runStep = new Runnable[1];
        runStep[0] = () -> {
            if (finished[0]) return;
            Activity act = activityRef.get();
            if (act == null || act.isFinishing() || act.isDestroyed()) {
                finished[0] = true;
                handler.removeCallbacks(timeoutRunnable);
                cleanup.run();
                return;
            }

            webView.evaluateJavascript(stepMarksSyncScript(courseIndex[0]), value -> {
                if (finished[0]) return;
                JSONObject res = parseScriptResult(value);
                if (res == null) {
                    finished[0] = true;
                    handler.removeCallbacks(timeoutRunnable);
                    cleanup.run();
                    if (callback != null) callback.onError("Could not read portal response");
                    return;
                }

                String action = res.optString("action", "");
                JSONObject extracted = res.optJSONObject("extractedCourse");
                if (extracted != null && collectedCourses.size() < MAX_PORTAL_COURSES) {
                    collectedCourses.put(extracted.optString("courseName"), extracted);
                }

                if ("LOGIN_REQUIRED".equals(action)) {
                    finished[0] = true;
                    handler.removeCallbacks(timeoutRunnable);
                    cleanup.run();
                    long dueAt = store.markPortalSessionExpired();
                    if (callback != null) callback.onSessionExpired(dueAt);
                } else if ("NAVIGATING_TO_MARKS".equals(action)) {
                    handler.removeCallbacks(runStep[0]);
                    handler.postDelayed(runStep[0], STEP_POLL_DELAY_MS);
                } else if ("WAITING_FOR_MARKS_PAGE".equals(action)) {
                    waitingRetries[0]++;
                    if (waitingRetries[0] <= 5) {
                        handler.removeCallbacks(runStep[0]);
                        handler.postDelayed(runStep[0], STEP_POLL_DELAY_MS);
                    } else {
                        finished[0] = true;
                        handler.removeCallbacks(timeoutRunnable);
                        cleanup.run();
                        if (callback != null) callback.onError("Marks Report page not found");
                    }
                } else if ("SCANNING_COURSE".equals(action)) {
                    courseIndex[0] = res.optInt("nextIndex", courseIndex[0] + 1);
                    handler.removeCallbacks(runStep[0]);
                    handler.postDelayed(runStep[0], STEP_POLL_DELAY_MS);
                } else if ("DONE".equals(action) || "DONE_ALL".equals(action)) {
                    JSONArray all = res.optJSONArray("courses");
                    if (all != null) {
                        for (int i = 0; i < all.length() && collectedCourses.size() < MAX_PORTAL_COURSES; i++) {
                            JSONObject obj = all.optJSONObject(i);
                            if (obj != null) collectedCourses.put(obj.optString("courseName"), obj);
                        }
                    }
                    finished[0] = true;
                    handler.removeCallbacks(timeoutRunnable);
                    cleanup.run();
                    JSONArray arr = new JSONArray(collectedCourses.values());
                    if (arr.length() > 0) {
                        store.savePortalMarksJson(arr);
                    }
                    if (callback != null) callback.onSuccess(arr.length());
                } else {
                    finished[0] = true;
                    handler.removeCallbacks(timeoutRunnable);
                    cleanup.run();
                    if (callback != null) callback.onError(res.optString("error", "Sync stopped"));
                }
            });
        };

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String target = request != null && request.getUrl() != null
                        ? request.getUrl().toString()
                        : "";
                return !isSafeHttpUrl(target);
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                handler.removeCallbacks(runStep[0]);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (finished[0]) return;
                handler.removeCallbacks(runStep[0]);
                handler.postDelayed(runStep[0], 700L);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame() && !finished[0]) {
                    finished[0] = true;
                    handler.removeCallbacks(timeoutRunnable);
                    cleanup.run();
                    if (callback != null) callback.onError("Portal unreachable");
                }
            }
        });

        webView.loadUrl(portalUrl);
    }
}
