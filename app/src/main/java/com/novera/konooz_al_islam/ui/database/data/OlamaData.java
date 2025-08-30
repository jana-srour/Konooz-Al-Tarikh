package com.novera.konooz_al_islam.ui.database.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import com.novera.konooz_al_islam.ui.database.StoryDatabaseHelper;
import com.google.gson.Gson;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class OlamaData {

    // POJO classes to map JSON structure
    public static class Chapter {
        public String title;
        public String story;
    }

    public static class Person {
        public String name;
        public List<Chapter> chapters;
    }

    public static class CategoryData {
        public String category;
        public List<Person> persons;
    }

    // Load JSON string from assets
    private static String loadJSONFromAsset(Context context, String filename) {
        String json = null;
        try {
            InputStream is = context.getAssets().open(filename);
            int size = is.available();
            byte[] buffer = new byte[size];
            is.read(buffer);
            is.close();
            json = new String(buffer, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            ex.printStackTrace();
            return null;
        }
        return json;
    }

    // Main method to insert all data from JSON
    public static void insertFromJson(Context context, SQLiteDatabase db, StoryDatabaseHelper helper) {
        String json = loadJSONFromAsset(context, "olama_stories.json");
        if (json == null) return;

        Gson gson = new Gson();
        CategoryData data = gson.fromJson(json, CategoryData.class);
        if (data == null || data.category == null || data.persons == null) return;

        long categoryId = helper.getCategoryId(db, data.category);
        if (categoryId == -1) return;

        for (Person person : data.persons) {
            long personId = helper.insertPerson(db, person.name, categoryId);

            if (person.chapters != null) {
                for (Chapter chapter : person.chapters) {
                    helper.insertChapter(db, chapter.title, personId);
                    helper.updateChapterStoryByTitle(db, chapter.title, personId, chapter.story);
                }
            }
        }
    }
}
