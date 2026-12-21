package com.contoh.aplikasiku;

import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Random;

public class MainActivity extends AppCompatActivity {

    private MediaPlayer ambiencePlayer;
    private SoundPool soundPool;
    private int soundPesananMasuk;
    private int soundUlekSambal;
    private int soundPesananSelesai;
    private int soundSalah;

    private TextView tvStatus;
    private TextView tvSkor;
    private Button btnUlekSambal;
    private Button btnSajikanAyam;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private int skor = 0;
    private boolean adaPesanan = false;
    private boolean sambalSiap = false;
    private int targetUlek = 3;
    private int jumlahUlek = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvStatus = findViewById(R.id.tvStatus);
        tvSkor = findViewById(R.id.tvSkor);
        btnUlekSambal = findViewById(R.id.btnUlekSambal);
        btnSajikanAyam = findViewById(R.id.btnSajikanAyam);

        initAudio();
        updateUI("Menunggu pembeli...", "Suara: Warung mulai ramai, dengarkan panggilan pembeli!");

        btnUlekSambal.setOnClickListener(v -> prosesUlekSambal());
        btnSajikanAyam.setOnClickListener(v -> prosesSajikanAyam());

        mulaiLoopPesanan();
    }

    private void initAudio() {
        // Suara latar (ambience) warung ayam penyet
        ambiencePlayer = MediaPlayer.create(this, R.raw.ambience_warung);
        if (ambiencePlayer != null) {
            ambiencePlayer.setLooping(true);
            ambiencePlayer.setVolume(0.35f, 0.35f);
            ambiencePlayer.start();
        }

        // Efek suara pendek menggunakan SoundPool
        AudioAttributes audioAttributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        soundPool = new SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(audioAttributes)
                .build();

        // Ganti nama file sesuai file audio di folder res/raw/
        soundPesananMasuk = soundPool.load(this, R.raw.sfx_pesanan_masuk, 1);
        soundUlekSambal = soundPool.load(this, R.raw.sfx_ulek_sambal, 1);
        soundPesananSelesai = soundPool.load(this, R.raw.sfx_pesanan_selesai, 1);
        soundSalah = soundPool.load(this, R.raw.sfx_salah, 1);
    }

    private void mulaiLoopPesanan() {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!adaPesanan) {
                    adaPesanan = true;
                    sambalSiap = false;
                    jumlahUlek = 0;
                    targetUlek = 2 + random.nextInt(4); // 2 sampai 5 kali ulek

                    soundPool.play(soundPesananMasuk, 1.0f, 1.0f, 1, 0, 1.0f);
                    updateUI(
                            "Ada pembeli memesan ayam penyet!",
                            "Ulek sambal " + targetUlek + " kali, lalu sajikan!"
                    );
                }
                // Jadwalkan pengecekan/pesanan berikutnya
                handler.postDelayed(this, 4000);
            }
        }, 2500);
    }

    private void prosesUlekSambal() {
        if (!adaPesanan) {
            soundPool.play(soundSalah, 0.8f, 0.8f, 1, 0, 1.0f);
            Toast.makeText(this, "Belum ada pesanan masuk.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (sambalSiap) {
             Toast.makeText(this, "Sambal sudah siap! Tekan Sajikan Ayam.", Toast.LENGTH_SHORT).show();
            return;
        }

        jumlahUlek++;
        soundPool.play(soundUlekSambal, 1.0f, 1.0f, 1, 0, 1.0f);

        if (jumlahUlek >= targetUlek) {
            sambalSiap = true;
            updateUI("Sambal siap diulek!", "Sekarang tekan Sajikan Ayam Penyet!");
        } else {
            updateUI(
                    "Mengulek sambal... (" + jumlahUlek + "/" + targetUlek + ")",
                    "Terus ulek sesuai irama suara cobek."
            );
        }
    }

    private void prosesSajikanAyam() {
        if (!adaPesanan) {
            soundPool.play(soundSalah, 0.8f, 0.8f, 1, 0, 1.0f);
            Toast.makeText(this, "Tidak ada pesanan untuk disajikan.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!sambalSiap) {
            soundPool.play(soundSalah, 0.8f, 0.8f, 1, 0, 1.0f);
            skor = Math.max(0, skor - 5);
            updateUI("Sambal belum matang/diulek!", "Penalti -5 poin. Ulek sambal dulu!");
            return;
        }

        soundPool.play(soundPesananSelesai, 1.0f, 1.0f, 1, 0, 1.0f);
        skor += 10;
        adaPesanan = false;
        sambalSiap = false;
        updateUI("Pesanan ayam penyet terjual!", "Menunggu pembeli berikutnya...");
    }

    private void updateUI(String statusUtama, String instruksi) {
        tvStatus.setText(statusUtama + "\n" + instruksi);
        tvSkor.setText("Skor: " + skor);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (ambiencePlayer != null && ambiencePlayer.isPlaying()) {
            ambiencePlayer.pause();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ambiencePlayer != null) {
            ambiencePlayer.start();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        if (ambiencePlayer != null) {
            ambiencePlayer.release();
            ambiencePlayer = null;
        }
        if (soundPool != null) {
            soundPool.release();
            soundPool = null;
        }
     }
}