package com.ubah;

import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.Gravity;
import android.view.Surface;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends AppCompatActivity {

    private EditText etInput;
    private TextView tvBgStatus;
    private TextView tvStatus;
    private Uri selectedBgUri = null;

    private final ActivityResultLauncher<String> pickBackgroundLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    selectedBgUri = uri;
                    tvBgStatus.setText("Background terpilih: " + uri.getLastPathSegment());
                    toast("Background dari penyimpanan internal dipilih");
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setBackgroundColor(Color.parseColor("#111827"));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, dp(32));
        scrollView.addView(root);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("Text to Image, Video & Document");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(20f);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText("Single Activity • Rapikan teks • Background internal untuk video/gambar");
        tvSub.setTextColor(Color.parseColor("#9CA3AF"));
        tvSub.setTextSize(12f);
        tvSub.setPadding(0, dp(4), 0, dp(12));
        root.addView(tvSub);

        etInput = new EditText(this);
        etInput.setHint("Tulis atau tempel teks di sini...");
        etInput.setHintTextColor(Color.parseColor("#6B7280"));
        etInput.setTextColor(Color.WHITE);
        etInput.setBackgroundColor(Color.parseColor("#1F2937"));
        etInput.setGravity(Gravity.TOP | Gravity.START);
        etInput.setMinLines(8);
        etInput.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams etParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(220));
        etInput.setLayoutParams(etParams);
        root.addView(etInput);

        // Tombol Rapikan Teks
        Button btnFormat = makeButton("Rapikan Teks", "#2563EB");
        btnFormat.setOnClickListener(v -> {
            String raw = etInput.getText().toString();
            if (raw.trim().isEmpty()) {
                toast("Teks masih kosong");
                return;
            }
            String cleaned = formatText(raw);
            etInput.setText(cleaned);
            etInput.setSelection(cleaned.length());
            tvStatus.setText("Status: Teks berhasil dirapikan.");
        });
        root.addView(btnFormat);

        // Pilih Background dari Penyimpanan Internal
        Button btnPickBg = makeButton("Pilih Background (Penyimpanan Internal)", "#7C3AED");
        btnPickBg.setOnClickListener(v -> pickBackgroundLauncher.launch("image/*"));
        root.addView(btnPickBg);

        Button btnClearBg = makeButton("Hapus Background (Pakai Gelap Polos)", "#374151");
        btnClearBg.setOnClickListener(v -> {
            selectedBgUri = null;
            tvBgStatus.setText("Background terpilih: Default gelap polos");
        });
        root.addView(btnClearBg);

        tvBgStatus = new TextView(this);
        tvBgStatus.setText("Background terpilih: Default gelap polos");
        tvBgStatus.setTextColor(Color.parseColor("#D1D5DB"));
        tvBgStatus.setTextSize(12f);
        tvBgStatus.setPadding(0, dp(6), 0, dp(12));
        root.addView(tvBgStatus);

        // Export Gambar
        Button btnImage = makeButton("Ubah ke Gambar (PNG)", "#059669");
        btnImage.setOnClickListener(v -> exportAsImage());
        root.addView(btnImage);

        // Export Video dengan Background Internal
        Button btnVideo = makeButton("Ubah ke Video (MP4 + Background)", "#DC2626");
        btnVideo.setOnClickListener(v -> exportAsVideo());
        root.addView(btnVideo);

        // Export Dokumen PDF & TXT
        Button btnPdf = makeButton("Ubah ke Dokumen PDF", "#D97706");
        btnPdf.setOnClickListener(v -> exportAsPdf());
        root.addView(btnPdf);

        Button btnTxt = makeButton("Ubah ke Dokumen TXT", "#4B5563");
        btnTxt.setOnClickListener(v -> exportAsTxt());
        root.addView(btnTxt);

        tvStatus = new TextView(this);
        tvStatus.setText("Status: Siap.");
        tvStatus.setTextColor(Color.parseColor("#34D399"));
        tvStatus.setTextSize(13f);
        tvStatus.setPadding(0, dp(14), 0, 0);
        root.addView(tvStatus);

        setContentView(scrollView);
    }

    /**
     * Fitur Rapikan Teks:
     * - Normalisasi CRLF -> LF
     * - Hapus spasi berlebih & trailing space per baris
     * - Rapikan jarak setelah tanda baca
     * - Batasi baris kosong berlebih (maks 1 baris kosong antar paragraf)
     * - Kapitalisasi awal kalimat
     */
    private String formatText(String input) {
        String text = input.replace("\r\n", "\n").replace("\r", "\n");
        String[] lines = text.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        int emptyCount = 0;

        for (String line : lines) {
            String trimmed = line.replaceAll("[ \\t]+", " ").trim();
            trimmed = trimmed.replaceAll("\\s+([.,!?;:])", "$1");
            trimmed = trimmed.replaceAll("([.,!?;:])([^\\s\\d\\n])", "$1 $2");

            if (trimmed.isEmpty()) {
                emptyCount++;
                if (emptyCount <= 1) {
                    sb.append("\n");
                }
            } else {
                emptyCount = 0;
                sb.append(capitalizeSentences(trimmed)).append("\n");
            }
        }
        return sb.toString().trim();
    }

    private String capitalizeSentences(String line) {
        if (line.isEmpty()) return line;
        StringBuilder out = new StringBuilder(line.length());
        boolean capNext = true;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (capNext && Character.isLetter(c)) {
                out.append(Character.toUpperCase(c));
                capNext = false;
            } else {
                out.append(c);
            }
            if (c == '.' || c == '!' || c == '?') {
                capNext = true;
            }
        }
        return out.toString();
    }

    private void exportAsImage() {
        String text = getPreparedText();
        if (text == null) return;

        int width = 1080;
        int height = 1920;
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        drawBackground(canvas, width, height);
        drawTextOverlay(canvas, text, width, height, 42f);

        Uri saved = saveBitmapToGallery(bitmap, "text_img_" + System.currentTimeMillis() + ".png");
        bitmap.recycle();

        if (saved != null) {
            tvStatus.setText("Status: Gambar tersimpan -> " + saved);
            toast("Gambar PNG berhasil disimpan");
        } else {
            toast("Gagal menyimpan gambar");
        }
    }

    private void exportAsVideo() {
        String text = getPreparedText();
        if (text == null) return;

        tvStatus.setText("Status: Merender video MP4...");
        new Thread(() -> {
            try {
                int width = 1280;
                int height = 720;
                int fps = 30;
                int durationSec = 6;
                int totalFrames = fps * durationSec;

                MediaFormat format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height);
                format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
                format.setInteger(MediaFormat.KEY_BIT_RATE, 3_500_000);
                format.setInteger(MediaFormat.KEY_FRAME_RATE, fps);
                format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);

                MediaCodec encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
                encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
                Surface inputSurface = encoder.createInputSurface();
                encoder.start();

                File outFile = new File(getCacheDir(), "text_video_" + System.currentTimeMillis() + ".mp4");
                MediaMuxer muxer = new MediaMuxer(outFile.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);

                Bitmap bgBitmap = loadBackgroundBitmap(width, height);
                MediaCodec.BufferInfo bufferInfo = new MediaCodec.BufferInfo();
                int trackIndex = -1;
                boolean muxerStarted = false;

                long frameUs = 1_000_000L / fps;

                for (int frame = 0; frame < totalFrames; frame++) {
                    Canvas canvas = inputSurface.lockCanvas(null);
                    if (bgBitmap != null) {
                        canvas.drawBitmap(bgBitmap, null, new Rect(0, 0, width, height), null);
                        Paint dim = new Paint();
                        dim.setColor(Color.argb(120, 0, 0, 0));
                        canvas.drawRect(0, 0, width, height, dim);
                    } else {
                        canvas.drawColor(Color.parseColor("#111827"));
                    }

                    // Animasi scroll vertikal halus agar teks terasa hidup di video
                    float progress = (float) frame / totalFrames;
                    float scrollOffset = (progress * 160f) - 80f;
                    canvas.save();
                    canvas.translate(0, -scrollOffset);
                    drawTextOverlay(canvas, text, width, height, 36f);
                    canvas.restore();

                    inputSurface.unlockCanvasAndPost(canvas);

                    drainEncoder(encoder, muxer, bufferInfo, false, trackHolder -> {
                        // tidak dipakai; lihat bawah
                    });

                    int outIndex = encoder.dequeueOutputBuffer(bufferInfo, 10_000);
                    while (outIndex >= 0) {
                        if ((bufferInfo.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            bufferInfo.size = 0;
                        }
                        if (bufferInfo.size > 0) {
                            if (!muxerStarted) {
                                MediaFormat newFormat = encoder.getOutputFormat();
                                trackIndex = muxer.addTrack(newFormat);
                                muxer.start();
                                muxerStarted = true;
                            }
                            java.nio.ByteBuffer encodedData = encoder.getOutputBuffer(outIndex);
                            if (encodedData != null && trackIndex >= 0) {
                                encodedData.position(bufferInfo.offset);
                                encodedData.limit(bufferInfo.offset + bufferInfo.size);
                                muxer.writeSampleData(trackIndex, encodedData, bufferInfo);
                            }
                        }
                        encoder.releaseOutputBuffer(outIndex, false);
                        outIndex = encoder.dequeueOutputBuffer(bufferInfo, 0);
                    }
                    long pts = frame * frameUs;
                    if (pts < 0) break;
                }

                encoder.signalEndOfInputStream();
                boolean sawEos = false;
                while (!sawEos) {
                    int outIndex = encoder.dequeueOutputBuffer(bufferInfo, 50_000);
                    if (outIndex >= 0) {
                        if ((bufferInfo.size > 0) && muxerStarted && trackIndex >= 0) {
                            java.nio.ByteBuffer encodedData = encoder.getOutputBuffer(outIndex);
                            if (encodedData != null) {
                                encodedData.position(bufferInfo.offset);
                                encodedData.limit(bufferInfo.offset + bufferInfo.size);
                                muxer.writeSampleData(trackIndex, encodedData, bufferInfo);
                            }
                        }
                        sawEos = (bufferInfo.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                        encoder.releaseOutputBuffer(outIndex, false);
                    }
                }

                if (bgBitmap != null) bgBitmap.recycle();
                encoder.stop();
                encoder.release();
                if (muxerStarted) muxer.stop();
                muxer.release();

                Uri savedUri = saveFileToMovies(outFile, "text_video_" + System.currentTimeMillis() + ".mp4");
                runOnUiThread(() -> {
                    tvStatus.setText("Status: Video tersimpan -> " + savedUri);
                    toast("Video MP4 berhasil dibuat");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    tvStatus.setText("Status: Gagal buat video: " + e.getMessage());
                    toast("Gagal membuat video");
                });
            }
        }).start();
    }

    private interface TrackHolder { void noop(int t); }
    private void drainEncoder(MediaCodec enc, MediaMuxer mux, MediaCodec.BufferInfo info, boolean eos, TrackHolder h) {}

    private void exportAsPdf() {
        String text = getPreparedText();
        if (text == null) return;

        PdfDocument document = new PdfDocument();
        int pageWidth = 595;  // A4 pt
        int pageHeight = 842; // A4 pt
        int margin = 40;

        List<String> lines = wrapLines(text, pageWidth - (margin * 2), 14f);
        int lineHeight = 22;
        int linesPerPage = Math.max(1, (pageHeight - (margin * 2)) / lineHeight);

        int pageNumber = 1;
        for (int i = 0; i < lines.size(); i += linesPerPage) {
            PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber++).create();
            PdfDocument.Page page = document.startPage(pageInfo);
            Canvas canvas = page.getCanvas();
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setColor(Color.BLACK);
            paint.setTextSize(14f);

            int y = margin + 16;
            int end = Math.min(lines.size(), i + linesPerPage);
            for (int j = i; j < end; j++) {
                canvas.drawText(lines.get(j), margin, y, paint);
                y += lineHeight;
            }
            document.finishPage(page);
        }

        String fileName = "dokumen_teks_" + System.currentTimeMillis() + ".pdf";
        Uri uri = saveBytesToDownloads(documentToBytes(document), fileName, "application/pdf");
        document.close();

        if (uri != null) {
            tvStatus.setText("Status: PDF tersimpan -> " + uri);
            toast("Dokumen PDF berhasil dibuat");
        } else {
            toast("Gagal menyimpan PDF");
        }
    }

    private void exportAsTxt() {
        String text = getPreparedText();
        if (text == null) return;

        String fileName = "dokumen_teks_" + System.currentTimeMillis() + ".txt";
        Uri uri = saveBytesToDownloads(text.getBytes(StandardCharsets.UTF_8), fileName, "text/plain");
        if (uri != null) {
            tvStatus.setText("Status: TXT tersimpan -> " + uri);
            toast("Dokumen TXT berhasil dibuat");
        } else {
            toast("Gagal menyimpan TXT");
        }
    }

    private byte[] documentToBytes(PdfDocument document) {
        try {
            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            document.writeTo(baos);
            return baos.toByteArray();
        } catch (Exception e) {
            return new byte[0];
        }
    }

    private String getPreparedText() {
        String raw = etInput.getText().toString().trim();
        if (raw.isEmpty()) {
            toast("Masukkan teks terlebih dahulu");
            return null;
        }
        return formatText(raw);
    }

    private void drawBackground(Canvas canvas, int width, int height) {
        Bitmap bg = loadBackgroundBitmap(width, height);
        if (bg != null) {
            canvas.drawBitmap(bg, null, new Rect(0, 0, width, height), null);
            bg.recycle();
            Paint overlay = new Paint();
            overlay.setColor(Color.argb(110, 0, 0, 0));
            canvas.drawRect(0, 0, width, height, overlay);
        } else {
            canvas.drawColor(Color.parseColor("#111827"));
        }
    }

    private Bitmap loadBackgroundBitmap(int reqW, int reqH) {
        if (selectedBgUri == null) return null;
        try (InputStream is = getContentResolver().openInputStream(selectedBgUri)) {
            if (is == null) return null;
            Bitmap decoded = BitmapFactory.decodeStream(is);
            if (decoded == null) return null;
            Bitmap scaled = Bitmap.createScaledBitmap(decoded, reqW, reqH, true);
            if (scaled != decoded) decoded.recycle();
            return scaled;
        } catch (Exception e) {
            return null;
        }
    }

    private void drawTextOverlay(Canvas canvas, String text, int width, int height, float textSize) {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.WHITE);
        paint.setTextSize(textSize);
        paint.setShadowLayer(6f, 0f, 3f, Color.BLACK);

        int pad = 64;
        int maxWidth = Math.max(200, width - (pad * 2));

        StaticLayout layout;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            layout = StaticLayout.Builder.obtain(text, 0, text.length(), paint, maxWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(10f, 1.2f)
                    .setIncludePad(true)
                    .build();
        } else {
            layout = new StaticLayout(text, paint, maxWidth, Layout.Alignment.ALIGN_NORMAL, 1.2f, 10f, true);
        }

        canvas.save();
        float y = Math.max(pad, (height - layout.getHeight()) / 2f);
        canvas.translate(pad, y);
        layout.draw(canvas);
        canvas.restore();
    }

    private List<String> wrapLines(String text, int maxWidth, float textSize) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(textSize);
        List<String> result = new ArrayList<>();
        String[] paragraphs = text.split("\n", -1);

        for (String p : paragraphs) {
            if (p.isEmpty()) {
                result.add("");
                continue;
            }
            String[] words = p.split("\\s+");
            StringBuilder current = new StringBuilder();
            for (String w : words) {
                String candidate = current.length() == 0 ? w : current + " " + w;
                if (paint.measureText(candidate) <= maxWidth) {
                    current = new StringBuilder(candidate);
                } else {
                    result.add(current.toString());
                    current = new StringBuilder(w);
                }
            }
            if (current.length() > 0) {
                result.add(current.toString());
            }
        }
        return result;
    }

    private Uri saveBitmapToGallery(Bitmap bitmap, String fileName) {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/TextConverter");
        }
        Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (uri == null) return null;
        try (OutputStream os = getContentResolver().openOutputStream(uri)) {
            if (os == null) return null;
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, os);
            return uri;
        } catch (Exception e) {
            return null;
        }
    }

    private Uri saveFileToMovies(File srcFile, String fileName) {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Video.Media.DISPLAY_NAME, fileName);
        values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/TextConverter");
        }
        Uri uri = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
        if (uri == null) return null;
        try (java.io.FileInputStream fis = new java.io.FileInputStream(srcFile);
             OutputStream os = getContentResolver().openOutputStream(uri)) {
            if (os == null) return null;
            byte[] buf = new byte[8192];
            int len;
            while ((len = fis.read(buf)) > 0) {
                os.write(buf, 0, len);
            }
            return uri;
        } catch (Exception e) {
            return null;
        }
    }

    private Uri saveBytesToDownloads(byte[] data, String fileName, String mimeType) {
        if (data.length == 0) return null;
        ContentValues values = new ContentValues();
        values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
        values.put(MediaStore.Downloads.MIME_TYPE, mimeType);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/TextConverter");
        }
        Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (uri == null) return null;
        try (OutputStream os = getContentResolver().openOutputStream(uri)) {
            if (os == null) return null;
            os.write(data);
            return uri;
        } catch (Exception e) {
            return null;
        }
    }

    private Button makeButton(String text, String bgHex) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setAllCaps(false);
        btn.setBackgroundColor(Color.parseColor(bgHex));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, dp(8));
        btn.setLayoutParams(params);
        return btn;
    }

    private int dp(int val) {
        return Math.round(val * getResources().getDisplayMetrics().density);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
