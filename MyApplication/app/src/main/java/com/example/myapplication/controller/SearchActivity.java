package com.example.myapplication.controller;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.adapter.RecipeAdapter;
import com.example.myapplication.adapter.SearchHistoryAdapter;
import com.example.myapplication.model.AppDatabase;
import com.example.myapplication.model.Recipe;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.slider.Slider;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class SearchActivity extends AppCompatActivity implements SearchHistoryAdapter.OnHistoryClickListener {

    private EditText etSearch;
    private RecyclerView rvSearchResults, rvSearchHistory;
    private LinearLayout llHistoryContainer;
    private RecipeAdapter recipeAdapter;
    private SearchHistoryAdapter historyAdapter;
    private List<Recipe> searchResults = new ArrayList<>();
    private List<String> historyList = new ArrayList<>();

    private String selectedCategory = "Tất cả";
    private int maxDuration = 120; // Tăng lên 120 phút
    private String currentQuery = "";

    private Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;

    private static final String PREFS_NAME = "search_prefs";
    private static final String KEY_HISTORY = "search_history";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);

        selectedCategory = getString(R.string.all);

        initViews();
        setupRecyclerViews();
        loadSearchHistory();

        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                performSearch(etSearch.getText().toString().trim(), true);
                return true;
            }
            return false;
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String query = s.toString().trim();
                currentQuery = query;
                searchHandler.removeCallbacks(searchRunnable);

                if (query.isEmpty()) {
                    showHistory();
                } else {
                    searchRunnable = () -> performSearch(query, false);
                    searchHandler.postDelayed(searchRunnable, 300);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void initViews() {
        etSearch = findViewById(R.id.etSearch);
        rvSearchResults = findViewById(R.id.rvSearchResults);
        rvSearchHistory = findViewById(R.id.rvSearchHistory);
        llHistoryContainer = findViewById(R.id.llHistoryContainer);

        findViewById(R.id.ivBack).setOnClickListener(v -> onBackPressed());
        findViewById(R.id.ivClear).setOnClickListener(v -> {
            etSearch.setText("");
            showHistory();
        });
        findViewById(R.id.ivFilter).setOnClickListener(v -> showFilterBottomSheet());
        findViewById(R.id.tvClearHistory).setOnClickListener(v -> clearAllHistory());

        setupSuggestions();
    }

    private void setupRecyclerViews() {
        rvSearchResults.setLayoutManager(new GridLayoutManager(this, 2));
        recipeAdapter = new RecipeAdapter(this, searchResults);
        rvSearchResults.setAdapter(recipeAdapter);

        rvSearchHistory.setLayoutManager(new LinearLayoutManager(this));
        historyAdapter = new SearchHistoryAdapter(historyList, this);
        rvSearchHistory.setAdapter(historyAdapter);
    }

    private void setupSuggestions() {
        ChipGroup cgSuggestions = findViewById(R.id.cgSuggestions);
        if (cgSuggestions != null) {
            for (int i = 0; i < cgSuggestions.getChildCount(); i++) {
                View child = cgSuggestions.getChildAt(i);
                if (child instanceof Chip) {
                    Chip chip = (Chip) child;
                    chip.setOnClickListener(v -> {
                        String query = chip.getText().toString();
                        etSearch.setText(query);
                        performSearch(query, true);
                    });
                }
            }
        }
    }

    private void performSearch(String query, boolean shouldSave) {
        if (query.isEmpty() && selectedCategory.equals(getString(R.string.all)) && maxDuration == 120) {
            showHistory();
            return;
        }

        if (shouldSave && !query.isEmpty()) {
            saveSearchHistory(query);
        }
        hideHistory();

        new Thread(() -> {
            // Map selectedCategory string back to fixed database category names if necessary, 
            // or ensure the search query handles localized strings (which is tricky).
            // Best practice: use internal non-localized tags for searching.
            String searchCategory = selectedCategory;
            if (selectedCategory.equals(getString(R.string.all))) {
                searchCategory = "Tất cả";
            } else if (selectedCategory.equals(getString(R.string.tea))) {
                searchCategory = "Trà";
            } else if (selectedCategory.equals(getString(R.string.milk_tea))) {
                searchCategory = "Trà sữa";
            } else if (selectedCategory.equals(getString(R.string.topping))) {
                searchCategory = "Topping";
            } else if (selectedCategory.equals(getString(R.string.fruit_tea))) {
                searchCategory = "Trà trái cây";
            } else if (selectedCategory.equals(getString(R.string.macchiato))) {
                searchCategory = "Trà kem macchiato";
            } else if (selectedCategory.equals(getString(R.string.others))) {
                searchCategory = "Khác";
            }

            final String finalCategory = searchCategory;
            List<Recipe> results = AppDatabase.getInstance(this).recipeDao()
                    .searchRecipes("%" + query + "%", finalCategory, maxDuration);

            runOnUiThread(() -> {
                if (query.equals(currentQuery)) {
                    searchResults.clear();
                    searchResults.addAll(results);
                    recipeAdapter.notifyDataSetChanged();

                    if (results.isEmpty()) {
                        Toast.makeText(this, R.string.no_account, Toast.LENGTH_SHORT).show(); // Should use proper empty string
                    }
                }
            });
        }).start();
    }

    private void showFilterBottomSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this, R.style.BottomSheetDialogTheme);
        View view = getLayoutInflater().inflate(R.layout.layout_filter_bottom_sheet, null);

        LinearLayout llCategories = view.findViewById(R.id.llCategories);
        Slider slider = view.findViewById(R.id.sliderDuration);
        TextView tvSelectedDuration = view.findViewById(R.id.tvSelectedDuration);

        // Thiết lập thuộc tính stepSize bằng code để tránh lỗi XML linking
        if (slider != null) {
            slider.setStepSize(5.0f);
            slider.setValue(maxDuration);
        }

        if (tvSelectedDuration != null) {
            tvSelectedDuration.setText(String.valueOf(maxDuration));
        }

        // Thiết lập sự kiện cho các nút danh mục
        if (llCategories != null) {
            for (int i = 0; i < llCategories.getChildCount(); i++) {
                View child = llCategories.getChildAt(i);
                if (child instanceof MaterialButton) {
                    MaterialButton btn = (MaterialButton) child;
                    updateFilterButtonStyle(btn, btn.getText().toString().equalsIgnoreCase(selectedCategory));

                    btn.setOnClickListener(v -> {
                        selectedCategory = btn.getText().toString();
                        for (int j = 0; j < llCategories.getChildCount(); j++) {
                            View c = llCategories.getChildAt(j);
                            if (c instanceof MaterialButton) {
                                updateFilterButtonStyle((MaterialButton) c, ((MaterialButton) c).getText().toString().equalsIgnoreCase(selectedCategory));
                            }
                        }
                    });
                }
            }
        }

        // Lắng nghe thay đổi slider theo từng đoạn 5 phút
        if (slider != null) {
            slider.addOnChangeListener((s, value, fromUser) -> {
                maxDuration = (int) value;
                if (tvSelectedDuration != null) {
                    tvSelectedDuration.setText(String.valueOf(maxDuration));
                }
            });
        }

        view.findViewById(R.id.btnDone).setOnClickListener(v -> {
            dialog.dismiss();
            performSearch(etSearch.getText().toString().trim(), true);
        });

        view.findViewById(R.id.btnCancel).setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(view);
        dialog.show();
    }

    private void updateFilterButtonStyle(MaterialButton btn, boolean isSelected) {
        if (isSelected) {
            btn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.accent_green)));
            btn.setTextColor(getColor(R.color.white));
        } else {
            btn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.search_bg)));
            btn.setTextColor(getColor(R.color.secondary_text));
        }
    }

    private void saveSearchHistory(String query) {
        if (historyList.contains(query)) {
            historyList.remove(query);
        }
        historyList.add(0, query);
        if (historyList.size() > 5) historyList.remove(5);

        saveCurrentHistoryToPrefs();
        historyAdapter.notifyDataSetChanged();
    }

    private void loadSearchHistory() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String history = prefs.getString(KEY_HISTORY, "");
        if (!history.isEmpty()) {
            historyList.clear();
            historyList.addAll(Arrays.asList(history.split(",")));
            historyAdapter.notifyDataSetChanged();
        }
    }

    private void clearAllHistory() {
        historyList.clear();
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply();
        historyAdapter.notifyDataSetChanged();
    }

    private void showHistory() {
        llHistoryContainer.setVisibility(View.VISIBLE);
        rvSearchResults.setVisibility(View.GONE);
        // Không xóa kết quả search ở đây để tránh giật lag khi chuyển đổi
    }

    private void hideHistory() {
        llHistoryContainer.setVisibility(View.GONE);
        rvSearchResults.setVisibility(View.VISIBLE);
    }

    @Override
    public void onItemClick(String query) {
        etSearch.setText(query);
        etSearch.setSelection(query.length()); // Đưa con trỏ xuống cuối
        performSearch(query, true);
    }

    @Override
    public void onDeleteClick(int position) {
        if (position >= 0 && position < historyList.size()) {
            historyList.remove(position);
            saveCurrentHistoryToPrefs();
            historyAdapter.notifyDataSetChanged();
        }
    }

    private void saveCurrentHistoryToPrefs() {
        SharedPreferences.Editor editor = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit();
        StringBuilder sb = new StringBuilder();
        for (String s : historyList) {
            if (!s.isEmpty()) sb.append(s).append(",");
        }
        editor.putString(KEY_HISTORY, sb.toString());
        editor.apply();
    }
}
