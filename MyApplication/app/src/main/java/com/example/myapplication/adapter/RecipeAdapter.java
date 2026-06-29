package com.example.myapplication.adapter;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.controller.RecipeDetailActivity;
import com.example.myapplication.model.AppDatabase;
import com.example.myapplication.model.Recipe;
import com.example.myapplication.model.TimeUtils;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RecipeAdapter extends RecyclerView.Adapter<RecipeAdapter.RecipeViewHolder> {

    private Context context;
    private List<Recipe> recipeList;
    private boolean isLikedTab = false;
    private DatabaseReference mDatabase;
    private Map<String, ValueEventListener> listeners = new HashMap<>();

    public RecipeAdapter(Context context, List<Recipe> recipeList) {
        this.context = context;
        this.recipeList = recipeList;
        this.mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();
    }

    public void setLikedTab(boolean likedTab) {
        isLikedTab = likedTab;
    }

    @NonNull
    @Override
    public RecipeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_recipe_home, parent, false);
        return new RecipeViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RecipeViewHolder holder, int position) {
        Recipe recipe = recipeList.get(position);
        holder.tvTitle.setText(recipe.title);
        
        String timeAgo = TimeUtils.getTimeAgo(recipe.timestamp);
        holder.tvInfo.setText(recipe.category + " • " + timeAgo);
        
        if (recipe.imageUri != null && !recipe.imageUri.isEmpty()) {
            Glide.with(context)
                .load(recipe.imageUri)
                .placeholder(R.drawable.ic_launcher_background)
                .into(holder.ivThumb);
        }

        updateLikeIcon(holder.ivLike, recipe.isLiked);
        holder.tvLikesCount.setText(String.valueOf(recipe.likesCount));
        holder.tvCommentsCount.setText(String.valueOf(recipe.commentsCount));

        // Realtime update cho từng bài đăng
        setupRealtimeUpdate(recipe, holder);

        holder.itemView.setOnClickListener(v -> {
            Intent intent = new Intent(context, RecipeDetailActivity.class);
            intent.putExtra("recipe", recipe);
            context.startActivity(intent);
        });
    }

    private void setupRealtimeUpdate(Recipe recipe, RecipeViewHolder holder) {
        if (recipe.firebaseId == null) return;

        // Xóa listener cũ nếu có
        if (listeners.containsKey(recipe.firebaseId)) {
            mDatabase.child("recipes").child(recipe.firebaseId).removeEventListener(listeners.get(recipe.firebaseId));
        }

        ValueEventListener recipeListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    Recipe updated = snapshot.getValue(Recipe.class);
                    if (updated != null) {
                        recipe.likesCount = updated.likesCount;
                        recipe.commentsCount = updated.commentsCount;
                        
                        holder.tvLikesCount.setText(String.valueOf(recipe.likesCount));
                        holder.tvCommentsCount.setText(String.valueOf(recipe.commentsCount));
                        
                        // Cập nhật Database máy để đồng bộ
                        new Thread(() -> AppDatabase.getInstance(context).recipeDao().update(recipe)).start();
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };

        mDatabase.child("recipes").child(recipe.firebaseId).addValueEventListener(recipeListener);
        listeners.put(recipe.firebaseId, recipeListener);
    }

    private void updateLikeIcon(ImageView imageView, boolean isLiked) {
        int colorRes = isLiked ? R.color.accent_orange : R.color.secondary_text;
        imageView.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(context, colorRes)));
    }

    @Override
    public int getItemCount() {
        return recipeList.size();
    }

    public static class RecipeViewHolder extends RecyclerView.ViewHolder {
        ImageView ivThumb, ivLike;
        TextView tvTitle, tvInfo, tvLikesCount, tvCommentsCount;

        public RecipeViewHolder(@NonNull View itemView) {
            super(itemView);
            ivThumb = itemView.findViewById(R.id.ivRecipeThumb);
            ivLike = itemView.findViewById(R.id.ivLike);
            tvTitle = itemView.findViewById(R.id.tvRecipeTitle);
            tvInfo = itemView.findViewById(R.id.tvRecipeInfo);
            tvLikesCount = itemView.findViewById(R.id.tvLikesCount);
            tvCommentsCount = itemView.findViewById(R.id.tvCommentsCount);
        }
    }
}