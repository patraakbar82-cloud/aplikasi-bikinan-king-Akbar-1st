package com.akbar.prank;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Base64;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.*;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private MediaPlayer player;
    private int sisa;
    private boolean isPlayingAudio = false;

    private AudioManager audioManager;
    private int originalVolume = -1;
    private boolean lockActive = false;
    private boolean receiverRegistered = false;
    private final Handler volumeHandler = new Handler(Looper.getMainLooper());

    private final Runnable enforceVolumeTask = new Runnable() {
        @Override public void run() {
            if (!lockActive) return;
            forceMaxVolume();
            volumeHandler.postDelayed(this, 25);
        }
    };

    private final ContentObserver volumeObserver = new ContentObserver(volumeHandler) {
        @Override public void onChange(boolean selfChange) {
            if (lockActive) {
                forceMaxVolume();
            }
        }
    };

    private final BroadcastReceiver volumeReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (lockActive) {
                forceMaxVolume();
            }
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(64, 64, 64, 64);
        root.setBackgroundColor(Color.parseColor("#F5F6F8"));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(64, 72, 64, 72);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.WHITE);
        cardBg.setCornerRadius(36f);
        cardBg.setStroke(2, Color.parseColor("#E0E4E8"));
        card.setBackground(cardBg);
        card.setElevation(12f);

        TextView title = new TextView(this);
        title.setText("Pemeriksaan Sistem");
        title.setTextColor(Color.parseColor("#111827"));
        title.setTextSize(22);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        card.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Ketuk tombol di bawah untuk memulai optimasi dan cek audio perangkat.");
        subtitle.setTextColor(Color.parseColor("#6B7280"));
        subtitle.setTextSize(14);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, 20, 0, 48);
        card.addView(subtitle);

        ProgressBar progress = new ProgressBar(this);
        progress.setVisibility(View.GONE);
        progress.setPadding(0, 0, 0, 32);
        card.addView(progress);

        Button startBtn = new Button(this);
        startBtn.setText("MULAI CEK");
        startBtn.setTextColor(Color.WHITE);
        startBtn.setTextSize(15);
        startBtn.setTypeface(null, Typeface.BOLD);
        startBtn.setPadding(72, 28, 72, 28);
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(Color.parseColor("#2563EB"));
        btnBg.setCornerRadius(24f);
        startBtn.setBackground(btnBg);
        card.addView(startBtn);

        TextView footer = new TextView(this);
        footer.setText("aplikasi bikinan akbar");
        footer.setTextColor(Color.parseColor("#9CA3AF"));
        footer.setTextSize(12);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, 48, 0, 0);

        root.addView(card);
        root.addView(footer);
        setContentView(root);

        startBtn.setOnClickListener(v -> {
            title.setText("Memproses…");
            subtitle.setText("Mohon tunggu, jangan tutup aplikasi sampai selesai.");
            startBtn.setVisibility(View.GONE);
            progress.setVisibility(View.VISIBLE);
            try {
                player = new MediaPlayer();
                player.setDataSource(audioFile().getAbsolutePath());
                player.setVolume(1.0f, 1.0f);
                sisa = 3;
                isPlayingAudio = true;
                enterImmersiveMode();
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        startLockTask();
                    }
                } catch (Exception ignored) {}
                player.setOnCompletionListener(mp -> {
                    sisa--;
                    if (sisa > 0) {
                        mp.seekTo(0);
                        mp.start();
                    } else {
                        reset(title, subtitle, startBtn, progress, true);
                    }
                });
                player.prepare();
                player.start();
            } catch (Exception e) {
                reset(title, subtitle, startBtn, progress, false);
            }
        });
    }

    private void enterImmersiveMode() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
        );
    }

    private void exitImmersiveMode() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
    }

    private void enableVolumeLock() {
        if (audioManager == null) return;
        if (originalVolume == -1) {
            originalVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        }
        lockActive = true;
        forceMaxVolume();
        try {
            getContentResolver().registerContentObserver(Settings.System.CONTENT_URI, true, volumeObserver);
        } catch (Exception ignored) {}
        if (!receiverRegistered) {
            IntentFilter filter = new IntentFilter("android.media.VOLUME_CHANGED_ACTION");
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(volumeReceiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(volumeReceiver, filter);
            }
            receiverRegistered = true;
        }
        volumeHandler.removeCallbacks(enforceVolumeTask);
        volumeHandler.post(enforceVolumeTask);
    }

    private void disableVolumeLock() {
        lockActive = false;
        volumeHandler.removeCallbacks(enforceVolumeTask);
        try {
            getContentResolver().unregisterContentObserver(volumeObserver);
        } catch (IllegalArgumentException ignored) {}
        if (receiverRegistered) {
            try {
                unregisterReceiver(volumeReceiver);
            } catch (IllegalArgumentException ignored) {}
            receiverRegistered = false;
        }
        if (audioManager != null && originalVolume != -1) {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, originalVolume, 0);
            originalVolume = -1;
        }
    }

    private void forceMaxVolume() {
        if (audioManager == null) return;
        int max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        if (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) < max) {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, max, 0);
        }
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && isPlayingAudio) {
            enterImmersiveMode();
        }
    }

    @Override public void onBackPressed() {
        if (isPlayingAudio) {
            Toast.makeText(this, "Proses belum selesai, mohon tunggu!", Toast.LENGTH_SHORT).show();
            return;
        }
        super.onBackPressed();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        if (isPlayingAudio && code == KeyEvent.KEYCODE_BACK) {
            return true;
        }
        if (lockActive) {
            if (code == KeyEvent.KEYCODE_VOLUME_DOWN
                    || code == KeyEvent.KEYCODE_VOLUME_UP
                    || code == KeyEvent.KEYCODE_VOLUME_MUTE) {
                forceMaxVolume();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (isPlayingAudio && keyCode == KeyEvent.KEYCODE_BACK) {
            return true;
        }
        if (lockActive && (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
                || keyCode == KeyEvent.KEYCODE_VOLUME_UP
                || keyCode == KeyEvent.KEYCODE_VOLUME_MUTE)) {
            forceMaxVolume();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override protected void onStart() {
        super.onStart();
        enableVolumeLock();
    }

    @Override protected void onResume() {
        super.onResume();
        enableVolumeLock();
        if (isPlayingAudio) {
            enterImmersiveMode();
        }
    }

    @Override protected void onStop() {
        disableVolumeLock();
        super.onStop();
    }

    private File audioFile() throws Exception {
        File f = new File(getCacheDir(), "jumpscare.mp3");
        if (!f.exists()) {
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(getAssets().open("jumpscare.mp3.b64"), StandardCharsets.UTF_8))) {
                String line; while ((line = r.readLine()) != null) sb.append(line.trim());
            }
            try (FileOutputStream out = new FileOutputStream(f)) { out.write(Base64.decode(sb.toString(), Base64.DEFAULT)); }
        }
        return f;
    }

    private void reset(TextView title, TextView subtitle, Button startBtn, ProgressBar progress, boolean finished) {
        isPlayingAudio = false;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                stopLockTask();
            }
        } catch (Exception ignored) {}
        exitImmersiveMode();
        progress.setVisibility(View.GONE);
        if (player != null) { player.stop(); player.release(); player = null; }
        if (finished) {
            title.setText("cowok jelek kek gua cuma bisa ngoding \uD83D\uDE2D");
            subtitle.setText("Selesai.");
        } else {
            title.setText("Pemeriksaan Sistem");
            subtitle.setText("Ketuk tombol di bawah untuk memulai optimasi dan cek audio perangkat.");
        }
        startBtn.setVisibility(View.VISIBLE);
    }

    @Override protected void onDestroy() {
        isPlayingAudio = false;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                stopLockTask();
            }
        } catch (Exception ignored) {}
        disableVolumeLock();
        if (player != null) { player.release(); player = null; }
        super.onDestroy();
    }
}
