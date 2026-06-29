package com.example.myapplication.controller;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.ImageView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.example.myapplication.R;
import com.example.myapplication.model.SyncManager;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.Locale;

public class HomeActivity extends AppCompatActivity {

    private BottomNavigationView bottomNav;
    private FloatingActionButton fabScan;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Áp dụng ngôn ngữ trước khi super.onCreate
        applyLocale();
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        bottomNav = findViewById(R.id.bottomNav);
        fabScan = findViewById(R.id.fabScan);

        SyncManager.getInstance(this).startSyncingRecipes();

        handleIntent(getIntent(), savedInstanceState);

        setupNavigation();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Cập nhật lại icon được chọn khi quay lại từ Activity khác (như SearchProductActivity)
        updateBottomNavSelection();
    }

    private void updateBottomNavSelection() {
        Fragment currentFragment = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        if (currentFragment instanceof HomeFragment) {
            bottomNav.getMenu().findItem(R.id.nav_home).setChecked(true);
        } else if (currentFragment instanceof ProfileFragment) {
            bottomNav.getMenu().findItem(R.id.nav_profile).setChecked(true);
        }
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

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent, null);
    }

    private void handleIntent(Intent intent, Bundle savedInstanceState) {
        String target = intent.getStringExtra("target_fragment");
        if ("profile".equals(target)) {
            replaceFragment(new ProfileFragment(), false);
            bottomNav.setSelectedItemId(R.id.nav_profile);
        } else if (savedInstanceState == null) {
            replaceFragment(new HomeFragment(), false);
        }
    }

    private void setupNavigation() {
        bottomNav.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
                replaceFragment(new HomeFragment(), false);
                return true;
            } else if (itemId == R.id.nav_upload) {
                startActivity(new Intent(this, UploadActivity.class));
                return false;
            } else if (itemId == R.id.nav_shopping) {
                startActivity(new Intent(this, SearchProductActivity.class));
                return true;
            } else if (itemId == R.id.nav_profile) {
                replaceFragment(new ProfileFragment(), false);
                return true;
            }
            return false;
        });

        fabScan.setOnClickListener(v -> showScanOptions());
    }

    private void showScanOptions() {
        BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(this, R.style.BottomSheetDialogTheme);
        View view = getLayoutInflater().inflate(R.layout.layout_scan_options_bottom_sheet, null);
        bottomSheetDialog.setContentView(view);

        ImageView ivClose = view.findViewById(R.id.ivClose);
        MaterialCardView cvFood = view.findViewById(R.id.cvFood);
        MaterialCardView cvIngredient = view.findViewById(R.id.cvIngredient);

        ivClose.setOnClickListener(v -> bottomSheetDialog.dismiss());

        cvFood.setOnClickListener(v -> {
            bottomSheetDialog.dismiss();
            Intent intent = new Intent(this, ScanActivity.class);
            intent.putExtra("scan_mode", "food");
            startActivity(intent);
        });

        cvIngredient.setOnClickListener(v -> {
            bottomSheetDialog.dismiss();
            Intent intent = new Intent(this, ScanActivity.class);
            intent.putExtra("scan_mode", "ingredient");
            startActivity(intent);
        });

        bottomSheetDialog.show();
    }

    public void replaceFragment(Fragment fragment, boolean addToBackStack) {
        FragmentManager fragmentManager = getSupportFragmentManager();
        FragmentTransaction transaction = fragmentManager.beginTransaction();
        
        transaction.setCustomAnimations(
            android.R.anim.fade_in,
            android.R.anim.fade_out,
            android.R.anim.fade_in,
            android.R.anim.fade_out
        );
        
        transaction.replace(R.id.fragment_container, fragment);
        if (addToBackStack) {
            transaction.addToBackStack(null);
        }
        transaction.commit();
    }
}
