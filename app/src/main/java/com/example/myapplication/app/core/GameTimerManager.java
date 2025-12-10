package com.example.myapplication.app.core;
import android.os.CountDownTimer;
public class GameTimerManager {
    private static GameTimerManager instance;
    private CountDownTimer countDownTimer;
    private boolean isRunning = false, isPaused = false;
    private long timeLeft = 0;
    private int currentReward = 0;
    private boolean isinviteMode = false;

    public interface TimerListener {
        void onTick(String timeText);
        void onFinish(int reward);
    }
    private TimerListener listener;
    public static synchronized GameTimerManager getInstance() {
        if (instance == null) instance = new GameTimerManager();
        return instance;
    }
    public void startTimer(long totalTime, int reward, boolean isinviteMode, TimerListener timerListener) {
        stopTimer();
        this.listener = timerListener;
        this.timeLeft = totalTime;
        this.currentReward = reward;
        this.isinviteMode = isinviteMode;
        this.isRunning = true;
        this.isPaused = false;
        startCountDown();
    }
    private void startCountDown() {
        countDownTimer = new CountDownTimer(timeLeft, 1000) {
            @Override
            public void onTick(long timeToFinished) {
                timeLeft = timeToFinished;
                if (listener != null) listener.onTick(formatTime(timeToFinished));
            }
            @Override
            public void onFinish() {
                isRunning = false;
                isPaused = false;
                if (listener != null) listener.onFinish(currentReward);
            }
        }.start();
    }
    public void pauseTimer() {
        if (countDownTimer != null) countDownTimer.cancel();
        isPaused = true;
    }
    public void resumeTimer() {
        isPaused = false;
        startCountDown();
    }

    public void stopTimer() {
        if (countDownTimer != null) countDownTimer.cancel();
        isRunning = false;
        isPaused = false;
        timeLeft = 0;
    }
    public boolean isTimerRunning() { return isRunning; }
    public boolean isPaused() { return isPaused; }
    public boolean isinviteMode() { return isinviteMode; }
    public void setListener(TimerListener listener) {
        this.listener = listener;
        if (isRunning && listener != null) {
            listener.onTick(formatTime(timeLeft));
        }
    }
    private String formatTime(long millis) {
        int minutes = (int) (millis / 1000) / 60;
        int seconds = (int) (millis / 1000) % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }
}
