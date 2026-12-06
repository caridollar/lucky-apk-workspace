package com.example;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraManager;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private CameraManager cameraManager;
    private String cameraId;
    private boolean isFlashlightOn = false;
    private Button toggleButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Cek apakah perangkat memiliki lampu senter / flash kamera belakang
        boolean hasFlash = getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH);
        if (!hasFlash) {
            Toast.makeText(this, "Perangkat tidak memiliki lampu senter", Toast.LENGTH_LONG).show();
        }

        cameraManager = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
        try {
            if (cameraManager != null) {
                cameraId = cameraManager.getCameraIdList()[0];
            }
        } catch (CameraAccessException e) {
            e.printStackTrace();
        }

        // Membuat layout secara programatik (tanpa XML)
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(Color.parseColor("#121212"));
        layout.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
        ));

        // Membuat tombol ON/OFF
        toggleButton = new Button(this);
        toggleButton.setText("NYALAKAN SENTER");
        toggleButton.setTextSize(18f);
        toggleButton.setTextColor(Color.WHITE);
        toggleButton.setBackgroundColor(Color.parseColor("#2E7D32"));
        toggleButton.setPadding(60, 40, 60, 40);

        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        layout.addView(toggleButton, buttonParams);

        // Pasang layout langsung ke Activity
        setContentView(layout);

        // Event klik tombol untuk toggle lampu senter
        toggleButton.setOnClickListener(v -> {
            if (!hasFlash || cameraId == null) {
                Toast.makeText(this, "Senter tidak tersedia di perangkat ini", Toast.LENGTH_SHORT).show();
                return;
            }
            toggleFlashlight();
        });
    }

    private void toggleFlashlight() {
        try {
            isFlashlightOn = !isFlashlightOn;
            cameraManager.setTorchMode(cameraId, isFlashlightOn);

            if (isFlashlightOn) {
                toggleButton.setText("MATIKAN SENTER");
                toggleButton.setBackgroundColor(Color.parseColor("#C62828"));
            } else {
                toggleButton.setText("NYALAKAN SENTER");
                toggleButton.setBackgroundColor(Color.parseColor("#2E7D32"));
            }
        } catch (CameraAccessException e) {
            e.printStackTrace();
            Toast.makeText(this, "Gagal mengubah status senter", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Pastikan senter mati saat aplikasi ditutup
        if (isFlashlightOn && cameraManager != null && cameraId != null) {
            try {
                cameraManager.setTorchMode(cameraId, false);
            } catch (CameraAccessException e) {
                e.printStackTrace();
            }
        }
    }
}
