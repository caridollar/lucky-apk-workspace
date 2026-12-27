package com.alquran;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final String API_BASE = "https://api.alquran.cloud/v1";
    private static final String TRANSLATION_EDITION = "id.indonesian";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private MediaPlayer mediaPlayer;
    private boolean isRepeatAyah = false;
    private boolean isPlaying = false;
    private int currentSurahNumber = 1;
    private int currentAyahIndex = 0;
    private String currentQariEdition = "ar.alafasy";

    private final List<SurahItem> allSurahs = new ArrayList<>();
    private final List<SurahItem> filteredSurahs = new ArrayList<>();
    private final List<AyahItem> currentAyat = new ArrayList<>();
    private final List<String> qariLabels = new ArrayList<>();
    private final List<String> qariEditions = new ArrayList<>();
    private final Map<Integer, List<Integer>> juzToSurahs = new HashMap<>();

    private Spinner spinnerJuz;
    private Spinner spinnerQari;
    private EditText etSearchSurah;
    private ListView listViewSurah;
    private LinearLayout ayatContainer;
    private ScrollView ayatScrollView;
    private TextView tvStatus;
    private Button btnPlayPause;
    private Button btnRepeat;

    private ArrayAdapter<String> surahAdapter;
    private ArrayAdapter<String> qariAdapter;

    private static class SurahItem {
        final int number;
        final String nameLatin;
        final String nameArabic;
        final int ayahCount;

        SurahItem(int number, String nameLatin, String nameArabic, int ayahCount) {
            this.number = number;
            this.nameLatin = nameLatin;
            this.nameArabic = nameArabic;
            this.ayahCount = ayahCount;
        }

        @Override
        public String toString() {
            return number + ". " + nameLatin + " (" + ayahCount + " ayat) - " + nameArabic;
        }
    }

    private static class AyahItem {
        final int numberInSurah;
        final String arabic;
        final String translation;
        final String audioUrl;

        AyahItem(int numberInSurah, String arabic, String translation, String audioUrl) {
            this.numberInSurah = numberInSurah;
            this.arabic = arabic;
            this.translation = translation;
            this.audioUrl = audioUrl;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F5F7F6"));
        root.setPadding(24, 24, 24, 24);

        TextView title = new TextView(this);
        title.setText("Al-Qur'an Digital (30 Juz & Murottal)");
        title.setTextSize(20f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.parseColor("#0F5132"));
        root.addView(title);

        // Baris Juz & Qari
        LinearLayout pickerRow = new LinearLayout(this);
        pickerRow.setOrientation(LinearLayout.HORIZONTAL);
        pickerRow.setPadding(0, 12, 0, 12);

        spinnerJuz = new Spinner(this);
        List<String> juzList = new ArrayList<>();
        juzList.add("Semua Juz");
        for (int i = 1; i <= 30; i++) {
            juzList.add("Juz " + i);
        }
        ArrayAdapter<String> juzAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, juzList);
        spinnerJuz.setAdapter(juzAdapter);
        LinearLayout.LayoutParams juzParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        pickerRow.addView(spinnerJuz, juzParams);

        spinnerQari = new Spinner(this);
        qariLabels.add("Mishary Alafasy (Default)");
        qariEditions.add("ar.alafasy");
        qariAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, qariLabels);
        spinnerQari.setAdapter(qariAdapter);
        LinearLayout.LayoutParams qariParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f);
        qariParams.setMarginStart(12);
        pickerRow.addView(spinnerQari, qariParams);
        root.addView(pickerRow);

        // Pencarian Surah
        etSearchSurah = new EditText(this);
        etSearchSurah.setHint("Cari surah (nama latin atau nomor)...");
        etSearchSurah.setBackgroundColor(Color.WHITE);
        etSearchSurah.setPadding(20, 16, 20, 16);
        root.addView(etSearchSurah);

        // Daftar Surah (ringkas di atas)
        listViewSurah = new ListView(this);
        listViewSurah.setBackgroundColor(Color.WHITE);
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 280);
        listParams.setMargins(0, 12, 0, 12);
        surahAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>());
        listViewSurah.setAdapter(surahAdapter);
        root.addView(listViewSurah, listParams);

        // Kontrol Audio + Ulangi Ayat
        LinearLayout controlRow = new LinearLayout(this);
        controlRow.setOrientation(LinearLayout.HORIZONTAL);
        controlRow.setGravity(Gravity.CENTER_VERTICAL);

        btnPlayPause = new Button(this);
        btnPlayPause.setText("Putar");
        controlRow.addView(btnPlayPause);

        btnRepeat = new Button(this);
        btnRepeat.setText("Ulangi: OFF");
        LinearLayout.LayoutParams repeatParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        repeatParams.setMarginStart(12);
        controlRow.addView(btnRepeat, repeatParams);

        tvStatus = new TextView(this);
        tvStatus.setText("Memuat data...");
        tvStatus.setTextSize(12f);
        tvStatus.setPadding(16, 0, 0, 0);
        controlRow.addView(tvStatus);
        root.addView(controlRow);

        // Area Ayat & Terjemahan
        ayatScrollView = new ScrollView(this);
        ayatContainer = new LinearLayout(this);
        ayatContainer.setOrientation(LinearLayout.VERTICAL);
        ayatContainer.setPadding(0, 12, 0, 24);
        ayatScrollView.addView(ayatContainer);
        root.addView(ayatScrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);

        setupListeners();
        loadSurahList();
        loadQariEditions();
        loadSurahDetail(currentSurahNumber, 0, false);
    }

    private void setupListeners() {
        etSearchSurah.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterSurahs();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        spinnerJuz.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                filterSurahs();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        spinnerQari.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < qariEditions.size()) {
                    currentQariEdition = qariEditions.get(position);
                    loadSurahDetail(currentSurahNumber, currentAyahIndex, isPlaying);
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        listViewSurah.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < filteredSurahs.size()) {
                SurahItem selected = filteredSurahs.get(position);
                currentSurahNumber = selected.number;
                loadSurahDetail(currentSurahNumber, 0, true);
            }
        });

        btnPlayPause.setOnClickListener(v -> {
            if (currentAyat.isEmpty()) return;
            if (isPlaying) {
                stopAudio();
            } else {
                playAyahAt(currentAyahIndex);
            }
        });

        btnRepeat.setOnClickListener(v -> {
            isRepeatAyah = !isRepeatAyah;
            btnRepeat.setText(isRepeatAyah ? "Ulangi: ON" : "Ulangi: OFF");
        });
    }

    private void loadSurahList() {
        executor.execute(() -> {
            try {
                String json = httpGet(API_BASE + "/surah");
                JSONArray data = new JSONObject(json).getJSONArray("data");
                allSurahs.clear();
                for (int i = 0; i < data.length(); i++) {
                    JSONObject obj = data.getJSONObject(i);
                    allSurahs.add(new SurahItem(
                            obj.getInt("number"),
                            obj.optString("englishName", "Surah"),
                            obj.optString("name", ""),
                            obj.getInt("numberOfAyahs")
                    ));
                }

                // Pemetaan Juz 1-30 via endpoint juz
                juzToSurahs.clear();
                for (int j = 1; j <= 30; j++) {
                    String juzJson = httpGet(API_BASE + "/juz/" + j + "/quran-uthmani");
                    JSONArray ayahs = new JSONObject(juzJson).getJSONObject("data").getJSONArray("ayahs");
                    List<Integer> surahNums = new ArrayList<>();
                    for (int k = 0; k < ayahs.length(); k++) {
                        int sNum = ayahs.getJSONObject(k).getJSONObject("surah").getInt("number");
                        if (!surahNums.contains(sNum)) surahNums.add(sNum);
                    }
                    juzToSurahs.put(j, surahNums);
                }

                mainHandler.post(this::filterSurahs);
            } catch (Exception e) {
                mainHandler.post(() -> showError("Gagal memuat daftar surah: " + e.getMessage()));
            }
        });
    }

    private void loadQariEditions() {
        executor.execute(() -> {
            try {
                String json = httpGet(API_BASE + "/edition/format/audio");
                JSONArray data = new JSONObject(json).getJSONArray("data");
                List<String> labels = new ArrayList<>();
                List<String> editions = new ArrayList<>();

                for (int i = 0; i < data.length(); i++) {
                    JSONObject obj = data.getJSONObject(i);
                    String id = obj.optString("identifier", "");
                    String name = obj.optString("englishName", id);
                    String lang = obj.optString("language", "");
                    if (!id.isEmpty()) {
                        labels.add(name + " (" + lang + ")");
                        editions.add(id);
                    }
                }

                if (!editions.isEmpty()) {
                    mainHandler.post(() -> {
                        qariLabels.clear();
                        qariEditions.clear();
                        qariLabels.addAll(labels);
                        qariEditions.addAll(editions);
                        qariAdapter.notifyDataSetChanged();
                        int idx = qariEditions.indexOf(currentQariEdition);
                        if (idx >= 0) spinnerQari.setSelection(idx, false);
                    });
                }
            } catch (Exception ignored) {
                // Tetap gunakan fallback ar.alafasy
            }
        });
    }

    private void filterSurahs() {
        String query = etSearchSurah.getText().toString().trim().toLowerCase();
        int juzPos = spinnerJuz.getSelectedItemPosition();
        List<Integer> allowedInJuz = (juzPos > 0) ? juzToSurahs.get(juzPos) : null;

        filteredSurahs.clear();
        List<String> display = new ArrayList<>();
        for (SurahItem item : allSurahs) {
            boolean matchJuz = (allowedInJuz == null) || allowedInJuz.contains(item.number);
            boolean matchQuery = query.isEmpty()
                    || item.nameLatin.toLowerCase().contains(query)
                    || String.valueOf(item.number).equals(query);
            if (matchJuz && matchQuery) {
                filteredSurahs.add(item);
                display.add(item.toString());
            }
        }
        surahAdapter.clear();
        surahAdapter.addAll(display);
        surahAdapter.notifyDataSetChanged();
    }

    private void loadSurahDetail(int surahNumber, int startIndex, boolean autoPlay) {
        mainHandler.post(() -> tvStatus.setText("Memuat Surah " + surahNumber + "..."));
        executor.execute(() -> {
            try {
                String url = API_BASE + "/surah/" + surahNumber + "/editions/quran-uthmani,"
                        + TRANSLATION_EDITION + "," + currentQariEdition;
                JSONArray editions = new JSONObject(httpGet(url)).getJSONArray("data");

                JSONArray arabicAyahs = editions.getJSONObject(0).getJSONArray("ayahs");
                JSONArray transAyahs = editions.getJSONObject(1).getJSONArray("ayahs");
                JSONArray audioAyahs = editions.getJSONObject(2).getJSONArray("ayahs");

                List<AyahItem> loaded = new ArrayList<>();
                for (int i = 0; i < arabicAyahs.length(); i++) {
                    JSONObject arObj = arabicAyahs.getJSONObject(i);
                    JSONObject trObj = transAyahs.getJSONObject(i);
                    JSONObject auObj = audioAyahs.getJSONObject(i);

                    String audioUrl = auObj.optString("audio", "");
                    if (audioUrl.isEmpty() && auObj.has("audioSecondary")) {
                        JSONArray sec = auObj.getJSONArray("audioSecondary");
                        if (sec.length() > 0) audioUrl = sec.optString(0, "");
                    }

                    loaded.add(new AyahItem(
                            arObj.getInt("numberInSurah"),
                            arObj.optString("text", ""),
                            trObj.optString("text", ""),
                            audioUrl
                    ));
                }

                String surahTitle = editions.getJSONObject(0).optString("englishName", "Surah " + surahNumber);

                mainHandler.post(() -> {
                    currentAyat.clear();
                    currentAyat.addAll(loaded);
                    renderAyat(surahTitle);
                    tvStatus.setText(surahTitle + " (" + currentQariEdition + ")");
                    if (autoPlay && !currentAyat.isEmpty()) {
                        playAyahAt(Math.min(startIndex, currentAyat.size() - 1));
                    }
                });
            } catch (Exception e) {
                mainHandler.post(() -> showError("Gagal memuat ayat/audio: " + e.getMessage()));
            }
        });
    }

    private void renderAyat(String surahTitle) {
        ayatContainer.removeAllViews();

        TextView header = new TextView(this);
        header.setText(surahTitle);
        header.setTextSize(18f);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setTextColor(Color.parseColor("#0F5132"));
        header.setPadding(0, 0, 0, 12);
        ayatContainer.addView(header);

        for (int i = 0; i < currentAyat.size(); i++) {
            final int index = i;
            AyahItem item = currentAyat.get(i);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundColor(Color.WHITE);
            card.setPadding(20, 16, 20, 16);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.setMargins(0, 0, 0, 12);

            TextView tvArabic = new TextView(this);
            tvArabic.setText(item.arabic + " ﴿" + item.numberInSurah + "﴾");
            tvArabic.setTextSize(22f);
            tvArabic.setTextDirection(View.TEXT_DIRECTION_RTL);
            tvArabic.setTextColor(Color.BLACK);
            card.addView(tvArabic);

            TextView tvTrans = new TextView(this);
            tvTrans.setText(item.numberInSurah + ". " + item.translation);
            tvTrans.setTextSize(14f);
            tvTrans.setTextColor(Color.parseColor("#333333"));
            tvTrans.setPadding(0, 8, 0, 8);
            card.addView(tvTrans);

            Button btnPlayAyah = new Button(this);
            btnPlayAyah.setText("Putar Ayat " + item.numberInSurah);
            btnPlayAyah.setOnClickListener(v -> playAyahAt(index));
            card.addView(btnPlayAyah);

            ayatContainer.addView(card, params);
        }
    }

    private void playAyahAt(int index) {
        if (index < 0 || index >= currentAyat.size()) return;
        currentAyahIndex = index;
        AyahItem item = currentAyat.get(index);
        if (item.audioUrl == null || item.audioUrl.isEmpty()) {
            Toast.makeText(this, "Audio ayat tidak tersedia untuk qari ini", Toast.LENGTH_SHORT).show();
            return;
        }

        releasePlayer();
        try {
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build());
            mediaPlayer.setDataSource(item.audioUrl);
            mediaPlayer.setOnPreparedListener(mp -> {
                mp.start();
                isPlaying = true;
                btnPlayPause.setText("Stop");
                tvStatus.setText("Memutar Surah " + currentSurahNumber + " Ayat " + item.numberInSurah);
            });
            mediaPlayer.setOnCompletionListener(mp -> {
                if (isRepeatAyah) {
                    playAyahAt(currentAyahIndex);
                } else if (currentAyahIndex + 1 < currentAyat.size()) {
                    playAyahAt(currentAyahIndex + 1);
                } else {
                    stopAudio();
                }
            });
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                stopAudio();
                return true;
            });
            mediaPlayer.prepareAsync();
        } catch (Exception e) {
            showError("Error audio: " + e.getMessage());
        }
    }

    private void stopAudio() {
        releasePlayer();
        isPlaying = false;
        btnPlayPause.setText("Putar");
    }

    private void releasePlayer() {
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) mediaPlayer.stop();
                mediaPlayer.release();
            } catch (Exception ignored) {}
            mediaPlayer = null;
        }
    }

    private String httpGet(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }

    private void showError(String msg) {
        new AlertDialog.Builder(this)
                .setTitle("Informasi")
                .setMessage(msg)
                .setPositiveButton("OK", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        releasePlayer();
        executor.shutdownNow();
    }
}
