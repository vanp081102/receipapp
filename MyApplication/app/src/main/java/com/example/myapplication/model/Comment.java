package com.example.myapplication.model;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

public class Comment implements Serializable {
    public String id;
    public String recipeId;
    public String userEmail;
    public String userName;
    public String userAvatar;
    public String content;
    public long timestamp;
    public String parentId; // For replies
    public int likesCount;
    public Map<String, Boolean> likedBy = new HashMap<>(); // To track which users liked this comment
    public Map<String, Boolean> childReplies = new HashMap<>(); // To track IDs of replies to this comment
    public boolean isHidden = false; // Added to allow authors to hide comments

    public Comment() {
        // Required for Firebase
    }

    public Comment(String id, String recipeId, String userEmail, String userName, String userAvatar, String content, long timestamp) {
        this.id = id;
        this.recipeId = recipeId;
        this.userEmail = userEmail;
        this.userName = userName;
        this.userAvatar = userAvatar;
        this.content = content;
        this.timestamp = timestamp;
        this.likesCount = 0;
        this.isHidden = false;
    }
}