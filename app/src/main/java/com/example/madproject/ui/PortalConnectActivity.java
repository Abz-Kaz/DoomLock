package com.example.madproject.ui;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.webkit.CookieManager;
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
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * One-time university portal login screen (and closest-Friday re-auth when session expires).
 * Captures the WebView session cookies so DoomLock can monitor marks silently in the background.
 */
public class PortalConnectActivity extends AppCompatActivity {

    public static final String EXTRA_LAUNCH_MAIN = "extra_launch_main";

    private DoomLockStore store;
    private WebView webPortal;
    private ProgressBar progressPortal;
    private TextInputEditText etPortalUrl;
    private boolean launchMainAfter;
    private boolean isFridayReauth;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_portal_connect);

        store = new DoomLockStore(this);
        launchMainAfter = getIntent().getBooleanExtra(EXTRA_LAUNCH_MAIN, true);
        isFridayReauth = store.isPortalSetupDone() && store.isPortalSessionExpired();

        TextView tvTitle = findViewById(R.id.tvPortalTitle);
        TextView tvSubtitle = findViewById(R.id.tvPortalSubtitle);
        MaterialButton btnSkip = findViewById(R.id.btnPortalSkip);
        MaterialButton btnDone = findViewById(R.id.btnPortalDone);
        MaterialButton btnLoad = findViewById(R.id.btnLoadPortal);
        etPortalUrl = findViewById(R.id.etPortalUrl);
        progressPortal = findViewById(R.id.progressPortal);
        webPortal = findViewById(R.id.webPortal);

        if (isFridayReauth) {
            tvTitle.setText("Friday Portal Check-In");
            tvSubtitle.setText("Your university portal session expired. Sign in once to resume background marks monitoring.");
            btnSkip.setText("Remind next Friday");
        }

        String initialUrl = store.getPortalUrl(getString(R.string.university_portal_url));
        etPortalUrl.setText(initialUrl);

        setupWebView();
        webPortal.loadUrl(initialUrl);

        btnLoad.setOnClickListener(v -> {
            String url = getEnteredUrl();
            if (!url.isEmpty()) {
                webPortal.loadUrl(url);
            }
        });

        btnDone.setOnClickListener(v -> verifyAndComplete());

        btnSkip.setOnClickListener(v -> {
            if (isFridayReauth) {
                store.deferPortalReauthToNextFriday();
            } else {
                store.markPortalSkipped();
            }
            proceedNext();
        });
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webPortal, true);

        WebSettings settings = webPortal.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);

        webPortal.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, android.webkit.WebResourceRequest request) {
                String target = request != null && request.getUrl() != null
                        ? request.getUrl().toString()
                        : "";
                return !PortalSyncManager.isSafeHttpUrl(target);
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                progressPortal.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progressPortal.setVisibility(View.GONE);
                CookieManager.getInstance().flush();

                view.evaluateJavascript(PortalSyncManager.extractMarksScript(), value -> {
                    JSONObject parsed = PortalSyncManager.parseScriptResult(value);
                    if (parsed == null) return;
                    JSONArray courses = parsed.optJSONArray("courses");
                    if (!parsed.optBoolean("isLoginPage", false)
                            && courses != null && courses.length() > 0) {
                        store.savePortalMarksJson(courses);
                        store.markPortalConnected(getEnteredUrl());
                        Toast.makeText(PortalConnectActivity.this,
                                "Portal connected · Synced " + courses.length() + " mark entries",
                                Toast.LENGTH_SHORT).show();
                        proceedNext();
                    }
                });
            }
        });
    }

    private void verifyAndComplete() {
        progressPortal.setVisibility(View.VISIBLE);
        webPortal.evaluateJavascript(PortalSyncManager.extractMarksScript(), value -> {
            progressPortal.setVisibility(View.GONE);
            JSONObject parsed = PortalSyncManager.parseScriptResult(value);
            if (parsed != null && parsed.optBoolean("isLoginPage", false)) {
                Toast.makeText(this,
                        "Please finish signing in to your university portal first.",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            if (parsed != null) {
                JSONArray courses = parsed.optJSONArray("courses");
                if (courses != null && courses.length() > 0) {
                    store.savePortalMarksJson(courses);
                }
            }
            CookieManager.getInstance().flush();
            store.markPortalConnected(getEnteredUrl());
            Toast.makeText(this,
                    "Portal access saved · DoomLock will monitor marks in the background",
                    Toast.LENGTH_SHORT).show();
            proceedNext();
        });
    }

    private String getEnteredUrl() {
        String raw = etPortalUrl.getText() == null ? "" : etPortalUrl.getText().toString().trim();
        if (raw.isEmpty()) return "";
        if (!raw.contains("://")) {
            raw = "https://" + raw;
        }
        return PortalSyncManager.isSafeHttpUrl(raw) ? raw : "";
    }

    private void proceedNext() {
        if (launchMainAfter) {
            startActivity(new Intent(this, MainActivity.class));
        }
        finish();
    }
}
