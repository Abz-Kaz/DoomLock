package com.example.madproject.ui;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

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
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * DoomLock entry screen requiring verified PostgreSQL registration/sign-in or Google Sign-In.
 */
public class LoginActivity extends AppCompatActivity {

    private static final String PLACEHOLDER_CLIENT_ID = "YOUR_WEB_CLIENT_ID.apps.googleusercontent.com";

    private DoomLockStore store;
    private GoogleSignInClient googleSignInClient;
    private ActivityResultLauncher<Intent> googleSignInLauncher;
    private boolean registerMode = false;

    private TextInputLayout tilName, tilEmail, tilPassword;
    private TextInputEditText etName, etEmail, etPassword;
    private MaterialButton btnPrimaryAuth, btnToggleMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new DoomLockStore(this);
        if (store.isSignedIn()) {
            launchMain();
            return;
        }
        setContentView(R.layout.activity_login);
        initGoogleSignIn();
        bindViews();
        setupListeners();
    }

    private void initGoogleSignIn() {
        String webClientId = getString(R.string.google_web_client_id);
        GoogleSignInOptions.Builder gsoBuilder = new GoogleSignInOptions.Builder(
                GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .requestProfile()
                .requestScopes(
                        new Scope(DoomLockApiClient.SCOPE_CLASSROOM_COURSES),
                        new Scope(DoomLockApiClient.SCOPE_CLASSROOM_COURSEWORK),
                        new Scope(DoomLockApiClient.SCOPE_CLASSROOM_MATERIALS));
        if (!PLACEHOLDER_CLIENT_ID.equals(webClientId) && !webClientId.trim().isEmpty()) {
            gsoBuilder.requestIdToken(webClientId);
        }
        googleSignInClient = GoogleSignIn.getClient(this, gsoBuilder.build());

        googleSignInLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    Task<GoogleSignInAccount> task =
                            GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                    try {
                        GoogleSignInAccount account = task.getResult(ApiException.class);
                        if (account != null) {
                            setLoading(true);
                            DoomLockApiClient.authenticateGoogle(
                                    this,
                                    account.getIdToken(),
                                    account.getEmail(),
                                    account.getDisplayName(),
                                    account.getId(),
                                    new DoomLockApiClient.AuthCallback() {
                                        @Override
                                        public void onSuccess(int userId, String name, String email) {
                                            setLoading(false);
                                            store.signIn(name, email);
                                            DoomLockApiClient.syncClassroomWithGoogleAccount(
                                                    LoginActivity.this, null);
                                            launchMain();
                                        }

                                        @Override
                                        public void onError(String message) {
                                            setLoading(false);
                                            Toast.makeText(LoginActivity.this, message, Toast.LENGTH_LONG).show();
                                        }
                                    });
                        }
                    } catch (ApiException e) {
                        Toast.makeText(this,
                                "Google Sign-In failed (code " + e.getStatusCode()
                                        + "). Verify your SHA-1 & Web Client ID in Google Cloud.",
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void bindViews() {
        tilName = findViewById(R.id.tilName);
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnPrimaryAuth = findViewById(R.id.btnPrimaryAuth);
        btnToggleMode = findViewById(R.id.btnToggleMode);
    }

    private void setupListeners() {
        btnPrimaryAuth.setOnClickListener(v -> attemptAuth());

        btnToggleMode.setOnClickListener(v -> {
            registerMode = !registerMode;
            tilName.setVisibility(registerMode ? View.VISIBLE : View.GONE);
            btnPrimaryAuth.setText(registerMode ? R.string.auth_create_account : R.string.auth_sign_in);
            btnToggleMode.setText(registerMode ? R.string.auth_switch_to_signin : R.string.auth_create_account);
            clearErrors();
        });

        findViewById(R.id.btnGoogleSignIn).setOnClickListener(v ->
                googleSignInLauncher.launch(googleSignInClient.getSignInIntent()));

        findViewById(R.id.tvForgotPassword).setOnClickListener(v ->
                Toast.makeText(this, R.string.auth_reset_sent, Toast.LENGTH_SHORT).show());
    }

    private void attemptAuth() {
        clearErrors();

        String name = etName.getText() == null ? "" : etName.getText().toString().trim();
        String email = etEmail.getText() == null ? "" : etEmail.getText().toString().trim();
        String password = etPassword.getText() == null ? "" : etPassword.getText().toString();

        boolean valid = true;
        if (registerMode && name.isEmpty()) {
            tilName.setError(getString(R.string.auth_error_name));
            valid = false;
        }
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError(getString(R.string.auth_error_email));
            valid = false;
        }
        if (password.length() < 6) {
            tilPassword.setError(getString(R.string.auth_error_password));
            valid = false;
        }
        if (!valid) return;

        setLoading(true);
        DoomLockApiClient.authenticateLocal(
                this,
                registerMode,
                registerMode ? name : null,
                email,
                password,
                new DoomLockApiClient.AuthCallback() {
                    @Override
                    public void onSuccess(int userId, String verifiedName, String verifiedEmail) {
                        setLoading(false);
                        store.signIn(verifiedName, verifiedEmail);
                        launchMain();
                    }

                    @Override
                    public void onError(String message) {
                        setLoading(false);
                        tilPassword.setError(message);
                        Toast.makeText(LoginActivity.this, message, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void setLoading(boolean loading) {
        btnPrimaryAuth.setEnabled(!loading);
        btnToggleMode.setEnabled(!loading);
        findViewById(R.id.btnGoogleSignIn).setEnabled(!loading);
    }

    private void clearErrors() {
        tilName.setError(null);
        tilEmail.setError(null);
        tilPassword.setError(null);
    }

    private void launchMain() {
        Class<?> target = store.shouldPromptPortalLogin()
                ? PortalConnectActivity.class
                : MainActivity.class;
        Intent intent = new Intent(this, target);
        if (target == PortalConnectActivity.class) {
            intent.putExtra(PortalConnectActivity.EXTRA_LAUNCH_MAIN, true);
        }
        startActivity(intent);
        finish();
    }
}
