package com.example.myapplication.controller;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.net.Uri;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.Button;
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
import com.example.myapplication.model.Recipe;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.slider.Slider;
import com.yalantis.ucrop.UCrop;

import java.io.File;
import java.util.Locale;

public class UploadActivity extends AppCompatActivity {

    private EditText etFoodName, etDesc;
    private ChipGroup cgCategory;
    private Slider sliderDuration;
    private TextView tvSelectedDuration;
    private MaterialCardView cvUpload;
    private ImageView ivRecipePreview;
    private LinearLayout llUploadPlaceholder;
    private Uri selectedImageUri;
    private Recipe editRecipe;
    private boolean isEditMode = false;

    private final ActivityResultLauncher<String> imagePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    startCrop(uri);
                }
            }
    );

    private final ActivityResultLauncher<Intent> cropResultLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    selectedImageUri = UCrop.getOutput(result.getData());
                    if (selectedImageUri != null) {
                        ivRecipePreview.setImageURI(selectedImageUri);
                        ivRecipePreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        llUploadPlaceholder.setVisibility(View.GONE);
                    }
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        applyLocale();
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_upload);

        initViews();

        sliderDuration.setStepSize(5.0f);
        sliderDuration.addOnChangeListener((slider, value, fromUser) -> {
            tvSelectedDuration.setText(String.valueOf((int) value));
        });

        editRecipe = (Recipe) getIntent().getSerializableExtra("edit_recipe");
        if (editRecipe != null) {
            isEditMode = true;
            fillDataForEdit();
        }

        TextView tvCancel = findViewById(R.id.tvCancel);
        Button btnNext = findViewById(R.id.btnNext);

        tvCancel.setOnClickListener(v -> onBackPressed());
        cvUpload.setOnClickListener(v -> imagePickerLauncher.launch("image/*"));

        btnNext.setOnClickListener(v -> {
            String name = etFoodName.getText().toString().trim();
            String desc = etDesc.getText().toString().trim();
            int duration = (int) sliderDuration.getValue();
            
            int checkedChipId = cgCategory.getCheckedChipId();
            if (name.isEmpty() || desc.isEmpty() || checkedChipId == -1) {
                Toast.makeText(this, "Vui lòng nhập đầy đủ tên, mô tả và chọn danh mục", Toast.LENGTH_SHORT).show();
                return;
            }

            Chip selectedChip = findViewById(checkedChipId);
            String displayCategory = selectedChip.getText().toString();
            
            // CHUYỂN ĐỔI NGÔN NGỮ NGƯỢC: Lưu vào DB bằng tên chuẩn tiếng Việt để thống nhất
            String dbCategory = convertToDbCategory(displayCategory);

            Intent intent = new Intent(UploadActivity.this, UploadStep2Activity.class);
            intent.putExtra("title", name);
            intent.putExtra("desc", desc);
            intent.putExtra("category", dbCategory);
            intent.putExtra("duration", duration);
            intent.putExtra("imageUri", selectedImageUri != null ? selectedImageUri.toString() : (editRecipe != null ? editRecipe.imageUri : ""));
            
            if (isEditMode) {
                intent.putExtra("edit_recipe", editRecipe);
            }
            
            startActivity(intent);
        });
    }

    private void applyLocale() {
        SharedPreferences prefs = getSharedPreferences("Settings", Context.MODE_PRIVATE);
        String language = prefs.getString("My_Lang", "vi");
        Locale locale = new Locale(language);
        Locale.setDefault(locale);
        Resources resources = getResources();
        Configuration config = resources.getConfiguration();
        DisplayMetrics dm = resources.getDisplayMetrics();
        config.setLocale(locale);
        resources.updateConfiguration(config, dm);
    }

    private String convertToDbCategory(String displayCategory) {
        if (displayCategory.equals(getString(R.string.tea))) return "Trà";
        if (displayCategory.equals(getString(R.string.milk_tea))) return "Trà sữa";
        if (displayCategory.equals(getString(R.string.topping))) return "Topping";
        if (displayCategory.equals(getString(R.string.fruit_tea))) return "Trà trái cây";
        if (displayCategory.equals(getString(R.string.macchiato))) return "Trà kem macchiato";
        if (displayCategory.equals(getString(R.string.others))) return "Khác";
        return displayCategory;
    }

    private void fillDataForEdit() {
        etFoodName.setText(editRecipe.title);
        etDesc.setText(editRecipe.description);
        sliderDuration.setValue(editRecipe.duration);
        tvSelectedDuration.setText(String.valueOf(editRecipe.duration));
        
        String vietnameseCategory = editRecipe.category;
        for (int i = 0; i < cgCategory.getChildCount(); i++) {
            Chip chip = (Chip) cgCategory.getChildAt(i);
            String chipText = chip.getText().toString();
            if (convertToDbCategory(chipText).equals(vietnameseCategory)) {
                chip.setChecked(true);
                break;
            }
        }

        if (editRecipe.imageUri != null && !editRecipe.imageUri.isEmpty()) {
            Glide.with(this).load(editRecipe.imageUri).into(ivRecipePreview);
            ivRecipePreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
            llUploadPlaceholder.setVisibility(View.GONE);
        }
    }

    private void startCrop(Uri sourceUri) {
        String fileName = "crop_" + System.currentTimeMillis() + ".jpg";
        Uri destinationUri = Uri.fromFile(new File(getCacheDir(), fileName));

        UCrop.Options options = new UCrop.Options();
        options.setCompressionQuality(80);
        options.setToolbarColor(ContextCompat.getColor(this, R.color.white));
        options.setToolbarWidgetColor(ContextCompat.getColor(this, R.color.primary_text));
        options.setActiveControlsWidgetColor(ContextCompat.getColor(this, R.color.accent_green));

        Intent intent = UCrop.of(sourceUri, destinationUri)
                .withAspectRatio(16, 9)
                .withMaxResultSize(1080, 720)
                .withOptions(options)
                .getIntent(this);
        
        cropResultLauncher.launch(intent);
    }

    private void initViews() {
        etFoodName = findViewById(R.id.etFoodName);
        etDesc = findViewById(R.id.etDesc);
        cgCategory = findViewById(R.id.cgCategory);
        sliderDuration = findViewById(R.id.sliderDuration);
        tvSelectedDuration = findViewById(R.id.tvSelectedDuration);
        cvUpload = findViewById(R.id.cvUpload);
        ivRecipePreview = findViewById(R.id.ivRecipePreview);
        llUploadPlaceholder = findViewById(R.id.llUploadPlaceholder);
    }
}