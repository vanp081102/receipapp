package com.example.myapplication.controller;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.model.AuthManager;
import com.example.myapplication.model.CartItem;
import com.example.myapplication.model.CartManager;
import com.example.myapplication.model.Order;
import com.example.myapplication.model.OrderDetail;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CheckoutActivity extends AppCompatActivity {

    private EditText etAddress, etPhone;
    private RadioGroup rgPayment;
    private LinearLayout llOrderItems;
    private TextView tvTotalCheckout;
    private MaterialButton btnConfirmOrder;
    private ImageView ivBack;
    private DatabaseReference mDatabase;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_checkout);

        mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();
        
        initViews();
        displayOrderSummary();
    }

    private void initViews() {
        etAddress = findViewById(R.id.etAddress);
        etPhone = findViewById(R.id.etPhone);
        rgPayment = findViewById(R.id.rgPayment);
        llOrderItems = findViewById(R.id.llOrderItems);
        tvTotalCheckout = findViewById(R.id.tvTotalCheckout);
        btnConfirmOrder = findViewById(R.id.btnConfirmOrder);
        ivBack = findViewById(R.id.ivBack);

        ivBack.setOnClickListener(v -> finish());
        btnConfirmOrder.setOnClickListener(v -> performCheckout());
    }

    private void displayOrderSummary() {
        List<CartItem> items = CartManager.getInstance().getCartItems();
        llOrderItems.removeAllViews();
        NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale("vi", "VN"));

        for (CartItem item : items) {
            View itemView = LayoutInflater.from(this).inflate(R.layout.item_cart, llOrderItems, false);
            ImageView ivProduct = itemView.findViewById(R.id.ivCartProductThumb);
            TextView tvName = itemView.findViewById(R.id.tvCartProductTitle);
            TextView tvPrice = itemView.findViewById(R.id.tvCartProductPrice);
            TextView tvQuantity = itemView.findViewById(R.id.tvQuantity);
            
            // Ẩn các nút điều chỉnh số lượng trong màn hình tóm tắt
            if (itemView.findViewById(R.id.ivDecrease) != null) itemView.findViewById(R.id.ivDecrease).setVisibility(View.GONE);
            if (itemView.findViewById(R.id.ivIncrease) != null) itemView.findViewById(R.id.ivIncrease).setVisibility(View.GONE);
            if (itemView.findViewById(R.id.ivDelete) != null) itemView.findViewById(R.id.ivDelete).setVisibility(View.GONE);

            tvName.setText(item.product.name);
            tvPrice.setText(formatter.format(item.product.price));
            tvQuantity.setText(String.format(Locale.getDefault(), "Số lượng: %d", item.quantity));

            if (item.product.imagePath != null && !item.product.imagePath.isEmpty()) {
                String firstImage = item.product.imagePath.split(";")[0];
                Glide.with(this).load(firstImage).into(ivProduct);
            }
            llOrderItems.addView(itemView);
        }
        tvTotalCheckout.setText(formatter.format(CartManager.getInstance().getTotalPrice()));
    }

    private void performCheckout() {
        String address = etAddress.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        
        if (address.isEmpty() || phone.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập đầy đủ thông tin giao hàng", Toast.LENGTH_SHORT).show();
            return;
        }

        int selectedPaymentId = rgPayment.getCheckedRadioButtonId();
        RadioButton rbSelected = findViewById(selectedPaymentId);
        String paymentMethod = rbSelected != null ? rbSelected.getText().toString() : "COD";

        String email = AuthManager.getInstance(this).getCurrentUserEmail(this);
        List<CartItem> cartItems = CartManager.getInstance().getCartItems();
        
        // Chuyển đổi sang OrderDetail để lưu trữ
        List<OrderDetail> orderDetails = new ArrayList<>();
        for (CartItem item : cartItems) {
            orderDetails.add(new OrderDetail(item.product, item.quantity));
        }

        long total = CartManager.getInstance().getTotalPrice();
        Order order = new Order(email, orderDetails, total, address, phone, paymentMethod);
        
        String orderId = mDatabase.child("orders").push().getKey();
        order.orderId = orderId;

        if (orderId != null) {
            mDatabase.child("orders").child(orderId).setValue(order)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(CheckoutActivity.this, "Đặt hàng thành công!", Toast.LENGTH_LONG).show();
                    CartManager.getInstance().clearCart(); // Xóa giỏ hàng sau khi đặt thành công
                    
                    // Quay về trang chủ và mở Profile để xem lịch sử
                    Intent intent = new Intent(CheckoutActivity.this, HomeActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(CheckoutActivity.this, "Lỗi kết nối Firebase: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
        }
    }
}
