package com.example.madproject.ui;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebSettings;
import android.webkit.WebView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.madproject.R;
import com.example.madproject.data.DoomLockStore;

/**
 * Startup loading screen playing the DoomLock SVG morph animation once before entering the app.
 */
public class SplashActivity extends AppCompatActivity {

    private static final long SPLASH_DURATION_MS = 4950L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean navigated = false;

    private final Runnable advanceRunnable = this::navigateNext;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        WebView webView = findViewById(R.id.webSplash);
        webView.setBackgroundColor(Color.parseColor("#1E2028"));
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(false);
        webView.loadUrl("file:///android_asset/splash.html");

        handler.postDelayed(advanceRunnable, SPLASH_DURATION_MS);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(advanceRunnable);
    }

    private void navigateNext() {
        if (navigated || isFinishing()) return;
        navigated = true;

        DoomLockStore store = new DoomLockStore(this);
        Class<?> target;
        if (!store.isSignedIn()) {
            target = LoginActivity.class;
        } else if (store.shouldPromptPortalLogin()) {
            target = PortalConnectActivity.class;
        } else {
            target = MainActivity.class;
        }
        Intent intent = new Intent(this, target);
        if (target == PortalConnectActivity.class) {
            intent.putExtra(PortalConnectActivity.EXTRA_LAUNCH_MAIN, true);
        }
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
}
