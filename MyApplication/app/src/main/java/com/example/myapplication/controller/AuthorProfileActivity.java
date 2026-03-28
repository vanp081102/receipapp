package com.example.myapplication.controller;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.model.AppDatabase;
import com.example.myapplication.model.Notification;
import com.example.myapplication.model.Recipe;
import com.example.myapplication.model.User;
import com.example.myapplication.model.TimeUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;
import java.util.ArrayList;
import java.util.List;

public class AuthorProfileActivity extends AppCompatActivity {

    private ImageView ivAvatar, ivBack, ivShare;
    private TextView tvName, tvRecipesCount, tvFollowingCount, tvFollowersCount;
    private MaterialButton btnFollow;
    private GridLayout glRecipes;
    private TabLayout tabLayout;
    private User author;
    private User currentUser;
    private boolean isFollowing = false;
    private DatabaseReference mDatabase;
    private String currentUserEmailEncoded, authorEmailEncoded;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_author_profile);

        author = (User) getIntent().getSerializableExtra("author");
        if (author == null) {
            finish();
            return;
        }

        mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();
        String currentEmail = FirebaseAuth.getInstance().getCurrentUser().getEmail();
        currentUserEmailEncoded = currentEmail.replace(".", ",");
        authorEmailEncoded = author.email.replace(".", ",");

        initViews();
        loadCurrentUserData();
        checkFollowStatus();
        displayAuthorData();
        setupTabs();
        loadAuthorRecipes();
        setupFollowRealtime();
    }

    private void loadCurrentUserData() {
        mDatabase.child("users").child(currentUserEmailEncoded).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                currentUser = snapshot.getValue(User.class);
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void initViews() {
        ivAvatar = findViewById(R.id.ivAuthorAvatar);
        ivBack = findViewById(R.id.ivBack);
        ivShare = findViewById(R.id.ivShare);
        tvName = findViewById(R.id.tvAuthorName);
        tvRecipesCount = findViewById(R.id.tvRecipesCount);
        tvFollowingCount = findViewById(R.id.tvFollowingCount);
        tvFollowersCount = findViewById(R.id.tvFollowersCount);
        btnFollow = findViewById(R.id.btnFollow);
        glRecipes = findViewById(R.id.glAuthorRecipes);
        tabLayout = findViewById(R.id.tabLayout);

        ivBack.setOnClickListener(v -> onBackPressed());
        ivShare.setOnClickListener(v -> Toast.makeText(this, "Chia sẻ hồ sơ", Toast.LENGTH_SHORT).show());
        
        btnFollow.setOnClickListener(v -> toggleFollow());

        if (author.email.equals(FirebaseAuth.getInstance().getCurrentUser().getEmail())) {
            btnFollow.setVisibility(View.GONE);
        }
    }

    private void setupTabs() {
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                if (tab.getPosition() == 0) {
                    loadAuthorRecipes();
                } else {
                    loadAuthorLikedRecipes();
                }
            }
            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}
            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void checkFollowStatus() {
        mDatabase.child("follows").child(currentUserEmailEncoded).child("following").child(authorEmailEncoded)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        isFollowing = snapshot.exists();
                        updateFollowButtonUI();
                    }
                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void toggleFollow() {
        if (currentUser == null) {
            Toast.makeText(this, "Đang tải dữ liệu, vui lòng thử lại sau", Toast.LENGTH_SHORT).show();
            return;
        }

        DatabaseReference followingRef = mDatabase.child("follows").child(currentUserEmailEncoded).child("following").child(authorEmailEncoded);
        DatabaseReference followerRef = mDatabase.child("follows").child(authorEmailEncoded).child("followers").child(currentUserEmailEncoded);
        DatabaseReference authorCountRef = mDatabase.child("users").child(authorEmailEncoded).child("followersCount");
        DatabaseReference userCountRef = mDatabase.child("users").child(currentUserEmailEncoded).child("followingCount");

        if (!isFollowing) {
            // Follow
            followingRef.setValue(true);
            followerRef.setValue(true);
            authorCountRef.setValue(ServerValue.increment(1));
            userCountRef.setValue(ServerValue.increment(1));
            sendFollowNotification();
        } else {
            // Unfollow
            followingRef.removeValue();
            followerRef.removeValue();
            authorCountRef.setValue(ServerValue.increment(-1));
            userCountRef.setValue(ServerValue.increment(-1));
        }
    }

    private void sendFollowNotification() {
        if (currentUser == null || author.email.equals(currentUser.email)) return;

        DatabaseReference notifRef = mDatabase.child("notifications");
        String notifId = notifRef.push().getKey();
        
        Notification notification = new Notification(
                author.email,
                currentUser.email,
                currentUser.fullName,
                currentUser.avatarPath,
                null,
                null,
                "follow"
        );
        notification.firebaseId = notifId;

        if (notifId != null) {
            notifRef.child(notifId).setValue(notification);
        }
    }

    private void setupFollowRealtime() {
        mDatabase.child("users").child(authorEmailEncoded).addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                User updatedAuthor = snapshot.getValue(User.class);
                if (updatedAuthor != null) {
                    author = updatedAuthor;
                    tvFollowersCount.setText(String.valueOf(author.followersCount));
                    tvFollowingCount.setText(String.valueOf(author.followingCount));
                    tvRecipesCount.setText(String.valueOf(author.recipesCount));
                    // Cập nhật local DB
                    new Thread(() -> AppDatabase.getInstance(AuthorProfileActivity.this).userDao().insertOrUpdate(updatedAuthor)).start();
                }
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void updateFollowButtonUI() {
        if (isFollowing) {
            btnFollow.setText("Đã follow");
            btnFollow.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.secondary_text)));
        } else {
            btnFollow.setText("Follow");
            btnFollow.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.accent_green)));
        }
    }

    private void displayAuthorData() {
        tvName.setText(author.fullName);
        tvRecipesCount.setText(String.valueOf(author.recipesCount));
        tvFollowingCount.setText(String.valueOf(author.followingCount));
        tvFollowersCount.setText(String.valueOf(author.followersCount));

        if (author.avatarPath != null && !author.avatarPath.isEmpty()) {
            Glide.with(this).load(author.avatarPath).circleCrop().placeholder(R.drawable.ic_profile).into(ivAvatar);
        }
    }

    private void loadAuthorRecipes() {
        new Thread(() -> {
            List<Recipe> results = AppDatabase.getInstance(this).recipeDao().getRecipesByAuthor(author.email);
            runOnUiThread(() -> displayRecipes(results));
        }).start();
    }

    private void loadAuthorLikedRecipes() {
        mDatabase.child("user_likes").child(authorEmailEncoded).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<Recipe> likedRecipes = new ArrayList<>();
                new Thread(() -> {
                    for (DataSnapshot ds : snapshot.getChildren()) {
                        String recipeId = ds.getKey();
                        Recipe r = AppDatabase.getInstance(AuthorProfileActivity.this).recipeDao().getRecipeByFirebaseId(recipeId);
                        if (r != null) likedRecipes.add(r);
                    }
                    runOnUiThread(() -> displayRecipes(likedRecipes));
                }).start();
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void displayRecipes(List<Recipe> recipes) {
        glRecipes.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);

        for (Recipe recipe : recipes) {
            View itemView = inflater.inflate(R.layout.item_recipe_home, glRecipes, false);
            
            ImageView ivThumb = itemView.findViewById(R.id.ivRecipeThumb);
            ImageView ivLike = itemView.findViewById(R.id.ivLike);
            TextView tvTitle = itemView.findViewById(R.id.tvRecipeTitle);
            TextView tvInfo = itemView.findViewById(R.id.tvRecipeInfo);

            tvTitle.setText(recipe.title);
            String timeAgo = TimeUtils.getTimeAgo(recipe.timestamp);
            tvInfo.setText(recipe.category + " • " + timeAgo);
            
            Glide.with(this).load(recipe.imageUri)
                    .placeholder(R.drawable.ic_launcher_background)
                    .into(ivThumb);

            updateLikeIcon(ivLike, recipe.isLiked);

            ivLike.setOnClickListener(v -> {
                recipe.isLiked = !recipe.isLiked;
                if (recipe.isLiked) {
                    recipe.likesCount++;
                } else {
                    recipe.likesCount = Math.max(0, recipe.likesCount - 1);
                }
                updateLikeIcon(ivLike, recipe.isLiked);
                
                new Thread(() -> {
                    AppDatabase.getInstance(this).recipeDao().update(recipe);
                    if (recipe.firebaseId != null) {
                        mDatabase.child("recipes").child(recipe.firebaseId).child("likesCount").setValue(recipe.likesCount);
                        String emailEncoded = FirebaseAuth.getInstance().getCurrentUser().getEmail().replace(".", ",");
                        mDatabase.child("recipe_likes").child(recipe.firebaseId).child(emailEncoded).setValue(recipe.isLiked ? true : null);
                        mDatabase.child("user_likes").child(emailEncoded).child(recipe.firebaseId).setValue(recipe.isLiked ? true : null);
                    }
                }).start();
            });

            itemView.setOnClickListener(v -> {
                Intent intent = new Intent(this, RecipeDetailActivity.class);
                intent.putExtra("recipe", recipe);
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

    private void updateLikeIcon(ImageView imageView, boolean isLiked) {
        int colorRes = isLiked ? R.color.accent_orange : R.color.secondary_text;
        imageView.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, colorRes)));
    }
}
