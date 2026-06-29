package com.example.myapplication.controller;

import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.AuthManager;

public class PasswordRecoveryActivity extends AppCompatActivity {

    private EditText etEmail;
    private AuthManager authManager;
    private ProgressDialog progressDialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_password_recovery);

        authManager = AuthManager.getInstance(this);
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Đang kiểm tra email...");
        progressDialog.setCancelable(false);

        etEmail = findViewById(R.id.etEmail);
        ImageView ivBack = findViewById(R.id.ivBack);
        Button btnSignIn = findViewById(R.id.btnSignIn);

        ivBack.setOnClickListener(v -> onBackPressed());

        btnSignIn.setOnClickListener(v -> {
            String email = etEmail.getText().toString().trim();

            if (email.isEmpty()) {
                Toast.makeText(this, "Vui lòng nhập email", Toast.LENGTH_SHORT).show();
                return;
            }

            // Vô hiệu hóa nút và hiện dialog để tránh bấm nhiều lần
            btnSignIn.setEnabled(false);
            progressDialog.show();

            new Thread(() -> {
                boolean exists = authManager.isUserExists(email);
                runOnUiThread(() -> {
                    progressDialog.dismiss();
                    if (exists) {
                        // Chuyển sang VerificationActivity, nơi này sẽ tự động gửi mã OTP (giống logic của Signup)
                        Intent intent = new Intent(PasswordRecoveryActivity.this, VerificationActivity.class);
                        intent.putExtra("email", email);
                        intent.putExtra("flow", "recovery");
                        startActivity(intent);
                        finish(); // Kết thúc activity này để tránh bị lặp lại
                    } else {
                        btnSignIn.setEnabled(true);
                        Toast.makeText(PasswordRecoveryActivity.this, "Email không tồn tại trong hệ thống", Toast.LENGTH_SHORT).show();
                    }
                });
            }).start();
        });
    }
}
