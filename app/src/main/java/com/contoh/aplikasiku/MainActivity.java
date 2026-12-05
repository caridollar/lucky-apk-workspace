package com.contoh.aplikasiku;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final int SAMPLE_RATE = 44100;
    private final ExecutorService audioExecutor = Executors.newCachedThreadPool();
    private final Random random = new Random();
    private TextView statusText;

    private enum DrumType {
        CRASH("Crash Cymbal", "#E65100"),
        HIHAT("Hi-Hat", "#F9A825"),
        SNARE("Snare", "#C62828"),
        HIGH_TOM("High Tom", "#6A1B9A"),
        MID_TOM("Mid Tom", "#1565C0"),
        LOW_TOM("Low Tom", "#00695C"),
        KICK("Bass / Kick", "#212121");

        final String label;
        final String colorHex;

        DrumType(String label, String colorHex) {
            this.label = label;
            this.colorHex = colorHex;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#121212"));
        root.setPadding(24, 24, 24, 24);

        TextView titleView = new TextView(this);
        titleView.setText("AudioTrack Drum Pad");
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(22f);
        titleView.setGravity(Gravity.CENTER);
        titleView.setPadding(0, 8, 0, 8);
        root.addView(titleView);

        statusText = new TextView(this);
        statusText.setText("Ketuk pad drum untuk bermain");
        statusText.setTextColor(Color.parseColor("#BDBDBD"));
        statusText.setTextSize(15f);
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(0, 0, 0, 16);
        root.addView(statusText);

        // Baris 1: Simbal (Crash & Hi-Hat)
        root.addView(createPadRow(new DrumType[]{DrumType.CRASH, DrumType.HIHAT}, 1f));

        // Baris 2: Snare & High Tom
        root.addView(createPadRow(new DrumType[]{DrumType.SNARE, DrumType.HIGH_TOM}, 1f));

        // Baris 3: Mid Tom & Low Tom
        root.addView(createPadRow(new DrumType[]{DrumType.MID_TOM, DrumType.LOW_TOM}, 1f));

        // Baris 4: Bass / Kick (lebar penuh)
        root.addView(createPadRow(new DrumType[]{DrumType.KICK}, 1.2f));

        setContentView(root);
    }

    private LinearLayout createPadRow(DrumType[] drums, float weight) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                weight
        );
        rowParams.setMargins(0, 0, 0, 14);
        row.setLayoutParams(rowParams);

        for (int i = 0; i < drums.length; i++) {
            final DrumType drum = drums[i];
            Button pad = new Button(this);
            pad.setText(drum.label);
            pad.setTextColor(Color.WHITE);
            pad.setTextSize(16f);
            pad.setAllCaps(false);

            LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    1f
            );
            if (i < drums.length - 1) {
                btnParams.setMargins(0, 0, 12, 0);
            }
            pad.setLayoutParams(btnParams);

            final int baseColor = Color.parseColor(drum.colorHex);
            pad.setBackground(makePadDrawable(baseColor, false));

            pad.setOnTouchListener((v, event) -> {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                    pad.setBackground(makePadDrawable(baseColor, true));
                    statusText.setText("Hit: " + drum.label);
                    triggerDrum(drum);
                    return true;
                } else if (action == MotionEvent.ACTION_UP
                        || action == MotionEvent.ACTION_POINTER_UP
                        || action == MotionEvent.ACTION_CANCEL) {
                    pad.setBackground(makePadDrawable(baseColor, false));
                    v.performClick();
                    return true;
                }
                return false;
            });

            row.addView(pad);
        }

        return row;
    }

    private GradientDrawable makePadDrawable(int color, boolean pressed) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setCornerRadius(24f);
        if (pressed) {
            float[] hsv = new float[3];
            Color.colorToHSV(color, hsv);
            hsv[2] = Math.min(1f, hsv[2] * 1.35f);
            drawable.setColor(Color.HSVToColor(hsv));
            drawable.setStroke(4, Color.WHITE);
        } else {
            drawable.setColor(color);
            drawable.setStroke(2, Color.parseColor("#424242"));
        }
        return drawable;
    }

    private void triggerDrum(DrumType type) {
        audioExecutor.execute(() -> {
            short[] pcm = synthesizeDrum(type);
            playPcm(pcm);
        });
    }

    private short[] synthesizeDrum(DrumType type) {
        switch (type) {
            case KICK:
                return synthPitchDrop(0.45, 155.0, 46.0, 0.08, 0.92);
            case LOW_TOM:
                return synthPitchDrop(0.32, 190.0, 78.0, 0.06, 0.80);
            case MID_TOM:
                return synthPitchDrop(0.26, 240.0, 110.0, 0.05, 0.78);
            case HIGH_TOM:
                return synthPitchDrop(0.22, 310.0, 150.0, 0.04, 0.75);
            case SNARE:
                return synthSnare(0.24);
            case HIHAT:
                return synthMetallicNoise(0.08, 0.55, 0.45);
            case CRASH:
                return synthMetallicNoise(1.15, 0.65, 0.035);
            default:
                return new short[1];
        }
    }

    // Sintesis Kick & Tom: frekuensi turun cepat + peluruhan amplitudo eksponensial
    private short[] synthPitchDrop(double durationSec, double startFreq, double endFreq,
                                   double pitchDecaySec, double ampGain) {
        int numSamples = (int) (SAMPLE_RATE * durationSec);
        short[] buffer = new short[numSamples];
        double phase = 0.0;

        for (int i = 0; i < numSamples; i++) {
            double t = (double) i / SAMPLE_RATE;
            double freq = endFreq + (startFreq - endFreq) * Math.exp(-t / pitchDecaySec);
            phase += (2.0 * Math.PI * freq) / SAMPLE_RATE;
            if (phase > 2.0 * Math.PI) {
                phase -= 2.0 * Math.PI;
            }

            // Sedikit klik awal agar serangan stik terasa tegas
            double env = Math.exp(-t * (6.5 / durationSec));
            double sample = Math.sin(phase) * env * ampGain;
            buffer[i] = clampToShort(sample * Short.MAX_VALUE);
        }
        return buffer;
    }

    // Sintesis Snare: body nada rendah + noise jeratan snare (snappy)
    private short[] synthSnare(double durationSec) {
        int numSamples = (int) (SAMPLE_RATE * durationSec);
        short[] buffer = new short[numSamples];
        double phase = 0.0;
        double prevNoise = 0.0;

        for (int i = 0; i < numSamples; i++) {
            double t = (double) i / SAMPLE_RATE;
            double freq = 185.0 - 55.0 * (1.0 - Math.exp(-t / 0.03));
            phase += (2.0 * Math.PI * freq) / SAMPLE_RATE;

            double bodyEnv = Math.exp(-t * 24.0);
            double noiseEnv = Math.exp(-t * 14.0);

            // High-pass sederhana pada white noise untuk karakter snare
            double white = random.nextDouble() * 2.0 - 1.0;
            double hpNoise = white - 0.55 * prevNoise;
            prevNoise = white;

            double mixed = (Math.sin(phase) * bodyEnv * 0.45) + (hpNoise * noiseEnv * 0.70);
            buffer[i] = clampToShort(mixed * Short.MAX_VALUE);
        }
        return buffer;
    }

    // Sintesis Hi-Hat & Crash: noise frekuensi tinggi dengan peluruhan berbeda
    private short[] synthMetallicNoise(double durationSec, double gain, double decayRate) {
        int numSamples = (int) (SAMPLE_RATE * durationSec);
        short[] buffer = new short[numSamples];
        double prevSample = 0.0;

        for (int i = 0; i < numSamples; i++) {
            double t = (double) i / SAMPLE_RATE;
            double white = random.nextDouble() * 2.0 - 1.0;

            // Filter high-pass untuk menonjolkan desis simbal
            double highPass = white - 0.78 * prevSample;
            prevSample = white;

            double env = Math.exp(-t / decayRate);
            double sample = highPass * env * gain;
            buffer[i] = clampToShort(sample * Short.MAX_VALUE);
        }
        return buffer;
    }

    private short clampToShort(double val) {
        if (val > Short.MAX_VALUE) return Short.MAX_VALUE;
        if (val < Short.MIN_VALUE) return Short.MIN_VALUE;
        return (short) val;
    }

    private void playPcm(short[] pcm) {
        if (pcm.length == 0) return;
        int minBufferBytes = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
        );
        int bufferSizeInBytes = Math.max(minBufferBytes, pcm.length * 2);

        AudioTrack track = null;
        try {
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(bufferSizeInBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();

            track.write(pcm, 0, pcm.length);
            track.play();

            long durationMs = (long) ((pcm.length / (double) SAMPLE_RATE) * 1000.0) + 40;
            Thread.sleep(durationMs);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } finally {
            if (track != null) {
                try {
                    track.stop();
                } catch (IllegalStateException ignored) {
                }
                track.release();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        audioExecutor.shutdownNow();
    }
}
