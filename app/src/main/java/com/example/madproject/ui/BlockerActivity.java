package com.example.madproject.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;

import com.example.madproject.R;
import com.example.madproject.data.DoomLockApiClient;
import com.example.madproject.data.DoomLockStore;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Redirects users away from blocked apps toward high-priority weak subjects in Google Classroom.
 */
public class BlockerActivity extends AppCompatActivity {

    public static final String EXTRA_BLOCKED_APP = "extra_blocked_app";
    public static final String EXTRA_BLOCK_REASON = "extra_block_reason";
    public static final String EXTRA_LIMIT_REACHED = "extra_limit_reached";

    private static final String CLASSROOM_PKG = "com.google.android.apps.classroom";
    private static final String CLASSROOM_HOME_URL = "https://classroom.google.com";
    private static final long REDIRECT_DELAY_MS = 3000L;

    private CourseAdapter adapter;
    private TextView tvEmpty;
    private MaterialButton btnOpenClassroom;
    private Course weakestCourse;
    private CountDownTimer redirectTimer;
    private boolean limitReached;
    private boolean hasRedirected;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_blocker);

        RecyclerView rvCourses = findViewById(R.id.rvCourses);
        tvEmpty = findViewById(R.id.tvEmpty);
        btnOpenClassroom = findViewById(R.id.btnOpenClassroom);

        adapter = new CourseAdapter(course -> {
            cancelRedirectTimer();
            openClassroom(course.getAlternateLink());
        });
        rvCourses.setAdapter(adapter);

        DoomLockStore store = new DoomLockStore(this);
        List<Course> courses = store.getPortalMarksSortedHighToLow();
        if (courses.isEmpty()) {
            courses = store.getClassroomCourses();
        }
        applyCourses(courses);

        applyBlockDetails(getIntent());

        DoomLockApiClient.ClassroomCallback refreshCallback = new DoomLockApiClient.ClassroomCallback() {
            @Override
            public void onSuccess(List<Course> synced) {
                if (synced != null && !synced.isEmpty()) {
                    applyCourses(synced);
                }
            }

            @Override
            public void onError(String message) {
                // Keep cached or fallback courses
            }
        };

        if (DoomLockApiClient.hasClassroomPermissions(this)) {
            DoomLockApiClient.syncClassroomWithGoogleAccount(this, refreshCallback);
        } else if (courses.isEmpty()) {
            DoomLockApiClient.fetchClassroomCourses(this, refreshCallback);
        }

        btnOpenClassroom.setOnClickListener(v -> {
            cancelRedirectTimer();
            String target = weakestCourse != null
                    ? weakestCourse.getAlternateLink()
                    : CLASSROOM_HOME_URL;
            openClassroom(target);
        });

        findViewById(R.id.btnDismiss).setOnClickListener(v -> {
            cancelRedirectTimer();
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            home.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(home);
            finish();
        });
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        hasRedirected = false;
        applyBlockDetails(intent);
    }

    @Override
    protected void onPause() {
        super.onPause();
        cancelRedirectTimer();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cancelRedirectTimer();
    }

    private void applyCourses(List<Course> rawCourses) {
        List<Course> sorted = new ArrayList<>(rawCourses);
        Collections.sort(sorted, (a, b) -> Double.compare(b.getWeaknessScore(), a.getWeaknessScore()));
        weakestCourse = sorted.isEmpty() ? null : sorted.get(0);
        adapter.submitList(sorted);
        tvEmpty.setVisibility(sorted.isEmpty() ? View.VISIBLE : View.GONE);
        updatePrimaryButtonLabel();
    }

    private void applyBlockDetails(Intent intent) {
        if (intent == null) return;
        String appName = intent.getStringExtra(EXTRA_BLOCKED_APP);
        String reason = intent.getStringExtra(EXTRA_BLOCK_REASON);
        limitReached = intent.getBooleanExtra(EXTRA_LIMIT_REACHED, false);

        TextView tvTitle = findViewById(R.id.tvTitle);
        TextView tvSummary = findViewById(R.id.tvUsageSummary);
        if (appName != null && !appName.isEmpty()) {
            tvTitle.setText(appName + " is locked");
        }
        if (reason != null && !reason.isEmpty()) {
            tvSummary.setText(reason);
        }

        updatePrimaryButtonLabel();
        if (limitReached && !hasRedirected && weakestCourse != null) {
            startAutoRedirectCountdown();
        }
    }

    private void updatePrimaryButtonLabel() {
        if (btnOpenClassroom == null) return;
        if (weakestCourse != null) {
            btnOpenClassroom.setText("Open " + weakestCourse.getName() + " in GCR");
        } else {
            btnOpenClassroom.setText(R.string.btn_open_classroom);
        }
    }

    private void startAutoRedirectCountdown() {
        cancelRedirectTimer();
        final Course targetCourse = weakestCourse;
        if (targetCourse == null) return;

        redirectTimer = new CountDownTimer(REDIRECT_DELAY_MS, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                long secs = Math.max(1L, (millisUntilFinished + 999L) / 1000L);
                btnOpenClassroom.setText(
                        "Redirecting to " + targetCourse.getName() + " in " + secs + "s...");
            }

            @Override
            public void onFinish() {
                if (isFinishing() || hasRedirected) return;
                hasRedirected = true;
                updatePrimaryButtonLabel();
                openClassroom(targetCourse.getAlternateLink());
            }
        }.start();
    }

    private void cancelRedirectTimer() {
        if (redirectTimer != null) {
            redirectTimer.cancel();
            redirectTimer = null;
        }
        updatePrimaryButtonLabel();
    }

    private List<Course> defaultFallbackCourses() {
        List<Course> courses = new ArrayList<>();
        courses.add(new Course("Data Structures", "Midterm in 3 days", Course.Priority.HIGH));
        courses.add(new Course("Operating Systems", "2 assignments due", Course.Priority.MEDIUM));
        courses.add(new Course("Software Engineering", "On track", Course.Priority.LOW));
        return courses;
    }

    private void openClassroom(String url) {
        String target = (url == null || url.isEmpty()) ? CLASSROOM_HOME_URL : url;
        Intent launchIntent = getPackageManager().getLaunchIntentForPackage(CLASSROOM_PKG);
        if (launchIntent != null && CLASSROOM_HOME_URL.equals(target)) {
            startActivity(launchIntent);
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(target)));
        } catch (ActivityNotFoundException e) {
            if (launchIntent != null) {
                startActivity(launchIntent);
            }
        }
    }
}
