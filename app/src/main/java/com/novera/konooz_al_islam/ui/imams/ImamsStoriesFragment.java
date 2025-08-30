package com.novera.konooz_al_islam.ui.imams;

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
import com.novera.konooz_al_islam.databinding.FragmentImamsBinding;
import com.novera.konooz_al_islam.model.Story;
import com.novera.konooz_al_islam.ui.database.StoryRepository;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;

public class ImamsStoriesFragment extends Fragment {

    private FragmentImamsBinding binding;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {

        binding = FragmentImamsBinding.inflate(inflater, container, false);
        View root = binding.getRoot();

        // Load Imams persons from DB
        StoryRepository repository = new StoryRepository(requireContext());
        List<Story> persons = repository.getPersonsByCategory("Imams");

        StoryAdapter adapter = new StoryAdapter(persons, story -> {
            // Pass person id and name to chapters fragment
            Bundle bundle = new Bundle();
            bundle.putInt("personId", story.getId());
            bundle.putString("personName", story.getTitle());

            NavHostFragment.findNavController(this)
                    .navigate(R.id.action_imams_to_chaptersFragment, bundle);
        });

        binding.imamsRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        binding.imamsRecyclerView.setAdapter(adapter);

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
