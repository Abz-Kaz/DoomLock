package com.example.madproject.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.madproject.R;
import com.example.madproject.data.DoomLockApiClient;
import com.example.madproject.data.DoomLockStore;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.common.api.Scope;
import com.google.android.gms.tasks.Task;

/**
 * Main host activity managing DoomLock's floating white navigation dock and core screens.
 */
public class MainActivity extends AppCompatActivity {

    public static final int TAB_HOME = 0;
    public static final int TAB_LIMITS = 1;
    public static final int TAB_FOCUS = 2;
    public static final int TAB_REPORTS = 3;

    private int currentTab = TAB_HOME;
    private GoogleSignInClient classroomSignInClient;
    private ActivityResultLauncher<Intent> classroomLinkLauncher;
    private DoomLockApiClient.ClassroomCallback pendingClassroomCallback;

    private LinearLayout[] navContainers;
    private ImageView[] navIcons;
    private TextView[] navLabels;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initClassroomLinkLauncher();
        bindNavViews();
        setupNavListeners();

        if (savedInstanceState == null) {
            switchToTab(TAB_HOME);
            com.example.madproject.data.PortalSyncManager.syncInBackground(this, null);
        }
    }

    private void bindNavViews() {
        navContainers = new LinearLayout[]{
                findViewById(R.id.navHome),
                findViewById(R.id.navLimits),
                findViewById(R.id.navFocus),
                findViewById(R.id.navReports)
        };
        navIcons = new ImageView[]{
                findViewById(R.id.ivNavHome),
                findViewById(R.id.ivNavLimits),
                findViewById(R.id.ivNavFocus),
                findViewById(R.id.ivNavReports)
        };
        navLabels = new TextView[]{
                findViewById(R.id.tvNavHome),
                findViewById(R.id.tvNavLimits),
                findViewById(R.id.tvNavFocus),
                findViewById(R.id.tvNavReports)
        };
    }

    private void setupNavListeners() {
        for (int i = 0; i < navContainers.length; i++) {
            final int tabIndex = i;
            navContainers[i].setOnClickListener(v -> switchToTab(tabIndex));
        }
    }

    public void switchToTab(int tabIndex) {
        currentTab = tabIndex;
        updateDockSelection(tabIndex);

        Fragment target;
        switch (tabIndex) {
            case TAB_LIMITS:
                target = new LimitsFragment();
                break;
            case TAB_FOCUS:
                target = new FocusFragment();
                break;
            case TAB_REPORTS:
                target = new ReportsFragment();
                break;
            default:
                target = new DashboardFragment();
                break;
        }

        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, target)
                .commit();
    }

    private void updateDockSelection(int selectedIndex) {
        int activeTint = ContextCompat.getColor(this, R.color.dl_text_on_dark);
        int inactiveTint = ContextCompat.getColor(this, R.color.dl_text_secondary);

        for (int i = 0; i < navContainers.length; i++) {
            boolean active = (i == selectedIndex);
            LinearLayout.LayoutParams params =
                    (LinearLayout.LayoutParams) navContainers[i].getLayoutParams();
            params.weight = active ? 1.35f : 1.0f;
            navContainers[i].setLayoutParams(params);

            navContainers[i].setBackgroundResource(
                    active ? R.drawable.bg_charcoal_pill : 0);
            navIcons[i].setColorFilter(active ? activeTint : inactiveTint);
            navLabels[i].setVisibility(active ? View.VISIBLE : View.GONE);
        }
    }

    public void openProfileAndSettingsMenu() {
        DoomLockStore store = new DoomLockStore(this);
        DoomLockSheets.showSettingsSheet(
                this,
                store,
                () -> switchToTab(currentTab),
                () -> {
                    store.signOut();
                    com.google.android.gms.auth.api.signin.GoogleSignInOptions gso =
                            new com.google.android.gms.auth.api.signin.GoogleSignInOptions.Builder(
                                    com.google.android.gms.auth.api.signin.GoogleSignInOptions.DEFAULT_SIGN_IN)
                                    .build();
                    com.google.android.gms.auth.api.signin.GoogleSignIn.getClient(this, gso)
                            .signOut();
                    startActivity(new Intent(this, LoginActivity.class));
                    finish();
                }
        );
    }

    private void initClassroomLinkLauncher() {
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .requestScopes(
                        new Scope(DoomLockApiClient.SCOPE_CLASSROOM_COURSES),
                        new Scope(DoomLockApiClient.SCOPE_CLASSROOM_COURSEWORK),
                        new Scope(DoomLockApiClient.SCOPE_CLASSROOM_MATERIALS))
                .build();
        classroomSignInClient = GoogleSignIn.getClient(this, gso);
        classroomLinkLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    DoomLockApiClient.ClassroomCallback cb = pendingClassroomCallback;
                    pendingClassroomCallback = null;
                    Task<GoogleSignInAccount> task =
                            GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                    try {
                        GoogleSignInAccount account = task.getResult(ApiException.class);
                        if (account != null) {
                            DoomLockApiClient.syncClassroomWithGoogleAccount(this, cb);
                        } else if (cb != null) {
                            cb.onError("Google Sign-In was cancelled.");
                        }
                    } catch (ApiException e) {
                        if (cb != null) {
                            cb.onError("Google Classroom link failed (code " + e.getStatusCode() + ").");
                        }
                    }
                });
    }

    public void linkAndSyncClassroom(DoomLockApiClient.ClassroomCallback callback) {
        if (DoomLockApiClient.hasClassroomPermissions(this)) {
            DoomLockApiClient.syncClassroomWithGoogleAccount(this, callback);
        } else {
            pendingClassroomCallback = callback;
            classroomLinkLauncher.launch(classroomSignInClient.getSignInIntent());
        }
    }
}
