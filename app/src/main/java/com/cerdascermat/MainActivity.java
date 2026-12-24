package com.cerdascermat;

import android.graphics.Color;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private TextView tvStatus, tvSoal, tvFeedback;
    private Button[] btnOpsi = new Button[4];
    private Button btnRestart;

    private ToneGenerator toneGenerator;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private int indexSoal = 0;
    private int skor = 0;
    private boolean sedangJawab = false;

    private static class Soal {
        final String pertanyaan;
        final String[] pilihan;
        final int jawabanBenar; // 0..3

        Soal(String pertanyaan, String[] pilihan, int jawabanBenar) {
            this.pertanyaan = pertanyaan;
            this.pilihan = pilihan;
            this.jawabanBenar = jawabanBenar;
        }
    }

    private final Soal[] bankSoal = new Soal[]{
            new Soal(
                    "Ibu kota provinsi Jawa Timur adalah?",
                    new String[]{"Malang", "Surabaya", "Kediri", "Madiun"},
                    1
            ),
            new Soal(
                    "Planet terdekat dengan Matahari adalah?",
                    new String[]{"Venus", "Mars", "Merkurius", "Bumi"},
                    2
            ),
            new Soal(
                    "Hasil dari 12 x 8 adalah?",
                    new String[]{"84", "92", "96", "104"},
                    2
            ),
            new Soal(
                    "Bahasa resmi yang digunakan di Brazil adalah?",
                    new String[]{"Spanyol", "Portugis", "Prancis", "Inggris"},
                    1
            )
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Inisialisasi audio feedback (tanpa file res/raw)
        toneGenerator = new ToneGenerator(AudioManager.STREAM_MUSIC, 85);

        setContentView(buatLayout());
        mulaiGame();
    }

    private View buatLayout() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F5F7FA"));
        int pad = dp(20);
        root.setPadding(pad, pad * 2, pad, pad);

        tvStatus = new TextView(this);
        tvStatus.setTextSize(16f);
        tvStatus.setTypeface(Typeface.DEFAULT_BOLD);
        tvStatus.setTextColor(Color.parseColor("#1E293B"));
        root.addView(tvStatus);

        tvSoal = new TextView(this);
        tvSoal.setTextSize(22f);
        tvSoal.setTypeface(Typeface.DEFAULT_BOLD);
        tvSoal.setTextColor(Color.parseColor("#0F172A"));
        tvSoal.setBackgroundColor(Color.WHITE);
        tvSoal.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams soalParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        soalParams.setMargins(0, dp(16), 0, dp(20));
        root.addView(tvSoal, soalParams);

        for (int i = 0; i < 4; i++) {
            final int idx = i;
            Button btn = new Button(this);
            btn.setTextSize(16f);
            btn.setAllCaps(false);
            btn.setTextColor(Color.WHITE);
            btn.setBackgroundColor(Color.parseColor("#2563EB"));
            btn.setPadding(dp(14), dp(14), dp(14), dp(14));

            LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            btnParams.setMargins(0, 0, 0, dp(12));

            btn.setOnClickListener(v -> cekJawaban(idx));
            btnOpsi[i] = btn;
            root.addView(btn, btnParams);
        }

        tvFeedback = new TextView(this);
        tvFeedback.setTextSize(18f);
        tvFeedback.setGravity(Gravity.CENTER);
        tvFeedback.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams fbParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        fbParams.setMargins(0, dp(12), 0, dp(16));
        root.addView(tvFeedback, fbParams);

        btnRestart = new Button(this);
        btnRestart.setText("Main Lagi");
        btnRestart.setAllCaps(false);
        btnRestart.setVisibility(View.GONE);
        btnRestart.setBackgroundColor(Color.parseColor("#0F172A"));
        btnRestart.setTextColor(Color.WHITE);
        btnRestart.setOnClickListener(v -> mulaiGame());
        root.addView(btnRestart);

        return root;
    }

    private void mulaiGame() {
        handler.removeCallbacksAndMessages(null);
        indexSoal = 0;
        skor = 0;
        btnRestart.setVisibility(View.GONE);
        tampilkanSoal();
    }

    private void tampilkanSoal() {
        if (indexSoal >= bankSoal.length) {
            tampilkanHasilAkhir();
            return;
        }

        sedangJawab = false;
        Soal s = bankSoal[indexSoal];

        tvStatus.setText("Soal " + (indexSoal + 1) + "/" + bankSoal.length + "   |   Skor: " + skor);
        tvSoal.setText(s.pertanyaan);
        tvFeedback.setText("");

        for (int i = 0; i < 4; i++) {
            btnOpsi[i].setEnabled(true);
            btnOpsi[i].setText(s.pilihan[i]);
            btnOpsi[i].setBackgroundColor(Color.parseColor("#2563EB"));
        }
    }

    private void cekJawaban(int pilihanUser) {
        if (sedangJawab) return;
        sedangJawab = true;

        Soal s = bankSoal[indexSoal];
        for (Button b : btnOpsi) {
            b.setEnabled(false);
        }

        if (pilihanUser == s.jawabanBenar) {
            skor += 10;
            btnOpsi[pilihanUser].setBackgroundColor(Color.parseColor("#16A34A"));
            tvFeedback.setTextColor(Color.parseColor("#16A34A"));
            tvFeedback.setText("Benar! +10");
            putarSuaraBenar();
        } else {
            btnOpsi[pilihanUser].setBackgroundColor(Color.parseColor("#DC2626"));
            btnOpsi[s.jawabanBenar].setBackgroundColor(Color.parseColor("#16A34A"));
            tvFeedback.setTextColor(Color.parseColor("#DC2626"));
            tvFeedback.setText("Salah! Jawaban: " + s.pilihan[s.jawabanBenar]);
            putarSuaraSalah();
        }

        tvStatus.setText("Soal " + (indexSoal + 1) + "/" + bankSoal.length + "   |   Skor: " + skor);

        handler.postDelayed(() -> {
            indexSoal++;
            tampilkanSoal();
        }, 1300);
    }

    private void putarSuaraBenar() {
        if (toneGenerator == null) return;
        toneGenerator.startTone(ToneGenerator.TONE_PROP_ACK, 220);
    }

    private void putarSuaraSalah() {
        if (toneGenerator == null) return;
        toneGenerator.startTone(ToneGenerator.TONE_PROP_NACK, 350);
        handler.postDelayed(() -> {
            if (toneGenerator != null) {
                toneGenerator.startTone(ToneGenerator.TONE_CDMA_LOW_ERROR, 250);
            }
        }, 180);
    }

    private void tampilkanHasilAkhir() {
        tvStatus.setText("Selesai!");
        tvSoal.setText("Skor Akhir Kamu: " + skor + " dari " + (bankSoal.length * 10));
        tvFeedback.setTextColor(Color.parseColor("#1E293B"));
        tvFeedback.setText("Tekan Main Lagi untuk mengulang.");

        for (Button b : btnOpsi) {
            b.setEnabled(false);
            b.setText("-");
            b.setBackgroundColor(Color.parseColor("#94A3B8"));
        }
        btnRestart.setVisibility(View.VISIBLE);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (toneGenerator != null) {
            toneGenerator.release();
            toneGenerator = null;
        }
        super.onDestroy();
    }
}
