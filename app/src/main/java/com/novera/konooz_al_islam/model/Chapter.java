package com.novera.konooz_al_islam.model;

import androidx.annotation.Keep;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.IgnoreExtraProperties;
import com.google.firebase.firestore.ServerTimestamp;

@Keep
@IgnoreExtraProperties
public class Chapter {

    @DocumentId
    private String docId = "";
    private String userId = "";
    private String personId = "";
    private String category = "";
    private String title = "";
    private String story = "";
    private String imageUrl = "";
    private long orderIndex = 0L;

    @ServerTimestamp
    private Timestamp createdAt;
    @ServerTimestamp
    private Timestamp updatedAt;

    public Chapter() {
        // Required empty constructor for Firestore deserialization
    }

    public Chapter(String docId, String userId, String personId, String category,
                   String title, String story, String imageUrl, long orderIndex) {
        this.docId = docId != null ? docId : "";
        this.userId = userId != null ? userId : "";
        this.personId = personId != null ? personId : "";
        this.category = category != null ? category : "";
        this.title = title != null ? title : "";
        this.story = story != null ? story : "";
        this.imageUrl = imageUrl != null ? imageUrl : "";
        this.orderIndex = orderIndex;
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

    public String getPersonId() {
        return personId != null ? personId : "";
    }

    public void setPersonId(String personId) {
        this.personId = personId != null ? personId : "";
    }

    public String getCategory() {
        return category != null ? category : "";
    }

    public void setCategory(String category) {
        this.category = category != null ? category : "";
    }

    public String getTitle() {
        return title != null ? title : "";
    }

    public void setTitle(String title) {
        this.title = title != null ? title : "";
    }

    public String getStory() {
        return story != null ? story : "";
    }

    public void setStory(String story) {
        this.story = story != null ? story : "";
    }

    public String getImageUrl() {
        return imageUrl != null ? imageUrl : "";
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl != null ? imageUrl : "";
    }

    public long getOrderIndex() {
        return orderIndex;
    }

    public void setOrderIndex(long orderIndex) {
        this.orderIndex = orderIndex;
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
