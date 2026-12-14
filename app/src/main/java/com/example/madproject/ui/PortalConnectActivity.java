package com.example.madproject.ui;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.madproject.R;
import com.example.madproject.data.DoomLockStore;
import com.example.madproject.data.PortalSyncManager;
import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Opens https://portals.au.edu.pk/students/ directly for one-time sign-in (or Friday re-auth),
 * automatically navigates to Marks Report on the left, scans every course's examination types,
 * and saves 0%-100% subject averages.
 */
public class PortalConnectActivity extends AppCompatActivity {

    public static final String EXTRA_LAUNCH_MAIN = "extra_launch_main";
    private static final long STEP_POLL_DELAY_MS = 1300L;

    private DoomLockStore store;
    private WebView webPortal;
    private ProgressBar progressPortal;
    private TextView tvPortalStatus;
    private boolean launchMainAfter;
    private boolean isFridayReauth;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<String, JSONObject> collectedCourses = new LinkedHashMap<>();
    private int courseIndex = 0;
    private boolean syncCompleted = false;
    private String portalUrl;

    private final Runnable stepRunnable = this::runAutomationStep;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_portal_connect);

        store = new DoomLockStore(this);
        launchMainAfter = getIntent().getBooleanExtra(EXTRA_LAUNCH_MAIN, true);
        isFridayReauth = store.isPortalSetupDone() && store.isPortalSessionExpired();
        portalUrl = store.getPortalUrl(getString(R.string.university_portal_url));

        TextView tvTitle = findViewById(R.id.tvPortalTitle);
        TextView tvSubtitle = findViewById(R.id.tvPortalSubtitle);
        tvPortalStatus = findViewById(R.id.tvPortalStatus);
        MaterialButton btnSkip = findViewById(R.id.btnPortalSkip);
        MaterialButton btnDone = findViewById(R.id.btnPortalDone);
        progressPortal = findViewById(R.id.progressPortal);
        webPortal = findViewById(R.id.webPortal);

        if (isFridayReauth) {
            tvTitle.setText("Friday Portal Check-In");
            tvSubtitle.setText("Your portal session expired. Sign in once to resume automatic Marks Report monitoring.");
            btnSkip.setText("Remind next Friday");
        }

        setupWebView();
        if (PortalSyncManager.isSafeHttpUrl(portalUrl)) {
            webPortal.loadUrl(portalUrl);
        }

        btnDone.setOnClickListener(v -> {
            courseIndex = 0;
            collectedCourses.clear();
            tvPortalStatus.setText("Checking Marks Report...");
            runAutomationStep();
        });

        btnSkip.setOnClickListener(v -> {
            if (isFridayReauth) {
                store.deferPortalReauthToNextFriday();
            } else {
                store.markPortalSkipped();
            }
            proceedNext();
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(stepRunnable);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webPortal, true);

        WebSettings settings = webPortal.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);

        webPortal.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String target = request != null && request.getUrl() != null
                        ? request.getUrl().toString()
                        : "";
                return !PortalSyncManager.isSafeHttpUrl(target);
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                progressPortal.setVisibility(View.VISIBLE);
                handler.removeCallbacks(stepRunnable);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progressPortal.setVisibility(View.GONE);
                CookieManager.getInstance().flush();
                if (!syncCompleted) {
                    handler.removeCallbacks(stepRunnable);
                    handler.postDelayed(stepRunnable, 700L);
                }
            }
        });
    }

    private void runAutomationStep() {
        if (syncCompleted || isFinishing() || isDestroyed()) return;

        webPortal.evaluateJavascript(PortalSyncManager.stepMarksSyncScript(courseIndex), value -> {
            if (syncCompleted || isFinishing() || isDestroyed()) return;
            JSONObject res = PortalSyncManager.parseScriptResult(value);
            if (res == null) return;

            String action = res.optString("action", "");
            JSONObject extracted = res.optJSONObject("extractedCourse");
            if (extracted != null && collectedCourses.size() < PortalSyncManager.MAX_PORTAL_COURSES) {
                collectedCourses.put(extracted.optString("courseName"), extracted);
            }

            if ("LOGIN_REQUIRED".equals(action)) {
                tvPortalStatus.setText("Sign in above — DoomLock will open Marks Report automatically");
            } else if ("NAVIGATING_TO_MARKS".equals(action)) {
                tvPortalStatus.setText("Opening Marks Report...");
                progressPortal.setVisibility(View.VISIBLE);
                handler.removeCallbacks(stepRunnable);
                handler.postDelayed(stepRunnable, STEP_POLL_DELAY_MS);
            } else if ("WAITING_FOR_MARKS_PAGE".equals(action)) {
                tvPortalStatus.setText("Finding Marks Report...");
                progressPortal.setVisibility(View.VISIBLE);
                handler.removeCallbacks(stepRunnable);
                handler.postDelayed(stepRunnable, STEP_POLL_DELAY_MS);
            } else if ("SCANNING_COURSE".equals(action)) {
                int total = res.optInt("totalCourses", 1);
                int nextIdx = res.optInt("nextIndex", courseIndex + 1);
                String nextName = res.optString("nextCourseName", "Course");
                courseIndex = nextIdx;
                tvPortalStatus.setText("Scanning " + nextName + " (" + nextIdx + "/" + total + ")...");
                progressPortal.setVisibility(View.VISIBLE);
                handler.removeCallbacks(stepRunnable);
                handler.postDelayed(stepRunnable, STEP_POLL_DELAY_MS);
            } else if ("DONE".equals(action) || "DONE_ALL".equals(action)) {
                JSONArray all = res.optJSONArray("courses");
                if (all != null) {
                    for (int i = 0; i < all.length() && collectedCourses.size() < PortalSyncManager.MAX_PORTAL_COURSES; i++) {
                        JSONObject obj = all.optJSONObject(i);
                        if (obj != null) collectedCourses.put(obj.optString("courseName"), obj);
                    }
                }
                finishWithSyncedMarks();
            }
        });
    }

    private void finishWithSyncedMarks() {
        syncCompleted = true;
        progressPortal.setVisibility(View.GONE);
        CookieManager.getInstance().flush();

        JSONArray arr = new JSONArray(collectedCourses.values());
        if (arr.length() > 0) {
            store.savePortalMarksJson(arr);
        }
        store.markPortalConnected(portalUrl);

        Toast.makeText(this,
                arr.length() > 0
                        ? "Synced " + arr.length() + " subjects from Marks Report"
                        : "Portal connected · Monitoring Marks Report in background",
                Toast.LENGTH_SHORT).show();
        proceedNext();
    }

    private void proceedNext() {
        if (launchMainAfter) {
            startActivity(new Intent(this, MainActivity.class));
        }
        finish();
    }
}
