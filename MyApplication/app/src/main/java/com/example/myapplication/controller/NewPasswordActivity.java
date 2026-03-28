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

public class NewPasswordActivity extends AppCompatActivity {

    private EditText etPassword;
    private AuthManager authManager;
    private String email;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_new_password);

        authManager = AuthManager.getInstance(this);
        email = getIntent().getStringExtra("email");

        etPassword = findViewById(R.id.etPassword);
        ImageView ivBack = findViewById(R.id.ivBack);
        Button btnDone = findViewById(R.id.btnDone);

        ivBack.setOnClickListener(v -> onBackPressed());

        btnDone.setOnClickListener(v -> {
            String newPassword = etPassword.getText().toString().trim();

            if (newPassword.isEmpty() || newPassword.equals("........")) {
                Toast.makeText(this, "Please enter a new password", Toast.LENGTH_SHORT).show();
                return;
            }

            if (newPassword.length() < 6) {
                Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
                return;
            }

            authManager.updatePassword(email, newPassword);
            Toast.makeText(this, "Password updated successfully!", Toast.LENGTH_SHORT).show();
            
            Intent intent = new Intent(NewPasswordActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });
    }
}
