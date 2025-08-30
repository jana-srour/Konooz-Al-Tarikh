package com.novera.konooz_al_islam.ui.olama;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.novera.konooz_al_islam.R;
import com.novera.konooz_al_islam.adapter.StoryAdapter;
import com.novera.konooz_al_islam.databinding.FragmentOlamaBinding;
import com.novera.konooz_al_islam.model.Story;
import com.novera.konooz_al_islam.ui.database.StoryRepository;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;

public class OlamaStoriesFragment extends Fragment {

    private FragmentOlamaBinding binding;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {

        binding = FragmentOlamaBinding.inflate(inflater, container, false);
        View root = binding.getRoot();

        StoryRepository repository = new StoryRepository(requireContext());
        List<Story> persons = repository.getPersonsByCategory("Olama");

        StoryAdapter adapter = new StoryAdapter(persons, story -> {
            Bundle bundle = new Bundle();
            bundle.putInt("personId", story.getId());        // pass personId
            bundle.putString("personName", story.getTitle()); // pass personName

            NavHostFragment.findNavController(this)
                    .navigate(R.id.action_olama_to_chaptersFragment, bundle);
        });

        binding.OlamaRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        binding.OlamaRecyclerView.setAdapter(adapter);

        TextInputEditText searchEditText = binding.searchBox.searchEditText;
        searchEditText.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                adapter.filter(s.toString());
            }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });

        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
