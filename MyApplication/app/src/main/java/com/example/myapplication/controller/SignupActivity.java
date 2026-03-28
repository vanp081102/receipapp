package com.example.myapplication.controller;

import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.myapplication.R;
import com.example.myapplication.model.AuthManager;
import com.example.myapplication.model.EmailSender;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.GoogleAuthProvider;

public class SignupActivity extends AppCompatActivity {

    private EditText etFullName, etEmail, etPassword, etConfirmPassword;
    private ImageView ivRequirement1, ivRequirement2;
    private TextView tvRequirement1, tvRequirement2;
    private Button btnSignUp, btnGoogleSignUp;
    private AuthManager authManager;
    private GoogleSignInClient mGoogleSignInClient;
    private ProgressDialog progressDialog;

    private boolean isFullNameValid = false;
    private boolean isEmailValid = false;
    private boolean isAtLeast8Chars = false;
    private boolean hasNumber = false;
    private boolean isPasswordMatched = false;

    private final ActivityResultLauncher<Intent> googleSignInLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                    try {
                        GoogleSignInAccount account = task.getResult(ApiException.class);
                        if (account != null) {
                            firebaseAuthWithGoogle(account.getIdToken());
                        }
                    } catch (ApiException e) {
                        Toast.makeText(this, "Google sign in failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);

        authManager = AuthManager.getInstance(this);
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Đang gửi mã OTP...");
        progressDialog.setCancelable(false);

        initGoogleSignIn();
        initViews();
        setupListeners();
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
        etFullName = findViewById(R.id.etFullName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        ivRequirement1 = findViewById(R.id.ivRequirement1);
        ivRequirement2 = findViewById(R.id.ivRequirement2);
        tvRequirement1 = findViewById(R.id.tvRequirement1);
        tvRequirement2 = findViewById(R.id.tvRequirement2);
        btnSignUp = findViewById(R.id.btnSignUp);
        btnGoogleSignUp = findViewById(R.id.btnGoogleSignUp);
        ImageView ivBack = findViewById(R.id.ivBack);

        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }

    private void setupListeners() {
        TextWatcher commonWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                validateForm();
            }
            @Override
            public void afterTextChanged(Editable s) {}
        };

        etFullName.addTextChangedListener(commonWatcher);
        etEmail.addTextChangedListener(commonWatcher);
        etPassword.addTextChangedListener(commonWatcher);
        etConfirmPassword.addTextChangedListener(commonWatcher);

        btnSignUp.setOnClickListener(v -> {
            String fullName = etFullName.getText().toString().trim();
            String email = etEmail.getText().toString().trim();
            String password = etPassword.getText().toString().trim();

            progressDialog.show();

            new Thread(() -> {
                boolean exists = authManager.isUserExists(email);
                runOnUiThread(() -> {
                    if (exists) {
                        progressDialog.dismiss();
                        Toast.makeText(this, "Email này đã được đăng ký!", Toast.LENGTH_SHORT).show();
                    } else {
                        sendOTP(fullName, email, password);
                    }
                });
            }).start();
        });

        if (btnGoogleSignUp != null) {
            btnGoogleSignUp.setOnClickListener(v -> {
                if (mGoogleSignInClient != null) {
                    Intent signInIntent = mGoogleSignInClient.getSignInIntent();
                    googleSignInLauncher.launch(signInIntent);
                }
            });
        }
    }

    private void sendOTP(String fullName, String email, String password) {
        authManager.sendEmailOTP(email, new EmailSender.EmailCallback() {
            @Override
            public void onSuccess() {
                runOnUiThread(() -> {
                    progressDialog.dismiss();
                    Toast.makeText(SignupActivity.this, "Mã OTP đã được gửi đến email của bạn", Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(SignupActivity.this, VerificationActivity.class);
                    intent.putExtra("full_name", fullName);
                    intent.putExtra("email", email);
                    intent.putExtra("password", password);
                    intent.putExtra("flow", "signup");
                    startActivity(intent);
                });
            }

            @Override
            public void onFailure(String error) {
                runOnUiThread(() -> {
                    progressDialog.dismiss();
                    Toast.makeText(SignupActivity.this, "Lỗi gửi OTP: " + error, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void validateForm() {
        String fullName = etFullName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();
        String confirmPassword = etConfirmPassword.getText().toString();

        isFullNameValid = !fullName.isEmpty();
        isEmailValid = Patterns.EMAIL_ADDRESS.matcher(email).matches();
        
        isAtLeast8Chars = password.length() >= 8;
        hasNumber = password.matches(".*\\d.*");
        isPasswordMatched = !password.isEmpty() && password.equals(confirmPassword);

        updateRequirementUI(ivRequirement1, tvRequirement1, isAtLeast8Chars);
        updateRequirementUI(ivRequirement2, tvRequirement2, hasNumber);

        boolean canSignUp = isFullNameValid && isEmailValid &&
                           isAtLeast8Chars && hasNumber && isPasswordMatched;
        
        btnSignUp.setEnabled(canSignUp);
        btnSignUp.setAlpha(canSignUp ? 1.0f : 0.5f);
    }

    private void firebaseAuthWithGoogle(String idToken) {
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        authManager.signInWithCredential(credential, new AuthManager.AuthCallback() {
            @Override
            public void onSuccess(String message) {
                com.google.firebase.auth.FirebaseUser firebaseUser = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
                if (firebaseUser != null) {
                    String email = firebaseUser.getEmail();
                    String displayName = firebaseUser.getDisplayName();
                    new Thread(() -> {
                        if (email != null && !authManager.isUserExists(email)) {
                            authManager.register(email, "google_account", displayName != null ? displayName : "User");
                        }
                        runOnUiThread(() -> {
                            Toast.makeText(SignupActivity.this, "Đăng nhập Google thành công", Toast.LENGTH_SHORT).show();
                            Intent intent = new Intent(SignupActivity.this, HomeActivity.class);
                            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            finish();
                        });
                    }).start();
                }
            }

            @Override
            public void onFailure(String error) {
                Toast.makeText(SignupActivity.this, "Lỗi xác thực: " + error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateRequirementUI(ImageView iv, TextView tv, boolean isValid) {
        if (iv == null || tv == null) return;
        int color = isValid ? ContextCompat.getColor(this, R.color.accent_green) 
                           : ContextCompat.getColor(this, R.color.secondary_text);
        iv.setColorFilter(color);
        tv.setTextColor(color);
    }
}
