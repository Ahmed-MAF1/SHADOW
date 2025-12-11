package com.example.myapplication.app.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.app.auth.LoginActivity;
import com.example.myapplication.app.core.AppUser;
import com.example.myapplication.app.core.FirestoreHelper; // Assuming you have this helper
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ProfileActivity extends AppCompatActivity {

    private TextView tvUsername, tvEmail, tvTotalTimeBig;
    private TextView tvGymTimeSmall, tvStudyTimeSmall, tvBedroomTimeSmall;
    private ImageButton btnBack;
    private ImageView imgProfile;

    private FirebaseFirestore db;
    private String uid;

    private static final SimpleDateFormat DATE_FMT =
            new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        FirebaseAuth mAuth = FirebaseAuth.getInstance();
        FirebaseUser user = mAuth.getCurrentUser();

        if (user == null) {
            // تأكد من عدم الوصول إذا لم يكن هناك مستخدم مسجل الدخول
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        uid = user.getUid();
        db = FirebaseFirestore.getInstance();

        bindViews();
        setupListeners();
        loadUserProfile(user); // تحميل الاسم والصورة والبريد
        loadDailyData();       // تحميل بيانات وقت التركيز لليوم
    }

    private void bindViews() {
        btnBack = findViewById(R.id.btnBack);

        // معلومات المستخدم
        tvUsername = findViewById(R.id.tvUsername);
        tvEmail = findViewById(R.id.tvEmail);
        imgProfile = findViewById(R.id.imgProfile);

        // أوقات التركيز
        tvTotalTimeBig      = findViewById(R.id.tvTotalTimeBig);
        tvGymTimeSmall      = findViewById(R.id.tvGymTimeSmall);
        tvStudyTimeSmall    = findViewById(R.id.tvStudyTimeSmall);
        tvBedroomTimeSmall  = findViewById(R.id.tvBedroomTimeSmall);

    }
    private void setupListeners() {
        btnBack.setOnClickListener(v -> finish());
    }
    // -------- Load Profile Data (Name, Image) --------
    private void loadUserProfile(FirebaseUser user) {
        tvEmail.setText(user.getEmail());

        // جلب اسم المستخدم من Firestore
        FirestoreHelper.getUserDoc()
                .get()
                .addOnSuccessListener(snap -> {
                    AppUser appUser = snap.toObject(AppUser.class);
                    if (appUser != null) {
                        tvUsername.setText(appUser.username);

                    } else {
                        tvUsername.setText("User");
                    }
                })
                .addOnFailureListener(e -> tvUsername.setText("Error loading profile"));
    }

    // -------- Load Today Focus Time --------
    private void loadDailyData() {
        if (uid == null) return;

        String todayDate = DATE_FMT.format(new Date());

        db.collection("users")
                .document(uid)
                .collection("history")
                .document(todayDate)
                .get()
                .addOnSuccessListener(doc -> {
                    long tGym = getLong(doc, "time_gym");
                    long tStudy = getLong(doc, "time_study");
                    long tBedroom = getLong(doc, "time_bedroom");
                    long tTotal = getLong(doc, "total_time");

                    updateUIValues(tTotal, tGym, tStudy, tBedroom);
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Failed to load today's stats.", Toast.LENGTH_SHORT).show();
                    updateUIValues(0, 0, 0, 0);
                });
    }

    // -------- Update Texts --------
    private void updateUIValues(long total, long gym, long study, long bedroom) {
        tvTotalTimeBig.setText(formatTime(total));

        // عرض وقت كل غرفة بالدقائق
        tvGymTimeSmall.setText(formatMinutes(gym));
        tvStudyTimeSmall.setText(formatMinutes(study));
        tvBedroomTimeSmall.setText(formatMinutes(bedroom));
    }

    // -------- Helpers --------
    private long getLong(DocumentSnapshot doc, String key) {
        Long v = doc.getLong(key);
        return v != null ? v : 0;
    }

    private String formatTime(long ms) {
        long totalMins = ms / 60_000;
        long h = totalMins / 60;
        long m = totalMins % 60;
        return h + "h " + m + "m";
    }

    private String formatMinutes(long ms) {
        return (ms / 60_000) + "m";
    }
}