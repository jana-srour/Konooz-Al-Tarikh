package com.novera.konooz_al_islam.ui.database;

import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserInfo;
import com.google.firebase.firestore.FirebaseFirestoreException;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.concurrent.CancellationException;

public final class FirestoreErrorHandler {

    private static final String TAG = "FirestoreError";

    public enum OperationType {
        CREATE("create"),
        UPDATE("update"),
        DELETE("delete"),
        LIST("list"),
        GET("get"),
        WRITE("write");

        private final String value;

        OperationType(String value) {
            this.value = value;
        }

        public String getValue() {
            return value;
        }
    }

    private FirestoreErrorHandler() {
    }

    public static String handleFirestoreError(Throwable exception, OperationType operationType, String path) {
        Throwable rootError = findRootError(exception);
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();

        JSONArray providerArray = new JSONArray();
        if (currentUser != null) {
            for (UserInfo provider : currentUser.getProviderData()) {
                try {
                    JSONObject pObj = new JSONObject();
                    pObj.put("providerId", provider.getProviderId());
                    pObj.put("email", provider.getEmail());
                    providerArray.put(pObj);
                } catch (Exception ignored) {
                }
            }
        }

        JSONObject errorInfo = new JSONObject();
        try {
            JSONObject authInfo = new JSONObject();
            authInfo.put("userId", currentUser != null ? currentUser.getUid() : JSONObject.NULL);
            authInfo.put("email", currentUser != null ? currentUser.getEmail() : JSONObject.NULL);
            authInfo.put("emailVerified", currentUser != null ? currentUser.isEmailVerified() : JSONObject.NULL);
            authInfo.put("tenantId", currentUser != null ? currentUser.getTenantId() : JSONObject.NULL);
            authInfo.put("providerInfo", providerArray);

            String msg = rootError != null && rootError.getMessage() != null
                    ? rootError.getMessage()
                    : String.valueOf(rootError);
            errorInfo.put("error", msg);
            errorInfo.put("operationType", operationType.getValue());
            errorInfo.put("path", path != null ? path : JSONObject.NULL);
            errorInfo.put("authInfo", authInfo);
        } catch (Exception ignored) {
        }

        String jsonString = errorInfo.toString();
        Log.e(TAG, "Firestore Error: " + jsonString);
        return jsonString;
    }

    public static boolean isQuotaOrOfflineError(Throwable exception) {
        Throwable root = findRootError(exception);
        if (root instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) root).getCode();
            return code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
                    || code == FirebaseFirestoreException.Code.UNAVAILABLE
                    || code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED;
        }
        return false;
    }

    private static Throwable findRootError(Throwable exception) {
        Throwable current = exception;
        Throwable nonCancelFallback = exception;
        int depth = 0;
        while (current != null && depth < 12) {
            if (current instanceof FirebaseFirestoreException) {
                return current;
            }
            if (!(current instanceof CancellationException)) {
                nonCancelFallback = current;
            }
            current = current.getCause();
            depth++;
        }
        return nonCancelFallback;
    }
}
