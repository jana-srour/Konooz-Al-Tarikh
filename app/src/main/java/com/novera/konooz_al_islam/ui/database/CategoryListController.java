package com.novera.konooz_al_islam.ui.database;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.textfield.TextInputEditText;
import com.novera.konooz_al_islam.adapter.StoryAdapter;

import java.util.ArrayList;

/**
 * Shared controller for all 5 story category tabs (Prophets, Imams, Sahaba, Olama, Tarikh)
 * serving offline-first SQLite cache with single-check Cloud Firestore synchronization.
 */
public final class CategoryListController {

    public interface RefreshHandle {
        void reload();
    }

    private CategoryListController() {
    }

    public static RefreshHandle bind(@NonNull Fragment fragment,
                                     @NonNull String categoryKey,
                                     @IdRes int actionToChaptersId,
                                     @NonNull RecyclerView recyclerView,
                                     @NonNull TextInputEditText searchEditText,
                                     @NonNull ProgressBar loadingBar,
                                     @NonNull TextView emptyStateText) {

        StoryRepository repository = new StoryRepository(fragment.requireContext());

        StoryAdapter adapter = new StoryAdapter(new ArrayList<>(), story -> {
            Bundle bundle = new Bundle();
            bundle.putString("personId", story.getDocId());
            bundle.putString("personName", story.getName());
            bundle.putString("category", categoryKey);
            bundle.putString("personImageUrl", story.getImageUrl());

            NavHostFragment.findNavController(fragment)
                    .navigate(actionToChaptersId, bundle);
        });

        recyclerView.setLayoutManager(new LinearLayoutManager(fragment.getContext()));
        recyclerView.setAdapter(adapter);

        Runnable loadStories = () -> {
            if (!fragment.isAdded()) return;
            loadingBar.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
            repository.getPersonsByCategory(categoryKey, (stories, fromCache, warningMessage) -> {
                if (!fragment.isAdded()) return;
                loadingBar.setVisibility(View.GONE);
                adapter.updateStories(stories);

                if (stories.isEmpty()) {
                    emptyStateText.setVisibility(View.VISIBLE);
                    emptyStateText.setText(warningMessage != null
                            ? warningMessage
                            : "لا توجد قصص متاحة حالياً");
                } else {
                    emptyStateText.setVisibility(View.GONE);
                }
            });
        };

        loadStories.run();

        searchEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                adapter.filter(s != null ? s.toString() : "");
                if (adapter.getItemCount() == 0 && s != null && s.length() > 0) {
                    emptyStateText.setVisibility(View.VISIBLE);
                    emptyStateText.setText("لا توجد نتائج مطابقة للبحث");
                } else if (adapter.getItemCount() > 0) {
                    emptyStateText.setVisibility(View.GONE);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        return loadStories::run;
    }
}
