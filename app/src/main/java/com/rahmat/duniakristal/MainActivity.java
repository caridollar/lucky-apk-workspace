package com.rahmat.duniakristal;

/*
 * KRISTAL EMPAT DUNIA  (versi 2)
 * Game petualangan audio, SINGLE CLASS, tanpa layout XML (semua tampilan dibuat lewat kode).
 *
 * CARA PASANG
 * 1. Ganti baris "package" di atas supaya sama dengan package aplikasimu.
 * 2. Audio boleh ditaruh di assets/ ATAU res/raw (tanda hubung otomatis dicoba sebagai garis bawah)
 *    ATAU di Android/data/<package>/files/audio/ . Semua dicoba otomatis.
 * 3. Tidak perlu izin apa pun.
 *
 * YANG BARU DI VERSI 2
 * - Level + XP, Energi, Jurus Pamungkas, Napas Pemulih, bos mengamuk, musuh elit
 * - Kemajuan tiap dunia TERSIMPAN (pulang atau kalah tidak mengulang dari nol)
 * - Simpan otomatis setiap saat, layar dikunci tegak, dan semua tombol dilindungi
 *   supaya game tidak tertutup sendiri
 * - Dengarkan Sekitar, Arena Latihan, Pandai Besi, Pedagang Keliling, Mata Air, Jalan Pintas
 * - Barang baru: Obat Besar, Jimat Keberuntungan, Sepatu Lincah
 * - Menu: Statistik, Volume suara, konfirmasi sebelum menghapus simpanan
 *
 * TAMBAHAN DI VERSI 2.1
 * - Penginapan baru: Kamar Biasa, Kamar Mewah (bugar 3 pertarungan), Dengar Kabar, urutan suara tidur
 * - Pilihan Kesulitan (Mudah / Normal / Sulit) dan 12 Pencapaian
 * - Ganti senjata di tengah pertarungan
 * - Tombol Kembali ikut gestur prediktif Android 13 sampai 16
 * - Suara latar panjang otomatis diputar lewat MediaPlayer kalau terlalu besar untuk SoundPool
 * - Perbaikan: rekor tamat dan pencapaian tidak hilang saat Main Baru
 *
 * Kalau ada file audio yang tidak ditemukan, game tetap jalan, hanya suara itu yang kosong.
 * Mau menambah audio baru? Cukup tambah satu baris reg("kunci", "nama-file") di siapkanAudio()
 * lalu pakai play("kunci") di bagian game yang diinginkan.
 */

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.AssetFileDescriptor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class MainActivity extends Activity {

    // ===================== KONSTANTA =====================
    private static final int S_LOAD = 0, S_MENU = 1, S_HUB = 2, S_DUNGEON = 3,
            S_BATTLE = 4, S_SHOP = 5, S_PORTAL = 6, S_END = 7,
            S_DAGANG = 8, S_KONFIRM = 9, S_PANDAI = 10, S_STAT = 11, S_INAP = 12;

    private static final int A_BARU = 1, A_LANJUT = 2, A_CARA = 3, A_KELUAR = 4, A_MENU = 5,
            A_VOLUME = 6, A_STAT = 7, A_YA = 8, A_BATAL = 9,
            A_JELAJAH = 10, A_TOKO = 11, A_PERPUS = 12, A_INAP = 13, A_PORTAL = 14,
            A_ALTAR = 15, A_STATUS = 16, A_GANTI = 17, A_OBAT = 18, A_HUB = 19,
            A_PERGI = 20, A_PULANG = 21, A_ARENA = 22, A_PANDAI = 23, A_ASAH = 24, A_OBATBESAR = 25,
            A_KAMAR = 26, A_MEWAH = 27, A_KABAR = 28, A_SULIT = 29,
            A_MAJU = 30, A_SELINAP = 31, A_RUANG = 32, A_DENGAR = 33,
            A_DG_OBAT = 35, A_DG_BESAR = 36, A_DG_LANJUT = 37,
            A_SERANG = 40, A_KUAT = 41, A_TAHAN = 42, A_MINUM = 43, A_KABUR = 44,
            A_JURUS = 45, A_NAPAS = 46, A_MINUMBESAR = 47,
            A_BELI = 50;

    // jenis kejadian saat melangkah di dunia petualangan
    private static final int E_MUSUH = 0, E_PETI = 1, E_JEBAKAN = 2, E_TEMUAN = 3, E_TENANG = 4,
            E_MATAAIR = 5, E_DAGANG = 6, E_PINTAS = 7;

    private static final int LANGKAH = 5;      // jumlah langkah sebelum ruang kristal terbuka
    private static final int MAX_LEVEL = 15;
    private static final int MAX_ENERGI = 5;
    private static final int MAX_ASAH = 6;
    private static final int HARGA_DG_OBAT = 8, HARGA_DG_BESAR = 22;

    private static final String[] NAMA_DUNIA = {"Kastil Besi", "Rumah Tua", "Stasiun Antariksa", "Hutan Salju"};
    private static final String[] PERMUKAAN_DUNIA = {"lk_beton", "lk_karpet", "lk_beton", "lk_salju"};
    private static final String[] NAMA_SENJATA = {"Pisau", "Pedang Baja", "Kapak Perang", "Pistol Laser"};
    private static final int[] ATK_SENJATA = {4, 7, 10, 14};

    private static final String[] NAMA_BARANG = {"Pedang Baja", "Kapak Perang", "Pistol Laser",
            "Obat (pulih 20 HP)", "Jaket Kulit (+10 HP maks)", "Zirah Besi (+25 HP maks)",
            "Obat Besar (pulih 40 HP)", "Jimat Keberuntungan (koin +25%)", "Sepatu Lincah (mudah kabur)"};
    private static final int[] HARGA = {30, 60, 110, 10, 25, 70, 30, 50, 40};

    private static final String[] NAMA_VOL = {"Pelan", "Sedang", "Penuh"};
    private static final float[] FAKTOR_VOL = {0.45f, 0.75f, 1f};

    private static final String[] NAMA_SULIT = {"Mudah", "Normal", "Sulit"};
    private static final int[] PERSEN_SULIT = {75, 100, 130};

    private static final String[] LENCANA = {
            "Langkah Pertama", "Pemburu", "Pembasmi", "Pemegang Kristal", "Kolektor Kristal",
            "Petarung Sejati", "Senjata Berkilau", "Saudagar Kaya", "Pahlawan Dunia", "Kutu Buku",
            "Pantang Menyerah", "Pendengar Tajam"};

    private static final String[] KABAR = {
            "Kastil Besi dijaga zirah keras. Serangan kuat dan Jurus Pamungkas menembus zirah, sedangkan serangan biasa kurang berguna.",
            "Rumah Tua penuh papan berderit. Dengarkan sekitar lalu selinap supaya penghuninya tidak terbangun.",
            "Mesin penjaga Stasiun Antariksa takut pada laser. Pistol laser dijual di toko desa.",
            "Golem di Hutan Salju lambat tetapi keras. Bertahan dulu, isi Energi, lalu lepaskan Jurus Pamungkas."};

    private static final String[] PETUNJUK = {
            "Zirah musuh di Kastil Besi sangat keras. Serangan biasa kurang berguna di sana, jadi andalkan serangan kuat atau Jurus Pamungkas.",
            "Lantai Rumah Tua berderit kalau kamu berjalan cepat. Selinap pelan-pelan supaya penghuninya tidak terbangun.",
            "Mesin penjaga Stasiun Antariksa lemah terhadap tembakan laser. Pistol laser dijual di toko.",
            "Menahan serangan memotong lukamu setengahnya dan mengisi Energi. Bertahan dulu, lalu balas menyerang.",
            "Tekan Dengarkan Sekitar sebelum melangkah. Denting koin berarti harta, dentang logam berarti musuh, gemericik air berarti mata air penyembuh.",
            "Setiap pukulan yang kena mengisi Energi. Dengan tiga Energi kamu bisa melepas Jurus Pamungkas yang tidak pernah meleset, dan dengan dua Energi kamu bisa memakai Napas Pemulih."};

    private static final String[] PETI = {"peti besi berkarat", "laci tua", "kotak perlengkapan stasiun", "peti beku"};
    private static final String[] JEBAKAN_TEKS = {
            "Bilah logam berayun dari dinding dan menghantam bahumu!",
            "Jendela kaca di sampingmu pecah dan serpihannya menggores tanganmu!",
            "Pipa tekanan tinggi menyembur seperti roket dan melemparmu ke dinding!",
            "Dahan kayu patah dari atas dan menimpamu!"};
    private static final String[] JEBAKAN_SUARA = {"hit_logam", "kaca_sedang", "roket", "hit_kayu"};
    private static final String[] TEMUAN_TEKS = {
            "Sebuah kantong koin tergeletak di bawah obor yang sudah padam.",
            "Kamu menemukan koin di sela bantal sofa yang berdebu.",
            "Sebuah koin tua tersangkut di celah panel lantai.",
            "Koin berkilau muncul dari balik tumpukan salju."};
    private static final String[] TENANG_TEKS = {
            "Lorong kosong. Sebuah panci logam jatuh entah dari mana dan bergema di kejauhan.",
            "Tirai bergoyang pelan. Tidak ada siapa pun di sini.",
            "Mesin besar berputar di balik dinding stasiun, lalu perlahan melambat.",
            "Hanya angin dan salju yang jatuh. Es berderak pelan di kejauhan."};
    private static final String[] TENANG_SUARA = {"panci", "kain", "mesin_putar", "kaca_ringan"};
    private static final String[] SUARA_MUSUH = {"hit_logam", "derit", "laser_kecil", "hit_kayu"};

    private static final String SAPAAN =
            "Selamat datang di Kristal Empat Dunia, petualangan yang dimainkan dengan telinga. "
                    + "Dengarkan langkah kaki, pintu, dan dentang senjata untuk mengenali di mana kamu berada. "
                    + "Pakai headphone agar suara dari kiri dan kanan terasa.";

    // ===================== MUSUH =====================
    private static class Musuh {
        final String nama;
        int hp;
        final int hpMax;
        final int atk;
        final int koin;
        final int xp;
        final String hit;   // kunci suara saat musuh menyerang
        final String mati;  // kunci suara saat musuh tumbang
        final boolean boss;
        boolean amuk = false;

        Musuh(String nama, int hp, int atk, int koin, int xp, String hit, String mati, boolean boss) {
            this.nama = nama;
            this.hp = hp;
            this.hpMax = hp;
            this.atk = atk;
            this.koin = koin;
            this.xp = xp;
            this.hit = hit;
            this.mati = mati;
            this.boss = boss;
        }
    }

    // ===================== STATE GAME =====================
    private int layar = S_LOAD;
    private int hp = 40, maxHp = 40, koin = 30, obat = 2, obatBesar = 0, senjata = 0, bonusAtk = 0, bukuDibaca = 0;
    private int level = 1, xp = 0, asahLv = 0, energi = 0;
    private boolean[] punyaSenjata = {true, false, false, false};
    private boolean[] kristal = new boolean[4];
    private int[] progresDunia = new int[4];
    private boolean jaket = false, zirah = false, jimat = false, sepatu = false;
    private int dunia = -1, progres = 0, duniaMusuh = -1;
    private int acaraTersimpan = -1;
    private int totalMusuh = 0, totalMati = 0, totalLangkah = 0, tamatKali = 0;
    private Musuh musuh;
    private boolean bertahan = false, lawanFinal = false, sibuk = true, arena = false;
    private boolean bermain = false;   // true setelah permainan dimulai atau dilanjutkan
    private boolean aktif = true;      // false saat aplikasi di latar belakang
    private int volIdx = 2;
    private int kesulitan = 1;
    private int bugar = 0;
    private boolean bugarAktif = false;
    private int lencana = 0, totalDengar = 0;
    private MediaPlayer mp;
    private boolean mpDijeda = false;
    private final Set<Integer> gagal = new HashSet<Integer>();
    private int gagalMuat = 0;

    // ===================== TAMPILAN & AUDIO =====================
    private Handler handler;
    private ScrollView scroll;
    private TextView tvStatus, tvNarasi;
    private LinearLayout panelTombol;
    private final StringBuilder nar = new StringBuilder();
    private final Random rnd = new Random();

    private SoundPool pool;
    private final Map<String, int[]> bank = new HashMap<String, int[]>();
    private int totalDiminta = 0, totalMuat = 0;
    private volatile int terimaMuat = 0;
    private int ambienStream = 0;
    private long mulaiMuat;

    // ===================== SIKLUS HIDUP =====================
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        } catch (Exception ignore) {
        }
        handler = new Handler(Looper.getMainLooper());
        try {
            volIdx = Math.max(0, Math.min(2, pref().getInt("vol", 2)));
            kesulitan = Math.max(0, Math.min(2, pref().getInt("sulit", 1)));
        } catch (Exception ignore) {
            volIdx = 2;
            kesulitan = 1;
        }
        daftarKembali();
        buatTampilan();
        try {
            siapkanAudio();
        } catch (Exception ignore) {
        }
        layar = S_LOAD;
        tvNarasi.setText("Memuat suara permainan, mohon tunggu...");
        mulaiMuat = System.currentTimeMillis();
        handler.postDelayed(cekMuat, 250);
    }

    @Override
    protected void onPause() {
        super.onPause();
        aktif = false;
        if (pool != null) pool.autoPause();
        try {
            if (mp != null && mp.isPlaying()) {
                mp.pause();
                mpDijeda = true;
            }
        } catch (Exception ignore) {
        }
        try {
            if (bermain) simpan();
        } catch (Exception ignore) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        aktif = true;
        if (pool != null) pool.autoResume();
        try {
            if (mp != null && mpDijeda) mp.start();
        } catch (Exception ignore) {
        }
        mpDijeda = false;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        hentikanAmbien();
        if (pool != null) {
            pool.release();
            pool = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (!tanganiKembali()) super.onBackPressed();
    }

    /** Mengembalikan true kalau tombol Kembali sudah ditangani oleh game. */
    private boolean tanganiKembali() {
        if (sibuk) return true;
        try {
            if (layar == S_SHOP || layar == S_PORTAL || layar == S_PANDAI || layar == S_INAP) {
                play("kembali");
                kembaliKeHub();
                return true;
            }
            if (layar == S_STAT || layar == S_KONFIRM) {
                play("kembali");
                batal();
                return true;
            }
            if (layar == S_DAGANG) {
                play("kembali");
                keluarDagang();
                return true;
            }
            if (layar == S_BATTLE) {
                play("error");
                return true;
            }
            if (layar == S_DUNGEON) {
                play("error");
                n("Gunakan tombol Pulang ke Desa kalau ingin keluar dari dunia ini.");
                selesai(500);
                return true;
            }
        } catch (Exception e) {
            darurat();
            return true;
        }
        return false;
    }

    /**
     * Android 13+ memakai gestur kembali prediktif, dan di Android 16 onBackPressed() tidak dipanggil lagi.
     * Callback didaftarkan lewat refleksi supaya kode tetap bisa dikompilasi di SDK lama.
     */
    private void daftarKembali() {
        try {
            final Class<?> cb = Class.forName("android.window.OnBackInvokedCallback");
            Object proxy = java.lang.reflect.Proxy.newProxyInstance(cb.getClassLoader(), new Class<?>[]{cb},
                    new java.lang.reflect.InvocationHandler() {
                        @Override
                        public Object invoke(Object p, java.lang.reflect.Method m, Object[] args) {
                            String nm = m.getName();
                            if ("onBackInvoked".equals(nm)) {
                                if (!tanganiKembali()) finish();
                                return null;
                            }
                            if ("hashCode".equals(nm)) return System.identityHashCode(p);
                            if ("equals".equals(nm)) return p == args[0];
                            return null;
                        }
                    });
            Object disp = getClass().getMethod("getOnBackInvokedDispatcher").invoke(this);
            Class<?> di = Class.forName("android.window.OnBackInvokedDispatcher");
            di.getMethod("registerOnBackInvokedCallback", int.class, cb).invoke(disp, 0, proxy);
        } catch (Throwable ignore) {
        }
    }

    // ===================== TAMPILAN =====================
    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void buatTampilan() {
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF0E1018);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(28), dp(18), dp(24));

        TextView judul = new TextView(this);
        judul.setText("KRISTAL EMPAT DUNIA");
        judul.setTextSize(26);
        judul.setTextColor(0xFFFFD166);
        judul.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(judul, penuh());

        tvStatus = new TextView(this);
        tvStatus.setTextSize(15);
        tvStatus.setTextColor(0xFF9FB3C8);
        tvStatus.setPadding(0, dp(10), 0, dp(10));
        root.addView(tvStatus, penuh());

        tvNarasi = new TextView(this);
        tvNarasi.setTextSize(19);
        tvNarasi.setTextColor(0xFFFFFFFF);
        tvNarasi.setLineSpacing(0f, 1.15f);
        tvNarasi.setPadding(0, dp(6), 0, dp(10));
        tvNarasi.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(tvNarasi, penuh());

        panelTombol = new LinearLayout(this);
        panelTombol.setOrientation(LinearLayout.VERTICAL);
        root.addView(panelTombol, penuh());

        scroll.addView(root);
        setContentView(scroll);
    }

    private LinearLayout.LayoutParams penuh() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int warnaTombol(int aksi) {
        switch (aksi) {
            case A_SERANG:
            case A_KUAT:
            case A_RUANG:
            case A_ARENA:
            case A_YA:
                return 0xFF8E2A2A;
            case A_JURUS:
                return 0xFF6A2C91;
            case A_MINUM:
            case A_MINUMBESAR:
            case A_OBAT:
            case A_OBATBESAR:
            case A_INAP:
            case A_NAPAS:
            case A_KAMAR:
            case A_MEWAH:
            case A_DG_OBAT:
            case A_DG_BESAR:
                return 0xFF2E6B3E;
            case A_DENGAR:
                return 0xFF1F6F78;
            case A_HUB:
            case A_PULANG:
            case A_MENU:
            case A_KELUAR:
            case A_BATAL:
            case A_DG_LANJUT:
                return 0xFF3A3F4B;
            default:
                return 0xFF2B3A67;
        }
    }

    private final View.OnClickListener klik = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            if (sibuk) return;
            int[] t = (int[]) v.getTag();
            try {
                jalankan(t[0], t[1]);
            } catch (Exception e) {
                darurat();
            }
        }
    };

    /** Penyelamat: kalau ada kesalahan tak terduga, game tidak tertutup, tetapi kembali ke desa. */
    private void darurat() {
        try {
            handler.removeCallbacks(tampilTombol);
            nar.setLength(0);
            musuh = null;
            bertahan = false;
            bugarAktif = false;
            arena = false;
            lawanFinal = false;
            acaraTersimpan = -1;
            hentikanAmbien();
            dunia = -1;
            progres = 0;
            layar = bermain ? S_HUB : S_MENU;
            n("Terjadi gangguan kecil, tetapi permainan berhasil diselamatkan. Kamu dikembalikan ke "
                    + (bermain ? "desa." : "menu utama."));
            selesai(600);
        } catch (Exception e) {
            sibuk = false;
        }
    }

    private void tombol(String label, int aksi, int arg) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(18);
        b.setTextColor(0xFFFFFFFF);
        b.setMinHeight(dp(60));
        GradientDrawable g = new GradientDrawable();
        g.setColor(warnaTombol(aksi));
        g.setCornerRadius(dp(14));
        b.setBackground(g);
        b.setTag(new int[]{aksi, arg});
        b.setOnClickListener(klik);
        LinearLayout.LayoutParams lp = penuh();
        lp.topMargin = dp(10);
        panelTombol.addView(b, lp);
    }

    private void tombol(String label, int aksi) {
        tombol(label, aksi, 0);
    }

    /** Tambah satu paragraf narasi (dibacakan screen reader lewat live region). */
    private void n(String s) {
        if (nar.length() > 0) nar.append("\n\n");
        nar.append(s);
    }

    /** Tampilkan narasi, sembunyikan tombol, lalu munculkan tombol setelah suara selesai. */
    private void selesai(int ms) {
        sibuk = true;
        panelTombol.removeAllViews();
        if (bermain && layar != S_LOAD && layar != S_MENU && layar != S_KONFIRM && layar != S_STAT) {
            if (cekLencana() > 0) {
                nanti("ok", Math.max(ms - 500, 300));
                nanti("bong", Math.max(ms - 200, 600), 0.6f);
                ms += 900;
            }
        }
        if (nar.length() > 0) tvNarasi.setText(nar.toString());
        nar.setLength(0);
        updStatus();
        try {
            if (bermain) simpan();
        } catch (Exception ignore) {
        }
        handler.removeCallbacks(tampilTombol);
        handler.postDelayed(tampilTombol, Math.max(ms, 300));
    }

    private final Runnable tampilTombol = new Runnable() {
        @Override
        public void run() {
            render();
        }
    };

    private int perluXp() {
        return 20 + 10 * level;
    }

    private void updStatus() {
        if (layar == S_LOAD || layar == S_MENU || layar == S_KONFIRM || layar == S_STAT) {
            tvStatus.setText("");
            return;
        }
        StringBuilder s = new StringBuilder();
        s.append("HP ").append(hp).append("/").append(maxHp);
        s.append("   Koin ").append(koin);
        s.append("   Kristal ").append(jumlahKristal()).append("/4");
        s.append("\nLevel ").append(level);
        if (level < MAX_LEVEL) {
            s.append(" (XP ").append(xp).append("/").append(perluXp()).append(")");
        } else {
            s.append(" (maksimal)");
        }
        s.append("   Obat ").append(obat).append("   Obat Besar ").append(obatBesar);
        if (bugar > 0) s.append("   Bugar ").append(bugar);
        s.append("\nSenjata: ").append(NAMA_SENJATA[senjata]).append(" (serangan ").append(atkTotal()).append(")");
        if (arena) {
            s.append("\nLokasi: Arena Latihan");
        } else if (dunia >= 0 && dunia < 4) {
            s.append("\nLokasi: ").append(NAMA_DUNIA[dunia]).append(", langkah ").append(progres)
                    .append(" dari ").append(LANGKAH);
            if (progres >= LANGKAH) s.append(". Ruang kristal sudah terlihat.");
        } else if (lawanFinal) {
            s.append("\nLokasi: Altar Kristal");
        } else if (layar != S_END) {
            s.append("\nLokasi: Desa Awal");
        }
        if (layar == S_BATTLE && musuh != null) {
            s.append("\nMusuh: ").append(musuh.nama).append(", HP ").append(Math.max(0, musuh.hp));
            s.append("\nEnergi ").append(energi).append("/").append(MAX_ENERGI);
        }
        tvStatus.setText(s.toString());
    }

    private void render() {
        sibuk = false;
        panelTombol.removeAllViews();
        updStatus();
        switch (layar) {
            case S_MENU:
                if (adaSimpan()) tombol("Lanjutkan Permainan", A_LANJUT);
                tombol("Main Baru", A_BARU);
                tombol("Cara Bermain", A_CARA);
                tombol("Statistik", A_STAT);
                tombol("Volume suara: " + NAMA_VOL[volIdx], A_VOLUME);
                tombol("Kesulitan: " + NAMA_SULIT[kesulitan], A_SULIT);
                tombol("Keluar", A_KELUAR);
                break;
            case S_KONFIRM:
                tombol("Ya, mulai permainan baru", A_YA);
                tombol("Batal", A_BATAL);
                break;
            case S_STAT:
                tombol("Kembali", A_BATAL);
                break;
            case S_HUB:
                tombol("Jelajah Desa", A_JELAJAH);
                tombol("Portal: Pergi Berpetualang", A_PORTAL);
                tombol("Arena Latihan", A_ARENA);
                tombol("Toko", A_TOKO);
                tombol("Pandai Besi", A_PANDAI);
                tombol("Perpustakaan", A_PERPUS);
                tombol("Penginapan", A_INAP);
                tombol("Altar Kristal", A_ALTAR);
                if (obat > 0 && hp < maxHp) tombol("Pakai Obat (" + obat + ")", A_OBAT);
                if (obatBesar > 0 && hp < maxHp) tombol("Pakai Obat Besar (" + obatBesar + ")", A_OBATBESAR);
                if (jumlahSenjata() > 1) tombol("Ganti Senjata (sekarang: " + NAMA_SENJATA[senjata] + ")", A_GANTI);
                tombol("Lihat Status", A_STATUS);
                tombol("Menu Utama", A_MENU);
                break;
            case S_DUNGEON:
                if (progres >= LANGKAH) {
                    tombol("Masuk Ruang Kristal", A_RUANG);
                } else {
                    tombol("Maju", A_MAJU);
                    tombol("Dengarkan Sekitar", A_DENGAR);
                    tombol("Selinap Pelan-pelan", A_SELINAP);
                }
                if (obat > 0 && hp < maxHp) tombol("Pakai Obat (" + obat + ")", A_OBAT);
                if (obatBesar > 0 && hp < maxHp) tombol("Pakai Obat Besar (" + obatBesar + ")", A_OBATBESAR);
                tombol("Lihat Status", A_STATUS);
                tombol("Pulang ke Desa", A_PULANG);
                break;
            case S_BATTLE:
                tombol("Serang", A_SERANG);
                tombol("Serang Kuat (bisa meleset)", A_KUAT);
                if (energi >= 3) tombol("Jurus Pamungkas (3 energi)", A_JURUS);
                if (energi >= 2 && hp < maxHp) tombol("Napas Pemulih (2 energi)", A_NAPAS);
                tombol("Bertahan", A_TAHAN);
                if (obat > 0) tombol("Minum Obat (" + obat + ")", A_MINUM);
                if (obatBesar > 0) tombol("Minum Obat Besar (" + obatBesar + ")", A_MINUMBESAR);
                if (jumlahSenjata() > 1) tombol("Ganti Senjata (sekarang: " + NAMA_SENJATA[senjata] + ")", A_GANTI);
                if (musuh != null && !musuh.boss) tombol("Kabur", A_KABUR);
                break;
            case S_SHOP:
                for (int i = 0; i < HARGA.length; i++) {
                    String ket = sudahPunya(i) ? ((i == 3 || i == 6) ? " (penuh)" : " (dimiliki)") : "";
                    tombol(NAMA_BARANG[i] + " - " + HARGA[i] + " koin" + ket, A_BELI, i);
                }
                tombol("Kembali ke Desa", A_HUB);
                break;
            case S_PANDAI:
                if (asahLv < MAX_ASAH) tombol("Asah Senjata (" + biayaAsah() + " koin)", A_ASAH);
                tombol("Kembali ke Desa", A_HUB);
                break;
            case S_DAGANG:
                tombol("Beli Obat (" + HARGA_DG_OBAT + " koin)", A_DG_OBAT);
                tombol("Beli Obat Besar (" + HARGA_DG_BESAR + " koin)", A_DG_BESAR);
                tombol("Lanjutkan Perjalanan", A_DG_LANJUT);
                break;
            case S_INAP:
                tombol("Kamar Biasa (8 koin)", A_KAMAR);
                tombol("Kamar Mewah (25 koin)", A_MEWAH);
                tombol("Dengar Kabar (gratis)", A_KABAR);
                tombol("Kembali ke Desa", A_HUB);
                break;
            case S_PORTAL:
                for (int i = 0; i < 4; i++) {
                    String ket = kristal[i] ? " (kristal sudah diambil)" : "";
                    if (progresDunia[i] > 0) ket += ", langkah " + progresDunia[i] + " dari " + LANGKAH;
                    tombol(NAMA_DUNIA[i] + ket, A_PERGI, i);
                }
                tombol("Kembali ke Desa", A_HUB);
                break;
            case S_END:
                tombol("Lanjut Bermain", A_LANJUT);
                tombol("Main dari Awal", A_YA);
                tombol("Menu Utama", A_MENU);
                break;
            default:
                break;
        }
        scroll.scrollTo(0, 0);
    }

    // ===================== AUDIO =====================
    private void siapkanAudio() {
        AudioAttributes aa = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        pool = new SoundPool.Builder().setMaxStreams(14).setAudioAttributes(aa).build();
        pool.setOnLoadCompleteListener(new SoundPool.OnLoadCompleteListener() {
            @Override
            public void onLoadComplete(SoundPool sp, int id, int status) {
                if (status != 0) {
                    gagal.add(id);
                    gagalMuat++;
                }
                terimaMuat++;
            }
        });

        // ---- Antarmuka ----
        reg("klik", "klik-tombol-1", "klik-tombol-2");
        reg("menu_buka", "menu-dibuka");
        reg("menu_tutup", "menu-ditutup");
        reg("kembali", "tombol-kembali");
        reg("error", "bunyi-error-gagal");
        reg("ok", "konfirmasi-berhasil");
        reg("bong", "bunyi-bong-notifikasi");
        reg("kaca_ui", "sentuhan-kaca-ui");
        reg("powerup", "efek-digital-powerup1");
        reg("item_jatuh", "item-dijatuhkan");
        // ---- Senjata ----
        reg("pedang_cabut", "pedang-dicabut-dari-sarung");
        reg("pedang_sarung", "pedang-dimasukkan-ke-sarung");
        reg("pisau_cabut", "pisau-dicabut-1", "pisau-dicabut-2");
        reg("irisan", "irisan-pisau-1", "irisan-pisau-2");
        reg("kapak", "tebasan-kapak-kayu");
        reg("laser_kecil", "tembakan-laser-lasersmall-000-ogg");
        reg("laser_besar", "tembakan-laser-laserlarge-000-ogg");
        reg("laser_retro", "tembakan-laser-laserretro-000-ogg");
        // ---- Dampak ----
        reg("ledakan", "ledakan-besar-0", "ledakan-besar-1", "ledakan-besar-2", "ledakan-besar-0-2", "ledakan-besar-1-2");
        reg("hit_pukul", "hantaman-keras-impactpunch-medium-000-ogg", "hantaman-keras-impactpunch-heavy-000-ogg",
                "hantaman-keras-impactsoft-heavy-000-ogg");
        reg("hit_logam", "benturan-logam-impactmetal-heavy-000-ogg", "benturan-logam-impacttin-medium-000-ogg");
        reg("hit_pelat", "benturan-logam-impactplate-heavy-000-ogg");
        reg("hit_lonceng", "benturan-logam-impactbell-heavy-000-ogg");
        reg("hit_kayu", "benturan-kayu-impactwood-medium-000-ogg", "benturan-kayu-impactplank-medium-000-ogg",
                "benturan-kayu-impactwood-heavy-000-ogg");
        reg("kaca_ringan", "kaca-pecah-light");
        reg("kaca_sedang", "kaca-pecah-medium");
        reg("kaca_berat", "kaca-pecah-heavy");
        // ---- Langkah kaki ----
        reg("lk_kayu", "langkah-di-kayu-1", "langkah-di-kayu-2", "langkah-di-kayu-3");
        reg("lk_salju", "langkah-di-salju-1", "langkah-di-salju-2", "langkah-di-salju-3");
        reg("lk_rumput", "langkah-di-rumput-1", "langkah-di-rumput-2", "langkah-di-rumput-3");
        reg("lk_beton", "langkah-di-beton-1", "langkah-di-beton-2", "langkah-di-beton-3");
        reg("lk_karpet", "langkah-di-karpet-1", "langkah-di-karpet-2");
        // ---- Benda sehari-hari ----
        reg("kulit", "barang-kulit-dijatuhkan", "ikat-pinggang-kulit");
        reg("kain", "kain-bergerak-1", "kain-bergerak-2");
        reg("panci", "panci-logam-1", "panci-logam-2");
        reg("kunci", "pengunci-logam");
        reg("klik_logam", "klik-logam");
        reg("koin", "koin-berdenting-1", "koin-berdenting-2");
        reg("buku_buka", "buku-dibuka");
        reg("buku_tutup", "buku-ditutup");
        reg("buku_balik", "halaman-buku-dibalik-1", "halaman-buku-dibalik-2");
        reg("derit", "derit-kayu-1", "derit-kayu-2", "derit-kayu-3");
        reg("pintu_tutup", "pintu-ditutup-2", "pintu-ditutup-3");
        // ---- Fiksi ilmiah ----
        reg("pintu_auto", "pintu-otomatis-dibuka");
        reg("roket", "semburan-roket");
        reg("mesin", "mesin-pesawat-antariksa");
        reg("mesin_putar", "mesin-berputar");
        reg("medan", "medan-energi");
    }

    private void reg(String kunci, String... berkas) {
        int[] tmp = new int[berkas.length];
        int jml = 0;
        for (String f : berkas) {
            totalDiminta++;
            int id = muat(f);
            if (id != 0) {
                tmp[jml++] = id;
                totalMuat++;
            }
        }
        int[] hasil = new int[jml];
        System.arraycopy(tmp, 0, hasil, 0, jml);
        bank.put(kunci, hasil);
    }

    /** Mencari file di assets/ lalu res/raw (tanda hubung dicoba sebagai garis bawah). */
    private AssetFileDescriptor bukaBerkas(String nama) {
        try {
            return getAssets().openFd(nama + ".mp3");
        } catch (Exception ignore) {
        }
        String[] calon = {nama.replace('-', '_'), nama};
        for (String c : calon) {
            try {
                int rid = getResources().getIdentifier(c, "raw", getPackageName());
                if (rid != 0) {
                    AssetFileDescriptor afd = getResources().openRawResourceFd(rid);
                    if (afd != null) return afd;
                }
            } catch (Exception ignore) {
            }
        }
        return null;
    }

    /** Mencari file di penyimpanan HP: Android/data/paket/files/audio/ */
    private File berkasLuar(String nama) {
        try {
            File dir = getExternalFilesDir(null);
            if (dir != null) {
                File f = new File(dir, "audio/" + nama + ".mp3");
                if (f.exists()) return f;
            }
        } catch (Exception ignore) {
        }
        return null;
    }

    private int muat(String nama) {
        AssetFileDescriptor afd = bukaBerkas(nama);
        if (afd != null) {
            try {
                int id = pool.load(afd, 1);
                afd.close();
                return id;
            } catch (Exception ignore) {
            }
        }
        File f = berkasLuar(nama);
        if (f != null) {
            try {
                return pool.load(f.getAbsolutePath(), 1);
            } catch (Exception ignore) {
            }
        }
        return 0;
    }

    private final Runnable cekMuat = new Runnable() {
        @Override
        public void run() {
            boolean lengkap = terimaMuat >= totalMuat;
            boolean habis = System.currentTimeMillis() - mulaiMuat > 10000;
            if (lengkap || habis) {
                layar = S_MENU;
                play("powerup", 0.8f, 1f, 0f);
                nanti("bong", 700, 0.7f);
                n(SAPAAN);
                if (totalMuat == 0) {
                    n("Peringatan: file audio tidak ditemukan. Salin semua file mp3 ke folder assets atau res raw lalu jalankan ulang.");
                } else if (totalMuat < totalDiminta) {
                    n("Catatan: " + (totalDiminta - totalMuat) + " dari " + totalDiminta
                            + " file audio belum ditemukan. Game tetap jalan tanpa suara itu.");
                }
                if (gagalMuat > 0) {
                    n("Catatan: " + gagalMuat + " suara gagal dimuat karena terlalu panjang atau rusak. "
                            + "Suara latar yang panjang tetap dicoba lewat pemutar lain.");
                }
                selesai(1000);
            } else {
                handler.postDelayed(this, 250);
            }
        }
    };

    private void play(String kunci) {
        play(kunci, 1f, 1f, 0f);
    }

    private void play(String kunci, float vol) {
        play(kunci, vol, 1f, 0f);
    }

    /** vol 0..1, laju 0.5..2 (nada), pan -1 (kiri) .. 1 (kanan). Nada diacak sedikit tiap kali. */
    private void play(String kunci, float vol, float laju, float pan) {
        int[] a = bank.get(kunci);
        if (a == null || a.length == 0 || pool == null) return;
        vol = Math.min(1f, vol * FAKTOR_VOL[volIdx]);
        int id = a[rnd.nextInt(a.length)];
        float r = laju * (0.94f + rnd.nextFloat() * 0.12f);
        r = Math.max(0.5f, Math.min(2f, r));
        float kiri = vol * (pan > 0 ? 1f - pan : 1f);
        float kanan = vol * (pan < 0 ? 1f + pan : 1f);
        try {
            pool.play(id, kiri, kanan, 1, 0, r);
        } catch (Exception ignore) {
        }
    }

    private void nanti(String kunci, int ms) {
        nanti(kunci, ms, 1f, 1f, 0f);
    }

    private void nanti(String kunci, int ms, float vol) {
        nanti(kunci, ms, vol, 1f, 0f);
    }

    private void nanti(final String kunci, int ms, final float vol, final float laju, final float pan) {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!aktif) return;
                play(kunci, vol, laju, pan);
            }
        }, ms);
    }

    /** Suara langkah berurutan. */
    private void langkah(String permukaan, int jumlah, int mulai, float vol) {
        for (int i = 0; i < jumlah; i++) {
            nanti(permukaan, mulai + i * 340, vol, 1f, 0f);
        }
    }

    private void ambien(String kunci, float vol) {
        hentikanAmbien();
        int[] a = bank.get(kunci);
        if (a == null || a.length == 0 || pool == null) return;
        if (gagal.contains(a[0])) {
            // terlalu panjang untuk SoundPool: putar lewat MediaPlayer
            ambienMP("mesin".equals(kunci) ? "mesin-pesawat-antariksa" : "medan-energi", vol);
            return;
        }
        try {
            float v = Math.min(1f, vol * FAKTOR_VOL[volIdx]);
            ambienStream = pool.play(a[0], v, v, 1, -1, 1f);
        } catch (Exception ignore) {
            ambienStream = 0;
        }
    }

    private void ambienMP(String nama, float vol) {
        MediaPlayer p = null;
        try {
            p = new MediaPlayer();
            AssetFileDescriptor afd = bukaBerkas(nama);
            if (afd != null) {
                p.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                afd.close();
            } else {
                File f = berkasLuar(nama);
                if (f == null) {
                    p.release();
                    return;
                }
                p.setDataSource(f.getAbsolutePath());
            }
            float v = Math.min(1f, vol * FAKTOR_VOL[volIdx]);
            p.setLooping(true);
            p.setVolume(v, v);
            p.prepare();
            p.start();
            mp = p;
        } catch (Exception e) {
            mp = null;
            try {
                if (p != null) p.release();
            } catch (Exception ignore) {
            }
        }
    }

    private void hentikanAmbien() {
        try {
            if (ambienStream != 0 && pool != null) pool.stop(ambienStream);
        } catch (Exception ignore) {
        }
        ambienStream = 0;
        if (mp != null) {
            try {
                mp.stop();
            } catch (Exception ignore) {
            }
            try {
                mp.release();
            } catch (Exception ignore) {
            }
            mp = null;
        }
        mpDijeda = false;
    }

    // ===================== PENYIMPANAN =====================
    private SharedPreferences pref() {
        return getSharedPreferences("kristal_save", MODE_PRIVATE);
    }

    private boolean adaSimpan() {
        return pref().getBoolean("ada", false);
    }

    private void simpan() {
        SharedPreferences.Editor e = pref().edit();
        e.putBoolean("ada", true);
        e.putInt("hp", hp);
        e.putInt("maxHp", maxHp);
        e.putInt("koin", koin);
        e.putInt("obat", obat);
        e.putInt("obatBesar", obatBesar);
        e.putInt("senjata", senjata);
        e.putInt("bonusAtk", bonusAtk);
        e.putInt("buku", bukuDibaca);
        e.putInt("level", level);
        e.putInt("xp", xp);
        e.putInt("asah", asahLv);
        e.putBoolean("jaket", jaket);
        e.putBoolean("zirah", zirah);
        e.putBoolean("jimat", jimat);
        e.putBoolean("sepatu", sepatu);
        e.putInt("tMusuh", totalMusuh);
        e.putInt("tMati", totalMati);
        e.putInt("tLangkah", totalLangkah);
        e.putInt("tTamat", tamatKali);
        e.putInt("bugar", bugar);
        e.putInt("lencana", lencana);
        e.putInt("tDengar", totalDengar);
        e.putInt("dunia", (dunia >= 0 && dunia < 4) ? dunia : -1);
        for (int i = 0; i < 4; i++) {
            e.putBoolean("k" + i, kristal[i]);
            e.putBoolean("s" + i, punyaSenjata[i]);
            e.putInt("p" + i, progresDunia[i]);
        }
        e.apply();
    }

    private void muatSimpanan() {
        SharedPreferences p = pref();
        maxHp = p.getInt("maxHp", 40);
        hp = Math.max(1, Math.min(maxHp, p.getInt("hp", maxHp)));
        koin = p.getInt("koin", 30);
        obat = p.getInt("obat", 2);
        obatBesar = p.getInt("obatBesar", 0);
        senjata = Math.max(0, Math.min(3, p.getInt("senjata", 0)));
        bonusAtk = p.getInt("bonusAtk", 0);
        bukuDibaca = p.getInt("buku", 0);
        level = Math.max(1, Math.min(MAX_LEVEL, p.getInt("level", 1)));
        xp = p.getInt("xp", 0);
        asahLv = Math.max(0, Math.min(MAX_ASAH, p.getInt("asah", 0)));
        jaket = p.getBoolean("jaket", false);
        zirah = p.getBoolean("zirah", false);
        jimat = p.getBoolean("jimat", false);
        sepatu = p.getBoolean("sepatu", false);
        totalMusuh = p.getInt("tMusuh", 0);
        totalMati = p.getInt("tMati", 0);
        totalLangkah = p.getInt("tLangkah", 0);
        tamatKali = p.getInt("tTamat", 0);
        bugar = Math.max(0, Math.min(3, p.getInt("bugar", 0)));
        lencana = p.getInt("lencana", 0);
        totalDengar = p.getInt("tDengar", 0);
        for (int i = 0; i < 4; i++) {
            kristal[i] = p.getBoolean("k" + i, false);
            punyaSenjata[i] = p.getBoolean("s" + i, i == 0);
            progresDunia[i] = Math.max(0, Math.min(LANGKAH, p.getInt("p" + i, 0)));
        }
        if (!punyaSenjata[senjata]) senjata = 0;
    }

    // ===================== UTILITAS GAME =====================
    private int atkTotal() {
        return ATK_SENJATA[senjata] + bonusAtk + asahLv + (level - 1) / 2 + (bugarAktif ? 2 : 0);
    }

    private int jumlahKristal() {
        int c = 0;
        for (boolean k : kristal) if (k) c++;
        return c;
    }

    private int jumlahSenjata() {
        int c = 0;
        for (boolean s : punyaSenjata) if (s) c++;
        return c;
    }

    private String permukaan() {
        return (dunia >= 0 && dunia < 4) ? PERMUKAAN_DUNIA[dunia] : "lk_rumput";
    }

    private boolean sudahPunya(int i) {
        switch (i) {
            case 0:
            case 1:
            case 2:
                return punyaSenjata[i + 1];
            case 3:
                return obat >= 9;
            case 4:
                return jaket;
            case 5:
                return zirah;
            case 6:
                return obatBesar >= 9;
            case 7:
                return jimat;
            default:
                return sepatu;
        }
    }

    private void setProgres(int p) {
        progres = Math.max(0, Math.min(LANGKAH, p));
        if (dunia >= 0 && dunia < 4) progresDunia[dunia] = progres;
    }

    /** Tambah koin (jimat keberuntungan menambah 25 persen). Mengembalikan jumlah yang benar-benar didapat. */
    private int tambahKoin(int c) {
        if (jimat) c = c * 125 / 100;
        koin += c;
        return c;
    }

    /** Beri XP dan naikkan level kalau cukup. t = waktu suara (ms). Mengembalikan waktu berikutnya. */
    private int beriXp(int x, int t) {
        if (level >= MAX_LEVEL) return t;
        xp += x;
        n("Kamu mendapat " + x + " XP.");
        while (level < MAX_LEVEL && xp >= perluXp()) {
            xp -= perluXp();
            level++;
            maxHp += 6;
            hp = Math.min(maxHp, hp + 6 + maxHp / 3);
            nanti("powerup", t, 0.8f);
            nanti("bong", t + 500, 0.7f);
            n("NAIK LEVEL! Sekarang level " + level + ". HP maksimal " + maxHp
                    + ", serangan " + atkTotal() + ". Sebagian HP pulih.");
            t += 1100;
        }
        if (level >= MAX_LEVEL) xp = 0;
        return t;
    }

    // ===================== DISPATCH TOMBOL =====================
    private void jalankan(int id, int arg) {
        if (id == A_HUB || id == A_BATAL || id == A_DG_LANJUT) play("kembali"); else play("klik");
        switch (id) {
            case A_BARU:
                if (adaSimpan() && layar == S_MENU) konfirmasiBaru(); else mulaiBaru();
                break;
            case A_YA: mulaiBaru(); break;
            case A_BATAL: batal(); break;
            case A_LANJUT: lanjut(); break;
            case A_CARA: caraMain(); break;
            case A_STAT: statistik(); break;
            case A_VOLUME: ubahVolume(); break;
            case A_KELUAR: hentikanAmbien(); finish(); break;
            case A_MENU: keMenu(); break;
            case A_JELAJAH: jelajahDesa(); break;
            case A_TOKO: keToko(); break;
            case A_PERPUS: perpustakaan(); break;
            case A_INAP: keInap(); break;
            case A_KAMAR: tidur(false); break;
            case A_MEWAH: tidur(true); break;
            case A_KABAR: kabar(); break;
            case A_SULIT: ubahKesulitan(); break;
            case A_PORTAL: kePortal(); break;
            case A_ALTAR: altar(); break;
            case A_STATUS: status(); break;
            case A_GANTI:
                if (layar == S_BATTLE) gantiSenjataBattle(); else gantiSenjata();
                break;
            case A_OBAT: pakaiObatLuar(false); break;
            case A_OBATBESAR: pakaiObatLuar(true); break;
            case A_HUB: kembaliKeHub(); break;
            case A_PERGI: pergi(arg); break;
            case A_PULANG: pulang(); break;
            case A_ARENA: mulaiArena(); break;
            case A_PANDAI: kePandai(); break;
            case A_ASAH: asah(); break;
            case A_MAJU: maju(false); break;
            case A_SELINAP: maju(true); break;
            case A_RUANG: ruangKristal(); break;
            case A_DENGAR: dengarkan(); break;
            case A_DG_OBAT: dagangBeli(false); break;
            case A_DG_BESAR: dagangBeli(true); break;
            case A_DG_LANJUT: keluarDagang(); break;
            case A_SERANG: serang(false); break;
            case A_KUAT: serang(true); break;
            case A_JURUS: jurus(); break;
            case A_NAPAS: napas(); break;
            case A_TAHAN: bertahanAksi(); break;
            case A_MINUM: minumObat(false); break;
            case A_MINUMBESAR: minumObat(true); break;
            case A_KABUR: kabur(); break;
            case A_BELI: beli(arg); break;
            default: break;
        }
    }

    // ===================== MENU =====================
    private void keMenu() {
        try {
            if (bermain) simpan();
        } catch (Exception ignore) {
        }
        hentikanAmbien();
        layar = S_MENU;
        dunia = -1;
        musuh = null;
        lawanFinal = false;
        arena = false;
        bugarAktif = false;
        nanti("bong", 200, 0.6f);
        n(SAPAAN);
        selesai(500);
    }

    private void batal() {
        layar = S_MENU;
        nanti("menu_tutup", 100, 0.6f);
        n("Kembali ke menu utama.");
        selesai(400);
    }

    private void konfirmasiBaru() {
        layar = S_KONFIRM;
        nanti("bong", 100, 0.6f);
        n("Memulai permainan baru akan menghapus simpananmu yang sekarang. Yakin?");
        selesai(700);
    }

    private void ubahVolume() {
        volIdx = (volIdx + 1) % 3;
        try {
            pref().edit().putInt("vol", volIdx).apply();
        } catch (Exception ignore) {
        }
        play("bong", 0.8f);
        n("Volume suara: " + NAMA_VOL[volIdx] + ".");
        selesai(500);
    }

    private void ubahKesulitan() {
        kesulitan = (kesulitan + 1) % 3;
        try {
            pref().edit().putInt("sulit", kesulitan).apply();
        } catch (Exception ignore) {
        }
        play("bong", 0.8f);
        String ket = kesulitan == 0 ? "Musuh lebih lemah."
                : kesulitan == 1 ? "Seimbang."
                : "Musuh lebih kuat, tetapi koin dan XP lebih banyak.";
        n("Kesulitan: " + NAMA_SULIT[kesulitan] + ". " + ket);
        selesai(700);
    }

    private void statistik() {
        layar = S_STAT;
        nanti("buku_buka", 0, 0.7f);
        if (!bermain && adaSimpan()) muatSimpanan();
        if (!bermain && !adaSimpan()) {
            n("Belum ada data permainan. Mulailah petualangan baru dulu.");
        } else {
            n("Level " + level + ". Kristal " + jumlahKristal() + " dari 4. Koin " + koin + ".");
            n("Musuh dikalahkan: " + totalMusuh + ". Kali tumbang: " + totalMati
                    + ". Langkah ditempuh: " + totalLangkah + ".");
            n("Petualangan ditamatkan: " + tamatKali + " kali.");
            int jml = 0;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < LENCANA.length; i++) {
                if ((lencana & (1 << i)) != 0) {
                    if (sb.length() > 0) sb.append(", ");
                    sb.append(LENCANA[i]);
                    jml++;
                }
            }
            n("Pencapaian terbuka: " + jml + " dari " + LENCANA.length + (jml > 0 ? ". " + sb + "." : "."));
        }
        selesai(600);
    }

    private boolean syaratLencana(int i) {
        switch (i) {
            case 0: return totalLangkah >= 1;
            case 1: return totalMusuh >= 20;
            case 2: return totalMusuh >= 100;
            case 3: return jumlahKristal() >= 1;
            case 4: return jumlahKristal() >= 4;
            case 5: return level >= 10;
            case 6: return asahLv >= MAX_ASAH;
            case 7: return koin >= 500;
            case 8: return tamatKali >= 1;
            case 9: return bukuDibaca >= PETUNJUK.length;
            case 10: return totalMati >= 5;
            default: return totalDengar >= 10;
        }
    }

    /** Memeriksa pencapaian baru, menambahkannya ke narasi, dan mengembalikan jumlahnya. */
    private int cekLencana() {
        int baru = 0;
        for (int i = 0; i < LENCANA.length; i++) {
            if ((lencana & (1 << i)) == 0 && syaratLencana(i)) {
                lencana |= (1 << i);
                n("Pencapaian terbuka: " + LENCANA[i] + ".");
                baru++;
            }
        }
        return baru;
    }

    private void caraMain() {
        play("buku_buka", 0.8f);
        nanti("buku_balik", 400, 0.8f);
        n("Tujuanmu: kumpulkan empat keping kristal dari Kastil Besi, Rumah Tua, Stasiun Antariksa, dan Hutan Salju, "
                + "lalu bawa ke Altar Kristal di desa untuk menghadapi Raja Kegelapan.");
        n("Di dunia petualangan, tekan Maju untuk melangkah. Setelah " + LANGKAH + " langkah, ruang kristal terbuka dan penjaganya menunggumu. "
                + "Kemajuanmu di tiap dunia tersimpan, jadi pulang atau tumbang tidak membuatmu mengulang dari nol.");
        n("Sebelum melangkah, tekan Dengarkan Sekitar. Dentang logam berarti musuh, denting koin berarti harta, "
                + "gemericik air berarti mata air penyembuh. Selinap Pelan-pelan bisa melewati musuh yang sudah kamu dengar.");
        n("Saat bertarung kamu bisa menyerang, menyerang kuat (lebih sakit tetapi bisa meleset), bertahan (luka berkurang setengah), "
                + "minum obat, atau kabur. Setiap pukulan yang kena mengisi Energi. Tiga Energi untuk Jurus Pamungkas yang tidak pernah meleset, "
                + "dua Energi untuk Napas Pemulih. Penjaga akan mengamuk saat HP-nya tinggal setengah.");
        n("Kalahkan musuh untuk mendapat XP dan naik level. Berlatih di Arena Latihan, asah senjata di Pandai Besi, "
                + "belanja di toko, dan baca buku di perpustakaan.");
        n("Kenali tempat dari suaranya: langkah di beton berarti kastil atau stasiun, karpet berarti rumah tua, salju berarti hutan. "
                + "Serangan musuh datang dari kiri atau kanan.");
        selesai(1200);
    }

    private void mulaiBaru() {
        if (!bermain && adaSimpan()) {
            // pertahankan rekor yang berlaku lintas permainan
            lencana = pref().getInt("lencana", 0);
            tamatKali = pref().getInt("tTamat", 0);
        }
        hp = 40;
        maxHp = 40;
        koin = 30;
        obat = 2;
        obatBesar = 0;
        senjata = 0;
        bonusAtk = 0;
        bukuDibaca = 0;
        level = 1;
        xp = 0;
        asahLv = 0;
        energi = 0;
        punyaSenjata = new boolean[]{true, false, false, false};
        kristal = new boolean[4];
        progresDunia = new int[4];
        jaket = false;
        zirah = false;
        jimat = false;
        sepatu = false;
        totalMusuh = 0;
        totalMati = 0;
        totalLangkah = 0;
        totalDengar = 0;
        bugar = 0;
        bugarAktif = false;
        dunia = -1;
        progres = 0;
        musuh = null;
        lawanFinal = false;
        arena = false;
        acaraTersimpan = -1;
        bermain = true;
        layar = S_HUB;
        hentikanAmbien();
        play("powerup", 0.8f, 1f, 0f);
        nanti("pintu_tutup", 500, 0.7f);
        nanti("lk_rumput", 1200, 0.7f);
        n("Kamu terbangun di Desa Awal. Kristal Cahaya yang menjaga dunia telah pecah menjadi empat keping, "
                + "tersebar ke Kastil Besi, Rumah Tua, Stasiun Antariksa, dan Hutan Salju. "
                + "Kumpulkan semuanya, lalu bawa ke altar di desa.");
        n("Kamu hanya punya sebuah pisau, 30 koin, dan dua obat. Berlatihlah di Arena Latihan untuk naik level, "
                + "berbelanja di toko, atau membaca buku di perpustakaan sebelum berangkat.");
        simpan();
        selesai(1800);
    }

    private void lanjut() {
        muatSimpanan();
        bermain = true;
        musuh = null;
        lawanFinal = false;
        arena = false;
        acaraTersimpan = -1;
        energi = 0;
        bugarAktif = false;
        hentikanAmbien();
        int d = pref().getInt("dunia", -1);
        play("powerup", 0.7f, 1f, 0f);
        nanti("pintu_tutup", 400, 0.7f);
        if (d >= 0 && d < 4) {
            dunia = d;
            progres = progresDunia[d];
            layar = S_DUNGEON;
            if (d == 2) ambien("mesin", 0.3f);
            n("Permainan dilanjutkan. Kamu masih berada di " + NAMA_DUNIA[d] + ", langkah " + progres
                    + " dari " + LANGKAH + ".");
        } else {
            dunia = -1;
            progres = 0;
            layar = S_HUB;
            n("Permainan dilanjutkan. Kamu berada di Desa Awal dengan " + jumlahKristal() + " dari 4 kristal.");
        }
        selesai(1100);
    }

    // ===================== DESA =====================
    private void kembaliKeHub() {
        layar = S_HUB;
        nanti("menu_tutup", 150, 0.6f);
        n("Kamu kembali ke tengah desa.");
        selesai(400);
    }

    private void jelajahDesa() {
        String[] perm = {"lk_rumput", "lk_kayu", "lk_salju"};
        String[] teks = {"Kamu menyusuri jalan setapak berumput.", "Kamu menyeberangi jembatan kayu desa.",
                "Kamu berjalan di tepi desa yang bertabur salju."};
        int i = rnd.nextInt(3);
        langkah(perm[i], 4, 0, 0.8f);
        n(teks[i]);
        int tunggu = 2300;
        int r = rnd.nextInt(100);
        if (r < 30) {
            int c = tambahKoin(3 + rnd.nextInt(6));
            nanti("koin", 1500);
            n("Kamu menemukan " + c + " koin di tanah.");
        } else if (r < 50) {
            nanti("bong", 1500, 0.6f);
            n("Seorang penduduk berbisik: " + PETUNJUK[rnd.nextInt(PETUNJUK.length)]);
        } else if (r < 60 && obat < 9) {
            obat++;
            nanti("item_jatuh", 1500);
            n("Seorang nenek memberimu sebuah obat. Jumlah obat: " + obat + ".");
        } else if (r < 72) {
            nanti("irisan", 1500, 0.7f);
            nanti("hit_kayu", 1900, 0.6f);
            n("Seorang veteran tua melatihmu sebentar dengan pedang kayu.");
            int t = beriXp(6 + rnd.nextInt(5), 2300);
            tunggu = t + 800;
        } else {
            n("Desa tenang. Tidak ada yang terjadi.");
        }
        simpan();
        selesai(tunggu);
    }

    private void perpustakaan() {
        play("buku_buka");
        nanti("buku_balik", 600, 0.9f);
        nanti("buku_balik", 1100, 0.9f);
        nanti("buku_tutup", 1900);
        if (bukuDibaca < PETUNJUK.length) {
            n("Kamu membaca sebuah buku tua. " + PETUNJUK[bukuDibaca]);
            bukuDibaca++;
            bonusAtk++;
            nanti("powerup", 2200, 0.7f);
            n("Pengetahuan baru membuatmu lebih kuat. Serangan +1 untuk selamanya.");
            simpan();
            selesai(2900);
        } else {
            n("Kamu sudah membaca semua buku di perpustakaan ini.");
            selesai(2300);
        }
    }

    // ===================== PENGINAPAN =====================
    private void keInap() {
        layar = S_INAP;
        nanti("menu_buka", 100, 0.8f);
        nanti("pintu_tutup", 400, 0.5f);
        nanti("kain", 800, 0.5f);
        n("Penginapan Desa. Pemilik penginapan menyapamu dari balik meja. "
                + "Kamar biasa 8 koin memulihkan HP penuh. Kamar mewah 25 koin memulihkan HP penuh dan membuatmu bugar "
                + "untuk tiga pertarungan berikutnya: Energi awal 3 dan serangan +2. Mendengar kabar dari pemilik penginapan gratis. "
                + "Koinmu: " + koin + ".");
        selesai(1300);
    }

    private void tidur(boolean mewah) {
        int harga = mewah ? 25 : 8;
        if (koin < harga) {
            play("error");
            n("Koin tidak cukup. " + (mewah ? "Kamar mewah" : "Kamar biasa") + " harganya " + harga
                    + " koin, koinmu " + koin + ".");
            selesai(800);
            return;
        }
        koin -= harga;
        hp = maxHp;
        if (mewah) bugar = 3;
        // malam: bayar, naik tangga kayu, masuk kamar, tidur
        nanti("koin", 0, 0.7f);
        nanti("pintu_tutup", 500, 0.6f);
        langkah("lk_kayu", 3, 1100, 0.6f);
        nanti("derit", 2200, 0.7f);
        nanti("pintu_tutup", 2800, 0.7f);
        nanti("kain", 3400, 0.8f);
        nanti("kain", 3900, 0.5f);
        // pagi: bangun dan turun
        nanti("derit", 5000, 0.5f);
        nanti("kain", 5400, 0.8f);
        nanti("pintu_tutup", 5900, 0.6f);
        nanti("powerup", 6400, 0.7f);
        n("Kamu membayar " + harga + " koin, naik tangga kayu, dan masuk ke kamarmu. "
                + "Kamu tidur nyenyak sampai pagi. HP pulih penuh.");
        if (mewah) {
            n("Kamar mewah membuatmu sangat bugar. Tiga pertarungan berikutnya dimulai dengan Energi 3 dan serangan +2.");
        }
        simpan();
        selesai(7100);
    }

    private void kabar() {
        int[] belum = new int[4];
        int c = 0;
        for (int i = 0; i < 4; i++) {
            if (!kristal[i]) belum[c++] = i;
        }
        int d = c > 0 ? belum[rnd.nextInt(c)] : rnd.nextInt(4);
        nanti("kain", 0, 0.5f);
        nanti("bong", 700, 0.6f);
        n("Pemilik penginapan mendekat dan berbisik tentang " + NAMA_DUNIA[d] + ". " + KABAR[d] + " "
                + (kristal[d] ? "Kristal di sana sudah kamu ambil." : "Kristal di sana masih menunggumu."));
        selesai(1500);
    }

    private void keToko() {
        layar = S_SHOP;
        nanti("menu_buka", 100, 0.8f);
        nanti("koin", 450, 0.6f);
        n("Toko Desa. Penjual menyapamu dari balik meja kayu. Koinmu: " + koin + ".");
        selesai(900);
    }

    private void beli(int i) {
        if (sudahPunya(i)) {
            play("error");
            n((i == 3 || i == 6) ? "Tasmu penuh, maksimal 9." : "Kamu sudah memilikinya.");
            selesai(700);
            return;
        }
        if (koin < HARGA[i]) {
            play("error");
            n("Koin tidak cukup. Harganya " + HARGA[i] + " koin, koinmu " + koin + ".");
            selesai(800);
            return;
        }
        koin -= HARGA[i];
        play("koin");
        nanti("ok", 400, 0.8f);
        switch (i) {
            case 0:
            case 1:
            case 2:
                punyaSenjata[i + 1] = true;
                if (ATK_SENJATA[i + 1] > ATK_SENJATA[senjata]) {
                    senjata = i + 1;
                    suaraSenjata(senjata, 900);
                    n("Kamu membeli " + NAMA_SENJATA[i + 1] + " dan langsung memakainya. Serangan sekarang " + atkTotal() + ".");
                } else {
                    nanti("kulit", 900);
                    n("Kamu membeli " + NAMA_SENJATA[i + 1] + ". Senjata aktifmu tetap " + NAMA_SENJATA[senjata] + ".");
                }
                break;
            case 3:
                obat++;
                nanti("item_jatuh", 900);
                n("Obat masuk ke tasmu. Jumlah obat: " + obat + ".");
                break;
            case 4:
                jaket = true;
                maxHp += 10;
                hp += 10;
                nanti("kulit", 900);
                n("Kamu memakai jaket kulit. HP maksimal naik menjadi " + maxHp + ".");
                break;
            case 5:
                zirah = true;
                maxHp += 25;
                hp += 25;
                nanti("klik_logam", 900);
                nanti("panci", 1200, 0.6f);
                n("Kamu memasang zirah besi. HP maksimal naik menjadi " + maxHp + ".");
                break;
            case 6:
                obatBesar++;
                nanti("item_jatuh", 900);
                n("Obat Besar masuk ke tasmu. Jumlah obat besar: " + obatBesar + ".");
                break;
            case 7:
                jimat = true;
                nanti("powerup", 900, 0.6f, 1.3f, 0f);
                n("Jimat berkilau di lehermu. Semua koin yang kamu dapat bertambah 25 persen.");
                break;
            default:
                sepatu = true;
                nanti("kulit", 900);
                nanti("lk_kayu", 1300, 0.7f);
                n("Kamu memakai sepatu lincah. Kabur jadi lebih mudah dan jebakan lebih sering terhindar.");
                break;
        }
        simpan();
        selesai(1700);
    }

    private void suaraSenjata(int s, int mulai) {
        switch (s) {
            case 0:
                nanti("pisau_cabut", mulai);
                break;
            case 1:
                nanti("pedang_cabut", mulai);
                break;
            case 2:
                nanti("kulit", mulai);
                nanti("kapak", mulai + 400, 0.7f);
                break;
            default:
                nanti("powerup", mulai, 0.6f);
                nanti("laser_kecil", mulai + 400, 0.7f);
                break;
        }
    }

    private int senjataBerikut() {
        for (int i = 1; i < 4; i++) {
            int c = (senjata + i) % 4;
            if (punyaSenjata[c]) return c;
        }
        return senjata;
    }

    private void gantiSenjata() {
        int s = senjataBerikut();
        if (s == senjata) {
            play("error");
            n("Kamu hanya punya satu senjata.");
            selesai(500);
            return;
        }
        senjata = s;
        suaraSenjata(s, 0);
        n("Senjata aktif: " + NAMA_SENJATA[s] + ", serangan " + atkTotal() + ".");
        simpan();
        selesai(1000);
    }

    /** Ganti senjata di tengah pertarungan memakan satu giliran. */
    private void gantiSenjataBattle() {
        int s = senjataBerikut();
        if (s == senjata) {
            play("error");
            n("Kamu hanya punya satu senjata.");
            selesai(500);
            return;
        }
        senjata = s;
        bertahan = false;
        suaraSenjata(s, 0);
        n("Kamu berganti ke " + NAMA_SENJATA[s] + ", serangan " + atkTotal() + ".");
        lanjutGiliran(900);
    }

    /** Minum obat. Mengembalikan jumlah HP yang pulih, atau -1 kalau obat habis. */
    private int minum(boolean besar) {
        if (besar ? obatBesar <= 0 : obat <= 0) return -1;
        if (besar) obatBesar--; else obat--;
        int pulih = Math.min(besar ? 40 : 20, maxHp - hp);
        hp += pulih;
        nanti("kaca_ui", 0);
        nanti("powerup", 250, 0.6f, besar ? 1.0f : 1.2f, 0f);
        return pulih;
    }

    private void pakaiObatLuar(boolean besar) {
        if ((besar ? obatBesar : obat) <= 0 || hp >= maxHp) {
            play("error");
            n((besar ? obatBesar : obat) <= 0 ? "Kamu tidak punya obat itu." : "HP-mu sudah penuh.");
            selesai(500);
            return;
        }
        int pulih = minum(besar);
        n("Kamu meminum " + (besar ? "obat besar" : "obat") + " dan pulih " + pulih + " HP.");
        simpan();
        selesai(1000);
    }

    private void status() {
        play("kaca_ui");
        n("Status: Level " + level + (level < MAX_LEVEL ? ", XP " + xp + " dari " + perluXp() : ", level maksimal")
                + ". HP " + hp + " dari " + maxHp + ". Koin " + koin + ". Obat " + obat
                + ". Obat besar " + obatBesar + ". Kristal " + jumlahKristal() + " dari 4.");
        StringBuilder s = new StringBuilder("Senjata dimiliki: ");
        boolean pertama = true;
        for (int i = 0; i < 4; i++) {
            if (punyaSenjata[i]) {
                if (!pertama) s.append(", ");
                s.append(NAMA_SENJATA[i]);
                pertama = false;
            }
        }
        s.append(". Senjata aktif: ").append(NAMA_SENJATA[senjata]).append(", kekuatan serangan ").append(atkTotal())
                .append(". Tingkat asah ").append(asahLv).append(" dari ").append(MAX_ASAH).append(".");
        n(s.toString());
        StringBuilder x = new StringBuilder();
        if (jaket) x.append("jaket kulit");
        if (zirah) {
            if (x.length() > 0) x.append(", ");
            x.append("zirah besi");
        }
        if (jimat) {
            if (x.length() > 0) x.append(", ");
            x.append("jimat keberuntungan");
        }
        if (sepatu) {
            if (x.length() > 0) x.append(", ");
            x.append("sepatu lincah");
        }
        if (x.length() > 0) n("Perlengkapan: " + x + ".");
        if (bugar > 0) n("Kamu sedang bugar untuk " + bugar + " pertarungan berikutnya.");
        StringBuilder k = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            if (kristal[i]) {
                if (k.length() > 0) k.append(", ");
                k.append(NAMA_DUNIA[i]);
            }
        }
        n(k.length() == 0 ? "Belum ada kristal yang kamu dapat." : "Kristal didapat dari: " + k + ".");
        selesai(600);
    }

    // ===================== PANDAI BESI =====================
    private int biayaAsah() {
        return 20 + 15 * asahLv;
    }

    private void kePandai() {
        layar = S_PANDAI;
        nanti("menu_buka", 100, 0.8f);
        nanti("hit_logam", 500, 0.5f, 1.1f, -0.5f);
        nanti("hit_logam", 900, 0.5f, 1.0f, -0.5f);
        n("Bengkel Pandai Besi. Palu berdentang di atas landasan. "
                + (asahLv < MAX_ASAH
                ? "Tingkat asah senjatamu " + asahLv + " dari " + MAX_ASAH + ". Biaya asah berikutnya " + biayaAsah() + " koin."
                : "Senjatamu sudah diasah sampai tingkat tertinggi.")
                + " Koinmu: " + koin + ".");
        selesai(1500);
    }

    private void asah() {
        if (asahLv >= MAX_ASAH) {
            play("error");
            n("Senjatamu sudah diasah sampai tingkat tertinggi.");
            selesai(600);
            return;
        }
        int b = biayaAsah();
        if (koin < b) {
            play("error");
            n("Koin tidak cukup. Biayanya " + b + " koin, koinmu " + koin + ".");
            selesai(800);
            return;
        }
        koin -= b;
        asahLv++;
        nanti("hit_logam", 0, 0.9f);
        nanti("hit_logam", 350, 0.8f, 1.1f, 0f);
        nanti("hit_logam", 700, 0.9f, 0.95f, 0f);
        nanti("powerup", 1200, 0.6f);
        n("Pandai besi mengasah senjatamu. Tingkat asah " + asahLv + ", serangan sekarang " + atkTotal() + ".");
        simpan();
        selesai(1900);
    }

    // ===================== ARENA =====================
    private void mulaiArena() {
        arena = true;
        dunia = -1;
        progres = 0;
        nanti("menu_buka", 0, 0.7f);
        nanti("hit_lonceng", 250, 0.5f, 1f, 0f);
        n("Kamu melangkah ke Arena Latihan di tengah desa. Penonton bersorak dan seorang lawan masuk ke arena.");
        mulaiPertarungan(buatMusuh(rnd.nextInt(4), false), 900, false);
    }

    // ===================== PORTAL & DUNGEON =====================
    private void kePortal() {
        layar = S_PORTAL;
        nanti("menu_buka", 100, 0.8f);
        nanti("medan", 300, 0.5f);
        n("Portal berpendar di tengah alun-alun. Kristal terkumpul: " + jumlahKristal() + " dari 4. Pilih dunia tujuanmu.");
        selesai(1100);
    }

    private void pergi(int d) {
        dunia = d;
        progres = progresDunia[d];
        layar = S_DUNGEON;
        arena = false;
        acaraTersimpan = -1;
        play("powerup", 0.7f, 1.2f, 0f);
        switch (d) {
            case 0:
                nanti("hit_lonceng", 500, 0.8f, 0.8f, 0f);
                langkah("lk_beton", 3, 1300, 0.8f);
                n("Kamu melangkah ke Kastil Besi. Lonceng gerbang berdentang dan langkahmu bergema di lorong batu.");
                break;
            case 1:
                nanti("pintu_tutup", 500);
                nanti("derit", 1100, 0.8f);
                langkah("lk_karpet", 2, 1800, 0.6f);
                n("Pintu Rumah Tua menutup di belakangmu dengan derit panjang. Karpet tebal meredam langkah, tetapi papan lantai bisa berderit.");
                break;
            case 2:
                nanti("pintu_auto", 500);
                ambien("mesin", 0.3f);
                langkah("lk_beton", 3, 1300, 0.8f);
                n("Pintu otomatis stasiun terbuka dengan desis. Mesin pesawat mendengung pelan di kejauhan.");
                break;
            default:
                langkah("lk_salju", 4, 600, 0.9f);
                n("Salju berderak di bawah sepatumu. Kamu tiba di Hutan Salju.");
                break;
        }
        if (progres > 0) {
            n("Kamu melanjutkan dari langkah " + progres + " dari " + LANGKAH + ".");
        }
        selesai(2400);
    }

    private void pulang() {
        hentikanAmbien();
        nanti("pintu_tutup", 200, 0.8f);
        langkah("lk_rumput", 3, 700, 0.8f);
        n("Kamu memutuskan pulang ke desa. Kemajuanmu di dunia tadi tersimpan, jadi kamu bisa melanjutkannya nanti.");
        simpan();
        dunia = -1;
        progres = 0;
        acaraTersimpan = -1;
        layar = S_HUB;
        simpan();
        selesai(1900);
    }

    /** Menentukan kejadian berikutnya. selinap = true membuat musuh lebih jarang muncul. */
    private int gulirAcara(boolean selinap) {
        int pm = selinap ? 12 : 30;
        int r = rnd.nextInt(100);
        if (r < pm) return E_MUSUH;
        r -= pm;
        if (r < 14) return E_PETI;
        r -= 14;
        if (r < 8) return E_JEBAKAN;
        r -= 8;
        if (r < 12) return E_TEMUAN;
        r -= 12;
        if (r < 8) return E_MATAAIR;
        r -= 8;
        if (r < 6) return E_DAGANG;
        r -= 6;
        if (r < 5) return E_PINTAS;
        return E_TENANG;
    }

    private void dengarkan() {
        totalDengar++;
        if (acaraTersimpan < 0) acaraTersimpan = gulirAcara(false);
        float pan = rnd.nextBoolean() ? -0.6f : 0.6f;
        String arah = pan < 0 ? "kiri" : "kanan";
        nanti("kain", 0, 0.4f);
        String teks;
        switch (acaraTersimpan) {
            case E_MUSUH:
                nanti(SUARA_MUSUH[dunia], 600, 0.6f, 0.9f, pan);
                nanti(SUARA_MUSUH[dunia], 1100, 0.5f, 0.85f, pan);
                teks = "Kamu menahan napas dan mendengar dentang serta langkah berat dari sebelah " + arah
                        + ". Sepertinya ada musuh di depan.";
                break;
            case E_PETI:
                nanti("kunci", 700, 0.6f, 1f, pan);
                teks = "Terdengar bunyi logam berdenting pelan dari sebelah " + arah + ". Mungkin ada peti.";
                break;
            case E_JEBAKAN:
                nanti(JEBAKAN_SUARA[dunia], 700, 0.35f, 1f, pan);
                teks = "Terdengar bunyi mencurigakan, seperti mekanisme yang siap menyala. Hati-hati, mungkin ada jebakan.";
                break;
            case E_TEMUAN:
                nanti("koin", 700, 0.6f, 1f, pan);
                teks = "Ada denting koin samar dari sebelah " + arah + ".";
                break;
            case E_MATAAIR:
                nanti("kaca_ui", 700, 0.6f, 1f, pan);
                teks = "Terdengar gemericik air yang menenangkan. Mungkin ada mata air.";
                break;
            case E_DAGANG:
                nanti("kain", 700, 0.6f, 1f, pan);
                nanti("koin", 1100, 0.5f, 1f, pan);
                teks = "Terdengar roda berderak dan denting koin. Mungkin ada pedagang keliling.";
                break;
            case E_PINTAS:
                nanti("medan", 700, 0.4f, 1f, pan);
                teks = "Ada hembusan angin aneh dari celah di dinding. Mungkin ada jalan pintas.";
                break;
            default:
                teks = "Tidak ada suara mencurigakan. Jalan di depan tampak aman.";
                break;
        }
        n(teks);
        selesai(2000);
    }

    private void maju(boolean selinap) {
        langkah(permukaan(), 3, 0, selinap ? 0.4f : 0.9f);
        if (selinap && rnd.nextInt(100) < 40) {
            n("Kamu bergerak sangat pelan dan hampir tidak maju. Tidak ada yang mendengarmu.");
            selesai(1300);
            return;
        }
        setProgres(progres + 1);
        totalLangkah++;
        boolean dariDengar = acaraTersimpan >= 0;
        int acara = dariDengar ? acaraTersimpan : -1;
        acaraTersimpan = -1;
        if (dunia == 1 && rnd.nextInt(100) < (selinap ? 10 : 25)) {
            nanti("derit", 700, selinap ? 0.6f : 1f);
            n("Papan lantai berderit! Penghuni rumah terbangun dan menyerangmu lebih dulu.");
            mulaiPertarungan(buatMusuh(dunia, false), 1500, true);
            return;
        }
        if (acara < 0) acara = gulirAcara(selinap);
        if (acara == E_MUSUH && dariDengar && selinap && rnd.nextInt(100) < 50) {
            n("Berkat pendengaranmu, kamu menyelinap melewati musuh tanpa ketahuan.");
            selesai(1500);
            return;
        }
        switch (acara) {
            case E_MUSUH:
                n("Ada sesuatu yang bergerak di depanmu.");
                mulaiPertarungan(buatMusuh(dunia, false), 1100, false);
                break;
            case E_PETI:
                peti();
                break;
            case E_JEBAKAN:
                jebakan();
                break;
            case E_TEMUAN:
                temuan();
                break;
            case E_MATAAIR:
                mataAir();
                break;
            case E_DAGANG:
                dagang();
                break;
            case E_PINTAS:
                pintas();
                break;
            default:
                tenang();
                break;
        }
    }

    private void peti() {
        nanti("item_jatuh", 1100, 0.8f);
        nanti("kunci", 1500);
        String awal = "Kamu menemukan " + PETI[dunia] + " yang terkunci, lalu membukanya. ";
        int r = rnd.nextInt(100);
        if (r < 25 && obat < 9) {
            obat++;
            nanti("kulit", 2100);
            n(awal + "Isinya sebuah obat.");
        } else if (r < 40 && obatBesar < 9) {
            obatBesar++;
            nanti("kulit", 2100);
            n(awal + "Isinya sebuah obat besar!");
        } else {
            int c = tambahKoin(8 + rnd.nextInt(13));
            nanti("koin", 2100);
            n(awal + "Isinya " + c + " koin.");
        }
        selesai(2800);
    }

    private void jebakan() {
        if (sepatu && rnd.nextInt(100) < 35) {
            nanti(JEBAKAN_SUARA[dunia], 1100, 0.5f);
            nanti("kain", 1300, 0.8f);
            n("Kamu mendengar jebakan menyala, tetapi sepatu lincahmu membuatmu melompat menghindar tepat waktu.");
            selesai(2300);
            return;
        }
        int d = 3 + rnd.nextInt(5);
        hp = Math.max(1, hp - d);
        nanti(JEBAKAN_SUARA[dunia], 1100, 0.9f);
        n(JEBAKAN_TEKS[dunia] + " Kamu kehilangan " + d + " HP.");
        selesai(2300);
    }

    private void temuan() {
        int c = tambahKoin(5 + rnd.nextInt(8));
        nanti("koin", 1100);
        n(TEMUAN_TEKS[dunia] + " Kamu mendapat " + c + " koin.");
        selesai(2000);
    }

    private void tenang() {
        nanti(TENANG_SUARA[dunia], 1100, 0.8f);
        n(TENANG_TEKS[dunia]);
        selesai(2300);
    }

    private void mataAir() {
        int pulih = Math.min(10 + rnd.nextInt(11), maxHp - hp);
        hp += pulih;
        nanti("kaca_ui", 1100, 0.8f);
        nanti("powerup", 1500, 0.5f, 1.3f, 0f);
        n("Kamu menemukan mata air jernih dan meminumnya. "
                + (pulih > 0 ? "Kamu pulih " + pulih + " HP." : "Segar sekali, walau HP-mu sudah penuh."));
        selesai(2300);
    }

    private void pintas() {
        if (progres >= LANGKAH) {
            tenang();
            return;
        }
        setProgres(progres + 1);
        nanti("medan", 1100, 0.4f);
        nanti("kain", 1500, 0.7f);
        langkah(permukaan(), 2, 1800, 0.8f);
        n("Kamu menemukan celah rahasia di dinding dan menembusnya. Jalan pintas! Kamu maju satu langkah lagi.");
        selesai(2600);
    }

    private void dagang() {
        layar = S_DAGANG;
        nanti("kain", 1100, 0.8f);
        nanti("koin", 1500, 0.7f);
        n("Seorang pedagang keliling menyapamu dari balik tumpukan karung. Dia menawarkan obat dengan harga bersahabat. Koinmu: "
                + koin + ".");
        selesai(2100);
    }

    private void dagangBeli(boolean besar) {
        int harga = besar ? HARGA_DG_BESAR : HARGA_DG_OBAT;
        int punya = besar ? obatBesar : obat;
        if (punya >= 9) {
            play("error");
            n("Tasmu penuh, maksimal 9.");
            selesai(600);
            return;
        }
        if (koin < harga) {
            play("error");
            n("Koin tidak cukup. Harganya " + harga + " koin, koinmu " + koin + ".");
            selesai(800);
            return;
        }
        koin -= harga;
        if (besar) obatBesar++; else obat++;
        play("koin");
        nanti("item_jatuh", 400);
        n("Kamu membeli " + (besar ? "obat besar" : "obat") + ". Koinmu sekarang " + koin + ".");
        selesai(1000);
    }

    private void keluarDagang() {
        layar = S_DUNGEON;
        nanti("menu_tutup", 100, 0.6f);
        langkah(permukaan(), 2, 400, 0.7f);
        n("Kamu berpamitan pada pedagang dan melanjutkan perjalanan.");
        selesai(1300);
    }

    private void ruangKristal() {
        ambien("medan", 0.4f);
        switch (dunia) {
            case 0:
                nanti("hit_pelat", 0, 0.8f, 0.7f, 0f);
                break;
            case 1:
                nanti("pintu_tutup", 0);
                break;
            case 2:
                nanti("pintu_auto", 0);
                break;
            default:
                nanti("hit_kayu", 0, 0.9f, 0.7f, 0f);
                break;
        }
        n("Kamu memasuki ruang kristal. Cahaya berdenyut di tengah ruangan, dan penjaganya bangkit.");
        mulaiPertarungan(buatMusuh(dunia, true), 900, false);
    }

    // ===================== PERTARUNGAN =====================
    private Musuh buatMusuh(int d, boolean boss) {
        duniaMusuh = d;
        int v = rnd.nextInt(3);
        Musuh m;
        switch (d) {
            case 0:
                if (boss) {
                    m = new Musuh("Raja Besi", 60, 9, 60, 60, "hit_lonceng", "hit_pelat", true);
                } else if (v == 0) {
                    m = new Musuh("Ksatria Berkarat", 22, 5, 12, 12, "hit_logam", "hit_pelat", false);
                } else if (v == 1) {
                    m = new Musuh("Zirah Hidup", 30, 7, 16, 16, "hit_pelat", "hit_logam", false);
                } else {
                    m = new Musuh("Penjaga Gerbang", 26, 6, 14, 14, "hit_logam", "hit_lonceng", false);
                }
                break;
            case 1:
                if (boss) {
                    m = new Musuh("Nyonya Rumah", 52, 8, 55, 55, "irisan", "kaca_sedang", true);
                } else if (v == 0) {
                    m = new Musuh("Pencuri Bayangan", 18, 5, 12, 12, "irisan", "kain", false);
                } else if (v == 1) {
                    m = new Musuh("Boneka Kayu", 26, 6, 15, 15, "hit_kayu", "hit_kayu", false);
                } else {
                    m = new Musuh("Hantu Pelayan", 20, 5, 13, 13, "kaca_ringan", "kain", false);
                }
                break;
            case 2:
                if (boss) {
                    m = new Musuh("Komputer Inti", 68, 10, 70, 70, "laser_retro", "ledakan", true);
                } else if (v == 0) {
                    m = new Musuh("Drone Penjaga", 20, 6, 14, 14, "laser_kecil", "ledakan", false);
                } else if (v == 1) {
                    m = new Musuh("Robot Berat", 34, 8, 20, 20, "laser_besar", "ledakan", false);
                } else {
                    m = new Musuh("Penyusup Alien", 24, 6, 15, 15, "laser_retro", "ledakan", false);
                }
                break;
            default:
                if (boss) {
                    m = new Musuh("Raksasa Salju", 64, 9, 60, 60, "hit_pukul", "hit_kayu", true);
                } else if (v == 0) {
                    m = new Musuh("Golem Kayu", 26, 6, 14, 14, "hit_kayu", "hit_kayu", false);
                } else if (v == 1) {
                    m = new Musuh("Golem Es", 32, 7, 18, 18, "kaca_ringan", "kaca_sedang", false);
                } else {
                    m = new Musuh("Serigala Salju", 22, 6, 13, 13, "irisan", "kain", false);
                }
                break;
        }
        // 12 persen musuh biasa berubah menjadi elit: lebih kuat, hadiah dua kali lipat
        if (!boss && rnd.nextInt(100) < 12) {
            m = new Musuh("Elit " + m.nama, m.hp * 3 / 2, m.atk + 2, m.koin * 2, m.xp * 2, m.hit, m.mati, false);
        }
        return skala(m);
    }

    /** Menyesuaikan kekuatan musuh dengan tingkat kesulitan. */
    private Musuh skala(Musuh m) {
        int pct = PERSEN_SULIT[kesulitan];
        if (pct == 100) return m;
        int koinBaru = kesulitan == 2 ? m.koin * 125 / 100 : m.koin;
        int xpBaru = kesulitan == 2 ? m.xp * 125 / 100 : m.xp;
        return new Musuh(m.nama, Math.max(1, m.hp * pct / 100), Math.max(1, m.atk * pct / 100),
                koinBaru, xpBaru, m.hit, m.mati, m.boss);
    }

    private Musuh buatFinal() {
        duniaMusuh = -1;
        return skala(new Musuh("Raja Kegelapan", 140, 14, 0, 120, "hit_pukul", "ledakan", true));
    }

    private void mulaiPertarungan(Musuh m, int mulai, boolean musuhDulu) {
        musuh = m;
        layar = S_BATTLE;
        bertahan = false;
        bugarAktif = bugar > 0;
        if (bugarAktif) bugar--;
        energi = bugarAktif ? 3 : 1;
        if (m.boss) {
            nanti("hit_lonceng", mulai, 0.9f, 0.7f, 0f);
            nanti("ledakan", mulai + 100, 0.4f, 0.6f, 0f);
            n("Penjaga muncul: " + m.nama + "! HP " + m.hp + ".");
        } else if (m.nama.startsWith("Elit ")) {
            nanti("hit_lonceng", mulai, 0.5f, 0.8f, 0f);
            n("Musuh elit muncul: " + m.nama + ". HP " + m.hp + ". Hadiahnya dua kali lipat.");
        } else {
            n("Musuh muncul: " + m.nama + ". HP " + m.hp + ".");
        }
        if (bugarAktif) n("Kamu bugar dan penuh semangat: Energi awal 3 dan serangan +2.");
        suaraSenjata(senjata, mulai + 500);
        int w = mulai + 1300;
        if (musuhDulu) {
            w = musuhMenyerang(w);
            if (hp <= 0) {
                kalah(w + 300);
                return;
            }
        }
        selesai(w + 200);
    }

    /** Musuh menyerang pada waktu tertentu (ms). Mengembalikan waktu selesai. */
    private int musuhMenyerang(int waktu) {
        if (rnd.nextInt(100) < 15) {
            nanti("kain", waktu, 0.8f);
            n(musuh.nama + " menyerang tetapi meleset.");
            bertahan = false;
            return waktu + 400;
        }
        int atkM = musuh.atk + (musuh.amuk ? 3 : 0);
        int d = atkM + rnd.nextInt(3);
        boolean krit = rnd.nextInt(100) < 10;
        if (krit) d = d * 3 / 2;
        if (bertahan) d = (d + 1) / 2;
        float pan = rnd.nextBoolean() ? -0.8f : 0.8f;
        nanti(musuh.hit, waktu, 1f, 1f, pan);
        if (musuh.boss) nanti("hit_lonceng", waktu + 100, 0.35f, 1f, pan);
        if (krit) nanti("hit_pukul", waktu + 150, 1f, 0.8f, pan);
        if (bertahan) nanti("klik_logam", waktu + 50, 0.8f, 1f, pan);
        hp -= d;
        n(musuh.nama + " menyerang dari sebelah " + (pan < 0 ? "kiri" : "kanan")
                + (krit ? " dengan telak" : "") + (bertahan ? ", tetapi kamu menahan sebagian" : "")
                + ". Kamu kehilangan " + d + " HP.");
        bertahan = false;
        return waktu + 650;
    }

    private void serang(boolean kuat) {
        bertahan = false;
        int peluang = kuat ? 70 : 95;
        int d = atkTotal() + rnd.nextInt(4);
        if (kuat) d = d * 2;
        if (duniaMusuh == 0 && !kuat && !musuh.boss) d = Math.max(1, d - 2);
        if (senjata == 3 && duniaMusuh == 2) d = d * 13 / 10;
        if (senjata == 3) {
            play(kuat ? "laser_besar" : "laser_kecil", 1f, 1f, rnd.nextBoolean() ? -0.3f : 0.3f);
        } else if (senjata == 2) {
            play("kapak");
        } else {
            play("irisan", 1f, kuat ? 0.85f : 1f, 0f);
        }
        int w;
        if (rnd.nextInt(100) < peluang) {
            musuh.hp -= d;
            energi = Math.min(MAX_ENERGI, energi + 1);
            String dampak = senjata == 0 ? "hit_pukul" : senjata == 1 ? "hit_logam" : senjata == 2 ? "hit_kayu" : null;
            if (dampak != null) nanti(dampak, 160, 0.8f);
            if (kuat) nanti("hit_pukul", 260, 1f, 0.75f, 0f);
            n((kuat ? "Serangan kuatmu menghantam " : "Seranganmu mengenai ") + musuh.nama + ": " + d + " kerusakan.");
            w = 750;
        } else {
            nanti("kain", 200, 0.8f);
            n(kuat ? "Serangan kuatmu meleset!" : "Seranganmu meleset.");
            w = 650;
        }
        lanjutGiliran(w);
    }

    private void jurus() {
        if (energi < 3) {
            play("error");
            n("Energimu belum cukup untuk Jurus Pamungkas.");
            selesai(500);
            return;
        }
        energi -= 3;
        bertahan = false;
        int d = (atkTotal() + rnd.nextInt(4)) * 3;
        musuh.hp -= d;
        play("powerup", 0.6f, 1.5f, 0f);
        if (senjata == 3) {
            nanti("laser_besar", 250, 1f, 0.9f, 0f);
        } else if (senjata == 2) {
            nanti("kapak", 250, 1f, 0.8f, 0f);
        } else {
            nanti("irisan", 250, 1f, 0.75f, 0f);
        }
        nanti("hit_pukul", 450, 1f, 0.7f, 0f);
        nanti("ledakan", 520, 0.45f, 1.2f, 0f);
        n("Jurus Pamungkas! Serangan dahsyatmu menghantam " + musuh.nama + ": " + d + " kerusakan.");
        lanjutGiliran(1300);
    }

    private void napas() {
        if (energi < 2) {
            play("error");
            n("Energimu belum cukup untuk Napas Pemulih.");
            selesai(500);
            return;
        }
        if (hp >= maxHp) {
            play("error");
            n("HP-mu sudah penuh.");
            selesai(500);
            return;
        }
        energi -= 2;
        bertahan = false;
        int pulih = Math.min(Math.max(10, maxHp / 4), maxHp - hp);
        hp += pulih;
        nanti("kaca_ui", 0);
        nanti("powerup", 250, 0.5f, 1.1f, 0f);
        n("Kamu menarik napas dalam dan memulihkan " + pulih + " HP.");
        lanjutGiliran(800);
    }

    private void bertahanAksi() {
        bertahan = true;
        energi = Math.min(MAX_ENERGI, energi + 1);
        play("klik_logam");
        nanti("kain", 120, 0.8f);
        n("Kamu mengangkat pertahanan, siap menahan serangan berikutnya. Energi bertambah.");
        lanjutGiliran(600);
    }

    private void minumObat(boolean besar) {
        int pulih = minum(besar);
        if (pulih < 0) {
            play("error");
            n("Kamu tidak punya obat itu.");
            selesai(500);
            return;
        }
        bertahan = false;
        n("Kamu meminum " + (besar ? "obat besar" : "obat") + " dan pulih " + pulih + " HP.");
        lanjutGiliran(700);
    }

    private void kabur() {
        int peluang = 65 + (sepatu ? 20 : 0);
        if (rnd.nextInt(100) < peluang) {
            for (int i = 0; i < 5; i++) nanti(permukaan(), i * 200, 0.9f, 1.25f, 0f);
            n(arena ? "Kamu melompat keluar dari arena."
                    : "Kamu berlari dan berhasil kabur dari " + musuh.nama + ".");
            musuh = null;
            bertahan = false;
            bugarAktif = false;
            layar = arena ? S_HUB : S_DUNGEON;
            arena = false;
            selesai(1400);
        } else {
            nanti(permukaan(), 0, 0.9f, 1.25f, 0f);
            n("Kamu gagal kabur!");
            lanjutGiliran(500);
        }
    }

    private void lanjutGiliran(int w) {
        if (musuh.hp <= 0) {
            menang(w);
            return;
        }
        if (musuh.boss && !musuh.amuk && musuh.hp * 2 <= musuh.hpMax) {
            musuh.amuk = true;
            nanti("hit_lonceng", w, 0.8f, 0.6f, 0f);
            nanti("ledakan", w + 150, 0.5f, 0.7f, 0f);
            n(musuh.nama + " meraung dan mengamuk! Serangannya jadi jauh lebih kuat.");
            w += 800;
        }
        w = musuhMenyerang(w);
        if (hp <= 0) {
            kalah(w + 300);
            return;
        }
        selesai(w + 300);
    }

    private void menang(int w) {
        Musuh m = musuh;
        totalMusuh++;
        if (m.boss) {
            nanti("ledakan", w);
            nanti("kaca_sedang", w + 400, 0.8f);
        } else {
            nanti(m.mati, w, 1f, 0.9f, 0f);
        }
        int k = m.koin + (m.koin > 0 ? rnd.nextInt(5) : 0);
        if (arena) k = k / 2;
        if (k > 0) k = tambahKoin(k);
        n(m.nama + " tumbang!" + (k > 0 ? " Kamu mendapat " + k + " koin." : ""));
        if (k > 0) nanti("koin", w + 700);
        int t = beriXp(m.xp, w + 1000);
        if (!m.boss && !arena && obat < 9 && rnd.nextInt(100) < 30) {
            obat++;
            nanti("item_jatuh", t);
            n("Musuh menjatuhkan sebuah obat.");
            t += 500;
        }
        if (senjata == 1) nanti("pedang_sarung", t);
        musuh = null;
        bertahan = false;
        bugarAktif = false;
        boolean dariArena = arena;
        arena = false;
        if (m.boss) {
            bossSelesai(t + 600);
            return;
        }
        layar = dariArena ? S_HUB : S_DUNGEON;
        selesai(t + 800);
    }

    private void bossSelesai(int w) {
        hentikanAmbien();
        if (lawanFinal) {
            lawanFinal = false;
            tamat(w);
            return;
        }
        boolean baru = !kristal[dunia];
        kristal[dunia] = true;
        progresDunia[dunia] = 0;
        hp = Math.min(maxHp, hp + 10);
        nanti("hit_lonceng", w, 0.8f, 1.2f, 0f);
        nanti("powerup", w + 600);
        nanti("ok", w + 1400);
        if (baru) {
            n("Kristal dari " + NAMA_DUNIA[dunia] + " bersinar di tanganmu! Kristal terkumpul: " + jumlahKristal()
                    + " dari 4. Cahayanya membawamu pulang ke desa dan memulihkan 10 HP.");
            if (obatBesar < 9) {
                obatBesar++;
                nanti("item_jatuh", w + 1900);
                n("Kamu juga menerima sebuah obat besar sebagai hadiah.");
            }
            if (jumlahKristal() == 4) n("Keempat kristal sudah lengkap! Pergilah ke Altar Kristal.");
        } else {
            n("Kamu sudah memiliki kristal dunia ini, tetapi kemenanganmu tetap membawa hadiah. "
                    + "Cahaya membawamu pulang ke desa dan memulihkan 10 HP.");
        }
        dunia = -1;
        progres = 0;
        acaraTersimpan = -1;
        layar = S_HUB;
        simpan();
        selesai(w + 2800);
    }

    private void kalah(int w) {
        hentikanAmbien();
        nanti("kaca_berat", w, 1f, 0.9f, 0f);
        nanti("error", w + 800);
        totalMati++;
        hp = Math.max(1, maxHp / 2);
        if (arena) {
            n("Kamu kalah di arena latihan. Pelatih membantumu bangun dan HP-mu pulih setengah. Tidak ada koin yang hilang.");
        } else {
            int hilang = koin / 3;
            koin -= hilang;
            n("HP-mu habis dan kamu tumbang. Penduduk desa menemukanmu dan membawamu pulang. "
                    + "Kamu kehilangan " + hilang + " koin, tetapi HP pulih setengah."
                    + (progresDunia[0] + progresDunia[1] + progresDunia[2] + progresDunia[3] > 0
                    ? " Kemajuanmu di dunia petualangan tetap tersimpan." : ""));
        }
        musuh = null;
        lawanFinal = false;
        bertahan = false;
        bugarAktif = false;
        arena = false;
        acaraTersimpan = -1;
        dunia = -1;
        progres = 0;
        layar = S_HUB;
        simpan();
        selesai(w + 1900);
    }

    // ===================== ALTAR & AKHIR =====================
    private void altar() {
        int k = jumlahKristal();
        if (k < 4) {
            play("medan", 0.6f);
            nanti("hit_lonceng", 500, 0.5f);
            n("Altar Kristal bergetar pelan. Ada empat cekungan kosong, dan baru " + k
                    + " yang terisi. Kumpulkan semua keping dulu.");
            selesai(1700);
            return;
        }
        lawanFinal = true;
        dunia = -1;
        ambien("medan", 0.45f);
        nanti("ledakan", 300, 0.8f);
        nanti("hit_lonceng", 900, 0.9f, 0.7f, 0f);
        n("Keempat kristal kamu letakkan di altar. Cahaya meledak, dan dari bayangan bangkit Raja Kegelapan!");
        mulaiPertarungan(buatFinal(), 1500, false);
    }

    private void tamat(int w) {
        layar = S_END;
        tamatKali++;
        nanti("ledakan", w);
        nanti("ledakan", w + 500, 0.9f);
        nanti("ledakan", w + 1100, 0.8f);
        nanti("kaca_berat", w + 1500);
        nanti("powerup", w + 2600);
        nanti("ok", w + 3300);
        n("Raja Kegelapan runtuh menjadi debu. Kristal Cahaya utuh kembali dan seluruh dunia bersinar.");
        n("Kamu menamatkan petualangan ini di level " + level + " dengan " + koin + " koin. TAMAT. Terima kasih sudah bermain! "
                + "Kamu boleh lanjut bermain untuk berlatih dan berburu harta, atau mulai petualangan baru dari awal.");
        simpan();
        selesai(w + 3700);
    }
}
