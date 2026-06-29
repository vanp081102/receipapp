package com.example.myapplication.controller;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.myapplication.R;
import com.example.myapplication.adapter.RecipeAdapter;
import com.example.myapplication.model.Recipe;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class HomeFragment extends Fragment {

    private static final String TAG = "HomeFragment";
    private RecyclerView rvRecipesHome;
    private SwipeRefreshLayout swipeRefreshHome;
    private ProgressBar pbLoadingHome;
    private RecipeAdapter recipeAdapter;
    private List<Recipe> recipeList = new ArrayList<>();
    private List<Recipe> allFirebaseRecipes = new ArrayList<>();
    private String currentCategory = "Tất cả";
    private int currentTabPosition = 0;
    private LinearLayout llCategories;
    private EditText etSearchHome;
    private TabLayout tabLayout;
    private ImageView ivNotificationHome;
    
    private DatabaseReference mDatabase;
    private ValueEventListener recipesListener;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        
        mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();
        currentCategory = getString(R.string.all);

        rvRecipesHome = view.findViewById(R.id.rvRecipesHome);
        swipeRefreshHome = view.findViewById(R.id.swipeRefreshHome);
        pbLoadingHome = view.findViewById(R.id.pbLoadingHome);
        llCategories = view.findViewById(R.id.llCategories);
        etSearchHome = view.findViewById(R.id.etSearchHome);
        tabLayout = view.findViewById(R.id.tabLayout);
        ivNotificationHome = view.findViewById(R.id.ivNotificationHome);
        
        rvRecipesHome.setLayoutManager(new GridLayoutManager(getContext(), 2));
        recipeAdapter = new RecipeAdapter(getContext(), recipeList);
        rvRecipesHome.setAdapter(recipeAdapter);

        etSearchHome.setFocusable(false);
        etSearchHome.setOnClickListener(v -> {
            Intent intent = new Intent(getContext(), SearchActivity.class);
            startActivity(intent);
        });

        ivNotificationHome.setOnClickListener(v -> {
            if (getActivity() instanceof HomeActivity) {
                ((HomeActivity) getActivity()).replaceFragment(new NotificationFragment(), true);
            }
        });

        swipeRefreshHome.setColorSchemeColors(ContextCompat.getColor(requireContext(), R.color.primary_blue));
        swipeRefreshHome.setOnRefreshListener(() -> {
            // Với Realtime Database, dữ liệu tự cập nhật, nhưng vẫn giữ pull-to-refresh cho trải nghiệm người dùng
            loadRecipesFromFirebase();
        });

        setupCategoryButtons();
        setupTabLayout();
        loadRecipesFromFirebase();
    }

    private void setupTabLayout() {
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                currentTabPosition = tab.getPosition();
                filterAndDisplayRecipes();
            }
            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}
            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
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
                        filterAndDisplayRecipes();
                    }
                });
            }
        }
    }

    private void updateCategoryUI() {
        if (!isAdded()) return;
        int activeColor = ContextCompat.getColor(requireContext(), R.color.primary_blue);
        int inactiveColor = ContextCompat.getColor(requireContext(), R.color.category_unselected);
        int activeTextColor = ContextCompat.getColor(requireContext(), R.color.white);
        int inactiveTextColor = ContextCompat.getColor(requireContext(), R.color.secondary_text);

        for (int i = 0; i < llCategories.getChildCount(); i++) {
            View child = llCategories.getChildAt(i);
            if (child instanceof MaterialButton) {
                MaterialButton btn = (MaterialButton) child;
                if (btn.getText().toString().equals(currentCategory)) {
                    btn.setBackgroundTintList(ColorStateList.valueOf(activeColor));
                    btn.setTextColor(activeTextColor);
                } else {
                    btn.setBackgroundTintList(ColorStateList.valueOf(inactiveColor));
                    btn.setTextColor(inactiveTextColor);
                }
            }
        }
    }

    private void loadRecipesFromFirebase() {
        pbLoadingHome.setVisibility(View.VISIBLE);
        
        if (recipesListener != null) {
            mDatabase.child("recipes").removeEventListener(recipesListener);
        }

        recipesListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                allFirebaseRecipes.clear();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    Recipe recipe = ds.getValue(Recipe.class);
                    if (recipe != null) {
                        if (recipe.firebaseId == null) recipe.firebaseId = ds.getKey();
                        allFirebaseRecipes.add(recipe);
                    }
                }
                filterAndDisplayRecipes();
                
                if (isAdded()) {
                    pbLoadingHome.setVisibility(View.GONE);
                    swipeRefreshHome.setRefreshing(false);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Lỗi tải Firebase: " + error.getMessage());
                if (isAdded()) {
                    pbLoadingHome.setVisibility(View.GONE);
                    swipeRefreshHome.setRefreshing(false);
                }
            }
        };

        mDatabase.child("recipes").addValueEventListener(recipesListener);
    }

    private void filterAndDisplayRecipes() {
        if (!isAdded()) return;

        List<Recipe> filteredList = new ArrayList<>();
        
        // Chuyển đổi tên category hiển thị sang tên category trong DB (nếu cần)
        String dbCategory = getDbCategoryName(currentCategory);

        for (Recipe r : allFirebaseRecipes) {
            // Lọc theo Category
            boolean categoryMatch = dbCategory.equals("Tất cả") || (r.category != null && r.category.equals(dbCategory));
            
            // Lọc theo tính hợp lệ (ít nhất phải có title)
            if (categoryMatch && r.title != null && !r.title.isEmpty()) {
                filteredList.add(r);
            }
        }

        // Sắp xếp theo Tab
        if (currentTabPosition == 0) {
            // Mới nhất (Timestamp giảm dần)
            Collections.sort(filteredList, (r1, r2) -> Long.compare(r2.timestamp, r1.timestamp));
        } else {
            // Xu hướng (LikesCount giảm dần)
            Collections.sort(filteredList, (r1, r2) -> Integer.compare(r2.likesCount, r1.likesCount));
        }

        recipeList.clear();
        recipeList.addAll(filteredList);
        recipeAdapter.notifyDataSetChanged();
    }

    private String getDbCategoryName(String displayCategory) {
        String allText = getString(R.string.all);
        String teaText = getString(R.string.tea);
        String milkTeaText = getString(R.string.milk_tea);
        String toppingText = getString(R.string.topping);
        String fruitTeaText = getString(R.string.fruit_tea);
        String macchiatoText = getString(R.string.macchiato);
        String othersText = getString(R.string.others);

        if (displayCategory.equals(allText)) return "Tất cả";
        if (displayCategory.equals(teaText)) return "Trà";
        if (displayCategory.equals(milkTeaText)) return "Trà sữa";
        if (displayCategory.equals(toppingText)) return "Topping";
        if (displayCategory.equals(fruitTeaText)) return "Trà trái cây";
        if (displayCategory.equals(macchiatoText)) return "Trà kem macchiato";
        if (displayCategory.equals(othersText)) return "Khác";
        return "Tất cả";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (recipesListener != null && mDatabase != null) {
            mDatabase.child("recipes").removeEventListener(recipesListener);
        }
    }
}
