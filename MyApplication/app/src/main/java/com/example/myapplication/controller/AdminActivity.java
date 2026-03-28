package com.example.myapplication.controller;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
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
import com.example.myapplication.adapter.AdminRecipeAdapter;
import com.example.myapplication.adapter.UserAdapter;
import com.example.myapplication.model.AppDatabase;
import com.example.myapplication.model.AuthManager;
import com.example.myapplication.model.Recipe;
import com.example.myapplication.model.User;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AdminActivity extends AppCompatActivity implements UserAdapter.OnUserClickListener, AdminRecipeAdapter.OnRecipeClickListener {

    private static final String TAG = "AdminActivity";
    private RecyclerView rvAdmin;
    private UserAdapter userAdapter;
    private AdminRecipeAdapter recipeAdapter;
    private AuthManager authManager;
    private SearchView searchView;
    private TabLayout tabLayout;
    private SwipeRefreshLayout swipeRefreshLayout;
    private DatabaseReference mDatabase;
    private List<Recipe> allRecipes = new ArrayList<>();
    private List<User> allUsers = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin);

        authManager = AuthManager.getInstance(this);
        
        // KHỞI TẠO DATABASE
        mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();

        rvAdmin = findViewById(R.id.rvAdmin);
        searchView = findViewById(R.id.searchView);
        tabLayout = findViewById(R.id.tabLayoutAdmin);
        swipeRefreshLayout = findViewById(R.id.swipeRefreshLayout);
        ImageView ivBack = findViewById(R.id.ivBack);
        FloatingActionButton fabAdd = findViewById(R.id.fabAdd);

        ivBack.setOnClickListener(v -> logoutAndGoToStart());

        setupRecyclerView();
        setupTabs();
        setupSearch();

        swipeRefreshLayout.setOnRefreshListener(() -> {
            loadUsersRealtime();
            loadRecipesRealtime();
        });

        fabAdd.setOnClickListener(v -> Toast.makeText(this, "Chức năng thêm nhanh đang phát triển", Toast.LENGTH_SHORT).show());

        loadDataFromLocal();
        loadUsersRealtime();
        loadRecipesRealtime();
    }

    private void loadDataFromLocal() {
        new Thread(() -> {
            AppDatabase db = AppDatabase.getInstance(this);
            List<User> localUsers = db.userDao().getAllUsers();
            List<Recipe> localRecipes = db.recipeDao().getAllRecipes();
            
            runOnUiThread(() -> {
                if (localUsers != null) {
                    allUsers = new ArrayList<>(localUsers);
                    if (tabLayout.getSelectedTabPosition() == 0) userAdapter.setUserList(allUsers);
                }
                if (localRecipes != null) {
                    allRecipes = new ArrayList<>(localRecipes);
                    if (tabLayout.getSelectedTabPosition() == 1) updateRecipeAdapter(allRecipes);
                }
            });
        }).start();
    }

    private void setupRecyclerView() {
        rvAdmin.setLayoutManager(new LinearLayoutManager(this));
        userAdapter = new UserAdapter(new ArrayList<>(), this);
        recipeAdapter = new AdminRecipeAdapter(this, new ArrayList<>(), this);
        rvAdmin.setAdapter(userAdapter);
    }

    private void setupTabs() {
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                searchView.setQuery("", false);
                if (tab.getPosition() == 0) {
                    rvAdmin.setAdapter(userAdapter);
                    userAdapter.setUserList(allUsers);
                } else {
                    rvAdmin.setAdapter(recipeAdapter);
                    updateRecipeAdapter(allRecipes);
                }
            }
            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}
            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void setupSearch() {
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) { return false; }
            @Override
            public boolean onQueryTextChange(String newText) {
                if (tabLayout.getSelectedTabPosition() == 0) filterUsers(newText);
                else filterRecipes(newText);
                return true;
            }
        });
    }

    private void loadUsersRealtime() {
        swipeRefreshLayout.setRefreshing(true);
        mDatabase.child("users").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<User> users = new ArrayList<>();
                for (DataSnapshot userSnapshot : snapshot.getChildren()) {
                    User user = userSnapshot.getValue(User.class);
                    if (user != null) users.add(user);
                }
                allUsers = users;
                
                new Thread(() -> {
                    for (User u : allUsers) {
                        AppDatabase.getInstance(AdminActivity.this).userDao().insertOrUpdate(u);
                    }
                }).start();

                runOnUiThread(() -> {
                    swipeRefreshLayout.setRefreshing(false);
                    if (tabLayout.getSelectedTabPosition() == 0) userAdapter.setUserList(allUsers);
                });
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                runOnUiThread(() -> swipeRefreshLayout.setRefreshing(false));
            }
        });
    }

    private void loadRecipesRealtime() {
        mDatabase.child("recipes").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                allRecipes.clear();
                for (DataSnapshot postSnapshot : snapshot.getChildren()) {
                    Recipe recipe = postSnapshot.getValue(Recipe.class);
                    if (recipe != null) {
                        recipe.firebaseId = postSnapshot.getKey();
                        allRecipes.add(recipe);
                    }
                }
                runOnUiThread(() -> {
                    if (tabLayout.getSelectedTabPosition() == 1) updateRecipeAdapter(allRecipes);
                });
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void updateRecipeAdapter(List<Recipe> recipes) {
        List<Recipe> sorted = new ArrayList<>(recipes);
        Collections.sort(sorted, (r1, r2) -> (r1.category != null ? r1.category : "").compareTo(r2.category != null ? r2.category : ""));
        recipeAdapter.setRecipeList(sorted);
    }

    private void filterUsers(String query) {
        List<User> filtered = new ArrayList<>();
        for (User u : allUsers) {
            if (u.email.toLowerCase().contains(query.toLowerCase()) || 
                (u.fullName != null && u.fullName.toLowerCase().contains(query.toLowerCase()))) {
                filtered.add(u);
            }
        }
        userAdapter.setUserList(filtered);
    }

    private void filterRecipes(String query) {
        List<Recipe> filtered = new ArrayList<>();
        for (Recipe r : allRecipes) {
            if (r.title.toLowerCase().contains(query.toLowerCase()) || r.authorEmail.toLowerCase().contains(query.toLowerCase())) {
                filtered.add(r);
            }
        }
        updateRecipeAdapter(filtered);
    }

    @Override
    public void onDeleteClick(Recipe recipe) {
        new AlertDialog.Builder(this)
                .setTitle("Xóa bài đăng")
                .setMessage("Bạn có chắc muốn xóa bài: " + recipe.title + "?")
                .setPositiveButton("Xóa", (d, w) -> {
                    if (recipe.firebaseId != null) {
                        mDatabase.child("recipes").child(recipe.firebaseId).removeValue()
                            .addOnSuccessListener(aVoid -> {
                                new Thread(() -> AppDatabase.getInstance(this).recipeDao().delete(recipe)).start();
                                Toast.makeText(this, "Đã xóa bài trên Firebase", Toast.LENGTH_SHORT).show();
                            })
                            .addOnFailureListener(e -> Toast.makeText(this, "Lỗi Firebase: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                    }
                })
                .setNegativeButton("Hủy", null).show();
    }

    @Override
    public void onItemClick(Recipe recipe) {
        Intent intent = new Intent(this, RecipeDetailActivity.class);
        intent.putExtra("recipe", recipe);
        startActivity(intent);
    }

    @Override
    public void onEditClick(User user) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Sửa thông tin");
        View view = getLayoutInflater().inflate(R.layout.dialog_edit_user_admin, null);
        android.widget.EditText etName = view.findViewById(R.id.etEditFullName);
        android.widget.EditText etUsername = view.findViewById(R.id.etEditUsername);
        android.widget.EditText etPass = view.findViewById(R.id.etEditPassword);
        
        etName.setText(user.fullName);
        etUsername.setText(user.username);
        etPass.setText(user.password);
        builder.setView(view);

        builder.setPositiveButton("Lưu", (d, w) -> {
            user.fullName = etName.getText().toString().trim();
            user.username = etUsername.getText().toString().trim();
            user.password = etPass.getText().toString().trim();
            authManager.updateUser(user);
            Toast.makeText(this, "Đã cập nhật", Toast.LENGTH_SHORT).show();
        });
        builder.setNegativeButton("Hủy", null).show();
    }

    @Override
    public void onLockClick(User user) {
        user.isLocked = !user.isLocked;
        authManager.updateUser(user);
        Toast.makeText(this, user.isLocked ? "Đã khóa" : "Đã mở khóa", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onDeleteClick(User user) {
        new AlertDialog.Builder(this)
                .setTitle("Xóa người dùng")
                .setMessage("Xóa tài khoản " + user.email + " và tất cả dữ liệu liên quan?")
                .setPositiveButton("Xóa", (d, w) -> {
                    // Xóa User trên Firebase
                    String encodedEmail = user.email.replace(".", ",");
                    mDatabase.child("users").child(encodedEmail).removeValue()
                        .addOnSuccessListener(aVoid -> {
                            // Sau khi xóa User, tìm và xóa các bài đăng của User này
                            mDatabase.child("recipes").addListenerForSingleValueEvent(new ValueEventListener() {
                                @Override
                                public void onDataChange(@NonNull DataSnapshot snapshot) {
                                    for (DataSnapshot ds : snapshot.getChildren()) {
                                        Recipe r = ds.getValue(Recipe.class);
                                        if (r != null && user.email.equals(r.authorEmail)) {
                                            ds.getRef().removeValue();
                                        }
                                    }
                                }
                                @Override
                                public void onCancelled(@NonNull DatabaseError error) {}
                            });
                            
                            // Xóa local
                            new Thread(() -> authManager.deleteUser(user)).start();
                            Toast.makeText(this, "Đã xóa người dùng thành công", Toast.LENGTH_SHORT).show();
                        })
                        .addOnFailureListener(e -> Toast.makeText(this, "Lỗi xóa: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                })
                .setNegativeButton("Hủy", null).show();
    }

    private void logoutAndGoToStart() {
        Intent intent = new Intent(AdminActivity.this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    public void onBackPressed() { logoutAndGoToStart(); }
}
