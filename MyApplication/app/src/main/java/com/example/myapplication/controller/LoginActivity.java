package com.example.myapplication.controller;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.net.Uri;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.AuthManager;
import com.example.myapplication.model.User;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

import java.util.Locale;

public class LoginActivity extends AppCompatActivity {

    private EditText etEmail, etPassword;
    private ProgressBar pbLoading;
    private AuthManager authManager;
    private SharedPreferences loginPrefs;
    private GoogleSignInClient mGoogleSignInClient;

    public static final String PREFS_NAME = "LoginPrefs";
    public static final String KEY_EMAIL = "saved_email";
    public static final String KEY_PASSWORD = "saved_password";
    public static final String KEY_REMEMBER = "remember_checked";
    public static final String KEY_IS_LOGGED_IN = "is_logged_in";
    public static final String KEY_CURRENT_USER_EMAIL = "current_user_email";

    private final ActivityResultLauncher<Intent> googleSignInLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                    try {
                        GoogleSignInAccount account = task.getResult(ApiException.class);
                        if (account != null) {
                            firebaseAuthWithGoogle(account.getIdToken());
                        } else {
                            setLoading(false);
                        }
                    } catch (ApiException e) {
                        setLoading(false);
                        Toast.makeText(this, "Google sign in failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                } else {
                    setLoading(false);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        try {
            authManager = AuthManager.getInstance(this);
            loginPrefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

            initGoogleSignIn();
            initViews();
            clearInputs();

            boolean isFromSignup = getIntent().getBooleanExtra("is_from_signup", false);
            if (isFromSignup) {
                handleSignupData();
            }

            setupListeners();
        } catch (Exception e) {
            Toast.makeText(this, "Lỗi khởi tạo: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void clearInputs() {
        if (etEmail != null) etEmail.setText("");
        if (etPassword != null) etPassword.setText("");
    }

    private void initGoogleSignIn() {
        try {
            GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                    .requestIdToken(getString(R.string.default_web_client_id))
                    .requestEmail()
                    .build();
            mGoogleSignInClient = GoogleSignIn.getClient(this, gso);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void initViews() {
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        pbLoading = findViewById(R.id.pbLoading);
    }

    private void handleSignupData() {
        String email = getIntent().getStringExtra("email");
        String password = getIntent().getStringExtra("password");
        if (etEmail != null) etEmail.setText(email);
        if (etPassword != null) etPassword.setText(password);
    }

    private void setupListeners() {
        View btnLogin = findViewById(R.id.btnLogin);
        if (btnLogin != null) {
            btnLogin.setOnClickListener(v -> {
                String email = etEmail.getText().toString().trim();
                String password = etPassword.getText().toString().trim();

                if (email.isEmpty() || password.isEmpty()) {
                    Toast.makeText(this, "Vui lòng nhập đầy đủ thông tin", Toast.LENGTH_SHORT).show();
                    return;
                }

                setLoading(true);

                if (email.equals("admin@admin.com") && password.equals("admin123")) {
                    handleAdminLogin(email, password);
                    return;
                }

                new Thread(() -> {
                    try {
                        User user = authManager.getUserByEmail(email);
                        runOnUiThread(() -> {
                            if (isFinishing()) return;
                            if (user != null) {
                                if (user.isLocked) {
                                    setLoading(false);
                                    Toast.makeText(this, "Tài khoản của bạn đã bị khóa", Toast.LENGTH_LONG).show();
                                    return;
                                }
                                
                                if (user.password != null && user.password.equals(password)) {
                                    if ("admin".equals(user.role)) {
                                        handleAdminLogin(email, password);
                                    } else {
                                        handleSuccessfulLogin(email, password);
                                    }
                                } else {
                                    setLoading(false);
                                    Toast.makeText(this, "Mật khẩu không chính xác", Toast.LENGTH_SHORT).show();
                                }
                            } else {
                                setLoading(false);
                                Toast.makeText(this, "Người dùng không tồn tại", Toast.LENGTH_SHORT).show();
                            }
                        });
                    } catch (Exception e) {
                        runOnUiThread(() -> {
                            setLoading(false);
                            Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        });
                    }
                }).start();
            });
        }

        View btnGoogle = findViewById(R.id.btnGoogle);
        if (btnGoogle != null) {
            btnGoogle.setOnClickListener(v -> {
                if (mGoogleSignInClient != null) {
                    setLoading(true);
                    // Force sign out to show account picker every time
                    mGoogleSignInClient.signOut().addOnCompleteListener(task -> {
                        Intent signInIntent = mGoogleSignInClient.getSignInIntent();
                        googleSignInLauncher.launch(signInIntent);
                    });
                } else {
                    Toast.makeText(this, "Chưa cấu hình Google Login", Toast.LENGTH_SHORT).show();
                }
            });
        }

        findViewById(R.id.tvForgotPassword).setOnClickListener(v -> {
            startActivity(new Intent(LoginActivity.this, PasswordRecoveryActivity.class));
        });

        findViewById(R.id.tvSignUp).setOnClickListener(v -> {
            startActivity(new Intent(LoginActivity.this, SignupActivity.class));
        });
    }

    private void handleAdminLogin(String email, String password) {
        FirebaseAuth.getInstance().signInWithEmailAndPassword(email, password)
            .addOnCompleteListener(task -> {
                SharedPreferences.Editor editor = loginPrefs.edit();
                editor.putBoolean(KEY_IS_LOGGED_IN, true);
                editor.putString(KEY_CURRENT_USER_EMAIL, email);
                editor.apply();

                setLoading(false);

                if (task.isSuccessful()) {
                    Toast.makeText(this, "Chào mừng Admin!", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Admin Local Mode", Toast.LENGTH_SHORT).show();
                }

                showLanguageSelectionAndNavigate(AdminActivity.class);
            });
    }

    private void firebaseAuthWithGoogle(String idToken) {
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        authManager.signInWithCredential(credential, new AuthManager.AuthCallback() {
            @Override
            public void onSuccess(String message) {
                FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
                if (firebaseUser != null) {
                    String email = firebaseUser.getEmail();
                    String displayName = firebaseUser.getDisplayName();
                    Uri photoUri = firebaseUser.getPhotoUrl();
                    String avatarPath = photoUri != null ? photoUri.toString() : null;

                    new Thread(() -> {
                        if (email != null && !authManager.isUserExists(email)) {
                            authManager.register(email, "google_account", displayName != null ? displayName : "User Google", avatarPath);
                        }
                        
                        User user = authManager.getUserByEmail(email);
                        runOnUiThread(() -> {
                            setLoading(false);
                            if (user != null && user.isLocked) {
                                Toast.makeText(LoginActivity.this, "Tài khoản đã bị khóa", Toast.LENGTH_SHORT).show();
                                FirebaseAuth.getInstance().signOut();
                            } else {
                                handleSuccessfulLogin(email, "");
                            }
                        });
                    }).start();
                }
            }

            @Override
            public void onFailure(String error) {
                setLoading(false);
                Toast.makeText(LoginActivity.this, "Lỗi Google: " + error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void handleSuccessfulLogin(String email, String password) {
        SharedPreferences.Editor editor = loginPrefs.edit();
        editor.putBoolean(KEY_IS_LOGGED_IN, true);
        editor.putString(KEY_CURRENT_USER_EMAIL, email);
        editor.apply();

        setLoading(false);
        Toast.makeText(this, "Đăng nhập thành công!", Toast.LENGTH_SHORT).show();
        showLanguageSelectionAndNavigate(HomeActivity.class);
    }

    private void showLanguageSelectionAndNavigate(Class<?> targetActivity) {
        String[] languages = {"Tiếng Việt", "English", "中文 (Chinese)"};
        String[] langCodes = {"vi", "en", "zh"};

        new AlertDialog.Builder(this)
                .setTitle("Chọn ngôn ngữ / Select Language / 选择语言")
                .setCancelable(false)
                .setItems(languages, (dialog, which) -> {
                    setLocale(langCodes[which]);
                    Intent intent = new Intent(LoginActivity.this, targetActivity);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .show();
    }

    private void setLocale(String langCode) {
        Locale locale = new Locale(langCode);
        Locale.setDefault(locale);
        Resources resources = getResources();
        Configuration config = resources.getConfiguration();
        DisplayMetrics dm = resources.getDisplayMetrics();
        config.setLocale(locale);
        resources.updateConfiguration(config, dm);
        
        SharedPreferences langPrefs = getSharedPreferences("Settings", Context.MODE_PRIVATE);
        langPrefs.edit().putString("My_Lang", langCode).apply();
    }

    private void setLoading(boolean isLoading) {
        if (pbLoading != null) {
            pbLoading.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        }
        
        // Vô hiệu hóa các nút bấm khi đang load để tránh nhấn nhiều lần
        View btnLogin = findViewById(R.id.btnLogin);
        View btnGoogle = findViewById(R.id.btnGoogle);
        if (btnLogin != null) btnLogin.setEnabled(!isLoading);
        if (btnGoogle != null) btnGoogle.setEnabled(!isLoading);
    }
}
