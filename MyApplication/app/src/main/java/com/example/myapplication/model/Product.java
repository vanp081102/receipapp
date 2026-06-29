package com.example.myapplication.model;

import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;
import com.google.firebase.database.Exclude;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Entity(tableName = "products")
public class Product implements Serializable {
    @PrimaryKey(autoGenerate = true)
    public int id;
    public String firebaseId; // ID từ Firebase
    public String name;
    public String description;
    public String category;
    public long price;
    public String imagePath; // Ảnh chính hoặc chuỗi các ảnh phân cách bởi dấu ;
    public int saveCount; // Số lượng người dùng đã lưu sản phẩm này
    
    @Ignore
    public boolean isSaved; // Trạng thái đã lưu của user hiện tại (không lưu vào Room)

    public Product(String name, String description, String category, long price, String imagePath) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.price = price;
        this.imagePath = imagePath;
        this.saveCount = 0;
        this.isSaved = false;
    }

    public Product() {}

    @Exclude
    public String[] getImages() {
        if (imagePath == null || imagePath.isEmpty()) {
            return new String[0];
        }
        return imagePath.split(";");
    }

    @Exclude
    public List<String> getImageList() {
        if (imagePath == null || imagePath.isEmpty()) {
            return new ArrayList<>();
        }
        return Arrays.asList(imagePath.split(";"));
    }
}