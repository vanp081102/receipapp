package com.example.myapplication.controller;

import android.app.ProgressDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.model.AppDatabase;
import com.example.myapplication.model.Recipe;
import com.example.myapplication.model.SyncManager;
import com.example.myapplication.model.User;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.yalantis.ucrop.UCrop;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class UploadStep2Activity extends AppCompatActivity {

    private String title, desc, category, coverImageUri;
    private int duration;
    private LinearLayout llIngredientsContainer, llStepsContainer;
    private List<EditText> ingredientEditTexts = new ArrayList<>();
    private ImageView currentStepImageView;
    private ProgressDialog progressDialog;
    private Recipe editRecipe;
    private boolean isEditMode = false;

    private final ActivityResultLauncher<String> stepImagePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    startCrop(uri);
                }
            }
    );

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode == RESULT_OK && requestCode == UCrop.REQUEST_CROP) {
            Uri resultUri = UCrop.getOutput(data);
            if (resultUri != null && currentStepImageView != null) {
                currentStepImageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
                currentStepImageView.setImageTintList(null);
                Glide.with(this)
                        .load(resultUri)
                        .centerCrop()
                        .into(currentStepImageView);
                currentStepImageView.setTag(resultUri.toString());
            }
        } else if (resultCode == UCrop.RESULT_ERROR) {
            final Throwable cropError = UCrop.getError(data);
            Toast.makeText(this, "Crop error: " + cropError.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_upload_step2);

        title = getIntent().getStringExtra("title");
        desc = getIntent().getStringExtra("desc");
        category = getIntent().getStringExtra("category");
        duration = getIntent().getIntExtra("duration", 30);
        coverImageUri = getIntent().getStringExtra("imageUri");
        
        editRecipe = (Recipe) getIntent().getSerializableExtra("edit_recipe");
        if (editRecipe != null) isEditMode = true;

        llIngredientsContainer = findViewById(R.id.llIngredientsContainer);
        llStepsContainer = findViewById(R.id.llStepsContainer);

        if (isEditMode) {
            fillDataForEdit();
        } else {
            addIngredientField();
            addStepField();
        }

        findViewById(R.id.btnAddIngredient).setOnClickListener(v -> addIngredientField());
        findViewById(R.id.btnAddStep).setOnClickListener(v -> addStepField());
        findViewById(R.id.tvCancel).setOnClickListener(v -> finish());
        findViewById(R.id.btnBack).setOnClickListener(v -> onBackPressed());
        findViewById(R.id.btnNext).setOnClickListener(v -> {
            if (validateInputs()) {
                saveAndSyncRecipe();
            }
        });

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage(isEditMode ? "Đang cập nhật công thức..." : "Đang đăng tải công thức...");
        progressDialog.setCancelable(false);
    }

    private void fillDataForEdit() {
        if (editRecipe.ingredients != null) {
            String[] ingredients = editRecipe.ingredients.split("; ");
            for (String ing : ingredients) {
                addIngredientFieldWithValue(ing);
            }
        }

        if (editRecipe.steps != null) {
            String[] steps = editRecipe.steps.split("; ");
            String[] stepImages = editRecipe.stepImages != null ? editRecipe.stepImages.split("; ") : new String[0];
            for (int i = 0; i < steps.length; i++) {
                addStepFieldWithValues(steps[i], i < stepImages.length ? stepImages[i] : "");
            }
        }
    }

    private void addIngredientFieldWithValue(String value) {
        View view = LayoutInflater.from(this).inflate(R.layout.item_upload_ingredient, llIngredientsContainer, false);
        EditText etIngredient = view.findViewById(R.id.etIngredientInput);
        etIngredient.setText(value);
        ingredientEditTexts.add(etIngredient);
        view.findViewById(R.id.ivRemoveIngredient).setOnClickListener(v -> {
            if (ingredientEditTexts.size() > 1) {
                llIngredientsContainer.removeView(view);
                ingredientEditTexts.remove(etIngredient);
            }
        });
        llIngredientsContainer.addView(view);
    }

    private void addStepFieldWithValues(String stepText, String imgUrl) {
        View view = LayoutInflater.from(this).inflate(R.layout.item_upload_step, llStepsContainer, false);
        EditText etStep = view.findViewById(R.id.etStepInput);
        ImageView ivStepImg = view.findViewById(R.id.up_step_img);
        
        etStep.setText(stepText);
        if (imgUrl != null && !imgUrl.isEmpty()) {
            ivStepImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ivStepImg.setImageTintList(null);
            Glide.with(this).load(imgUrl).centerCrop().into(ivStepImg);
            ivStepImg.setTag(imgUrl);
        } else {
            ivStepImg.setScaleType(ImageView.ScaleType.CENTER);
            ivStepImg.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.primary_text)));
        }

        ivStepImg.setOnClickListener(v -> {
            currentStepImageView = ivStepImg;
            stepImagePickerLauncher.launch("image/*");
        });

        view.findViewById(R.id.ivRemoveStep).setOnClickListener(v -> {
            if (llStepsContainer.getChildCount() > 1) {
                llStepsContainer.removeView(view);
                updateStepNumbers();
            }
        });
        llStepsContainer.addView(view);
        updateStepNumbers();
    }

    private boolean validateInputs() {
        return true; 
    }

    private void saveAndSyncRecipe() {
        progressDialog.show();
        
        String email = FirebaseAuth.getInstance().getCurrentUser().getEmail();
        
        StringBuilder sbIngredients = new StringBuilder();
        for (EditText et : ingredientEditTexts) {
            String text = et.getText().toString().trim();
            if (!text.isEmpty()) {
                if (sbIngredients.length() > 0) sbIngredients.append("; ");
                sbIngredients.append(text);
            }
        }
        
        StringBuilder sbSteps = new StringBuilder();
        StringBuilder sbStepImages = new StringBuilder();
        
        for (int i = 0; i < llStepsContainer.getChildCount(); i++) {
            View stepView = llStepsContainer.getChildAt(i);
            EditText etStep = stepView.findViewById(R.id.etStepInput);
            ImageView ivStepImg = stepView.findViewById(R.id.up_step_img);
            
            String text = etStep.getText().toString().trim();
            if (!text.isEmpty()) {
                if (sbSteps.length() > 0) {
                    sbSteps.append("; ");
                    sbStepImages.append("; ");
                }
                sbSteps.append(text);
                Object tag = ivStepImg.getTag();
                sbStepImages.append(tag != null ? tag.toString() : "");
            }
        }

        if (isEditMode) {
            updateExistingRecipe(email, sbIngredients.toString(), sbSteps.toString(), sbStepImages.toString());
        } else {
            Recipe newRecipe = new Recipe(title, desc, category, duration, email, coverImageUri, 
                                          sbIngredients.toString(), sbSteps.toString(), sbStepImages.toString(), 0);
            SyncManager.getInstance(this).uploadRecipe(newRecipe, new SyncManager.SyncCallback() {
                @Override
                public void onSuccess(String firebaseId) {
                    finishUpload();
                }
                @Override
                public void onFailure(Exception e) {
                    progressDialog.dismiss();
                    Toast.makeText(UploadStep2Activity.this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void finishUpload() {
        new Thread(() -> {
            try {
                AppDatabase db = AppDatabase.getInstance(getApplicationContext());
                String email = FirebaseAuth.getInstance().getCurrentUser().getEmail();
                User user = db.userDao().getUserByEmail(email);
                if (user != null) {
                    user.recipesCount++;
                    db.userDao().update(user);
                }
                runOnUiThread(() -> {
                    progressDialog.dismiss();
                    showSuccessDialog();
                });
            } catch (Exception e) {
                runOnUiThread(() -> progressDialog.dismiss());
            }
        }).start();
    }

    private void updateExistingRecipe(String email, String ingredients, String steps, String stepImages) {
        editRecipe.title = title;
        editRecipe.description = desc;
        editRecipe.category = category;
        editRecipe.duration = duration;
        editRecipe.ingredients = ingredients;
        editRecipe.steps = steps;
        editRecipe.stepImages = stepImages;
        editRecipe.imageUri = coverImageUri;

        DatabaseReference mDb = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();
        mDb.child("recipes").child(editRecipe.firebaseId).setValue(editRecipe)
            .addOnSuccessListener(aVoid -> {
                progressDialog.dismiss();
                Toast.makeText(this, "Đã cập nhật công thức!", Toast.LENGTH_SHORT).show();
                
                // Trở lại HomeActivity và yêu cầu mở tab Profile
                Intent intent = new Intent(this, HomeActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                intent.putExtra("target_fragment", "profile");
                startActivity(intent);
                finish();
            })
            .addOnFailureListener(e -> {
                progressDialog.dismiss();
                Toast.makeText(this, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            });
    }

    private void addIngredientField() {
        addIngredientFieldWithValue("");
    }

    private void addStepField() {
        addStepFieldWithValues("", "");
    }

    private void updateStepNumbers() {
        for (int i = 0; i < llStepsContainer.getChildCount(); i++) {
            View child = llStepsContainer.getChildAt(i);
            TextView tvStepNumber = child.findViewById(R.id.tvStepNumber);
            if (tvStepNumber != null) {
                tvStepNumber.setText(String.valueOf(i + 1));
            }
        }
    }

    private void startCrop(Uri sourceUri) {
        String fileName = "step_crop_" + System.currentTimeMillis() + ".jpg";
        Uri destinationUri = Uri.fromFile(new File(getCacheDir(), fileName));
        UCrop.Options options = new UCrop.Options();
        options.setToolbarColor(ContextCompat.getColor(this, R.color.white));
        options.setActiveControlsWidgetColor(ContextCompat.getColor(this, R.color.accent_green));
        UCrop.of(sourceUri, destinationUri).withAspectRatio(1, 1).withOptions(options).start(this);
    }

    private void showSuccessDialog() {
        BottomSheetDialog dialog = new BottomSheetDialog(this, R.style.BottomSheetDialogTheme);
        View view = getLayoutInflater().inflate(R.layout.dialog_upload_success, null);
        view.findViewById(R.id.btnBackToHome).setOnClickListener(v -> {
            dialog.dismiss();
            Intent intent = new Intent(this, HomeActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
        });
        dialog.setContentView(view);
        dialog.show();
    }
}
