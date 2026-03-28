package com.example.myapplication.controller;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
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

public class SearchFragment extends Fragment implements SearchHistoryAdapter.OnHistoryClickListener {

    private EditText etSearch;
    private RecyclerView rvSearchResults, rvSearchHistory;
    private LinearLayout llHistoryContainer;
    private RecipeAdapter recipeAdapter;
    private SearchHistoryAdapter historyAdapter;
    private List<Recipe> searchResults = new ArrayList<>();
    private List<String> historyList = new ArrayList<>();
    
    private String selectedCategory = "Tất cả";
    private int maxDuration = 120;
    private String currentQuery = "";
    
    private Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;
    
    private static final String PREFS_NAME = "search_prefs";
    private static final String KEY_HISTORY = "search_history";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_search, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        initViews(view);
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

    private void initViews(View view) {
        etSearch = view.findViewById(R.id.etSearch);
        rvSearchResults = view.findViewById(R.id.rvSearchResults);
        rvSearchHistory = view.findViewById(R.id.rvSearchHistory);
        llHistoryContainer = view.findViewById(R.id.llHistoryContainer);
        
        view.findViewById(R.id.ivBack).setOnClickListener(v -> {
            if (getActivity() != null) {
                getActivity().onBackPressed();
            }
        });
        
        view.findViewById(R.id.ivClear).setOnClickListener(v -> {
            etSearch.setText("");
            showHistory();
        });
        view.findViewById(R.id.ivFilter).setOnClickListener(v -> showFilterBottomSheet());
        view.findViewById(R.id.tvClearHistory).setOnClickListener(v -> clearAllHistory());
        
        setupSuggestions(view);
    }

    private void setupRecyclerViews() {
        rvSearchResults.setLayoutManager(new GridLayoutManager(getContext(), 2));
        recipeAdapter = new RecipeAdapter(getContext(), searchResults);
        rvSearchResults.setAdapter(recipeAdapter);

        rvSearchHistory.setLayoutManager(new LinearLayoutManager(getContext()));
        historyAdapter = new SearchHistoryAdapter(historyList, this);
        rvSearchHistory.setAdapter(historyAdapter);
    }

    private void setupSuggestions(View view) {
        ChipGroup cgSuggestions = view.findViewById(R.id.cgSuggestions);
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

    private void performSearch(String query, boolean shouldSave) {
        if (query.isEmpty() && selectedCategory.equals("Tất cả") && maxDuration == 120) {
            showHistory();
            return;
        }

        if (shouldSave && !query.isEmpty()) {
            saveSearchHistory(query);
        }
        hideHistory();

        new Thread(() -> {
            List<Recipe> results = AppDatabase.getInstance(getContext()).recipeDao()
                    .searchRecipes("%" + query + "%", selectedCategory, maxDuration);
            
            if (isAdded() && getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    if (query.equals(currentQuery)) {
                        searchResults.clear();
                        searchResults.addAll(results);
                        recipeAdapter.notifyDataSetChanged();
                        
                        if (results.isEmpty()) {
                            Toast.makeText(getContext(), "Không có công thức nào phù hợp", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        }).start();
    }

    private void showFilterBottomSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(requireContext(), R.style.BottomSheetDialogTheme);
        View view = getLayoutInflater().inflate(R.layout.layout_filter_bottom_sheet, null);
        
        LinearLayout llCategories = view.findViewById(R.id.llCategories);
        Slider slider = view.findViewById(R.id.sliderDuration);
        TextView tvSelectedDuration = view.findViewById(R.id.tvSelectedDuration);

        slider.setValue(maxDuration);
        tvSelectedDuration.setText(String.valueOf(maxDuration));
        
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

        slider.addOnChangeListener((s, value, fromUser) -> {
            maxDuration = (int) value;
            tvSelectedDuration.setText(String.valueOf(maxDuration));
        });

        view.findViewById(R.id.btnDone).setOnClickListener(v -> {
            dialog.dismiss();
            performSearch(etSearch.getText().toString().trim(), true);
        });

        view.findViewById(R.id.btnCancel).setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(view);
        dialog.show();
    }

    private void updateFilterButtonStyle(MaterialButton btn, boolean isSelected) {
        Context context = getContext();
        if (context == null) return;
        if (isSelected) {
            btn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(context.getColor(R.color.accent_green)));
            btn.setTextColor(context.getColor(R.color.white));
        } else {
            btn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(context.getColor(R.color.search_bg)));
            btn.setTextColor(context.getColor(R.color.secondary_text));
        }
    }

    private void saveSearchHistory(String query) {
        if (historyList.contains(query)) {
            historyList.remove(query);
        }
        historyList.add(0, query);
        if (historyList.size() > 5) historyList.remove(5);
        
        saveCurrentHistoryToPrefs();
        if (historyAdapter != null) historyAdapter.notifyDataSetChanged();
    }

    private void loadSearchHistory() {
        if (getContext() == null) return;
        SharedPreferences prefs = getContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String history = prefs.getString(KEY_HISTORY, "");
        if (!history.isEmpty()) {
            historyList.clear();
            historyList.addAll(Arrays.asList(history.split(",")));
            if (historyAdapter != null) historyAdapter.notifyDataSetChanged();
        }
    }

    private void clearAllHistory() {
        historyList.clear();
        if (getContext() != null) {
            getContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply();
        }
        if (historyAdapter != null) historyAdapter.notifyDataSetChanged();
    }

    private void showHistory() {
        llHistoryContainer.setVisibility(View.VISIBLE);
        rvSearchResults.setVisibility(View.GONE);
        searchResults.clear();
        if (recipeAdapter != null) recipeAdapter.notifyDataSetChanged();
    }

    private void hideHistory() {
        llHistoryContainer.setVisibility(View.GONE);
        rvSearchResults.setVisibility(View.VISIBLE);
    }

    @Override
    public void onItemClick(String query) {
        etSearch.setText(query);
        performSearch(query, true);
    }

    @Override
    public void onDeleteClick(int position) {
        historyList.remove(position);
        saveCurrentHistoryToPrefs();
        if (historyAdapter != null) historyAdapter.notifyItemRemoved(position);
    }

    private void saveCurrentHistoryToPrefs() {
        if (getContext() == null) return;
        SharedPreferences.Editor editor = getContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit();
        StringBuilder sb = new StringBuilder();
        for (String s : historyList) {
            if (!s.isEmpty()) sb.append(s).append(",");
        }
        editor.putString(KEY_HISTORY, sb.toString());
        editor.apply();
    }
}
