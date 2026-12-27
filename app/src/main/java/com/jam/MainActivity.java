package com.jam;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.Gravity;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "jam_bicara_prefs";
    private static final String ACTION_ALARM_TICK = "com.example.jambicara.ACTION_ALARM_TICK";
    private static final String SUARA_AWAL = "/storage/emulated/0/解说/Plugin/Suara/1";

    private static final String C_BIRU = "#1565C0";
    private static final String C_HIJAU = "#2E7D32";
    private static final String C_MERAH = "#C62828";
    private static final String C_ABU = "#546E7A";

    private static final String[] SAT = {
            "nol", "satu", "dua", "tiga", "empat", "lima", "enam", "tujuh", "delapan", "sembilan"
    };

    private static final class StreamInfo {
        final String nama;
        final int streamId;
        final int usage;

        StreamInfo(String nama, int streamId, int usage) {
            this.nama = nama;
            this.streamId = streamId;
            this.usage = usage;
        }
    }

    private static final StreamInfo[] STREAMS = {
            new StreamInfo("Media", AudioManager.STREAM_MUSIC, AudioAttributes.USAGE_MEDIA),
            new StreamInfo("Nada Dering", AudioManager.STREAM_RING, AudioAttributes.USAGE_NOTIFICATION_RINGTONE),
            new StreamInfo("Notifikasi", AudioManager.STREAM_NOTIFICATION, AudioAttributes.USAGE_NOTIFICATION),
            new StreamInfo("Alarm", AudioManager.STREAM_ALARM, AudioAttributes.USAGE_ALARM),
            new StreamInfo("Aksesibilitas", 10, AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY),
            new StreamInfo("Sistem", AudioManager.STREAM_SYSTEM, AudioAttributes.USAGE_ASSISTANCE_SONIFICATION),
            new StreamInfo("Panggilan Suara", AudioManager.STREAM_VOICE_CALL, AudioAttributes.USAGE_VOICE_COMMUNICATION),
            new StreamInfo("Nada Tombol DTMF", AudioManager.STREAM_DTMF, AudioAttributes.USAGE_GAME)
    };

    private Context appCtx;
    private SharedPreferences prefs;
    private Handler mainHandler;

    // Pengaturan tersimpan
    private boolean aktif = false;
    private String enginePkg = "";
    private final Set<Integer> menitAktif = new HashSet<>();
    private final Set<Integer> jamAktif = new HashSet<>();
    private boolean pakaiPeriode = false;
    private float rate = 1.0f;
    private float pitch = 1.0f;
    private float vol = 1.0f;
    private int streamId = AudioManager.STREAM_MUSIC;

    // TTS & Audio
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private String pendingUtterance = null;
    private int ttsGen = 0;
    private long ttsStartSec = 0;
    private int ttsMode = 1; // 1 = Activity ctx, 2 = Application ctx
    private MediaPlayer bunyiPlayer = null;
    private Handler chimeGuardHandler;
    private Runnable chimeGuardRunnable;

    // Pemilik tunggal & loop
    private final String ownerId = UUID.randomUUID().toString();
    private boolean running = true;
    private int tickCount = 0;
    private String lastAnnouncedKey = "";
    private BroadcastReceiver alarmReceiver;
    private boolean receiverRegistered = false;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            if (!masihPemilik()) return;
            jagaTts();
            cekJam();
            tickCount++;
            if (tickCount % 30 == 0) {
                jadwalAlarm();
            }
            if (running) {
                mainHandler.postDelayed(this, 10_000L);
            }
        }
    };

    private AlertDialog currentDialog = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        appCtx = getApplicationContext() != null ? getApplicationContext() : this;
        prefs = appCtx.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        mainHandler = new Handler(Looper.getMainLooper());
        chimeGuardHandler = new Handler(Looper.getMainLooper());

        loadPrefs();
        System.setProperty("jambicara.owner", ownerId);

        registerAlarmReceiver();
        initTts(false);
        mainHandler.postDelayed(tickRunnable, 10_000L);
        jadwalAlarm();
        showHome();
    }

    @Override
    protected void onDestroy() {
        running = false;
        mainHandler.removeCallbacks(tickRunnable);
        cancelChimeGuard();
        releaseMediaPlayer();
        unregisterAlarmReceiver();
        closeDialog();
        shutdownTts();
        super.onDestroy();
    }

    // =====================================================================
    //  UTILITAS & TERBILANG
    // =====================================================================

    private void toast(String msg) {
        mainHandler.post(() -> Toast.makeText(appCtx, msg, Toast.LENGTH_LONG).show());
    }

    private float bulat1(float x) {
        return Math.round(x * 10f) / 10f;
    }

    private String jamStr(int h, int m) {
        return String.format(Locale.US, "%02d.%02d", h, m);
    }

    private String terbilang(int n) {
        n = Math.max(0, n);
        if (n < 10) return SAT[n];
        if (n == 10) return "sepuluh";
        if (n == 11) return "sebelas";
        if (n < 20) return SAT[n - 10] + " belas";
        int p = n / 10;
        int o = n % 10;
        String t = SAT[p] + " puluh";
        if (o > 0) t += " " + SAT[o];
        return t;
    }

    private String namaPeriode(int h) {
        if (h == 0) return "tengah malam";
        if (h <= 4) return "dini hari";
        if (h <= 9) return "pagi";
        if (h <= 14) return "siang";
        if (h <= 17) return "sore";
        if (h == 18) return "petang";
        return "malam";
    }

    private String teksJam(int h, int m, boolean denganPeriode) {
        int h12 = h % 12;
        if (h12 == 0) h12 = 12;
        StringBuilder sb = new StringBuilder("Jam ").append(terbilang(h12));
        if (denganPeriode) sb.append(" ").append(namaPeriode(h));
        if (m == 0) return sb.append(", tepat!").toString();
        return sb.append(", lewat ").append(terbilang(m)).append(" menit.").toString();
    }

    private StreamInfo cariStream(int id) {
        for (StreamInfo st : STREAMS) {
            if (st.streamId == id) return st;
        }
        return STREAMS[0];
    }

    private AudioManager getAudioManager() {
        return (AudioManager) appCtx.getSystemService(Context.AUDIO_SERVICE);
    }

    // =====================================================================
    //  PENYIMPANAN PENGATURAN
    // =====================================================================

    private void setSemuaJam() {
        jamAktif.clear();
        for (int h = 0; h <= 23; h++) jamAktif.add(h);
    }

    private void loadPrefs() {
        aktif = prefs.getBoolean("aktif", false);
        enginePkg = prefs.getString("engine", "");
        pakaiPeriode = prefs.getBoolean("periode", false);
        rate = prefs.getFloat("rate", 1.0f);
        pitch = prefs.getFloat("pitch", 1.0f);
        vol = prefs.getFloat("vol", 1.0f);
        streamId = prefs.getInt("stream", AudioManager.STREAM_MUSIC);

        menitAktif.clear();
        Set<String> savedMenit = prefs.getStringSet("menit", null);
        if (savedMenit == null) {
            menitAktif.add(0);
        } else {
            for (String s : savedMenit) {
                try {
                    menitAktif.add(Integer.parseInt(s));
                } catch (NumberFormatException ignored) {
                }
            }
        }

        jamAktif.clear();
        Set<String> savedJam = prefs.getStringSet("jam", null);
        if (savedJam == null) {
            setSemuaJam();
        } else {
            for (String s : savedJam) {
                try {
                    jamAktif.add(Integer.parseInt(s));
                } catch (NumberFormatException ignored) {
                }
            }
        }
    }

    private void savePrefs() {
        Set<String> mSet = new HashSet<>();
        for (Integer m : menitAktif) mSet.add(String.valueOf(m));
        Set<String> jSet = new HashSet<>();
        for (Integer h : jamAktif) jSet.add(String.valueOf(h));

        prefs.edit()
                .putBoolean("aktif", aktif)
                .putString("engine", enginePkg != null ? enginePkg : "")
                .putBoolean("periode", pakaiPeriode)
                .putFloat("rate", rate)
                .putFloat("pitch", pitch)
                .putFloat("vol", vol)
                .putInt("stream", streamId)
                .putStringSet("menit", mSet)
                .putStringSet("jam", jSet)
                .apply();
    }

    // =====================================================================
    //  MESIN TTS & SUARA PEMBUKA
    // =====================================================================

    private Context currentTtsContext() {
        return ttsMode == 1 ? this : appCtx;
    }

    private void terapkanSuara() {
        if (tts == null) return;
        try {
            tts.setSpeechRate(rate);
            tts.setPitch(pitch);
        } catch (Exception ignored) {
        }
    }

    private void terapkanSaluran() {
        if (tts == null) return;
        StreamInfo st = cariStream(streamId);
        try {
            AudioAttributes attr = new AudioAttributes.Builder()
                    .setUsage(st.usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build();
            tts.setAudioAttributes(attr);
        } catch (Exception ignored) {
        }
    }

    private void shutdownTts() {
        if (tts != null) {
            try {
                tts.stop();
                tts.shutdown();
            } catch (Exception ignored) {
            }
            tts = null;
        }
        ttsReady = false;
    }

    private void initTts(boolean isRetry) {
        final int myGen = ++ttsGen;
        ttsStartSec = System.currentTimeMillis() / 1000L;
        ttsReady = false;
        shutdownTts();

        TextToSpeech.OnInitListener listener = status -> {
            if (myGen != ttsGen) return;
            if (status == TextToSpeech.SUCCESS) {
                try {
                    int langRes = tts.setLanguage(new Locale("id", "ID"));
                    if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                        toast("Bahasa Indonesia belum tersedia di mesin ini. Suara memakai bahasa bawaan mesin.");
                    }
                } catch (Exception ignored) {
                }
                terapkanSuara();
                terapkanSaluran();
                ttsReady = true;
                if (pendingUtterance != null) {
                    String p = pendingUtterance;
                    pendingUtterance = null;
                    speakRaw(p, true);
                }
            } else {
                if (enginePkg != null && !enginePkg.isEmpty() && !isRetry) {
                    toast("Mesin suara pilihan gagal dimuat. Kembali ke mesin bawaan.");
                    enginePkg = "";
                    savePrefs();
                    initTts(true);
                } else {
                    toast("Mesin suara gagal dimuat. Mencoba lagi otomatis.");
                    ttsStartSec = 0L;
                }
            }
        };

        try {
            if (enginePkg != null && !enginePkg.isEmpty()) {
                tts = new TextToSpeech(currentTtsContext(), listener, enginePkg);
            } else {
                tts = new TextToSpeech(currentTtsContext(), listener);
            }
        } catch (Exception e) {
            toast("Gagal membuat mesin suara: " + e.getMessage());
        }
    }

    private void speakRaw(String text, boolean noRetry) {
        if (tts == null) return;
        Bundle params = new Bundle();
        params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, vol);
        params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, streamId);

        int res = tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "jambicara");
        if (res == TextToSpeech.ERROR && !noRetry) {
            pendingUtterance = text;
            initTts(false);
        }
    }

    private void wakeCpu() {
        try {
            PowerManager pm = (PowerManager) appCtx.getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "jambicara:wl");
                wl.acquire(40_000L);
            }
        } catch (Exception ignored) {
        }
    }

    private void cancelChimeGuard() {
        if (chimeGuardHandler != null && chimeGuardRunnable != null) {
            chimeGuardHandler.removeCallbacks(chimeGuardRunnable);
        }
    }

    private void releaseMediaPlayer() {
        cancelChimeGuard();
        if (bunyiPlayer != null) {
            try {
                bunyiPlayer.release();
            } catch (Exception ignored) {
            }
            bunyiPlayer = null;
        }
    }

    private void bunyiLalu(Runnable lanjut) {
        releaseMediaPlayer();
        final boolean[] selesai = {false};

        Runnable akhir = () -> {
            if (selesai[0]) return;
            selesai[0] = true;
            releaseMediaPlayer();
            mainHandler.post(() -> {
                try {
                    lanjut.run();
                } catch (Exception e) {
                    toast("Error: " + e.getMessage());
                }
            });
        };

        try {
            MediaPlayer mp = new MediaPlayer();
            bunyiPlayer = mp;
            mp.setDataSource(SUARA_AWAL);
            mp.setOnCompletionListener(player -> akhir.run());
            mp.setOnErrorListener((player, what, extra) -> {
                akhir.run();
                return true;
            });
            mp.prepare();
            mp.start();

            chimeGuardRunnable = akhir;
            chimeGuardHandler.postDelayed(chimeGuardRunnable, 30_000L);
        } catch (Exception e) {
            akhir.run();
        }
    }

    private void ucapkanInti(String teks, boolean isJam) {
        if (tts == null) {
            pendingUtterance = teks;
            initTts(false);
            if (!isJam) toast("Mesin suara sedang disiapkan, suara segera dibunyikan.");
            return;
        }
        if (!ttsReady) {
            pendingUtterance = teks;
            long nowSec = System.currentTimeMillis() / 1000L;
            if (nowSec - ttsStartSec > 6) {
                ttsMode = ttsMode == 1 ? 2 : 1;
                initTts(false);
            }
            if (!isJam) toast("Mesin suara sedang disiapkan, suara segera dibunyikan.");
            return;
        }
        speakRaw(teks, false);
    }

    private void ucapkan(String teks, boolean isJam, boolean pakaiPembuka) {
        if (isJam) wakeCpu();
        if (pakaiPembuka) {
            bunyiLalu(() -> ucapkanInti(teks, isJam));
        } else {
            ucapkanInti(teks, isJam);
        }
    }

    private List<TextToSpeech.EngineInfo> daftarEngine() {
        List<TextToSpeech.EngineInfo> out = new ArrayList<>();
        if (tts != null) {
            try {
                out.addAll(tts.getEngines());
            } catch (Exception ignored) {
            }
        }
        return out;
    }

    private String engineAktif() {
        if (enginePkg != null && !enginePkg.isEmpty()) return enginePkg;
        if (tts != null) {
            try {
                String def = tts.getDefaultEngine();
                if (def != null) return def;
            } catch (Exception ignored) {
            }
        }
        return "";
    }

    private String labelEngine(String pkg) {
        for (TextToSpeech.EngineInfo e : daftarEngine()) {
            if (e.name.equals(pkg)) return e.label;
        }
        return (pkg == null || pkg.isEmpty()) ? "bawaan sistem" : pkg;
    }

    // =====================================================================
    //  MESIN JAM & ALARM CADANGAN
    // =====================================================================

    private boolean masihPemilik() {
        String own = System.getProperty("jambicara.owner");
        if (own != null && !own.equals(ownerId)) {
            running = false;
            return false;
        }
        return true;
    }

    private String kunciMenit(Calendar c) {
        return c.get(Calendar.DAY_OF_YEAR) + "-" + c.get(Calendar.HOUR_OF_DAY) + "-" + c.get(Calendar.MINUTE);
    }

    private void tandaiMenitSekarang() {
        lastAnnouncedKey = kunciMenit(Calendar.getInstance());
        System.setProperty("jambicara.last", lastAnnouncedKey);
    }

    private void cekJam() {
        if (!aktif) return;
        Calendar c = Calendar.getInstance();
        int h = c.get(Calendar.HOUR_OF_DAY);
        int m = c.get(Calendar.MINUTE);
        if (m % 5 != 0) return;
        if (!menitAktif.contains(m)) return;
        if (!jamAktif.contains(h)) return;

        String key = kunciMenit(c);
        if (key.equals(lastAnnouncedKey)) return;
        lastAnnouncedKey = key;
        System.setProperty("jambicara.last", key);

        ucapkan(teksJam(h, m, pakaiPeriode), true, true);
    }

    private void jagaTts() {
        if (!aktif) return;
        long nowSec = System.currentTimeMillis() / 1000L;
        Calendar c = Calendar.getInstance();
        if (tts != null && ttsReady) {
            if (nowSec - ttsStartSec > 1800 && c.get(Calendar.MINUTE) % 5 == 2) {
                initTts(false);
            }
            return;
        }
        if (nowSec - ttsStartSec > 15) {
            ttsMode = ttsMode == 1 ? 2 : 1;
            initTts(false);
        }
    }

    private void registerAlarmReceiver() {
        if (receiverRegistered) return;
        alarmReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (!masihPemilik()) return;
                cekJam();
                jadwalAlarm();
            }
        };
        IntentFilter filter = new IntentFilter(ACTION_ALARM_TICK);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(alarmReceiver, filter, RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(alarmReceiver, filter);
        }
        receiverRegistered = true;
    }

    private void unregisterAlarmReceiver() {
        if (!receiverRegistered || alarmReceiver == null) return;
        try {
            unregisterReceiver(alarmReceiver);
        } catch (Exception ignored) {
        }
        receiverRegistered = false;
    }

    private PendingIntent alarmPendingIntent() {
        Intent it = new Intent(ACTION_ALARM_TICK).setPackage(getPackageName());
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getBroadcast(appCtx, 7701, it, flags);
    }

    private void jadwalAlarm() {
        AlarmManager am = (AlarmManager) appCtx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = alarmPendingIntent();
        am.cancel(pi);
        if (!running || !aktif || menitAktif.isEmpty() || jamAktif.isEmpty()) return;

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        cal.add(Calendar.MINUTE, 1);

        for (int k = 0; k < 1500; k++) {
            int h = cal.get(Calendar.HOUR_OF_DAY);
            int m = cal.get(Calendar.MINUTE);
            if (m % 5 == 0 && menitAktif.contains(m) && jamAktif.contains(h)) {
                long triggerAt = cal.getTimeInMillis();
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
                } else {
                    am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi);
                }
                return;
            }
            cal.add(Calendar.MINUTE, 1);
        }
    }

    // =====================================================================
    //  TAMPILAN PROGRAMATIK (TANPA XML)
    // =====================================================================

    private interface CheckedAction {
        void onChange(boolean checked);
    }

    private static final class CheckItem {
        final String label;
        final boolean checked;
        final CheckedAction action;

        CheckItem(String label, boolean checked, CheckedAction action) {
            this.label = label;
            this.checked = checked;
            this.action = action;
        }
    }

    private static final class ButtonItem {
        final String label;
        final Runnable action;
        final String hex;

        ButtonItem(String label, Runnable action, String hex) {
            this.label = label;
            this.action = action;
            this.hex = hex;
        }
    }

    private void closeDialog() {
        if (currentDialog != null) {
            try {
                currentDialog.dismiss();
            } catch (Exception ignored) {
            }
            currentDialog = null;
        }
    }

    private void gayaLatar(android.view.View view, String hex) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(hex));
        gd.setCornerRadius(28f);
        view.setBackground(gd);
    }

    private void addV(LinearLayout ll, android.view.View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(0, 10, 0, 10);
        ll.addView(v, lp);
    }

    private void showDialog(String title, String headerText, String headerHex, String body,
                            List<CheckItem> checks, List<ButtonItem> buttons) {
        closeDialog();
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(title);

        ScrollView sv = new ScrollView(this);
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setPadding(30, 20, 30, 20);

        if (headerText != null) {
            TextView hv = new TextView(this);
            hv.setText(headerText);
            hv.setTextSize(22f);
            hv.setTypeface(null, Typeface.BOLD);
            hv.setGravity(Gravity.CENTER);
            hv.setTextColor(Color.WHITE);
            hv.setPadding(20, 36, 20, 36);
            hv.setFocusable(true);
            gayaLatar(hv, headerHex != null ? headerHex : C_BIRU);
            addV(ll, hv);
        }

        TextView tv = new TextView(this);
        tv.setText(body != null ? body : "");
        tv.setTextSize(17f);
        tv.setFocusable(true);
        addV(ll, tv);

        if (checks != null) {
            for (CheckItem c : checks) {
                CheckBox cb = new CheckBox(this);
                cb.setText(c.label);
                cb.setTextSize(17f);
                cb.setChecked(c.checked);
                cb.setOnCheckedChangeListener((v, isChecked) -> c.action.onChange(isChecked));
                addV(ll, cb);
            }
        }

        if (buttons != null) {
            for (ButtonItem bd : buttons) {
                Button bt = new Button(this);
                bt.setText(bd.label);
                bt.setAllCaps(false);
                bt.setContentDescription(bd.label);
                bt.setTextSize(16f);
                bt.setTextColor(Color.WHITE);
                bt.setPadding(24, 30, 24, 30);
                gayaLatar(bt, bd.hex != null ? bd.hex : C_BIRU);
                bt.setOnClickListener(v -> bd.action.run());
                addV(ll, bt);
            }
        }

        sv.addView(ll);
        b.setView(sv);
        b.setCancelable(true);
        currentDialog = b.create();
        currentDialog.setCanceledOnTouchOutside(true);
        currentDialog.show();
    }

    // =====================================================================
    //  MENU
    // =====================================================================

    private String ringkasWaktu() {
        List<String> t = new ArrayList<>();
        if (menitAktif.contains(0)) t.add("Tepat");
        for (int m = 5; m <= 55; m += 5) {
            if (menitAktif.contains(m)) t.add("Lewat " + m + " menit");
        }
        return t.isEmpty() ? "belum ada yang dipilih" : String.join(", ", t);
    }

    private String ringkasJam() {
        int n = jamAktif.size();
        if (n == 24) return "semua jam (00 sampai 23)";
        if (n == 0) return "belum ada yang dipilih";
        return n + " jam dipilih";
    }

    private void showHome() {
        Calendar c = Calendar.getInstance();
        int h = c.get(Calendar.HOUR_OF_DAY);
        int m = c.get(Calendar.MINUTE);

        String body = "Sekarang pukul " + jamStr(h, m) + ".\n"
                + "Waktu pengumuman: " + ringkasWaktu() + ".\n"
                + "Jam pengumuman: " + ringkasJam() + ".\n"
                + "Mesin suara: " + labelEngine(engineAktif()) + ".\n"
                + "Kecepatan " + rate + ", nada " + pitch + ", volume ucapan "
                + Math.round(vol * 100f) + " persen, saluran suara " + cariStream(streamId).nama + ".\n"
                + (aktif
                ? "Jam bicara terus berbunyi walau menu ini ditutup. Untuk mematikannya, ketuk tombol hijau di bawah."
                : "Jam bicara sedang mati. Ketuk tombol merah di bawah untuk mengaktifkannya.");

        List<ButtonItem> btns = new ArrayList<>();
        btns.add(new ButtonItem(
                aktif ? "JAM BICARA AKTIF. Ketuk untuk menonaktifkan" : "JAM BICARA NONAKTIF. Ketuk untuk mengaktifkan",
                () -> {
                    aktif = !aktif;
                    savePrefs();
                    if (aktif) {
                        tandaiMenitSekarang();
                        toast("Jam bicara diaktifkan.");
                    } else {
                        pendingUtterance = null;
                        if (tts != null) {
                            try {
                                tts.stop();
                            } catch (Exception ignored) {
                            }
                        }
                        toast("Jam bicara dinonaktifkan.");
                    }
                    jadwalAlarm();
                    showHome();
                },
                aktif ? C_HIJAU : C_MERAH
        ));
        btns.add(new ButtonItem("PILIH WAKTU PENGUMUMAN", this::showWaktu, C_BIRU));
        btns.add(new ButtonItem("PILIH JAM PENGUMUMAN (00 SAMPAI 23)", this::showJam, C_BIRU));
        btns.add(new ButtonItem("PILIH MESIN SUARA (TTS)", this::showEngine, C_BIRU));
        btns.add(new ButtonItem("KECEPATAN DAN NADA SUARA", this::showSuara, C_BIRU));
        btns.add(new ButtonItem("PENGATURAN VOLUME", () -> showVolume(null), C_BIRU));
        btns.add(new ButtonItem("TES SUARA: UMUMKAN WAKTU SEKARANG", () -> {
            Calendar x = Calendar.getInstance();
            ucapkan(teksJam(x.get(Calendar.HOUR_OF_DAY), x.get(Calendar.MINUTE), pakaiPeriode), false, true);
        }, C_BIRU));
        btns.add(new ButtonItem("BANTUAN DAN TIPS", this::showBantuan, C_BIRU));
        btns.add(new ButtonItem("KEMBALI", () -> {
            closeDialog();
            if (aktif) toast("Jam bicara tetap hidup.");
        }, C_ABU));

        showDialog(
                "Jam Bicara",
                aktif ? "JAM BICARA AKTIF" : "JAM BICARA NONAKTIF",
                aktif ? C_HIJAU : C_MERAH,
                body,
                null,
                btns
        );
    }

    private void showWaktu() {
        List<CheckItem> checks = new ArrayList<>();
        checks.add(new CheckItem("TEPAT (setiap pergantian jam)", menitAktif.contains(0), c -> {
            if (c) menitAktif.add(0); else menitAktif.remove(0);
            savePrefs();
            jadwalAlarm();
        }));
        for (int m = 5; m <= 55; m += 5) {
            final int mm = m;
            checks.add(new CheckItem("Lewat " + mm + " Menit", menitAktif.contains(mm), c -> {
                if (c) menitAktif.add(mm); else menitAktif.remove(mm);
                savePrefs();
                jadwalAlarm();
            }));
        }
        checks.add(new CheckItem("Sebut dini hari, pagi, siang, sore, petang, atau malam", pakaiPeriode, c -> {
            pakaiPeriode = c;
            savePrefs();
        }));

        List<ButtonItem> btns = new ArrayList<>();
        btns.add(new ButtonItem("PILIH SEMUA", () -> {
            menitAktif.add(0);
            for (int m = 5; m <= 55; m += 5) menitAktif.add(m);
            savePrefs();
            jadwalAlarm();
            showWaktu();
        }, C_BIRU));
        btns.add(new ButtonItem("KOSONGKAN SEMUA", () -> {
            menitAktif.clear();
            savePrefs();
            jadwalAlarm();
            showWaktu();
        }, C_BIRU));
        btns.add(new ButtonItem("CONTOH SUARA: TEPAT", () -> {
            Calendar x = Calendar.getInstance();
            ucapkan(teksJam(x.get(Calendar.HOUR_OF_DAY), 0, pakaiPeriode), false, true);
        }, C_BIRU));
        btns.add(new ButtonItem("CONTOH SUARA: LEWAT 15 MENIT", () -> {
            Calendar x = Calendar.getInstance();
            ucapkan(teksJam(x.get(Calendar.HOUR_OF_DAY), 15, pakaiPeriode), false, true);
        }, C_BIRU));
        btns.add(new ButtonItem("KEMBALI", this::showHome, C_ABU));

        String body = "Centang waktu yang ingin diumumkan. Contoh: \"" + teksJam(12, 0, false)
                + "\" dan \"" + teksJam(7, 15, false) + "\".";
        showDialog("Waktu Pengumuman", null, null, body, checks, btns);
    }

    private void showJam() {
        List<CheckItem> checks = new ArrayList<>();
        for (int h = 0; h <= 23; h++) {
            final int hh = h;
            checks.add(new CheckItem(
                    String.format(Locale.US, "Jam %02d.00, %s", hh, namaPeriode(hh)),
                    jamAktif.contains(hh),
                    c -> {
                        if (c) jamAktif.add(hh); else jamAktif.remove(hh);
                        savePrefs();
                        jadwalAlarm();
                    }
            ));
        }

        List<ButtonItem> btns = new ArrayList<>();
        btns.add(new ButtonItem("PILIH SEMUA JAM (00 SAMPAI 23)", () -> {
            setSemuaJam();
            savePrefs();
            jadwalAlarm();
            showJam();
        }, C_BIRU));
        btns.add(new ButtonItem("PILIH JAM 01 SAMPAI 23 (TANPA 00)", () -> {
            setSemuaJam();
            jamAktif.remove(0);
            savePrefs();
            jadwalAlarm();
            showJam();
        }, C_BIRU));
        btns.add(new ButtonItem("KOSONGKAN SEMUA JAM", () -> {
            jamAktif.clear();
            savePrefs();
            jadwalAlarm();
            showJam();
        }, C_BIRU));
        btns.add(new ButtonItem("KEMBALI", this::showHome, C_ABU));

        showDialog("Jam Pengumuman", null, null, "Centang jam yang ingin diumumkan (00.00 - 23.00).", checks, btns);
    }

    private void showEngine() {
        List<TextToSpeech.EngineInfo> list = daftarEngine();
        String cur = engineAktif();
        String body = "Mesin dipakai: " + labelEngine(cur) + ". Jumlah mesin terpasang: " + list.size() + ".";

        List<ButtonItem> btns = new ArrayList<>();
        for (TextToSpeech.EngineInfo e : list) {
            boolean pakai = e.name.equals(cur);
            btns.add(new ButtonItem(
                    (pakai ? "[DIPAKAI] " : "Pilih ") + e.label + " (" + e.name + ")",
                    () -> {
                        if (pakai) {
                            toast("Mesin ini sudah dipakai.");
                            return;
                        }
                        enginePkg = e.name;
                        savePrefs();
                        initTts(false);
                        toast("Memuat mesin " + e.label + ".");
                        showEngine();
                    },
                    pakai ? C_HIJAU : C_BIRU
            ));
        }
        btns.add(new ButtonItem("PAKAI MESIN BAWAAN SISTEM", () -> {
            enginePkg = "";
            savePrefs();
            initTts(false);
            toast("Memakai mesin bawaan sistem.");
            showEngine();
        }, C_BIRU));
        btns.add(new ButtonItem("TES SUARA MESIN INI", () ->
                ucapkan("Ini tes suara dari mesin " + labelEngine(engineAktif()) + ".", false, false), C_BIRU));
        btns.add(new ButtonItem("BUKA PENGATURAN TTS SISTEM", () -> {
            try {
                Intent it = new Intent("com.android.settings.TTS_SETTINGS");
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(it);
            } catch (Exception e) {
                toast("Pengaturan TTS sistem tidak bisa dibuka.");
            }
        }, C_BIRU));
        btns.add(new ButtonItem("KEMBALI", this::showHome, C_ABU));

        showDialog("Pilih Mesin Suara", null, null, body, null, btns);
    }

    private void showSuara() {
        String body = "Kecepatan sekarang " + rate + " (0.3 - 3.0). Nada sekarang " + pitch + " (0.5 - 2.0).";
        List<ButtonItem> btns = new ArrayList<>();
        btns.add(new ButtonItem("KECEPATAN LEBIH LAMBAT (-0.1)", () -> updateRate(rate - 0.1f), C_BIRU));
        btns.add(new ButtonItem("KECEPATAN LEBIH CEPAT (+0.1)", () -> updateRate(rate + 0.1f), C_BIRU));
        btns.add(new ButtonItem("Kecepatan normal (1.0)", () -> updateRate(1.0f), C_BIRU));
        btns.add(new ButtonItem("NADA LEBIH RENDAH (-0.1)", () -> updatePitch(pitch - 0.1f), C_BIRU));
        btns.add(new ButtonItem("NADA LEBIH TINGGI (+0.1)", () -> updatePitch(pitch + 0.1f), C_BIRU));
        btns.add(new ButtonItem("Nada normal (1.0)", () -> updatePitch(1.0f), C_BIRU));
        btns.add(new ButtonItem("TES SUARA", () -> {
            Calendar x = Calendar.getInstance();
            ucapkan(teksJam(x.get(Calendar.HOUR_OF_DAY), x.get(Calendar.MINUTE), pakaiPeriode), false, true);
        }, C_BIRU));
        btns.add(new ButtonItem("KEMBALI", this::showHome, C_ABU));

        showDialog("Kecepatan dan Nada", null, null, body, null, btns);
    }

    private void updateRate(float r) {
        rate = bulat1(Math.max(0.3f, Math.min(3.0f, r)));
        savePrefs();
        terapkanSuara();
        showSuara();
    }

    private void updatePitch(float p) {
        pitch = bulat1(Math.max(0.5f, Math.min(2.0f, p)));
        savePrefs();
        terapkanSuara();
        showSuara();
    }

    private void tesSaluran() {
        Calendar x = Calendar.getInstance();
        ucapkan("Tes suara lewat saluran " + cariStream(streamId).nama + ". "
                + teksJam(x.get(Calendar.HOUR_OF_DAY), x.get(Calendar.MINUTE), pakaiPeriode), false, false);
    }

    private void showVolume(String pesan) {
        AudioManager am = getAudioManager();
        StringBuilder sb = new StringBuilder();
        if (pesan != null) sb.append(pesan).append("\n\n");
        sb.append("Suara TTS keluar lewat saluran: ").append(cariStream(streamId).nama).append(".\n");
        sb.append("Volume ucapan TTS: ").append(Math.round(vol * 100f)).append(" persen.");

        List<ButtonItem> btns = new ArrayList<>();
        for (int i = 0; i < STREAMS.length; i++) {
            final int idx = i;
            StreamInfo st = STREAMS[i];
            int cur = am.getStreamVolume(st.streamId);
            int max = am.getStreamMaxVolume(st.streamId);
            boolean pakai = st.streamId == streamId;
            btns.add(new ButtonItem(
                    "Volume " + st.nama + ": " + cur + " dari " + max + (pakai ? " [DIPAKAI TTS]" : ""),
                    () -> showVolAtur(idx, null),
                    pakai ? C_HIJAU : C_BIRU
            ));
        }
        btns.add(new ButtonItem("TES SUARA TTS", this::tesSaluran, C_BIRU));
        btns.add(new ButtonItem("KEMBALI", this::showHome, C_ABU));

        showDialog("Pengaturan Volume", null, null, sb.toString(), null, btns);
    }

    private void showVolAtur(int idx, String pesan) {
        StreamInfo st = STREAMS[idx];
        AudioManager am = getAudioManager();
        int cur = am.getStreamVolume(st.streamId);
        int max = am.getStreamMaxVolume(st.streamId);

        String body = (pesan != null ? pesan + "\n\n" : "")
                + "Volume " + st.nama + ": " + cur + " dari " + max + ".";

        List<ButtonItem> btns = new ArrayList<>();
        btns.add(new ButtonItem("NAIKKAN (+1)", () -> setStreamVol(idx, st, cur + 1), C_BIRU));
        btns.add(new ButtonItem("TURUNKAN (-1)", () -> setStreamVol(idx, st, cur - 1), C_BIRU));
        btns.add(new ButtonItem("Volume 50%", () -> setStreamVol(idx, st, Math.round(max / 2f)), C_BIRU));
        btns.add(new ButtonItem("Volume maksimal", () -> setStreamVol(idx, st, max), C_BIRU));
        btns.add(new ButtonItem("Volume minimum", () -> setStreamVol(idx, st, 0), C_BIRU));
        btns.add(new ButtonItem("PAKAI " + st.nama.toUpperCase(Locale.US) + " UNTUK TTS", () -> {
            streamId = st.streamId;
            savePrefs();
            terapkanSaluran();
            showVolAtur(idx, "Saluran TTS diubah ke " + st.nama + ".");
        }, C_HIJAU));
        btns.add(new ButtonItem("TES SUARA TTS", this::tesSaluran, C_BIRU));
        btns.add(new ButtonItem("KEMBALI KE DAFTAR VOLUME", () -> showVolume(null), C_ABU));

        showDialog("Volume " + st.nama, null, null, body, null, btns);
    }

    private void setStreamVol(int idx, StreamInfo st, int target) {
        AudioManager am = getAudioManager();
        int max = am.getStreamMaxVolume(st.streamId);
        int clamped = Math.max(0, Math.min(max, target));
        try {
            am.setStreamVolume(st.streamId, clamped, 0);
            showVolAtur(idx, null);
        } catch (Exception e) {
            showVolAtur(idx, "Volume " + st.nama + " tidak bisa diubah.");
        }
    }

    private void showBantuan() {
        String body = "1. Aktifkan/nonaktifkan jam bicara dari tombol utama.\n"
                + "2. Pilih menit dan jam pengumuman (00 - 23).\n"
                + "3. Suara pembuka diputar dari " + SUARA_AWAL + " sebelum TTS.\n"
                + "4. Matikan optimasi baterai agar proses tidak dihentikan sistem.";
        List<ButtonItem> btns = new ArrayList<>();
        btns.add(new ButtonItem("KEMBALI", this::showHome, C_ABU));
        showDialog("Bantuan dan Tips", null, null, body, null, btns);
    }
}
