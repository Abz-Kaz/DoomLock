package com.example.madproject.ui;

import android.annotation.SuppressLint;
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
import com.example.madproject.data.ClassroomSyncManager;
import com.example.madproject.data.DoomLockStore;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Syncs Google Classroom via an in-app WebView session so university Workspace accounts
 * do not trigger Android's "Set up a work profile" MDM prompt.
 */
public class ClassroomConnectActivity extends AppCompatActivity {

    private DoomLockStore store;
    private WebView webClassroom;
    private ProgressBar progressClassroom;
    private TextView tvClassroomStatus;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean syncCompleted = false;

    private final Runnable checkRunnable = this::checkClassroomPage;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_classroom_connect);

        store = new DoomLockStore(this);
        tvClassroomStatus = findViewById(R.id.tvClassroomStatus);
        progressClassroom = findViewById(R.id.progressClassroom);
        webClassroom = findViewById(R.id.webClassroom);

        setupWebView();
        webClassroom.loadUrl(ClassroomSyncManager.CLASSROOM_URL);

        findViewById(R.id.btnClassroomCancel).setOnClickListener(v -> finish());
        findViewById(R.id.btnClassroomSyncNow).setOnClickListener(v -> checkClassroomPage());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(checkRunnable);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webClassroom, true);

        WebSettings settings = webClassroom.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);

        webClassroom.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String target = request != null && request.getUrl() != null
                        ? request.getUrl().toString()
                        : "";
                return !ClassroomSyncManager.isSafeHttpUrl(target);
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                progressClassroom.setVisibility(View.VISIBLE);
                handler.removeCallbacks(checkRunnable);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progressClassroom.setVisibility(View.GONE);
                CookieManager.getInstance().flush();
                if (!syncCompleted) {
                    handler.removeCallbacks(checkRunnable);
                    handler.postDelayed(checkRunnable, 900L);
                }
            }
        });
    }

    private void checkClassroomPage() {
        if (syncCompleted || isFinishing() || isDestroyed()) return;

        webClassroom.evaluateJavascript(ClassroomSyncManager.extractClassroomScript(), value -> {
            if (syncCompleted || isFinishing() || isDestroyed()) return;
            JSONObject res = ClassroomSyncManager.parseResult(value);
            if (res == null) return;

            String action = res.optString("action", "");
            if ("LOGIN_REQUIRED".equals(action)) {
                tvClassroomStatus.setText("Sign in to your Google Classroom account above");
            } else if ("WAITING".equals(action)) {
                tvClassroomStatus.setText("Loading your classes...");
                handler.removeCallbacks(checkRunnable);
                handler.postDelayed(checkRunnable, 1200L);
            } else if ("DONE".equals(action)) {
                JSONArray courses = res.optJSONArray("courses");
                if (courses != null && courses.length() > 0) {
                    syncCompleted = true;
                    CookieManager.getInstance().flush();
                    store.saveClassroomCoursesJson(courses);
                    Toast.makeText(this,
                            "Synced " + courses.length() + " Google Classroom courses",
                            Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);
                    finish();
                }
            }
        });
    }
}
