package com.example.myapplication.model;

import android.content.Context;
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

import java.util.ArrayList;
import java.util.List;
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

    // Hàm quan trọng: Cập nhật quyền Admin lên Firebase để Rules kiểm tra
    public void syncAdminStatus() {
        FirebaseUser fUser = mAuth.getCurrentUser();
        if (fUser == null) return;

        String email = fUser.getEmail();
        if (email == null) return;

        new Thread(() -> {
            User user = db.userDao().getUserByEmail(email);
            if (user != null && "admin".equals(user.role)) {
                // Lưu vào node riêng để Firebase Rules kiểm tra qua UID
                mDatabase.child("admins").child(fUser.getUid()).setValue(true);
            } else {
                mDatabase.child("admins").child(fUser.getUid()).removeValue();
            }
        }).start();
    }

    public void registerOnFirebase(User user, AuthCallback callback) {
        new Thread(() -> {
            db.userDao().insert(user);
            String encodedEmail = user.email.replace(".", ",");
            mDatabase.child("users").child(encodedEmail).setValue(user)
                .addOnSuccessListener(aVoid -> {
                    // Nếu là admin thì sync luôn quyền
                    if ("admin".equals(user.role)) {
                        FirebaseUser fUser = mAuth.getCurrentUser();
                        if (fUser != null) mDatabase.child("admins").child(fUser.getUid()).setValue(true);
                    }
                    if (callback != null) callback.onSuccess("Đăng ký thành công");
                })
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onFailure(e.getMessage());
                });
        }).start();
    }

    public boolean register(String email, String password, String fullName) {
        return register(email, password, fullName, null);
    }

    public boolean register(String email, String password, String fullName, String avatarPath) {
        if (isUserExists(email)) {
            return false;
        }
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
            db.userDao().update(user);
            String encodedEmail = user.email.replace(".", ",");
            mDatabase.child("users").child(encodedEmail).setValue(user);
            
            // Nếu update role, cập nhật luôn node admins
            if ("admin".equals(user.role)) {
                // Lưu ý: Việc này thường do một Admin khác thực hiện hoặc logic hệ thống
                Log.d("AuthManager", "Cập nhật quyền Admin cho: " + user.email);
            }
        }).start();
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

    public void deleteUser(User user) { 
        new Thread(() -> {
            db.userDao().delete(user); 
            String encodedEmail = user.email.replace(".", ",");
            mDatabase.child("users").child(encodedEmail).removeValue();
            // Lưu ý: Không xóa trong node 'admins' ở đây vì ta không có UID của user bị xóa dễ dàng
            // trừ khi ta lưu mapping UID <-> Email.
        }).start();
    }

    public void sendEmailOTP(String email, EmailSender.EmailCallback callback) {
        currentOTP = String.format("%06d", new Random().nextInt(1000000));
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
            syncAdminStatus(); // Đồng bộ quyền admin ngay khi đăng nhập thành công
            return true;
        }
        return false;
    }

    public User getUserByEmail(String email) { return db.userDao().getUserByEmail(email); }
    public boolean isUserExists(String email) { return db.userDao().isUserExists(email); }
    public List<User> getAllUsers() { return db.userDao().getAllUsers(); }
    public interface AuthCallback { void onSuccess(String message); void onFailure(String error); }
}
