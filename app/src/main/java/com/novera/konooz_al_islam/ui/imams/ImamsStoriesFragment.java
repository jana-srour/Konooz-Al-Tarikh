package com.novera.konooz_al_islam.ui.imams;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.novera.konooz_al_islam.R;
import com.novera.konooz_al_islam.databinding.FragmentImamsBinding;
import com.novera.konooz_al_islam.ui.database.CategoryListController;

public class ImamsStoriesFragment extends Fragment {

    private FragmentImamsBinding binding;
    private CategoryListController.RefreshHandle refreshHandle;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentImamsBinding.inflate(inflater, container, false);

        refreshHandle = CategoryListController.bind(
                this,
                "Imams",
                R.id.action_imams_to_chaptersFragment,
                binding.imamsRecyclerView,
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
