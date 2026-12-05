package com.novera.konooz_al_islam.ui.database;

import android.content.Context;
import android.content.res.AssetManager;
import android.text.TextUtils;
import android.util.Log;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.WriteBatch;
import com.novera.konooz_al_islam.model.Chapter;
import com.novera.konooz_al_islam.model.Story;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Parses bundled JSON story files from assets/ and inserts/syncs them into Cloud Firestore
 * in chunked WriteBatches (<= 400 operations per batch) without exceeding batch limits.
 */
public final class InitialCloudSeeder {

    private static final String TAG = "InitialCloudSeeder";
    public static final int SCHEMA_VERSION = 3;
    private static final int MAX_BATCH_OPS = 200;

    private static final String[][] ASSET_FILES = {
            {"Prophets", "prophets_stories.json"},
            {"Imams", "imams_stories.json"},
            {"Sahaba", "sahaba_stories.json"},
            {"Olama", "olama_stories.json"}
    };

    private InitialCloudSeeder() {
    }

    public static final class ParsedLibrary {
        public final List<Story> stories;
        public final List<Chapter> chapters;
        public final String checksum;

        ParsedLibrary(List<Story> stories, List<Chapter> chapters, String checksum) {
            this.stories = stories;
            this.chapters = chapters;
            this.checksum = checksum;
        }
    }

    public interface SeedResultCallback {
        void onComplete(boolean success, ParsedLibrary library, int dataVersion, String errorWarning);
    }

    private interface BatchOp {
        void apply(WriteBatch batch);
    }

    public static String computeAssetsChecksum(Context context) {
        AssetManager assets = context.getApplicationContext().getAssets();
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            for (String[] entry : ASSET_FILES) {
                md.update(entry[0].getBytes(StandardCharsets.UTF_8));
                md.update((byte) ':');
                try (InputStream is = assets.open(entry[1])) {
                    byte[] buf = new byte[4096];
                    int read;
                    while ((read = is.read(buf)) != -1) {
                        md.update(buf, 0, read);
                    }
                } catch (Exception ignored) {
                    md.update("missing".getBytes(StandardCharsets.UTF_8));
                }
                md.update((byte) '|');
            }
            byte[] digest = md.digest();
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format(Locale.US, "%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            return "v2_default";
        }
    }

