package com.example.myapplication.controller;

import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.adapter.RecipeAdapter;
import com.example.myapplication.model.Recipe;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class ScanResultActivity extends AppCompatActivity {

    private RecyclerView rvSuggestedRecipes;
    private RecipeAdapter recipeAdapter;
    private List<Recipe> suggestedRecipes;
    private TextView tvNoRecipes;
    private DatabaseReference mDatabase;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan_result);

        // Ánh xạ View
        ImageView ivResultImage = findViewById(R.id.ivResultImage);
        TextView tvResultTitle = findViewById(R.id.tvResultTitle);
        TextView tvResultDescription = findViewById(R.id.tvResultDescription);
        MaterialButton btnViewMore = findViewById(R.id.btnViewMore);
        Toolbar toolbar = findViewById(R.id.toolbar);
        rvSuggestedRecipes = findViewById(R.id.rvSuggestedRecipes);
        tvNoRecipes = findViewById(R.id.tvNoRecipes);

        // Thiết lập Toolbar
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        // Lấy dữ liệu từ Intent
        String title = getIntent().getStringExtra("title");
        String description = getIntent().getStringExtra("description");
        String imageUriString = getIntent().getStringExtra("image_uri");

        tvResultTitle.setText(title);
        tvResultDescription.setText(description != null && !description.isEmpty() ? description : "Đang cập nhật thông tin chi tiết cho nguyên liệu này...");
        
        if (imageUriString != null) {
            try {
                Uri imageUri = Uri.parse(imageUriString);
                Bitmap bitmap = MediaStore.Images.Media.getBitmap(this.getContentResolver(), imageUri);
                ivResultImage.setImageBitmap(bitmap);
            } catch (IOException e) {
                Log.e("SCAN_RESULT", "Error loading image", e);
            }
        }

        btnViewMore.setOnClickListener(v -> {
            String url = "https://www.google.com/search?q=" + Uri.encode(title + " dinh dưỡng và cách dùng");
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(intent);
        });

        // Thiết lập RecyclerView cho danh sách món ăn gợi ý
        mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();
        suggestedRecipes = new ArrayList<>();
        recipeAdapter = new RecipeAdapter(this, suggestedRecipes);
        rvSuggestedRecipes.setLayoutManager(new LinearLayoutManager(this));
        rvSuggestedRecipes.setAdapter(recipeAdapter);

        // Tìm kiếm công thức nấu ăn dựa trên tên nguyên liệu quét được
        if (title != null && !title.isEmpty()) {
            searchRecipesByIngredient(title);
        }
    }

    private void searchRecipesByIngredient(String ingredientName) {
        // Chuyển sang chữ thường để so sánh không phân biệt hoa thường
        String queryText = ingredientName.toLowerCase().trim();

        mDatabase.child("recipes").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                suggestedRecipes.clear();
                for (DataSnapshot data : snapshot.getChildren()) {
                    Recipe recipe = data.getValue(Recipe.class);
                    if (recipe != null) {
                        recipe.firebaseId = data.getKey(); // Đảm bảo gán firebaseId để Adapter hoạt động đúng
                        
                        // Kiểm tra xem tên món ăn hoặc thành phần có chứa nguyên liệu đã quét không
                        boolean matchesTitle = recipe.title != null && recipe.title.toLowerCase().contains(queryText);
                        boolean matchesIngredients = recipe.ingredients != null && recipe.ingredients.toLowerCase().contains(queryText);

                        if (matchesTitle || matchesIngredients) {
                            suggestedRecipes.add(recipe);
                        }
                    }
                }

                if (suggestedRecipes.isEmpty()) {
                    tvNoRecipes.setVisibility(View.VISIBLE);
                    rvSuggestedRecipes.setVisibility(View.GONE);
                } else {
                    tvNoRecipes.setVisibility(View.GONE);
                    rvSuggestedRecipes.setVisibility(View.VISIBLE);
                    recipeAdapter.notifyDataSetChanged();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(ScanResultActivity.this, "Lỗi khi tải dữ liệu: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }
}
