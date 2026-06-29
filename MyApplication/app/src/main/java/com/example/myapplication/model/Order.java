package com.example.myapplication.model;

import java.io.Serializable;
import java.util.List;

public class Order implements Serializable {
    public String orderId;
    public String userEmail;
    public List<OrderDetail> items; // Chuyển từ CartItem sang OrderDetail
    public long totalPrice;
    public String status; // Pending, Shipping, Completed, Cancelled
    public long timestamp;
    public String shippingAddress;
    public String phoneNumber;
    public String paymentMethod;

    public Order() {
        // Required for Firebase
    }

    public Order(String userEmail, List<OrderDetail> items, long totalPrice, String shippingAddress, String phoneNumber, String paymentMethod) {
        this.userEmail = userEmail;
        this.items = items;
        this.totalPrice = totalPrice;
        this.shippingAddress = shippingAddress;
        this.phoneNumber = phoneNumber;
        this.paymentMethod = paymentMethod;
        this.status = "Pending";
        this.timestamp = System.currentTimeMillis();
    }
}
