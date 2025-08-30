package com.novera.konooz_al_islam.model;

public class Story {
    private int id;
    private String title;
    private String content;

    public Story(int id, String title, String content) {
        this.id = id;
        this.title = title;
        this.content = content;
    }

    public Story(int id, String title) {
        this.id = id;
        this.title = title;
    }

    public Story(String title, String content) {
        this.title = title;
        this.content = content;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
}

