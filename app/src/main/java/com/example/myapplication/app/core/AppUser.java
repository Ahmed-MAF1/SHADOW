package com.example.myapplication.app.core;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.firebase.firestore.DocumentSnapshot;
import java.util.ArrayList;
import java.util.List;

public class AppUser {
    @Nullable
    public String id, username, email, currentRoom, dailyDate;
    public long coins, timeGym, timeStudy, timeBedroom, dailyTime;
    @NonNull
    public List<String> ownedItems = new ArrayList<>();

    public AppUser() { }
    public static AppUser fromSnapshot(@NonNull DocumentSnapshot snapshot) {
        AppUser u = new AppUser();

        u.id         = snapshot.getId();
        u.username   = snapshot.getString("username");
        u.email      = snapshot.getString("email");
        u.currentRoom = snapshot.getString("currentRoom");
        u.dailyDate   = snapshot.getString("daily_date");
        u.coins       = getLong(snapshot, "coins");
        u.timeGym     = getLong(snapshot, "time_gym");
        u.timeStudy   = getLong(snapshot, "time_study");
        u.timeBedroom = getLong(snapshot, "time_bedroom");
        u.dailyTime   = getLong(snapshot, "daily_time");
        Object owned = snapshot.get("owned_items");
        if (owned instanceof List)
            u.ownedItems = (List<String>) owned;
        return u;
    }
    private static long getLong(DocumentSnapshot snapshot, String key) {
        Long v = snapshot.getLong(key);
        return v != null ? v : 0L;
    }
}
