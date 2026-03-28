package com.example.myapplication.controller;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.airbnb.lottie.LottieAnimationView;
import com.example.myapplication.R;

public class SplashActivity extends AppCompatActivity {

    private ProgressBar progressBar;
    private TextView tvStatus;
    private LottieAnimationView lavSplash;
    private int progressStatus = 0;
    private Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        progressBar = findViewById(R.id.progressBar);
        tvStatus = findViewById(R.id.tvStatus);
        lavSplash = findViewById(R.id.lavSplash);

        // Lottie tự động chạy nhờ thuộc tính app:lottie_autoPlay="true" trong XML
        // Lưu ý: Bạn cần tạo thư mục res/raw và đặt file JSON Lottie vào đó với tên intro_animation.json

        // Giả lập tiến trình cập nhật dữ liệu
        new Thread(() -> {
            while (progressStatus < 100) {
                progressStatus += 1;
                handler.post(() -> {
                    progressBar.setProgress(progressStatus);
                    if (progressStatus < 30) tvStatus.setText("Đang khởi tạo cấu hình...");
                    else if (progressStatus < 60) tvStatus.setText("Đang đồng bộ dữ liệu...");
                    else if (progressStatus < 90) tvStatus.setText("Đang tối ưu hóa hệ thống...");
                    else tvStatus.setText("Hoàn tất!");
                });
                try {
                    Thread.sleep(40);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }
            handler.post(this::checkLoginAndNavigate);
        }).start();
    }

    private void checkLoginAndNavigate() {
        SharedPreferences loginPrefs = getSharedPreferences(LoginActivity.PREFS_NAME, Context.MODE_PRIVATE);
        boolean isLoggedIn = loginPrefs.getBoolean(LoginActivity.KEY_IS_LOGGED_IN, false);

        Intent intent;
        if (isLoggedIn) {
            intent = new Intent(SplashActivity.this, HomeActivity.class);
        } else {
            intent = new Intent(SplashActivity.this, MainActivity.class);
        }
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
}
