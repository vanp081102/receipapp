package com.example.myapplication.controller;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.model.AppDatabase;
import com.example.myapplication.model.AuthManager;
import com.example.myapplication.model.Notification;
import com.example.myapplication.model.Recipe;
import com.example.myapplication.model.User;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;

public class RecipeDetailActivity extends AppCompatActivity {

    private static final String TAG = "RecipeDetailActivity";
    private ImageView ivRecipe, ivAuthor, ivLikeDetail;
    private TextView tvTitle, tvCategoryDuration, tvAuthorName, tvLikes, tvDescription, tvFollowDetail;
    private LinearLayout layoutIngredients, layoutSteps;
    private Recipe recipe;
    private DatabaseReference recipeRef;
    private ValueEventListener recipeListener;
    private User currentUser;
    private User authorUser;
    private boolean isCurrentlyLiked = false;
    private boolean isFollowing = false;
    private DatabaseReference mDatabase;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recipe_detail);

        mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();

        try {
            initViews();
            setupToolbar();
            
            recipe = (Recipe) getIntent().getSerializableExtra("recipe");
            if (recipe == null) {
                Toast.makeText(this, "Không tìm thấy dữ liệu bài đăng", Toast.LENGTH_SHORT).show();
                finish();
                return;
            }

            loadCurrentUser();
            displayRecipeDetails();
            checkInitialLikeStatus();
            setupLikeLogic();
            setupRealtimeUpdate();
            setupFollowLogic();
        } catch (Exception e) {
            Log.e(TAG, "Lỗi onCreate: " + e.getMessage());
            Toast.makeText(this, "Lỗi khi mở bài đăng: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void loadCurrentUser() {
        FirebaseUser fUser = FirebaseAuth.getInstance().getCurrentUser();
        if (fUser == null) return;
        
        String email = fUser.getEmail();
        new Thread(() -> {
            currentUser = AppDatabase.getInstance(this).userDao().getUserByEmail(email);
        }).start();
    }

    private void initViews() {
        ivRecipe = findViewById(R.id.ivRecipe);
        ivAuthor = findViewById(R.id.ivAuthor);
        ivLikeDetail = findViewById(R.id.ivLikeDetail);
        tvTitle = findViewById(R.id.tvTitle);
        tvCategoryDuration = findViewById(R.id.tvCategoryDuration);
        tvAuthorName = findViewById(R.id.tvAuthorName);
        tvLikes = findViewById(R.id.tvLikes);
        tvDescription = findViewById(R.id.tvDescription);
        tvFollowDetail = findViewById(R.id.tvFollowDetail);
        layoutIngredients = findViewById(R.id.layoutIngredients);
        layoutSteps = findViewById(R.id.layoutSteps);
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }
        toolbar.setNavigationOnClickListener(v -> onBackPressed());
    }

    private void checkInitialLikeStatus() {
        FirebaseUser fUser = FirebaseAuth.getInstance().getCurrentUser();
        if (fUser == null || recipe.firebaseId == null) return;
        
        String encodedEmail = fUser.getEmail().replace(".", ",");
        DatabaseReference likeRef = mDatabase.child("user_likes").child(encodedEmail).child(recipe.firebaseId);

        likeRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                isCurrentlyLiked = snapshot.exists();
                if (recipe.isLiked != isCurrentlyLiked) {
                    recipe.isLiked = isCurrentlyLiked;
                    new Thread(() -> AppDatabase.getInstance(RecipeDetailActivity.this).recipeDao().update(recipe)).start();
                }
                updateLikeIcon();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.w(TAG, "Lỗi checkLikeStatus: " + error.getMessage());
            }
        });
    }

    private void setupLikeLogic() {
        ivLikeDetail.setOnClickListener(v -> {
            FirebaseUser fUser = FirebaseAuth.getInstance().getCurrentUser();
            if (fUser == null || recipe.firebaseId == null) {
                Toast.makeText(this, "Bạn cần đăng nhập để Like", Toast.LENGTH_SHORT).show();
                return;
            }
            
            String encodedEmail = fUser.getEmail().replace(".", ",");
            String authorEmailEncoded = recipe.authorEmail.replace(".", ",");
            
            DatabaseReference userLikeRef = mDatabase.child("user_likes").child(encodedEmail).child(recipe.firebaseId);
            DatabaseReference recipeLikeRef = mDatabase.child("recipe_likes").child(recipe.firebaseId).child(encodedEmail);
            DatabaseReference recipeCountRef = mDatabase.child("recipes").child(recipe.firebaseId).child("likesCount");
            DatabaseReference authorTotalLikesRef = mDatabase.child("users").child(authorEmailEncoded).child("totalLikesReceived");

            isCurrentlyLiked = !isCurrentlyLiked;
            recipe.isLiked = isCurrentlyLiked;

            if (isCurrentlyLiked) {
                userLikeRef.setValue(true).addOnFailureListener(e -> showPermissionError());
                recipeLikeRef.setValue(true);
                recipeCountRef.setValue(ServerValue.increment(1));
                authorTotalLikesRef.setValue(ServerValue.increment(1));
                recipe.likesCount++;
                sendLikeNotification();
            } else {
                userLikeRef.removeValue().addOnFailureListener(e -> showPermissionError());
                recipeLikeRef.removeValue();
                recipeCountRef.setValue(ServerValue.increment(-1));
                authorTotalLikesRef.setValue(ServerValue.increment(-1));
                recipe.likesCount = Math.max(0, recipe.likesCount - 1);
            }
            
            new Thread(() -> AppDatabase.getInstance(this).recipeDao().update(recipe)).start();
            updateLikeIcon();
            tvLikes.setText(String.valueOf(recipe.likesCount));
        });
    }

    private void setupFollowLogic() {
        FirebaseUser fUser = FirebaseAuth.getInstance().getCurrentUser();
        if (fUser == null || recipe.authorEmail == null) return;
        
        if (fUser.getEmail().equals(recipe.authorEmail)) {
            tvFollowDetail.setVisibility(View.GONE);
            return;
        }

        String currentUserEncoded = fUser.getEmail().replace(".", ",");
        String authorEmailEncoded = recipe.authorEmail.replace(".", ",");

        mDatabase.child("follows").child(currentUserEncoded).child("following").child(authorEmailEncoded)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        isFollowing = snapshot.exists();
                        updateFollowUI();
                    }
                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        Log.w(TAG, "Lỗi followListener: " + error.getMessage());
                    }
                });

        tvFollowDetail.setOnClickListener(v -> {
            DatabaseReference followingRef = mDatabase.child("follows").child(currentUserEncoded).child("following").child(authorEmailEncoded);
            DatabaseReference followerRef = mDatabase.child("follows").child(authorEmailEncoded).child("followers").child(currentUserEncoded);
            DatabaseReference authorCountRef = mDatabase.child("users").child(authorEmailEncoded).child("followersCount");
            DatabaseReference userCountRef = mDatabase.child("users").child(currentUserEncoded).child("followingCount");

            if (!isFollowing) {
                followingRef.setValue(true).addOnFailureListener(e -> showPermissionError());
                followerRef.setValue(true);
                authorCountRef.setValue(ServerValue.increment(1));
                userCountRef.setValue(ServerValue.increment(1));
                sendFollowNotification();
            } else {
                followingRef.removeValue().addOnFailureListener(e -> showPermissionError());
                followerRef.removeValue();
                authorCountRef.setValue(ServerValue.increment(-1));
                userCountRef.setValue(ServerValue.increment(-1));
            }
        });
    }

    private void showPermissionError() {
        Toast.makeText(this, "Lỗi: Permission Denied! Vui lòng cập nhật Firebase Rules.", Toast.LENGTH_LONG).show();
    }

    private void updateFollowUI() {
        if (isFollowing) {
            tvFollowDetail.setText("Đã follow");
            tvFollowDetail.setTextColor(ContextCompat.getColor(this, R.color.secondary_text));
        } else {
            tvFollowDetail.setText("Follow");
            tvFollowDetail.setTextColor(ContextCompat.getColor(this, R.color.accent_green));
        }
    }

    private void sendFollowNotification() {
        if (currentUser == null || authorUser == null || authorUser.email.equals(currentUser.email)) return;

        DatabaseReference notifRef = mDatabase.child("notifications");
        String notifId = notifRef.push().getKey();
        
        Notification notification = new Notification(
                authorUser.email,
                currentUser.email,
                currentUser.fullName,
                currentUser.avatarPath,
                null,
                null,
                "follow"
        );
        notification.firebaseId = notifId;

        if (notifId != null) {
            notifRef.child(notifId).setValue(notification).addOnFailureListener(e -> Log.e(TAG, "Lỗi gửi TB: " + e.getMessage()));
        }
    }

    private void sendLikeNotification() {
        if (currentUser == null || recipe.authorEmail == null || recipe.authorEmail.equals(currentUser.email)) return;

        DatabaseReference notifRef = mDatabase.child("notifications");
        String notifId = notifRef.push().getKey();
        Notification notification = new Notification(
                recipe.authorEmail,
                currentUser.email,
                currentUser.username,
                currentUser.avatarPath,
                recipe.firebaseId,
                recipe.title,
                "like"
        );
        notification.firebaseId = notifId;

        if (notifId != null) {
            notifRef.child(notifId).setValue(notification).addOnFailureListener(e -> Log.e(TAG, "Lỗi gửi TB: " + e.getMessage()));
        }
    }

    private void setupRealtimeUpdate() {
        if (recipe.firebaseId == null) return;

        recipeRef = mDatabase.child("recipes").child(recipe.firebaseId);
        recipeListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                Recipe updatedRecipe = snapshot.getValue(Recipe.class);
                if (updatedRecipe != null) {
                    recipe.likesCount = updatedRecipe.likesCount;
                    tvLikes.setText(String.valueOf(recipe.likesCount));
                }
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };
        recipeRef.addValueEventListener(recipeListener);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (recipeRef != null && recipeListener != null) {
            recipeRef.removeEventListener(recipeListener);
        }
    }

    private void updateLikeIcon() {
        int colorRes = isCurrentlyLiked ? R.color.accent_orange : R.color.secondary_text;
        ivLikeDetail.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.white)));
        ivLikeDetail.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, colorRes)));
    }

    private void displayRecipeDetails() {
        tvTitle.setText(recipe.title);
        tvCategoryDuration.setText(recipe.category);
        tvDescription.setText(recipe.description);
        tvLikes.setText(String.valueOf(recipe.likesCount));

        if (recipe.imageUri != null && !recipe.imageUri.isEmpty()) {
            Glide.with(this).load(recipe.imageUri).placeholder(R.drawable.ic_launcher_background).into(ivRecipe);
        }

        fetchAuthorInfo();

        layoutIngredients.removeAllViews();
        if (recipe.ingredients != null && !recipe.ingredients.isEmpty()) {
            String[] items = recipe.ingredients.split(";");
            for (String item : items) {
                if (!item.trim().isEmpty()) addIngredientItem(item.trim());
            }
        }

        layoutSteps.removeAllViews();
        if (recipe.steps != null && !recipe.steps.isEmpty()) {
            String[] stepsArray = recipe.steps.split(";");
            String[] stepImagesArray = recipe.stepImages != null ? recipe.stepImages.split(";") : new String[0];
            for (int i = 0; i < stepsArray.length; i++) {
                if (stepsArray[i].trim().isEmpty()) continue;
                String imgUri = (i < stepImagesArray.length) ? stepImagesArray[i].trim() : null;
                addStepItem(i + 1, stepsArray[i].trim(), imgUri);
            }
        }
    }

    private void fetchAuthorInfo() {
        if (recipe.authorEmail == null) {
            tvAuthorName.setText("Người dùng");
            return;
        }
        
        new Thread(() -> {
            authorUser = AppDatabase.getInstance(this).userDao().getUserByEmail(recipe.authorEmail);
            if (authorUser != null) {
                updateAuthorUI();
            } else {
                AuthManager.getInstance(this).syncUserFromFirebase(recipe.authorEmail, new AuthManager.AuthCallback() {
                    @Override
                    public void onSuccess(String message) {
                        new Thread(() -> {
                            authorUser = AppDatabase.getInstance(RecipeDetailActivity.this).userDao().getUserByEmail(recipe.authorEmail);
                            if (authorUser != null) updateAuthorUI();
                        }).start();
                    }
                    @Override
                    public void onFailure(String error) {
                        runOnUiThread(() -> tvAuthorName.setText("Người dùng"));
                    }
                });
            }
        }).start();
    }

    private void updateAuthorUI() {
        runOnUiThread(() -> {
            if (isFinishing() || authorUser == null) return;
            tvAuthorName.setText(formatAuthorName(authorUser.fullName));
            if (authorUser.avatarPath != null && !authorUser.avatarPath.isEmpty()) {
                Glide.with(this).load(authorUser.avatarPath).circleCrop().placeholder(R.drawable.ic_profile).into(ivAuthor);
            }
            View.OnClickListener openAuthorProfile = v -> {
                Intent intent = new Intent(this, AuthorProfileActivity.class);
                intent.putExtra("author", authorUser);
                startActivity(intent);
            };
            tvAuthorName.setOnClickListener(openAuthorProfile);
            ivAuthor.setOnClickListener(openAuthorProfile);
        });
    }

    private String formatAuthorName(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) return "Người dùng";
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length <= 1) return fullName;
        return parts[0] + " " + parts[parts.length - 1];
    }

    private void addIngredientItem(String text) {
        View view = LayoutInflater.from(this).inflate(R.layout.item_ingredient, layoutIngredients, false);
        ((TextView) view.findViewById(R.id.tvIngredient)).setText(text);
        layoutIngredients.addView(view);
    }

    private void addStepItem(int number, String description, String imageUri) {
        View view = LayoutInflater.from(this).inflate(R.layout.item_step, layoutSteps, false);
        ((TextView) view.findViewById(R.id.tvStepNumber)).setText(String.valueOf(number));
        ((TextView) view.findViewById(R.id.tvStepDescription)).setText(description);
        ImageView ivStepImage = view.findViewById(R.id.ivStepImage);
        View cvStepImage = view.findViewById(R.id.cvStepImage);

        if (imageUri != null && !imageUri.isEmpty() && !imageUri.equals("null")) {
            cvStepImage.setVisibility(View.VISIBLE);
            Glide.with(this).load(imageUri).placeholder(R.drawable.ic_launcher_background).into(ivStepImage);
        } else {
            cvStepImage.setVisibility(View.GONE);
        }
        layoutSteps.addView(view);
    }
}
