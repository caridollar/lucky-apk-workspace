package com.teks;

import android.app.Activity;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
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
import android.speech.tts.TextToSpeech;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final int PAGE_WIDTH = 1080;
    private static final int PAGE_HEIGHT = 1920;
    private static final int MARGIN = 64;
    private static final int TTS_CHUNK_SIZE = 3000;

    private EditText inputText;
    private TextView statusText;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(36, 36, 36, 36);
        scrollView.addView(root);

        TextView title = new TextView(this);
        title.setText("Text Converter (Unlimited Chunking)");
        title.setTextSize(20f);
        title.setPadding(0, 0, 0, 20);
        root.addView(title);

        statusText = new TextView(this);
        statusText.setText("Status: Menyiapkan TTS...");
        statusText.setPadding(0, 0, 0, 16);
        root.addView(statusText);

        inputText = new EditText(this);
        inputText.setHint("Tempel atau ketik teks panjang tanpa batas di sini...");
        inputText.setGravity(Gravity.TOP | Gravity.START);
        inputText.setMinLines(12);
        inputText.setBackgroundColor(0xFFF2F2F2);
        inputText.setTextColor(Color.BLACK);
        inputText.setPadding(24, 24, 24, 24);
        LinearLayout.LayoutParams editParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        editParams.bottomMargin = 24;
        root.addView(inputText, editParams);

        Button btnPdf = makeButton("Export PDF");
        Button btnImg = makeButton("Export Gambar (PNG)");
        Button btnVideo = makeButton("Export Video (MP4)");
        Button btnAudio = makeButton("Export Audio (WAV)");
        Button btnAll = makeButton("Export Semua (PDF + PNG + MP4 + WAV)");

        root.addView(btnPdf);
        root.addView(btnImg);
        root.addView(btnVideo);
        root.addView(btnAudio);
        root.addView(btnAll);

        setContentView(scrollView);

        tts = new TextToSpeech(this, status -> {
            ttsReady = (status == TextToSpeech.SUCCESS);
            if (ttsReady) {
                tts.setLanguage(new Locale("id", "ID"));
                setStatus("Status: Siap");
            } else {
                setStatus("Status: TTS tidak tersedia");
            }
        });

        btnPdf.setOnClickListener(v -> runExport(true, false, false, false));
        btnImg.setOnClickListener(v -> runExport(false, true, false, false));
        btnVideo.setOnClickListener(v -> runExport(false, false, true, false));
        btnAudio.setOnClickListener(v -> runExport(false, false, false, true));
        btnAll.setOnClickListener(v -> runExport(true, true, true, true));
    }

    private Button makeButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.bottomMargin = 14;
        b.setLayoutParams(lp);
        return b;
    }

    private void runExport(boolean pdf, boolean img, boolean video, boolean audio) {
        String text = inputText.getText().toString();
        if (text.trim().isEmpty()) {
            Toast.makeText(this, "Teks masih kosong", Toast.LENGTH_SHORT).show();
            return;
        }

        executor.execute(() -> {
            try {
                String baseName = "text_export_" + System.currentTimeMillis();
                List<Bitmap> pages = null;

                if (pdf || img || video) {
                    setStatus("Merender halaman teks...");
                    pages = renderTextPages(text);
                }

                if (pdf) {
                    setStatus("Menyimpan PDF...");
                    savePagesAsPdf(pages, baseName + ".pdf");
                }
                if (img) {
                    setStatus("Menyimpan gambar PNG...");
                    savePagesAsPng(pages, baseName);
                }
                if (video) {
                    setStatus("Menyimpan video MP4...");
                    savePagesAsMp4(pages, baseName + ".mp4");
                }
                if (audio) {
                    setStatus("Mensintesis audio WAV...");
                    saveTextAsAudioChunks(text, baseName);
                }

                if (pages != null) {
                    for (Bitmap b : pages) {
                        if (b != null && !b.isRecycled()) b.recycle();
                    }
                }

                setStatus("Selesai! Cek folder Download / Pictures / Movies / Music.");
                runOnUiThread(() -> Toast.makeText(this, "Export berhasil", Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                setStatus("Error: " + e.getMessage());
                runOnUiThread(() -> Toast.makeText(this, "Gagal: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    private TextPaint createTextPaint() {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.BLACK);
        paint.setTextSize(38f);
        return paint;
    }

    private StaticLayout buildLayout(String text, TextPaint paint, int width) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return StaticLayout.Builder.obtain(text, 0, text.length(), paint, width)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, 1.25f)
                    .setIncludePad(true)
                    .build();
        } else {
            return new StaticLayout(text, paint, width, Layout.Alignment.ALIGN_NORMAL, 1.25f, 0f, true);
        }
    }

    // Memecah teks panjang menjadi beberapa Bitmap halaman tanpa batas panjang teks
    private List<Bitmap> renderTextPages(String text) {
        List<Bitmap> pages = new ArrayList<>();
        TextPaint paint = createTextPaint();
        int maxWidth = PAGE_WIDTH - (MARGIN * 2);
        int maxHeight = PAGE_HEIGHT - (MARGIN * 2);

        int start = 0;
        int len = text.length();

        while (start < len) {
            int end = findChunkEnd(text, start, len, paint, maxWidth, maxHeight);
            String chunk = text.substring(start, end);
            StaticLayout layout = buildLayout(chunk, paint, maxWidth);

            Bitmap bmp = Bitmap.createBitmap(PAGE_WIDTH, PAGE_HEIGHT, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            canvas.drawColor(Color.WHITE);
            canvas.save();
            canvas.translate(MARGIN, MARGIN);
            layout.draw(canvas);
            canvas.restore();

            pages.add(bmp);
            start = end;
        }
        return pages;
    }

    private int findChunkEnd(String text, int start, int len, TextPaint paint, int maxWidth, int maxHeight) {
        int low = start + 1;
        int high = Math.min(len, start + 6000);
        int best = low;

        while (low <= high) {
            int mid = (low + high) >>> 1;
            StaticLayout layout = buildLayout(text.substring(start, mid), paint, maxWidth);
            if (layout.getHeight() <= maxHeight) {
                best = mid;
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }
        return Math.max(start + 1, best);
    }

    private void savePagesAsPdf(List<Bitmap> pages, String fileName) throws IOException {
        PdfDocument doc = new PdfDocument();
        for (int i = 0; i < pages.size(); i++) {
            Bitmap pageBmp = pages.get(i);
            PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(
                    pageBmp.getWidth(), pageBmp.getHeight(), i + 1
            ).create();
            PdfDocument.Page page = doc.startPage(info);
            page.getCanvas().drawBitmap(pageBmp, 0, 0, null);
            doc.finishPage(page);
        }

        OutputStream out = openMediaStoreOutput(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                fileName,
                "application/pdf",
                Environment.DIRECTORY_DOWNLOADS
        );
        doc.writeTo(out);
        out.close();
        doc.close();
    }

    private void savePagesAsPng(List<Bitmap> pages, String baseName) throws IOException {
        for (int i = 0; i < pages.size(); i++) {
            String name = baseName + "_p" + (i + 1) + ".png";
            OutputStream out = openMediaStoreOutput(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    name,
                    "image/png",
                    Environment.DIRECTORY_PICTURES + "/TextExporter"
            );
            pages.get(i).compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();
        }
    }

    // Encode slideshow/halaman teks ke MP4 (3 detik per halaman)
    private void savePagesAsMp4(List<Bitmap> pages, String fileName) throws IOException {
        int width = 720;
        int height = 1280;
        int fps = 5;
        int secondsPerPage = 3;
        int framesPerPage = fps * secondsPerPage;

        File tempFile = new File(getCacheDir(), fileName);
        MediaFormat format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height);
        format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
        format.setInteger(MediaFormat.KEY_BIT_RATE, 2_500_000);
        format.setInteger(MediaFormat.KEY_FRAME_RATE, fps);
        format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);

        MediaCodec encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        encoder.start();

        MediaMuxer muxer = new MediaMuxer(tempFile.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        MediaCodec.BufferInfo bufferInfo = new MediaCodec.BufferInfo();
        int trackIndex = -1;
        boolean muxerStarted = false;

        int totalFrames = pages.size() * framesPerPage;
        long frameDurationUs = 1_000_000L / fps;

        for (int frame = 0; frame <= totalFrames; frame++) {
            boolean eos = (frame == totalFrames);
            int inputIndex = encoder.dequeueInputBuffer(10_000);
            if (inputIndex >= 0) {
                ByteBuffer inputBuf = encoder.getInputBuffer(inputIndex);
                if (eos) {
                    encoder.queueInputBuffer(inputIndex, 0, 0, frame * frameDurationUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                } else {
                    int pageIdx = Math.min(pages.size() - 1, frame / framesPerPage);
                    Bitmap scaled = Bitmap.createScaledBitmap(pages.get(pageIdx), width, height, true);
                    byte[] nv12 = argbToNv12(scaled, width, height);
                    scaled.recycle();

                    inputBuf.clear();
                    inputBuf.put(nv12, 0, Math.min(nv12.length, inputBuf.capacity()));
                    encoder.queueInputBuffer(inputIndex, 0, Math.min(nv12.length, inputBuf.capacity()), frame * frameDurationUs, 0);
                }
            }

            while (true) {
                int outIndex = encoder.dequeueOutputBuffer(bufferInfo, 0);
                if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    break;
                } else if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (!muxerStarted) {
                        trackIndex = muxer.addTrack(encoder.getOutputFormat());
                        muxer.start();
                        muxerStarted = true;
                    }
                } else if (outIndex >= 0) {
                    ByteBuffer outBuf = encoder.getOutputBuffer(outIndex);
                    if ((bufferInfo.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0 && muxerStarted) {
                        outBuf.position(bufferInfo.offset);
                        outBuf.limit(bufferInfo.offset + bufferInfo.size);
                        muxer.writeSampleData(trackIndex, outBuf, bufferInfo);
                    }
                    encoder.releaseOutputBuffer(outIndex, false);
                    if ((bufferInfo.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        break;
                    }
                }
            }
        }

        encoder.stop();
        encoder.release();
        if (muxerStarted) muxer.stop();
        muxer.release();

        OutputStream out = openMediaStoreOutput(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                fileName,
                "video/mp4",
                Environment.DIRECTORY_MOVIES + "/TextExporter"
        );
        try (FileInputStream in = new FileInputStream(tempFile)) {
            copyStream(in, out);
        }
        out.close();
        tempFile.delete();
    }

    private byte[] argbToNv12(Bitmap bmp, int width, int height) {
        int[] argb = new int[width * height];
        bmp.getPixels(argb, 0, width, 0, 0, width, height);

        byte[] yuv = new byte[width * height * 3 / 2];
        int yIndex = 0;
        int uvIndex = width * height;

        for (int j = 0; j < height; j++) {
            for (int i = 0; i < width; i++) {
                int c = argb[j * width + i];
                int r = (c >> 16) & 0xFF;
                int g = (c >> 8) & 0xFF;
                int b = c & 0xFF;

                int y = ((66 * r + 129 * g + 25 * b + 128) >> 8) + 16;
                yuv[yIndex++] = (byte) clamp(y, 0, 255);

                if (j % 2 == 0 && i % 2 == 0) {
                    int u = ((-38 * r - 74 * g + 112 * b + 128) >> 8) + 128;
                    int v = ((112 * r - 94 * g - 18 * b + 128) >> 8) + 128;
                    yuv[uvIndex++] = (byte) clamp(u, 0, 255);
                    yuv[uvIndex++] = (byte) clamp(v, 0, 255);
                }
            }
        }
        return yuv;
    }

    // Sintesis audio WAV per chunk agar panjang teks tidak terpotong TTS
    private void saveTextAsAudioChunks(String text, String baseName) throws Exception {
        if (!ttsReady) throw new IllegalStateException("TextToSpeech belum siap");

        int part = 1;
        for (int start = 0; start < text.length(); start += TTS_CHUNK_SIZE) {
            int end = Math.min(text.length(), start + TTS_CHUNK_SIZE);
            String chunk = text.substring(start, end);

            File tempWav = new File(getCacheDir(), baseName + "_part" + part + ".wav");
            String utteranceId = UUID.randomUUID().toString();

            int res = tts.synthesizeToFile(chunk, null, tempWav, utteranceId);
            if (res != TextToSpeech.SUCCESS) {
                throw new IOException("Gagal mensintesis audio bagian " + part);
            }

            // Tunggu file selesai ditulis
            long deadline = System.currentTimeMillis() + 30_000;
            while (!tempWav.exists() || tempWav.length() == 0) {
                if (System.currentTimeMillis() > deadline) {
                    throw new IOException("Timeout sintesis audio bagian " + part);
                }
                Thread.sleep(200);
            }

            OutputStream out = openMediaStoreOutput(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    baseName + "_part" + part + ".wav",
                    "audio/wav",
                    Environment.DIRECTORY_MUSIC + "/TextExporter"
            );
            try (FileInputStream in = new FileInputStream(tempWav)) {
                copyStream(in, out);
            }
            out.close();
            tempWav.delete();
            part++;
        }
    }

    private OutputStream openMediaStoreOutput(Uri collection, String displayName, String mimeType, String relativePath) throws IOException {
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, displayName);
        values.put(MediaStore.MediaColumns.MIME_TYPE, mimeType);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath);
        }
        Uri uri = getContentResolver().insert(collection, values);
        if (uri == null) throw new IOException("Gagal membuat URI MediaStore untuk " + displayName);
        OutputStream out = getContentResolver().openOutputStream(uri);
        if (out == null) throw new IOException("Gagal membuka OutputStream untuk " + displayName);
        return out;
    }

    private void copyStream(FileInputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) {
            out.write(buf, 0, n);
        }
    }

    private int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    private void setStatus(String msg) {
        runOnUiThread(() -> statusText.setText(msg));
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        executor.shutdownNow();
        super.onDestroy();
    }
}
