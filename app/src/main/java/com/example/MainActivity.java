package com.example;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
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
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final int REQUEST_RECORD_AUDIO = 1001;

    private MediaRecorder mediaRecorder;
    private boolean isRecording = false;
    private File currentOutputFile;

    private Button btnRecord;
    private TextView tvStatus;
    private TextView tvFilePath;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // UI Programmatic tanpa XML
        LinearLayout rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setGravity(Gravity.CENTER);
        rootLayout.setPadding(48, 48, 48, 48);
        rootLayout.setBackgroundColor(Color.parseColor("#121212"));

        TextView tvTitle = new TextView(this);
        tvTitle.setText("Perekam Suara");
        tvTitle.setTextSize(24f);
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setGravity(Gravity.CENTER);

        tvStatus = new TextView(this);
        tvStatus.setText("Status: Siap");
        tvStatus.setTextSize(16f);
        tvStatus.setTextColor(Color.parseColor("#BBBBBB"));
        tvStatus.setGravity(Gravity.CENTER);

        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        statusParams.topMargin = 24;
        tvStatus.setLayoutParams(statusParams);

        btnRecord = new Button(this);
        btnRecord.setText("Mulai Rekam");
        btnRecord.setTextSize(16f);
        btnRecord.setTextColor(Color.WHITE);
        btnRecord.setBackgroundColor(Color.parseColor("#D32F2F"));
        btnRecord.setPadding(64, 32, 64, 32);

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        btnParams.topMargin = 48;
        btnRecord.setLayoutParams(btnParams);

        tvFilePath = new TextView(this);
        tvFilePath.setText("File: -");
        tvFilePath.setTextSize(12f);
        tvFilePath.setTextColor(Color.parseColor("#888888"));
        tvFilePath.setGravity(Gravity.CENTER);

        LinearLayout.LayoutParams pathParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        pathParams.topMargin = 48;
        tvFilePath.setLayoutParams(pathParams);

        rootLayout.addView(tvTitle);
        rootLayout.addView(tvStatus);
        rootLayout.addView(btnRecord);
        rootLayout.addView(tvFilePath);

        setContentView(rootLayout);

        btnRecord.setOnClickListener(v -> {
            if (!isRecording) {
                if (hasMicPermission()) {
                    startRecording();
                } else {
                    requestMicPermission();
                }
            } else {
                stopRecording();
            }
        });
    }

    private boolean hasMicPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestMicPermission() {
        ActivityCompat.requestPermissions(
                this,
                new String[]{Manifest.permission.RECORD_AUDIO},
                REQUEST_RECORD_AUDIO
        );
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_RECORD_AUDIO) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Izin mikrofon diberikan", Toast.LENGTH_SHORT).show();
                startRecording();
            } else {
                Toast.makeText(this, "Izin mikrofon ditolak, tidak bisa merekam", Toast.LENGTH_LONG).show();
                tvStatus.setText("Status: Izin mikrofon ditolak");
            }
        }
    }

    private File createOutputFile() {
        File dir = getExternalFilesDir(null);
        if (dir == null) {
            dir = getFilesDir();
        }
        String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        // Catatan: MediaRecorder menghasilkan stream AAC/M4A; untuk MP3 asli perlu encoder LAME
        return new File(dir, "REC_" + timestamp + ".mp3");
    }

    private void startRecording() {
        currentOutputFile = createOutputFile();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            mediaRecorder = new MediaRecorder(this);
        } else {
            mediaRecorder = new MediaRecorder();
        }

        try {
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            mediaRecorder.setAudioSamplingRate(44100);
            mediaRecorder.setAudioEncodingBitRate(128000);
            mediaRecorder.setOutputFile(currentOutputFile.getAbsolutePath());

            mediaRecorder.prepare();
            mediaRecorder.start();

            isRecording = true;
            btnRecord.setText("Stop Rekam");
            btnRecord.setBackgroundColor(Color.parseColor("#424242"));
            tvStatus.setText("Status: Sedang merekam...");
            tvFilePath.setText("File: " + currentOutputFile.getAbsolutePath());
        } catch (IOException | IllegalStateException e) {
            releaseRecorder();
            Toast.makeText(this, "Gagal memulai rekaman: " + e.getMessage(), Toast.LENGTH_LONG).show();
            tvStatus.setText("Status: Error saat merekam");
        }
    }

    private void stopRecording() {
        if (mediaRecorder != null) {
            try {
                mediaRecorder.stop();
            } catch (RuntimeException ignored) {
                // Menangani kasus stop terlalu cepat sebelum recorder siap sepenuhnya
            }
            releaseRecorder();
        }

        isRecording = false;
        btnRecord.setText("Mulai Rekam");
        btnRecord.setBackgroundColor(Color.parseColor("#D32F2F"));
        tvStatus.setText("Status: Rekaman tersimpan");
        Toast.makeText(this, "Tersimpan di: " + currentOutputFile.getName(), Toast.LENGTH_SHORT).show();
    }

    private void releaseRecorder() {
        if (mediaRecorder != null) {
            mediaRecorder.reset();
            mediaRecorder.release();
            mediaRecorder = null;
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (isRecording) {
            stopRecording();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        releaseRecorder();
    }
}
