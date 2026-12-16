package com.rahmat.aplikasicatatan;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.ParcelFileDescriptor;
import android.provider.CalendarContract;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Catatan - aplikasi catatan, novel, TXT, dan PDF.
 * Satu class, tanpa layout XML. Ganti APP_NAME untuk mengubah nama aplikasi.
 */
public class MainActivity extends Activity {

    private static final String APP_NAME = "Catatan";
    private static final int REQ_OPEN = 101, REQ_CREATE = 102, REQ_SPEECH = 103;

    private static final String[] KATEGORI = {"Pribadi", "Sekolah", "Pekerjaan", "Ide", "Cerita", "Lainnya", "TXT"};
    private static final String[] GENRE = {"Novel", "Cerita pendek", "Cerpen remaja", "Cerita silat", "Kisah petualangan", "Cerita bebas"};
    private static final String[] URUTAN = {"Perubahan terbaru", "Perubahan terlama", "Nama A ke Z", "Nama Z ke A"};
    private static final int[] UKURAN = {14, 16, 18, 20, 24, 28, 32};
    private static final float[] JARAK = {1.0f, 1.2f, 1.5f, 1.8f, 2.0f};
    private static final String[] JENIS = {"Normal", "Serif", "Monospace"};
    private static final float[] SUARA = {0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f};

    // ===== State umum =====
    private SharedPreferences prefs;
    private File dbFile;
    private JSONObject db;
    private JSONArray notes, novels;
    private final Handler handler = new Handler();
    private Runnable backAction;
    private Consumer<Uri> pendingUri;
    private int bg, fg;
    private String filterCat = "Semua", noteQuery = "", lastSearch = "", lastFind = "";
    private String undoText = null;
    private int lastWc;

    // ===== State editor =====
    private EditText edTitle, edBody;
    private Runnable currentSave, autosaveTask;
    private boolean dirty;
    private String edScreenTitle, edTitleLabel, edReadKey;
    private boolean edTitleEditable;
    private Runnable edBack;
    private BiConsumer<String, String> edSaver;
    private String[] edExtraLabels = new String[0];
    private Runnable[] edExtraActs = new Runnable[0];

    // ===== State suara =====
    private TextToSpeech tts;
    private boolean ttsReady;
    private List<String> chunks = new ArrayList<>();
    private int chunkIdx;
    private String readKey = "";

    // ===== State PDF =====
    private PdfRenderer pdfRenderer;
    private ParcelFileDescriptor pdfPfd;
    private int pdfPage;

    private final UtteranceProgressListener ttsListener = new UtteranceProgressListener() {
        @Override public void onStart(String id) {
            try {
                int i = Integer.parseInt(id.substring(1));
                chunkIdx = i;
                prefs.edit().putInt("pos_" + readKey, i).apply();
            } catch (Exception e) { }
        }
        @Override public void onDone(String id) {
            try {
                int i = Integer.parseInt(id.substring(1));
                if (i >= chunks.size() - 1) {
                    chunkIdx = 0;
                    prefs.edit().putInt("pos_" + readKey, 0).apply();
                    runOnUiThread(() -> say("Selesai membaca"));
                }
            } catch (Exception e) { }
        }
        @Override public void onError(String id) { }
    };

