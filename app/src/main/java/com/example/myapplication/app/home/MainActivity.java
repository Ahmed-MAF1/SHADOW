package com.example.myapplication.app.home;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView; // رجعنا دي عشان الخلفية
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.example.myapplication.R;
import com.example.myapplication.app.auth.LoginActivity;
import com.example.myapplication.app.core.AppUser;
import com.example.myapplication.app.core.BaseActivity;
import com.example.myapplication.app.core.FirestoreHelper;
import com.example.myapplication.app.core.GameTimerManager;
import com.google.android.material.button.MaterialButton;

public class MainActivity extends BaseActivity {

    // ثوابت الغرف
    private static final String ROOM_GYM = "gym", ROOM_STUDY = "study", ROOM_BEDROOM = "bedroom";

    // المتغيرات
    private TextView tvTimer, tvCoins, tvUsername;
    private View timerOverlay, btnChangeRoom; // زرار تغيير الغرفة
    private MaterialButton btnMainTimer;
    private ImageView imgRoomBg; // صورة الخلفية

    private String currentRoom = ROOM_GYM; // الغرفة الحالية

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (FirestoreHelper.getCurrentUser() == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish(); return;
        }

        initViews();
        setupListeners();
        syncWithTimerManager(); // ربط التايمر لو شغال
        listenToUserUpdates();  // مراقبة الداتابيز (فلوس + غرفة)
    }

    private void initViews() {
        tvTimer = findViewById(R.id.tvTimer);
        tvCoins = findViewById(R.id.tvCoins);
        tvUsername = findViewById(R.id.tvUsername);
        timerOverlay = findViewById(R.id.timerOverlay);
        btnMainTimer = findViewById(R.id.btnMainTimer);

        // رجعنا دول
        btnChangeRoom = findViewById(R.id.btnChangeRoom);
        imgRoomBg = findViewById(R.id.imgRoomBg);

        setupNavbar();
    }

    private void setupListeners() {
        // 1. زرار التايمر الرئيسي
        btnMainTimer.setOnClickListener(v -> {
            if (GameTimerManager.getInstance().isTimerRunning()) {
                showGiveUpDialog();
            } else {
                showTimeSelectionDialog();
            }
        });

        // 2. زرار تغيير الغرفة (رجعناه)
        btnChangeRoom.setOnClickListener(v -> {
            // ممنوع تغيير الغرفة والتايمر شغال
            if (GameTimerManager.getInstance().isTimerRunning()) {
                Toast.makeText(this, "خلص وقت التركيز الأول قبل ما تغير الغرفة!", Toast.LENGTH_SHORT).show();
            } else {
                showRoomSelectionDialog();
            }
        });
    }

    // === مراقبة البيانات ===
    private void listenToUserUpdates() {
        FirestoreHelper.getUserDoc().addSnapshotListener((snapshot, e) -> {
            if (e == null && snapshot != null && snapshot.exists()) {
                AppUser user = snapshot.toObject(AppUser.class);
                if (user != null) {
                    tvCoins.setText(String.valueOf(user.coins));
                    tvUsername.setText(user.username);

                    // تحديث الغرفة لو اتغيرت من جهاز تاني
                    if (user.currentRoom != null && !user.currentRoom.equals(currentRoom)) {
                        currentRoom = user.currentRoom;
                        updateRoomBackground();
                    }
                }
            }
        });
        // تحديث الخلفية أول ما نفتح
        updateRoomBackground();
    }

    // === دوال التايمر (Timer Logic) ===
    private void syncWithTimerManager() {
        GameTimerManager.getInstance().setListener(new GameTimerManager.TimerListener() {
            @Override
            public void onTick(String timeText) {
                updateUI_Running();
                tvTimer.setText(timeText);
            }

            @Override
            public void onFinish(int reward) {
                updateUI_Stopped();
                FirestoreHelper.incrementUserField("coins", reward, null);
                // بنزود وقت التركيز للغرفة الحالية عشان الإحصائيات
                FirestoreHelper.incrementUserField("time_" + currentRoom, reward, null); // ممكن تبعت الوقت الحقيقي هنا لو حابب
                Toast.makeText(MainActivity.this, "عاش! كسبت " + reward + " نقطة", Toast.LENGTH_LONG).show();
            }
        });

        if (GameTimerManager.getInstance().isTimerRunning()) updateUI_Running();
        else updateUI_Stopped();
    }

    // === DIALOGS: اختيار الوقت ===
    private void showTimeSelectionDialog() {
        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.layout_timer_setup);
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        MaterialButton[] buttons = {
                dialog.findViewById(R.id.btnTime10), dialog.findViewById(R.id.btnTime25),
                dialog.findViewById(R.id.btnTime45), dialog.findViewById(R.id.btnTime60)
        };
        int[] minutes = {10, 25, 45, 60};
        int[] rewards = {5, 12, 22, 30}; // أرقامك الجديدة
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
        btnDismiss.setOnClickListener(v -> {
            dialog.dismiss();
        });

        dialog.findViewById(R.id.btnStartCustom).setOnClickListener(v -> {
            if (selection[0] != -1) {
                long duration = minutes[selection[0]] * 60 * 1000L;
                GameTimerManager.getInstance().startTimer(duration, rewards[selection[0]], false, null);
                syncWithTimerManager();
                dialog.dismiss();
            }
        });
        dialog.show();
    }

    // === DIALOGS: تغيير الغرفة (ده اللي كان ناقص) ===
    private void showRoomSelectionDialog() {
        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.dialog_change_room);
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        View.OnClickListener roomClick = v -> {
            int id = v.getId();
            if (id == R.id.btnGoGym) currentRoom = ROOM_GYM;
            else if (id == R.id.btnGoStudy) currentRoom = ROOM_STUDY;
            else if (id == R.id.btnGoBedroom) currentRoom = ROOM_BEDROOM;

            // تحديث الداتابيز والخلفية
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
        MaterialButton btnPauseResume = dialog.findViewById(R.id.btnPauseResume); // الزرار الجديد

        boolean isPaused = GameTimerManager.getInstance().isPaused();

        // تغيير النص حسب الحالة
        if (isPaused) {
            tvTitle.setText("المؤقت متوقف");
            btnPauseResume.setText("استكمال ▶️");
            btnPauseResume.setBackgroundColor(getResources().getColor(R.color.accent_green)); // أخضر
        } else {
            tvTitle.setText("جلسة نشطة");
            btnPauseResume.setText("توقف مؤقت ⏸️");
            btnPauseResume.setBackgroundColor(Color.parseColor("#FF9800")); // برتقالي
        }

        // لو ضغط على زرار Pause/Resume
        btnPauseResume.setOnClickListener(v -> {
            if (GameTimerManager.getInstance().isPaused()) {
                GameTimerManager.getInstance().resumeTimer();
                Toast.makeText(this, "تم الاستكمال", Toast.LENGTH_SHORT).show();
            } else {
                GameTimerManager.getInstance().pauseTimer();
                Toast.makeText(this, "تم الإيقاف المؤقت", Toast.LENGTH_SHORT).show();
            }
            dialog.dismiss();
        });

        // زرار الاستسلام (زي ما هو)
        dialog.findViewById(R.id.btnGiveUp).setOnClickListener(v -> {
            GameTimerManager.getInstance().stopTimer();
            updateUI_Stopped();
            Toast.makeText(this, "تم الإلغاء", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });

        dialog.show();
    }

    private void updateUI_Running() {
        timerOverlay.setVisibility(View.VISIBLE);
        tvTimer.setVisibility(View.VISIBLE);
        btnMainTimer.setText("استسلام");
        btnMainTimer.setBackgroundColor(Color.RED);
    }

    private void updateUI_Stopped() {
        timerOverlay.setVisibility(View.GONE);
        tvTimer.setVisibility(View.GONE);
        btnMainTimer.setText("بدء التركيز");
        btnMainTimer.setBackgroundColor(getResources().getColor(R.color.accent_green));
    }

    @Override protected int getNavId() { return R.id.btnHomeStatus; }
}