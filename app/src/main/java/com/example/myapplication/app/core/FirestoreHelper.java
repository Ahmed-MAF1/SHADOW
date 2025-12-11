package com.example.myapplication.app.core;

import android.content.Context;
import android.util.Log;

import androidx.annotation.Nullable;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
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

    private static final SimpleDateFormat DATE_FMT =
            new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

    public static void updateDailyStats(String roomName, long timeMs, int coins, Context ctx, @Nullable SimpleCallback callback) {
        FirebaseUser user = getCurrentUser();
        if (user == null) return;
        String todayDate = DATE_FMT.format(new Date());

        DocumentReference dailyDoc = FirebaseFirestore.getInstance()
                .collection("users")
                .document(user.getUid())
                .collection("history")
                .document(todayDate);

        Map<String, Object> updates = new HashMap<>();
        updates.put("date", todayDate); // لإضافتها إذا كان المستند جديداً
        if (coins > 0) {
            updates.put("coins", FieldValue.increment(coins));
        } // تحديث العملات
        updates.put("total_time", FieldValue.increment(timeMs)); // تحديث الإجمالي
        updates.put("time_" + roomName, FieldValue.increment(timeMs)); // تحديث وقت الغرفة المحددة

        dailyDoc.set(updates, SetOptions.merge()) // استخدام SetOptions.merge لإنشاء المستند إذا لم يكن موجوداً وتحديثه إذا كان موجوداً
                .addOnSuccessListener(aVoid -> {
                    if (callback != null) callback.onComplete();
                })
                .addOnFailureListener(e -> {
                    Log.e("FirestoreHelper", "Error updating daily stats", e);
                    if (callback != null) callback.onError(e.getMessage());
                });
    }

}
