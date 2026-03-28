package com.example.myapplication.controller;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.model.AuthManager;
import com.example.myapplication.model.User;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class ProfileActivity extends AppCompatActivity {

    private ImageView ivAvatar;
    private TextView tvName, tvUsername, tvRecipesCount, tvFollowingCount, tvFollowersCount;
    private View nsvRecipes;
    private FirebaseAuth mAuth;
    private AuthManager authManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        mAuth = FirebaseAuth.getInstance();
        authManager = AuthManager.getInstance(this);

        initViews();
        setupNavigation();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadUserData();
    }

    private void initViews() {
        ivAvatar = findViewById(R.id.ivAvatar);
        tvName = findViewById(R.id.tvName);
        tvUsername = findViewById(R.id.tvUsername);
        tvRecipesCount = findViewById(R.id.tvRecipesCount);
        tvFollowingCount = findViewById(R.id.tvFollowingCount);
        tvFollowersCount = findViewById(R.id.tvFollowersCount);
        nsvRecipes = findViewById(R.id.nsvRecipes);
        
        ImageView ivMenu = findViewById(R.id.ivMenu);
        ImageView ivShare = findViewById(R.id.ivShare);

        ivMenu.setOnClickListener(v -> showPopupMenu(v));
        ivShare.setOnClickListener(v -> {
            Toast.makeText(this, "Chia sẻ hồ sơ", Toast.LENGTH_SHORT).show();
        });
    }

    private void loadUserData() {
        FirebaseUser firebaseUser = mAuth.getCurrentUser();
        if (firebaseUser != null) {
            String email = firebaseUser.getEmail();
            
            // 1. Luôn ưu tiên hiển thị tên từ Firebase Auth trước
            String name = firebaseUser.getDisplayName();
            tvName.setText(name != null && !name.isEmpty() ? name : email);

            // 2. Lấy dữ liệu chi tiết từ Local (Room)
            new Thread(() -> {
                User localUser = authManager.getUserByEmail(email);
                if (localUser != null) {
                    updateUI(localUser);
                } else {
                    // 3. Nếu Local chưa có (do mới login máy mới), tải từ Firebase Database
                    authManager.syncUserFromFirebase(email, new AuthManager.AuthCallback() {
                        @Override
                        public void onSuccess(String message) {
                            User syncedUser = authManager.getUserByEmail(email);
                            if (syncedUser != null) updateUI(syncedUser);
                        }

                        @Override
                        public void onFailure(String error) {
                            runOnUiThread(() -> {
                                tvUsername.setText("@user");
                                tvRecipesCount.setText("0");
                                nsvRecipes.setVisibility(View.GONE);
                            });
                        }
                    });
                }
            }).start();
        }
    }

    private void updateUI(User user) {
        runOnUiThread(() -> {
            tvName.setText(user.fullName);
            tvUsername.setText(user.username);
            tvRecipesCount.setText(String.valueOf(user.recipesCount));
            tvFollowingCount.setText(String.valueOf(user.followingCount));
            tvFollowersCount.setText(String.valueOf(user.followersCount));

            if (user.avatarPath != null && !user.avatarPath.isEmpty()) {
                Glide.with(this)
                        .load(user.avatarPath)
                        .circleCrop()
                        .placeholder(R.drawable.ic_launcher_background)
                        .into(ivAvatar);
            }

            nsvRecipes.setVisibility(user.recipesCount > 0 ? View.VISIBLE : View.GONE);
        });
    }

    private void showPopupMenu(android.view.View view) {
        PopupMenu popup = new PopupMenu(this, view);
        popup.getMenuInflater().inflate(R.menu.profile_menu, popup.getMenu());

        popup.setOnMenuItemClickListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.menu_edit_profile) {
                startActivity(new Intent(this, EditProfileActivity.class));
                return true;
            } else if (itemId == R.id.menu_language) {
                showLanguageDialog();
                return true;
            } else if (itemId == R.id.menu_theme) {
                toggleTheme();
                return true;
            } else if (itemId == R.id.menu_logout) {
                handleLogout();
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void showLanguageDialog() {
        String[] languages = {"Tiếng Việt", "English"};
        new AlertDialog.Builder(this)
                .setTitle("Chọn ngôn ngữ")
                .setItems(languages, (dialog, which) -> {
                    Toast.makeText(this, "Đã chọn: " + languages[which], Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void toggleTheme() {
        int currentMode = AppCompatDelegate.getDefaultNightMode();
        if (currentMode == AppCompatDelegate.MODE_NIGHT_YES) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        }
    }

    private void handleLogout() {
        new AlertDialog.Builder(this)
                .setTitle("Đăng xuất")
                .setMessage("Bạn có chắc chắn muốn đăng xuất không?")
                .setPositiveButton("Đăng xuất", (dialog, which) -> {
                    mAuth.signOut();
                    SharedPreferences prefs = getSharedPreferences(LoginActivity.PREFS_NAME, Context.MODE_PRIVATE);
                    prefs.edit().putBoolean(LoginActivity.KEY_IS_LOGGED_IN, false).apply();

                    Intent intent = new Intent(ProfileActivity.this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void setupNavigation() {
        BottomNavigationView bottomNav = findViewById(R.id.bottomNavProfile);
        if (bottomNav == null) return;
        
        bottomNav.setSelectedItemId(R.id.nav_profile);
        bottomNav.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
                startActivity(new Intent(this, HomeActivity.class));
                finish();
                return true;
            } else if (itemId == R.id.nav_upload) {
                startActivity(new Intent(this, UploadActivity.class));
                return true;
            } else if (itemId == R.id.nav_notification) {
                startActivity(new Intent(this, NotificationActivity.class));
                return true;
            }
            return false;
        });

        FloatingActionButton fabScan = findViewById(R.id.fabScanProfile);
        if (fabScan != null) {
            fabScan.setOnClickListener(v -> Toast.makeText(this, "Chức năng Quét", Toast.LENGTH_SHORT).show());
        }
    }
}
