package com.rahmat.duniakristal;

/*
 * KRISTAL EMPAT DUNIA
 * Game petualangan audio, SINGLE CLASS, tanpa layout XML (semua tampilan dibuat lewat kode).
 *
 * CARA PASANG
 * 1. Ganti baris "package" di atas supaya sama dengan package aplikasimu.
 * 2. Salin semua file .mp3 dari audio-kristal.zip ke folder:  app/src/main/assets/
 *    (cadangan: boleh juga ke folder  Android/data/<package>/files/audio/  di penyimpanan HP)
 * 3. Di AndroidManifest.xml cukup daftarkan MainActivity sebagai activity LAUNCHER.
 *    Tidak perlu izin apa pun.
 *
 * Kalau ada file audio yang tidak ditemukan, game tetap jalan, hanya suara itu yang kosong.
 * Mau menambah audio baru? Cukup tambah satu baris reg("kunci", "nama-file") di siapkanAudio()
 * lalu pakai play("kunci") di bagian game yang diinginkan.
 */

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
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
import java.util.Map;
import java.util.Random;

public class MainActivity extends Activity {

    // ===================== KONSTANTA =====================
    private static final int S_LOAD = 0, S_MENU = 1, S_HUB = 2, S_DUNGEON = 3,
            S_BATTLE = 4, S_SHOP = 5, S_PORTAL = 6, S_END = 7;

    private static final int A_BARU = 1, A_LANJUT = 2, A_CARA = 3, A_KELUAR = 4, A_MENU = 5,
            A_JELAJAH = 10, A_TOKO = 11, A_PERPUS = 12, A_INAP = 13, A_PORTAL = 14,
            A_ALTAR = 15, A_STATUS = 16, A_GANTI = 17, A_OBAT = 18, A_HUB = 19,
            A_PERGI = 20, A_PULANG = 21,
            A_MAJU = 30, A_SELINAP = 31, A_RUANG = 32,
            A_SERANG = 40, A_KUAT = 41, A_TAHAN = 42, A_MINUM = 43, A_KABUR = 44,
            A_BELI = 50;

    private static final String[] NAMA_DUNIA = {"Kastil Besi", "Rumah Tua", "Stasiun Antariksa", "Hutan Salju"};
    private static final String[] PERMUKAAN_DUNIA = {"lk_beton", "lk_karpet", "lk_beton", "lk_salju"};
    private static final String[] NAMA_SENJATA = {"Pisau", "Pedang Baja", "Kapak Perang", "Pistol Laser"};
    private static final int[] ATK_SENJATA = {4, 7, 10, 14};

    private static final String[] NAMA_BARANG = {"Pedang Baja", "Kapak Perang", "Pistol Laser",
            "Obat (pulih 15 HP)", "Jaket Kulit (+10 HP maks)", "Zirah Besi (+25 HP maks)"};
    private static final int[] HARGA = {30, 60, 110, 10, 25, 70};

    private static final String[] PETUNJUK = {
            "Zirah musuh di Kastil Besi sangat keras. Serangan biasa kurang berguna di sana, jadi andalkan serangan kuat.",
            "Lantai Rumah Tua berderit kalau kamu berjalan cepat. Selinap pelan-pelan supaya penghuninya tidak terbangun.",
            "Mesin penjaga Stasiun Antariksa lemah terhadap tembakan laser. Pistol laser dijual di toko.",
            "Menahan serangan memotong lukamu setengahnya. Bertahan dulu, lalu balas menyerang."};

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

    private static final String SAPAAN =
            "Selamat datang di Kristal Empat Dunia, petualangan yang dimainkan dengan telinga. "
                    + "Dengarkan langkah kaki, pintu, dan dentang senjata untuk mengenali di mana kamu berada. "
                    + "Pakai headphone agar suara dari kiri dan kanan terasa.";

