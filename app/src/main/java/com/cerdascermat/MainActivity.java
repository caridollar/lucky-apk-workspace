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
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static class Question {
        final String level;
        final String text;
        final String[] options;
        final int correctIndex;

        Question(String level, String text, String[] options, int correctIndex) {
            this.level = level;
            this.text = text;
            this.options = options;
            this.correctIndex = correctIndex;
        }
    }

    private LinearLayout rootLayout;
    private TextView tvLevelInfo;
    private TextView tvScore;
    private TextView tvQuestion;
    private TextView tvFeedback;
    private Button btnSd;
    private Button btnSmp;
    private Button btnSma;
    private Button[] optionButtons = new Button[4];
    private Button btnRestart;

    private ToneGenerator toneGenerator;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private String currentLevel = "SD";
    private List<Question> activeQuestions = new ArrayList<>();
    private int currentIndex = 0;
    private int score = 0;
    private boolean answeringLocked = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            toneGenerator = new ToneGenerator(AudioManager.STREAM_MUSIC, 90);
        } catch (RuntimeException ignored) {
            toneGenerator = null;
        }

        buildUiWithoutXml();
        startLevel("SD");
    }

    private void buildUiWithoutXml() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(Color.parseColor("#F4F6FA"));

        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        rootLayout.setPadding(pad, pad, pad, pad);
        scrollView.addView(rootLayout);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("Cerdas Cermat Nusantara");
        tvTitle.setTextSize(24f);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(Color.parseColor("#111827"));
        tvTitle.setGravity(Gravity.CENTER);
        rootLayout.addView(tvTitle);

        TextView tvSubtitle = new TextView(this);
        tvSubtitle.setText("Pilih tingkat soal:");
        tvSubtitle.setTextSize(14f);
        tvSubtitle.setTextColor(Color.parseColor("#4B5563"));
        tvSubtitle.setGravity(Gravity.CENTER);
        tvSubtitle.setPadding(0, dp(8), 0, dp(6));
        rootLayout.addView(tvSubtitle);

        LinearLayout levelRow = new LinearLayout(this);
        levelRow.setOrientation(LinearLayout.HORIZONTAL);
        levelRow.setGravity(Gravity.CENTER);
        btnSd = createLevelButton("SD");
        btnSmp = createLevelButton("SMP");
        btnSma = createLevelButton("SMA");
        levelRow.addView(btnSd);
        levelRow.addView(btnSmp);
        levelRow.addView(btnSma);
        rootLayout.addView(levelRow);

        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setPadding(0, dp(16), 0, dp(10));

        tvLevelInfo = new TextView(this);
        tvLevelInfo.setTextSize(14f);
        tvLevelInfo.setTypeface(Typeface.DEFAULT_BOLD);
        tvLevelInfo.setTextColor(Color.parseColor("#1D4ED8"));
        statusRow.addView(tvLevelInfo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        tvScore = new TextView(this);
        tvScore.setTextSize(14f);
        tvScore.setTypeface(Typeface.DEFAULT_BOLD);
        tvScore.setTextColor(Color.parseColor("#047857"));
        tvScore.setGravity(Gravity.END);
        statusRow.addView(tvScore, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        rootLayout.addView(statusRow);

        tvQuestion = new TextView(this);
        tvQuestion.setTextSize(18f);
        tvQuestion.setTypeface(Typeface.DEFAULT_BOLD);
        tvQuestion.setTextColor(Color.parseColor("#111827"));
        tvQuestion.setBackgroundColor(Color.WHITE);
        tvQuestion.setPadding(dp(16), dp(18), dp(16), dp(18));
        LinearLayout.LayoutParams qParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qParams.setMargins(0, 0, 0, dp(14));
        rootLayout.addView(tvQuestion, qParams);

        for (int i = 0; i < 4; i++) {
            final int idx = i;
            Button optBtn = new Button(this);
            optBtn.setAllCaps(false);
            optBtn.setTextSize(15f);
            optBtn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            optBtn.setPadding(dp(16), dp(14), dp(16), dp(14));
            optBtn.setBackgroundColor(Color.WHITE);
            optBtn.setTextColor(Color.parseColor("#1F2937"));
            LinearLayout.LayoutParams bParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bParams.setMargins(0, 0, 0, dp(10));
            optBtn.setOnClickListener(v -> handleAnswer(idx));
            optionButtons[i] = optBtn;
            rootLayout.addView(optBtn, bParams);
        }

        tvFeedback = new TextView(this);
        tvFeedback.setTextSize(15f);
        tvFeedback.setTypeface(Typeface.DEFAULT_BOLD);
        tvFeedback.setGravity(Gravity.CENTER);
        tvFeedback.setPadding(dp(8), dp(12), dp(8), dp(12));
        rootLayout.addView(tvFeedback);

        btnRestart = new Button(this);
        btnRestart.setText("Main Lagi");
        btnRestart.setAllCaps(false);
        btnRestart.setBackgroundColor(Color.parseColor("#2563EB"));
        btnRestart.setTextColor(Color.WHITE);
        btnRestart.setVisibility(View.GONE);
        LinearLayout.LayoutParams rParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rParams.setMargins(0, dp(8), 0, 0);
        btnRestart.setOnClickListener(v -> startLevel(currentLevel));
        rootLayout.addView(btnRestart, rParams);

        setContentView(scrollView);
    }

    private Button createLevelButton(String level) {
        Button btn = new Button(this);
        btn.setText(level);
        btn.setAllCaps(false);
        btn.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMargins(dp(4), dp(4), dp(4), dp(4));
        btn.setLayoutParams(params);
        btn.setOnClickListener(v -> startLevel(level));
        return btn;
    }

    private void startLevel(String level) {
        handler.removeCallbacksAndMessages(null);
        currentLevel = level;
        score = 0;
        currentIndex = 0;
        answeringLocked = false;

        activeQuestions = getQuestionsByLevel(level);
        Collections.shuffle(activeQuestions);

        updateLevelButtonStyles();
        btnRestart.setVisibility(View.GONE);
        showQuestion();
    }

    private void updateLevelButtonStyles() {
        setLevelBtnColor(btnSd, "SD".equals(currentLevel));
        setLevelBtnColor(btnSmp, "SMP".equals(currentLevel));
        setLevelBtnColor(btnSma, "SMA".equals(currentLevel));
    }

    private void setLevelBtnColor(Button btn, boolean active) {
        btn.setBackgroundColor(Color.parseColor(active ? "#1D4ED8" : "#9CA3AF"));
    }

    private void showQuestion() {
        if (currentIndex >= activeQuestions.size()) {
            showFinishedState();
            return;
        }

        answeringLocked = false;
        Question q = activeQuestions.get(currentIndex);

        tvLevelInfo.setText("Tingkat " + currentLevel + " • Soal " + (currentIndex + 1) + "/" + activeQuestions.size());
        tvScore.setText("Skor: " + score);
        tvQuestion.setText(q.text);
        tvFeedback.setText("");

        String[] labels = {"A", "B", "C", "D"};
        for (int i = 0; i < 4; i++) {
            optionButtons[i].setEnabled(true);
            optionButtons[i].setBackgroundColor(Color.WHITE);
            optionButtons[i].setTextColor(Color.parseColor("#1F2937"));
            optionButtons[i].setText(labels[i] + ". " + q.options[i]);
        }
    }

    private void handleAnswer(int selectedIndex) {
        if (answeringLocked || currentIndex >= activeQuestions.size()) return;
        answeringLocked = true;

        Question q = activeQuestions.get(currentIndex);
        boolean isCorrect = (selectedIndex == q.correctIndex);

        for (Button b : optionButtons) {
            b.setEnabled(false);
        }

        if (isCorrect) {
            score += 20;
            optionButtons[selectedIndex].setBackgroundColor(Color.parseColor("#DCFCE7"));
            optionButtons[selectedIndex].setTextColor(Color.parseColor("#166534"));
            tvFeedback.setTextColor(Color.parseColor("#15803D"));
            tvFeedback.setText("Benar! +20 poin");
            playSound(true);
        } else {
            optionButtons[selectedIndex].setBackgroundColor(Color.parseColor("#FEE2E2"));
            optionButtons[selectedIndex].setTextColor(Color.parseColor("#991B1B"));
            optionButtons[q.correctIndex].setBackgroundColor(Color.parseColor("#DCFCE7"));
            optionButtons[q.correctIndex].setTextColor(Color.parseColor("#166534"));
            tvFeedback.setTextColor(Color.parseColor("#B91C1C"));
            tvFeedback.setText("Salah! Jawaban benar: " + q.options[q.correctIndex]);
            playSound(false);
        }

        tvScore.setText("Skor: " + score);

        handler.postDelayed(() -> {
            currentIndex++;
            showQuestion();
        }, 1400);
    }

    private void showFinishedState() {
        int maxScore = activeQuestions.size() * 20;
        tvLevelInfo.setText("Tingkat " + currentLevel + " • Selesai");
        tvQuestion.setText("Permainan selesai!\nSkor akhir kamu: " + score + " / " + maxScore);
        tvFeedback.setTextColor(Color.parseColor("#1D4ED8"));
        tvFeedback.setText("Pilih tingkat lain di atas atau tekan Main Lagi.");

        for (Button b : optionButtons) {
            b.setEnabled(false);
            b.setText("");
            b.setBackgroundColor(Color.parseColor("#E5E7EB"));
        }
        btnRestart.setVisibility(View.VISIBLE);
    }

    private void playSound(boolean correct) {
        if (toneGenerator == null) return;
        if (correct) {
            toneGenerator.startTone(ToneGenerator.TONE_PROP_ACK, 220);
        } else {
            toneGenerator.startTone(ToneGenerator.TONE_PROP_NACK, 380);
        }
    }

    private List<Question> getQuestionsByLevel(String level) {
        List<Question> bank = Arrays.asList(
                // SD
                new Question("SD", "Ibu kota provinsi Jawa Timur adalah...",
                        new String[]{"Malang", "Surabaya", "Kediri", "Madiun"}, 1),
                new Question("SD", "Hasil dari 12 x 8 adalah...",
                        new String[]{"86", "92", "96", "104"}, 2),
                new Question("SD", "Hewan pemakan tumbuhan disebut...",
                        new String[]{"Karnivora", "Omnivora", "Herbivora", "Insektivora"}, 2),
                new Question("SD", "Warna bendera negara Indonesia adalah...",
                        new String[]{"Merah dan Putih", "Putih dan Merah", "Merah dan Biru", "Putih dan Hijau"}, 0),
                new Question("SD", "Planet terdekat dengan Matahari adalah...",
                        new String[]{"Venus", "Mars", "Merkurius", "Bumi"}, 2),

                // SMP
                new Question("SMP", "Rumus luas lingkaran dengan jari-jari r adalah...",
                        new String[]{"2 x pi x r", "pi x r^2", "pi x d", "1/2 x pi x r^2"}, 1),
                new Question("SMP", "Lapisan atmosfer tempat terjadinya cuaca adalah...",
                        new String[]{"Stratosfer", "Mesosfer", "Troposfer", "Termosfer"}, 2),
                new Question("SMP", "Lambang unsur kimia untuk Natrium adalah...",
                        new String[]{"Na", "K", "N", "Ne"}, 0),
                new Question("SMP", "Peristiwa Sumpah Pemuda terjadi pada tahun...",
                        new String[]{"1908", "1926", "1928", "1945"}, 2),
                new Question("SMP", "Akar dari persamaan x^2 - 9 = 0 adalah...",
                        new String[]{"x = 3 saja", "x = -3 saja", "x = 3 atau -3", "x = 9 atau -9"}, 2),

                // SMA
                new Question("SMA", "Turunan pertama dari f(x) = 3x^2 + 2x - 5 adalah...",
                        new String[]{"6x + 2", "3x + 2", "6x - 5", "9x + 2"}, 0),
                new Question("SMA", "Organel sel tempat berlangsungnya respirasi seluler adalah...",
                        new String[]{"Ribosom", "Lisosom", "Mitokondria", "Aparatus Golgi"}, 2),
                new Question("SMA", "Hukum II Newton dirumuskan sebagai...",
                        new String[]{"F = m / a", "F = m x a", "W = F x s", "p = m x v"}, 1),
                new Question("SMA", "Perjanjian Renville ditandatangani pada tahun...",
                        new String[]{"1946", "1947", "1948", "1949"}, 2),
                new Question("SMA", "Nilai dari log_2(32) adalah...",
                        new String[]{"4", "5", "6", "8"}, 1)
        );

        List<Question> filtered = new ArrayList<>();
        for (Question q : bank) {
            if (q.level.equals(level)) {
                filtered.add(q);
            }
        }
        return filtered;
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
