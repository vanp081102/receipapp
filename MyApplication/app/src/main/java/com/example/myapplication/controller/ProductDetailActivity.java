package com.example.myapplication.controller;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.content.ContextCompat;
import androidx.viewpager2.widget.ViewPager2;
import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.adapter.ImageSliderAdapter;
import com.example.myapplication.model.AuthManager;
import com.example.myapplication.model.CartManager;
import com.example.myapplication.model.Product;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import java.text.NumberFormat;
import java.util.Locale;

public class ProductDetailActivity extends AppCompatActivity {

    private ViewPager2 viewPagerProductImages;
    private TabLayout tabLayoutIndicator;
    private TextView tvImageCount;
    private ImageView ivCartIcon, ivSaveProduct;
    private TextView tvTitle, tvCategory, tvPrice, tvDescription;
    private View tvBadge;
    private MaterialButton btnAddToCart;
    private Toolbar toolbar;
    private Product currentProduct;
    private CoordinatorLayout rootLayout;
    private FrameLayout flCartContainer;
    private boolean isAnimating = false;
    private boolean isSaved = false;
    private String currentUserEmail;
    private DatabaseReference mDatabase;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_product_detail);

        mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();
        currentUserEmail = AuthManager.getInstance(this).getCurrentUserEmail(this);

        initViews();
        loadProductData();
    }

    private void initViews() {
        rootLayout = findViewById(R.id.rootLayout);
        viewPagerProductImages = findViewById(R.id.viewPagerProductImages);
        tabLayoutIndicator = findViewById(R.id.tabLayoutIndicator);
        tvImageCount = findViewById(R.id.tvImageCount);
        tvTitle = findViewById(R.id.tvProductTitleDetail);
        tvCategory = findViewById(R.id.tvProductCategoryDetail);
        tvPrice = findViewById(R.id.tvProductPriceDetail);
        tvDescription = findViewById(R.id.tvProductDescriptionDetail);
        btnAddToCart = findViewById(R.id.btnAddToCart);
        toolbar = findViewById(R.id.toolbar);
        ivCartIcon = findViewById(R.id.ivCartIcon);
        tvBadge = findViewById(R.id.tvBadge);
        flCartContainer = findViewById(R.id.flCartContainer);
        ivSaveProduct = findViewById(R.id.ivSaveProduct);

        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }
        toolbar.setNavigationOnClickListener(v -> onBackPressed());

        btnAddToCart.setOnClickListener(v -> {
            if (currentProduct != null && !isAnimating) {
                CartManager.getInstance().addProduct(currentProduct);
                startAddToCartAnimation();
            }
        });

        flCartContainer.setOnClickListener(v -> {
            startActivity(new Intent(this, CartActivity.class));
        });

        ivSaveProduct.setOnClickListener(v -> toggleSaveProduct());
    }

    private void toggleSaveProduct() {
        FirebaseUser fbUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUserEmail == null && fbUser != null) {
            currentUserEmail = fbUser.getEmail();
        }

        if (currentUserEmail == null) {
            Toast.makeText(this, "Vui lòng đăng nhập để lưu sản phẩm", Toast.LENGTH_SHORT).show();
            return;
        }

        if (currentProduct == null || currentProduct.firebaseId == null) {
            Toast.makeText(this, "Sản phẩm không hợp lệ", Toast.LENGTH_SHORT).show();
            return;
        }

        String encodedEmail = currentUserEmail.replace(".", ",");
        DatabaseReference userSaveRef = mDatabase.child("user_saved_products").child(encodedEmail).child(currentProduct.firebaseId);
        DatabaseReference productSaveRef = mDatabase.child("products").child(currentProduct.firebaseId).child("saveCount");

        if (isSaved) {
            userSaveRef.removeValue();
            currentProduct.saveCount = Math.max(0, currentProduct.saveCount - 1);
        } else {
            userSaveRef.setValue(true);
            currentProduct.saveCount++;
        }
        productSaveRef.setValue(currentProduct.saveCount);
    }

    private void checkSavedStatus() {
        if (currentUserEmail == null || currentProduct == null || currentProduct.firebaseId == null) return;

        String encodedEmail = currentUserEmail.replace(".", ",");
        mDatabase.child("user_saved_products").child(encodedEmail).child(currentProduct.firebaseId)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        isSaved = snapshot.exists();
                        updateSaveIcon();
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void updateSaveIcon() {
        if (isSaved) {
            ivSaveProduct.setImageResource(R.drawable.ic_heart);
            ivSaveProduct.setImageTintList(android.content.res.ColorStateList.valueOf(ContextCompat.getColor(this, R.color.error_red)));
        } else {
            ivSaveProduct.setImageResource(R.drawable.ic_heart);
            ivSaveProduct.setImageTintList(android.content.res.ColorStateList.valueOf(ContextCompat.getColor(this, R.color.secondary_text)));
        }
    }

    private void startAddToCartAnimation() {
        isAnimating = true;
        final ImageView animImageView = new ImageView(this);
        
        String[] images = currentProduct.getImages();
        if (images.length > 0) {
            Glide.with(this).load(images[0]).into(animImageView);
        } else {
            animImageView.setImageResource(R.drawable.drink);
        }
        
        int size = (int) (100 * getResources().getDisplayMetrics().density);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(size, size);
        animImageView.setLayoutParams(params);
        rootLayout.addView(animImageView);

        int[] startLoc = new int[2];
        viewPagerProductImages.getLocationInWindow(startLoc);
        
        int[] endLoc = new int[2];
        ivCartIcon.getLocationInWindow(endLoc);

        animImageView.setX(startLoc[0] + (viewPagerProductImages.getWidth() / 2f) - (size / 2f));
        animImageView.setY(startLoc[1] + (viewPagerProductImages.getHeight() / 2f) - (size / 2f));

        animImageView.animate()
                .x(endLoc[0] + (ivCartIcon.getWidth() / 2f) - (size / 2f))
                .y(endLoc[1] + (ivCartIcon.getHeight() / 2f) - (size / 2f))
                .scaleX(0.1f)
                .scaleY(0.1f)
                .alpha(0.5f)
                .setDuration(800)
                .setInterpolator(new AccelerateInterpolator())
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        rootLayout.removeView(animImageView);
                        showBadgeAnimation();
                        isAnimating = false;
                    }
                }).start();
    }

    private void showBadgeAnimation() {
        tvBadge.setVisibility(View.VISIBLE);
        tvBadge.setScaleX(0f);
        tvBadge.setScaleY(0f);
        
        tvBadge.animate()
                .scaleX(1.2f)
                .scaleY(1.2f)
                .setDuration(200)
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        tvBadge.animate().scaleX(1.0f).scaleY(1.0f).setDuration(100).start();
                    }
                }).start();
    }

    private void loadProductData() {
        String id = getIntent().getStringExtra("product_id");
        String name = getIntent().getStringExtra("product_name");
        String category = getIntent().getStringExtra("product_category");
        long price = getIntent().getLongExtra("product_price", 0);
        String description = getIntent().getStringExtra("product_description");
        String imagePath = getIntent().getStringExtra("product_image");

        currentProduct = new Product(name, description, category, price, imagePath);
        currentProduct.firebaseId = id;

        tvTitle.setText(name != null ? name : "Tên sản phẩm");
        tvCategory.setText(category != null ? category : "Danh mục");
        tvDescription.setText(description != null ? description : "Mô tả sản phẩm");

        NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale("vi", "VN"));
        tvPrice.setText(formatter.format(price));

        setupImageSlider();
        checkSavedStatus();
    }

    private void setupImageSlider() {
        String[] images = currentProduct.getImages();
        if (images.length == 0) {
            images = new String[]{currentProduct.imagePath};
        }
        
        int totalImages = images.length;
        if (totalImages > 1) {
            tvImageCount.setVisibility(View.VISIBLE);
            tvImageCount.setText("1/" + totalImages);
        } else {
            tvImageCount.setVisibility(View.GONE);
        }

        ImageSliderAdapter adapter = new ImageSliderAdapter(this, images);
        viewPagerProductImages.setAdapter(adapter);

        new TabLayoutMediator(tabLayoutIndicator, viewPagerProductImages, (tab, position) -> {}).attach();

        viewPagerProductImages.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                tvImageCount.setText((position + 1) + "/" + totalImages);
            }
        });
    }
}