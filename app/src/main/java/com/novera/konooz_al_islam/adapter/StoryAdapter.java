package com.novera.konooz_al_islam.adapter;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.novera.konooz_al_islam.R;
import com.novera.konooz_al_islam.model.Story;

import java.util.ArrayList;
import java.util.List;

public class StoryAdapter extends RecyclerView.Adapter<StoryAdapter.StoryViewHolder> {

    private final List<Story> fullStoryList = new ArrayList<>();
    private final List<Story> filteredStoryList = new ArrayList<>();
    private final OnItemClickListener listener;
    private String currentQuery = "";

    public interface OnItemClickListener {
        void onItemClick(Story story);
    }

    public StoryAdapter(List<Story> stories, OnItemClickListener listener) {
        if (stories != null) {
            this.fullStoryList.addAll(stories);
            this.filteredStoryList.addAll(stories);
        }
        this.listener = listener;
    }

    public void updateStories(List<Story> stories) {
        fullStoryList.clear();
        if (stories != null) {
            fullStoryList.addAll(stories);
        }
        filter(currentQuery);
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
        holder.title.setText(story.getName());

        String subtitle = story.getSubtitle();
        if (TextUtils.isEmpty(subtitle)) {
            holder.subtitle.setText("اضغط لاستعراض الفصول");
        } else {
            holder.subtitle.setText(subtitle);
        }

        long count = story.getChapterCount();
        if (count > 0) {
            holder.chapterBadge.setVisibility(View.VISIBLE);
            holder.chapterBadge.setText(count == 1 ? "فصل واحد" : count + " فصول");
        } else {
            holder.chapterBadge.setVisibility(View.GONE);
        }

        String imageUrl = story.getImageUrl();
        if (!TextUtils.isEmpty(imageUrl) && (imageUrl.startsWith("http://") || imageUrl.startsWith("https://"))) {
            Glide.with(holder.thumbnail.getContext())
                    .load(imageUrl)
                    .placeholder(R.drawable.ic_book_24)
                    .error(R.drawable.ic_book_24)
                    .centerCrop()
                    .into(holder.thumbnail);
        } else {
            Glide.with(holder.thumbnail.getContext()).clear(holder.thumbnail);
            holder.thumbnail.setImageResource(R.drawable.ic_book_24);
        }

        holder.itemView.setOnClickListener(v -> listener.onItemClick(story));
    }

    @Override
    public int getItemCount() {
        return filteredStoryList.size();
    }

    public void filter(String query) {
        currentQuery = query != null ? query : "";
        filteredStoryList.clear();
        if (currentQuery.trim().isEmpty()) {
            filteredStoryList.addAll(fullStoryList);
        } else {
            String lowerQuery = currentQuery.toLowerCase();
            for (Story story : fullStoryList) {
                String title = story.getName();
                String sub = story.getSubtitle();
                if ((title != null && title.toLowerCase().contains(lowerQuery)) ||
                        (sub != null && sub.toLowerCase().contains(lowerQuery))) {
                    filteredStoryList.add(story);
                }
            }
        }
        notifyDataSetChanged();
    }

    static class StoryViewHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView subtitle;
        final TextView chapterBadge;
        final ImageView thumbnail;

        StoryViewHolder(View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.storyTitle);
            subtitle = itemView.findViewById(R.id.storySubtitle);
            chapterBadge = itemView.findViewById(R.id.storyChapterBadge);
            thumbnail = itemView.findViewById(R.id.storyThumbnail);
        }
    }
}
