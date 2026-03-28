package com.example.myapplication.controller;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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
import com.example.myapplication.model.AppDatabase;
import com.example.myapplication.model.Recipe;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;
import java.util.ArrayList;
import java.util.List;

public class HomeFragment extends Fragment {

    private RecyclerView rvRecipesHome;
    private SwipeRefreshLayout swipeRefreshHome;
    private ProgressBar pbLoadingHome;
    private RecipeAdapter recipeAdapter;
    private List<Recipe> recipeList = new ArrayList<>();
    private String currentCategory = "Tất cả"; // Đây là giá trị kỹ thuật để lọc DB
    private int currentTabPosition = 0; // 0: Mới nhất, 1: Xu hướng
    private LinearLayout llCategories;
    private EditText etSearchHome;
    private TabLayout tabLayout;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        
        currentCategory = getString(R.string.all); // Khởi tạo theo ngôn ngữ hiện tại

        rvRecipesHome = view.findViewById(R.id.rvRecipesHome);
        swipeRefreshHome = view.findViewById(R.id.swipeRefreshHome);
        pbLoadingHome = view.findViewById(R.id.pbLoadingHome);
        llCategories = view.findViewById(R.id.llCategories);
        etSearchHome = view.findViewById(R.id.etSearchHome);
        tabLayout = view.findViewById(R.id.tabLayout);
        
        rvRecipesHome.setLayoutManager(new GridLayoutManager(getContext(), 2));
        recipeAdapter = new RecipeAdapter(getContext(), recipeList);
        rvRecipesHome.setAdapter(recipeAdapter);

        etSearchHome.setFocusable(false);
        etSearchHome.setOnClickListener(v -> {
            Intent intent = new Intent(getContext(), SearchActivity.class);
            startActivity(intent);
        });

        swipeRefreshHome.setColorSchemeColors(ContextCompat.getColor(requireContext(), R.color.primary_blue));
        swipeRefreshHome.setOnRefreshListener(() -> {
            loadRecipes(currentCategory, currentTabPosition, false);
        });

        setupCategoryButtons();
        setupTabLayout();
        loadRecipes(currentCategory, currentTabPosition, true);
    }

    private void setupTabLayout() {
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                currentTabPosition = tab.getPosition();
                loadRecipes(currentCategory, currentTabPosition, true);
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
                        loadRecipes(currentCategory, currentTabPosition, true);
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

    private void loadRecipes(String category, int tabPosition, boolean showCenterLoading) {
        if (showCenterLoading) {
            pbLoadingHome.setVisibility(View.VISIBLE);
        }
        
        new Thread(() -> {
            List<Recipe> recipes;
            
            // So sánh với chuỗi string resource để lọc chính xác trong DB
            String allText = getString(R.string.all);
            String teaText = getString(R.string.tea);
            String milkTeaText = getString(R.string.milk_tea);
            String toppingText = getString(R.string.topping);
            String fruitTeaText = getString(R.string.fruit_tea);
            String macchiatoText = getString(R.string.macchiato);
            String othersText = getString(R.string.others);

            // Chuyển đổi tên danh mục hiển thị sang tên danh mục chuẩn trong DB (tiếng Việt)
            String dbCategory;
            if (category.equals(allText)) dbCategory = "Tất cả";
            else if (category.equals(teaText)) dbCategory = "Trà";
            else if (category.equals(milkTeaText)) dbCategory = "Trà sữa";
            else if (category.equals(toppingText)) dbCategory = "Topping";
            else if (category.equals(fruitTeaText)) dbCategory = "Trà trái cây";
            else if (category.equals(macchiatoText)) dbCategory = "Trà kem macchiato";
            else if (category.equals(othersText)) dbCategory = "Khác";
            else dbCategory = "Tất cả";

            if (tabPosition == 0) { // Mới nhất
                if (dbCategory.equals("Tất cả")) {
                    recipes = AppDatabase.getInstance(getContext()).recipeDao().getAllRecipes();
                } else {
                    recipes = AppDatabase.getInstance(getContext()).recipeDao().getRecipesByCategory(dbCategory);
                }
            } else { // Xu hướng
                if (dbCategory.equals("Tất cả")) {
                    recipes = AppDatabase.getInstance(getContext()).recipeDao().getTrendingRecipes();
                } else {
                    recipes = AppDatabase.getInstance(getContext()).recipeDao().getTrendingRecipesByCategory(dbCategory);
                }
            }
            
            List<Recipe> finalRecipes = recipes;
            if (isAdded() && getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    recipeList.clear();
                    recipeList.addAll(finalRecipes);
                    recipeAdapter.notifyDataSetChanged();
                    
                    pbLoadingHome.setVisibility(View.GONE);
                    if (swipeRefreshHome != null) {
                        swipeRefreshHome.setRefreshing(false);
                    }
                });
            }
        }).start();
    }
}
