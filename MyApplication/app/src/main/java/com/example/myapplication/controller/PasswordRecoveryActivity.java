package com.example.myapplication.controller;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.AuthManager;
import com.example.myapplication.model.EmailSender;

public class PasswordRecoveryActivity extends AppCompatActivity {

    private EditText etEmail;
    private AuthManager authManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_password_recovery);

        authManager = AuthManager.getInstance(this);

        etEmail = findViewById(R.id.etEmail);
        ImageView ivBack = findViewById(R.id.ivBack);
        Button btnSignIn = findViewById(R.id.btnSignIn);

        ivBack.setOnClickListener(v -> onBackPressed());

        btnSignIn.setOnClickListener(v -> {
            String email = etEmail.getText().toString().trim();

            if (email.isEmpty()) {
                Toast.makeText(this, "Please enter your email", Toast.LENGTH_SHORT).show();
                return;
            }

            // Chạy trong Thread để tránh lỗi Main Thread Database access
            new Thread(() -> {
                if (authManager.isUserExists(email)) {
                    authManager.sendEmailOTP(email, new EmailSender.EmailCallback() {
                        @Override
                        public void onSuccess() {
                            runOnUiThread(() -> {
                                Toast.makeText(PasswordRecoveryActivity.this, "OTP đã được gửi đến email", Toast.LENGTH_SHORT).show();
                                Intent intent = new Intent(PasswordRecoveryActivity.this, VerificationActivity.class);
                                intent.putExtra("email", email);
                                intent.putExtra("flow", "recovery");
                                startActivity(intent);
                            });
                        }

                        @Override
                        public void onFailure(String error) {
                            runOnUiThread(() -> Toast.makeText(PasswordRecoveryActivity.this, "Gửi OTP thất bại: " + error, Toast.LENGTH_SHORT).show());
                        }
                    });
                } else {
                    runOnUiThread(() -> Toast.makeText(PasswordRecoveryActivity.this, "Email không tồn tại trong hệ thống", Toast.LENGTH_SHORT).show());
                }
            }).start();
        });
    }
}
