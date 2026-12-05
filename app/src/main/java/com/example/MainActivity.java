package com.example;

import android.Manifest;
import android.content.pm.PackageManager;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private Button btnRecord, btnStop;
    private TextView tvStatus;
    private MediaRecorder recorder;
    private File outputFile;
    private boolean recording = false;

    private final ActivityResultLauncher<String> micPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    startRec();
                } else {
                    Toast.makeText(this, "Izin mikrofon ditolak", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(48, 48, 48, 48);

        tvStatus = new TextView(this);
        tvStatus.setText("Siap merekam (.m4a)");
        tvStatus.setGravity(Gravity.CENTER);
        tvStatus.setPadding(0, 0, 0, 48);

        btnRecord = new Button(this);
        btnRecord.setText("Rekam");

        btnStop = new Button(this);
        btnStop.setText("Stop");
        btnStop.setEnabled(false);

        layout.addView(tvStatus);
        layout.addView(btnRecord);
        layout.addView(btnStop);
        setContentView(layout);

        btnRecord.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED) {
                startRec();
            } else {
                micPermission.launch(Manifest.permission.RECORD_AUDIO);
            }
        });

        btnStop.setOnClickListener(v -> stopRec());
    }

    private void startRec() {
        if (recording) return;

        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        outputFile = new File(getExternalFilesDir(null), "REC_" + stamp + ".m4a");

        recorder = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                ? new MediaRecorder(this)
                : new MediaRecorder();

        recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        recorder.setAudioEncodingBitRate(128000);
        recorder.setAudioSamplingRate(44100);
        recorder.setOutputFile(outputFile.getAbsolutePath());

        try {
            recorder.prepare();
            recorder.start();
            recording = true;
            btnRecord.setEnabled(false);
            btnStop.setEnabled(true);
            tvStatus.setText("Merekam: " + outputFile.getName());
        } catch (IOException | IllegalStateException e) {
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            releaseRec();
        }
    }

    private void stopRec() {
        if (!recording) return;
        try {
            recorder.stop();
            tvStatus.setText("Tersimpan:\n" + outputFile.getAbsolutePath());
        } catch (RuntimeException e) {
            Toast.makeText(this, "Gagal menghentikan rekaman", Toast.LENGTH_SHORT).show();
        } finally {
            releaseRec();
            recording = false;
            btnRecord.setEnabled(true);
            btnStop.setEnabled(false);
        }
    }

    private void releaseRec() {
        if (recorder != null) {
            try {
                recorder.reset();
                recorder.release();
            } catch (Exception ignored) {
            }
            recorder = null;
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (recording) stopRec();
    }
}
