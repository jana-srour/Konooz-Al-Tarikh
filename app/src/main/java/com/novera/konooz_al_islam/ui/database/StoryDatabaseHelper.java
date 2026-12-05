package com.novera.konooz_al_islam.ui.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import androidx.annotation.Nullable;

import com.novera.konooz_al_islam.model.Chapter;
import com.novera.konooz_al_islam.model.Story;

import java.util.ArrayList;
import java.util.List;

/**
 * Local SQLite offline cache for Cloud Firestore story data.
 * Serves all reads offline with zero Firestore network requests once synced,
 * and updates atomically only when cloud metadata detects a change.
 */
public class StoryDatabaseHelper extends SQLiteOpenHelper {

    public static final String DB_NAME = "stories_cache.db";
    public static final int DB_VERSION = 3;

    private static final String TABLE_PERSONS_CACHE = "persons_cache";
    private static final String TABLE_CHAPTERS_CACHE = "chapters_cache";

    public StoryDatabaseHelper(@Nullable Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_PERSONS_CACHE + " (" +
                "doc_id TEXT NOT NULL, " +
                "user_id TEXT NOT NULL, " +
                "category TEXT NOT NULL, " +
                "name TEXT NOT NULL, " +
                "subtitle TEXT, " +
                "image_url TEXT, " +
                "chapter_count INTEGER DEFAULT 0, " +
                "updated_at INTEGER DEFAULT 0, " +
                "PRIMARY KEY (user_id, doc_id))");

        db.execSQL("CREATE INDEX idx_persons_user_cat ON " + TABLE_PERSONS_CACHE + "(user_id, category)");

        db.execSQL("CREATE TABLE " + TABLE_CHAPTERS_CACHE + " (" +
                "doc_id TEXT NOT NULL, " +
                "user_id TEXT NOT NULL, " +
                "person_id TEXT NOT NULL, " +
                "category TEXT NOT NULL, " +
                "title TEXT NOT NULL, " +
                "story TEXT NOT NULL, " +
                "image_url TEXT, " +
                "order_index INTEGER DEFAULT 0, " +
                "updated_at INTEGER DEFAULT 0, " +
                "PRIMARY KEY (user_id, doc_id))");

        db.execSQL("CREATE INDEX idx_chapters_user_person ON " + TABLE_CHAPTERS_CACHE + "(user_id, person_id)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_CHAPTERS_CACHE);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_PERSONS_CACHE);
        onCreate(db);
    }

    public synchronized boolean hasLocalLibrary(String userId) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM " + TABLE_PERSONS_CACHE + " WHERE user_id = ?",
                new String[]{userId})) {
            return c.moveToFirst() && c.getInt(0) > 0;
        }
    }

    public synchronized void replaceFullLibraryCache(String userId, List<Story> persons, List<Chapter> chapters) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(TABLE_CHAPTERS_CACHE, "user_id = ?", new String[]{userId});
            db.delete(TABLE_PERSONS_CACHE, "user_id = ?", new String[]{userId});
            long now = System.currentTimeMillis();

            for (Story s : persons) {
                ContentValues cv = new ContentValues();
                cv.put("doc_id", s.getDocId());
                cv.put("user_id", userId);
                cv.put("category", s.getCategory());
                cv.put("name", s.getName());
                cv.put("subtitle", s.getSubtitle());
                cv.put("image_url", s.getImageUrl());
                cv.put("chapter_count", s.getChapterCount());
                cv.put("updated_at", now);
                db.insertWithOnConflict(TABLE_PERSONS_CACHE, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            }

            for (Chapter ch : chapters) {
                ContentValues cv = new ContentValues();
                cv.put("doc_id", ch.getDocId());
                cv.put("user_id", userId);
                cv.put("person_id", ch.getPersonId());
                cv.put("category", ch.getCategory());
                cv.put("title", ch.getTitle());
                cv.put("story", ch.getStory());
                cv.put("image_url", ch.getImageUrl());
                cv.put("order_index", ch.getOrderIndex());
                cv.put("updated_at", now);
                db.insertWithOnConflict(TABLE_CHAPTERS_CACHE, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public synchronized List<Story> getCachedPersons(String userId, String category) {
        List<Story> result = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(
                TABLE_PERSONS_CACHE,
                new String[]{"doc_id", "user_id", "category", "name", "subtitle", "image_url", "chapter_count"},
                "user_id = ? AND category = ?",
                new String[]{userId, category},
                null, null, "name COLLATE NOCASE ASC"
        )) {
            while (cursor.moveToNext()) {
                result.add(new Story(
                        cursor.getString(0),
                        cursor.getString(1),
                        cursor.getString(2),
                        cursor.getString(3),
                        cursor.getString(4),
                        cursor.getString(5),
                        cursor.getLong(6)
                ));
            }
        }
        return result;
    }

    public synchronized List<Chapter> getCachedChapters(String userId, String personId) {
        List<Chapter> result = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(
                TABLE_CHAPTERS_CACHE,
                new String[]{"doc_id", "user_id", "person_id", "category", "title", "story", "image_url", "order_index"},
                "user_id = ? AND person_id = ?",
                new String[]{userId, personId},
                null, null, "order_index ASC, title COLLATE NOCASE ASC"
        )) {
            while (cursor.moveToNext()) {
                result.add(new Chapter(
                        cursor.getString(0),
                        cursor.getString(1),
                        cursor.getString(2),
                        cursor.getString(3),
                        cursor.getString(4),
                        cursor.getString(5),
                        cursor.getString(6),
                        cursor.getLong(7)
                ));
            }
        }
        return result;
    }
}
