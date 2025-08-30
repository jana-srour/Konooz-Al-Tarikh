package com.novera.konooz_al_islam.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.novera.konooz_al_islam.R;
import com.novera.konooz_al_islam.model.Story;

import java.util.ArrayList;
import java.util.List;

public class StoryAdapter extends RecyclerView.Adapter<StoryAdapter.StoryViewHolder> {

    private List<Story> fullStoryList;      // full original list
    private List<Story> filteredStoryList;  // filtered list shown in RecyclerView
    private OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemClick(Story story);
    }

    public StoryAdapter(List<Story> stories, OnItemClickListener listener) {
        this.fullStoryList = new ArrayList<>(stories);  // copy of original list
        this.filteredStoryList = new ArrayList<>(stories);
        this.listener = listener;
    }

    @NonNull
    @Override
    public StoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_story, parent, false);
        return new StoryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull StoryViewHolder holder, int position) {
        Story story = filteredStoryList.get(position);
        holder.title.setText(story.getTitle());
        holder.itemView.setOnClickListener(v -> listener.onItemClick(story));
    }

    @Override
    public int getItemCount() {
        return filteredStoryList.size();
    }

    // New filter method
    public void filter(String query) {
        filteredStoryList.clear();
        if (query == null || query.trim().isEmpty()) {
            filteredStoryList.addAll(fullStoryList);
        } else {
            String lowerQuery = query.toLowerCase();
            for (Story story : fullStoryList) {
                String title = story.getTitle();
                String content = story.getContent();
                if ((title != null && title.toLowerCase().contains(lowerQuery)) ||
                        (content != null && content.toLowerCase().contains(lowerQuery))) {
                    filteredStoryList.add(story);
                }
            }
        }
        notifyDataSetChanged();
    }


    static class StoryViewHolder extends RecyclerView.ViewHolder {
        TextView title;

        StoryViewHolder(View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.storyTitle);
        }
    }
}
