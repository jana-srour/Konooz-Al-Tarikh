package com.novera.konooz_al_islam.ui.database;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import androidx.annotation.NonNull;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.firestore.PersistentCacheSettings;
import com.google.firebase.firestore.Source;
import com.novera.konooz_al_islam.R;
import com.novera.konooz_al_islam.model.Chapter;
import com.novera.konooz_al_islam.model.Story;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Quota-friendly, offline-first repository backed by Cloud Firestore + local SQLite cache,
 * with local Guest Mode support for users who browse without signing in.
 */
public class StoryRepository {

    public interface StoriesCallback {
        void onResult(List<Story> stories, boolean fromCache, String warningMessage);
    }

    public interface ChaptersCallback {
        void onResult(List<Chapter> chapters, boolean fromCache, String warningMessage);
    }

    public interface SyncCallback {
        void onComplete(boolean updated, String message);
    }

    private static final String PREFS_NAME = "konooz_sync_prefs";
    private static final String KEY_GUEST_MODE = "guest_mode_enabled";
    private static final String KEY_SAVED_EMAIL = "saved_signed_in_email";
    public static final String GUEST_LOCAL_UID = "__guest_local__";
    private static final long CACHE_SIZE_BYTES = 100L * 1024L * 1024L;

    private static volatile boolean settingsConfigured = false;
    private static volatile String sessionCheckedUid = null;
    private static volatile boolean syncInFlight = false;
    private static final List<SyncCallback> pendingWaiters = new CopyOnWriteArrayList<>();

    private final Context appContext;
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;
    private final StoryDatabaseHelper sqliteCache;
    private final SharedPreferences prefs;

    public StoryRepository(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        String databaseId = appContext.getString(R.string.firestore_database_id);
        this.db = FirebaseFirestore.getInstance(databaseId);
        configureOfflinePersistence(this.db);
        this.auth = FirebaseAuth.getInstance();
        this.sqliteCache = new StoryDatabaseHelper(appContext);
        this.prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private static synchronized void configureOfflinePersistence(FirebaseFirestore firestore) {
        if (settingsConfigured) return;
        try {
            FirebaseFirestoreSettings settings = new FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                            PersistentCacheSettings.newBuilder()
                                    .setSizeBytes(CACHE_SIZE_BYTES)
                                    .build()
                    )
                    .build();
            firestore.setFirestoreSettings(settings);
        } catch (IllegalStateException ignored) {
        }
        settingsConfigured = true;
    }

