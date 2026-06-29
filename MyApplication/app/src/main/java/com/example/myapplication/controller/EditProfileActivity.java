package com.example.myapplication.controller;

import android.app.ProgressDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.model.AuthManager;
import com.example.myapplication.model.SyncManager;
import com.example.myapplication.model.User;
import com.yalantis.ucrop.UCrop;

import java.io.File;

public class EditProfileActivity extends AppCompatActivity {

    private ImageView ivAvatarEdit;
    private EditText etFullName, etUsername;
    private AuthManager authManager;
    private User currentUser;
    private Uri selectedImageUri;
    private ProgressDialog progressDialog;
    
    private static final long THREE_MONTHS_MS = 90L * 24 * 60 * 60 * 1000;

    // 1. Chọn ảnh từ thư viện
    private final ActivityResultLauncher<String> imagePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    startCrop(uri);
                }
            }
    );

    // 2. Nhận kết quả sau khi cắt ảnh (Crop)
    private final ActivityResultLauncher<Intent> cropResultLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    selectedImageUri = UCrop.getOutput(result.getData());
                    if (selectedImageUri != null) {
                        Glide.with(this).load(selectedImageUri).circleCrop().into(ivAvatarEdit);
                    }
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);

        authManager = AuthManager.getInstance(this);
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Đang cập nhật profile...");
        progressDialog.setCancelable(false);

        initViews();
        loadCurrentUserData();
    }

    private void initViews() {
        ivAvatarEdit = findViewById(R.id.ivAvatarEdit);
        etFullName = findViewById(R.id.etFullName);
        etUsername = findViewById(R.id.etUsername);
        
        findViewById(R.id.ivBack).setOnClickListener(v -> finish());
        findViewById(R.id.cvAvatar).setOnClickListener(v -> imagePickerLauncher.launch("image/*"));
        findViewById(R.id.btnSave).setOnClickListener(v -> saveChanges());
    }

    private void startCrop(Uri sourceUri) {
        String fileName = "avatar_crop_" + System.currentTimeMillis() + ".jpg";
        Uri destinationUri = Uri.fromFile(new File(getCacheDir(), fileName));

        UCrop.Options options = new UCrop.Options();
        options.setCompressionQuality(80);
        options.setToolbarColor(ContextCompat.getColor(this, R.color.white));
        options.setToolbarWidgetColor(ContextCompat.getColor(this, R.color.primary_text));
        options.setActiveControlsWidgetColor(ContextCompat.getColor(this, R.color.accent_green));
        options.setCircleDimmedLayer(true); // Hiển thị vòng tròn khi cắt ảnh đại diện

        Intent intent = UCrop.of(sourceUri, destinationUri)
                .withAspectRatio(1, 1) // Ảnh đại diện nên là hình vuông 1:1
                .withMaxResultSize(500, 500)
                .withOptions(options)
                .getIntent(this);
        
        cropResultLauncher.launch(intent);
    }

    private void loadCurrentUserData() {
        String email = authManager.getCurrentUserEmail(this);
        if (email != null) {
            new Thread(() -> {
                currentUser = authManager.getUserByEmail(email);
                runOnUiThread(() -> {
                    if (currentUser != null) {
                        etFullName.setText(currentUser.fullName);
                        etUsername.setText(currentUser.username != null ? currentUser.username.replace("@", "") : "");
                        if (currentUser.avatarPath != null && !currentUser.avatarPath.isEmpty()) {
                            Glide.with(this).load(currentUser.avatarPath).circleCrop().into(ivAvatarEdit);
                        }
                    }
                });
            }).start();
        } else {
            Toast.makeText(this, "Không tìm thấy thông tin đăng nhập", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void saveChanges() {
        if (currentUser == null) {
            Toast.makeText(this, "Dữ liệu người dùng chưa được tải", Toast.LENGTH_SHORT).show();
            return;
        }

        String newFullName = etFullName.getText().toString().trim();
        String rawUsername = etUsername.getText().toString().trim().replace("@", "");
        String newUsername = "@" + rawUsername;
        
        if (newFullName.isEmpty() || rawUsername.isEmpty()) {
            Toast.makeText(this, "Vui lòng không để trống thông tin", Toast.LENGTH_SHORT).show();
            return;
        }

        long currentTime = System.currentTimeMillis();
        boolean infoChanged = !newFullName.equals(currentUser.fullName) || !newUsername.equals(currentUser.username);

        // Logic 3 tháng 1 lần
        if (infoChanged && (currentTime - currentUser.lastProfileUpdate) < THREE_MONTHS_MS && currentUser.lastProfileUpdate != 0) {
            Toast.makeText(this, "Bạn chỉ có thể đổi tên/ID 3 tháng một lần", Toast.LENGTH_LONG).show();
            return;
        }

        progressDialog.show();

        if (selectedImageUri != null) {
            uploadAvatarAndSave(newFullName, newUsername, currentTime);
        } else {
            updateUserData(newFullName, newUsername, currentUser.avatarPath, infoChanged ? currentTime : currentUser.lastProfileUpdate);
        }
    }

    private void uploadAvatarAndSave(String name, String username, long time) {
        SyncManager.getInstance(this).uploadImage(selectedImageUri.toString(), "avatars", new SyncManager.ImageUploadCallback() {
            @Override
            public void onSuccess(String downloadUrl) {
                runOnUiThread(() -> updateUserData(name, username, downloadUrl, time));
            }

            @Override
            public void onFailure(Exception e) {
                runOnUiThread(() -> {
                    progressDialog.dismiss();
                    Toast.makeText(EditProfileActivity.this, "Lỗi upload ảnh (ImgBB): " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void updateUserData(String name, String username, String avatarUrl, long time) {
        currentUser.fullName = name;
        currentUser.username = username;
        currentUser.avatarPath = avatarUrl;
        currentUser.lastProfileUpdate = time;

        new Thread(() -> {
            authManager.updateUser(currentUser);
            runOnUiThread(() -> {
                progressDialog.dismiss();
                Toast.makeText(this, "Cập nhật hồ sơ thành công!", Toast.LENGTH_SHORT).show();
                finish();
            });
        }).start();
    }
}
