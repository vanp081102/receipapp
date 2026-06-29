package com.example.myapplication.model;

import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;
import java.io.Serializable;

@Entity(tableName = "recipes", indices = {@Index(value = {"firebaseId"}, unique = true)})
public class Recipe implements Serializable {
    @PrimaryKey(autoGenerate = true)
    public int id;
    public String firebaseId; // Changed from firestoreId
    public String title;
    public String description;
    public String category;
    public int duration;
    public String authorEmail;
    public String imageUri;
    public String ingredients; 
    public String steps; 
    public String stepImages; 
    public int likesCount;
    public int commentsCount; // Added for comment synchronization
    public boolean isLiked;
    public long timestamp;

    public Recipe() {
        // Required for Firebase
    }

    @Ignore
    public Recipe(String title, String description, String category, int duration, String authorEmail, String imageUri, String ingredients, String steps, String stepImages, int likesCount) {
        this.title = title;
        this.description = description;
        this.category = category;
        this.duration = duration;
        this.authorEmail = authorEmail;
        this.imageUri = imageUri;
        this.ingredients = ingredients;
        this.steps = steps;
        this.stepImages = stepImages;
        this.likesCount = likesCount;
        this.isLiked = false;
        this.timestamp = System.currentTimeMillis();
    }
}
