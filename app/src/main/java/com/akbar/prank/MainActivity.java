package com.akbar.prank;

import android.app.Activity;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.util.Base64;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private MediaPlayer player;
    private int sisa;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(64, 64, 64, 64);
        root.setBackgroundColor(Color.WHITE);

        TextView title = new TextView(this);
        title.setText("gw males bikin website mending aplikasi ini");
        title.setTextColor(Color.BLACK);
        title.setTextSize(22);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        Button ok = new Button(this);
        ok.setText("OKE");
        Button stop = new Button(this);
        stop.setText("STOP");
        stop.setVisibility(Button.GONE);
        root.addView(ok);
        setContentView(root);

        ok.setOnClickListener(v -> {
            title.setText("Memuat…");
            ok.setVisibility(Button.GONE);
            stop.setVisibility(Button.VISIBLE);
            try {
                player = new MediaPlayer();
                player.setDataSource(audioFile().getAbsolutePath());
                player.setVolume(0.85f, 0.85f);
                sisa = 3;
                player.setOnCompletionListener(mp -> { sisa--; if (sisa > 0) { mp.seekTo(0); mp.start(); } else { reset(title, ok, stop); } });
                player.prepare();
                player.start();
            } catch (Exception e) { reset(title, ok, stop); }
        });
        stop.setOnClickListener(v -> reset(title, ok, stop));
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

    private void reset(TextView title, Button ok, Button stop) {
        if (player != null) { player.stop(); player.release(); player = null; }
        title.setText("gw males bikin website mending aplikasi ini");
        stop.setVisibility(Button.GONE);
        ok.setVisibility(Button.VISIBLE);
    }

    @Override protected void onDestroy() {
        if (player != null) { player.release(); player = null; }
        super.onDestroy();
    }
}
