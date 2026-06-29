package com.example.myapplication.controller;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.myapplication.R;
import com.example.myapplication.adapter.AdminProductAdapter;
import com.example.myapplication.adapter.AdminRecipeAdapter;
import com.example.myapplication.adapter.UserAdapter;
import com.example.myapplication.model.AppDatabase;
import com.example.myapplication.model.AuthManager;
import com.example.myapplication.model.Product;
import com.example.myapplication.model.Recipe;
import com.example.myapplication.model.SyncManager;
import com.example.myapplication.model.User;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class AdminActivity extends AppCompatActivity implements 
        UserAdapter.OnUserClickListener, 
        AdminRecipeAdapter.OnRecipeClickListener,
        AdminProductAdapter.OnProductClickListener {

    private static final String TAG = "AdminActivity";
    private RecyclerView rvAdmin;
    private UserAdapter userAdapter;
    private AdminRecipeAdapter recipeAdapter;
    private AdminProductAdapter productAdapter;
    private AuthManager authManager;
    private SearchView searchView;
    private TabLayout tabLayout;
    private SwipeRefreshLayout swipeRefreshLayout;
    private DatabaseReference mDatabase;
    
    private List<Recipe> allRecipes = new ArrayList<>();
    private List<User> allUsers = new ArrayList<>();
    private List<Product> allProducts = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin);

        authManager = AuthManager.getInstance(this);
        mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();

        rvAdmin = findViewById(R.id.rvAdmin);
        searchView = findViewById(R.id.searchView);
        tabLayout = findViewById(R.id.tabLayoutAdmin);
        swipeRefreshLayout = findViewById(R.id.swipeRefreshLayout);
        ImageView ivBack = findViewById(R.id.ivBack);
        ImageView ivBulkUpload = findViewById(R.id.ivBulkUpload);
        FloatingActionButton fabAdd = findViewById(R.id.fabAdd);

        ivBack.setOnClickListener(v -> logoutAndGoToLogin());
        
        ivBulkUpload.setOnClickListener(v -> {
            int position = tabLayout.getSelectedTabPosition();
            if (position == 1) {
                showBulkUploadConfirm("công thức", "bulk_recipes.json");
            } else if (position == 2) {
                showBulkUploadConfirm("sản phẩm", "bulk_products.json");
            } else {
                Toast.makeText(this, "Hãy chọn tab Bài đăng hoặc Sản phẩm", Toast.LENGTH_SHORT).show();
            }
        });

        setupRecyclerView();
        setupTabs();
        setupSearch();

        swipeRefreshLayout.setOnRefreshListener(() -> {
            loadUsersRealtime();
            loadRecipesRealtime();
            loadProductsRealtime();
        });

        fabAdd.setOnClickListener(v -> {
            int position = tabLayout.getSelectedTabPosition();
            if (position == 0) {
                showAddUserDialog();
            } else if (position == 1) {
                showAddRecipeDialog();
            } else if (position == 2) {
                showAddProductDialog();
            }
        });

        loadUsersRealtime();
        loadRecipesRealtime();
        loadProductsRealtime();
    }

    private void showBulkUploadConfirm(String typeName, String fileName) {
        new AlertDialog.Builder(this)
                .setTitle("Bulk Upload " + typeName)
                .setMessage("Bạn có muốn tải lên tất cả " + typeName + " từ file " + fileName + "?")
                .setPositiveButton("Tải lên", (dialog, which) -> {
                    if (fileName.equals("bulk_recipes.json")) bulkUploadRecipes();
                    else bulkUploadProducts();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void bulkUploadRecipes() {
        try {
            String json = loadJSONFromAsset("bulk_recipes.json");
            List<Recipe> recipes = new Gson().fromJson(json, new TypeToken<List<Recipe>>(){}.getType());
            if (recipes != null && !recipes.isEmpty()) {
                Toast.makeText(this, "Đang tải lên " + recipes.size() + " công thức...", Toast.LENGTH_SHORT).show();
                SyncManager.getInstance(this).bulkUploadRecipes(recipes, (success, fails) -> {
                    runOnUiThread(() -> {
                        Toast.makeText(this, "Hoàn tất: " + success + " thành công, " + fails + " thất bại", Toast.LENGTH_LONG).show();
                        loadRecipesRealtime();
                    });
                });
            }
        } catch (Exception e) {
            Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void bulkUploadProducts() {
        try {
            String json = loadJSONFromAsset("bulk_products.json");
            List<Product> products = new Gson().fromJson(json, new TypeToken<List<Product>>(){}.getType());
            if (products != null && !products.isEmpty()) {
                Toast.makeText(this, "Đang tải lên " + products.size() + " sản phẩm...", Toast.LENGTH_SHORT).show();
                SyncManager.getInstance(this).bulkUploadProducts(products, (success, fails) -> {
                    runOnUiThread(() -> {
                        Toast.makeText(this, "Hoàn tất: " + success + " thành công, " + fails + " thất bại", Toast.LENGTH_LONG).show();
                        loadProductsRealtime();
                    });
                });
            }
        } catch (Exception e) {
            Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private String loadJSONFromAsset(String fileName) throws Exception {
        InputStream is = getAssets().open(fileName);
        int size = is.available();
        byte[] buffer = new byte[size];
        is.read(buffer);
        is.close();
        return new String(buffer, StandardCharsets.UTF_8);
    }

    private void setupRecyclerView() {
        rvAdmin.setLayoutManager(new LinearLayoutManager(this));
        userAdapter = new UserAdapter(new ArrayList<>(), this);
        recipeAdapter = new AdminRecipeAdapter(this, new ArrayList<>(), this);
        productAdapter = new AdminProductAdapter(this, new ArrayList<>(), this);
        rvAdmin.setAdapter(userAdapter);
    }

    private void setupTabs() {
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                searchView.setQuery("", false);
                switch (tab.getPosition()) {
                    case 0:
                        rvAdmin.setAdapter(userAdapter);
                        userAdapter.setUserList(allUsers);
                        break;
                    case 1:
                        rvAdmin.setAdapter(recipeAdapter);
                        updateRecipeAdapter(allRecipes);
                        break;
                    case 2:
                        rvAdmin.setAdapter(productAdapter);
                        productAdapter.setProductList(allProducts);
                        break;
                }
            }
            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}
            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void loadUsersRealtime() {
        mDatabase.child("users").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<User> users = new ArrayList<>();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    User user = ds.getValue(User.class);
                    if (user != null) {
                        if (user.email == null) user.email = ds.getKey().replace(",", ".");
                        users.add(user);
                    }
                }
                allUsers = users;
                if (tabLayout.getSelectedTabPosition() == 0) userAdapter.setUserList(allUsers);
                swipeRefreshLayout.setRefreshing(false);
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void loadRecipesRealtime() {
        mDatabase.child("recipes").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                allRecipes.clear();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    Recipe recipe = ds.getValue(Recipe.class);
                    if (recipe != null) {
                        recipe.firebaseId = ds.getKey();
                        allRecipes.add(recipe);
                    }
                }
                if (tabLayout.getSelectedTabPosition() == 1) updateRecipeAdapter(allRecipes);
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void loadProductsRealtime() {
        SyncManager.getInstance(this).startSyncingProducts(products -> {
            allProducts = products;
            runOnUiThread(() -> {
                if (tabLayout.getSelectedTabPosition() == 2) productAdapter.setProductList(allProducts);
            });
        });
    }

    private void showAddUserDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_add_user, null);
        builder.setView(view);

        EditText etEmail = view.findViewById(R.id.etEmail);
        EditText etPassword = view.findViewById(R.id.etPassword);
        EditText etFullName = view.findViewById(R.id.etFullName);

        builder.setPositiveButton("Thêm", (dialog, which) -> {
            String email = etEmail.getText().toString().trim();
            String password = etPassword.getText().toString().trim();
            String fullName = etFullName.getText().toString().trim();

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Vui lòng nhập email và mật khẩu", Toast.LENGTH_SHORT).show();
                return;
            }

            User newUser = new User(email, password, fullName);
            String encodedEmail = email.replace(".", ",");
            mDatabase.child("users").child(encodedEmail).setValue(newUser)
                    .addOnSuccessListener(aVoid -> Toast.makeText(this, "Thêm người dùng thành công", Toast.LENGTH_SHORT).show())
                    .addOnFailureListener(e -> Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        });
        builder.setNegativeButton("Hủy", null);
        builder.show();
    }

    private void showAddRecipeDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_add_recipe, null);
        builder.setView(view);

        EditText etTitle = view.findViewById(R.id.etTitle);
        EditText etCategory = view.findViewById(R.id.etCategory);
        EditText etDescription = view.findViewById(R.id.etDescription);
        EditText etImageUri = view.findViewById(R.id.etImageUri);
        EditText etIngredients = view.findViewById(R.id.etIngredients);
        EditText etSteps = view.findViewById(R.id.etSteps);

        builder.setPositiveButton("Thêm", (dialog, which) -> {
            String title = etTitle.getText().toString().trim();
            if (title.isEmpty()) {
                Toast.makeText(this, "Tiêu đề không được để trống", Toast.LENGTH_SHORT).show();
                return;
            }

            new Thread(() -> {
                Recipe recipe = new Recipe(
                        title,
                        etDescription.getText().toString(),
                        etCategory.getText().toString(),
                        0,
                        "admin@admin.com",
                        etImageUri.getText().toString(),
                        etIngredients.getText().toString(),
                        etSteps.getText().toString(),
                        "",
                        0
                );
                
                AppDatabase.getInstance(this).recipeDao().insert(recipe);
                
                DatabaseReference newRecipeRef = mDatabase.child("recipes").push();
                String firebaseKey = newRecipeRef.getKey();
                recipe.firebaseId = firebaseKey;
                recipe.timestamp = System.currentTimeMillis();

                newRecipeRef.setValue(recipe)
                        .addOnSuccessListener(aVoid -> {
                            new Thread(() -> {
                                AppDatabase.getInstance(this).recipeDao().deleteByFirebaseId(firebaseKey);
                                runOnUiThread(() -> {
                                    SyncManager.getInstance(this).recalculateRecipeCount("admin@admin.com");
                                    Toast.makeText(this, "Thêm thành công", Toast.LENGTH_SHORT).show();
                                });
                            }).start();
                        });
            }).start();
        });
        builder.setNegativeButton("Hủy", null);
        builder.show();
    }

    private void showAddProductDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_add_product, null);
        builder.setView(view);

        EditText etName = view.findViewById(R.id.etProductName);
        EditText etPrice = view.findViewById(R.id.etProductPrice);
        EditText etCategory = view.findViewById(R.id.etProductCategory);
        EditText etDescription = view.findViewById(R.id.etProductDescription);
        EditText etImage = view.findViewById(R.id.etProductImage);

        builder.setPositiveButton("Thêm", (dialog, which) -> {
            String name = etName.getText().toString().trim();
            String priceStr = etPrice.getText().toString().trim();
            long price = priceStr.isEmpty() ? 0 : Long.parseLong(priceStr);

            if (name.isEmpty()) {
                Toast.makeText(this, "Tên sản phẩm không được để trống", Toast.LENGTH_SHORT).show();
                return;
            }

            Product product = new Product(name, etDescription.getText().toString(), etCategory.getText().toString(), price, etImage.getText().toString());
            DatabaseReference newRef = mDatabase.child("products").push();
            product.firebaseId = newRef.getKey();
            newRef.setValue(product)
                    .addOnSuccessListener(aVoid -> Toast.makeText(this, "Thêm sản phẩm thành công", Toast.LENGTH_SHORT).show());
        });
        builder.setNegativeButton("Hủy", null);
        builder.show();
    }

    @Override
    public void onEditClick(Product product) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Sửa sản phẩm");
        View view = getLayoutInflater().inflate(R.layout.dialog_add_product, null);
        builder.setView(view);

        EditText etName = view.findViewById(R.id.etProductName);
        EditText etPrice = view.findViewById(R.id.etProductPrice);
        EditText etCategory = view.findViewById(R.id.etProductCategory);
        EditText etDescription = view.findViewById(R.id.etProductDescription);
        EditText etImage = view.findViewById(R.id.etProductImage);

        etName.setText(product.name);
        etPrice.setText(String.valueOf(product.price));
        etCategory.setText(product.category);
        etDescription.setText(product.description);
        etImage.setText(product.imagePath);

        builder.setPositiveButton("Cập nhật", (dialog, which) -> {
            product.name = etName.getText().toString().trim();
            String priceStr = etPrice.getText().toString().trim();
            product.price = priceStr.isEmpty() ? 0 : Long.parseLong(priceStr);
            product.category = etCategory.getText().toString().trim();
            product.description = etDescription.getText().toString().trim();
            product.imagePath = etImage.getText().toString().trim();

            if (product.firebaseId != null) {
                mDatabase.child("products").child(product.firebaseId).setValue(product)
                        .addOnSuccessListener(aVoid -> Toast.makeText(this, "Cập nhật thành công", Toast.LENGTH_SHORT).show());
            }
        });
        builder.setNegativeButton("Hủy", null).show();
    }

    @Override
    public void onDeleteClick(Product product) {
        new AlertDialog.Builder(this)
                .setTitle("Xóa sản phẩm")
                .setMessage("Xóa " + product.name + "?")
                .setPositiveButton("Xóa", (d, w) -> {
                    mDatabase.child("products").child(product.firebaseId).removeValue();
                })
                .setNegativeButton("Hủy", null).show();
    }

    @Override
    public void onLockClick(User user) {
        user.isLocked = !user.isLocked;
        String encodedEmail = user.email.replace(".", ",");
        mDatabase.child("users").child(encodedEmail).child("isLocked").setValue(user.isLocked);
        Toast.makeText(this, user.isLocked ? "Đã khóa " + user.email : "Đã mở khóa", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onEditClick(User user) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Sửa thông tin Admin");
        View view = getLayoutInflater().inflate(R.layout.dialog_edit_user_admin, null);
        EditText etName = view.findViewById(R.id.etEditFullName);
        EditText etUsername = view.findViewById(R.id.etEditUsername);
        
        etName.setText(user.fullName);
        etUsername.setText(user.username);
        builder.setView(view);

        builder.setPositiveButton("Lưu", (d, w) -> {
            user.fullName = etName.getText().toString().trim();
            user.username = etUsername.getText().toString().trim();
            String encodedEmail = user.email.replace(".", ",");
            mDatabase.child("users").child(encodedEmail).setValue(user);
        });
        builder.setNegativeButton("Hủy", null).show();
    }

    @Override
    public void onEditClick(Recipe recipe) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Sửa công thức");
        View view = getLayoutInflater().inflate(R.layout.dialog_add_recipe, null);
        builder.setView(view);

        EditText etTitle = view.findViewById(R.id.etTitle);
        EditText etCategory = view.findViewById(R.id.etCategory);
        EditText etDescription = view.findViewById(R.id.etDescription);
        EditText etImageUri = view.findViewById(R.id.etImageUri);
        EditText etIngredients = view.findViewById(R.id.etIngredients);
        EditText etSteps = view.findViewById(R.id.etSteps);

        etTitle.setText(recipe.title);
        etCategory.setText(recipe.category);
        etDescription.setText(recipe.description);
        etImageUri.setText(recipe.imageUri);
        etIngredients.setText(recipe.ingredients);
        etSteps.setText(recipe.steps);

        builder.setPositiveButton("Cập nhật", (dialog, which) -> {
            recipe.title = etTitle.getText().toString().trim();
            recipe.category = etCategory.getText().toString().trim();
            recipe.description = etDescription.getText().toString().trim();
            recipe.imageUri = etImageUri.getText().toString().trim();
            recipe.ingredients = etIngredients.getText().toString().trim();
            recipe.steps = etSteps.getText().toString().trim();

            if (recipe.firebaseId != null) {
                mDatabase.child("recipes").child(recipe.firebaseId).setValue(recipe)
                        .addOnSuccessListener(aVoid -> Toast.makeText(this, "Cập nhật thành công", Toast.LENGTH_SHORT).show());
            }
        });
        builder.setNegativeButton("Hủy", null).show();
    }

    private void setupSearch() {
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String q) { return false; }
            @Override
            public boolean onQueryTextChange(String n) {
                if (tabLayout.getSelectedTabPosition() == 0) filterUsers(n);
                else if (tabLayout.getSelectedTabPosition() == 1) filterRecipes(n);
                return true;
            }
        });
    }

    private void filterUsers(String q) {
        List<User> f = new ArrayList<>();
        for (User u : allUsers) if (u.email.contains(q) || (u.fullName != null && u.fullName.contains(q))) f.add(u);
        userAdapter.setUserList(f);
    }

    private void filterRecipes(String q) {
        List<Recipe> f = new ArrayList<>();
        for (Recipe r : allRecipes) if (r.title.contains(q)) f.add(r);
        updateRecipeAdapter(f);
    }

    private void updateRecipeAdapter(List<Recipe> recipes) {
        recipeAdapter.setRecipeList(recipes);
    }

    @Override
    public void onDeleteClick(Recipe recipe) {
        String authorEmail = recipe.authorEmail;
        mDatabase.child("recipes").child(recipe.firebaseId).removeValue()
                .addOnSuccessListener(aVoid -> {
                    SyncManager.getInstance(this).recalculateRecipeCount(authorEmail);
                    Toast.makeText(this, "Đã xóa bài đăng", Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public void onItemClick(Recipe recipe) {
        Intent intent = new Intent(this, RecipeDetailActivity.class);
        intent.putExtra("recipe", recipe);
        startActivity(intent);
    }

    @Override
    public void onDeleteClick(User user) {
        String encodedEmail = user.email.replace(".", ",");
        mDatabase.child("users").child(encodedEmail).removeValue();
    }

    @Override
    public void onBackPressed() {
        logoutAndGoToLogin();
    }

    private void logoutAndGoToLogin() {
        FirebaseAuth.getInstance().signOut();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}