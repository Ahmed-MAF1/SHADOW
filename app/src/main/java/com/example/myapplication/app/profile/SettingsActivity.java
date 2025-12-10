package com.example.myapplication.app.profile;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.example.myapplication.R;
import com.example.myapplication.app.auth.LoginActivity;
import com.example.myapplication.app.core.AppUser;
import com.example.myapplication.app.core.BaseActivity;
import com.example.myapplication.app.core.FirestoreHelper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;

public class SettingsActivity extends BaseActivity {

    private TextView tvEmailSettings;
    private EditText etEditUsername;
    private Button btnSaveProfile, btnLogout;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        mAuth = FirebaseAuth.getInstance();

        bindViews();
        setupNavbar();
        loadUserData();

        btnSaveProfile.setOnClickListener(v -> saveProfile());
        btnLogout.setOnClickListener(v -> logout());
    }

    @Override
    protected int getNavId() { return R.id.btnSettings; }

    private void bindViews() {
        tvEmailSettings = findViewById(R.id.tvEmailSettings);
        etEditUsername  = findViewById(R.id.etEditUsername);
        btnSaveProfile  = findViewById(R.id.btnSaveProfile);
        btnLogout       = findViewById(R.id.btnLogout);
    }

    private void loadUserData() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) { goToLogin(); return; }

        tvEmailSettings.setText(user.getEmail() != null ? user.getEmail() : "Unknown");

        FirestoreHelper.loadCurrentUser(new FirestoreHelper.UserDataCallback() {
            @Override
            public void onComplete(DocumentSnapshot snap) {
                AppUser u = AppUser.fromSnapshot(snap);
                if (u.username != null) etEditUsername.setText(u.username);
            }

            @Override
            public void onError(String msg) {
                Toast.makeText(SettingsActivity.this, "Failed: " + msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void saveProfile() {
        String newName = etEditUsername.getText().toString().trim();

// 2. اتأكد إنه مش فاضي (دي كانت وظيفة updateUsername القديمة)
        if (newName.isEmpty()) {
            etEditUsername.setError("Name cannot be empty");
            return;
        }

// 3. استخدم الجوكر (updateUserField) وحدد إننا هنغير الـ "username"
        FirestoreHelper.updateUserField("username", newName, new FirestoreHelper.SimpleCallback() {
            @Override
            public void onComplete() {
                Toast.makeText(SettingsActivity.this, "Username updated!", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(SettingsActivity.this, "Error: " + message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void resetSaveButton() {
        btnSaveProfile.setEnabled(true);
        btnSaveProfile.setText("Save Changes");
    }

    private void logout() {
        mAuth.signOut();
        Toast.makeText(this, "Logged out", Toast.LENGTH_SHORT).show();
        goToLogin();
    }

    private void goToLogin() {
        Intent i = new Intent(this, LoginActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }
}
