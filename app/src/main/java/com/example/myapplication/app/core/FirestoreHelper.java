package com.example.myapplication.app.core;

import androidx.annotation.Nullable;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.Map;

public class FirestoreHelper {
    public interface UserDataCallback {
        void onComplete(DocumentSnapshot snapshot);
        void onError(String message);
    }

    public interface SimpleCallback {
        void onComplete();
        void onError(String message);
    }
    private static final FirebaseFirestore db = FirebaseFirestore.getInstance();

    @Nullable
    public static FirebaseUser getCurrentUser() {
        return FirebaseAuth.getInstance().getCurrentUser();
    }

    @Nullable
    public static String getCurrentUid() {
        FirebaseUser user = getCurrentUser();
        return user != null ? user.getUid() : null;
    }

    @Nullable
    public static DocumentReference getUserDoc() {
        String uid = getCurrentUid();
        return uid == null ? null : db.collection("users").document(uid);
    }

    public static void loadCurrentUser(UserDataCallback cb) {
        if (cb == null) return;

        DocumentReference ref = getUserDoc();
        if (ref == null) {
            cb.onError("No user logged in");
            return;
        }
        ref.get().addOnSuccessListener(snapshot -> {
            if (snapshot.exists()) {
                cb.onComplete(snapshot);
            } else {
                cb.onError("User not found");
            }
        }).addOnFailureListener(error -> {
            cb.onError(error.getMessage());
        });
    }

    public static void updateUserField(String field, Object value, @Nullable SimpleCallback cb) {
        DocumentReference ref = getUserDoc();
        if (ref == null) return;

        var task = ref.update(field, value);

        if (cb != null) {
            task.addOnSuccessListener(ignore -> cb.onComplete())
                    .addOnFailureListener(error -> cb.onError(error.getMessage()));
        }
    }

    public static void incrementUserField(String field, long value, @Nullable SimpleCallback cb) {
        updateUserField(field, FieldValue.increment(value), cb);
    }

    public static void updateUserFields(Map<String, Object> map, @Nullable SimpleCallback cb) {
        DocumentReference ref = getUserDoc();
        if (ref == null) return;

        var task = ref.update(map);

        if (cb != null) {
            task.addOnSuccessListener(ignore -> cb.onComplete())
                    .addOnFailureListener(error -> cb.onError(error.getMessage()));
        }
    }

}
