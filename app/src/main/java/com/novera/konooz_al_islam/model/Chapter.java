package com.novera.konooz_al_islam.model;

public class Chapter {
    private int id;
    private String title;
    private String story;
    private int personId;

    public Chapter(int id, String title, String story, int personId) {
        this.id = id;
        this.title = title;
        this.story = story;
        this.personId = personId;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getStory() { return story; }
    public int getPersonId() { return personId; }
}
