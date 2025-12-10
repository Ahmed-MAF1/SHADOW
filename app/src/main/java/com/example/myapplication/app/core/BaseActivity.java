package com.example.myapplication.app.core;
import android.content.Intent;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.myapplication.R;
import com.example.myapplication.app.coop.InviteActivity;
import com.example.myapplication.app.home.MainActivity;
import com.example.myapplication.app.profile.SettingsActivity;
import com.example.myapplication.app.shop.InventoryActivity;
import com.example.myapplication.app.shop.ShopActivity;

public abstract class BaseActivity extends AppCompatActivity {
    protected ImageButton btnShop, btnInvite, btnInventory, btnSettings, btnHomeStatus;
    protected Animation animUp, animDown;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    protected void setupNavbar() {
        btnShop =findViewById(R.id.btnShop);
        btnInvite=findViewById(R.id.btnInvite);
        btnInventory=findViewById(R.id.btnInventory);
        btnSettings=findViewById(R.id.btnSettings);
        btnHomeStatus=findViewById(R.id.btnHomeStatus);

        animUp   = AnimationUtils.loadAnimation(this, R.anim.scale_up);
        animDown = AnimationUtils.loadAnimation(this, R.anim.scale_down);

        setupBottomNav();

        applyUpDown(btnShop);
        applyUpDown(btnInvite);
        applyUpDown(btnInventory);
        applyUpDown(btnSettings);
        applyUpDown(btnHomeStatus);
    }

    private void setupBottomNav() {
        View.OnClickListener nav = view -> {
            int id = view.getId();

            if (isNavLocked()) {
                String msg = getNavErrorMessage();
                if (msg != null && !msg.isEmpty())
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                return;
            }

            if (view.getId() == getNavId()) return;

            Class<?> target = null;
            if (id == R.id.btnShop)            target = ShopActivity.class;
            else if (id == R.id.btnInvite)     target = InviteActivity.class;
            else if (id == R.id.btnInventory)  target = InventoryActivity.class;
            else if (id == R.id.btnSettings)   target = SettingsActivity.class;
            else if (id == R.id.btnHomeStatus) target = MainActivity.class;

            if (target != null) {
                Intent taxi = new Intent(this, target);
                taxi.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(taxi);
                // off Anim in out
                overridePendingTransition(0, 0);
            }
        };

        setClick(btnShop, nav);
        setClick(btnInvite, nav);
        setClick(btnInventory, nav);
        setClick(btnSettings, nav);
        setClick(btnHomeStatus, nav);
    }

    private void setClick(ImageButton btn, View.OnClickListener l) {
        if (btn != null) btn.setOnClickListener(l);
    }

    private void applyUpDown(ImageButton btn) {
        if (btn == null) return;
        btn.setOnTouchListener((view, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) view.startAnimation(animUp);
            else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL)
                view.startAnimation(animDown);
            return false;
        });
    }

    protected boolean isNavLocked() { return false; }

    @Nullable
    protected String getNavErrorMessage() { return null; }
    protected abstract int getNavId();
}
