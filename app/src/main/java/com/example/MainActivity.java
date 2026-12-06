package com.example;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.io.IOException;

public class MainActivity extends AppCompatActivity {

    private static final int REQUEST_RECORD_AUDIO_PERMISSION = 200;

    private Button btnRecord, btnStop, btnPlay;
    private TextView tvStatus, tvFileInfo;

    private MediaRecorder recorder;
    private MediaPlayer player;
    private File outputFile;
    private boolean isRecording = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Siapkan lokasi penyimpanan file di direktori internal aplikasi (tidak butuh izin storage)
        outputFile = new File(getExternalFilesDir(null), "rekaman_suara.m4a");

        // Bangun UI secara programatik tanpa XML
        buildUI();

        // Cek dan minta izin mikrofon saat aplikasi dibuka
        checkAndRequestMicPermission();
    }

    private void buildUI() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(Color.parseColor("#121212"));
        int pad = dp(24);
        root.setPadding(pad, pad * 2, pad, pad);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("Perekam Suara");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(24f);

        tvStatus = new TextView(this);
        tvStatus.setText("Status: Siap");
        tvStatus.setTextColor(Color.parseColor("#A0E7A0"));
        tvStatus.setTextSize(16f);
        tvStatus.setPadding(0, dp(16), 0, dp(8));

        tvFileInfo = new TextView(this);
        tvFileInfo.setText("File: belum ada rekaman");
        tvFileInfo.setTextColor(Color.LTGRAY);
        tvFileInfo.setTextSize(13f);
        tvFileInfo.setPadding(0, 0, 0, dp(24));

        btnRecord = new Button(this);
        btnRecord.setText("Mulai Rekam");
        btnRecord.setBackgroundColor(Color.parseColor("#D32F2F"));
        btnRecord.setTextColor(Color.WHITE);

        btnStop = new Button(this);
        btnStop.setText("Stop Rekam");
        btnStop.setEnabled(false);

        btnPlay = new Button(this);
        btnPlay.setText("Putar Rekaman");
        btnPlay.setEnabled(false);

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        btnParams.setMargins(0, dp(8), 0, dp(8));

        root.addView(tvTitle);
        root.addView(tvStatus);
        root.addView(tvFileInfo);
        root.addView(btnRecord, btnParams);
        root.addView(btnStop, btnParams);
        root.addView(btnPlay, btnParams);

        setContentView(root);

        btnRecord.setOnClickListener(v -> {
            if (hasMicPermission()) {
                startRecording();
            } else {
                checkAndRequestMicPermission();
            }
        });

        btnStop.setOnClickListener(v -> stopRecording());
        btnPlay.setOnClickListener(v -> playRecording());
    }

    private boolean hasMicPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void checkAndRequestMicPermission() {
        if (!hasMicPermission()) {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.RECORD_AUDIO},
                    REQUEST_RECORD_AUDIO_PERMISSION
            );
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_RECORD_AUDIO_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Izin mikrofon diberikan", Toast.LENGTH_SHORT).show();
            } else {
                tvStatus.setText("Status: Izin mikrofon ditolak");
                Toast.makeText(this, "Mikrofon diperlukan untuk merekam suara", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void startRecording() {
        stopPlayingIfNeeded();
        releaseRecorder();

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                recorder = new MediaRecorder(this);
            } else {
                recorder = new MediaRecorder();
            }

            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioSamplingRate(44100);
            recorder.setAudioEncodingBitRate(128000);
            recorder.setOutputFile(outputFile.getAbsolutePath());

            recorder.prepare();
            recorder.start();

            isRecording = true;
            btnRecord.setEnabled(false);
            btnStop.setEnabled(true);
            btnPlay.setEnabled(false);
            tvStatus.setText("Status: Sedang merekam...");
            tvStatus.setTextColor(Color.parseColor("#FF6B6B"));
        } catch (IOException | RuntimeException e) {
            releaseRecorder();
            tvStatus.setText("Status: Gagal mulai merekam");
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void stopRecording() {
        if (!isRecording || recorder == null) return;

        try {
            recorder.stop();
        } catch (RuntimeException e) {
            // Tangani kasus tombol stop ditekan terlalu cepat sebelum audio buffer siap
            e.printStackTrace();
        } finally {
            releaseRecorder();
            isRecording = false;
        }

        btnRecord.setEnabled(true);
        btnStop.setEnabled(false);
        btnPlay.setEnabled(outputFile.exists() && outputFile.length() > 0);

        tvStatus.setText("Status: Rekaman tersimpan");
        tvStatus.setTextColor(Color.parseColor("#A0E7A0"));
        tvFileInfo.setText("File: " + outputFile.getName() + " (" + (outputFile.length() / 1024) + " KB)");
    }

    private void playRecording() {
        if (!outputFile.exists()) return;
        stopPlayingIfNeeded();

        player = new MediaPlayer();
        try {
            player.setDataSource(outputFile.getAbsolutePath());
            player.prepare();
            player.start();

            tvStatus.setText("Status: Memutar rekaman...");
            btnPlay.setEnabled(false);

            player.setOnCompletionListener(mp -> {
                tvStatus.setText("Status: Selesai diputar");
                btnPlay.setEnabled(true);
                stopPlayingIfNeeded();
            });
        } catch (IOException | RuntimeException e) {
            stopPlayingIfNeeded();
            btnPlay.setEnabled(true);
            Toast.makeText(this, "Gagal memutar audio", Toast.LENGTH_SHORT).show();
        }
    }

    private void releaseRecorder() {
        if (recorder != null) {
            recorder.reset();
            recorder.release();
            recorder = null;
        }
    }

    private void stopPlayingIfNeeded() {
        if (player != null) {
            if (player.isPlaying()) {
                player.stop();
            }
            player.release();
            player = null;
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (isRecording) {
            stopRecording();
        }
        stopPlayingIfNeeded();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        releaseRecorder();
        stopPlayingIfNeeded();
    }
}
