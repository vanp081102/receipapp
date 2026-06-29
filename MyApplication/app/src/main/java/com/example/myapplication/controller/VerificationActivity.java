package com.example.myapplication.controller;

import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.model.AuthManager;
import com.example.myapplication.model.EmailSender;
import com.google.android.material.card.MaterialCardView;
import java.util.Locale;

public class VerificationActivity extends AppCompatActivity {

    private EditText[] etOtps = new EditText[6];
    private MaterialCardView[] cvOtps = new MaterialCardView[6];
    private TextView tvTimer, tvSentCode;
    private Button btnSendAgain, btnVerify;
    private AuthManager authManager;
    private String fullName, email, password, flow;
    private CountDownTimer countDownTimer;
    private ProgressDialog progressDialog;
    private static final long START_TIME_IN_MILLIS = 180000;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_verification);

        authManager = AuthManager.getInstance(this);
        
        // Nhận dữ liệu từ Intent
        fullName = getIntent().getStringExtra("full_name");
        email = getIntent().getStringExtra("email");
        password = getIntent().getStringExtra("password");
        flow = getIntent().getStringExtra("flow");

        initViews();
        setupOtpInputs();

        // Cập nhật text hiển thị email đã gửi
        if (email != null) {
            tvSentCode.setText("Mã xác minh đã được gửi đến " + email);
        }

        // Tự động gửi OTP khi vừa vào giao diện
        sendOTP();

        btnVerify.setOnClickListener(v -> {
            StringBuilder sb = new StringBuilder();
            for (EditText et : etOtps) sb.append(et.getText().toString());
            String code = sb.toString();

            if (code.length() < 6) {
                Toast.makeText(this, "Vui lòng nhập đủ 6 chữ số", Toast.LENGTH_SHORT).show();
                return;
            }

            if (authManager.verifyOTP(code)) {
                handleVerificationSuccess();
            } else {
                Toast.makeText(this, "Mã xác minh không chính xác", Toast.LENGTH_SHORT).show();
            }
        });

        btnSendAgain.setOnClickListener(v -> sendOTP());

        ImageView ivBack = findViewById(R.id.ivBack);
        ivBack.setOnClickListener(v -> finish());
    }

    private void sendOTP() {
        if (progressDialog == null) {
            progressDialog = new ProgressDialog(this);
            progressDialog.setMessage("Đang gửi mã xác minh...");
            progressDialog.setCancelable(false);
        }
        progressDialog.show();

        authManager.sendEmailOTP(email, new EmailSender.EmailCallback() {
            @Override
            public void onSuccess() {
                runOnUiThread(() -> {
                    progressDialog.dismiss();
                    Toast.makeText(VerificationActivity.this, "Mã OTP đã được gửi", Toast.LENGTH_SHORT).show();
                    resetTimer();
                });
            }

            @Override
            public void onFailure(String error) {
                runOnUiThread(() -> {
                    progressDialog.dismiss();
                    Toast.makeText(VerificationActivity.this, "Lỗi gửi mã: " + error, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void handleVerificationSuccess() {
        if (countDownTimer != null) countDownTimer.cancel();
        
        if ("signup".equals(flow)) {
            progressDialog.setMessage("Đang tạo tài khoản...");
            progressDialog.show();
            
            new Thread(() -> {
                boolean success = authManager.register(email, password, fullName);
                runOnUiThread(() -> {
                    progressDialog.dismiss();
                    if (success) {
                        Toast.makeText(this, "Đăng ký thành công!", Toast.LENGTH_SHORT).show();
                        Intent intent = new Intent(VerificationActivity.this, LoginActivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        intent.putExtra("email", email);
                        intent.putExtra("password", password);
                        intent.putExtra("is_from_signup", true);
                        startActivity(intent);
                        finish();
                    } else {
                        Toast.makeText(this, "Có lỗi xảy ra khi đăng ký", Toast.LENGTH_SHORT).show();
                    }
                });
            }).start();
        } else if ("recovery".equals(flow)) {
            Intent intent = new Intent(VerificationActivity.this, NewPasswordActivity.class);
            intent.putExtra("email", email);
            startActivity(intent);
            finish();
        }
    }

    private void initViews() {
        int[] etIds = {R.id.etOtp1, R.id.etOtp2, R.id.etOtp3, R.id.etOtp4, R.id.etOtp5, R.id.etOtp6};
        int[] cvIds = {R.id.cvOtp1, R.id.cvOtp2, R.id.cvOtp3, R.id.cvOtp4, R.id.cvOtp5, R.id.cvOtp6};
        
        for (int i = 0; i < 6; i++) {
            etOtps[i] = findViewById(etIds[i]);
            cvOtps[i] = findViewById(cvIds[i]);
        }
        
        tvTimer = findViewById(R.id.tvTimer);
        tvSentCode = findViewById(R.id.tvSentCode);
        btnSendAgain = findViewById(R.id.btnSendAgain);
        btnVerify = findViewById(R.id.btnVerify);
        
        btnSendAgain.setEnabled(false);
        btnSendAgain.setAlpha(0.5f);
    }

    private void setupOtpInputs() {
        for (int i = 0; i < 6; i++) {
            final int index = i;
            etOtps[i].addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    updateStroke(cvOtps[index], s.length() > 0);
                    if (s.length() == 1 && index < 5) {
                        etOtps[index + 1].requestFocus();
                    }
                }
                @Override
                public void afterTextChanged(Editable s) {}
            });

            etOtps[i].setOnKeyListener((v, keyCode, event) -> {
                if (keyCode == KeyEvent.KEYCODE_DEL && event.getAction() == KeyEvent.ACTION_DOWN) {
                    if (etOtps[index].getText().toString().isEmpty() && index > 0) {
                        etOtps[index - 1].requestFocus();
                        etOtps[index - 1].setText("");
                        return true;
                    }
                }
                return false;
            });
        }
    }

    private void updateStroke(MaterialCardView card, boolean active) {
        if (active) {
            card.setStrokeColor(getResources().getColor(R.color.success_green));
            card.setStrokeWidth(4);
        } else {
            card.setStrokeColor(getResources().getColor(R.color.edit_text_border));
            card.setStrokeWidth(2);
        }
    }

    private void startTimer() {
        btnSendAgain.setEnabled(false);
        btnSendAgain.setAlpha(0.5f);

        countDownTimer = new CountDownTimer(START_TIME_IN_MILLIS, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                int minutes = (int) (millisUntilFinished / 1000) / 60;
                int seconds = (int) (millisUntilFinished / 1000) % 60;
                tvTimer.setText(String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds));
            }

            @Override
            public void onFinish() {
                tvTimer.setText("00:00");
                btnSendAgain.setEnabled(true);
                btnSendAgain.setAlpha(1.0f);
            }
        }.start();
    }

    private void resetTimer() {
        if (countDownTimer != null) countDownTimer.cancel();
        startTimer();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (countDownTimer != null) countDownTimer.cancel();
    }
}
