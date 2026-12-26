package com.pemutarmusik;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

public class MainActivity extends AppCompatActivity {

    // Disimpan static agar tetap hidup saat Activity pindah ke latar belakang
    private static ExoPlayer sharedPlayer;

    private PlayerView playerView;
    private TextView statusText;
    private EditText urlInput;
    private Spinner presetSpinner;

    // Daftar server/stream contoh (bisa diganti URL MP3/MP4/HLS/OGG milikmu)
    private final String[] presetLabels = {
            "Audio - Wikimedia Commons (MP3/OGG)",
            "Video - Wikimedia Commons (WebM/MP4)",
            "Custom URL (isi di kolom bawah)"
    };

    // Ganti dengan URL langsung (direct link) file audio/video yang aktif & berlisensi sesuai
    private final String[] presetUrls = {
            "https://upload.wikimedia.org/wikipedia/commons/transcoded/4/45/En-us-hello.ogg/En-us-hello.ogg.mp3",
            "https://upload.wikimedia.org/wikipedia/commons/transcoded/f/f1/Big_Buck_Bunny_medium.ogv/Big_Buck_Bunny_medium.ogv.360p.webm",
            ""
    };

    @OptIn(markerClass = UnstableApi.class)
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        initPlayer();
        buildProgrammaticUi();
        bindEvents();
    }

    @OptIn(markerClass = UnstableApi.class)
    private void initPlayer() {
        if (sharedPlayer == null) {
            AudioAttributes audioAttributes = new AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build();

            sharedPlayer = new ExoPlayer.Builder(this)
                    .setAudioAttributes(audioAttributes, true) // handleAudioFocus = true
                    .setHandleAudioBecomingNoisy(true) // pause saat headset dicabut
                    .build();
        }
    }

    private void buildProgrammaticUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#121212"));
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        statusText = new TextView(this);
        statusText.setText("Siap memutar media online");
        statusText.setTextColor(Color.WHITE);
        statusText.setTextSize(15f);
        root.addView(statusText);

        playerView = new PlayerView(this);
        playerView.setPlayer(sharedPlayer);
        playerView.setUseController(true);
        playerView.setBackgroundColor(Color.BLACK);
        LinearLayout.LayoutParams videoParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (240 * getResources().getDisplayMetrics().density)
        );
        videoParams.topMargin = pad / 2;
        root.addView(playerView, videoParams);

        presetSpinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                presetLabels
        );
        presetSpinner.setAdapter(adapter);
        LinearLayout.LayoutParams spinnerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        spinnerParams.topMargin = pad;
        root.addView(presetSpinner, spinnerParams);

        urlInput = new EditText(this);
        urlInput.setHint("Tempel URL musik (.mp3/.ogg) atau video (.mp4/.m3u8)");
        urlInput.setTextColor(Color.WHITE);
        urlInput.setHintTextColor(Color.GRAY);
        urlInput.setSingleLine(true);
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        inputParams.topMargin = pad / 2;
        root.addView(urlInput, inputParams);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        rowParams.topMargin = pad / 2;

        Button playBtn = new Button(this);
        playBtn.setText("Play URL");
        row1.addView(playBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button pauseBtn = new Button(this);
        pauseBtn.setText("Pause/Resume");
        row1.addView(pauseBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button bgBtn = new Button(this);
        bgBtn.setText("Background");
        row1.addView(bgBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        root.addView(row1, rowParams);
        setContentView(root);

        playBtn.setOnClickListener(v -> playSelectedOrCustomUrl());
        pauseBtn.setOnClickListener(v -> {
            if (sharedPlayer.isPlaying()) {
                sharedPlayer.pause();
                statusText.setText("Dijeda (Pause)");
            } else {
                sharedPlayer.play();
                statusText.setText("Memutar...");
            }
        });
        bgBtn.setOnClickListener(v -> {
            Intent homeIntent = new Intent(Intent.ACTION_MAIN);
            homeIntent.addCategory(Intent.CATEGORY_HOME);
            homeIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(homeIntent);
        });
    }

    private void playSelectedOrCustomUrl() {
        String custom = urlInput.getText().toString().trim();
        int idx = presetSpinner.getSelectedItemPosition();
        String url = !custom.isEmpty() ? custom : presetUrls[idx];

        if (url.isEmpty()) {
            Toast.makeText(this, "Masukkan URL musik atau video terlebih dahulu.", Toast.LENGTH_SHORT).show();
            return;
        }

        MediaItem item = MediaItem.fromUri(url);
        sharedPlayer.setMediaItem(item);
        sharedPlayer.prepare();
        sharedPlayer.play();
        statusText.setText("Streaming: " + url);
    }

    private void bindEvents() {
        sharedPlayer.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_BUFFERING) {
                    statusText.setText("Buffering...");
                } else if (playbackState == Player.STATE_READY) {
                    statusText.setText(sharedPlayer.isPlaying() ? "Sedang diputar" : "Siap");
                } else if (playbackState == Player.STATE_ENDED) {
                    statusText.setText("Selesai");
                }
            }

            @Override
            public void onPlayerError(PlaybackException error) {
                statusText.setText("Gagal memutar: " + error.getMessage());
            }
        });
    }

    @Override
    protected void onDestroy() {
        // Lepas view saja; jangan release sharedPlayer agar tetap jalan di latar belakang
        if (playerView != null) {
            playerView.setPlayer(null);
        }
        super.onDestroy();
    }