    public static ParsedLibrary loadParsedAssets(Context context) {
        AssetManager assets = context.getApplicationContext().getAssets();
        List<Story> stories = new ArrayList<>();
        List<Chapter> chapters = new ArrayList<>();
        String checksum = computeAssetsChecksum(context);

        for (String[] entry : ASSET_FILES) {
            String category = entry[0];
            String fileName = entry[1];
            String rawJson = readAssetString(assets, fileName);
            if (TextUtils.isEmpty(rawJson)) continue;

            try {
                JSONArray personArray = extractRootArray(rawJson);
                if (personArray == null) continue;

                for (int i = 0; i < personArray.length(); i++) {
                    JSONObject pObj = personArray.optJSONObject(i);
                    if (pObj == null) continue;

                    String name = firstNonEmpty(pObj, "name", "person_name", "title", "personName");
                    if (TextUtils.isEmpty(name)) continue;
                    if (name.length() > 150) name = name.substring(0, 150);

                    String rawPersonId = firstNonEmpty(pObj, "id", "person_id", "personId");
                    String personId = sanitizeDocId(rawPersonId, category.toLowerCase(Locale.US) + "_" + i);

                    String subtitle = firstNonEmpty(pObj, "subtitle", "description", "summary");
                    if (subtitle.length() > 300) subtitle = subtitle.substring(0, 300);

                    String personImage = validHttpUrlOrEmpty(firstNonEmpty(pObj, "imageUrl", "image_url", "image"));

                    JSONArray chArray = pObj.optJSONArray("chapters");
                    if (chArray == null) chArray = pObj.optJSONArray("stories");

                    List<Chapter> personChapters = new ArrayList<>();
                    if (chArray != null) {
                        for (int j = 0; j < chArray.length(); j++) {
                            JSONObject cObj = chArray.optJSONObject(j);
                            if (cObj == null) continue;

                            String chTitle = firstNonEmpty(cObj, "title", "chapter_title", "chapterTitle", "name");
                            String chBody = firstNonEmpty(cObj, "story", "content", "text", "body", "chapter_content");
                            if (TextUtils.isEmpty(chTitle)) {
                                chTitle = "الفصل " + (j + 1);
                            }
                            if (TextUtils.isEmpty(chBody)) continue;

                            if (chTitle.length() > 200) chTitle = chTitle.substring(0, 200);
                            if (chBody.length() > 100000) chBody = chBody.substring(0, 100000);

                            String rawChapterId = firstNonEmpty(cObj, "id", "chapter_id", "chapterId");
                            String chapterId = sanitizeDocId(rawChapterId, personId + "_ch_" + (j + 1));
                            String chImage = validHttpUrlOrEmpty(firstNonEmpty(cObj, "imageUrl", "image_url", "image"));

                            int orderIndex = cObj.has("orderIndex")
                                    ? cObj.optInt("orderIndex", j + 1)
                                    : (cObj.has("order_index") ? cObj.optInt("order_index", j + 1) : (j + 1));
                            if (orderIndex < 0) orderIndex = j + 1;
                            if (orderIndex > 5000) orderIndex = 5000;

                            personChapters.add(new Chapter(
                                    chapterId, "", personId, category,
                                    chTitle, chBody, chImage, orderIndex
                            ));
                        }
                    } else {
                        // Support flat story entry without nested chapters array
                        String singleBody = firstNonEmpty(pObj, "story", "content", "text", "body");
                        if (!TextUtils.isEmpty(singleBody)) {
                            if (singleBody.length() > 100000) singleBody = singleBody.substring(0, 100000);
                            personChapters.add(new Chapter(
                                    personId + "_ch_1", "", personId, category,
                                    name.length() > 200 ? name.substring(0, 200) : name,
                                    singleBody, personImage, 1
                            ));
                        }
                    }

                    Story story = new Story(
                            personId, "", category, name, subtitle,
                            personImage, personChapters.size()
                    );
                    stories.add(story);
                    chapters.addAll(personChapters);
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed parsing asset JSON " + fileName, e);
            }
        }

        return new ParsedLibrary(stories, chapters, checksum);
    }

    public static void seedOrSyncAssetsToCloud(Context context, FirebaseFirestore db, String uid,
                                               int nextDataVersion, boolean metaExists,
                                               SeedResultCallback callback) {
        if (TextUtils.isEmpty(uid)) {
            callback.onComplete(false, null, nextDataVersion, "مستخدم غير مصادق عليه");
            return;
        }

        ParsedLibrary parsed = loadParsedAssets(context);
        if (parsed.stories.isEmpty()) {
            callback.onComplete(false, parsed, nextDataVersion, "لا توجد ملفات قصص صالحة");
            return;
        }

        for (Story s : parsed.stories) s.setUserId(uid);
        for (Chapter c : parsed.chapters) c.setUserId(uid);

        // Always list existing persons & chapters from server and wipe them cleanly before importing
        db.collection("users").document(uid).collection("persons").get(Source.SERVER)
                .addOnSuccessListener(personSnap -> {
                    List<String> existingPersonIds = new ArrayList<>();
                    for (DocumentSnapshot d : personSnap.getDocuments()) {
                        existingPersonIds.add(d.getId());
                    }

                    db.collection("users").document(uid).collection("chapters").get(Source.SERVER)
                            .addOnSuccessListener(chapterSnap -> {
                                List<String> existingChapterIds = new ArrayList<>();
                                for (DocumentSnapshot d : chapterSnap.getDocuments()) {
                                    existingChapterIds.add(d.getId());
                                }
                                wipeThenImportLibrary(db, uid, parsed, nextDataVersion, metaExists,
                                        existingPersonIds, existingChapterIds, callback);
                            })
                            .addOnFailureListener(e -> {
                                FirestoreErrorHandler.handleFirestoreError(
                                        e, FirestoreErrorHandler.OperationType.LIST,
                                        "users/" + uid + "/chapters");
                                callback.onComplete(false, parsed, nextDataVersion, e.getLocalizedMessage());
                            });
                })
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(
                            e, FirestoreErrorHandler.OperationType.LIST,
                            "users/" + uid + "/persons");
                    callback.onComplete(false, parsed, nextDataVersion, e.getLocalizedMessage());
                });
    }

    private static void wipeThenImportLibrary(FirebaseFirestore db, String uid, ParsedLibrary parsed,
                                              int dataVersion, boolean metaExists,
                                              List<String> existingPersonIds, List<String> existingChapterIds,
                                              SeedResultCallback callback) {
        List<BatchOp> deleteOps = new ArrayList<>();
        for (String chapterId : existingChapterIds) {
            DocumentReference chRef = db.collection("users").document(uid)
                    .collection("chapters").document(chapterId);
            deleteOps.add(batch -> batch.delete(chRef));
        }
        for (String personId : existingPersonIds) {
            DocumentReference personRef = db.collection("users").document(uid)
                    .collection("persons").document(personId);
            deleteOps.add(batch -> batch.delete(personRef));
        }
        if (metaExists) {
            DocumentReference metaRef = db.collection("users").document(uid)
                    .collection("metadata").document("library_sync");
            deleteOps.add(batch -> batch.delete(metaRef));
        }

        commitBatchOpsSequential(db, uid, deleteOps, 0, "wipe", new Runnable() {
            @Override
            public void run() {
                insertCleanLibrary(db, uid, parsed, dataVersion, callback);
            }
        }, errorMsg -> callback.onComplete(false, parsed, dataVersion, errorMsg));
    }

    private static void insertCleanLibrary(FirebaseFirestore db, String uid, ParsedLibrary parsed,
                                           int dataVersion,
                                           SeedResultCallback callback) {
        List<BatchOp> ops = new ArrayList<>();

        for (Story p : parsed.stories) {
            DocumentReference personRef = db.collection("users").document(uid)
                    .collection("persons").document(p.getDocId());
            Map<String, Object> data = new HashMap<>();
            data.put("userId", uid);
            data.put("category", p.getCategory());
            data.put("name", p.getName());
            if (!TextUtils.isEmpty(p.getSubtitle())) {
                data.put("subtitle", p.getSubtitle());
            }
            if (!TextUtils.isEmpty(p.getImageUrl())) {
                data.put("imageUrl", p.getImageUrl());
            }
            data.put("chapterCount", (int) p.getChapterCount());
            data.put("createdAt", FieldValue.serverTimestamp());
            data.put("updatedAt", FieldValue.serverTimestamp());
            ops.add(batch -> batch.set(personRef, data));
        }

        for (Chapter ch : parsed.chapters) {
            DocumentReference chRef = db.collection("users").document(uid)
                    .collection("chapters").document(ch.getDocId());
            Map<String, Object> data = new HashMap<>();
            data.put("userId", uid);
            data.put("personId", ch.getPersonId());
            data.put("category", ch.getCategory());
            data.put("title", ch.getTitle());
            data.put("story", ch.getStory());
            if (!TextUtils.isEmpty(ch.getImageUrl())) {
                data.put("imageUrl", ch.getImageUrl());
            }
            data.put("orderIndex", (int) ch.getOrderIndex());
            data.put("createdAt", FieldValue.serverTimestamp());
            data.put("updatedAt", FieldValue.serverTimestamp());
            ops.add(batch -> batch.set(chRef, data));
        }

        DocumentReference metaRef = db.collection("users").document(uid)
                .collection("metadata").document("library_sync");
        Map<String, Object> metaData = new HashMap<>();
        metaData.put("userId", uid);
        metaData.put("seeded", true);
        metaData.put("schemaVersion", SCHEMA_VERSION);
        metaData.put("dataVersion", dataVersion);
        metaData.put("assetsChecksum", parsed.checksum);
        metaData.put("createdAt", FieldValue.serverTimestamp());
        metaData.put("updatedAt", FieldValue.serverTimestamp());
        ops.add(batch -> batch.set(metaRef, metaData));

        commitBatchOpsSequential(db, uid, ops, 0, "seed",
                () -> callback.onComplete(true, parsed, dataVersion, null),
                errorMsg -> callback.onComplete(false, parsed, dataVersion, errorMsg));
    }

    private interface ErrorCallback {
        void onError(String message);
    }

    private static void commitBatchOpsSequential(FirebaseFirestore db, String uid, List<BatchOp> ops,
                                                 int startIndex, String phaseLabel,
                                                 Runnable onAllDone, ErrorCallback onError) {
        if (startIndex >= ops.size()) {
            onAllDone.run();
            return;
        }
        int endIndex = Math.min(ops.size(), startIndex + MAX_BATCH_OPS);
        WriteBatch batch = db.batch();
        for (int i = startIndex; i < endIndex; i++) {
            ops.get(i).apply(batch);
        }
        batch.commit()
                .addOnSuccessListener(unused ->
                        commitBatchOpsSequential(db, uid, ops, endIndex, phaseLabel, onAllDone, onError))
                .addOnFailureListener(e -> {
                    FirestoreErrorHandler.handleFirestoreError(
                            e, FirestoreErrorHandler.OperationType.WRITE,
                            "users/" + uid + "/" + phaseLabel + "_chunk_" + startIndex);
                    onError.onError(e.getLocalizedMessage());
                });
    }

    private static String readAssetString(AssetManager assets, String fileName) {
        try (InputStream is = assets.open(fileName);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int n;
            while ((n = is.read(buffer)) != -1) {
                baos.write(buffer, 0, n);
            }
            return baos.toString(StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            return "";
        }
    }

    private static JSONArray extractRootArray(String rawJson) throws Exception {
        String trimmed = rawJson.trim();
        if (trimmed.startsWith("[")) {
            return new JSONArray(trimmed);
        }
        if (trimmed.startsWith("{")) {
            JSONObject obj = new JSONObject(trimmed);
            for (String key : new String[]{"stories", "data", "persons", "items"}) {
                JSONArray arr = obj.optJSONArray(key);
                if (arr != null) return arr;
            }
        }
        return null;
    }

    private static String firstNonEmpty(JSONObject obj, String... keys) {
        for (String key : keys) {
            if (obj.has(key) && !obj.isNull(key)) {
                String val = obj.optString(key, "").trim();
                if (!val.isEmpty()) return val;
            }
        }
        return "";
    }

    private static String validHttpUrlOrEmpty(String url) {
        if (TextUtils.isEmpty(url)) return "";
        if ((url.startsWith("http://") || url.startsWith("https://")) && url.length() <= 1000) {
            return url;
        }
        return "";
    }

    private static String sanitizeDocId(String candidate, String fallback) {
        if (!TextUtils.isEmpty(candidate)) {
            String cleaned = candidate.replaceAll("[^a-zA-Z0-9_\\-]", "");
            if (cleaned.length() >= 1 && cleaned.length() <= 128) {
                return cleaned;
            }
        }
        return fallback.replaceAll("[^a-zA-Z0-9_\\-]", "_");
    }
}