    // =====================================================================
    // Siklus hidup
    // =====================================================================
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("catatan_pref", MODE_PRIVATE);
        dbFile = new File(getFilesDir(), "data_catatan.json");
        loadDb();
        initTts(prefs.getString("engine", null));
        if (!prefs.getString("pin", "").isEmpty()) showLock(); else showMain();
    }

    @Override protected void onPause() { flushEditor(); super.onPause(); }

    @Override protected void onDestroy() {
        closePdf();
        if (tts != null) { tts.stop(); tts.shutdown(); }
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (backAction != null) backAction.run(); else super.onBackPressed();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_SPEECH) {
            if (res == RESULT_OK && data != null && edBody != null) {
                ArrayList<String> r = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                if (r != null && !r.isEmpty()) {
                    int a = Math.max(edBody.getSelectionStart(), 0), b = Math.max(edBody.getSelectionEnd(), 0);
                    edBody.getText().replace(Math.min(a, b), Math.max(a, b), r.get(0));
                    say("Hasil dikte ditambahkan");
                }
            } else {
                say("Dikte dibatalkan");
            }
            return;
        }
        if ((req == REQ_OPEN || req == REQ_CREATE) && pendingUri != null) {
            Consumer<Uri> cb = pendingUri;
            pendingUri = null;
            if (res == RESULT_OK && data != null && data.getData() != null) {
                Uri u = data.getData();
                if (req == REQ_OPEN) {
                    try {
                        int f = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                        getContentResolver().takePersistableUriPermission(u, f);
                    } catch (Exception e) { }
                }
                cb.accept(u);
            } else {
                say("Dibatalkan");
            }
        }
    }

    // =====================================================================
    // Data
    // =====================================================================
    private void loadDb() {
        JSONObject o;
        try { o = dbFile.exists() ? new JSONObject(readFile(dbFile)) : new JSONObject(); }
        catch (Exception e) { o = new JSONObject(); }
        adoptDb(o);
    }

    private void adoptDb(JSONObject o) {
        db = o;
        notes = db.optJSONArray("notes");
        if (notes == null) { notes = new JSONArray(); put(db, "notes", notes); }
        novels = db.optJSONArray("novels");
        if (novels == null) { novels = new JSONArray(); put(db, "novels", novels); }
    }

    private void saveDb() {
        try { writeFile(dbFile, db.toString()); }
        catch (Exception e) { say("Gagal menyimpan data"); }
    }

    private void put(JSONObject o, String k, Object v) {
        try { o.put(k, v); } catch (JSONException e) { }
    }

    private long now() { return System.currentTimeMillis(); }

    private String fmt(long ms) {
        return new SimpleDateFormat("dd MMM yyyy HH:mm", new Locale("id", "ID")).format(new Date(ms));
    }

    private void removeFrom(JSONArray a, JSONObject o) {
        for (int i = 0; i < a.length(); i++) {
            if (a.optJSONObject(i) == o) { a.remove(i); return; }
        }
    }

    private JSONObject newNote(String title, String body, String cat) {
        JSONObject n = new JSONObject();
        put(n, "id", String.valueOf(System.nanoTime()));
        put(n, "title", title);
        put(n, "body", body);
        put(n, "cat", cat);
        put(n, "fav", false);
        put(n, "created", now());
        put(n, "modified", now());
        put(n, "deleted", false);
        notes.put(n);
        saveDb();
        return n;
    }

    private void discardIfEmpty(JSONObject n) {
        if (n.optString("title").trim().isEmpty() && n.optString("body").trim().isEmpty()) {
            removeFrom(notes, n);
            saveDb();
        }
    }

    private List<JSONObject> activeNotes() {
        List<JSONObject> r = new ArrayList<>();
        for (int i = 0; i < notes.length(); i++) {
            JSONObject n = notes.optJSONObject(i);
            if (n != null && !n.optBoolean("deleted")) r.add(n);
        }
        return r;
    }

    private String noteLabel(JSONObject n) {
        String t = n.optString("title");
        if (t.isEmpty()) t = "Tanpa judul";
        return (n.optBoolean("fav") ? "Favorit. " : "") + t + ". Kategori " + n.optString("cat") + ". " + fmt(n.optLong("modified"));
    }

    private int countWords(String s) {
        String t = s.trim();
        return t.isEmpty() ? 0 : t.split("\\s+").length;
    }

    private String safeName(String s) {
        String r = s.replaceAll("[\\\\/:*?\"<>|\\n\\r]", "_").trim();
        return r.isEmpty() ? "Dokumen" : r;
    }

    private String stripExt(String n) {
        int i = n.lastIndexOf('.');
        return i > 0 ? n.substring(0, i) : n;
    }

    // =====================================================================
    // File dan URI
    // =====================================================================
    private String readStream(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        return bo.toString("UTF-8");
    }

    private String readFile(File f) throws IOException {
        try (FileInputStream in = new FileInputStream(f)) { return readStream(in); }
    }

    private void writeFile(File f, String s) throws IOException {
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(s.getBytes(StandardCharsets.UTF_8)); }
    }

    private String readUri(Uri u) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(u)) {
            if (in == null) throw new IOException("null");
            return readStream(in);
        }
    }

    private void writeUri(Uri u, String s) throws IOException {
        try (OutputStream o = getContentResolver().openOutputStream(u, "wt")) {
            if (o == null) throw new IOException("null");
            o.write(s.getBytes(StandardCharsets.UTF_8));
        }
    }

    private void copyStream(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
    }

    private String displayName(Uri u) {
        String r = null;
        try (Cursor c = getContentResolver().query(u, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) r = c.getString(i);
            }
        } catch (Exception e) { }
        if (r == null) r = u.getLastPathSegment();
        if (r == null) r = "file";
        return r;
    }

    private void pickOpen(String[] mimes, Consumer<Uri> cb) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, mimes);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        pendingUri = cb;
        try { startActivityForResult(i, REQ_OPEN); }
        catch (Exception e) { pendingUri = null; say("Pemilih file tidak tersedia"); }
    }

    private void pickCreate(String name, String mime, Consumer<Uri> cb) {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(mime);
        i.putExtra(Intent.EXTRA_TITLE, name);
        pendingUri = cb;
        try { startActivityForResult(i, REQ_CREATE); }
        catch (Exception e) { pendingUri = null; say("Pemilih lokasi simpan tidak tersedia"); }
    }

    private void shareText(String subject, String text) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, subject);
        i.putExtra(Intent.EXTRA_TEXT, text);
        try { startActivity(Intent.createChooser(i, "Bagikan melalui")); }
        catch (Exception e) { say("Tidak ada aplikasi untuk berbagi"); }
    }

    private void saveText(String name, String text) {
        pickCreate(safeName(name) + ".txt", "text/plain", u -> {
            try { writeUri(u, text); say("File TXT berhasil disimpan"); }
            catch (Exception e) { say("Gagal menyimpan file TXT"); }
        });
    }

    // =====================================================================
    // Pembantu UI
    // =====================================================================
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private LinearLayout.LayoutParams mw() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private void applyTheme() {
        boolean dark = prefs.getBoolean("dark", false);
        bg = dark ? 0xFF121212 : Color.WHITE;
        fg = dark ? 0xFFEEEEEE : Color.BLACK;
    }

    private void say(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
        getWindow().getDecorView().announceForAccessibility(s);
    }

    private TextView tv(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(fg);
        t.setPadding(0, dp(8), 0, dp(4));
        return t;
    }

    private Button btn(LinearLayout p, String label, Runnable r) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(v -> r.run());
        p.addView(b, mw());
        return b;
    }

    private EditText field(LinearLayout p, String label, String hint, String value, boolean multi) {
        TextView l = tv(label, 16);
        p.addView(l);
        EditText e = new EditText(this);
        e.setId(View.generateViewId());
        l.setLabelFor(e.getId());
        e.setHint(hint);
        e.setText(value);
        e.setTextColor(fg);
        e.setHintTextColor(0xFF888888);
        if (multi) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setGravity(Gravity.TOP | Gravity.START);
            e.setMinLines(10);
        } else {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        }
        p.addView(e, mw());
        return e;
    }

    private LinearLayout newScreen(String title, Runnable back) {
        flushEditor();
        currentSave = null;
        handler.removeCallbacksAndMessages(null);
        if (tts != null) tts.stop();
        closePdf();
        applyTheme();
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(bg);
        sv.setFillViewport(true);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16), dp(16), dp(16), dp(24));
        sv.addView(l);
        TextView h = tv(title, 22);
        h.setTypeface(null, Typeface.BOLD);
        if (Build.VERSION.SDK_INT >= 28) h.setAccessibilityHeading(true);
        l.addView(h);
        setContentView(sv);
        backAction = back;
        return l;
    }

    private void choose(String title, String[] items, Consumer<Integer> cb) {
        new AlertDialog.Builder(this).setTitle(title)
                .setItems(items, (d, i) -> cb.accept(i))
                .setNegativeButton("Batal", null).show();
    }

    private void pick(String title, String[] items, int sel, Consumer<Integer> cb) {
        new AlertDialog.Builder(this).setTitle(title)
                .setSingleChoiceItems(items, sel, (d, i) -> { d.dismiss(); cb.accept(i); })
                .setNegativeButton("Batal", null).show();
    }

    private void confirm(String msg, Runnable yes) {
        new AlertDialog.Builder(this).setMessage(msg)
                .setPositiveButton("Ya", (d, w) -> yes.run())
                .setNegativeButton("Batal", null).show();
    }

    private void confirmDelete(String msg, Runnable yes) {
        if (prefs.getBoolean("confirm", true)) confirm(msg, yes); else yes.run();
    }

    private void message(String title, String msg) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(msg)
                .setPositiveButton("Tutup", null).show();
    }

    private void prompt(String title, String initial, Consumer<String> ok) {
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        EditText e = new EditText(this);
        e.setHint(title);
        e.setText(initial);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        box.addView(e, mw());
        new AlertDialog.Builder(this).setTitle(title).setView(box)
                .setPositiveButton("OK", (d, w) -> ok.accept(e.getText().toString()))
                .setNegativeButton("Batal", null).show();
    }

    private EditText dlgField(LinearLayout box, String label) {
        TextView t = new TextView(this);
        t.setText(label);
        box.addView(t);
        EditText e = new EditText(this);
        e.setHint(label);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        box.addView(e, mw());
        return e;
    }

    private Spinner dlgSpinner(LinearLayout box, String label, String[] items) {
        TextView t = new TextView(this);
        t.setText(label);
        box.addView(t);
        Spinner s = new Spinner(this);
        s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items));
        s.setContentDescription(label);
        box.addView(s, mw());
        return s;
    }

    private int idx(int[] a, int v) { for (int i = 0; i < a.length; i++) if (a[i] == v) return i; return -1; }
    private int idx(float[] a, float v) { for (int i = 0; i < a.length; i++) if (Math.abs(a[i] - v) < 0.01f) return i; return -1; }
    private int idx(String[] a, String v) { for (int i = 0; i < a.length; i++) if (a[i].equals(v)) return i; return -1; }

    private String[] ls(int[] a) {
        String[] r = new String[a.length];
        for (int i = 0; i < a.length; i++) r[i] = String.valueOf(a[i]);
        return r;
    }

    private String[] ls(float[] a, String suffix) {
        String[] r = new String[a.length];
        for (int i = 0; i < a.length; i++) r[i] = String.valueOf(a[i]).replace('.', ',') + suffix;
        return r;
    }

    // =====================================================================
    // Menu utama
    // =====================================================================
    private File docRoot() {
        File d = new File(getFilesDir(), "dokumen");
        d.mkdirs();
        return d;
    }

    private void showMain() {
        LinearLayout l = newScreen(APP_NAME, null);
        String[] names = {"Catatan", "Novel dan Cerita", "File TXT", "PDF", "Konversi File", "Buku dan Dokumen",
                "Pembaca Teks", "Template", "Pencarian", "Berbagi", "Cadangan dan Pemulihan", "Pengaturan",
                "Statistik", "Bantuan", "Tentang Aplikasi"};
        Runnable[] acts = {this::showNotes, this::showNovels, this::showTxt, this::showPdf, this::showConvert,
                () -> showDocs(docRoot()), this::showReaderMenu, this::showTemplates, this::showSearch,
                this::showShare, this::showBackup, this::showSettings, this::showStats, this::showHelp, this::showAbout};
        String lastId = prefs.getString("lastNote", "");
        for (JSONObject n : activeNotes()) {
            if (n.optString("id").equals(lastId)) {
                String lt = n.optString("title");
                btn(l, "Lanjutkan menulis: " + (lt.isEmpty() ? "Tanpa judul" : lt), () -> openNote(n, this::showMain));
                break;
            }
        }
        for (int i = 0; i < names.length; i++) btn(l, names[i], acts[i]);
    }

    // =====================================================================
    // Catatan
    // =====================================================================
    private String[] catFilterList() {
        List<String> r = new ArrayList<>(Arrays.asList("Semua", "Favorit"));
        r.addAll(Arrays.asList(KATEGORI));
        return r.toArray(new String[0]);
    }

    private List<JSONObject> filteredNotes() {
        List<JSONObject> r = new ArrayList<>();
        String qq = noteQuery.toLowerCase();
        for (JSONObject n : activeNotes()) {
            if (filterCat.equals("Favorit") && !n.optBoolean("fav")) continue;
            if (!filterCat.equals("Semua") && !filterCat.equals("Favorit") && !filterCat.equals(n.optString("cat"))) continue;
            if (!qq.isEmpty() && !(n.optString("title").toLowerCase().contains(qq)
                    || n.optString("body").toLowerCase().contains(qq))) continue;
            r.add(n);
        }
        final int s = prefs.getInt("sort", 0);
        Collections.sort(r, (a, b) -> {
            switch (s) {
                case 1: return Long.compare(a.optLong("modified"), b.optLong("modified"));
                case 2: return a.optString("title").compareToIgnoreCase(b.optString("title"));
                case 3: return b.optString("title").compareToIgnoreCase(a.optString("title"));
                default: return Long.compare(b.optLong("modified"), a.optLong("modified"));
            }
        });
        return r;
    }

    private void showNotes() {
        LinearLayout l = newScreen("Catatan", this::showMain);
        btn(l, "Catatan baru", this::newNoteFlow);
        EditText q = field(l, "Cari catatan", "Judul atau isi catatan", noteQuery, false);
        btn(l, "Cari", () -> { noteQuery = q.getText().toString().trim(); showNotes(); });
        btn(l, "Kategori: " + filterCat, () -> {
            String[] c = catFilterList();
            pick("Pilih kategori", c, idx(c, filterCat), i -> { filterCat = c[i]; showNotes(); });
        });
        btn(l, "Urutan: " + URUTAN[prefs.getInt("sort", 0)], () ->
                pick("Urutkan catatan", URUTAN, prefs.getInt("sort", 0), i -> {
                    prefs.edit().putInt("sort", i).apply();
                    showNotes();
                }));
        btn(l, "Sampah", this::showTrash);
        List<JSONObject> items = filteredNotes();
        l.addView(tv(items.size() + " catatan", 16));
        for (JSONObject n : items) btn(l, noteLabel(n), () -> openNote(n, this::showNotes));
        if (items.isEmpty()) l.addView(tv("Belum ada catatan.", 16));
    }

    private void newNoteFlow() {
        JSONObject n = newNote("", "", "Pribadi");
        openNote(n, () -> { discardIfEmpty(n); showNotes(); });
    }

    private void openNote(JSONObject n, Runnable back) {
        prefs.edit().putString("lastNote", n.optString("id")).apply();
        List<String> lb = new ArrayList<>();
        List<Runnable> ac = new ArrayList<>();

        lb.add("Tandai atau lepas favorit");
        ac.add(() -> {
            put(n, "fav", !n.optBoolean("fav"));
            saveDb();
            say(n.optBoolean("fav") ? "Ditandai sebagai favorit" : "Dilepas dari favorit");
        });
        lb.add("Ubah kategori");
        ac.add(() -> pick("Pilih kategori", KATEGORI, idx(KATEGORI, n.optString("cat")), i -> {
            put(n, "cat", KATEGORI[i]);
            saveDb();
            say("Kategori: " + KATEGORI[i]);
        }));
        if (!n.optString("uri", "").isEmpty()) {
            lb.add("Simpan ke file TXT asli");
            ac.add(() -> {
                try {
                    writeUri(Uri.parse(n.optString("uri")), edBody.getText().toString());
                    say("File TXT asli berhasil disimpan");
                } catch (Exception e) {
                    say("Gagal menyimpan ke file asli. Gunakan simpan salinan.");
                }
            });
        }
        lb.add("Ganti nama");
        ac.add(() -> prompt("Nama baru", edTitle.getText().toString(), nm -> {
            String baru = nm.trim();
            if (baru.isEmpty()) { say("Nama tidak boleh kosong"); return; }
            edTitle.setText(baru);
            String us = n.optString("uri", "");
            if (!us.isEmpty()) {
                try {
                    Uri nu = DocumentsContract.renameDocument(getContentResolver(), Uri.parse(us), safeName(baru) + ".txt");
                    if (nu != null) put(n, "uri", nu.toString());
                    say("Nama catatan dan file TXT diganti");
                } catch (Exception e) {
                    say("Nama catatan diganti, tetapi file asli tidak dapat diganti namanya");
                }
            } else {
                say("Nama diganti");
            }
        }));
        lb.add("Simpan versi ke riwayat");
        ac.add(() -> {
            JSONArray h = n.optJSONArray("history");
            if (h == null) { h = new JSONArray(); put(n, "history", h); }
            JSONObject v = new JSONObject();
            put(v, "time", now());
            put(v, "body", edBody.getText().toString());
            h.put(v);
            while (h.length() > 10) h.remove(0);
            saveDb();
            say("Versi disimpan. Riwayat: " + h.length() + " versi");
        });
        lb.add("Lihat riwayat versi");
        ac.add(() -> {
            JSONArray h = n.optJSONArray("history");
            if (h == null || h.length() == 0) { say("Belum ada riwayat versi"); return; }
            String[] it = new String[h.length()];
            for (int k = 0; k < it.length; k++) {
                JSONObject v = h.optJSONObject(h.length() - 1 - k);
                it[k] = fmt(v.optLong("time")) + ", " + countWords(v.optString("body")) + " kata";
            }
            choose("Riwayat versi", it, k -> confirm(
                    "Kembalikan catatan ke versi ini? Teks sekarang bisa dibatalkan lewat menu Batalkan perubahan terakhir.",
                    () -> {
                        JSONObject v = h.optJSONObject(h.length() - 1 - k);
                        undoText = edBody.getText().toString();
                        edBody.setText(v.optString("body"));
                        say("Versi dikembalikan");
                    }));
        });
        lb.add("Duplikat catatan");
        ac.add(() -> {
            if (currentSave != null) { currentSave.run(); dirty = false; }
            newNote(n.optString("title") + " salinan", n.optString("body"), n.optString("cat"));
            say("Catatan diduplikat");
        });
        lb.add("Hapus catatan");
        ac.add(() -> confirmDelete("Pindahkan catatan ini ke Sampah?", () -> {
            currentSave = null;
            dirty = false;
            put(n, "deleted", true);
            saveDb();
            say("Catatan dipindahkan ke Sampah");
            back.run();
        }));

        openEditor("Editor catatan", "Judul catatan", n.optString("title"), n.optString("body"), true, back,
                (t, b) -> {
                    String tt = t.trim();
                    if (tt.isEmpty() && !b.trim().isEmpty()) tt = "Tanpa judul";
                    put(n, "title", tt);
                    put(n, "body", b);
                    put(n, "modified", now());
                    saveDb();
                },
                lb.toArray(new String[0]), ac.toArray(new Runnable[0]), "note_" + n.optString("id"));
    }

    private void showTrash() {
        LinearLayout l = newScreen("Sampah", this::showNotes);
        List<JSONObject> d = new ArrayList<>();
        for (int i = 0; i < notes.length(); i++) {
            JSONObject n = notes.optJSONObject(i);
            if (n != null && n.optBoolean("deleted")) d.add(n);
        }
        l.addView(tv(d.size() + " catatan di Sampah", 16));
        if (!d.isEmpty()) {
            btn(l, "Kosongkan Sampah", () -> confirm("Semua catatan di Sampah akan dihapus permanen. Lanjutkan?", () -> {
                for (JSONObject n : new ArrayList<>(d)) removeFrom(notes, n);
                saveDb();
                say("Sampah dikosongkan");
                showTrash();
            }));
        }
        for (JSONObject n : d) {
            btn(l, noteLabel(n), () -> choose("Catatan di Sampah", new String[]{"Pulihkan", "Hapus permanen"}, i -> {
                if (i == 0) {
                    put(n, "deleted", false);
                    saveDb();
                    say("Catatan dipulihkan");
                    showTrash();
                } else {
                    confirm("Hapus permanen catatan ini?", () -> {
                        removeFrom(notes, n);
                        saveDb();
                        say("Catatan dihapus permanen");
                        showTrash();
                    });
                }
            }));
        }
    }

    // =====================================================================
    // Editor
    // =====================================================================
    private void flushEditor() {
        if (dirty && currentSave != null) currentSave.run();
        dirty = false;
    }

    private void openEditor(String screenTitle, String titleLabel, String title, String body, boolean titleEditable,
                            Runnable back, BiConsumer<String, String> saver, String[] xl, Runnable[] xa, String readKeyArg) {
        edScreenTitle = screenTitle; edTitleLabel = titleLabel; edTitleEditable = titleEditable;
        edBack = back; edSaver = saver; edExtraLabels = xl; edExtraActs = xa; edReadKey = readKeyArg;
        undoText = null;

        Runnable leave = () -> {
            if (dirty && !prefs.getBoolean("autosave", true)) {
                new AlertDialog.Builder(this).setMessage("Simpan perubahan sebelum keluar?")
                        .setPositiveButton("Simpan", (d, w) -> { flushEditor(); back.run(); })
                        .setNegativeButton("Buang", (d, w) -> { dirty = false; back.run(); })
                        .setNeutralButton("Batal", null).show();
            } else {
                flushEditor();
                back.run();
            }
        };

        LinearLayout l = newScreen(screenTitle, leave);
        edTitle = field(l, titleLabel, "Tanpa judul", title, false);
        edTitle.setEnabled(titleEditable);
        edBody = field(l, "Isi tulisan", "Ketik di sini", body, true);
        styleEditor();

        lastWc = countWords(body);
        currentSave = () -> {
            String tt = edTitle.getText().toString(), bb = edBody.getText().toString();
            saver.accept(tt, bb);
            trackWords(countWords(bb));
        };
        dirty = false;
        autosaveTask = () -> {
            if (dirty && currentSave != null) { currentSave.run(); dirty = false; }
        };
        TextWatcher tw = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable e) {
                dirty = true;
                handler.removeCallbacks(autosaveTask);
                if (prefs.getBoolean("autosave", true)) handler.postDelayed(autosaveTask, 1500);
            }
        };
        edTitle.addTextChangedListener(tw);
        edBody.addTextChangedListener(tw);

        btn(l, "Simpan", () -> { currentSave.run(); dirty = false; say("Berhasil disimpan"); });
        btn(l, "Menu editor", this::showEditorMenu);
        btn(l, "Kembali", leave);
    }

    private void reopenEditor() {
        openEditor(edScreenTitle, edTitleLabel, edTitle.getText().toString(), edBody.getText().toString(),
                edTitleEditable, edBack, edSaver, edExtraLabels, edExtraActs, edReadKey);
    }

    private void styleEditor() {
        int sz = prefs.getInt("size", 18);
        float sp = prefs.getFloat("spacing", 1.2f);
        int ft = prefs.getInt("font", 0);
        Typeface tf = ft == 1 ? Typeface.SERIF : (ft == 2 ? Typeface.MONOSPACE : Typeface.DEFAULT);
        for (EditText e : new EditText[]{edTitle, edBody}) { e.setTextSize(sz); e.setTypeface(tf); }
        edBody.setLineSpacing(0, sp);
    }

    private String selectedOrAll() {
        int s = edBody.getSelectionStart(), t = edBody.getSelectionEnd();
        String all = edBody.getText().toString();
        if (s < 0 || s == t) return all;
        return all.substring(Math.min(s, t), Math.max(s, t));
    }

    private void showEditorMenu() {
        String[] base = {"Salin", "Potong", "Tempel", "Pilih semua", "Cari kata", "Ganti kata",
                "Hitung kata dan karakter", "Baca dengan suara", "Bagikan", "Simpan salinan sebagai file TXT",
                "Buat PDF dari tulisan ini", "Tampilan teks", "Dikte suara", "Sisipkan tanggal dan waktu",
                "Ubah huruf besar atau kecil", "Rapikan teks", "Urutkan baris A sampai Z",
                "Pergi ke nomor baris", "Batalkan perubahan terakhir", "Centang atau lepas centang baris ini",
                "Tambah item daftar centang", "Hitung progres daftar centang", "Buat pengingat di kalender"};
        List<String> items = new ArrayList<>(Arrays.asList(base));
        items.addAll(Arrays.asList(edExtraLabels));
        choose("Menu editor", items.toArray(new String[0]), i -> {
            if (i >= base.length) { edExtraActs[i - base.length].run(); return; }
            String title = edTitle.getText().toString();
            String body = edBody.getText().toString();
            switch (i) {
                case 0: {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("catatan", selectedOrAll()));
                    say(edBody.getSelectionStart() == edBody.getSelectionEnd() ? "Seluruh teks disalin" : "Teks terpilih disalin");
                    break;
                }
                case 1: {
                    int s = edBody.getSelectionStart(), t = edBody.getSelectionEnd();
                    if (s < 0 || s == t) { say("Pilih teks dulu sebelum memotong"); break; }
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("catatan", selectedOrAll()));
                    edBody.getText().delete(Math.min(s, t), Math.max(s, t));
                    say("Teks dipotong");
                    break;
                }
                case 2: {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    ClipData cd = cm.getPrimaryClip();
                    if (cd == null || cd.getItemCount() == 0 || cd.getItemAt(0).getText() == null) { say("Papan klip kosong"); break; }
                    int s = Math.max(edBody.getSelectionStart(), 0), t = Math.max(edBody.getSelectionEnd(), 0);
                    edBody.getText().replace(Math.min(s, t), Math.max(s, t), cd.getItemAt(0).getText());
                    say("Teks ditempel");
                    break;
                }
                case 3:
                    edBody.requestFocus();
                    edBody.selectAll();
                    say("Semua teks dipilih");
                    break;
                case 4:
                    prompt("Cari kata", lastFind, q -> {
                        if (q.isEmpty()) { say("Kata yang dicari kosong"); return; }
                        lastFind = q;
                        findNext(q);
                    });
                    break;
                case 5: replaceDialog(); break;
                case 6: {
                    int chars = body.length();
                    int noSpace = body.replaceAll("\\s", "").length();
                    int lines = body.isEmpty() ? 0 : body.split("\n", -1).length;
                    message("Jumlah", "Kata: " + countWords(body) + "\nKarakter: " + chars
                            + "\nKarakter tanpa spasi: " + noSpace + "\nBaris: " + lines);
                    break;
                }
                case 7: {
                    currentSave.run();
                    dirty = false;
                    showReader(title, body, edReadKey, this::reopenEditor);
                    break;
                }
                case 8: shareText(title, body); break;
                case 9: saveText(title.isEmpty() ? "Catatan" : title, body); break;
                case 10: pdfOptions(title, body); break;
                case 11: showViewMenu(); break;
                case 12: {
                    Intent si = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                    si.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                    si.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID");
                    si.putExtra(RecognizerIntent.EXTRA_PROMPT, "Silakan bicara");
                    try { startActivityForResult(si, REQ_SPEECH); }
                    catch (Exception e) { say("Fitur dikte tidak tersedia di HP ini"); }
                    break;
                }
                case 13: {
                    String ts = new SimpleDateFormat("dd MMMM yyyy, HH:mm", new Locale("id", "ID")).format(new Date());
                    int a = Math.max(edBody.getSelectionStart(), 0), b = Math.max(edBody.getSelectionEnd(), 0);
                    edBody.getText().replace(Math.min(a, b), Math.max(a, b), ts);
                    say("Tanggal dan waktu disisipkan");
                    break;
                }
                case 14:
                    choose("Ubah huruf", new String[]{"HURUF BESAR", "huruf kecil", "Kapital Tiap Kata"}, k -> {
                        if (k == 0) transformText(x -> x.toUpperCase(), "Diubah ke huruf besar");
                        else if (k == 1) transformText(x -> x.toLowerCase(), "Diubah ke huruf kecil");
                        else transformText(x -> titleCase(x), "Diubah ke kapital tiap kata");
                    });
                    break;
                case 15:
                    transformText(x -> x.replaceAll("[ \\t]+", " ").replaceAll(" ?\\n ?", "\n").replaceAll("\\n{3,}", "\n\n"),
                            "Teks dirapikan");
                    break;
                case 16:
                    transformText(x -> {
                        List<String> ln = new ArrayList<>(Arrays.asList(x.split("\n", -1)));
                        Collections.sort(ln, String.CASE_INSENSITIVE_ORDER);
                        return String.join("\n", ln);
                    }, "Baris diurutkan");
                    break;
                case 17:
                    prompt("Nomor baris", "", sNo -> {
                        try {
                            int no = Integer.parseInt(sNo.trim());
                            String[] ln = edBody.getText().toString().split("\n", -1);
                            if (no < 1 || no > ln.length) { say("Baris tidak ada. Jumlah baris " + ln.length); return; }
                            int off = 0;
                            for (int k = 0; k < no - 1; k++) off += ln[k].length() + 1;
                            edBody.requestFocus();
                            edBody.setSelection(off);
                            say("Baris " + no + ": " + (ln[no - 1].isEmpty() ? "kosong" : ln[no - 1]));
                        } catch (Exception e) {
                            say("Nomor tidak valid");
                        }
                    });
                    break;
                case 18:
                    if (undoText == null) { say("Tidak ada perubahan untuk dibatalkan"); break; }
                    edBody.setText(undoText);
                    undoText = null;
                    say("Perubahan terakhir dibatalkan");
                    break;
                case 19: {
                    String all = edBody.getText().toString();
                    int pos = Math.max(edBody.getSelectionStart(), 0);
                    int ls = all.lastIndexOf('\n', pos - 1) + 1;
                    int le = all.indexOf('\n', ls);
                    if (le < 0) le = all.length();
                    String line = all.substring(ls, le);
                    String nl;
                    String msg;
                    if (line.startsWith("[ ] ")) { nl = "[x] " + line.substring(4); msg = "Item dicentang"; }
                    else if (line.startsWith("[x] ") || line.startsWith("[X] ")) { nl = "[ ] " + line.substring(4); msg = "Centang dilepas"; }
                    else { nl = "[ ] " + line; msg = "Baris dijadikan item daftar centang"; }
                    undoText = all;
                    edBody.getText().replace(ls, le, nl);
                    say(msg);
                    break;
                }
                case 20: {
                    String all = edBody.getText().toString();
                    int pos = Math.max(edBody.getSelectionStart(), 0);
                    int ls = all.lastIndexOf('\n', pos - 1) + 1;
                    int le = all.indexOf('\n', ls);
                    if (le < 0) le = all.length();
                    edBody.getText().insert(le, "\n[ ] ");
                    edBody.requestFocus();
                    edBody.setSelection(le + 5);
                    say("Item baru ditambahkan");
                    break;
                }
                case 21: {
                    int done = 0, todo = 0;
                    for (String ln : edBody.getText().toString().split("\n")) {
                        if (ln.startsWith("[x] ") || ln.startsWith("[X] ")) done++;
                        else if (ln.startsWith("[ ] ")) todo++;
                    }
                    if (done + todo == 0) say("Belum ada item daftar centang");
                    else message("Progres", done + " dari " + (done + todo) + " item selesai.\nSisa " + todo + " item.");
                    break;
                }
                case 22: {
                    Intent ci = new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI);
                    ci.putExtra(CalendarContract.Events.TITLE, title.isEmpty() ? "Pengingat catatan" : title);
                    ci.putExtra(CalendarContract.Events.DESCRIPTION, body.length() > 500 ? body.substring(0, 500) : body);
                    try { startActivity(ci); } catch (Exception e) { say("Aplikasi kalender tidak tersedia"); }
                }
                    break;
                default: break;
            }
        });
    }

    private void transformText(java.util.function.Function<String, String> f, String done) {
        String all = edBody.getText().toString();
        int s = edBody.getSelectionStart(), t = edBody.getSelectionEnd();
        undoText = all;
        if (s < 0 || s == t) {
            edBody.setText(f.apply(all));
        } else {
            int a = Math.min(s, t), b = Math.max(s, t);
            edBody.getText().replace(a, b, f.apply(all.substring(a, b)));
        }
        say(done + ". Untuk membatalkan, pilih Batalkan perubahan terakhir");
    }

    private String titleCase(String s) {
        StringBuilder sb = new StringBuilder();
        boolean up = true;
        for (char c : s.toCharArray()) {
            if (Character.isLetter(c)) {
                sb.append(up ? Character.toUpperCase(c) : Character.toLowerCase(c));
                up = false;
            } else {
                sb.append(c);
                up = Character.isWhitespace(c);
            }
        }
        return sb.toString();
    }

    private void trackWords(int wc) {
        int d = wc - lastWc;
        lastWc = wc;
        if (d <= 0) return;
        String day = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        int total = prefs.getInt("words_" + day, 0) + d;
        prefs.edit().putInt("words_" + day, total).apply();
        int goal = prefs.getInt("goal", 0);
        if (goal > 0 && total >= goal && !prefs.getBoolean("goal_" + day, false)) {
            prefs.edit().putBoolean("goal_" + day, true).apply();
            say("Target menulis harian tercapai: " + total + " kata");
        }
    }

    private int wordsToday() {
        return prefs.getInt("words_" + new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date()), 0);
    }

    private String hashPin(String pin) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(("catatan:" + pin).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (Exception e) {
            return pin;
        }
    }

    private void pinPrompt(String title, Consumer<String> ok) {
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        EditText e = new EditText(this);
        e.setHint(title);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        box.addView(e, mw());
        new AlertDialog.Builder(this).setTitle(title).setView(box)
                .setPositiveButton("OK", (d, w) -> ok.accept(e.getText().toString().trim()))
                .setNegativeButton("Batal", null).show();
    }

    private void setNewPin() {
        pinPrompt("PIN baru (minimal 4 angka)", p1 -> {
            if (p1.length() < 4) { say("PIN minimal 4 angka"); return; }
            pinPrompt("Ulangi PIN", p2 -> {
                if (!p1.equals(p2)) { say("PIN tidak sama"); return; }
                prefs.edit().putString("pin", hashPin(p1)).apply();
                say("PIN aktif. Jangan lupa PIN ini, tidak ada cara memulihkannya selain menghapus data aplikasi");
                showSettings();
            });
        });
    }

    private void pinMenu() {
        String cur = prefs.getString("pin", "");
        if (cur.isEmpty()) {
            setNewPin();
        } else {
            choose("PIN aplikasi", new String[]{"Ubah PIN", "Matikan PIN"}, i ->
                    pinPrompt("Masukkan PIN saat ini", p0 -> {
                        if (!hashPin(p0).equals(cur)) { say("PIN salah"); return; }
                        if (i == 1) {
                            prefs.edit().remove("pin").apply();
                            say("PIN dimatikan");
                            showSettings();
                        } else {
                            setNewPin();
                        }
                    }));
        }
    }

    private void showLock() {
        LinearLayout l = newScreen(APP_NAME + " terkunci", null);
        EditText e = field(l, "Masukkan PIN", "PIN", "", false);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        btn(l, "Buka", () -> {
            if (hashPin(e.getText().toString().trim()).equals(prefs.getString("pin", ""))) {
                showMain();
            } else {
                say("PIN salah");
                e.setText("");
            }
        });
    }

    private void findNext(String q) {
        String lo = edBody.getText().toString().toLowerCase();
        String ql = q.toLowerCase();
        int count = 0, pos = 0;
        while ((pos = lo.indexOf(ql, pos)) >= 0) { count++; pos += ql.length(); }
        if (count == 0) { say("Kata " + q + " tidak ditemukan"); return; }
        int from = Math.max(edBody.getSelectionEnd(), 0);
        int at = lo.indexOf(ql, from);
        boolean wrapped = false;
        if (at < 0) { at = lo.indexOf(ql); wrapped = true; }
        edBody.requestFocus();
        edBody.setSelection(at, at + q.length());
        say("Ditemukan " + count + " kali. " + (wrapped ? "Kembali ke awal. " : "") + "Pada karakter " + (at + 1));
    }

    private void replaceDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        EditText a = dlgField(box, "Kata yang dicari");
        EditText b = dlgField(box, "Diganti dengan");
        new AlertDialog.Builder(this).setTitle("Ganti kata").setView(box)
                .setPositiveButton("Ganti semua", (d, w) -> {
                    String f = a.getText().toString();
                    if (f.isEmpty()) { say("Kata yang dicari kosong"); return; }
                    String src = edBody.getText().toString();
                    Matcher m = Pattern.compile(Pattern.quote(f), Pattern.CASE_INSENSITIVE).matcher(src);
                    int c = 0;
                    while (m.find()) c++;
                    if (c == 0) { say("Kata tidak ditemukan"); return; }
                    m.reset();
                    undoText = src;
                    edBody.setText(m.replaceAll(Matcher.quoteReplacement(b.getText().toString())));
                    say(c + " kata diganti");
                })
                .setNegativeButton("Batal", null).show();
    }

    private void showViewMenu() {
        choose("Tampilan teks", new String[]{"Ukuran teks", "Jarak baris", "Jenis tampilan"}, i -> {
            if (i == 0) {
                pick("Ukuran teks", ls(UKURAN), idx(UKURAN, prefs.getInt("size", 18)), k -> {
                    prefs.edit().putInt("size", UKURAN[k]).apply(); styleEditor(); say("Ukuran teks " + UKURAN[k]);
                });
            } else if (i == 1) {
                pick("Jarak baris", ls(JARAK, ""), idx(JARAK, prefs.getFloat("spacing", 1.2f)), k -> {
                    prefs.edit().putFloat("spacing", JARAK[k]).apply(); styleEditor(); say("Jarak baris diubah");
                });
            } else {
                pick("Jenis tampilan", JENIS, prefs.getInt("font", 0), k -> {
                    prefs.edit().putInt("font", k).apply(); styleEditor(); say("Jenis tampilan " + JENIS[k]);
                });
            }
        });
    }

    // =====================================================================
    // Novel dan cerita
    // =====================================================================
    private int novelWords(JSONObject nv) {
        int w = 0;
        JSONArray c = nv.optJSONArray("chapters");
        if (c != null) for (int i = 0; i < c.length(); i++) {
            JSONObject ch = c.optJSONObject(i);
            if (ch != null) w += countWords(ch.optString("text"));
        }
        return w;
    }

    private String novelText(JSONObject nv, boolean withTitle) {
        StringBuilder sb = new StringBuilder();
        if (withTitle) sb.append(nv.optString("title")).append("\n");
        String a = nv.optString("author");
        if (!a.isEmpty()) sb.append("Oleh ").append(a).append("\n");
        sb.append("Genre: ").append(nv.optString("genre")).append("\n\n");
        String sy = nv.optString("synopsis");
        if (!sy.isEmpty()) sb.append("Sinopsis\n").append(sy).append("\n\n");
        JSONArray c = nv.optJSONArray("chapters");
        if (c != null) for (int i = 0; i < c.length(); i++) {
            JSONObject ch = c.optJSONObject(i);
            if (ch == null) continue;
            sb.append("Bab ").append(i + 1).append(": ").append(ch.optString("title")).append("\n\n")
                    .append(ch.optString("text")).append("\n\n");
        }
        return sb.toString();
    }

    private void chooseNovel(Consumer<JSONObject> cb) {
        List<JSONObject> list = new ArrayList<>();
        for (int i = 0; i < novels.length(); i++) if (novels.optJSONObject(i) != null) list.add(novels.optJSONObject(i));
        if (list.isEmpty()) { say("Belum ada novel"); return; }
        String[] items = new String[list.size()];
        for (int i = 0; i < items.length; i++) items[i] = list.get(i).optString("title");
        choose("Pilih novel", items, i -> cb.accept(list.get(i)));
    }

    private void chooseNote(Consumer<JSONObject> cb) {
        List<JSONObject> list = activeNotes();
        if (list.isEmpty()) { say("Belum ada catatan"); return; }
        String[] items = new String[list.size()];
        for (int i = 0; i < items.length; i++) {
            String t = list.get(i).optString("title");
            items[i] = t.isEmpty() ? "Tanpa judul" : t;
        }
        choose("Pilih catatan", items, i -> cb.accept(list.get(i)));
    }

    private void showNovels() {
        LinearLayout l = newScreen("Novel dan Cerita", this::showMain);
        btn(l, "Proyek novel atau cerita baru", () -> novelForm(null));
        boolean any = false;
        for (int i = 0; i < novels.length(); i++) {
            JSONObject nv = novels.optJSONObject(i);
            if (nv == null) continue;
            any = true;
            JSONArray c = nv.optJSONArray("chapters");
            btn(l, nv.optString("title") + ". " + nv.optString("genre") + ". "
                    + (c == null ? 0 : c.length()) + " bab. " + novelWords(nv) + " kata.", () -> showNovel(nv));
        }
        if (!any) l.addView(tv("Belum ada proyek novel atau cerita.", 16));
    }

    private void novelForm(JSONObject ex) {
        final Runnable back;
        if (ex == null) back = this::showNovels; else back = () -> showNovel(ex);
        LinearLayout l = newScreen(ex == null ? "Proyek baru" : "Ubah informasi", back);
        EditText t = field(l, "Judul", "Judul novel atau cerita", ex == null ? "" : ex.optString("title"), false);
        EditText a = field(l, "Nama penulis", "Nama penulis", ex == null ? "" : ex.optString("author"), false);
        EditText s = field(l, "Sinopsis", "Ringkasan cerita", ex == null ? "" : ex.optString("synopsis"), true);
        s.setMinLines(4);
        final String[] genre = {ex == null ? GENRE[0] : ex.optString("genre", GENRE[0])};
        Button gb = btn(l, "Genre: " + genre[0], () -> { });
        gb.setOnClickListener(v -> pick("Pilih genre", GENRE, idx(GENRE, genre[0]), i -> {
            genre[0] = GENRE[i];
            gb.setText("Genre: " + genre[0]);
        }));
        btn(l, "Simpan", () -> {
            String title = t.getText().toString().trim();
            if (title.isEmpty()) { say("Judul tidak boleh kosong"); return; }
            JSONObject nv = ex;
            if (nv == null) {
                nv = new JSONObject();
                put(nv, "id", String.valueOf(System.nanoTime()));
                put(nv, "chapters", new JSONArray());
                novels.put(nv);
            }
            put(nv, "title", title);
            put(nv, "author", a.getText().toString().trim());
            put(nv, "synopsis", s.getText().toString().trim());
            put(nv, "genre", genre[0]);
            put(nv, "modified", now());
            saveDb();
            say("Proyek berhasil disimpan");
            showNovel(nv);
        });
        btn(l, "Batal", back);
    }

    private void showNovel(JSONObject nv) {
        LinearLayout l = newScreen(nv.optString("title"), this::showNovels);
        JSONArray chs = nv.optJSONArray("chapters");
        int n = chs.length();
        String a = nv.optString("author");
        l.addView(tv((a.isEmpty() ? "" : "Penulis: " + a + "\n") + "Genre: " + nv.optString("genre") + "\n"
                + n + " bab, " + novelWords(nv) + " kata\nSinopsis: "
                + (nv.optString("synopsis").isEmpty() ? "belum ada" : nv.optString("synopsis")), 16));
        btn(l, "Tambah bab baru", () -> {
            JSONObject ch = new JSONObject();
            put(ch, "id", String.valueOf(System.nanoTime()));
            put(ch, "title", "Bab " + (chs.length() + 1));
            put(ch, "text", "");
            chs.put(ch);
            saveDb();
            openChapter(nv, chs.length() - 1);
        });
        btn(l, "Ubah informasi novel", () -> novelForm(nv));
        btn(l, "Baca seluruh novel dengan suara", () ->
                showReader(nv.optString("title"), novelText(nv, true), "novel_" + nv.optString("id"), () -> showNovel(nv)));
        btn(l, "Ekspor ke TXT", () -> saveText(nv.optString("title"), novelText(nv, true)));
        btn(l, "Ekspor ke PDF", () -> pdfOptions(nv.optString("title"), novelText(nv, false)));
        btn(l, "Hapus novel", () -> confirmDelete("Hapus novel ini beserta semua babnya? Tindakan ini tidak bisa dibatalkan.", () -> {
            removeFrom(novels, nv);
            saveDb();
            say("Novel dihapus");
            showNovels();
        }));
        for (int i = 0; i < n; i++) {
            JSONObject ch = chs.optJSONObject(i);
            if (ch == null) continue;
            final int k = i;
            btn(l, "Bab " + (i + 1) + ": " + ch.optString("title") + ". " + countWords(ch.optString("text")) + " kata",
                    () -> openChapter(nv, k));
        }
    }

    private void openChapter(JSONObject nv, int index) {
        JSONArray chs = nv.optJSONArray("chapters");
        JSONObject ch = chs.optJSONObject(index);
        if (ch == null) { showNovel(nv); return; }
        final int[] pos = {index};
        String[] xl = {"Pindahkan bab ke atas", "Pindahkan bab ke bawah", "Hapus bab"};
        Runnable[] xa = {
                () -> {
                    if (pos[0] <= 0) { say("Bab ini sudah paling atas"); return; }
                    swapChapter(chs, pos[0], pos[0] - 1);
                    pos[0]--;
                    saveDb();
                    say("Bab sekarang urutan " + (pos[0] + 1));
                },
                () -> {
                    if (pos[0] >= chs.length() - 1) { say("Bab ini sudah paling bawah"); return; }
                    swapChapter(chs, pos[0], pos[0] + 1);
                    pos[0]++;
                    saveDb();
                    say("Bab sekarang urutan " + (pos[0] + 1));
                },
                () -> confirmDelete("Hapus bab ini?", () -> {
                    currentSave = null;
                    dirty = false;
                    chs.remove(pos[0]);
                    saveDb();
                    say("Bab dihapus");
                    showNovel(nv);
                })
        };
        openEditor("Editor bab", "Judul bab", ch.optString("title"), ch.optString("text"), true,
                () -> showNovel(nv),
                (t, b) -> {
                    put(ch, "title", t.trim().isEmpty() ? "Bab " + (pos[0] + 1) : t.trim());
                    put(ch, "text", b);
                    put(nv, "modified", now());
                    saveDb();
                },
                xl, xa, "chap_" + nv.optString("id") + "_" + ch.optString("id"));
    }

    private void swapChapter(JSONArray a, int i, int j) {
        JSONObject x = a.optJSONObject(i), y = a.optJSONObject(j);
        try { a.put(i, y); a.put(j, x); } catch (JSONException e) { }
    }

    // =====================================================================
    // File TXT
    // =====================================================================
    private void showTxt() {
        LinearLayout l = newScreen("File TXT", this::showMain);
        btn(l, "Buat file TXT baru", () -> {
            JSONObject n = newNote("", "", "TXT");
            openNote(n, () -> { discardIfEmpty(n); showTxt(); });
        });
        btn(l, "Buka file TXT dari HP", () -> pickOpen(new String[]{"text/plain"}, this::openTxtUri));
        boolean any = false;
        for (JSONObject n : activeNotes()) {
            if (!"TXT".equals(n.optString("cat"))) continue;
            any = true;
            btn(l, noteLabel(n), () -> openNote(n, this::showTxt));
        }
        if (!any) l.addView(tv("Belum ada file TXT.", 16));
    }

    private void openTxtUri(Uri u) {
        try {
            String t = readUri(u);
            if (t.indexOf('\u0000') >= 0) { say("Isi file tidak dapat dibaca sebagai teks"); return; }
            String name = displayName(u);
            JSONObject n = newNote(stripExt(name), t, "TXT");
            put(n, "uri", u.toString());
            saveDb();
            say("File TXT dibuka: " + name);
            openNote(n, this::showTxt);
        } catch (Exception e) {
            say("Gagal membuka file TXT");
        }
    }

    // =====================================================================
    // PDF
    // =====================================================================
    private void showPdf() {
        LinearLayout l = newScreen("PDF", this::showMain);
        btn(l, "Buka dan baca PDF dari HP", () -> pickOpen(new String[]{"application/pdf"}, u -> {
            try {
                ParcelFileDescriptor pfd = getContentResolver().openFileDescriptor(u, "r");
                showPdfViewer(pfd, displayName(u), this::showPdf);
            } catch (Exception e) {
                say("PDF tidak dapat dibuka");
            }
        }));
        btn(l, "Buat PDF dari catatan", () -> chooseNote(n -> pdfOptions(n.optString("title"), n.optString("body"))));
        btn(l, "Buat PDF dari novel", () -> chooseNovel(nv -> pdfOptions(nv.optString("title"), novelText(nv, false))));
        btn(l, "Buat PDF dari file TXT", () -> pickOpen(new String[]{"text/plain"}, u -> {
            try {
                String t = readUri(u);
                if (t.indexOf('\u0000') >= 0) { say("Isi file tidak dapat dibaca sebagai teks"); return; }
                pdfOptions(stripExt(displayName(u)), t);
            } catch (Exception e) {
                say("File tidak dapat dibaca");
            }
        }));
    }

    private void showPdfViewer(ParcelFileDescriptor pfd, String name, Runnable back) {
        LinearLayout l = newScreen("Baca PDF", back);
        try {
            pdfPfd = pfd;
            pdfRenderer = new PdfRenderer(pfd);
        } catch (Exception e) {
            say("PDF tidak dapat dibuka. File mungkin rusak atau dilindungi sandi.");
            back.run();
            return;
        }
        pdfPage = 0;
        final int total = pdfRenderer.getPageCount();
        TextView info = tv("", 16);
        l.addView(info);
        ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        l.addView(iv, mw());
        Runnable show = () -> {
            renderPdf(iv);
            info.setText(name + "\nHalaman " + (pdfPage + 1) + " dari " + total);
            getWindow().getDecorView().announceForAccessibility("Halaman " + (pdfPage + 1) + " dari " + total);
        };
        btn(l, "Halaman sebelumnya", () -> {
            if (pdfPage > 0) { pdfPage--; show.run(); } else say("Ini halaman pertama");
        });
        btn(l, "Halaman berikutnya", () -> {
            if (pdfPage < total - 1) { pdfPage++; show.run(); } else say("Ini halaman terakhir");
        });
        btn(l, "Pergi ke halaman", () -> prompt("Nomor halaman (1 sampai " + total + ")", "", s -> {
            try {
                int p = Integer.parseInt(s.trim());
                if (p < 1 || p > total) { say("Halaman tidak ada"); return; }
                pdfPage = p - 1;
                show.run();
            } catch (Exception e) {
                say("Nomor tidak valid");
            }
        }));
        l.addView(tv("Catatan: versi ini hanya menampilkan halaman dan jumlah halaman. "
                + "Membacakan atau mencari teks di dalam PDF belum tersedia. "
                + "Jika PDF berupa hasil pindai gambar, teksnya memang tidak bisa dibaca langsung.", 14));
        btn(l, "Tutup", back);
        show.run();
    }

    private void renderPdf(ImageView iv) {
        try {
            PdfRenderer.Page p = pdfRenderer.openPage(pdfPage);
            int w = p.getWidth() * 2, h = p.getHeight() * 2;
            Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            bm.eraseColor(Color.WHITE);
            p.render(bm, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            p.close();
            iv.setImageBitmap(bm);
            iv.setContentDescription("Tampilan halaman " + (pdfPage + 1));
        } catch (Exception e) {
            say("Gagal menampilkan halaman");
        }
    }

    private void closePdf() {
        try {
            if (pdfRenderer != null) pdfRenderer.close();
            if (pdfPfd != null) pdfPfd.close();
        } catch (Exception e) { }
        pdfRenderer = null;
        pdfPfd = null;
    }

    private void pdfOptions(String title, String text) {
        if (text.trim().isEmpty()) { say("Tidak ada isi untuk dijadikan PDF"); return; }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        EditText name = dlgField(box, "Nama dokumen");
        name.setText(safeName(title.isEmpty() ? "Dokumen" : title));
        Spinner paper = dlgSpinner(box, "Ukuran kertas", new String[]{"A4", "Letter", "A5"});
        Spinner font = dlgSpinner(box, "Ukuran tulisan", new String[]{"10", "12", "14", "16", "18", "20"});
        font.setSelection(1);
        Spinner ori = dlgSpinner(box, "Orientasi halaman", new String[]{"Tegak", "Mendatar"});
        new AlertDialog.Builder(this).setTitle("Pengaturan PDF").setView(box)
                .setPositiveButton("Pilih lokasi simpan", (d, w) -> {
                    String nm = name.getText().toString().trim();
                    String fname = safeName(nm.isEmpty() ? "Dokumen" : nm);
                    int pp = paper.getSelectedItemPosition();
                    int fs = Integer.parseInt((String) font.getSelectedItem());
                    boolean land = ori.getSelectedItemPosition() == 1;
                    pickCreate(fname + ".pdf", "application/pdf", u -> makePdfAsync(title, text, pp, fs, land, u));
                })
                .setNegativeButton("Batal", null).show();
    }

    private void makePdfAsync(String title, String text, int paper, int fontSize, boolean land, Uri u) {
        say("Membuat PDF, mohon tunggu");
        new Thread(() -> {
            boolean ok = true;
            try (OutputStream o = getContentResolver().openOutputStream(u)) {
                if (o == null) throw new IOException("null");
                buildPdf(title, text, paper, fontSize, land, o);
            } catch (Exception e) {
                ok = false;
            }
            final boolean res = ok;
            runOnUiThread(() -> say(res ? "PDF berhasil dibuat" : "Gagal membuat PDF"));
        }).start();
    }

    private void buildPdf(String title, String text, int paper, int fontSize, boolean land, OutputStream out) throws IOException {
        int[][] sizes = {{595, 842}, {612, 792}, {420, 595}};
        int w = land ? sizes[paper][1] : sizes[paper][0];
        int h = land ? sizes[paper][0] : sizes[paper][1];
        int margin = 40;
        float maxW = w - 2 * margin;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.BLACK);
        p.setTextSize(fontSize);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(Color.BLACK);
        tp.setTypeface(Typeface.DEFAULT_BOLD);
        tp.setTextSize(fontSize + 6);

        List<String> lines = new ArrayList<>();
        List<Boolean> bold = new ArrayList<>();
        if (!title.trim().isEmpty()) {
            List<String> tl = new ArrayList<>();
            wrapInto(title.trim(), tp, maxW, tl);
            for (String s : tl) { lines.add(s); bold.add(true); }
            lines.add(""); bold.add(false);
        }
        List<String> bl = new ArrayList<>();
        for (String para : text.replace("\r", "").replace("\t", "    ").split("\n", -1)) wrapInto(para, p, maxW, bl);
        for (String s : bl) { lines.add(s); bold.add(false); }

        float lh = fontSize * 1.4f;
        PdfDocument doc = new PdfDocument();
        try {
            int pageNo = 1;
            PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(w, h, pageNo).create());
            Canvas c = page.getCanvas();
            float y = margin + fontSize;
            for (int i = 0; i < lines.size(); i++) {
                if (y > h - margin) {
                    doc.finishPage(page);
                    pageNo++;
                    page = doc.startPage(new PdfDocument.PageInfo.Builder(w, h, pageNo).create());
                    c = page.getCanvas();
                    y = margin + fontSize;
                }
                boolean b = bold.get(i);
                c.drawText(lines.get(i), margin, y, b ? tp : p);
                y += b ? lh + 4 : lh;
            }
            doc.finishPage(page);
            doc.writeTo(out);
        } finally {
            doc.close();
        }
    }

    private void wrapInto(String para, Paint p, float maxW, List<String> out) {
        if (para.isEmpty()) { out.add(""); return; }
        StringBuilder line = new StringBuilder();
        for (String word : para.split(" ")) {
            String test = line.length() == 0 ? word : line + " " + word;
            if (p.measureText(test) <= maxW) {
                line.setLength(0);
                line.append(test);
            } else {
                if (line.length() > 0) { out.add(line.toString()); line.setLength(0); }
                String wd = word;
                while (p.measureText(wd) > maxW && wd.length() > 1) {
                    int n = p.breakText(wd, true, maxW, null);
                    if (n <= 0) n = 1;
                    out.add(wd.substring(0, n));
                    wd = wd.substring(n);
                }
                line.append(wd);
            }
        }
        if (line.length() > 0) out.add(line.toString());
    }

    // =====================================================================
    // Konversi file
    // =====================================================================
    private void showConvert() {
        LinearLayout l = newScreen("Konversi File", this::showMain);
        l.addView(tv("Format yang didukung: catatan, novel, TXT, dan PDF. File asli tidak pernah dihapus.", 16));
        btn(l, "Catatan ke PDF", () -> chooseNote(n -> confirm("Sumber: " + n.optString("title") + "\nHasil: PDF\nLanjutkan?",
                () -> pdfOptions(n.optString("title"), n.optString("body")))));
        btn(l, "Catatan ke TXT", () -> chooseNote(n -> confirm("Sumber: " + n.optString("title") + "\nHasil: TXT\nLanjutkan?",
                () -> saveText(n.optString("title"), n.optString("body")))));
        btn(l, "Novel ke PDF", () -> chooseNovel(nv -> confirm("Sumber: " + nv.optString("title") + "\nHasil: PDF\nLanjutkan?",
                () -> pdfOptions(nv.optString("title"), novelText(nv, false)))));
        btn(l, "Novel ke TXT", () -> chooseNovel(nv -> confirm("Sumber: " + nv.optString("title") + "\nHasil: TXT\nLanjutkan?",
                () -> saveText(nv.optString("title"), novelText(nv, true)))));
        btn(l, "File TXT ke PDF", () -> pickOpen(new String[]{"text/plain"}, u -> {
            try {
                String t = readUri(u);
                if (t.indexOf('\u0000') >= 0) { say("Isi file tidak dapat dibaca sebagai teks"); return; }
                String nm = displayName(u);
                confirm("Sumber: " + nm + "\nHasil: PDF\nLanjutkan?", () -> pdfOptions(stripExt(nm), t));
            } catch (Exception e) {
                say("File tidak dapat dibaca");
            }
        }));
        btn(l, "PDF ke TXT", () -> say("Belum didukung: teks di dalam PDF belum bisa diambil di versi ini"));
        btn(l, "Format lain (DOCX, ODT, dan sebagainya)", () -> say("Format ini belum didukung. Yang didukung: TXT dan PDF"));
    }

    // =====================================================================
    // Buku dan dokumen
    // =====================================================================
    private String fmtSize(long b) {
        if (b < 1024) return b + " byte";
        if (b < 1024 * 1024) return (b / 1024) + " KB";
        return String.format(Locale.US, "%.1f MB", b / 1048576.0);
    }

    private File uniqueFile(File dir, String name) {
        File f = new File(dir, name);
        if (!f.exists()) return f;
        String base = stripExt(name);
        String ext = name.substring(base.length());
        int i = 2;
        while (true) {
            f = new File(dir, base + " (" + i + ")" + ext);
            if (!f.exists()) return f;
            i++;
        }
    }

    private void collectDirs(File dir, List<File> out) {
        out.add(dir);
        File[] fs = dir.listFiles();
        if (fs == null) return;
        for (File f : fs) if (f.isDirectory()) collectDirs(f, out);
    }

    private void showDocs(File dir) {
        final boolean isRoot = dir.equals(docRoot());
        final Runnable back = isRoot ? (Runnable) this::showMain : () -> showDocs(dir.getParentFile());
        LinearLayout l = newScreen(isRoot ? "Buku dan Dokumen" : "Folder " + dir.getName(), back);
        btn(l, "Tambah dokumen dari HP", () -> pickOpen(new String[]{"text/plain", "application/pdf"}, u -> importDoc(u, dir)));
        btn(l, "Buat folder baru", () -> prompt("Nama folder", "", nm -> {
            if (nm.trim().isEmpty()) { say("Nama folder kosong"); return; }
            File f = new File(dir, safeName(nm));
            if (f.exists()) { say("Folder sudah ada"); return; }
            if (f.mkdirs()) { say("Folder dibuat"); showDocs(dir); } else say("Gagal membuat folder");
        }));
        String last = prefs.getString("lastDoc", "");
        if (isRoot && !last.isEmpty() && new File(last).exists()) {
            btn(l, "Buka dokumen terakhir: " + new File(last).getName(), () -> openDoc(new File(last)));
        }
        File[] fs = dir.listFiles();
        if (fs == null) fs = new File[0];
        Arrays.sort(fs, (a, b) -> {
            if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
            return a.getName().compareToIgnoreCase(b.getName());
        });
        for (File f : fs) {
            if (f.isDirectory()) btn(l, "Folder: " + f.getName(), () -> showDocs(f));
            else btn(l, f.getName() + ", " + fmtSize(f.length()), () -> docMenu(f, dir));
        }
        if (fs.length == 0) l.addView(tv("Folder ini masih kosong.", 16));
        if (!isRoot && fs.length == 0) {
            btn(l, "Hapus folder ini", () -> confirmDelete("Hapus folder kosong ini?", () -> {
                dir.delete();
                say("Folder dihapus");
                showDocs(dir.getParentFile());
            }));
        }
    }

    private void importDoc(Uri u, File dir) {
        String name = safeName(displayName(u));
        String low = name.toLowerCase();
        if (!low.endsWith(".txt") && !low.endsWith(".pdf")) {
            say("Format belum didukung. Pilih file TXT atau PDF");
            return;
        }
        File dest = uniqueFile(dir, name);
        try (InputStream in = getContentResolver().openInputStream(u); FileOutputStream o = new FileOutputStream(dest)) {
            if (in == null) throw new IOException("null");
            copyStream(in, o);
            say("Dokumen ditambahkan: " + dest.getName());
            showDocs(dir);
        } catch (Exception e) {
            dest.delete();
            say("Gagal menambahkan dokumen");
        }
    }

    private void openDoc(File f) {
        prefs.edit().putString("lastDoc", f.getAbsolutePath()).apply();
        final Runnable back = () -> showDocs(f.getParentFile());
        try {
            if (f.getName().toLowerCase().endsWith(".pdf")) {
                showPdfViewer(ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY), f.getName(), back);
            } else {
                String t = readFile(f);
                openEditor("Dokumen TXT", "Nama dokumen", f.getName(), t, false, back,
                        (tt, b) -> {
                            try { writeFile(f, b); } catch (Exception e) { say("Gagal menyimpan dokumen"); }
                        },
                        new String[0], new Runnable[0], "doc_" + f.getAbsolutePath());
            }
        } catch (Exception e) {
            say("Dokumen tidak dapat dibuka");
        }
    }

    private void docMenu(File f, File dir) {
        String[] items = {"Buka", "Ganti nama", "Salin", "Pindahkan ke folder lain", "Bagikan atau simpan ke HP", "Hapus"};
        choose(f.getName(), items, i -> {
            switch (i) {
                case 0: openDoc(f); break;
                case 1:
                    prompt("Nama baru", f.getName(), nm -> {
                        String n = safeName(nm);
                        String ext = f.getName().substring(stripExt(f.getName()).length());
                        if (!n.toLowerCase().endsWith(ext.toLowerCase())) n += ext;
                        File dest = new File(dir, n);
                        if (dest.exists()) { say("Nama itu sudah dipakai"); return; }
                        if (f.renameTo(dest)) { say("Nama diganti"); showDocs(dir); } else say("Gagal mengganti nama");
                    });
                    break;
                case 2: {
                    String base = stripExt(f.getName());
                    String ext = f.getName().substring(base.length());
                    File dest = uniqueFile(dir, base + " salinan" + ext);
                    try (FileInputStream in = new FileInputStream(f); FileOutputStream o = new FileOutputStream(dest)) {
                        copyStream(in, o);
                        say("Salinan dibuat: " + dest.getName());
                        showDocs(dir);
                    } catch (Exception e) {
                        say("Gagal membuat salinan");
                    }
                    break;
                }
                case 3: {
                    List<File> dirs = new ArrayList<>();
                    collectDirs(docRoot(), dirs);
                    dirs.remove(dir);
                    if (dirs.isEmpty()) { say("Belum ada folder lain. Buat folder dulu"); break; }
                    String root = docRoot().getAbsolutePath();
                    String[] lb = new String[dirs.size()];
                    for (int k = 0; k < lb.length; k++) {
                        String rel = dirs.get(k).getAbsolutePath().substring(root.length());
                        lb[k] = rel.isEmpty() ? "Utama" : rel.substring(1);
                    }
                    choose("Pindahkan ke", lb, k -> {
                        File dest = uniqueFile(dirs.get(k), f.getName());
                        if (f.renameTo(dest)) { say("Dipindahkan ke " + lb[k]); showDocs(dir); } else say("Gagal memindahkan");
                    });
                    break;
                }
                case 4:
                    if (f.getName().toLowerCase().endsWith(".txt")) {
                        try { shareText(f.getName(), readFile(f)); } catch (Exception e) { say("Gagal membaca dokumen"); }
                    } else {
                        pickCreate(f.getName(), "application/pdf", u -> {
                            try (FileInputStream in = new FileInputStream(f); OutputStream o = getContentResolver().openOutputStream(u)) {
                                if (o == null) throw new IOException("null");
                                copyStream(in, o);
                                say("PDF disimpan ke lokasi pilihan. Bagikan dari aplikasi file Anda");
                            } catch (Exception e) {
                                say("Gagal menyimpan PDF");
                            }
                        });
                    }
                    break;
                case 5:
                    confirmDelete("Hapus dokumen " + f.getName() + "?", () -> {
                        if (f.delete()) { say("Dokumen dihapus"); showDocs(dir); } else say("Gagal menghapus dokumen");
                    });
                    break;
                default: break;
            }
        });
    }

    // =====================================================================
    // Pembaca teks (Text-to-Speech)
    // =====================================================================
    private void initTts(String engine) {
        if (tts != null) { tts.stop(); tts.shutdown(); }
        ttsReady = false;
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true;
                tts.setLanguage(new Locale("id", "ID"));
                applyTtsPrefs();
                tts.setOnUtteranceProgressListener(ttsListener);
            } else {
                ttsReady = false;
                runOnUiThread(() -> say("Mesin suara gagal dimuat"));
            }
        }, engine);
    }

    private void applyTtsPrefs() {
        if (tts != null && ttsReady) {
            tts.setSpeechRate(prefs.getFloat("rate", 1.0f));
            tts.setPitch(prefs.getFloat("pitch", 1.0f));
        }
    }

    private List<String> splitChunks(String text) {
        List<String> r = new ArrayList<>();
        int max = Math.max(500, Math.min(3000, TextToSpeech.getMaxSpeechInputLength() - 100));
        for (String para : text.split("\n+")) {
            String p = para.trim();
            if (p.isEmpty()) continue;
            while (p.length() > max) {
                int cut = p.lastIndexOf(' ', max);
                if (cut <= 0) cut = max;
                r.add(p.substring(0, cut));
                p = p.substring(cut).trim();
            }
            if (!p.isEmpty()) r.add(p);
        }
        if (r.isEmpty()) r.add(text.trim());
        return r;
    }

    private void speakFrom(int start) {
        if (tts == null || !ttsReady) { say("Mesin suara belum siap. Coba lagi sebentar"); return; }
        applyTtsPrefs();
        tts.stop();
        if (start < 0 || start >= chunks.size()) start = 0;
        chunkIdx = start;
        for (int i = start; i < chunks.size(); i++) {
            tts.speak(chunks.get(i), TextToSpeech.QUEUE_ADD, null, "c" + i);
        }
    }

    private void showReader(String title, String text, String key, Runnable back) {
        LinearLayout l = newScreen("Pembaca teks", back);
        l.addView(tv("Membaca: " + (title.isEmpty() ? "Tanpa judul" : title), 18));
        if (text.trim().isEmpty()) {
            l.addView(tv("Tidak ada teks untuk dibacakan.", 16));
            btn(l, "Kembali", back);
            return;
        }
        readKey = key;
        chunks = splitChunks(text);
        int saved = prefs.getInt("pos_" + key, 0);
        chunkIdx = (saved >= 0 && saved < chunks.size()) ? saved : 0;
        l.addView(tv(chunks.size() + " bagian. Posisi terakhir: bagian " + (chunkIdx + 1), 16));
        btn(l, "Mulai dari awal", () -> speakFrom(0));
        btn(l, "Lanjutkan dari bagian terakhir", () -> speakFrom(chunkIdx));
        btn(l, "Jeda", () -> {
            if (tts != null) tts.stop();
            say("Dijeda pada bagian " + (chunkIdx + 1));
        });
        btn(l, "Hentikan", () -> {
            if (tts != null) tts.stop();
            chunkIdx = 0;
            prefs.edit().putInt("pos_" + key, 0).apply();
            say("Dihentikan");
        });
        btn(l, "Kecepatan suara", this::chooseRate);
        btn(l, "Tinggi suara", this::choosePitch);
        btn(l, "Pilih mesin suara", this::chooseEngine);
        btn(l, "Kembali", back);
    }

    private void chooseRate() {
        pick("Kecepatan suara", ls(SUARA, "x"), idx(SUARA, prefs.getFloat("rate", 1.0f)), i -> {
            prefs.edit().putFloat("rate", SUARA[i]).apply();
            applyTtsPrefs();
            say("Kecepatan suara " + SUARA[i]);
        });
    }

    private void choosePitch() {
        pick("Tinggi suara", ls(SUARA, "x"), idx(SUARA, prefs.getFloat("pitch", 1.0f)), i -> {
            prefs.edit().putFloat("pitch", SUARA[i]).apply();
            applyTtsPrefs();
            say("Tinggi suara " + SUARA[i]);
        });
    }

    private void chooseEngine() {
        if (tts == null) { say("Mesin suara belum siap"); return; }
        final List<TextToSpeech.EngineInfo> en = tts.getEngines();
        if (en.isEmpty()) { say("Tidak ada mesin suara terpasang"); return; }
        String[] lb = new String[en.size()];
        for (int i = 0; i < lb.length; i++) lb[i] = en.get(i).label;
        choose("Pilih mesin suara", lb, i -> {
            prefs.edit().putString("engine", en.get(i).name).apply();
            initTts(en.get(i).name);
            say("Mesin suara: " + lb[i]);
        });
    }

    private void showReaderMenu() {
        LinearLayout l = newScreen("Pembaca Teks", this::showMain);
        btn(l, "Baca catatan", () -> chooseNote(n -> showReader(n.optString("title"), n.optString("body"),
                "note_" + n.optString("id"), this::showReaderMenu)));
        btn(l, "Baca seluruh novel", () -> chooseNovel(nv -> showReader(nv.optString("title"), novelText(nv, true),
                "novel_" + nv.optString("id"), this::showReaderMenu)));
        btn(l, "Baca satu bab novel", () -> chooseNovel(nv -> {
            JSONArray c = nv.optJSONArray("chapters");
            if (c == null || c.length() == 0) { say("Novel ini belum punya bab"); return; }
            String[] items = new String[c.length()];
            for (int i = 0; i < items.length; i++) items[i] = "Bab " + (i + 1) + ": " + c.optJSONObject(i).optString("title");
            choose("Pilih bab", items, i -> {
                JSONObject ch = c.optJSONObject(i);
                showReader(ch.optString("title"), ch.optString("text"),
                        "chap_" + nv.optString("id") + "_" + ch.optString("id"), this::showReaderMenu);
            });
        }));
        btn(l, "Baca file TXT dari HP", () -> pickOpen(new String[]{"text/plain"}, u -> {
            try {
                String t = readUri(u);
                if (t.indexOf('\u0000') >= 0) { say("Isi file tidak dapat dibaca sebagai teks"); return; }
                showReader(stripExt(displayName(u)), t, "uri_" + u.toString(), this::showReaderMenu);
            } catch (Exception e) {
                say("File tidak dapat dibaca");
            }
        }));
        btn(l, "Kecepatan suara", this::chooseRate);
        btn(l, "Tinggi suara", this::choosePitch);
        btn(l, "Pilih mesin suara", this::chooseEngine);
    }

    // =====================================================================
    // Template
    // =====================================================================
    private void showTemplates() {
        LinearLayout l = newScreen("Template", this::showMain);
        String today = new SimpleDateFormat("EEEE, dd MMMM yyyy", new Locale("id", "ID")).format(new Date());
        String[][] t = {
                {"Catatan harian", "Pribadi", today + "\n\nHari ini saya:\n\nYang saya syukuri:\n\nRencana besok:\n"},
                {"Catatan sekolah", "Sekolah", "Mata pelajaran:\nTanggal:\nTopik:\n\nCatatan penting:\n\nPekerjaan rumah:\n"},
                {"Daftar tugas", "Pekerjaan", "Daftar tugas\n\n1. \n2. \n3. \n"},
                {"Daftar belanja", "Pribadi", "Daftar belanja\n\n- \n- \n- \n"},
                {"Daftar centang", "Pribadi", "Daftar centang\n\n[ ] \n[ ] \n[ ] \n"},
                {"Jurnal", "Pribadi", today + "\n\nPerasaan hari ini:\n\nKejadian penting:\n\nPelajaran yang saya dapat:\n"},
                {"Kerangka novel", "Cerita", "Judul:\nGenre:\nTokoh utama:\nTokoh pendukung:\nLatar tempat dan waktu:\nKonflik utama:\nGaris besar bab:\nBab 1:\nBab 2:\nBab 3:\nAkhir cerita:\n"},
                {"Sinopsis", "Cerita", "Judul:\n\nPembuka:\n\nKonflik:\n\nPuncak cerita:\n\nPenutup:\n"},
                {"Rancangan cerita", "Cerita", "Ide utama:\nTokoh:\nAwal cerita:\nTengah cerita:\nAkhir cerita:\nPesan yang ingin disampaikan:\n"}
        };
        for (String[] x : t) {
            btn(l, x[0], () -> {
                JSONObject n = newNote(x[0], x[2], x[1]);
                say("Template " + x[0] + " dibuat");
                openNote(n, this::showTemplates);
            });
        }
    }

    // =====================================================================
    // Pencarian
    // =====================================================================
    private void showSearch() {
        LinearLayout l = newScreen("Pencarian", this::showMain);
        EditText q = field(l, "Kata yang dicari", "Nama atau isi tulisan", lastSearch, false);
        LinearLayout res = new LinearLayout(this);
        res.setOrientation(LinearLayout.VERTICAL);
        btn(l, "Cari", () -> {
            lastSearch = q.getText().toString().trim();
            res.removeAllViews();
            runSearch(lastSearch, res);
        });
        l.addView(res, mw());
        if (!lastSearch.isEmpty()) runSearch(lastSearch, res);
    }

    private void runSearch(String qs, LinearLayout res) {
        if (qs.isEmpty()) { say("Ketik kata yang dicari"); return; }
        String q = qs.toLowerCase();
        int[] count = {0};
        for (JSONObject n : activeNotes()) {
            if (count[0] >= 60) break;
            if (n.optString("title").toLowerCase().contains(q) || n.optString("body").toLowerCase().contains(q)) {
                count[0]++;
                String t = n.optString("title");
                btn(res, "Catatan: " + (t.isEmpty() ? "Tanpa judul" : t), () -> openNote(n, this::showSearch));
            }
        }
        for (int i = 0; i < novels.length(); i++) {
            JSONObject nv = novels.optJSONObject(i);
            if (nv == null) continue;
            if (nv.optString("title").toLowerCase().contains(q) && count[0] < 60) {
                count[0]++;
                btn(res, "Novel: " + nv.optString("title"), () -> showNovel(nv));
            }
            JSONArray c = nv.optJSONArray("chapters");
            if (c == null) continue;
            for (int k = 0; k < c.length(); k++) {
                JSONObject ch = c.optJSONObject(k);
                if (ch == null || count[0] >= 60) continue;
                if (ch.optString("title").toLowerCase().contains(q) || ch.optString("text").toLowerCase().contains(q)) {
                    count[0]++;
                    final int kk = k;
                    btn(res, "Bab " + (k + 1) + ": " + ch.optString("title") + ", dalam novel " + nv.optString("title"),
                            () -> openChapter(nv, kk));
                }
            }
        }
        List<File> all = new ArrayList<>();
        collectFiles(docRoot(), all);
        for (File f : all) {
            if (count[0] >= 60) break;
            boolean hit = f.getName().toLowerCase().contains(q);
            if (!hit && f.getName().toLowerCase().endsWith(".txt") && f.length() < 500000) {
                try { hit = readFile(f).toLowerCase().contains(q); } catch (Exception e) { }
            }
            if (hit) {
                count[0]++;
                btn(res, "Dokumen: " + f.getName(), () -> openDoc(f));
            }
        }
        say(count[0] == 0 ? "Tidak ada hasil untuk " + qs : count[0] + " hasil ditemukan");
        if (count[0] == 0) res.addView(tv("Tidak ada hasil.", 16));
    }

    private void collectFiles(File dir, List<File> out) {
        File[] fs = dir.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            if (f.isDirectory()) collectFiles(f, out); else out.add(f);
        }
    }

    // =====================================================================
    // Berbagi
    // =====================================================================
    private void showShare() {
        LinearLayout l = newScreen("Berbagi", this::showMain);
        btn(l, "Bagikan catatan", () -> chooseNote(n -> shareText(n.optString("title"), n.optString("body"))));
        btn(l, "Bagikan novel", () -> chooseNovel(nv -> shareText(nv.optString("title"), novelText(nv, true))));
    }

    // =====================================================================
    // Cadangan dan pemulihan
    // =====================================================================
    private void showBackup() {
        LinearLayout l = newScreen("Cadangan dan Pemulihan", this::showMain);
        l.addView(tv("Cadangan berisi semua catatan dan novel. Dokumen di menu Buku dan Dokumen tidak ikut dicadangkan.", 16));
        btn(l, "Buat cadangan", () -> {
            String nm = "catatan-cadangan-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".json";
            pickCreate(nm, "application/json", u -> {
                try { writeUri(u, db.toString()); say("Cadangan berhasil dibuat"); }
                catch (Exception e) { say("Gagal membuat cadangan"); }
            });
        });
        btn(l, "Ekspor semua catatan ke satu file TXT", () -> {
            StringBuilder sb = new StringBuilder();
            for (JSONObject n : activeNotes()) {
                sb.append(n.optString("title")).append("\n").append(fmt(n.optLong("modified"))).append("\n\n")
                        .append(n.optString("body")).append("\n\n----------\n\n");
            }
            if (sb.length() == 0) { say("Belum ada catatan"); return; }
            saveText("semua-catatan", sb.toString());
        });
        btn(l, "Pulihkan dari cadangan", () -> confirm(
                "Peringatan: memulihkan akan menimpa semua catatan dan novel yang ada sekarang. Lanjutkan?",
                () -> pickOpen(new String[]{"*/*"}, u -> {
                    try {
                        JSONObject o = new JSONObject(readUri(u));
                        if (!o.has("notes") && !o.has("novels")) { say("File ini bukan cadangan aplikasi Catatan"); return; }
                        writeFile(new File(getFilesDir(), "data_catatan_sebelum_pulih.json"), db.toString());
                        adoptDb(o);
                        saveDb();
                        say("Pemulihan berhasil");
                        showBackup();
                    } catch (Exception e) {
                        say("Gagal memulihkan. File tidak valid");
                    }
                })));
    }

    // =====================================================================
    // Pengaturan
    // =====================================================================
    private void showSettings() {
        LinearLayout l = newScreen("Pengaturan", this::showMain);
        boolean dark = prefs.getBoolean("dark", false);
        btn(l, "Tema: " + (dark ? "Gelap" : "Terang"), () -> {
            prefs.edit().putBoolean("dark", !dark).apply();
            showSettings();
            say("Tema " + (!dark ? "gelap" : "terang"));
        });
        btn(l, "Ukuran teks: " + prefs.getInt("size", 18), () ->
                pick("Ukuran teks", ls(UKURAN), idx(UKURAN, prefs.getInt("size", 18)), i -> {
                    prefs.edit().putInt("size", UKURAN[i]).apply();
                    showSettings();
                }));
        btn(l, "Jarak baris: " + String.valueOf(prefs.getFloat("spacing", 1.2f)).replace('.', ','), () ->
                pick("Jarak baris", ls(JARAK, ""), idx(JARAK, prefs.getFloat("spacing", 1.2f)), i -> {
                    prefs.edit().putFloat("spacing", JARAK[i]).apply();
                    showSettings();
                }));
        btn(l, "Jenis tampilan: " + JENIS[prefs.getInt("font", 0)], () ->
                pick("Jenis tampilan", JENIS, prefs.getInt("font", 0), i -> {
                    prefs.edit().putInt("font", i).apply();
                    showSettings();
                }));
        btn(l, "Mesin suara", this::chooseEngine);
        btn(l, "Kecepatan suara: " + String.valueOf(prefs.getFloat("rate", 1.0f)).replace('.', ',') + "x", () -> {
            chooseRate();
        });
        btn(l, "Tinggi suara: " + String.valueOf(prefs.getFloat("pitch", 1.0f)).replace('.', ',') + "x", () -> {
            choosePitch();
        });
        boolean auto = prefs.getBoolean("autosave", true);
        btn(l, "Simpan otomatis: " + (auto ? "Aktif" : "Mati"), () -> {
            prefs.edit().putBoolean("autosave", !auto).apply();
            showSettings();
        });
        boolean conf = prefs.getBoolean("confirm", true);
        btn(l, "Konfirmasi sebelum menghapus: " + (conf ? "Aktif" : "Mati"), () -> {
            prefs.edit().putBoolean("confirm", !conf).apply();
            showSettings();
        });
        int goal = prefs.getInt("goal", 0);
        btn(l, "Target menulis harian: " + (goal == 0 ? "Mati" : goal + " kata"), () -> {
            int[] gl = {0, 100, 250, 500, 1000, 2000};
            String[] gb = {"Mati", "100 kata", "250 kata", "500 kata", "1000 kata", "2000 kata"};
            pick("Target menulis harian", gb, idx(gl, prefs.getInt("goal", 0)), i -> {
                prefs.edit().putInt("goal", gl[i]).apply();
                showSettings();
            });
        });
        boolean hasPin = !prefs.getString("pin", "").isEmpty();
        btn(l, "PIN aplikasi: " + (hasPin ? "Aktif" : "Mati"), this::pinMenu);
        l.addView(tv("Folder penyimpanan: penyimpanan internal aplikasi. Untuk menyimpan ke lokasi lain, gunakan menu Cadangan, ekspor TXT, atau PDF.", 16));
        l.addView(tv("Bahasa aplikasi: Indonesia.", 16));
    }

    // =====================================================================
    // Bantuan dan tentang
    // =====================================================================
    private void showStats() {
        LinearLayout l = newScreen("Statistik", this::showMain);
        int nc = 0, nw = 0, fav = 0, trash = 0;
        for (int i = 0; i < notes.length(); i++) {
            JSONObject n = notes.optJSONObject(i);
            if (n == null) continue;
            if (n.optBoolean("deleted")) { trash++; continue; }
            nc++;
            nw += countWords(n.optString("body"));
            if (n.optBoolean("fav")) fav++;
        }
        int chap = 0, vw = 0;
        for (int i = 0; i < novels.length(); i++) {
            JSONObject nv = novels.optJSONObject(i);
            if (nv == null) continue;
            JSONArray c = nv.optJSONArray("chapters");
            if (c != null) chap += c.length();
            vw += novelWords(nv);
        }
        List<File> all = new ArrayList<>();
        collectFiles(docRoot(), all);
        l.addView(tv("Catatan: " + nc + " (" + nw + " kata)\nFavorit: " + fav + "\nDi Sampah: " + trash
                + "\nNovel dan cerita: " + novels.length(