package com.example.myapplication.controller;

import android.app.ProgressDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.model.AuthManager;
import com.example.myapplication.model.User;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.util.UUID;

public class EditProfileActivity extends AppCompatActivity {

    private ImageView ivAvatarEdit;
    private EditText etFullName, etUsername;
    private AuthManager authManager;
    private User currentUser;
    private Uri selectedImageUri;
    private ProgressDialog progressDialog;
    
    private static final long THREE_MONTHS_MS = 90L * 24 * 60 * 60 * 1000;

    private final ActivityResultLauncher<Intent> imagePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    selectedImageUri = result.getData().getData();
                    Glide.with(this).load(selectedImageUri).circleCrop().into(ivAvatarEdit);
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
        
        findViewById(R.id.ivBack).setOnClickListener(v -> onBackPressed());
        findViewById(R.id.cvAvatar).setOnClickListener(v -> openImagePicker());
        findViewById(R.id.btnSave).setOnClickListener(v -> saveChanges());
    }

    private void loadCurrentUserData() {
        FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
        if (firebaseUser != null) {
            new Thread(() -> {
                currentUser = authManager.getUserByEmail(firebaseUser.getEmail());
                runOnUiThread(() -> {
                    if (currentUser != null) {
                        etFullName.setText(currentUser.fullName);
                        etUsername.setText(currentUser.username.replace("@", ""));
                        if (currentUser.avatarPath != null) {
                            Glide.with(this).load(currentUser.avatarPath).circleCrop().into(ivAvatarEdit);
                        }
                    }
                });
            }).start();
        }
    }

    private void openImagePicker() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        imagePickerLauncher.launch(intent);
    }

    private void saveChanges() {
        if (currentUser == null) return;

        String newFullName = etFullName.getText().toString().trim();
        String newUsername = "@" + etUsername.getText().toString().trim().replace("@", "");
        
        if (newFullName.isEmpty() || etUsername.getText().toString().isEmpty()) {
            Toast.makeText(this, "Vui lòng không để trống thông tin", Toast.LENGTH_SHORT).show();
            return;
        }

        long currentTime = System.currentTimeMillis();
        boolean nameChanged = !newFullName.equals(currentUser.fullName);
        boolean usernameChanged = !newUsername.equals(currentUser.username);

        // Logic 3 tháng 1 lần
        if ((nameChanged || usernameChanged) && (currentTime - currentUser.lastProfileUpdate) < THREE_MONTHS_MS && currentUser.lastProfileUpdate != 0) {
            Toast.makeText(this, "Bạn chỉ có thể đổi tên/ID 3 tháng một lần", Toast.LENGTH_LONG).show();
            return;
        }

        progressDialog.show();

        if (selectedImageUri != null) {
            uploadAvatarAndSave(newFullName, newUsername, currentTime);
        } else {
            updateUserData(newFullName, newUsername, currentUser.avatarPath, currentTime);
        }
    }

    private void uploadAvatarAndSave(String name, String username, long time) {
        String fileName = "avatars/" + UUID.randomUUID().toString() + ".jpg";
        StorageReference ref = FirebaseStorage.getInstance().getReference().child(fileName);

        ref.putFile(selectedImageUri)
                .addOnSuccessListener(taskSnapshot -> ref.getDownloadUrl().addOnSuccessListener(uri -> {
                    updateUserData(name, username, uri.toString(), time);
                }))
                .addOnFailureListener(e -> {
                    progressDialog.dismiss();
                    Toast.makeText(this, "Lỗi upload ảnh: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void updateUserData(String name, String username, String avatarUrl, long time) {
        currentUser.fullName = name;
        currentUser.username = username;
        currentUser.avatarPath = avatarUrl;
        if (!name.equals(currentUser.fullName) || !username.equals(currentUser.username)) {
            currentUser.lastProfileUpdate = time;
        }

        new Thread(() -> {
            authManager.updateUser(currentUser); // Hàm này giờ đã đẩy lên cả Firebase Cloud
            runOnUiThread(() -> {
                progressDialog.dismiss();
                Toast.makeText(this, "Cập nhật profile thành công!", Toast.LENGTH_SHORT).show();
                finish();
            });
        }).start();
    }
}
