package com.novera.konooz_al_islam.ui.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import androidx.annotation.Nullable;

public class StoryDatabaseHelper extends SQLiteOpenHelper {

    public static final String DB_NAME = "stories.db";
    public static final int DB_VERSION = 6;

    // Tables
    private static final String TABLE_CATEGORIES = "categories";
    private static final String TABLE_PERSONS = "persons";
    private static final String TABLE_CHAPTERS = "chapters";

    // Columns for categories
    private static final String COL_CAT_ID = "id";
    private static final String COL_CAT_NAME = "name";

    // Columns for persons
    private static final String COL_PERSON_ID = "id";
    private static final String COL_PERSON_NAME = "name";
    private static final String COL_PERSON_CAT_ID = "category_id";

    // Columns for chapters
    private static final String COL_CHAPTER_ID = "id";
    private static final String COL_CHAPTER_TITLE = "title";
    private static final String COL_CHAPTER_PERSON_ID = "person_id";
    private static final String COL_CHAPTER_STORY = "story";

    private Context context;  // Keep context for JSON loading

    public StoryDatabaseHelper(@Nullable Context context) {
        super(context, DB_NAME, null, DB_VERSION);
        this.context = context;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // Create tables
        String createCategoriesTable = "CREATE TABLE " + TABLE_CATEGORIES + " (" +
                COL_CAT_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_CAT_NAME + " TEXT UNIQUE NOT NULL)";

        String createPersonsTable = "CREATE TABLE " + TABLE_PERSONS + " (" +
                COL_PERSON_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_PERSON_NAME + " TEXT NOT NULL, " +
                COL_PERSON_CAT_ID + " INTEGER, " +
                "FOREIGN KEY(" + COL_PERSON_CAT_ID + ") REFERENCES " + TABLE_CATEGORIES + "(" + COL_CAT_ID + "))";

        String createChaptersTable = "CREATE TABLE " + TABLE_CHAPTERS + " (" +
                COL_CHAPTER_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_CHAPTER_TITLE + " TEXT NOT NULL, " +
                COL_CHAPTER_PERSON_ID + " INTEGER, " +
                COL_CHAPTER_STORY + " TEXT, " +
                "FOREIGN KEY(" + COL_CHAPTER_PERSON_ID + ") REFERENCES " + TABLE_PERSONS + "(" + COL_PERSON_ID + "))";

        db.execSQL(createCategoriesTable);
        db.execSQL(createPersonsTable);
        db.execSQL(createChaptersTable);

        // Insert categories
        insertCategory(db, "Prophets");
        insertCategory(db, "Imams");
        insertCategory(db, "Sahaba");
        insertCategory(db, "Olama");

        // Insert data from JSON files
        com.novera.konooz_al_islam.ui.database.data.ProphetsData.insertFromJson(context, db, this);
        com.novera.konooz_al_islam.ui.database.data.ImamsData.insertFromJson(context, db, this);
        com.novera.konooz_al_islam.ui.database.data.SahabaData.insertFromJson(context, db, this);
        com.novera.konooz_al_islam.ui.database.data.OlamaData.insertFromJson(context, db, this);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Drop tables and recreate if version changed
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_CHAPTERS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_PERSONS);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_CATEGORIES);
        onCreate(db);
    }

    // Insert a category - returns rowId or -1 on failure
    public long insertCategory(SQLiteDatabase db, String name) {
        ContentValues values = new ContentValues();
        values.put(COL_CAT_NAME, name);
        return db.insertWithOnConflict(TABLE_CATEGORIES, null, values, SQLiteDatabase.CONFLICT_IGNORE);
    }

    // Get category ID by name, or -1 if not found
    public long getCategoryId(SQLiteDatabase db, String categoryName) {
        long id = -1;
        String query = "SELECT " + COL_CAT_ID + " FROM " + TABLE_CATEGORIES + " WHERE " + COL_CAT_NAME + " = ?";
        Cursor cursor = db.rawQuery(query, new String[]{categoryName});
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_CAT_ID));
            }
            cursor.close();
        }
        return id;
    }

    // Insert a person - returns rowId or -1 on failure
    public long insertPerson(SQLiteDatabase db, String personName, long categoryId) {
        // Optional: Check if person exists to avoid duplicates
        long existingId = getPersonId(db, personName, categoryId);
        if (existingId != -1) {
            return existingId;
        }

        ContentValues values = new ContentValues();
        values.put(COL_PERSON_NAME, personName);
        values.put(COL_PERSON_CAT_ID, categoryId);
        return db.insert(TABLE_PERSONS, null, values);
    }

    // Get person ID by name and category
    public long getPersonId(SQLiteDatabase db, String personName, long categoryId) {
        long id = -1;
        String query = "SELECT " + COL_PERSON_ID + " FROM " + TABLE_PERSONS + " WHERE " + COL_PERSON_NAME + " = ? AND " + COL_PERSON_CAT_ID + " = ?";
        Cursor cursor = db.rawQuery(query, new String[]{personName, String.valueOf(categoryId)});
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_PERSON_ID));
            }
            cursor.close();
        }
        return id;
    }

    // Insert a chapter - returns rowId or -1 on failure
    public long insertChapter(SQLiteDatabase db, String chapterTitle, long personId) {
        // Optional: Check if chapter exists to avoid duplicates
        long existingId = getChapterId(db, chapterTitle, personId);
        if (existingId != -1) {
            return existingId;
        }

        ContentValues values = new ContentValues();
        values.put(COL_CHAPTER_TITLE, chapterTitle);
        values.put(COL_CHAPTER_PERSON_ID, personId);
        return db.insert(TABLE_CHAPTERS, null, values);
    }

    // Get chapter ID by title and person id
    public long getChapterId(SQLiteDatabase db, String chapterTitle, long personId) {
        long id = -1;
        String query = "SELECT " + COL_CHAPTER_ID + " FROM " + TABLE_CHAPTERS + " WHERE " + COL_CHAPTER_TITLE + " = ? AND " + COL_CHAPTER_PERSON_ID + " = ?";
        Cursor cursor = db.rawQuery(query, new String[]{chapterTitle, String.valueOf(personId)});
        if (cursor != null) {
            if (cursor.moveToFirst()) {
                id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_CHAPTER_ID));
            }
            cursor.close();
        }
        return id;
    }

    // Update the story text of a chapter identified by title and person id - returns number of rows updated
    public int updateChapterStoryByTitle(SQLiteDatabase db, String chapterTitle, long personId, String storyText) {
        ContentValues values = new ContentValues();
        values.put(COL_CHAPTER_STORY, storyText);
        String whereClause = COL_CHAPTER_TITLE + " = ? AND " + COL_CHAPTER_PERSON_ID + " = ?";
        String[] whereArgs = {chapterTitle, String.valueOf(personId)};
        return db.update(TABLE_CHAPTERS, values, whereClause, whereArgs);
    }
}
