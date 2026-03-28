package com.example.myapplication.model;

import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;
import java.io.Serializable;

@Entity(tableName = "notifications")
public class Notification implements Serializable {
    @PrimaryKey(autoGenerate = true)
    public int id;
    public String firebaseId;
    public String receiverEmail; // Người nhận thông báo
    public String senderEmail;   // Người thực hiện hành động (thích bài)
    public String senderName;
    public String senderAvatar;
    public String recipeId;      // ID bài đăng được thích
    public String recipeTitle;
    public String type;          // "like", "follow", v.v.
    public long timestamp;
    public boolean isRead;

    public Notification() {
    }

    @Ignore
    public Notification(String receiverEmail, String senderEmail, String senderName, String senderAvatar, String recipeId, String recipeTitle, String type) {
        this.receiverEmail = receiverEmail;
        this.senderEmail = senderEmail;
        this.senderName = senderName;
        this.senderAvatar = senderAvatar;
        this.recipeId = recipeId;
        this.recipeTitle = recipeTitle;
        this.type = type;
        this.timestamp = System.currentTimeMillis();
        this.isRead = false;
    }
}
