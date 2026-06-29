package com.example.myapplication.controller;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.model.AppDatabase;
import com.example.myapplication.model.Product;
import com.example.myapplication.model.Recipe;
import com.example.myapplication.model.User;
import com.example.myapplication.model.TimeUtils;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ProfileFragment extends Fragment {

    private ImageView ivAvatar;
    private TextView tvName, tvUsername, tvRecipesCount, tvFollowingCount, tvFollowersCount;
    private GridLayout glRecipes;
    private TabLayout tabLayoutProfile;
    private SwipeRefreshLayout swipeRefreshProfile;
    private FirebaseAuth mAuth;
    private String currentUserEmail;
    private DatabaseReference mDatabase;
    private ValueEventListener userListener;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mAuth = FirebaseAuth.getInstance();
        mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();
        
        SharedPreferences prefs = requireContext().getSharedPreferences(LoginActivity.PREFS_NAME, Context.MODE_PRIVATE);
        currentUserEmail = prefs.getString(LoginActivity.KEY_CURRENT_USER_EMAIL, null);

        initViews(view);
        setupTabs();
        setupUserRealtimeListener();

        swipeRefreshProfile.setColorSchemeColors(ContextCompat.getColor(requireContext(), R.color.primary_blue));
        swipeRefreshProfile.setOnRefreshListener(this::refreshData);
    }

    private void refreshData() {
        int position = tabLayoutProfile.getSelectedTabPosition();
        if (position == 0) loadRecipes(true);
        else if (position == 1) loadRecipes(false);
        else loadSavedProducts();
    }

    private void setupUserRealtimeListener() {
        if (currentUserEmail == null) return;
        String encodedEmail = currentUserEmail.replace(".", ",");
        
        userListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                User user = snapshot.getValue(User.class);
                if (user != null && isAdded()) {
                    updateUserUI(user);
                    new Thread(() -> AppDatabase.getInstance(requireContext()).userDao().update(user)).start();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };
        mDatabase.child("users").child(encodedEmail).addValueEventListener(userListener);
    }

    private void updateUserUI(User user) {
        if (getActivity() != null) {
            getActivity().runOnUiThread(() -> {
                tvName.setText(user.fullName);
                tvUsername.setText(user.username);
                tvRecipesCount.setText(String.valueOf(user.recipesCount));
                tvFollowingCount.setText(String.valueOf(user.followingCount));
                tvFollowersCount.setText(String.valueOf(user.followersCount));

                if (user.avatarPath != null && !user.avatarPath.isEmpty()) {
                    Glide.with(this).load(user.avatarPath).circleCrop().placeholder(R.drawable.ic_launcher_background).into(ivAvatar);
                }
            });
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (userListener != null && currentUserEmail != null) {
            String encodedEmail = currentUserEmail.replace(".", ",");
            mDatabase.child("users").child(encodedEmail).removeEventListener(userListener);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshData();
    }

    private void initViews(View view) {
        ivAvatar = view.findViewById(R.id.ivAvatar);
        tvName = view.findViewById(R.id.tvName);
        tvUsername = view.findViewById(R.id.tvUsername);
        tvRecipesCount = view.findViewById(R.id.tvRecipesCount);
        tvFollowingCount = view.findViewById(R.id.tvFollowingCount);
        tvFollowersCount = view.findViewById(R.id.tvFollowersCount);
        glRecipes = view.findViewById(R.id.glRecipes);
        tabLayoutProfile = view.findViewById(R.id.tabLayoutProfile);
        swipeRefreshProfile = view.findViewById(R.id.swipeRefreshProfile);
        
        ImageView ivMenu = view.findViewById(R.id.ivMenu);
        ivMenu.setOnClickListener(v -> showPopupMenu(v));

        LinearLayout llFollowing = (LinearLayout) tvFollowingCount.getParent();
        LinearLayout llFollowers = (LinearLayout) tvFollowersCount.getParent();

        llFollowing.setOnClickListener(v -> {
            if (currentUserEmail == null) return;
            Intent intent = new Intent(requireContext(), UserListActivity.class);
            intent.putExtra("type", "following");
            intent.putExtra("userEmailEncoded", currentUserEmail.replace(".", ","));
            intent.putExtra("title", "Đang theo dõi");
            startActivity(intent);
        });

        llFollowers.setOnClickListener(v -> {
            if (currentUserEmail == null) return;
            Intent intent = new Intent(requireContext(), UserListActivity.class);
            intent.putExtra("type", "followers");
            intent.putExtra("userEmailEncoded", currentUserEmail.replace(".", ","));
            intent.putExtra("title", "Người theo dõi");
            startActivity(intent);
        });
    }

    private void setupTabs() {
        tabLayoutProfile.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                refreshData();
            }
            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}
            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void loadRecipes(boolean showUserRecipes) {
        if (swipeRefreshProfile != null && !swipeRefreshProfile.isRefreshing()) {
            swipeRefreshProfile.setRefreshing(true);
        }

        new Thread(() -> {
            List<Recipe> recipes;
            if (showUserRecipes) {
                if (currentUserEmail != null) {
                    recipes = AppDatabase.getInstance(requireContext()).recipeDao().getRecipesByAuthor(currentUserEmail);
                } else {
                    recipes = new ArrayList<>();
                }
            } else {
                recipes = AppDatabase.getInstance(requireContext()).recipeDao().getLikedRecipes();
            }

            if (isAdded()) {
                requireActivity().runOnUiThread(() -> {
                    displayRecipes(recipes, !showUserRecipes);
                    if (swipeRefreshProfile != null) {
                        swipeRefreshProfile.setRefreshing(false);
                    }
                });
            }
        }).start();
    }

    private void loadSavedProducts() {
        if (currentUserEmail == null) return;
        if (swipeRefreshProfile != null && !swipeRefreshProfile.isRefreshing()) {
            swipeRefreshProfile.setRefreshing(true);
        }

        String encodedEmail = currentUserEmail.replace(".", ",");
        mDatabase.child("user_saved_products").child(encodedEmail).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<String> productIds = new ArrayList<>();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    productIds.add(ds.getKey());
                }
                fetchProducts(productIds);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (swipeRefreshProfile != null) swipeRefreshProfile.setRefreshing(false);
            }
        });
    }

    private void fetchProducts(List<String> productIds) {
        List<Product> products = new ArrayList<>();
        if (productIds.isEmpty()) {
            displayProducts(products);
            if (swipeRefreshProfile != null) swipeRefreshProfile.setRefreshing(false);
            return;
        }

        for (String id : productIds) {
            mDatabase.child("products").child(id).addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    Product p = snapshot.getValue(Product.class);
                    if (p != null) {
                        p.firebaseId = snapshot.getKey();
                        products.add(p);
                    }
                    if (products.size() == productIds.size()) {
                        displayProducts(products);
                        if (swipeRefreshProfile != null) swipeRefreshProfile.setRefreshing(false);
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {}
            });
        }
    }

    private void displayRecipes(List<Recipe> recipes, boolean isLikedTab) {
        glRecipes.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());

        for (Recipe recipe : recipes) {
            View itemView = inflater.inflate(R.layout.item_recipe_home, glRecipes, false);
            
            ImageView ivThumb = itemView.findViewById(R.id.ivRecipeThumb);
            ImageView ivLike = itemView.findViewById(R.id.ivLike);
            TextView tvTitle = itemView.findViewById(R.id.tvRecipeTitle);
            TextView tvInfo = itemView.findViewById(R.id.tvRecipeInfo);
            TextView tvLikesCount = itemView.findViewById(R.id.tvLikesCount);

            tvTitle.setText(recipe.title);
            tvInfo.setText(recipe.category + " • " + TimeUtils.getTimeAgo(recipe.timestamp));
            if (tvLikesCount != null) tvLikesCount.setText(String.valueOf(recipe.likesCount));
            
            Glide.with(this).load(recipe.imageUri).placeholder(R.drawable.ic_launcher_background).into(ivThumb);

            int likeColor = recipe.isLiked ? R.color.accent_orange : R.color.secondary_text;
            ivLike.setImageTintList(android.content.res.ColorStateList.valueOf(ContextCompat.getColor(requireContext(), likeColor)));

            ivLike.setOnClickListener(v -> {
                recipe.isLiked = !recipe.isLiked;
                recipe.likesCount += (recipe.isLiked ? 1 : -1);
                new Thread(() -> {
                    AppDatabase.getInstance(requireContext()).recipeDao().update(recipe);
                    if (recipe.firebaseId != null) {
                        mDatabase.child("recipes").child(recipe.firebaseId).child("likesCount").setValue(recipe.likesCount);
                        String encodedEmail = currentUserEmail.replace(".", ",");
                        DatabaseReference likeRef = mDatabase.child("recipe_likes").child(recipe.firebaseId).child(encodedEmail);
                        if (recipe.isLiked) likeRef.setValue(true); else likeRef.removeValue();
                    }
                    if (isAdded()) requireActivity().runOnUiThread(() -> refreshData());
                }).start();
            });

            itemView.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), RecipeDetailActivity.class);
                intent.putExtra("recipe", recipe);
                startActivity(intent);
            });

            if (!isLikedTab) {
                itemView.setOnLongClickListener(v -> {
                    showRecipeOptions(recipe);
                    return true;
                });
            }

            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = 0;
            params.height = GridLayout.LayoutParams.WRAP_CONTENT;
            params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            params.setMargins(8, 8, 8, 8);
            itemView.setLayoutParams(params);
            glRecipes.addView(itemView);
        }
    }

    private void showRecipeOptions(Recipe recipe) {
        String[] options = {"Chỉnh sửa công thức", "Xóa bài đăng"};
        new AlertDialog.Builder(requireContext())
                .setTitle("Tùy chọn bài đăng")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        Intent intent = new Intent(requireContext(), UploadActivity.class);
                        intent.putExtra("edit_recipe", recipe);
                        startActivity(intent);
                    } else {
                        showDeleteConfirmation(recipe);
                    }
                })
                .show();
    }

    private void showDeleteConfirmation(Recipe recipe) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Xóa bài đăng")
                .setMessage("Bạn có chắc chắn muốn xóa công thức này khỏi hệ thống?")
                .setPositiveButton("Xóa", (dialog, which) -> deleteRecipe(recipe))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void deleteRecipe(Recipe recipe) {
        new Thread(() -> {
            try {
                AppDatabase.getInstance(requireContext()).recipeDao().delete(recipe);
                if (recipe.firebaseId != null) {
                    mDatabase.child("recipes").child(recipe.firebaseId).removeValue();
                }
                if (isAdded()) {
                    int count = AppDatabase.getInstance(requireContext()).recipeDao().getRecipesCountByAuthor(currentUserEmail);
                    mDatabase.child("users").child(currentUserEmail.replace(".", ",")).child("recipesCount").setValue(count);
                    
                    requireActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), "Đã xóa bài đăng thành công", Toast.LENGTH_SHORT).show();
                        loadRecipes(true);
                    });
                }
            } catch (Exception e) {
                if (isAdded()) {
                    requireActivity().runOnUiThread(() -> 
                        Toast.makeText(requireContext(), "Lỗi khi xóa: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                }
            }
        }).start();
    }

    private void displayProducts(List<Product> products) {
        glRecipes.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());

        for (Product product : products) {
            View itemView = inflater.inflate(R.layout.item_product, glRecipes, false);
            
            ImageView ivThumb = itemView.findViewById(R.id.ivProductThumb);
            TextView tvTitle = itemView.findViewById(R.id.tvProductTitle);
            TextView tvInfo = itemView.findViewById(R.id.tvProductInfo);
            TextView tvPrice = itemView.findViewById(R.id.tvProductPrice);

            tvTitle.setText(product.name);
            tvInfo.setText(product.category);
            
            NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale("vi", "VN"));
            tvPrice.setText(formatter.format(product.price));

            Glide.with(this).load(product.imagePath).placeholder(R.drawable.drink).into(ivThumb);

            itemView.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), ProductDetailActivity.class);
                intent.putExtra("product_id", product.firebaseId);
                intent.putExtra("product_name", product.name);
                intent.putExtra("product_category", product.category);
                intent.putExtra("product_price", product.price);
                intent.putExtra("product_description", product.description);
                intent.putExtra("product_image", product.imagePath);
                startActivity(intent);
            });

            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = 0;
            params.height = GridLayout.LayoutParams.WRAP_CONTENT;
            params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            params.setMargins(8, 8, 8, 8);
            itemView.setLayoutParams(params);
            glRecipes.addView(itemView);
        }
    }

    private void showPopupMenu(View view) {
        PopupMenu popup = new PopupMenu(requireContext(), view);
        popup.getMenuInflater().inflate(R.menu.profile_menu, popup.getMenu());
        popup.setOnMenuItemClickListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.menu_edit_profile) {
                startActivity(new Intent(requireContext(), EditProfileActivity.class));
                return true;
            } else if (itemId == R.id.menu_order_history) {
                startActivity(new Intent(requireContext(), OrderHistoryActivity.class));
                return true;
            } else if (itemId == R.id.menu_language) {
                showLanguageDialog();
                return true;
            } else if (itemId == R.id.menu_logout) {
                handleLogout();
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void showLanguageDialog() {
        String[] languages = {"Tiếng Việt", "English", "中文 (Chinese)"};
        String[] langCodes = {"vi", "en", "zh"};
        new AlertDialog.Builder(requireContext()).setTitle(R.string.select_language)
                .setItems(languages, (dialog, which) -> setLocale(langCodes[which])).show();
    }

    private void setLocale(String langCode) {
        Locale locale = new Locale(langCode);
        Locale.setDefault(locale);
        Resources resources = getResources();
        Configuration config = resources.getConfiguration();
        DisplayMetrics dm = resources.getDisplayMetrics();
        config.setLocale(locale);
        resources.updateConfiguration(config, dm);
        SharedPreferences langPrefs = requireContext().getSharedPreferences("Settings", Context.MODE_PRIVATE);
        langPrefs.edit().putString("My_Lang", langCode).apply();
        Intent intent = new Intent(requireContext(), HomeActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        requireActivity().finish();
    }

    private void handleLogout() {
        new AlertDialog.Builder(requireContext()).setTitle(R.string.logout).setMessage(R.string.confirm_logout)
                .setPositiveButton(R.string.logout, (dialog, which) -> {
                    mAuth.signOut();
                    SharedPreferences prefs = requireContext().getSharedPreferences(LoginActivity.PREFS_NAME, Context.MODE_PRIVATE);
                    prefs.edit().putBoolean(LoginActivity.KEY_IS_LOGGED_IN, false).remove(LoginActivity.KEY_CURRENT_USER_EMAIL).apply();
                    Intent intent = new Intent(requireContext(), LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    requireActivity().finish();
                }).setNegativeButton(R.string.cancel, null).show();
    }
}
