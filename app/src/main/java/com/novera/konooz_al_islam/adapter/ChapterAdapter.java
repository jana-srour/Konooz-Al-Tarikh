package com.novera.konooz_al_islam.adapter;

import android.text.Html;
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
import com.novera.konooz_al_islam.model.Chapter;

import java.util.ArrayList;
import java.util.List;

public class ChapterAdapter extends RecyclerView.Adapter<ChapterAdapter.ViewHolder> {

    public interface OnChapterClickListener {
        void onClick(Chapter chapter);
    }

    private final List<Chapter> chapters = new ArrayList<>();
    private final OnChapterClickListener listener;

    public ChapterAdapter(List<Chapter> chapters, OnChapterClickListener listener) {
        if (chapters != null) {
            this.chapters.addAll(chapters);
        }
        this.listener = listener;
    }

    public void updateChapters(List<Chapter> newChapters) {
        chapters.clear();
        if (newChapters != null) {
            chapters.addAll(newChapters);
        }
        notifyDataSetChanged();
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
        holder.indexBadge.setText(String.valueOf(position + 1));
        holder.titleTextView.setText(chapter.getTitle());

        String rawContent = chapter.getStory() != null ? chapter.getStory() : "";
        String plain = Html.fromHtml(rawContent, Html.FROM_HTML_MODE_LEGACY).toString().trim();
        String snippet = plain.length() > 110 ? plain.substring(0, 110) + "..." : plain;
        holder.descriptionTextView.setText(snippet);

        String imageUrl = chapter.getImageUrl();
        if (!TextUtils.isEmpty(imageUrl) && (imageUrl.startsWith("http://") || imageUrl.startsWith("https://"))) {
            holder.thumbnail.setVisibility(View.VISIBLE);
            Glide.with(holder.thumbnail.getContext())
                    .load(imageUrl)
                    .placeholder(R.drawable.ic_book_24)
                    .error(R.drawable.ic_book_24)
                    .centerCrop()
                    .into(holder.thumbnail);
        } else {
            Glide.with(holder.thumbnail.getContext()).clear(holder.thumbnail);
            holder.thumbnail.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> listener.onClick(chapter));
    }

    @Override
    public int getItemCount() {
        return chapters.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView indexBadge;
        final TextView titleTextView;
        final TextView descriptionTextView;
        final ImageView thumbnail;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            indexBadge = itemView.findViewById(R.id.chapterIndexBadge);
            titleTextView = itemView.findViewById(R.id.chapterTitleTextView);
            descriptionTextView = itemView.findViewById(R.id.chapterDescriptionTextView);
            thumbnail = itemView.findViewById(R.id.chapterThumbnail);
        }
    }
}
