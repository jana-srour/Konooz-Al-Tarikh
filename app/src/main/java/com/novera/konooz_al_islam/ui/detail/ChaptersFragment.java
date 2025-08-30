package com.novera.konooz_al_islam.ui.detail;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.novera.konooz_al_islam.R;
import com.novera.konooz_al_islam.adapter.ChapterAdapter;
import com.novera.konooz_al_islam.model.Chapter;
import com.novera.konooz_al_islam.ui.database.StoryRepository;

import java.util.List;

public class ChaptersFragment extends Fragment {

    private TextView storyTitleTextView;
    private RecyclerView chaptersRecyclerView;
    private StoryRepository storyRepository;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {

        View root = inflater.inflate(R.layout.fragment_chapters, container, false);

        storyTitleTextView = root.findViewById(R.id.storyTitleTextView);
        chaptersRecyclerView = root.findViewById(R.id.chaptersRecyclerView);
        storyRepository = new StoryRepository(requireContext());

        Bundle args = getArguments();
        int personId = args != null ? args.getInt("personId") : -1;
        String personName = args != null ? args.getString("personName") : "";

        storyTitleTextView.setText(personName);

        if (personId != -1) {
            List<Chapter> chapters = storyRepository.getChaptersByPersonId(personId);

            ChapterAdapter adapter = new ChapterAdapter(chapters, chapter -> {
                Bundle bundle = new Bundle();
                bundle.putString("title", chapter.getTitle());
                bundle.putString("content", chapter.getStory());

                NavHostFragment.findNavController(this)
                        .navigate(R.id.action_chaptersFragment_to_storyDetailFragment, bundle);
            });

            chaptersRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
            chaptersRecyclerView.setAdapter(adapter);
        }

        return root;
    }
}
