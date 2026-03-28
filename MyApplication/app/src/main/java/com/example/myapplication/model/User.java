package com.example.myapplication.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;
import java.io.Serializable;
import java.util.Random;

@Entity(tableName = "users")
public class User implements Serializable {
    @PrimaryKey
    @NonNull
    public String email;
    public String password;
    public String fullName;
    public String username; 
    public String avatarPath;
    public long lastProfileUpdate;
    public int recipesCount;
    public int followingCount;
    public int followersCount;
    public int totalLikesReceived; // Tổng lượt thích nhận được từ tất cả các bài đăng
    
    // Admin fields
    public String role = "user"; // "user" or "admin"
    public boolean isLocked = false;

    public User() {
        // Required for Firebase
    }

    @Ignore
    public User(@NonNull String email, String password, String fullName) {
        this.email = email;
        this.password = password;
        this.fullName = fullName;
        this.recipesCount = 0;
        this.followingCount = 0;
        this.followersCount = 0;
        this.totalLikesReceived = 0;
        this.lastProfileUpdate = 0;
        this.username = generateUsername();
        
        // Cấp quyền Admin cho email cụ thể
        if ("admin@admin.com".equals(email)) {
            this.role = "admin";
        }
    }

    private String generateUsername() {
        Random random = new Random();
        StringBuilder sb = new StringBuilder("@user");
        for (int i = 0; i < 8; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }
}
