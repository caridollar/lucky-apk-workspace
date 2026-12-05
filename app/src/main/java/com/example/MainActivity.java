package com.example;

import android.Manifest;
import android.content.pm.PackageManager;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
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

    private MediaRecorder mediaRecorder;
    private String outputFilePath;
    private boolean isRecording = false;

    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    startRecording();
                } else {
                    Toast.makeText(this, "Izin mikrofon diperlukan untuk merekam suara", Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        btnRecord = findViewById(R.id.btnRecord);
        btnStop = findViewById(R.id.btnStop);
        tvStatus = findViewById(R.id.tvStatus);

        btnStop.setEnabled(false);

        btnRecord.setOnClickListener(v -> checkPermissionAndRecord());
        btnStop.setOnClickListener(v -> stopRecording());
    }

    private void checkPermissionAndRecord() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            startRecording();
        } else {
            requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
        }
    }

    private void startRecording() {
        if (isRecording) return;

        File outputDir = getExternalFilesDir(null);
        if (outputDir != null && !outputDir.exists()) {
            outputDir.mkdirs();
        }

        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        File outputFile = new File(outputDir, "REC_" + timeStamp + ".m4a");
        outputFilePath = outputFile.getAbsolutePath();

        mediaRecorder = createMediaRecorder();
        mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        mediaRecorder.setAudioEncodingBitRate(128000);
        mediaRecorder.setAudioSamplingRate(44100);
        mediaRecorder.setOutputFile(outputFilePath);

        try {
            mediaRecorder.prepare();
            mediaRecorder.start();
            isRecording = true;

            btnRecord.setEnabled(false);
            btnStop.setEnabled(true);
            tvStatus.setText("Merekam ke:\n" + outputFile.getName());
        } catch (IOException | IllegalStateException e) {
            e.printStackTrace();
            Toast.makeText(this, "Gagal memulai rekaman: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            releaseMediaRecorder();
        }
    }

    private void stopRecording() {
        if (!isRecording) return;

        try {
            mediaRecorder.stop();
            Toast.makeText(this, "Tersimpan: " + outputFilePath, Toast.LENGTH_LONG).show();
            tvStatus.setText("Tersimpan di:\n" + outputFilePath);
        } catch (RuntimeException e) {
            e.printStackTrace();
            Toast.makeText(this, "Rekaman terlalu singkat atau gagal dihentikan", Toast.LENGTH_SHORT).show();
        } finally {
            releaseMediaRecorder();
            isRecording = false;
            btnRecord.setEnabled(true);
            btnStop.setEnabled(false);
        }
    }

    private MediaRecorder createMediaRecorder() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return new MediaRecorder(this);
        } else {
            return new MediaRecorder();
        }
    }

    private void releaseMediaRecorder() {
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
}
