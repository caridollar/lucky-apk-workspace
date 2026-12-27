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
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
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
    private boolean isDownloadingSurah = false;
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
    private Button btnDownloadSurah;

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
        title.setText("Al-Qur'an Digital (Offline Audio & 30 Juz)");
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

        // Daftar Surah
        listViewSurah = new ListView(this);
        listViewSurah.setBackgroundColor(Color.WHITE);
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 240);
        listParams.setMargins(0, 12, 0, 12);
        surahAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>());
        listViewSurah.setAdapter(surahAdapter);
        root.addView(listViewSurah, listParams);

        // Kontrol Audio + Ulangi + Unduh Surah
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
        repeatParams.setMarginStart(8);
        controlRow.addView(btnRepeat, repeatParams);

        btnDownloadSurah = new Button(this);
        btnDownloadSurah.setText("Unduh Surah");
        LinearLayout.LayoutParams dlParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlParams.setMarginStart(8);
        controlRow.addView(btnDownloadSurah, dlParams);
        root.addView(controlRow);

        tvStatus = new TextView(this);
        tvStatus.setText("Memuat data...");
        tvStatus.setTextSize(12f);
        tvStatus.setPadding(0, 8, 0, 4);
        root.addView(tvStatus);

        // Area Ayat & Terjemahan
        ayatScrollView = new ScrollView(this);
        ayatContainer = new LinearLayout(this);
        ayatContainer.setOrientation(LinearLayout.VERTICAL);
        ayatContainer.setPadding(0, 8, 0, 24);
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

        btnDownloadSurah.setOnClickListener(v -> downloadCurrentSurahAudio());
    }

    private File getCacheDirRoot() {
        File dir = new File(getFilesDir(), "quran_offline");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private File getSurahCacheFile(int surahNumber, String qariEdition) {
        return new File(getCacheDirRoot(), "surah_" + surahNumber + "_" + sanitize(qariEdition) + ".json");
    }

    private File getAudioCacheFile(String qariEdition, int surahNumber, int ayahNumberInSurah) {
        File qariDir = new File(getCacheDirRoot(), "audio/" + sanitize(qariEdition));
        if (!qariDir.exists()) qariDir.mkdirs();
        return new File(qariDir, surahNumber + "_" + ayahNumberInSurah + ".mp3");
    }

    private String sanitize(String input) {
        return input.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private void loadSurahList() {
        executor.execute(() -> {
            File surahCache = new File(getCacheDirRoot(), "surahs.json");
            File juzCache = new File(getCacheDirRoot(), "juz_map.json");
            try {
                String json = httpGet(API_BASE + "/surah");
                writeFile(surahCache, json);
                parseAndSetSurahs(json);

                StringBuilder juzBuilder = new StringBuilder("{");
                juzToSurahs.clear();
                for (int j = 1; j <= 30; j++) {
                    String juzJson = httpGet(API_BASE + "/juz/" + j + "/quran-uthmani");
                    JSONArray ayahs = new JSONObject(juzJson).getJSONObject("data").getJSONArray("ayahs");
                    List<Integer> surahNums = new ArrayList<>();
                    JSONArray arr = new JSONArray();
                    for (int k = 0; k < ayahs.length(); k++) {
                        int sNum = ayahs.getJSONObject(k).getJSONObject("surah").getInt("number");
                        if (!surahNums.contains(sNum)) {
                            surahNums.add(sNum);
                            arr.put(sNum);
                        }
                    }
                    juzToSurahs.put(j, surahNums);
                    if (j > 1) juzBuilder.append(",");
                    juzBuilder.append("\"").append(j).append("\":").append(arr);
                }
                juzBuilder.append("}");
                writeFile(juzCache, juzBuilder.toString());

                mainHandler.post(this::filterSurahs);
            } catch (Exception e) {
                if (surahCache.exists()) {
                    try {
                        parseAndSetSurahs(readFile(surahCache));
                        if (juzCache.exists()) {
                            JSONObject jObj = new JSONObject(readFile(juzCache));
                            juzToSurahs.clear();
                            for (int j = 1; j <= 30; j++) {
                                JSONArray arr = jObj.optJSONArray(String.valueOf(j));
                                if (arr != null) {
                                    List<Integer> list = new ArrayList<>();
                                    for (int k = 0; k < arr.length(); k++) list.add(arr.getInt(k));
                                    juzToSurahs.put(j, list);
                                }
                            }
                        }
                        mainHandler.post(() -> {
                            filterSurahs();
                            tvStatus.setText("Mode Offline: daftar surah dari cache");
                        });
                        return;
                    } catch (Exception ignored) {}
                }
                mainHandler.post(() -> showError("Gagal memuat daftar surah (dan belum ada cache offline)."));
            }
        });
    }

    private void parseAndSetSurahs(String json) throws Exception {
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
    }

    private void loadQariEditions() {
        executor.execute(() -> {
            File qariCache = new File(getCacheDirRoot(), "qari_editions.json");
            try {
                String json = httpGet(API_BASE + "/edition/format/audio");
                writeFile(qariCache, json);
                applyQariJson(json);
            } catch (Exception ignored) {
                if (qariCache.exists()) {
                    try {
                        applyQariJson(readFile(qariCache));
                    } catch (Exception ignored2) {}
                }
            }
        });
    }

    private void applyQariJson(String json) throws Exception {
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
            File cacheFile = getSurahCacheFile(surahNumber, currentQariEdition);
            try {
                String url = API_BASE + "/surah/" + surahNumber + "/editions/quran-uthmani,"
                        + TRANSLATION_EDITION + "," + currentQariEdition;
                String json = httpGet(url);
                writeFile(cacheFile, json);
                renderSurahFromJson(surahNumber, json, startIndex, autoPlay, false);
            } catch (Exception e) {
                if (cacheFile.exists()) {
                    try {
                        renderSurahFromJson(surahNumber, readFile(cacheFile), startIndex, autoPlay, true);
                        return;
                    } catch (Exception ignored) {}
                }
                mainHandler.post(() -> showError("Gagal memuat ayat/audio (tidak ada cache offline)."));
            }
        });
    }

    private void renderSurahFromJson(int surahNumber, String json, int startIndex, boolean autoPlay, boolean fromCache) throws Exception {
        JSONArray editions = new JSONObject(json).getJSONArray("data");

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
            tvStatus.setText(surahTitle + (fromCache ? " [Offline Cache]" : " [Online]"));
            if (autoPlay && !currentAyat.isEmpty()) {
                playAyahAt(Math.min(startIndex, currentAyat.size() - 1));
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
            boolean hasLocalAudio = isAudioCached(currentQariEdition, currentSurahNumber, item.numberInSurah);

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
            btnPlayAyah.setText((hasLocalAudio ? "[Offline] " : "") + "Putar Ayat " + item.numberInSurah);
            btnPlayAyah.setOnClickListener(v -> playAyahAt(index));
            card.addView(btnPlayAyah);

            ayatContainer.addView(card, params);
        }
    }

    private boolean isAudioCached(String qariEdition, int surahNumber, int ayahNumber) {
        File f = getAudioCacheFile(qariEdition, surahNumber, ayahNumber);
        return f.exists() && f.length() > 0;
    }

    private void downloadCurrentSurahAudio() {
        if (currentAyat.isEmpty() || isDownloadingSurah) return;
        isDownloadingSurah = true;
        final List<AyahItem> snapshot = new ArrayList<>(currentAyat);
        final int surahNo = currentSurahNumber;
        final String qari = currentQariEdition;

        executor.execute(() -> {
            int ok = 0;
            for (int i = 0; i < snapshot.size(); i++) {
                AyahItem item = snapshot.get(i);
                final int progress = i + 1;
                mainHandler.post(() -> tvStatus.setText("Mengunduh audio " + progress + "/" + snapshot.size() + "..."));
                if (isAudioCached(qari, surahNo, item.numberInSurah)) {
                    ok++;
                    continue;
                }
                if (item.audioUrl != null && !item.audioUrl.isEmpty()) {
                    try {
                        downloadToFile(item.audioUrl, getAudioCacheFile(qari, surahNo, item.numberInSurah));
                        ok++;
                    } catch (Exception ignored) {}
                }
            }
            final int totalOk = ok;
            mainHandler.post(() -> {
                isDownloadingSurah = false;
                tvStatus.setText("Selesai unduh: " + totalOk + "/" + snapshot.size() + " ayat tersimpan offline.");
                if (surahNo == currentSurahNumber && qari.equals(currentQariEdition)) {
                    renderAyat("Surah " + surahNo);
                }
            });
        });
    }

    private void playAyahAt(int index) {
        if (index < 0 || index >= currentAyat.size()) return;
        currentAyahIndex = index;
        AyahItem item = currentAyat.get(index);
        File localAudio = getAudioCacheFile(currentQariEdition, currentSurahNumber, item.numberInSurah);

        if (localAudio.exists() && localAudio.length() > 0) {
            startMediaPlayer(localAudio.getAbsolutePath(), true);
            return;
        }

        if (item.audioUrl == null || item.audioUrl.isEmpty()) {
            Toast.makeText(this, "Audio tidak tersedia offline maupun online", Toast.LENGTH_SHORT).show();
            return;
        }

        // Unduh otomatis ke cache lalu putar dari file lokal agar siap offline berikutnya
        tvStatus.setText("Mengunduh & memutar Ayat " + item.numberInSurah + "...");
        executor.execute(() -> {
            try {
                downloadToFile(item.audioUrl, localAudio);
                mainHandler.post(() -> startMediaPlayer(localAudio.getAbsolutePath(), true));
            } catch (Exception e) {
                mainHandler.post(() -> {
                    Toast.makeText(this, "Offline: audio ayat ini belum diunduh", Toast.LENGTH_SHORT).show();
                    stopAudio();
                });
            }
        });
    }

    private void startMediaPlayer(String sourcePath, boolean isLocalFile) {
        releasePlayer();
        try {
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build());
            mediaPlayer.setDataSource(sourcePath);
            mediaPlayer.setOnPreparedListener(mp -> {
                mp.start();
                isPlaying = true;
                btnPlayPause.setText("Stop");
                int ayahNum = currentAyat.get(currentAyahIndex).numberInSurah;
                tvStatus.setText((isLocalFile ? "[Offline] " : "") + "Surah " + currentSurahNumber + " Ayat " + ayahNum);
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

    private void downloadToFile(String urlStr, File dest) throws Exception {
        File temp = new File(dest.getParentFile(), dest.getName() + ".part");
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(25000);
        try (InputStream in = conn.getInputStream(); FileOutputStream out = new FileOutputStream(temp)) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) != -1) out.write(buf, 0, len);
            out.flush();
        } finally {
            conn.disconnect();
        }
        if (dest.exists() && !dest.delete()) {
            // abaikan jika gagal hapus sebelum rename
        }
        if (!temp.renameTo(dest)) {
            throw new Exception("Gagal menyimpan file audio");
        }
    }

    private void writeFile(File file, String content) throws Exception {
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }

    private String readFile(File file) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
        }
        return sb.toString();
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
