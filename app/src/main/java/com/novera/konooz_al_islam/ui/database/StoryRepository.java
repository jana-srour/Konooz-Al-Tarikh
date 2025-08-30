package com.novera.konooz_al_islam.ui.database;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.novera.konooz_al_islam.model.Chapter;
import com.novera.konooz_al_islam.model.Story;

import java.util.ArrayList;
import java.util.List;

public class StoryRepository {
    private final StoryDatabaseHelper dbHelper;

    public StoryRepository(Context context) {
        dbHelper = new StoryDatabaseHelper(context);
    }

    // Get all persons by category name (e.g. "prophets", "olama", "sahaba")
    public List<Story> getPersonsByCategory(String categoryName) {
        List<Story> stories = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();

        String query = "SELECT persons.id, persons.name FROM persons " +
                "JOIN categories ON persons.category_id = categories.id " +
                "WHERE categories.name = ?";
        Cursor cursor = db.rawQuery(query, new String[]{categoryName});

        if (cursor.moveToFirst()) {
            do {
                int id = cursor.getInt(0);
                String name = cursor.getString(1);
                stories.add(new Story(id, name)); // Just ID and name
            } while (cursor.moveToNext());
        }

        cursor.close();
        db.close();
        return stories;
    }

    // Get all chapters by person ID
    public List<Chapter> getChaptersByPersonId(int personId) {
        List<Chapter> chapters = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();

        Cursor cursor = db.query("chapters", new String[]{"id", "title", "story", "person_id"}, "person_id = ?", new String[]{String.valueOf(personId)}, null, null, null);

        while (cursor.moveToNext()) {
            int id = cursor.getInt(cursor.getColumnIndexOrThrow("id"));
            String title = cursor.getString(cursor.getColumnIndexOrThrow("title"));
            String story = cursor.getString(cursor.getColumnIndexOrThrow("story"));
            int pId = cursor.getInt(cursor.getColumnIndexOrThrow("person_id"));

            chapters.add(new Chapter(id, title, story, pId));
        }
        cursor.close();
        return chapters;
    }

}
