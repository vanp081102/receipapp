package com.example.myapplication.model;

import java.util.ArrayList;
import java.util.List;

public class CartManager {
    private static CartManager instance;
    private List<CartItem> cartItems;

    private CartManager() {
        cartItems = new ArrayList<>();
    }

    public static synchronized CartManager getInstance() {
        if (instance == null) {
            instance = new CartManager();
        }
        return instance;
    }

    public void addProduct(Product product) {
        if (product == null) return;
        
        for (CartItem item : cartItems) {
            // Sử dụng so sánh an toàn để tránh NullPointerException khi firebaseId bị null
            if (isSameProduct(item.product, product)) {
                item.quantity++;
                return;
            }
        }
        cartItems.add(new CartItem(product, 1));
    }

    private boolean isSameProduct(Product p1, Product p2) {
        if (p1.firebaseId != null && p2.firebaseId != null) {
            return p1.firebaseId.equals(p2.firebaseId);
        }
        // Nếu chưa có firebaseId (dữ liệu mẫu), so sánh qua tên
        return p1.name != null && p1.name.equals(p2.name);
    }

    public void removeProduct(Product product) {
        if (product == null) return;
        CartItem toRemove = null;
        for (CartItem item : cartItems) {
            if (isSameProduct(item.product, product)) {
                item.quantity--;
                if (item.quantity <= 0) {
                    toRemove = item;
                }
                break;
            }
        }
        if (toRemove != null) {
            cartItems.remove(toRemove);
        }
    }

    public void deleteProduct(Product product) {
        if (product == null) return;
        CartItem toRemove = null;
        for (CartItem item : cartItems) {
            if (isSameProduct(item.product, product)) {
                toRemove = item;
                break;
            }
        }
        if (toRemove != null) {
            cartItems.remove(toRemove);
        }
    }

    public List<CartItem> getCartItems() {
        return cartItems;
    }

    public long getTotalPrice() {
        long total = 0;
        for (CartItem item : cartItems) {
            total += item.product.price * item.quantity;
        }
        return total;
    }

    public void clearCart() {
        cartItems.clear();
    }
}