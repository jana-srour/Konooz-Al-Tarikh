package com.novera.konooz_al_islam.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.novera.konooz_al_islam.R;
import com.novera.konooz_al_islam.model.Chapter;

import java.util.List;

public class ChapterAdapter extends RecyclerView.Adapter<ChapterAdapter.ViewHolder> {

    public interface OnChapterClickListener {
        void onClick(Chapter chapter);
    }

    private List<Chapter> chapters;
    private final OnChapterClickListener listener;

    public ChapterAdapter(List<Chapter> chapters, OnChapterClickListener listener) {
        this.chapters = chapters;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ChapterAdapter.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chapter, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ChapterAdapter.ViewHolder holder, int position) {
        Chapter chapter = chapters.get(position);
        holder.titleTextView.setText(chapter.getTitle());

        String content = chapter.getStory();
        String snippet = content.length() > 100 ? content.substring(0, 100) + "..." : content;
        holder.descriptionTextView.setText(snippet);

        holder.itemView.setOnClickListener(v -> listener.onClick(chapter));
    }

    @Override
    public int getItemCount() {
        return chapters.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView titleTextView;
        TextView descriptionTextView;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            titleTextView = itemView.findViewById(R.id.chapterTitleTextView);
            descriptionTextView = itemView.findViewById(R.id.chapterDescriptionTextView);
        }
    }
}
