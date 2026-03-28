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
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import java.util.List;

public class RecipeAdapter extends RecyclerView.Adapter<RecipeAdapter.RecipeViewHolder> {

    private Context context;
    private List<Recipe> recipeList;
    private boolean isLikedTab = false;
    private DatabaseReference mDatabase;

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

        holder.ivLike.setOnClickListener(v -> {
            recipe.isLiked = !recipe.isLiked;
            if (recipe.isLiked) {
                recipe.likesCount++;
            } else {
                recipe.likesCount = Math.max(0, recipe.likesCount - 1);
            }
            updateLikeIcon(holder.ivLike, recipe.isLiked);
            
            new Thread(() -> {
                AppDatabase.getInstance(context).recipeDao().update(recipe);
                
                if (recipe.firebaseId != null) {
                    mDatabase.child("recipes").child(recipe.firebaseId).child("likesCount").setValue(recipe.likesCount);
                    
                    String encodedEmail = FirebaseAuth.getInstance().getCurrentUser().getEmail().replace(".", ",");
                    DatabaseReference likeRef = mDatabase.child("recipe_likes").child(recipe.firebaseId).child(encodedEmail);
                    if (recipe.isLiked) {
                        likeRef.setValue(true);
                    } else {
                        likeRef.removeValue();
                    }
                }

                if (isLikedTab && !recipe.isLiked) {
                    if (context instanceof android.app.Activity) {
                        ((android.app.Activity) context).runOnUiThread(() -> {
                            recipeList.remove(position);
                            notifyItemRemoved(position);
                            notifyItemRangeChanged(position, recipeList.size());
                        });
                    }
                }
            }).start();
        });

        holder.itemView.setOnClickListener(v -> {
            Intent intent = new Intent(context, RecipeDetailActivity.class);
            intent.putExtra("recipe", recipe);
            context.startActivity(intent);
        });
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
        TextView tvTitle, tvInfo;

        public RecipeViewHolder(@NonNull View itemView) {
            super(itemView);
            ivThumb = itemView.findViewById(R.id.ivRecipeThumb);
            ivLike = itemView.findViewById(R.id.ivLike);
            tvTitle = itemView.findViewById(R.id.tvRecipeTitle);
            tvInfo = itemView.findViewById(R.id.tvRecipeInfo);
        }
    }
}
