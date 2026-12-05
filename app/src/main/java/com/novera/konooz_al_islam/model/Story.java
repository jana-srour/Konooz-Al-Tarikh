package com.novera.konooz_al_islam.model;

import androidx.annotation.Keep;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.Exclude;
import com.google.firebase.firestore.IgnoreExtraProperties;
import com.google.firebase.firestore.ServerTimestamp;

@Keep
@IgnoreExtraProperties
public class Story {

    @DocumentId
    private String docId = "";
    private String userId = "";
    private String category = "";
    private String name = "";
    private String subtitle = "";
    private String imageUrl = "";
    private long chapterCount = 0L;

    @ServerTimestamp
    private Timestamp createdAt;
    @ServerTimestamp
    private Timestamp updatedAt;

    public Story() {
        // Required empty constructor for Firestore deserialization
    }

    public Story(String docId, String userId, String category, String name,
                 String subtitle, String imageUrl, long chapterCount) {
        this.docId = docId != null ? docId : "";
        this.userId = userId != null ? userId : "";
        this.category = category != null ? category : "";
        this.name = name != null ? name : "";
        this.subtitle = subtitle != null ? subtitle : "";
        this.imageUrl = imageUrl != null ? imageUrl : "";
        this.chapterCount = chapterCount;
    }

    public String getDocId() {
        return docId != null ? docId : "";
    }

    public void setDocId(String docId) {
        this.docId = docId != null ? docId : "";
    }

    public String getUserId() {
        return userId != null ? userId : "";
    }

    public void setUserId(String userId) {
        this.userId = userId != null ? userId : "";
    }

    public String getCategory() {
        return category != null ? category : "";
    }

    public void setCategory(String category) {
        this.category = category != null ? category : "";
    }

    public String getName() {
        return name != null ? name : "";
    }

    public void setName(String name) {
        this.name = name != null ? name : "";
    }

    @Exclude
    public String getTitle() {
        return getName();
    }

    public String getSubtitle() {
        return subtitle != null ? subtitle : "";
    }

    public void setSubtitle(String subtitle) {
        this.subtitle = subtitle != null ? subtitle : "";
    }

    public String getImageUrl() {
        return imageUrl != null ? imageUrl : "";
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl != null ? imageUrl : "";
    }

    public long getChapterCount() {
        return chapterCount;
    }

    public void setChapterCount(long chapterCount) {
        this.chapterCount = chapterCount;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Timestamp updatedAt) {
        this.updatedAt = updatedAt;
    }
}