    // ===================== MUSUH =====================
    private static class Musuh {
        final String nama;
        int hp;
        final int atk;
        final int koin;
        final String hit;   // kunci suara saat musuh menyerang
        final String mati;  // kunci suara saat musuh tumbang
        final boolean boss;

        Musuh(String nama, int hp, int atk, int koin, String hit, String mati, boolean boss) {
            this.nama = nama;
            this.hp = hp;
            this.atk = atk;
            this.koin = koin;
            this.hit = hit;
            this.mati = mati;
            this.boss = boss;
        }
    }

    // ===================== STATE GAME =====================
    private int layar = S_LOAD;
    private int hp = 40, maxHp = 40, koin = 25, obat = 1, senjata = 0, bonusAtk = 0, bukuDibaca = 0;
    private boolean[] punyaSenjata = {true, false, false, false};
    private boolean[] kristal = new boolean[4];
    private boolean jaket = false, zirah = false;
    private int dunia = -1, progres = 0;
    private Musuh musuh;
    private boolean bertahan = false, lawanFinal = false, sibuk = true;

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
        handler = new Handler(Looper.getMainLooper());
        buatTampilan();
        siapkanAudio();
        layar = S_LOAD;
        tvNarasi.setText("Memuat suara permainan, mohon tunggu...");
        mulaiMuat = System.currentTimeMillis();
        handler.postDelayed(cekMuat, 250);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (pool != null) pool.autoPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pool != null) pool.autoResume();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        if (pool != null) {
            pool.release();
            pool = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (sibuk) return;
        if (layar == S_SHOP || layar == S_PORTAL) {
            play("kembali");
            kembaliKeHub();
        } else if (layar == S_BATTLE) {
            play("error");
        } else if (layar == S_DUNGEON) {
            play("error");
            n("Gunakan tombol Pulang ke Desa kalau ingin keluar dari dunia ini.");
            selesai(500);
        } else {
            super.onBackPressed();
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
                return 0xFF8E2A2A;
            case A_MINUM:
            case A_OBAT:
            case A_INAP:
                return 0xFF2E6B3E;
            case A_HUB:
            case A_PULANG:
            case A_MENU:
            case A_KELUAR:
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
            jalankan(t[0], t[1]);
        }
    };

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
        if (nar.length() > 0) tvNarasi.setText(nar.toString());
        nar.setLength(0);
        updStatus();
        handler.postDelayed(tampilTombol, Math.max(ms, 300));
    }

    private final Runnable tampilTombol = new Runnable() {
        @Override
        public void run() {
            render();
        }
    };

    private void updStatus() {
        if (layar == S_LOAD || layar == S_MENU) {
            tvStatus.setText("");
            return;
        }
        StringBuilder s = new StringBuilder();
        s.append("HP ").append(hp).append("/").append(maxHp);
        s.append("   Koin ").append(koin);
        s.append("   Kristal ").append(jumlahKristal()).append("/4");
        s.append("   Obat ").append(obat);
        s.append("\nSenjata: ").append(NAMA_SENJATA[senjata]).append(" (serangan ").append(atkTotal()).append(")");
        if (dunia >= 0 && dunia < 4) {
            s.append("\nLokasi: ").append(NAMA_DUNIA[dunia]).append(", langkah ").append(progres).append(" dari 6");
            if (progres >= 6) s.append(". Ruang kristal sudah terlihat.");
        } else if (lawanFinal) {
            s.append("\nLokasi: Altar Kristal");
        } else if (layar != S_END) {
            s.append("\nLokasi: Desa Awal");
        }
        if (layar == S_BATTLE && musuh != null) {
            s.append("\nMusuh: ").append(musuh.nama).append(", HP ").append(Math.max(0, musuh.hp));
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
                tombol("Keluar", A_KELUAR);
                break;
            case S_HUB:
                tombol("Jelajah Desa", A_JELAJAH);
                tombol("Portal: Pergi Berpetualang", A_PORTAL);
                tombol("Toko", A_TOKO);
                tombol("Perpustakaan", A_PERPUS);
                tombol("Penginapan (8 koin)", A_INAP);
                tombol("Altar Kristal", A_ALTAR);
                if (obat > 0 && hp < maxHp) tombol("Pakai Obat (" + obat + ")", A_OBAT);
                if (jumlahSenjata() > 1) tombol("Ganti Senjata (sekarang: " + NAMA_SENJATA[senjata] + ")", A_GANTI);
                tombol("Lihat Status", A_STATUS);
                tombol("Menu Utama", A_MENU);
                break;
            case S_DUNGEON:
                if (progres >= 6) {
                    tombol("Masuk Ruang Kristal", A_RUANG);
                } else {
                    tombol("Maju", A_MAJU);
                    if (dunia == 1) tombol("Selinap Pelan-pelan", A_SELINAP);
                }
                if (obat > 0 && hp < maxHp) tombol("Pakai Obat (" + obat + ")", A_OBAT);
                tombol("Lihat Status", A_STATUS);
                tombol("Pulang ke Desa", A_PULANG);
                break;
            case S_BATTLE:
                tombol("Serang", A_SERANG);
                tombol("Serang Kuat (bisa meleset)", A_KUAT);
                tombol("Bertahan", A_TAHAN);
                if (obat > 0) tombol("Minum Obat (" + obat + ")", A_MINUM);
                if (musuh != null && !musuh.boss) tombol("Kabur", A_KABUR);
                break;
            case S_SHOP:
                for (int i = 0; i < HARGA.length; i++) {
                    tombol(NAMA_BARANG[i] + " - " + HARGA[i] + " koin" + (sudahPunya(i) ? " (dimiliki)" : ""), A_BELI, i);
                }
                tombol("Kembali ke Desa", A_HUB);
                break;
            case S_PORTAL:
                for (int i = 0; i < 4; i++) {
                    tombol(NAMA_DUNIA[i] + (kristal[i] ? " (kristal sudah diambil)" : ""), A_PERGI, i);
                }
                tombol("Kembali ke Desa", A_HUB);
                break;
            case S_END:
                tombol("Main Lagi", A_BARU);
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

    private int muat(String nama) {
        // 1) assets/
        try {
            AssetFileDescriptor afd = getAssets().openFd(nama + ".mp3");
            int id = pool.load(afd, 1);
            afd.close();
            return id;
        } catch (Exception ignore) {
        }

        // 2) res/raw (tanda hubung diganti garis bawah)
        String[] calon = {nama.replace('-', '_'), nama};
        for (String c : calon) {
            try {
                int rid = getResources().getIdentifier(c, "raw", getPackageName());
                if (rid != 0) {
                    AssetFileDescriptor afd = getResources().openRawResourceFd(rid);
                    int id = pool.load(afd, 1);
                    afd.close();
                    return id;
                }
            } catch (Exception ignore) {
            }
        }

        // 3) penyimpanan HP
        File dir = getExternalFilesDir(null);
        if (dir != null) {
            File f = new File(dir, "audio/" + nama + ".mp3");
            if (f.exists()) return pool.load(f.getAbsolutePath(), 1);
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
                    n("Peringatan: file audio tidak ditemukan. Salin semua file mp3 ke folder assets lalu jalankan ulang.");
                } else if (totalMuat < totalDiminta) {
                    n("Catatan: " + (totalDiminta - totalMuat) + " dari " + totalDiminta
                            + " file audio belum ditemukan. Game tetap jalan tanpa suara itu.");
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
        int id = a[rnd.nextInt(a.length)];
        float r = laju * (0.94f + rnd.nextFloat() * 0.12f);
        float kiri = vol * (pan > 0 ? 1f - pan : 1f);
        float kanan = vol * (pan < 0 ? 1f + pan : 1f);
        pool.play(id, kiri, kanan, 1, 0, r);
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
        ambienStream = pool.play(a[0], vol, vol, 1, -1, 1f);
    }

    private void hentikanAmbien() {
        if (ambienStream != 0 && pool != null) pool.stop(ambienStream);
        ambienStream = 0;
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
        e.putInt("senjata", senjata);
        e.putInt("bonusAtk", bonusAtk);
        e.putInt("buku", bukuDibaca);
        e.putBoolean("jaket", jaket);
        e.putBoolean("zirah", zirah);
        for (int i = 0; i < 4; i++) {
            e.putBoolean("k" + i, kristal[i]);
            e.putBoolean("s" + i, punyaSenjata[i]);
        }
        e.apply();
    }

    private void muatSimpanan() {
        SharedPreferences p = pref();
        maxHp = p.getInt("maxHp", 40);
        hp = p.getInt("hp", maxHp);
        koin = p.getInt("koin", 25);
        obat = p.getInt("obat", 1);
        senjata = p.getInt("senjata", 0);
        bonusAtk = p.getInt("bonusAtk", 0);
        bukuDibaca = p.getInt("buku", 0);
        jaket = p.getBoolean("jaket", false);
        zirah = p.getBoolean("zirah", false);
        for (int i = 0; i < 4; i++) {
            kristal[i] = p.getBoolean("k" + i, false);
            punyaSenjata[i] = p.getBoolean("s" + i, i == 0);
        }
        if (!punyaSenjata[senjata]) senjata = 0;
    }

    // ===================== UTILITAS GAME =====================
    private int atkTotal() {
        return ATK_SENJATA[senjata] + bonusAtk;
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
        if (i <= 2) return punyaSenjata[i + 1];
        if (i == 3) return obat >= 9;
        if (i == 4) return jaket;
        return zirah;
    }

    // ===================== DISPATCH TOMBOL =====================
    private void jalankan(int id, int arg) {
        if (id == A_HUB) play("kembali"); else play("klik");
        switch (id) {
            case A_BARU: mulaiBaru(); break;
            case A_LANJUT: lanjut(); break;
            case A_CARA: caraMain(); break;
            case A_KELUAR: hentikanAmbien(); finish(); break;
            case A_MENU: keMenu(); break;
            case A_JELAJAH: jelajahDesa(); break;
            case A_TOKO: keToko(); break;
            case A_PERPUS: perpustakaan(); break;
            case A_INAP: penginapan(); break;
            case A_PORTAL: kePortal(); break;
            case A_ALTAR: altar(); break;
            case A_STATUS: status(); break;
            case A_GANTI: gantiSenjata(); break;
            case A_OBAT: pakaiObatLuar(); break;
            case A_HUB: kembaliKeHub(); break;
            case A_PERGI: pergi(arg); break;
            case A_PULANG: pulang(); break;
            case A_MAJU: maju(false); break;
            case A_SELINAP: maju(true); break;
            case A_RUANG: ruangKristal(); break;
            case A_SERANG: serang(false); break;
            case A_KUAT: serang(true); break;
            case A_TAHAN: bertahanAksi(); break;
            case A_MINUM: minumObat(); break;
            case A_KABUR: kabur(); break;
            case A_BELI: beli(arg); break;
            default: break;
        }
    }

    // ===================== MENU =====================
    private void keMenu() {
        hentikanAmbien();
        layar = S_MENU;
        dunia = -1;
        musuh = null;
        lawanFinal = false;
        nanti("bong", 200, 0.6f);
        n(SAPAAN);
        selesai(500);
    }

    private void caraMain() {
        play("buku_buka", 0.8f);
        nanti("buku_balik", 400, 0.8f);
        n("Tujuanmu: kumpulkan empat keping kristal dari Kastil Besi, Rumah Tua, Stasiun Antariksa, dan Hutan Salju, "
                + "lalu bawa ke Altar Kristal di desa untuk menghadapi Raja Kegelapan.");
        n("Di dunia petualangan, tekan Maju untuk menjelajah. Setelah enam langkah, ruang kristal terbuka dan penjaganya menunggumu.");
        n("Saat bertarung kamu bisa menyerang, menyerang kuat (lebih sakit tetapi bisa meleset), bertahan (luka berkurang setengah), "
                + "minum obat, atau kabur.");
        n("Kenali tempat dari suaranya: langkah di beton berarti kastil atau stasiun, karpet berarti rumah tua, salju berarti hutan. "
                + "Serangan musuh datang dari kiri atau kanan.");
        selesai(1200);
    }

    private void mulaiBaru() {
        hp = 40;
        maxHp = 40;
        koin = 25;
        obat = 1;
        senjata = 0;
        bonusAtk = 0;
        bukuDibaca = 0;
        punyaSenjata = new boolean[]{true, false, false, false};
        kristal = new boolean[4];
        jaket = false;
        zirah = false;
        dunia = -1;
        progres = 0;
        musuh = null;
        lawanFinal = false;
        layar = S_HUB;
        hentikanAmbien();
        play("powerup", 0.8f, 1f, 0f);
        nanti("pintu_tutup", 500, 0.7f);
        nanti("lk_rumput", 1200, 0.7f);
        n("Kamu terbangun di Desa Awal. Kristal Cahaya yang menjaga dunia telah pecah menjadi empat keping, "
                + "tersebar ke Kastil Besi, Rumah Tua, Stasiun Antariksa, dan Hutan Salju. "
                + "Kumpulkan semuanya, lalu bawa ke altar di desa.");
        n("Kamu hanya punya sebuah pisau, 25 koin, dan satu obat. Mulailah dengan berbelanja di toko atau membaca buku di perpustakaan.");
        simpan();
        selesai(1800);
    }

    private void lanjut() {
        muatSimpanan();
        dunia = -1;
        progres = 0;
        musuh = null;
        lawanFinal = false;
        layar = S_HUB;
        play("powerup", 0.7f, 1f, 0f);
        nanti("pintu_tutup", 400, 0.7f);
        n("Permainan dilanjutkan. Kamu berada di Desa Awal dengan " + jumlahKristal() + " dari 4 kristal.");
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
        int r = rnd.nextInt(100);
        if (r < 35) {
            int c = 3 + rnd.nextInt(6);
            koin += c;
            nanti("koin", 1500);
            n("Kamu menemukan " + c + " koin di tanah.");
        } else if (r < 55) {
            nanti("bong", 1500, 0.6f);
            n("Seorang penduduk berbisik: " + PETUNJUK[rnd.nextInt(PETUNJUK.length)]);
        } else if (r < 65 && obat < 9) {
            obat++;
            nanti("item_jatuh", 1500);
            n("Seorang nenek memberimu sebuah obat. Jumlah obat: " + obat + ".");
        } else {
            n("Desa tenang. Tidak ada yang terjadi.");
        }
        simpan();
        selesai(2300);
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

    private void penginapan() {
        if (koin < 8) {
            play("error");
            n("Koin tidak cukup. Penginapan harganya 8 koin.");
            selesai(700);
            return;
        }
        koin -= 8;
        hp = maxHp;
        nanti("pintu_tutup", 100);
        nanti("derit", 700, 0.6f);
        nanti("kain", 1300, 0.8f);
        nanti("kain", 1800, 0.6f);
        nanti("powerup", 2600, 0.7f);
        n("Kamu menyewa kamar, tidur nyenyak, dan bangun dengan segar. HP pulih penuh.");
        simpan();
        selesai(3200);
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
            n(i == 3 ? "Tasmu penuh, obat maksimal 9." : "Kamu sudah memilikinya.");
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
                senjata = i + 1;
                suaraSenjata(senjata, 900);
                n("Kamu membeli " + NAMA_SENJATA[i + 1] + " dan langsung memakainya. Serangan sekarang " + atkTotal() + ".");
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
            default:
                zirah = true;
                maxHp += 25;
                hp += 25;
                nanti("klik_logam", 900);
                nanti("panci", 1200, 0.6f);
                n("Kamu memasang zirah besi. HP maksimal naik menjadi " + maxHp + ".");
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

    private void gantiSenjata() {
        int s = senjata;
        for (int i = 1; i < 4; i++) {
            int c = (senjata + i) % 4;
            if (punyaSenjata[c]) {
                s = c;
                break;
            }
        }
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

    private void pakaiObatLuar() {
        if (obat <= 0 || hp >= maxHp) {
            play("error");
            n(obat <= 0 ? "Kamu tidak punya obat." : "HP-mu sudah penuh.");
            selesai(500);
            return;
        }
        obat--;
        int pulih = Math.min(15, maxHp - hp);
        hp += pulih;
        nanti("kaca_ui", 0);
        nanti("powerup", 250, 0.6f, 1.2f, 0f);
        n("Kamu meminum obat dan pulih " + pulih + " HP.");
        simpan();
        selesai(1000);
    }

    private void status() {
        play("kaca_ui");
        n("Status: HP " + hp + " dari " + maxHp + ". Koin " + koin + ". Obat " + obat + ". Kristal " + jumlahKristal() + " dari 4.");
        StringBuilder s = new StringBuilder("Senjata dimiliki: ");
        boolean pertama = true;
        for (int i = 0; i < 4; i++) {
            if (punyaSenjata[i]) {
                if (!pertama) s.append(", ");
                s.append(NAMA_SENJATA[i]);
                pertama = false;
            }
        }
        s.append(". Senjata aktif: ").append(NAMA_SENJATA[senjata]).append(", kekuatan serangan ").append(atkTotal()).append(".");
        n(s.toString());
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
        progres = 0;
        layar = S_DUNGEON;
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
        selesai(2400);
    }

    private void pulang() {
        hentikanAmbien();
        nanti("pintu_tutup", 200, 0.8f);
        langkah("lk_rumput", 3, 700, 0.8f);
        n("Kamu memutuskan pulang ke desa. Kemajuan di dunia tadi hilang.");
        dunia = -1;
        progres = 0;
        layar = S_HUB;
        simpan();
        selesai(1900);
    }

    private void maju(boolean selinap) {
        langkah(permukaan(), 3, 0, selinap ? 0.4f : 0.9f);
        if (selinap && rnd.nextInt(100) < 50) {
            n("Kamu bergerak sangat pelan dan hampir tidak maju. Tidak ada yang mendengarmu.");
            selesai(1300);
            return;
        }
        progres++;
        if (dunia == 1 && rnd.nextInt(100) < (selinap ? 12 : 35)) {
            nanti("derit", 700, selinap ? 0.6f : 1f);
            n("Papan lantai berderit! Penghuni rumah terbangun dan menyerangmu lebih dulu.");
            mulaiPertarungan(buatMusuh(dunia, false), 1500, true);
            return;
        }
        int pm = selinap ? 15 : 40;
        int r = rnd.nextInt(100);
        if (r < pm) {
            n("Ada sesuatu yang bergerak di depanmu.");
            mulaiPertarungan(buatMusuh(dunia, false), 1100, false);
        } else if (r < pm + 15) {
            peti();
        } else if (r < pm + 25) {
            jebakan();
        } else if (r < pm + 40) {
            temuan();
        } else {
            tenang();
        }
    }

    private void peti() {
        nanti("item_jatuh", 1100, 0.8f);
        nanti("kunci", 1500);
        String awal = "Kamu menemukan " + PETI[dunia] + " yang terkunci, lalu membukanya. ";
        if (rnd.nextInt(100) >= 65 && obat < 9) {
            obat++;
            nanti("kulit", 2100);
            n(awal + "Isinya sebuah obat.");
        } else {
            int c = 8 + rnd.nextInt(13);
            koin += c;
            nanti("koin", 2100);
            n(awal + "Isinya " + c + " koin.");
        }
        selesai(2800);
    }

    private void jebakan() {
        int d = 3 + rnd.nextInt(5);
        hp = Math.max(1, hp - d);
        nanti(JEBAKAN_SUARA[dunia], 1100, 0.9f);
        n(JEBAKAN_TEKS[dunia] + " Kamu kehilangan " + d + " HP.");
        selesai(2300);
    }

    private void temuan() {
        int c = 5 + rnd.nextInt(8);
        koin += c;
        nanti("koin", 1100);
        n(TEMUAN_TEKS[dunia] + " Kamu mendapat " + c + " koin.");
        selesai(2000);
    }

    private void tenang() {
        nanti(TENANG_SUARA[dunia], 1100, 0.8f);
        n(TENANG_TEKS[dunia]);
        selesai(2300);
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
        boolean a = rnd.nextBoolean();
        switch (d) {
            case 0:
                if (boss) return new Musuh("Raja Besi", 70, 10, 60, "hit_lonceng", "hit_pelat", true);
                return a ? new Musuh("Ksatria Berkarat", 22, 5, 12, "hit_logam", "hit_pelat", false)
                        : new Musuh("Zirah Hidup", 30, 7, 16, "hit_pelat", "hit_logam", false);
            case 1:
                if (boss) return new Musuh("Nyonya Rumah", 60, 9, 55, "irisan", "kaca_sedang", true);
                return a ? new Musuh("Pencuri Bayangan", 18, 5, 12, "irisan", "kain", false)
                        : new Musuh("Boneka Kayu", 26, 6, 15, "hit_kayu", "hit_kayu", false);
            case 2:
                if (boss) return new Musuh("Komputer Inti", 80, 11, 70, "laser_retro", "ledakan", true);
                return a ? new Musuh("Drone Penjaga", 20, 6, 14, "laser_kecil", "ledakan", false)
                        : new Musuh("Robot Berat", 34, 8, 20, "laser_besar", "ledakan", false);
            default:
                if (boss) return new Musuh("Raksasa Salju", 75, 10, 60, "hit_pukul", "hit_kayu", true);
                return a ? new Musuh("Golem Kayu", 26, 6, 14, "hit_kayu", "hit_kayu", false)
                        : new Musuh("Golem Es", 32, 7, 18, "kaca_ringan", "kaca_sedang", false);
        }
    }

    private Musuh buatFinal() {
        return new Musuh("Raja Kegelapan", 130, 14, 0, "hit_pukul", "ledakan", true);
    }

    private void mulaiPertarungan(Musuh m, int mulai, boolean musuhDulu) {
        musuh = m;
        layar = S_BATTLE;
        bertahan = false;
        if (m.boss) {
            nanti("hit_lonceng", mulai, 0.9f, 0.7f, 0f);
            nanti("ledakan", mulai + 100, 0.4f, 0.6f, 0f);
            n("Penjaga muncul: " + m.nama + "! HP " + m.hp + ".");
        } else {
            n("Musuh muncul: " + m.nama + ". HP " + m.hp + ".");
        }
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
        if (rnd.nextInt(100) < 12) {
            nanti("kain", waktu, 0.8f);
            n(musuh.nama + " menyerang tetapi meleset.");
            bertahan = false;
            return waktu + 400;
        }
        int d = musuh.atk + rnd.nextInt(3);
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
        int peluang = kuat ? 65 : 92;
        int d = atkTotal() + rnd.nextInt(4);
        if (kuat) d = d * 2;
        if (dunia == 0 && !kuat && !musuh.boss) d = Math.max(1, d - 2);
        if (senjata == 3 && dunia == 2) d = d * 13 / 10;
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

    private void bertahanAksi() {
        bertahan = true;
        play("klik_logam");
        nanti("kain", 120, 0.8f);
        n("Kamu mengangkat pertahanan, siap menahan serangan berikutnya.");
        lanjutGiliran(600);
    }

    private void minumObat() {
        if (obat <= 0) {
            play("error");
            n("Kamu tidak punya obat.");
            selesai(500);
            return;
        }
        obat--;
        int pulih = Math.min(15, maxHp - hp);
        hp += pulih;
        bertahan = false;
        nanti("kaca_ui", 0);
        nanti("powerup", 250, 0.6f, 1.2f, 0f);
        n("Kamu meminum obat dan pulih " + pulih + " HP.");
        lanjutGiliran(700);
    }

    private void kabur() {
        if (rnd.nextInt(100) < 55) {
            for (int i = 0; i < 5; i++) nanti(permukaan(), i * 200, 0.9f, 1.25f, 0f);
            n("Kamu berlari dan berhasil kabur dari " + musuh.nama + ".");
            musuh = null;
            bertahan = false;
            layar = S_DUNGEON;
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
        w = musuhMenyerang(w);
        if (hp <= 0) {
            kalah(w + 300);
            return;
        }
        selesai(w + 300);
    }

    private void menang(int w) {
        Musuh m = musuh;
        if (m.boss) {
            nanti("ledakan", w);
            nanti("kaca_sedang", w + 400, 0.8f);
        } else {
            nanti(m.mati, w, 1f, 0.9f, 0f);
        }
        int k = m.koin + (m.koin > 0 ? rnd.nextInt(5) : 0);
        koin += k;
        n(m.nama + " tumbang!" + (k > 0 ? " Kamu mendapat " + k + " koin." : ""));
        if (k > 0) nanti("koin", w + 700);
        if (!m.boss && obat < 9 && rnd.nextInt(100) < 30) {
            obat++;
            nanti("item_jatuh", w + 1100);
            n("Musuh menjatuhkan sebuah obat.");
        }
        if (senjata == 1) nanti("pedang_sarung", w + 1300);
        musuh = null;
        bertahan = false;
        if (m.boss) {
            bossSelesai(w + 1600);
            return;
        }
        layar = S_DUNGEON;
        selesai(w + 1800);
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
        hp = Math.min(maxHp, hp + 10);
        nanti("hit_lonceng", w, 0.8f, 1.2f, 0f);
        nanti("powerup", w + 600);
        nanti("ok", w + 1400);
        if (baru) {
            n("Kristal dari " + NAMA_DUNIA[dunia] + " bersinar di tanganmu! Kristal terkumpul: " + jumlahKristal()
                    + " dari 4. Cahayanya membawamu pulang ke desa dan memulihkan 10 HP.");
            if (jumlahKristal() == 4) n("Keempat kristal sudah lengkap! Pergilah ke Altar Kristal.");
        } else {
            n("Kamu sudah memiliki kristal dunia ini, tetapi kemenanganmu tetap membawa hadiah. Cahaya membawamu pulang ke desa.");
        }
        dunia = -1;
        progres = 0;
        layar = S_HUB;
        simpan();
        selesai(w + 2500);
    }

    private void kalah(int w) {
        hentikanAmbien();
        nanti("kaca_berat", w, 1f, 0.9f, 0f);
        nanti("error", w + 800);
        int hilang = koin / 2;
        koin -= hilang;
        hp = Math.max(1, maxHp / 2);
        n("HP-mu habis dan kamu tumbang. Penduduk desa menemukanmu dan membawamu pulang. "
                + "Kamu kehilangan " + hilang + " koin, tetapi HP pulih setengah.");
        musuh = null;
        lawanFinal = false;
        bertahan = false;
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
        nanti("ledakan", w);
        nanti("ledakan", w + 500, 0.9f);
        nanti("ledakan", w + 1100, 0.8f);
        nanti("kaca_berat", w + 1500);
        nanti("powerup", w + 2600);
        nanti("ok", w + 3300);
        n("Raja Kegelapan runtuh menjadi debu. Kristal Cahaya utuh kembali dan seluruh dunia bersinar.");
        n("Kamu menamatkan petualangan ini dengan " + koin + " koin. TAMAT. Terima kasih sudah bermain!");
        simpan();
        selesai(w + 3700);
    }
}
