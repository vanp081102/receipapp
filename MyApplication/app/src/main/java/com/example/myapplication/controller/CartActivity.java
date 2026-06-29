package com.example.myapplication.controller;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.myapplication.R;
import com.example.myapplication.adapter.CartAdapter;
import com.example.myapplication.model.CartItem;
import com.example.myapplication.model.CartManager;
import com.google.android.material.button.MaterialButton;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public class CartActivity extends AppCompatActivity implements CartAdapter.OnCartChangeListener {

    private RecyclerView rvCart;
    private CartAdapter cartAdapter;
    private TextView tvTotalAmount, tvVoucher;
    private MaterialButton btnCheckout;
    private ImageView ivBack;
    private View btnApplyVoucher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cart);

        initViews();
        setupCartList();
        updateTotalAmount();
    }

    private void initViews() {
        rvCart = findViewById(R.id.rvCart);
        tvTotalAmount = findViewById(R.id.tvTotalAmount);
        tvVoucher = findViewById(R.id.tvVoucher);
        btnCheckout = findViewById(R.id.btnCheckout);
        ivBack = findViewById(R.id.ivBack);
        btnApplyVoucher = findViewById(R.id.btnApplyVoucher);

        ivBack.setOnClickListener(v -> onBackPressed());

        btnApplyVoucher.setOnClickListener(v -> {
            Toast.makeText(this, "Tính năng mã giảm giá đang phát triển", Toast.LENGTH_SHORT).show();
        });

        btnCheckout.setOnClickListener(v -> {
            if (CartManager.getInstance().getCartItems().isEmpty()) {
                Toast.makeText(this, "Giỏ hàng của bạn đang trống", Toast.LENGTH_SHORT).show();
            } else {
                // Chuyển sang màn hình thanh toán thay vì thông báo thành công ngay
                Intent intent = new Intent(CartActivity.this, CheckoutActivity.class);
                startActivity(intent);
            }
        });
    }

    private void setupCartList() {
        List<CartItem> cartItems = CartManager.getInstance().getCartItems();
        cartAdapter = new CartAdapter(this, cartItems, this);
        rvCart.setLayoutManager(new LinearLayoutManager(this));
        rvCart.setAdapter(cartAdapter);
    }

    private void updateTotalAmount() {
        long total = CartManager.getInstance().getTotalPrice();
        NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale("vi", "VN"));
        tvTotalAmount.setText(formatter.format(total));
    }

    @Override
    public void onQuantityChanged() {
        updateTotalAmount();
    }
}
