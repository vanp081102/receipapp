package com.example.myapplication.model;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import androidx.annotation.NonNull;

import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class AuthManager {
    private static AuthManager instance;
    private AppDatabase db;
    private FirebaseAuth mAuth;
    private DatabaseReference mDatabase;
    private String currentOTP;

    private AuthManager(Context context) {
        db = AppDatabase.getInstance(context);
        mAuth = FirebaseAuth.getInstance();
        mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();
    }

    public static synchronized AuthManager getInstance(Context context) {
        if (instance == null) {
            instance = new AuthManager(context.getApplicationContext());
        }
        return instance;
    }

    public String getCurrentUserEmail(Context context) {
        FirebaseUser firebaseUser = mAuth.getCurrentUser();
        if (firebaseUser != null) {
            return firebaseUser.getEmail();
        }
        SharedPreferences prefs = context.getSharedPreferences("LoginPrefs", Context.MODE_PRIVATE);
        return prefs.getString("current_user_email", null);
    }

    public void registerOnFirebase(User user, AuthCallback callback) {
        new Thread(() -> {
            // 1. Lưu Local
            db.userDao().insertOrUpdate(user);
            
            // 2. Chuẩn bị dữ liệu Map để đảm bảo tất cả các trường đều giống nhau (giống tài khoản Google)
            String encodedEmail = user.email.replace(".", ",");
            Map<String, Object> userMap = new HashMap<>();
            userMap.put("email", user.email);
            userMap.put("fullName", user.fullName);
            userMap.put("username", user.username);
            userMap.put("password", user.password); // "google_account" nếu là Google
            userMap.put("avatarPath", user.avatarPath);
            userMap.put("role", user.role);
            userMap.put("isLocked", user.isLocked);
            userMap.put("lastProfileUpdate", user.lastProfileUpdate);
            userMap.put("recipesCount", user.recipesCount);
            userMap.put("followingCount", user.followingCount);
            userMap.put("followersCount", user.followersCount);
            userMap.put("totalLikesReceived", user.totalLikesReceived);

            mDatabase.child("users").child(encodedEmail).setValue(userMap)
                .addOnSuccessListener(aVoid -> {
                    Log.d("AuthManager", "Đồng bộ user lên Firebase thành công: " + user.email);
                    if (callback != null) callback.onSuccess("Đăng ký thành công");
                })
                .addOnFailureListener(e -> {
                    Log.e("AuthManager", "Lỗi đồng bộ Firebase: " + e.getMessage());
                    if (callback != null) callback.onFailure(e.getMessage());
                });
        }).start();
    }

    public boolean register(String email, String password, String fullName) {
        return register(email, password, fullName, null);
    }

    public boolean register(String email, String password, String fullName, String avatarPath) {
        User user = new User(email, password, fullName);
        user.avatarPath = avatarPath;
        registerOnFirebase(user, null);
        return true;
    }

    public void signInWithCredential(AuthCredential credential, AuthCallback callback) {
        mAuth.signInWithCredential(credential)
            .addOnSuccessListener(authResult -> {
                if (callback != null) callback.onSuccess("Xác thực thành công");
            })
            .addOnFailureListener(e -> {
                if (callback != null) callback.onFailure(e.getMessage());
            });
    }

    public void updateUser(User user) {
        new Thread(() -> {
            // 1. Cập nhật local Room
            db.userDao().update(user);
            
            // 2. Cập nhật Firebase Realtime Database dùng Map để đồng bộ các trường
            String encodedEmail = user.email.replace(".", ",");
            Map<String, Object> userMap = new HashMap<>();
            userMap.put("email", user.email);
            userMap.put("fullName", user.fullName);
            userMap.put("username", user.username);
            userMap.put("password", user.password);
            userMap.put("avatarPath", user.avatarPath);
            userMap.put("role", user.role);
            userMap.put("isLocked", user.isLocked);
            userMap.put("lastProfileUpdate", user.lastProfileUpdate);
            userMap.put("recipesCount", user.recipesCount);
            userMap.put("followingCount", user.followingCount);
            userMap.put("followersCount", user.followersCount);
            userMap.put("totalLikesReceived", user.totalLikesReceived);

            mDatabase.child("users").child(encodedEmail).setValue(userMap)
                .addOnSuccessListener(aVoid -> Log.d("AuthManager", "Update Firebase thành công"))
                .addOnFailureListener(e -> Log.e("AuthManager", "Lỗi update Firebase: " + e.getMessage()));
        }).start();
    }

    public void deleteUser(User user) {
        db.userDao().delete(user);
    }

    public void updatePassword(String email, String newPassword) {
        new Thread(() -> {
            User user = db.userDao().getUserByEmail(email);
            if (user != null) {
                user.password = newPassword;
                updateUser(user);
            }
        }).start();
    }

    public void sendEmailOTP(String email, EmailSender.EmailCallback callback) {
        currentOTP = String.format("%06d", new Random().nextInt(1000000));
        Log.d("TEST_OTP", "Mã OTP cho " + email + " là: " + currentOTP);
        EmailSender.sendOTP(email, currentOTP, callback);
    }

    public boolean verifyOTP(String code) {
        return code != null && code.equals(currentOTP);
    }

    public void syncUserFromFirebase(String email, AuthCallback callback) {
        String encodedEmail = email.replace(".", ",");
        mDatabase.child("users").child(encodedEmail).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                User user = snapshot.getValue(User.class);
                if (user != null) {
                    if (user.email == null) {
                        user.email = email;
                    }
                    new Thread(() -> {
                        db.userDao().insertOrUpdate(user);
                        if (callback != null) callback.onSuccess("Đã đồng bộ user");
                    }).start();
                } else {
                    if (callback != null) callback.onFailure("Không tìm thấy user");
                }
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (callback != null) callback.onFailure(error.getMessage());
            }
        });
    }

    public boolean login(String email, String password) {
        User user = db.userDao().getUserByEmail(email);
        if (user != null && user.password.equals(password)) {
            return true;
        }
        return false;
    }

    public User getUserByEmail(String email) { return db.userDao().getUserByEmail(email); }
    public boolean isUserExists(String email) { return db.userDao().isUserExists(email); }
    public List<User> getAllUsers() { return db.userDao().getAllUsers(); }
    public interface AuthCallback { void onSuccess(String message); void onFailure(String error); }
}
