package com.example.myapplication.app.coop;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.app.auth.LoginActivity;
import com.example.myapplication.app.core.AppUser;
import com.example.myapplication.app.core.BaseActivity;
import com.example.myapplication.app.core.FirestoreHelper;
import com.example.myapplication.app.core.GameTimerManager;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class InviteActivity extends BaseActivity {

    // Views
    private LinearLayout layoutLobby, participantsContainer;
    private View layoutRoom; // بنستخدم View عشان هو include
    private TextView tvRoomCodeDisplay;
    private EditText etRoomCode, etChatMessage;
    private MaterialButton btnCoopTimer;

    // Data
    private FirebaseFirestore db;
    private String currentUsername = "Unknown";
    private int currentAvatarId = R.drawable.profile_pic; // الصورة الافتراضية
    private String currentRoomId = null;

    private RecyclerView recyclerChat;
    private ChatAdapter chatAdapter;
    private final List<ChatMessage> chatMessages = new ArrayList<>();
    private ListenerRegistration roomListener, chatListener;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_invite);

        db = FirebaseFirestore.getInstance();

        if (FirestoreHelper.getCurrentUser() == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish(); return;
        }

        initViews();
        setupNavbar();
        setupListeners();
        fetchUserData();
        checkExistingRoom();
    }

    private void initViews() {
        layoutLobby = findViewById(R.id.layoutLobby);
        layoutRoom = findViewById(R.id.layoutRoomIncluded); // ID الـ Include

        // الحاجات دي جوه الـ layoutRoomIncluded فبنعمل findViewById عليه هو لو كان view عادي
        // بس طالما هو merge/include في الـ root فممكن نستخدم findViewById العادي
        participantsContainer = findViewById(R.id.participantsContainer);
        tvRoomCodeDisplay = findViewById(R.id.tvRoomCodeDisplay);
        etRoomCode = findViewById(R.id.etRoomCode);
        etChatMessage = findViewById(R.id.etChatMessage);
        btnCoopTimer = findViewById(R.id.btnCoopTimer);
        recyclerChat = findViewById(R.id.recyclerChat);

        chatAdapter = new ChatAdapter(chatMessages);
        recyclerChat.setLayoutManager(new LinearLayoutManager(this));
        recyclerChat.setAdapter(chatAdapter);
    }

    private void setupListeners() {
        findViewById(R.id.btnCreateRoom).setOnClickListener(v -> createRoom());
        findViewById(R.id.btnJoinRoom).setOnClickListener(v -> joinRoom());
        findViewById(R.id.btnLeaveRoom).setOnClickListener(v -> leaveRoom());
        findViewById(R.id.btnCopyCode).setOnClickListener(v -> copyCode());
        findViewById(R.id.btnSendChat).setOnClickListener(v -> sendMessage());

        // زرار التايمر مع التحكم الكامل (إيقاف/استسلام)
        btnCoopTimer.setOnClickListener(v -> handleTimerClick());
    }

    // ================== Room Logic ==================

    private void createRoom() {
        String code = String.valueOf(100000 + new Random().nextInt(900000));
        Map<String, Object> data = new HashMap<>();
        data.put("createdAt", FieldValue.serverTimestamp());
        db.collection("rooms").document(code).set(data).addOnSuccessListener(v -> enterRoom(code));
    }

    private void joinRoom() {
        String code = etRoomCode.getText().toString().trim();
        if (code.length() != 6) { etRoomCode.setError("Invalid Code"); return; }
        db.collection("rooms").document(code).get().addOnSuccessListener(doc -> {
            if (doc.exists()) enterRoom(code);
            else Toast.makeText(this, "Room not found", Toast.LENGTH_SHORT).show();
        });
    }

    private void enterRoom(String roomId) {
        currentRoomId = roomId;
        addMeToParticipants("Active"); // بنضيف الصورة هنا

        layoutLobby.setVisibility(View.GONE);
        layoutRoom.setVisibility(View.VISIBLE);
        tvRoomCodeDisplay.setText(roomId);

        listenToParticipants();
        listenToChat();
        syncTimerUI();
    }

    private void leaveRoom() {
        if (currentRoomId != null) {
            db.collection("rooms").document(currentRoomId)
                    .collection("participants").document(FirestoreHelper.getCurrentUid())
                    .delete();
        }
        if (roomListener != null) roomListener.remove();
        if (chatListener != null) chatListener.remove();

        currentRoomId = null;
        layoutRoom.setVisibility(View.GONE);
        layoutLobby.setVisibility(View.VISIBLE);

        // وقف التايمر لو خرجت
        if (GameTimerManager.getInstance().isinviteMode()) {
            GameTimerManager.getInstance().stopTimer();
            btnCoopTimer.setText("Start Group Timer");
        }
    }

    // ================== Timer Logic (تم التصليح) ==================

    private void handleTimerClick() {
        // لو التايمر شغال أو واقف مؤقت، اظهر نافذة التحكم
        if (GameTimerManager.getInstance().isTimerRunning() || GameTimerManager.getInstance().isPaused()) {
            showTimerControlDialog();
        } else {
            showTimeSelectionDialog();
        }
    }

    private void showTimerControlDialog() {
        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.layout_timer_control);
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        TextView tvTitle = dialog.findViewById(R.id.tvControlTitle);
        MaterialButton btnPauseResume = dialog.findViewById(R.id.btnPauseResume);

        // تظبيط شكل الزرار حسب الحالة
        if (GameTimerManager.getInstance().isPaused()) {
            tvTitle.setText("Paused");
            btnPauseResume.setText("Resume ▶️");
        } else {
            tvTitle.setText("Group Session");
            btnPauseResume.setText("Pause ⏸️");
        }

        btnPauseResume.setOnClickListener(v -> {
            if (GameTimerManager.getInstance().isPaused()) {
                GameTimerManager.getInstance().resumeTimer();
                updateMyStatus("Focusing");
            } else {
                GameTimerManager.getInstance().pauseTimer();
                updateMyStatus("Paused");
            }
            dialog.dismiss();
        });

        dialog.findViewById(R.id.btnGiveUp).setOnClickListener(v -> {
            GameTimerManager.getInstance().stopTimer();
            btnCoopTimer.setText("Start Group Timer");
            updateMyStatus("Active"); // رجعت متاح
            dialog.dismiss();
        });

        dialog.show();
    }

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
        final int[] sel = {-1};

        for (int i=0; i<buttons.length; i++) {
            int idx = i;
            buttons[i].setOnClickListener(v -> {
                for (MaterialButton b : buttons) b.setSelected(false);
                v.setSelected(true);
                sel[0] = idx;
            });
        }

        dialog.findViewById(R.id.btnStartCustom).setOnClickListener(v -> {
            if (sel[0] != -1) {
                long duration = minutes[sel[0]] * 60 * 1000L;
                int reward = rewards[sel[0]];

                // تشغيل التايمر Coop
                GameTimerManager.getInstance().startTimer(duration, reward, true, null);
                syncTimerUI();
                updateMyStatus("Focusing (" + minutes[sel[0]] + "m)");
                dialog.dismiss();
            }
        });
        dialog.show();
    }

    private void syncTimerUI() {
        GameTimerManager.getInstance().setListener(new GameTimerManager.TimerListener() {
            @Override
            public void onTick(String timeText) {
                btnCoopTimer.setText("Focusing: " + timeText);
                btnCoopTimer.setBackgroundColor(Color.parseColor("#FF9800"));
            }

            @Override
            public void onFinish(int reward) {
                btnCoopTimer.setText("Done! +"+reward);
                FirestoreHelper.incrementUserField("coins", reward, null);

                // حساب الوقت بناء على النقط (تقريباً)
                // الـ 5 نقط = 10 دقايق، الـ 12 = 25 دقيقة، وهكذا
                long timeToAdd = 0;
                if (reward == 5) timeToAdd = 10 * 60 * 1000L;
                else if (reward == 12) timeToAdd = 25 * 60 * 1000L;
                else if (reward == 22) timeToAdd = 45 * 60 * 1000L;
                else if (reward == 30) timeToAdd = 60 * 60 * 1000L;

                // تحديث وقت المذاكرة فقط
                FirestoreHelper.incrementUserField("time_study", timeToAdd, null);

                updateMyStatus("Active");
                // ... باقي الكود


                btnCoopTimer.postDelayed(() -> {
                    btnCoopTimer.setText("Start Group Timer");
                    btnCoopTimer.setBackgroundColor(getColor(R.color.accent_green));
                }, 3000);
            }
        });
    }

    // ================== Helpers (والدالة الناقصة) ==================

    // دي الدالة اللي كانت ناقصة عندك في الصورة وعاملة Error
    private void updateMyStatus(String status) {
        if (currentRoomId == null) return;
        Map<String, Object> data = new HashMap<>();
        data.put("name", currentUsername);
        data.put("status", status);
        data.put("avatarId", currentAvatarId); // بنبعت رقم الصورة

        db.collection("rooms").document(currentRoomId)
                .collection("participants").document(FirestoreHelper.getCurrentUid())
                .set(data);
    }

    private void addMeToParticipants(String status) {
        updateMyStatus(status);
    }

    private void fetchUserData() {
        FirestoreHelper.loadCurrentUser(new FirestoreHelper.UserDataCallback() {
            @Override public void onComplete(DocumentSnapshot s) {
                AppUser u = AppUser.fromSnapshot(s);
                if (u.username != null) currentUsername = u.username;
                // هنا بنجيب الصورة (لو مش موجودة بنستخدم الافتراضي)
                // لو عامل AvatarId في AppUser زود السطر ده:
                // currentAvatarId = u.avatarId != 0 ? u.avatarId : R.drawable.profile_pic;
            }
            @Override public void onError(String m) {}
        });
    }

    private void listenToParticipants() {
        if (currentRoomId == null) return;
        roomListener = db.collection("rooms").document(currentRoomId)
                .collection("participants").addSnapshotListener((snap, e) -> {
                    if (snap == null) return;
                    participantsContainer.removeAllViews();
                    for (DocumentSnapshot doc : snap.getDocuments()) {
                        View item = getLayoutInflater().inflate(R.layout.item_participant, participantsContainer, false);

                        ((TextView)item.findViewById(R.id.tvPartName)).setText(doc.getString("name"));
                        ((TextView)item.findViewById(R.id.tvPartStatus)).setText(doc.getString("status"));

                        // كود عرض الصورة
                        ImageView img = item.findViewById(R.id.imgPartAvatar);
                        Long avatarId = doc.getLong("avatarId");
                        if (avatarId != null && avatarId != 0) {
                            img.setImageResource(avatarId.intValue());
                        } else {
                            img.setImageResource(R.drawable.profile_pic);
                        }

                        participantsContainer.addView(item);
                    }
                });
    }

    private void checkExistingRoom() { /* ... نفس القديم ... */ }
    private void sendMessage() {
        String txt = etChatMessage.getText().toString().trim();
        if (txt.isEmpty() || currentRoomId == null) return;
        Map<String, Object> msg = new HashMap<>();
        msg.put("text", txt); msg.put("sender", currentUsername);
        msg.put("timestamp", FieldValue.serverTimestamp());
        db.collection("rooms").document(currentRoomId).collection("messages").add(msg);
        etChatMessage.setText("");
    }
    private void listenToChat() {
        if (currentRoomId == null) return;
        chatListener = db.collection("rooms").document(currentRoomId).collection("messages")
                .orderBy("timestamp", Query.Direction.ASCENDING).addSnapshotListener((snap, e) -> {
                    if (snap != null) {
                        chatMessages.clear();
                        for(DocumentSnapshot d : snap.getDocuments()) chatMessages.add(ChatMessage.fromSnapshot(d));
                        chatAdapter.notifyDataSetChanged();
                        if (!chatMessages.isEmpty()) recyclerChat.smoothScrollToPosition(chatMessages.size()-1);
                    }
                });
    }
    private void copyCode() {
        ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("code", tvRoomCodeDisplay.getText()));
        Toast.makeText(this, "Copied!", Toast.LENGTH_SHORT).show();
    }

    @Override protected void onDestroy() { leaveRoom(); super.onDestroy(); }
    @Override protected int getNavId() { return R.id.btnInvite; }

    // Chat Adapter Class
    class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.VH> {
        List<ChatMessage> m; ChatAdapter(List<ChatMessage> list){m=list;}
        @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
            return new VH(getLayoutInflater().inflate(R.layout.item_chat, p, false));
        }
        @Override public void onBindViewHolder(@NonNull VH h, int p) {
            ChatMessage msg = m.get(p);
            h.s.setText(msg.sender); h.t.setText(msg.text);
        }
        @Override public int getItemCount() { return m.size(); }
        class VH extends RecyclerView.ViewHolder{ TextView s,t; VH(View v){super(v); s=v.findViewById(R.id.tvSender); t=v.findViewById(R.id.tvMessage);} }
    }
}