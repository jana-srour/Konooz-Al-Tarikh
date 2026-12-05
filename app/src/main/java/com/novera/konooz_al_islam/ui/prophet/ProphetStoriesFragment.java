package com.novera.konooz_al_islam.ui.prophet;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.novera.konooz_al_islam.R;
import com.novera.konooz_al_islam.databinding.FragmentProphetBinding;
import com.novera.konooz_al_islam.ui.database.CategoryListController;

public class ProphetStoriesFragment extends Fragment {

    private FragmentProphetBinding binding;
    private CategoryListController.RefreshHandle refreshHandle;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentProphetBinding.inflate(inflater, container, false);

        refreshHandle = CategoryListController.bind(
                this,
                "Prophets",
                R.id.action_prophet_to_chaptersFragment,
                binding.prophetRecyclerView,
                binding.searchBox.searchEditText,
                binding.loadingBar,
                binding.emptyStateText
        );

        return binding.getRoot();
    }

    public void reloadFromLocalCache() {
        if (refreshHandle != null) refreshHandle.reload();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        refreshHandle = null;
        binding = null;
    }
}
