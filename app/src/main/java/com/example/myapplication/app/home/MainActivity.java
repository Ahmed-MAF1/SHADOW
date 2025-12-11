package com.example.myapplication.app.home;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.example.myapplication.R;
import com.example.myapplication.app.auth.LoginActivity;
import com.example.myapplication.app.core.AppUser;
import com.example.myapplication.app.core.BaseActivity;
import com.example.myapplication.app.core.FirestoreHelper;
import com.example.myapplication.app.core.GameTimerManager;
import com.example.myapplication.app.profile.ProfileActivity;
import com.google.android.material.button.MaterialButton;

public class MainActivity extends BaseActivity {
    private static final String ROOM_GYM = "gym", ROOM_STUDY = "study", ROOM_BEDROOM = "bedroom";
    private TextView tvTimer, tvCoins, tvUsername;
    private View timerOverlay, btnChangeRoom;
    private MaterialButton btnMainTimer;
    private ImageView imgRoomBg;
    private View btnGoProfile;

    private String currentRoom = ROOM_GYM;
    private GameTimerManager.TimerListener timerListener;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (FirestoreHelper.getCurrentUser() == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish(); return;
        }

        initViews();
        initTimerListener();
        setupListeners();
        syncWithTimerManager();
        listenToUserUpdates();
    }

    private void initViews() {
        tvTimer = findViewById(R.id.tvTimer);
        tvCoins = findViewById(R.id.tvCoins);
        tvUsername = findViewById(R.id.tvUsername);
        timerOverlay = findViewById(R.id.timerOverlay);
        btnMainTimer = findViewById(R.id.btnMainTimer);
        btnChangeRoom = findViewById(R.id.btnChangeRoom);
        imgRoomBg = findViewById(R.id.imgRoomBg);
        btnGoProfile = findViewById(R.id.btnGoProfile);

        setupNavbar();
    }

    private void setupListeners() {
        // 1. Main Timer Button
        btnMainTimer.setOnClickListener(v -> {
            if (GameTimerManager.getInstance().isTimerRunning()) {
                showGiveUpDialog();
            } else {
                showTimeSelectionDialog();
            }
        });

        // 2. Change Room Button
        btnChangeRoom.setOnClickListener(v -> {
            // Cannot change room if timer is running
            if (GameTimerManager.getInstance().isTimerRunning()) {
                Toast.makeText(this, "Finish your focus session before changing the room!", Toast.LENGTH_SHORT).show();
            } else {
                showRoomSelectionDialog();
            }
        });
        if (btnGoProfile != null) {
            btnGoProfile.setOnClickListener(v -> {
                startActivity(new Intent(this, ProfileActivity.class));
            });
        }
    }

    // === Data Observation ===
    private void listenToUserUpdates() {
        FirestoreHelper.getUserDoc().addSnapshotListener((snapshot, e) -> {
            if (e == null && snapshot != null && snapshot.exists()) {
                AppUser user = snapshot.toObject(AppUser.class);
                if (user != null) {
                    tvCoins.setText(String.valueOf(user.coins));
                    tvUsername.setText(user.username);

                    // Update room if changed from another device
                    if (user.currentRoom != null && !user.currentRoom.equals(currentRoom)) {
                        currentRoom = user.currentRoom;
                        updateRoomBackground();
                    }
                }
            }
        });
        // Initial background update
        updateRoomBackground();
    }

    // === Timer Listener Initialization (NEW) ===
    private void initTimerListener() {
        timerListener = new GameTimerManager.TimerListener() {
            @Override
            public void onTick(String timeText) {
                updateUI_Running();
                tvTimer.setText(timeText);
            }

            @Override
            public void onFinish(int reward) {
                updateUI_Stopped();
                long minutesToAdd;
                if (reward == 5) minutesToAdd = 10;
                else if (reward == 12) minutesToAdd = 25;
                else if (reward == 22) minutesToAdd = 45;
                else if (reward == 30) minutesToAdd = 60;
                else minutesToAdd = 0;

                long msToAdd = minutesToAdd * 60 * 1000L;
                FirestoreHelper.incrementUserField("coins", reward, null);
                FirestoreHelper.updateDailyStats(
                        currentRoom,
                        msToAdd,
                        0,
                        MainActivity.this,
                        null // SimpleCallback
                );
                Toast.makeText(MainActivity.this, "Great job! You earned " + reward + " points!", Toast.LENGTH_LONG).show();
            }
        };
    }

    // === Timer Synchronization ===
    private void syncWithTimerManager() {
        // Use the initialized listener object
        GameTimerManager.getInstance().setListener(timerListener);

        if (GameTimerManager.getInstance().isTimerRunning()) updateUI_Running();
        else updateUI_Stopped();
    }

    // === DIALOGS: Time Selection ===
    private void showTimeSelectionDialog() {
        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.layout_timer_setup);
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        MaterialButton[] buttons = {
                dialog.findViewById(R.id.btnTime10), dialog.findViewById(R.id.btnTime25),
                dialog.findViewById(R.id.btnTime45), dialog.findViewById(R.id.btnTime60)
        };
        int[] minutes = {10, 25, 45, 60};
        int[] rewards = {5, 12, 22, 30};
        final int[] selection = {-1};

        for (int i = 0; i < buttons.length; i++) {
            int idx = i;
            buttons[i].setOnClickListener(v -> {
                for (MaterialButton b : buttons) b.setSelected(false);
                v.setSelected(true);
                selection[0] = idx;
            });
        }

        View btnDismiss = dialog.findViewById(R.id.tvDismiss);
        btnDismiss.setOnClickListener(v -> dialog.dismiss());

        dialog.findViewById(R.id.btnStartCustom).setOnClickListener(v -> {
            if (selection[0] != -1) {
                long duration = minutes[selection[0]] * 60 * 1000L;
                int reward = rewards[selection[0]];
                GameTimerManager.getInstance().startTimer(duration, reward, false, timerListener);

                dialog.dismiss();
            }
        });
        dialog.show();
    }

    // === DIALOGS: Change Room ===
    private void showRoomSelectionDialog() {
        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.dialog_change_room);
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        View.OnClickListener roomClick = v -> {
            int id = v.getId();
            if (id == R.id.btnGoGym) currentRoom = ROOM_GYM;
            else if (id == R.id.btnGoStudy) currentRoom = ROOM_STUDY;
            else if (id == R.id.btnGoBedroom) currentRoom = ROOM_BEDROOM;

            // Update database and background
            FirestoreHelper.updateUserField("currentRoom", currentRoom, null);
            updateRoomBackground();
            dialog.dismiss();
        };

        dialog.findViewById(R.id.btnGoGym).setOnClickListener(roomClick);
        dialog.findViewById(R.id.btnGoStudy).setOnClickListener(roomClick);
        dialog.findViewById(R.id.btnGoBedroom).setOnClickListener(roomClick);

        dialog.show();
    }


    private void updateRoomBackground() {
        int resId = R.drawable.bg_gym;
        if (ROOM_STUDY.equals(currentRoom)) resId = R.drawable.bg_study;
        else if (ROOM_BEDROOM.equals(currentRoom)) resId = R.drawable.bg_bedroom;
        imgRoomBg.setImageResource(resId);
    }

    // === UI helpers ===
    private void showGiveUpDialog() {
        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.layout_timer_control);
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        TextView tvTitle = dialog.findViewById(R.id.tvControlTitle);
        MaterialButton btnPauseResume = dialog.findViewById(R.id.btnPauseResume);

        boolean isPaused = GameTimerManager.getInstance().isPaused();

        // Change text based on state
        if (isPaused) {
            tvTitle.setText("Timer Paused");
            btnPauseResume.setText("Resume ▶️");
            btnPauseResume.setBackgroundColor(getResources().getColor(R.color.accent_green));
        } else {
            tvTitle.setText("Active Session");
            btnPauseResume.setText("Pause ⏸️");
            btnPauseResume.setBackgroundColor(Color.parseColor("#FF9800")); // Orange
        }

        // Pause/Resume Button Logic
        btnPauseResume.setOnClickListener(v -> {
            if (GameTimerManager.getInstance().isPaused()) {
                GameTimerManager.getInstance().resumeTimer();
                Toast.makeText(this, "Resumed", Toast.LENGTH_SHORT).show();
            } else {
                GameTimerManager.getInstance().pauseTimer();
                Toast.makeText(this, "Paused", Toast.LENGTH_SHORT).show();
            }
            dialog.dismiss();
        });

        // Give Up Button Logic
        dialog.findViewById(R.id.btnGiveUp).setOnClickListener(v -> {
            GameTimerManager.getInstance().stopTimer();
            updateUI_Stopped();
            Toast.makeText(this, "Session Canceled", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });

        dialog.findViewById(R.id.tvDismiss).setOnClickListener(v -> dialog.dismiss()); // Make close menu work

        dialog.show();
    }

    private void updateUI_Running() {
        timerOverlay.setVisibility(View.VISIBLE);
        tvTimer.setVisibility(View.VISIBLE);
        btnMainTimer.setText("Give Up");
        btnMainTimer.setBackgroundColor(Color.RED);
    }

    private void updateUI_Stopped() {
        timerOverlay.setVisibility(View.GONE);
        tvTimer.setVisibility(View.GONE);
        btnMainTimer.setText("Start Focus");
        btnMainTimer.setBackgroundColor(getResources().getColor(R.color.accent_green));
    }

    @Override protected int getNavId() { return R.id.btnHomeStatus; }
}