package com.example.myapplication.controller;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import androidx.viewpager2.widget.ViewPager2;
import com.example.myapplication.R;
import com.example.myapplication.adapter.BannerAdapter;
import com.example.myapplication.adapter.ProductAdapter;
import com.example.myapplication.model.Product;
import com.example.myapplication.model.SyncManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class SearchProductActivity extends AppCompatActivity {

    private ViewPager2 viewPagerBanner;
    private RecyclerView rvProducts;
    private EditText etSearch;
    private ImageView ivBack, ivFilter, ivClear;
    private LinearLayout llIndicator, llCategories;
    private FloatingActionButton fabCart;
    private SwipeRefreshLayout swipeRefreshLayout;

    private List<Product> productList = new ArrayList<>();
    private List<Product> filteredList = new ArrayList<>();
    private ProductAdapter productAdapter;
    private String currentCategory = "Tất cả";
    private int currentSortOption = 0; // 0: Mặc định, 1: Giá tăng dần, 2: Giá giảm dần
    
    private Handler bannerHandler = new Handler(Looper.getMainLooper());
    private Runnable bannerRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search_product);

        initViews();
        setupBanner();
        setupCategoryButtons();
        setupRecyclerView();
        loadProductsFromFirebase();
        setupSearch();
        setupFilter();
    }

    private void initViews() {
        viewPagerBanner = findViewById(R.id.viewPagerBanner);
        llCategories = findViewById(R.id.llCategories);
        rvProducts = findViewById(R.id.rvProducts);
        etSearch = findViewById(R.id.etSearch);
        ivBack = findViewById(R.id.ivBack);
        ivFilter = findViewById(R.id.ivFilter);
        ivClear = findViewById(R.id.ivClear);
        llIndicator = findViewById(R.id.llIndicator);
        fabCart = findViewById(R.id.fabCart);
        swipeRefreshLayout = findViewById(R.id.swipeRefreshLayout);
        
        ivBack.setOnClickListener(v -> onBackPressed());
        ivClear.setOnClickListener(v -> etSearch.setText(""));
        
        if (fabCart != null) {
            fabCart.setOnClickListener(v -> {
                startActivity(new Intent(this, CartActivity.class));
            });
        }

        if (swipeRefreshLayout != null) {
            swipeRefreshLayout.setColorSchemeColors(ContextCompat.getColor(this, R.color.primary_blue));
            swipeRefreshLayout.setOnRefreshListener(() -> {
                // Tải lại dữ liệu
                loadProductsFromFirebase();
                
                // Tắt hiệu ứng refresh sau 1.5 giây để người dùng thấy nó đang hoạt động
                new Handler().postDelayed(() -> {
                    if (swipeRefreshLayout.isRefreshing()) {
                        swipeRefreshLayout.setRefreshing(false);
                    }
                }, 1500);
            });
        }
    }

    private void setupBanner() {
        List<Integer> bannerImages = Arrays.asList(
                R.drawable.banner4,
                R.drawable.banner2,
                R.drawable.banner3,
                R.drawable.banner1,
                R.drawable.banner5
        );

        BannerAdapter bannerAdapter = new BannerAdapter(bannerImages);
        viewPagerBanner.setAdapter(bannerAdapter);

        bannerRunnable = () -> {
            int currentItem = viewPagerBanner.getCurrentItem();
            int nextItem = (currentItem + 1) % bannerImages.size();
            viewPagerBanner.setCurrentItem(nextItem, true);
            bannerHandler.postDelayed(bannerRunnable, 3000);
        };
        bannerHandler.postDelayed(bannerRunnable, 3000);
        
        setupBannerIndicators(bannerImages.size());
    }

    private void setupBannerIndicators(int count) {
        llIndicator.removeAllViews();
        ImageView[] indicators = new ImageView[count];
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(20, 20);
        params.setMargins(8, 0, 8, 0);

        for (int i = 0; i < count; i++) {
            indicators[i] = new ImageView(this);
            indicators[i].setImageResource(R.drawable.bg_circle_dark);
            indicators[i].setAlpha(0.5f);
            llIndicator.addView(indicators[i], params);
        }
        if (indicators.length > 0) indicators[0].setAlpha(1.0f);

        viewPagerBanner.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                for (int i = 0; i < count; i++) {
                    indicators[i].setAlpha(i == position ? 1.0f : 0.5f);
                }
            }
        });
    }

    private void setupCategoryButtons() {
        for (int i = 0; i < llCategories.getChildCount(); i++) {
            View child = llCategories.getChildAt(i);
            if (child instanceof MaterialButton) {
                MaterialButton btn = (MaterialButton) child;
                btn.setOnClickListener(v -> {
                    String category = btn.getText().toString();
                    if (!category.equals(currentCategory)) {
                        currentCategory = category;
                        updateCategoryUI();
                        applyFilters();
                    }
                });
            }
        }
        updateCategoryUI();
    }

    private void updateCategoryUI() {
        int activeColor = ContextCompat.getColor(this, R.color.primary_blue);
        int inactiveColor = ContextCompat.getColor(this, R.color.category_unselected);
        int activeTextColor = ContextCompat.getColor(this, R.color.white);
        int inactiveTextColor = ContextCompat.getColor(this, R.color.secondary_text);

        for (int i = 0; i < llCategories.getChildCount(); i++) {
            View child = llCategories.getChildAt(i);
            if (child instanceof MaterialButton) {
                MaterialButton btn = (MaterialButton) child;
                if (btn.getText().toString().equalsIgnoreCase(currentCategory)) {
                    btn.setBackgroundTintList(ColorStateList.valueOf(activeColor));
                    btn.setTextColor(activeTextColor);
                } else {
                    btn.setBackgroundTintList(ColorStateList.valueOf(inactiveColor));
                    btn.setTextColor(inactiveTextColor);
                }
            }
        }
    }

    private void setupRecyclerView() {
        productAdapter = new ProductAdapter(this, filteredList);
        rvProducts.setLayoutManager(new GridLayoutManager(this, 2));
        rvProducts.setAdapter(productAdapter);
    }

    private void loadProductsFromFirebase() {
        SyncManager.getInstance(this).startSyncingProducts(products -> {
            runOnUiThread(() -> {
                productList.clear();
                productList.addAll(products);
                applyFilters();
                if (swipeRefreshLayout != null && swipeRefreshLayout.isRefreshing()) {
                    swipeRefreshLayout.setRefreshing(false);
                }
            });
        });
    }

    private void setupSearch() {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                ivClear.setVisibility(s.toString().isEmpty() ? View.GONE : View.VISIBLE);
                applyFilters();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void setupFilter() {
        ivFilter.setOnClickListener(v -> {
            String[] options = {"Mặc định", "Giá tăng dần", "Giá giảm dần"};
            new AlertDialog.Builder(this)
                    .setTitle("Sắp xếp theo")
                    .setSingleChoiceItems(options, currentSortOption, (dialog, which) -> {
                        currentSortOption = which;
                        applyFilters();
                        dialog.dismiss();
                    })
                    .show();
        });
    }

    private void applyFilters() {
        String query = etSearch.getText().toString().trim().toLowerCase();
        filteredList.clear();
        
        // 1. Lọc theo tên và danh mục
        for (Product p : productList) {
            boolean matchesQuery = p.name.toLowerCase().contains(query);
            boolean matchesCategory = currentCategory.equals("Tất cả") || p.category.equalsIgnoreCase(currentCategory);
            
            if (matchesQuery && matchesCategory) {
                filteredList.add(p);
            }
        }

        // 2. Sắp xếp
        if (currentSortOption == 1) { // Giá tăng dần
            Collections.sort(filteredList, (p1, p2) -> Long.compare(p1.price, p2.price));
        } else if (currentSortOption == 2) { // Giá giảm dần
            Collections.sort(filteredList, (p1, p2) -> Long.compare(p2.price, p1.price));
        }

        productAdapter.notifyDataSetChanged();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        bannerHandler.removeCallbacks(bannerRunnable);
    }
}