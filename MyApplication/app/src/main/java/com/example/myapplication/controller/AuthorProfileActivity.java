package com.example.myapplication.controller;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.model.AppDatabase;
import com.example.myapplication.model.AuthManager;
import com.example.myapplication.model.Notification;
import com.example.myapplication.model.Recipe;
import com.example.myapplication.model.SyncManager;
import com.example.myapplication.model.User;
import com.example.myapplication.model.TimeUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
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
    private String currentUserEmail, authorEmail;
    private String currentUserEmailEncoded, authorEmailEncoded;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_author_profile);

        mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();
        
        author = (User) getIntent().getSerializableExtra("author");
        if (author != null) {
            setupActivity();
        } else {
            String email = getIntent().getStringExtra("authorEmail");
            if (email != null) {
                loadAuthorByEmail(email);
            } else {
                finish();
            }
        }
    }

    private void loadAuthorByEmail(String email) {
        String encodedEmail = SyncManager.getInstance(this).encodeEmail(email);
        mDatabase.child("users").child(encodedEmail).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                author = snapshot.getValue(User.class);
                if (author != null) {
                    setupActivity();
                } else {
                    Toast.makeText(AuthorProfileActivity.this, "Không tìm thấy người dùng", Toast.LENGTH_SHORT).show();
                    finish();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                finish();
            }
        });
    }

    private void setupActivity() {
        authorEmail = author.email;
        authorEmailEncoded = SyncManager.getInstance(this).encodeEmail(authorEmail);
        
        currentUserEmail = AuthManager.getInstance(this).getCurrentUserEmail(this);
        if (currentUserEmail != null) {
            currentUserEmailEncoded = SyncManager.getInstance(this).encodeEmail(currentUserEmail);
        }

        // Đồng bộ toàn bộ chỉ số khi vào profile
        SyncManager.getInstance(this).syncAllUserStats(authorEmail);

        initViews();
        loadCurrentUserData();
        checkFollowStatus();
        displayAuthorData();
        setupTabs();
        loadAuthorRecipes();
        setupFollowRealtime();
    }

    private void loadCurrentUserData() {
        if (currentUserEmailEncoded == null) return;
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

        // Click listeners for stats
        LinearLayout llFollowing = (LinearLayout) tvFollowingCount.getParent();
        LinearLayout llFollowers = (LinearLayout) tvFollowersCount.getParent();

        llFollowing.setOnClickListener(v -> {
            Intent intent = new Intent(this, UserListActivity.class);
            intent.putExtra("type", "following");
            intent.putExtra("userEmailEncoded", authorEmailEncoded);
            intent.putExtra("title", "Đang theo dõi");
            startActivity(intent);
        });

        llFollowers.setOnClickListener(v -> {
            Intent intent = new Intent(this, UserListActivity.class);
            intent.putExtra("type", "followers");
            intent.putExtra("userEmailEncoded", authorEmailEncoded);
            intent.putExtra("title", "Người theo dõi");
            startActivity(intent);
        });

        if (author.email.equals(currentUserEmail)) {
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
        if (currentUserEmailEncoded == null) return;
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
        if (currentUserEmail == null) {
            Toast.makeText(this, "Vui lòng đăng nhập để thực hiện chức năng này", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!isFollowing) {
            SyncManager.getInstance(this).followUser(currentUserEmail, authorEmail);
            sendFollowNotification();
        } else {
            SyncManager.getInstance(this).unfollowUser(currentUserEmail, authorEmail);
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
                    displayAuthorData();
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
        mDatabase.child("recipes").orderByChild("authorEmail").equalTo(author.email)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        List<Recipe> recipes = new ArrayList<>();
                        for (DataSnapshot ds : snapshot.getChildren()) {
                            Recipe r = ds.getValue(Recipe.class);
                            if (r != null) {
                                r.firebaseId = ds.getKey();
                                recipes.add(r);
                            }
                        }
                        displayRecipes(recipes);
                    }
                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void loadAuthorLikedRecipes() {
        String encodedEmail = SyncManager.getInstance(this).encodeEmail(author.email);
        mDatabase.child("user_likes").child(encodedEmail).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<Recipe> likedRecipes = new ArrayList<>();
                int totalLiked = (int) snapshot.getChildrenCount();
                if (totalLiked == 0) {
                    displayRecipes(likedRecipes);
                    return;
                }

                final int[] loadedCount = {0};
                for (DataSnapshot ds : snapshot.getChildren()) {
                    String recipeId = ds.getKey();
                    mDatabase.child("recipes").child(recipeId).addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(@NonNull DataSnapshot recipeSnapshot) {
                            Recipe r = recipeSnapshot.getValue(Recipe.class);
                            if (r != null) {
                                r.firebaseId = recipeSnapshot.getKey();
                                likedRecipes.add(r);
                            }
                            loadedCount[0]++;
                            if (loadedCount[0] == totalLiked) {
                                displayRecipes(likedRecipes);
                            }
                        }
                        @Override
                        public void onCancelled(@NonNull DatabaseError error) {
                            loadedCount[0]++;
                            if (loadedCount[0] == totalLiked) displayRecipes(likedRecipes);
                        }
                    });
                }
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
            TextView tvLikesCount = itemView.findViewById(R.id.tvLikesCount);
            TextView tvCommentsCount = itemView.findViewById(R.id.tvCommentsCount);

            tvTitle.setText(recipe.title);
            String timeAgo = TimeUtils.getTimeAgo(recipe.timestamp);
            tvInfo.setText(recipe.category + " • " + timeAgo);
            tvLikesCount.setText(String.valueOf(recipe.likesCount));
            tvCommentsCount.setText(String.valueOf(recipe.commentsCount));
            
            Glide.with(this).load(recipe.imageUri)
                    .placeholder(R.drawable.ic_launcher_background)
                    .into(ivThumb);

            // Kiểm tra trạng thái Like từ Local
            new Thread(() -> {
                Recipe localRecipe = AppDatabase.getInstance(this).recipeDao().getRecipeByFirebaseId(recipe.firebaseId);
                boolean isLiked = localRecipe != null && localRecipe.isLiked;
                runOnUiThread(() -> updateLikeIcon(ivLike, isLiked));
            }).start();

            ivLike.setOnClickListener(v -> {
                String currentEmail = AuthManager.getInstance(this).getCurrentUserEmail(this);
                if (currentEmail == null) {
                    Toast.makeText(this, "Vui lòng đăng nhập để like", Toast.LENGTH_SHORT).show();
                    return;
                }
                
                // Logic like sẽ được xử lý trong RecipeDetailActivity khi nhấn vào bài
                // Ở đây ta chỉ cho phép xem, hoặc bạn có thể thêm logic like realtime tại đây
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