    public static boolean isGuestMode(@NonNull Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_GUEST_MODE, false);
    }

    public static void setGuestMode(@NonNull Context context, boolean enabled) {
        context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_GUEST_MODE, enabled)
                .apply();
    }

    public static void saveSignedInEmail(@NonNull Context context, String email) {
        if (TextUtils.isEmpty(email)) return;
        context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_EMAIL, email.trim())
                .apply();
    }

    public static String getSavedSignedInEmail(@NonNull Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_SAVED_EMAIL, "");
    }

    public static void clearSavedSignedInEmail(@NonNull Context context) {
        context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_SAVED_EMAIL)
                .apply();
    }

    public static void resetSessionSyncFlag() {
        sessionCheckedUid = null;
    }

    private String getCurrentUidOrNull() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || TextUtils.isEmpty(user.getUid())) {
            return null;
        }
        return user.getUid();
    }

    private boolean ensureGuestLocalLibrary() {
        String bundledChecksum = InitialCloudSeeder.computeAssetsChecksum(appContext);
        String savedChecksum = prefs.getString(key(GUEST_LOCAL_UID, "checksum"), "");
        int savedSchema = prefs.getInt(key(GUEST_LOCAL_UID, "schema_version"), 0);
        boolean hasLocal = sqliteCache.hasLocalLibrary(GUEST_LOCAL_UID);

        if (!hasLocal || savedSchema < InitialCloudSeeder.SCHEMA_VERSION || !bundledChecksum.equals(savedChecksum)) {
            InitialCloudSeeder.ParsedLibrary parsed = InitialCloudSeeder.loadParsedAssets(appContext);
            if (!parsed.stories.isEmpty()) {
                for (Story s : parsed.stories) s.setUserId(GUEST_LOCAL_UID);
                for (Chapter c : parsed.chapters) c.setUserId(GUEST_LOCAL_UID);
                sqliteCache.replaceFullLibraryCache(GUEST_LOCAL_UID, parsed.stories, parsed.chapters);
                prefs.edit()
                        .putString(key(GUEST_LOCAL_UID, "checksum"), parsed.checksum)
                        .putInt(key(GUEST_LOCAL_UID, "schema_version"), InitialCloudSeeder.SCHEMA_VERSION)
                        .apply();
                return true;
            }
        }
        return false;
    }

    public void getPersonsByCategory(String category, StoriesCallback callback) {
        String uid = getCurrentUidOrNull();
        if (uid == null) {
            if (isGuestMode(appContext)) {
                ensureGuestLocalLibrary();
                List<Story> guestStories = sqliteCache.getCachedPersons(GUEST_LOCAL_UID, category);
                callback.onResult(guestStories, true,
                        guestStories.isEmpty() ? "لا توجد قصص متاحة حالياً" : null);
            } else {
                callback.onResult(new ArrayList<>(), true, "يرجى تسجيل الدخول للمزامنة");
            }
            return;
        }

        boolean hasLocal = sqliteCache.hasLocalLibrary(uid);
        List<Story> localStories = hasLocal ? sqliteCache.getCachedPersons(uid, category) : new ArrayList<>();

        if (hasLocal) {
            callback.onResult(localStories, true, null);
            if (!uid.equals(sessionCheckedUid)) {
                syncIfRemoteChanged(uid, false, (updated, msg) -> {
                    if (updated) {
                        callback.onResult(sqliteCache.getCachedPersons(uid, category), false, null);
                    }
                });
            }
            return;
        }

        syncIfRemoteChanged(uid, true, (updated, msg) -> {
            List<Story> afterSync = sqliteCache.getCachedPersons(uid, category);
            callback.onResult(afterSync, !updated, afterSync.isEmpty() ? msg : null);
        });
    }

    public void getChaptersByPersonId(String personId, ChaptersCallback callback) {
        if (TextUtils.isEmpty(personId)) {
            callback.onResult(new ArrayList<>(), true, "لا توجد فصول متاحة");
            return;
        }

        String uid = getCurrentUidOrNull();
        if (uid == null) {
            if (isGuestMode(appContext)) {
                ensureGuestLocalLibrary();
                List<Chapter> guestChapters = sqliteCache.getCachedChapters(GUEST_LOCAL_UID, personId);
                callback.onResult(guestChapters, true, null);
            } else {
                callback.onResult(new ArrayList<>(), true, "يرجى تسجيل الدخول للمزامنة");
            }
            return;
        }

        List<Chapter> cached = sqliteCache.getCachedChapters(uid, personId);
        if (!cached.isEmpty() || sqliteCache.hasLocalLibrary(uid)) {
            callback.onResult(cached, true, null);
            return;
        }

        syncIfRemoteChanged(uid, true, (updated, msg) -> {
            List<Chapter> afterSync = sqliteCache.getCachedChapters(uid, personId);
            callback.onResult(afterSync, !updated, afterSync.isEmpty() ? msg : null);
        });
    }

    public void forceCheckForUpdates(SyncCallback callback) {
        String uid = getCurrentUidOrNull();
        if (uid == null) {
            if (isGuestMode(appContext)) {
                boolean updated = ensureGuestLocalLibrary();
                if (callback != null) {
                    callback.onComplete(updated,
                            "وضع الزائر يعمل محلياً؛ سجّل الدخول بحساب Google للمزامنة السحابية");
                }
            } else if (callback != null) {
                callback.onComplete(false, "يرجى تسجيل الدخول أولاً");
            }
            return;
        }
        sessionCheckedUid = null;
        syncIfRemoteChanged(uid, true, callback);
    }

    private void syncIfRemoteChanged(String uid, boolean explicitFeedback, SyncCallback callback) {
        synchronized (StoryRepository.class) {
            if (callback != null) pendingWaiters.add(callback);
            if (syncInFlight) return;
            syncInFlight = true;
        }

        String bundledChecksum = InitialCloudSeeder.computeAssetsChecksum(appContext);
        DocumentReference metaRef = db.collection("users").document(uid)
                .collection("metadata").document("library_sync");

        metaRef.get(Source.SERVER)
                .addOnSuccessListener(metaSnap -> {
                    boolean metaExists = metaSnap != null && metaSnap.exists();
                    boolean seeded = metaExists && Boolean.TRUE.equals(metaSnap.getBoolean("seeded"));

                    long remoteVersion = metaExists && metaSnap.getLong("dataVersion") != null
                            ? metaSnap.getLong("dataVersion") : 0L;
                    long remoteSchemaVersion = metaExists && metaSnap.getLong("schemaVersion") != null
                            ? metaSnap.getLong("schemaVersion") : 0L;
                    String remoteChecksum = metaExists && metaSnap.getString("assetsChecksum") != null
                            ? metaSnap.getString("assetsChecksum") : "";
                    Timestamp remoteUpdatedTs = metaExists ? metaSnap.getTimestamp("updatedAt") : null;
                    long remoteUpdatedMs = remoteUpdatedTs != null ? remoteUpdatedTs.toDate().getTime() : 0L;

                    long localVersion = prefs.getLong(key(uid, "data_version"), -1L);
                    long localUpdatedMs = prefs.getLong(key(uid, "updated_ms"), -1L);
                    String localChecksum = prefs.getString(key(uid, "checksum"), "");
                    boolean hasLocal = sqliteCache.hasLocalLibrary(uid);

                    if (!seeded || remoteSchemaVersion < InitialCloudSeeder.SCHEMA_VERSION
                            || !bundledChecksum.equals(remoteChecksum)) {
                        int nextVersion = (int) Math.max(1L, remoteVersion + (metaExists ? 1L : 0L));
                        InitialCloudSeeder.seedOrSyncAssetsToCloud(
                                appContext, db, uid, nextVersion, metaExists,
                                (success, parsed, committedVersion, err) -> {
                                    if (success && parsed != null) {
                                        sessionCheckedUid = uid;
                                        sqliteCache.replaceFullLibraryCache(uid, parsed.stories, parsed.chapters);
                                        saveLocalSyncState(uid, committedVersion, 0L, parsed.checksum);
                                        finishSync(true, "تمت مزامنة البيانات وحفظها محلياً");
                                    } else {
                                        android.util.Log.e("StoryRepository", "Cloud seed failed: " + err);
                                        String warn = explicitFeedback
                                                ? "تعذر الاتصال بقاعدة البيانات حالياً"
                                                : null;
                                        finishSync(false, warn);
                                    }
                                });
                        return;
                    }

                    sessionCheckedUid = uid;
                    boolean updatedAtChanged = remoteUpdatedMs > 0
                            && localUpdatedMs > 0
                            && remoteUpdatedMs != localUpdatedMs;
                    boolean remoteChanged = !hasLocal
                            || remoteVersion != localVersion
                            || updatedAtChanged
                            || !bundledChecksum.equals(localChecksum);

                    if (!remoteChanged) {
                        if (localUpdatedMs <= 0L && remoteUpdatedMs > 0L) {
                            saveLocalSyncState(uid, remoteVersion, remoteUpdatedMs, remoteChecksum);
                        }
                        finishSync(false, "البيانات محدثة بالفعل (وضع عدم الاتصال)");
                        return;
                    }

                    pullFullLibraryFromCloud(uid, remoteVersion, remoteUpdatedMs, remoteChecksum);
                })
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(
                            e, FirestoreErrorHandler.OperationType.GET, metaRef.getPath());
                    String warn = sqliteCache.hasLocalLibrary(uid)
                            ? (explicitFeedback ? "تعذر الاتصال؛ يتم استخدام النسخة المحفوظة محلياً" : null)
                            : "يرجى الاتصال بالإنترنت للمزامنة الأولى مع قاعدة البيانات";
                    finishSync(false, warn);
                });
    }

    private void pullFullLibraryFromCloud(String uid, long remoteVersion, long remoteUpdatedMs, String remoteChecksum) {
        String personsPath = "users/" + uid + "/persons";
        String chaptersPath = "users/" + uid + "/chapters";

        db.collection("users").document(uid).collection("persons").get(Source.SERVER)
                .addOnSuccessListener(personSnap -> {
                    List<Story> fetchedPersons = new ArrayList<>();
                    for (DocumentSnapshot doc : personSnap.getDocuments()) {
                        Story s = doc.toObject(Story.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                        if (s != null) {
                            if (TextUtils.isEmpty(s.getDocId())) s.setDocId(doc.getId());
                            fetchedPersons.add(s);
                        }
                    }
                    Collections.sort(fetchedPersons, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));

                    db.collection("users").document(uid).collection("chapters").get(Source.SERVER)
                            .addOnSuccessListener(chapterSnap -> {
                                List<Chapter> fetchedChapters = new ArrayList<>();
                                for (DocumentSnapshot doc : chapterSnap.getDocuments()) {
                                    Chapter ch = doc.toObject(Chapter.class, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                                    if (ch != null) {
                                        if (TextUtils.isEmpty(ch.getDocId())) ch.setDocId(doc.getId());
                                        fetchedChapters.add(ch);
                                    }
                                }
                                Collections.sort(fetchedChapters, Comparator.comparingLong(Chapter::getOrderIndex)
                                        .thenComparing(Chapter::getTitle, String::compareToIgnoreCase));

                                sqliteCache.replaceFullLibraryCache(uid, fetchedPersons, fetchedChapters);
                                saveLocalSyncState(uid, remoteVersion, remoteUpdatedMs, remoteChecksum);
                                finishSync(true, "تم تحديث البيانات من قاعدة البيانات السحابية");
                            })
                            .addOnFailureListener(e -> {
                                FirestoreErrorHandler.handleFirestoreError(
                                        e, FirestoreErrorHandler.OperationType.LIST, chaptersPath);
                                finishSync(false, "تعذر جلب الفصول؛ يتم عرض النسخة المحلية");
                            });
                })
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(
                            e, FirestoreErrorHandler.OperationType.LIST, personsPath);
                    finishSync(false, "تعذر جلب القصص؛ يتم عرض النسخة المحلية");
                });
    }

    private void saveLocalSyncState(String uid, long dataVersion, long updatedMs, String checksum) {
        prefs.edit()
                .putLong(key(uid, "data_version"), dataVersion)
                .putLong(key(uid, "updated_ms"), updatedMs)
                .putString(key(uid, "checksum"), checksum)
                .apply();
    }

    private static String key(String uid, String suffix) {
        return uid + "_" + suffix;
    }

    private void finishSync(boolean updated, String message) {
        List<SyncCallback> callbacks;
        synchronized (StoryRepository.class) {
            callbacks = new ArrayList<>(pendingWaiters);
            pendingWaiters.clear();
            syncInFlight = false;
        }
        for (SyncCallback cb : callbacks) {
            try {
                cb.onComplete(updated, message);
            } catch (Exception ignored) {
            }
        }
    }
}
