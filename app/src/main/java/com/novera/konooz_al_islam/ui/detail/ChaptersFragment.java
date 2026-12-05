package com.novera.konooz_al_islam.ui.detail;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.novera.konooz_al_islam.R;
import com.novera.konooz_al_islam.adapter.ChapterAdapter;
import com.novera.konooz_al_islam.ui.database.StoryRepository;

import java.util.ArrayList;

public class ChaptersFragment extends Fragment {

    private TextView storyTitleTextView;
    private TextView chaptersCountSubtitle;
    private ImageView personHeaderImage;
    private ProgressBar chaptersLoading;
    private RecyclerView chaptersRecyclerView;
    private StoryRepository storyRepository;
    private ChapterAdapter adapter;

    private String personId = "";
    private String personName = "";
    private String personImageUrl = "";

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {

        View root = inflater.inflate(R.layout.fragment_chapters, container, false);

        storyTitleTextView = root.findViewById(R.id.storyTitleTextView);
        chaptersCountSubtitle = root.findViewById(R.id.chaptersCountSubtitle);
        personHeaderImage = root.findViewById(R.id.personHeaderImage);
        chaptersLoading = root.findViewById(R.id.chaptersLoading);
        chaptersRecyclerView = root.findViewById(R.id.chaptersRecyclerView);

        storyRepository = new StoryRepository(requireContext());

        Bundle args = getArguments();
        if (args != null) {
            personId = args.getString("personId", "");
            personName = args.getString("personName", "");
            personImageUrl = args.getString("personImageUrl", "");
        }

        storyTitleTextView.setText(personName);
        if (!TextUtils.isEmpty(personImageUrl) &&
                (personImageUrl.startsWith("http://") || personImageUrl.startsWith("https://"))) {
            Glide.with(this)
                    .load(personImageUrl)
                    .placeholder(R.drawable.ic_book_24)
                    .error(R.drawable.ic_book_24)
                    .centerCrop()
                    .into(personHeaderImage);
        } else {
            personHeaderImage.setImageResource(R.drawable.ic_book_24);
        }

        adapter = new ChapterAdapter(new ArrayList<>(), chapter -> {
            Bundle bundle = new Bundle();
            bundle.putString("title", chapter.getTitle());
            bundle.putString("content", chapter.getStory());
            String heroUrl = !TextUtils.isEmpty(chapter.getImageUrl())
                    ? chapter.getImageUrl()
                    : personImageUrl;
            bundle.putString("imageUrl", heroUrl);

            NavHostFragment.findNavController(this)
                    .navigate(R.id.action_chaptersFragment_to_storyDetailFragment, bundle);
        });

        chaptersRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        chaptersRecyclerView.setAdapter(adapter);

        loadChapters();

        return root;
    }

    private void loadChapters() {
        if (TextUtils.isEmpty(personId)) return;
        chaptersLoading.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);

        storyRepository.getChaptersByPersonId(personId, (chapters, fromCache, warning) -> {
            if (!isAdded()) return;
            chaptersLoading.setVisibility(View.GONE);
            int currentCount = chapters.size();
            adapter.updateChapters(chapters);

            if (currentCount == 0) {
                chaptersCountSubtitle.setText(warning != null ? warning : "لا توجد فصول متاحة");
            } else if (currentCount == 1) {
                chaptersCountSubtitle.setText("فصل واحد");
            } else {
                chaptersCountSubtitle.setText(currentCount + " فصول");
            }
        });
    }
}
