package com.cerdascermat;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private final String[][] bankSoal = {
        {"Ibukota provinsi Jawa Timur adalah?", "surabaya"},
        {"Berapa hasil dari 12 x 8?", "96"},
        {"Planet terdekat dengan Matahari adalah?", "merkurius"},
        {"Siapa penemu bola lampu pijar yang paling dikenal?", "thomas edison"},
        {"Bahasa resmi negara Jepang adalah?", "bahasa jepang"},
        {"Unsur kimia dengan simbol O adalah?", "oksigen"}
    };

    private int indeksSoal = 0;
    private int skor = 0;
    private boolean gameSelesai = false;

    private TextView tvStatus;
    private TextView tvSoal;
    private TextView tvFeedback;
    private EditText etJawaban;
    private Button btnKirim;
    private Button btnLewati;
    private Button btnUlang;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(Color.parseColor("#F4F6F9"));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 64, 48, 64);
        root.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView tvJudul = new TextView(this);
        tvJudul.setText("CERDAS CERMAT TEKS");
        tvJudul.setTextSize(24f);
        tvJudul.setTypeface(null, Typeface.BOLD);
        tvJudul.setTextColor(Color.parseColor("#1E293B"));
        tvJudul.setGravity(Gravity.CENTER);
        root.addView(tvJudul, marginParams(0, 0, 0, 24));

        tvStatus = new TextView(this);
        tvStatus.setTextSize(15f);
        tvStatus.setTextColor(Color.parseColor("#475569"));
        tvStatus.setGravity(Gravity.CENTER);
        root.addView(tvStatus, marginParams(0, 0, 0, 24));

        tvSoal = new TextView(this);
        tvSoal.setTextSize(19f);
        tvSoal.setTypeface(null, Typeface.BOLD);
        tvSoal.setTextColor(Color.parseColor("#0F172A"));
        tvSoal.setBackgroundColor(Color.WHITE);
        tvSoal.setPadding(36, 36, 36, 36);
        tvSoal.setGravity(Gravity.CENTER);
        root.addView(tvSoal, marginParams(0, 0, 0, 24));

        etJawaban = new EditText(this);
        etJawaban.setHint("Ketik jawabanmu di sini...");
        etJawaban.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        etJawaban.setBackgroundColor(Color.WHITE);
        etJawaban.setTextColor(Color.parseColor("#0F172A"));
        etJawaban.setPadding(32, 28, 32, 28);
        etJawaban.setTextSize(16f);
        root.addView(etJawaban, marginParams(0, 0, 0, 20));

        LinearLayout rowTombol = new LinearLayout(this);
        rowTombol.setOrientation(LinearLayout.HORIZONTAL);
        rowTombol.setGravity(Gravity.CENTER);

        btnKirim = buatTombol("Kirim Jawaban", "#2563EB");
        LinearLayout.LayoutParams paramsKirim = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        paramsKirim.setMarginEnd(12);
        rowTombol.addView(btnKirim, paramsKirim);

        btnLewati = buatTombol("Lewati", "#64748B");
        LinearLayout.LayoutParams paramsLewati = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        paramsLewati.setMarginStart(12);
        rowTombol.addView(btnLewati, paramsLewati);

        root.addView(rowTombol, marginParams(0, 0, 0, 24));

        tvFeedback = new TextView(this);
        tvFeedback.setTextSize(15f);
        tvFeedback.setGravity(Gravity.CENTER);
        tvFeedback.setPadding(24, 16, 24, 16);
        root.addView(tvFeedback, marginParams(0, 0, 0, 24));

        btnUlang = buatTombol("Main Lagi", "#16A34A");
        btnUlang.setVisibility(View.GONE);
        root.addView(btnUlang, marginParams(0, 8, 0, 0));

        scrollView.addView(root);
        setContentView(scrollView);

        btnKirim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cekJawaban();
            }
        });

        btnLewati.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (gameSelesai) return;
                String jawabanBenar = bankSoal[indeksSoal][1];
                tvFeedback.setTextColor(Color.parseColor("#D97706"));
                tvFeedback.setText("Dilewati. Jawaban: " + jawabanBenar);
                indeksSoal++;
                tampilkanSoal();
            }
        });

        btnUlang.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mulaiUlang();
            }
        });

        tampilkanSoal();
    }

    private void cekJawaban() {
        if (gameSelesai) return;

        String input = etJawaban.getText().toString().trim().toLowerCase().replaceAll("\\s+", " ");
        if (input.isEmpty()) {
            Toast.makeText(this, "Jawaban tidak boleh kosong", Toast.LENGTH_SHORT).show();
            return;
        }

        String kunci = bankSoal[indeksSoal][1].toLowerCase().trim();
        if (input.equals(kunci)) {
            skor += 10;
            tvFeedback.setTextColor(Color.parseColor("#15803D"));
            tvFeedback.setText("Benar! +10 poin");
        } else {
            tvFeedback.setTextColor(Color.parseColor("#DC2626"));
            tvFeedback.setText("Kurang tepat. Jawaban: " + kunci);
        }

        indeksSoal++;
        tampilkanSoal();
    }

    private void tampilkanSoal() {
        etJawaban.setText("");

        if (indeksSoal >= bankSoal.length) {
            gameSelesai = true;
            tvStatus.setText("Selesai • Skor Akhir: " + skor + " / " + (bankSoal.length * 10));
            tvSoal.setText("Permainan selesai! Terima kasih sudah bermain.");
            etJawaban.setEnabled(false);
            btnKirim.setEnabled(false);
            btnLewati.setEnabled(false);
            btnUlang.setVisibility(View.VISIBLE);
            return;
        }

        tvStatus.setText("Soal " + (indeksSoal + 1) + " dari " + bankSoal.length + "  |  Skor: " + skor);
        tvSoal.setText(bankSoal[indeksSoal][0]);
    }

    private void mulaiUlang() {
        indeksSoal = 0;
        skor = 0;
        gameSelesai = false;
        tvFeedback.setText("");
        etJawaban.setEnabled(true);
        btnKirim.setEnabled(true);
        btnLewati.setEnabled(true);
        btnUlang.setVisibility(View.GONE);
        tampilkanSoal();
    }

    private Button buatTombol(String teks, String warnaHex) {
        Button button = new Button(this);
        button.setText(teks);
        button.setTextColor(Color.WHITE);
        button.setBackgroundColor(Color.parseColor(warnaHex));
        button.setAllCaps(false);
        button.setPadding(24, 28, 24, 28);
        return button;
    }

    private LinearLayout.LayoutParams marginParams(int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(left, top, right, bottom);
        return params;
    }
}
