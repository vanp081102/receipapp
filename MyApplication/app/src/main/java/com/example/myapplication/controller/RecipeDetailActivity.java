package com.example.myapplication.controller;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.adapter.CommentAdapter;
import com.example.myapplication.model.AppDatabase;
import com.example.myapplication.model.Comment;
import com.example.myapplication.model.Product;
import com.example.myapplication.model.Recipe;
import com.example.myapplication.model.SyncManager;
import com.example.myapplication.model.User;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class RecipeDetailActivity extends AppCompatActivity implements CommentAdapter.OnCommentActionListener {

    private static final String TAG = "RecipeDetailActivity";
    private ImageView ivRecipe, ivAuthor, ivLikeDetail, ivTranslate, ivSendComment;
    private TextView tvTitle, tvCategoryDuration, tvAuthorName, tvLikes, tvDescription, tvFollowDetail, tvReplyTarget, tvCommentTitle;
    private EditText etComment;
    private LinearLayout layoutIngredients, layoutSteps;
    private RecyclerView rvComments;
    private Recipe recipe;
    private User currentUser;
    private User authorUser;
    private boolean isCurrentlyLiked = false;
    private boolean isFollowing = false;
    private DatabaseReference mDatabase;
    
    private CommentAdapter commentAdapter;
    private List<Comment> commentList = new ArrayList<>();
    private String replyingToId = null;
    private Comment editingComment = null;
    
    private Translator translator;
    private boolean isTranslatorReady = false;
    private boolean isTranslated = false;
    private String targetLangCode = "vi";
    
    private List<Product> allProducts = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        applyLocale();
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

            fetchAllProducts();
            syncLikeStatusFromLocal();
            displayRecipeDetails();
            prepareTranslator();
            loadCurrentUser();
            checkInitialLikeStatus();
            setupLikeLogic();
            setupRealtimeUpdate();
            setupFollowLogic();
            setupCommentSection();

            ivTranslate.setOnClickListener(v -> {
                if (targetLangCode.equals("vi")) {
                    Toast.makeText(this, "Vui lòng chọn ngôn ngữ Anh hoặc Trung trong cài đặt để dịch", Toast.LENGTH_SHORT).show();
                    return;
                }
                
                if (!isTranslatorReady) {
                    Toast.makeText(this, "Đang tải bộ dịch, vui lòng đợi...", Toast.LENGTH_SHORT).show();
                    return;
                }

                if (!isTranslated) {
                    translateAllContent();
                    ivTranslate.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.white)));
                    ivTranslate.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.accent_green)));
                    isTranslated = true;
                } else {
                    displayRecipeDetails();
                    ivTranslate.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.accent_green)));
                    ivTranslate.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.white)));
                    isTranslated = false;
                }
            });

        } catch (Exception e) {
            Log.e(TAG, "Lỗi onCreate: " + e.getMessage());
            finish();
        }
    }

    private void setupCommentSection() {
        rvComments.setLayoutManager(new LinearLayoutManager(this));
        commentAdapter = new CommentAdapter(this, commentList, recipe.authorEmail, this);
        rvComments.setAdapter(commentAdapter);

        loadComments();

        ivSendComment.setOnClickListener(v -> {
            String content = etComment.getText().toString().trim();
            if (TextUtils.isEmpty(content)) return;

            if (editingComment != null) {
                updateComment(editingComment, content);
            } else {
                postComment(content);
            }
        });
    }

    private void loadComments() {
        if (recipe.firebaseId == null) return;
        mDatabase.child("comments").child(recipe.firebaseId).addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                commentList.clear();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    Comment c = ds.getValue(Comment.class);
                    if (c != null) {
                        c.id = ds.getKey();
                        commentList.add(c);
                    }
                }
                // Sort by time: newest first for main comments
                Collections.sort(commentList, (c1, c2) -> Long.compare(c2.timestamp, c1.timestamp));
                commentAdapter.setComments(commentList);
                
                // Update comment count on UI
                int count = 0;
                for (Comment c : commentList) {
                    count++;
                }
                tvCommentTitle.setText("Bình luận (" + count + ")");
                mDatabase.child("recipes").child(recipe.firebaseId).child("commentsCount").setValue(count);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void postComment(String content) {
        FirebaseUser fUser = FirebaseAuth.getInstance().getCurrentUser();
        if (fUser == null) return;

        String commentId = mDatabase.child("comments").child(recipe.firebaseId).push().getKey();
        if (commentId == null) return;

        Comment newComment = new Comment(
                commentId,
                recipe.firebaseId,
                fUser.getEmail(),
                currentUser != null ? currentUser.fullName : fUser.getEmail(),
                currentUser != null ? currentUser.avatarPath : null,
                content,
                System.currentTimeMillis()
        );
        newComment.parentId = replyingToId;

        mDatabase.child("comments").child(recipe.firebaseId).child(commentId).setValue(newComment)
                .addOnSuccessListener(aVoid -> {
                    etComment.setText("");
                    replyingToId = null;
                    tvReplyTarget.setVisibility(View.GONE);
                });
    }

    private void updateComment(Comment comment, String newContent) {
        mDatabase.child("comments").child(recipe.firebaseId).child(comment.id).child("content").setValue(newContent)
                .addOnSuccessListener(aVoid -> {
                    etComment.setText("");
                    editingComment = null;
                    Toast.makeText(this, "Đã cập nhật bình luận", Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public void onReply(Comment comment) {
        replyingToId = comment.id;
        tvReplyTarget.setText("Đang trả lời: " + comment.userName);
        tvReplyTarget.setVisibility(View.VISIBLE);
        etComment.requestFocus();
    }

    @Override
    public void onLike(Comment comment) {
        FirebaseUser fUser = FirebaseAuth.getInstance().getCurrentUser();
        if (fUser == null) return;
        String encodedEmail = fUser.getEmail().replace(".", ",");

        DatabaseReference commentRef = mDatabase.child("comments").child(recipe.firebaseId).child(comment.id);
        boolean isCurrentlyLiked = comment.likedBy != null && comment.likedBy.containsKey(encodedEmail);

        if (isCurrentlyLiked) {
            commentRef.child("likedBy").child(encodedEmail).removeValue();
            commentRef.child("likesCount").setValue(ServerValue.increment(-1));
        } else {
            commentRef.child("likedBy").child(encodedEmail).setValue(true);
            commentRef.child("likesCount").setValue(ServerValue.increment(1));
        }
    }

    @Override
    public void onEdit(Comment comment) {
        editingComment = comment;
        etComment.setText(comment.content);
        etComment.requestFocus();
        etComment.setSelection(etComment.getText().length());
    }

    @Override
    public void onDelete(Comment comment) {
        new AlertDialog.Builder(this)
                .setTitle("Xóa bình luận")
                .setMessage("Bạn có chắc chắn muốn xóa bình luận này?")
                .setPositiveButton("Xóa", (dialog, which) -> {
                    if (comment.parentId != null) {
                        // Remove from parent's child list
                        mDatabase.child("comments").child(recipe.firebaseId).child(comment.parentId).child("childReplies").child(comment.id).removeValue();
                    }
                    mDatabase.child("comments").child(recipe.firebaseId).child(comment.id).removeValue();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    @Override
    public void onHide(Comment comment) {
        boolean newHideState = !comment.isHidden;
        mDatabase.child("comments").child(recipe.firebaseId).child(comment.id).child("isHidden").setValue(newHideState)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, newHideState ? "Đã ẩn bình luận" : "Đã hiện bình luận", Toast.LENGTH_SHORT).show();
                });
    }

    private void fetchAllProducts() {
        mDatabase.child("products").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                allProducts.clear();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    Product p = ds.getValue(Product.class);
                    if (p != null) {
                        p.firebaseId = ds.getKey();
                        allProducts.add(p);
                    }
                }
                if (recipe != null) {
                    displayIngredients();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void displayIngredients() {
        layoutIngredients.removeAllViews();
        if (recipe.ingredients != null) {
            for (String item : recipe.ingredients.split(";")) {
                if (!item.trim().isEmpty()) {
                    if (isTranslated) addIngredientItem(item.trim());
                    else addIngredientItemRaw(item.trim());
                }
            }
        }
    }

    private void translateAllContent() {
        translateText(recipe.title, tvTitle);
        translateText(recipe.description, tvDescription);
        displayIngredients();

        layoutSteps.removeAllViews();
        if (recipe.steps != null) {
            String[] stepsArray = recipe.steps.split(";");
            String[] stepImagesArray = recipe.stepImages != null ? recipe.stepImages.split(";") : new String[0];
            for (int i = 0; i < stepsArray.length; i++) {
                String imgUri = (i < stepImagesArray.length) ? stepImagesArray[i].trim() : null;
                addStepItem(i + 1, stepsArray[i].trim(), imgUri);
            }
        }
        Toast.makeText(this, "Đã dịch nội dung", Toast.LENGTH_SHORT).show();
    }

    private void prepareTranslator() {
        SharedPreferences prefs = getSharedPreferences("Settings", Context.MODE_PRIVATE);
        targetLangCode = prefs.getString("My_Lang", "vi");
        
        if (targetLangCode.equals("vi")) return;

        String targetLang;
        switch (targetLangCode) {
            case "en": targetLang = TranslateLanguage.ENGLISH; break;
            case "zh": targetLang = TranslateLanguage.CHINESE; break;
            default: return;
        }

        TranslatorOptions options = new TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.VIETNAMESE)
                .setTargetLanguage(targetLang)
                .build();
            
        translator = Translation.getClient(options);
        translator.downloadModelIfNeeded(new DownloadConditions.Builder().build())
                .addOnSuccessListener(unused -> isTranslatorReady = true);
    }

    private void translateText(String text, TextView textView) {
        if (isTranslatorReady && translator != null && text != null && !text.isEmpty()) {
            translator.translate(text).addOnSuccessListener(textView::setText);
        } else {
            textView.setText(text);
        }
    }

    private void syncLikeStatusFromLocal() {
        if (recipe.firebaseId == null) return;
        new Thread(() -> {
            Recipe localRecipe = AppDatabase.getInstance(this).recipeDao().getRecipeByFirebaseId(recipe.firebaseId);
            if (localRecipe != null) {
                recipe.isLiked = localRecipe.isLiked;
                isCurrentlyLiked = localRecipe.isLiked;
                runOnUiThread(this::updateLikeIcon);
            }
        }).start();
    }

    private void applyLocale() {
        SharedPreferences prefs = getSharedPreferences("Settings", Context.MODE_PRIVATE);
        String language = prefs.getString("My_Lang", "vi");
        Locale locale = new Locale(language);
        Locale.setDefault(locale);
        Resources resources = getResources();
        Configuration config = resources.getConfiguration();
        config.setLocale(locale);
        resources.updateConfiguration(config, resources.getDisplayMetrics());
    }

    private void initViews() {
        ivRecipe = findViewById(R.id.ivRecipe);
        ivAuthor = findViewById(R.id.ivAuthor);
        ivLikeDetail = findViewById(R.id.ivLikeDetail);
        ivTranslate = findViewById(R.id.ivTranslate);
        tvTitle = findViewById(R.id.tvTitle);
        tvCategoryDuration = findViewById(R.id.tvCategoryDuration);
        tvAuthorName = findViewById(R.id.tvAuthorName);
        tvLikes = findViewById(R.id.tvLikes);
        tvDescription = findViewById(R.id.tvDescription);
        tvFollowDetail = findViewById(R.id.tvFollowDetail);
        layoutIngredients = findViewById(R.id.layoutIngredients);
        layoutSteps = findViewById(R.id.layoutSteps);
        
        rvComments = findViewById(R.id.rvComments);
        etComment = findViewById(R.id.etComment);
        ivSendComment = findViewById(R.id.ivSendComment);
        tvReplyTarget = findViewById(R.id.tvReplyTarget);
        tvCommentTitle = findViewById(R.id.tvCommentTitle);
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
        mDatabase.child("user_likes").child(encodedEmail).child(recipe.firebaseId)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        isCurrentlyLiked = snapshot.exists();
                        updateLikeIcon();
                    }
                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void setupLikeLogic() {
        ivLikeDetail.setOnClickListener(v -> {
            FirebaseUser fUser = FirebaseAuth.getInstance().getCurrentUser();
            if (fUser == null) return;
            
            String encodedEmail = fUser.getEmail().replace(".", ",");
            isCurrentlyLiked = !isCurrentlyLiked;
            
            if (isCurrentlyLiked) {
                mDatabase.child("user_likes").child(encodedEmail).child(recipe.firebaseId).setValue(true);
                mDatabase.child("recipes").child(recipe.firebaseId).child("likesCount").setValue(ServerValue.increment(1));
                recipe.likesCount++;
            } else {
                mDatabase.child("user_likes").child(encodedEmail).child(recipe.firebaseId).removeValue();
                mDatabase.child("recipes").child(recipe.firebaseId).child("likesCount").setValue(ServerValue.increment(-1));
                recipe.likesCount = Math.max(0, recipe.likesCount - 1);
            }
            updateLikeIcon();
            tvLikes.setText(String.valueOf(recipe.likesCount));
        });
    }

    private void setupFollowLogic() {
        FirebaseUser fUser = FirebaseAuth.getInstance().getCurrentUser();
        if (fUser == null || recipe.authorEmail == null || fUser.getEmail().equals(recipe.authorEmail)
                || "admin@admin.com".equals(recipe.authorEmail)) {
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
                    public void onCancelled(@NonNull DatabaseError error) {}
                });

        tvFollowDetail.setOnClickListener(v -> {
            if (!isFollowing) {
                mDatabase.child("follows").child(currentUserEncoded).child("following").child(authorEmailEncoded).setValue(true);
                mDatabase.child("follows").child(authorEmailEncoded).child("followers").child(currentUserEncoded).setValue(true);
                mDatabase.child("users").child(authorEmailEncoded).child("followersCount").setValue(ServerValue.increment(1));
                mDatabase.child("users").child(currentUserEncoded).child("followingCount").setValue(ServerValue.increment(1));
            } else {
                mDatabase.child("follows").child(currentUserEncoded).child("following").child(authorEmailEncoded).removeValue();
                mDatabase.child("follows").child(authorEmailEncoded).child("followers").child(currentUserEncoded).removeValue();
                mDatabase.child("users").child(authorEmailEncoded).child("followersCount").setValue(ServerValue.increment(-1));
                mDatabase.child("users").child(currentUserEncoded).child("followingCount").setValue(ServerValue.increment(-1));
            }
        });
    }

    private void updateFollowUI() {
        tvFollowDetail.setText(isFollowing ? "Đã follow" : "Follow");
        tvFollowDetail.setTextColor(ContextCompat.getColor(this, isFollowing ? R.color.secondary_text : R.color.accent_green));
    }

    private void setupRealtimeUpdate() {
        if (recipe.firebaseId == null) return;
        mDatabase.child("recipes").child(recipe.firebaseId).addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                Recipe updated = snapshot.getValue(Recipe.class);
                if (updated != null) {
                    recipe.likesCount = updated.likesCount;
                    recipe.commentsCount = updated.commentsCount;
                    tvLikes.setText(String.valueOf(recipe.likesCount));
                }
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (translator != null) translator.close();
    }

    private void updateLikeIcon() {
        int colorRes = isCurrentlyLiked ? R.color.accent_orange : R.color.secondary_text;
        ivLikeDetail.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, colorRes)));
    }

    private void displayRecipeDetails() {
        tvTitle.setText(recipe.title);
        tvCategoryDuration.setText(recipe.category);
        tvDescription.setText(recipe.description);
        tvLikes.setText(String.valueOf(recipe.likesCount));

        if (recipe.imageUri != null && !recipe.imageUri.isEmpty()) {
            Glide.with(this).load(recipe.imageUri).into(ivRecipe);
        }

        if ("admin@admin.com".equals(recipe.authorEmail)) {
            ivAuthor.setVisibility(View.GONE);
            tvAuthorName.setVisibility(View.GONE);
            tvFollowDetail.setVisibility(View.GONE);
        }

        fetchAuthorInfo();
        displayIngredients();

        layoutSteps.removeAllViews();
        if (recipe.steps != null) {
            String[] stepsArray = recipe.steps.split(";");
            String[] stepImagesArray = recipe.stepImages != null ? recipe.stepImages.split(";") : new String[0];
            for (int i = 0; i < stepsArray.length; i++) {
                String imgUri = (i < stepImagesArray.length) ? stepImagesArray[i].trim() : null;
                addStepItemRaw(i + 1, stepsArray[i].trim(), imgUri);
            }
        }
    }

    private void addIngredientItemRaw(String text) {
        View view = LayoutInflater.from(this).inflate(R.layout.item_ingredient, layoutIngredients, false);
        TextView tvIng = view.findViewById(R.id.tvIngredient);
        tvIng.setText(text);
        checkAndSetupIngredientLink(text, tvIng);
        layoutIngredients.addView(view);
    }

    private void checkAndSetupIngredientLink(String text, TextView textView) {
        String ingName = text.toLowerCase();
        Product foundProduct = null;
        for (Product p : allProducts) {
            if (p.name != null && ingName.contains(p.name.toLowerCase())) {
                foundProduct = p;
                break;
            }
        }

        if (foundProduct != null) {
            Product finalProduct = foundProduct;
            textView.setTextColor(ContextCompat.getColor(this, R.color.primary_blue));
            textView.setOnClickListener(v -> {
                Intent intent = new Intent(this, ProductDetailActivity.class);
                intent.putExtra("product_id", finalProduct.firebaseId);
                intent.putExtra("product_name", finalProduct.name);
                intent.putExtra("product_category", finalProduct.category);
                intent.putExtra("product_price", finalProduct.price);
                intent.putExtra("product_description", finalProduct.description);
                intent.putExtra("product_image", finalProduct.imagePath);
                startActivity(intent);
            });
        }
    }

    private void addStepItemRaw(int number, String description, String imageUri) {
        View view = LayoutInflater.from(this).inflate(R.layout.item_step, layoutSteps, false);
        ((TextView) view.findViewById(R.id.tvStepNumber)).setText(String.valueOf(number));
        ((TextView) view.findViewById(R.id.tvStepDescription)).setText(description);
        ImageView ivStepImage = view.findViewById(R.id.ivStepImage);
        if (imageUri != null && !imageUri.isEmpty() && !imageUri.equals("null")) {
            view.findViewById(R.id.cvStepImage).setVisibility(View.VISIBLE);
            Glide.with(this).load(imageUri).into(ivStepImage);
        } else {
            view.findViewById(R.id.cvStepImage).setVisibility(View.GONE);
        }
        layoutSteps.addView(view);
    }

    private void fetchAuthorInfo() {
        if (recipe.authorEmail == null) return;
        
        // Luôn ưu tiên lấy từ Firebase Realtime Database để đảm bảo dữ liệu mới nhất
        String encodedEmail = recipe.authorEmail.replace(".", ",");
        mDatabase.child("users").child(encodedEmail).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                authorUser = snapshot.getValue(User.class);
                if (authorUser != null && authorUser.email != null) {
                    runOnUiThread(() -> {
                        updateAuthorUI();
                        // Setup click listener cho khu vực tác giả
                        View.OnClickListener authorClick = v -> {
                            Intent intent = new Intent(RecipeDetailActivity.this, AuthorProfileActivity.class);
                            intent.putExtra("authorEmail", authorUser.email);
                            startActivity(intent);
                        };
                        ivAuthor.setOnClickListener(authorClick);
                        tvAuthorName.setOnClickListener(authorClick);
                    });
                    
                    // Cập nhật ngược lại Local Database
                    new Thread(() -> {
                        if (authorUser.email != null) {
                            AppDatabase.getInstance(RecipeDetailActivity.this).userDao().insert(authorUser);
                        }
                    }).start();
                } else {
                    // Nếu không thấy trên Firebase hoặc dữ liệu lỗi, thử tìm ở Local
                    new Thread(() -> {
                        authorUser = AppDatabase.getInstance(RecipeDetailActivity.this).userDao().getUserByEmail(recipe.authorEmail);
                        if (authorUser != null) runOnUiThread(RecipeDetailActivity.this::updateAuthorUI);
                    }).start();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void updateAuthorUI() {
        if (authorUser == null) return;
        
        // Xử lý vai trò admin
        if ("admin".equals(authorUser.role) || "admin@admin.com".equals(authorUser.email)) {
            ivAuthor.setVisibility(View.GONE);
            tvAuthorName.setVisibility(View.GONE);
            tvFollowDetail.setVisibility(View.GONE);
        } else {
            ivAuthor.setVisibility(View.VISIBLE);
            tvAuthorName.setVisibility(View.VISIBLE);

            FirebaseUser fUser = FirebaseAuth.getInstance().getCurrentUser();
            if (fUser != null && recipe.authorEmail != null && !fUser.getEmail().equals(recipe.authorEmail)) {
                tvFollowDetail.setVisibility(View.VISIBLE);
            } else {
                tvFollowDetail.setVisibility(View.GONE);
            }

            tvAuthorName.setText(authorUser.fullName != null ? authorUser.fullName : "Người dùng");
            
            if (authorUser.avatarPath != null && !authorUser.avatarPath.isEmpty()) {
                Glide.with(this)
                        .load(authorUser.avatarPath)
                        .circleCrop()
                        .placeholder(R.drawable.ic_launcher_background)
                        .into(ivAuthor);
            } else {
                ivAuthor.setImageResource(R.drawable.ic_launcher_background);
            }
        }
    }

    private void loadCurrentUser() {
        FirebaseUser fUser = FirebaseAuth.getInstance().getCurrentUser();
        if (fUser == null) return;
        new Thread(() -> {
            currentUser = AppDatabase.getInstance(this).userDao().getUserByEmail(fUser.getEmail());
        }).start();
    }

    private void addIngredientItem(String text) {
        View view = LayoutInflater.from(this).inflate(R.layout.item_ingredient, layoutIngredients, false);
        TextView tvIng = view.findViewById(R.id.tvIngredient);
        translateText(text, tvIng);
        checkAndSetupIngredientLink(text, tvIng);
        layoutIngredients.addView(view);
    }

    private void addStepItem(int number, String description, String imageUri) {
        View view = LayoutInflater.from(this).inflate(R.layout.item_step, layoutSteps, false);
        ((TextView) view.findViewById(R.id.tvStepNumber)).setText(String.valueOf(number));
        translateText(description, view.findViewById(R.id.tvStepDescription));
        if (imageUri != null && !imageUri.isEmpty() && !imageUri.equals("null")) {
            Glide.with(this).load(imageUri).into((ImageView) view.findViewById(R.id.ivStepImage));
        } else {
            view.findViewById(R.id.cvStepImage).setVisibility(View.GONE);
        }
        layoutSteps.addView(view);
    }
}
