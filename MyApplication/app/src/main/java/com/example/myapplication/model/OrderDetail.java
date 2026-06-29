package com.example.myapplication.model;

import java.io.Serializable;

public class OrderDetail implements Serializable {
    public String productId;
    public String productName;
    public long price;
    public int quantity;
    public String imagePath;

    public OrderDetail() {
        // Required for Firebase
    }

    public OrderDetail(Product product, int quantity) {
        this.productId = product.firebaseId;
        this.productName = product.name;
        this.price = product.price;
        this.quantity = quantity;
        this.imagePath = product.imagePath;
    }

    public long getTotalPrice() {
        return price * quantity;
    }
}
