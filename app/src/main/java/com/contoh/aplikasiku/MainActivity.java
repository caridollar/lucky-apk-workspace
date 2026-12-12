package com.contoh.aplikasiku;

import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.media.MediaPlayer;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Random;

public class MainActivity extends AppCompatActivity {

    private int playerHp = 100;
    private int botHp = 100;

    private boolean gameOver = false;

    private TextView tvInfo;
    private Button btnRestart;

    private MediaPlayer punchSound;
    private MediaPlayer hitSound;
    private MediaPlayer koSound;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private void vibrateHit() {
        try {
            Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);

            if (vibrator != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(
                        VibrationEffect.createOneShot(
                            120,
                            VibrationEffect.DEFAULT_AMPLITUDE
                        )
                    );
                } else {
                    vibrator.vibrate(120);
                }
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        punchSound = MediaPlayer.create(this, R.raw.punch);
        hitSound = MediaPlayer.create(this, R.raw.hit);
        koSound = MediaPlayer.create(this, R.raw.ko);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(40, 40, 40, 40);

        tvInfo = new TextView(this);
        tvInfo.setTextSize(20f);
        tvInfo.setGravity(Gravity.CENTER);
        tvInfo.setText(getStatusText());

        Button btnLeft = new Button(this);
        btnLeft.setText("TINJU KIRI");

        Button btnRight = new Button(this);
        btnRight.setText("TINJU KANAN");

        btnRestart = new Button(this);
        btnRestart.setText("RESTART");
        btnRestart.setVisibility(View.GONE);

        btnRestart.setOnClickListener(v -> restartGame());

        btnLeft.setOnClickListener(v -> playerPunch());
        btnRight.setOnClickListener(v -> playerPunch());

        root.addView(tvInfo);
        root.addView(btnLeft);
        root.addView(btnRight);
        root.addView(btnRestart);

        setContentView(root);
    }

    private void playerPunch() {

        if (gameOver || playerHp <= 0 || botHp <= 0) {
            return;
        }

        playPunch();

        handler.postDelayed(() -> {

            if (gameOver) return;

            int dodgeChance;

            if (botHp <= 20) {
                dodgeChance = 70;
            } else if (botHp <= 40) {
                dodgeChance = 60;
            } else if (botHp <= 60) {
                dodgeChance = 50;
            } else {
                dodgeChance = 40;
            }

            boolean botDodged = random.nextInt(100) < dodgeChance;

            if (!botDodged) {
                botHp -= 10;

                if (botHp < 0) {
                    botHp = 0;
                }

                playHit();
            }

            if (botHp <= 0) {

                gameOver = true;

                playKo();

                tvInfo.setText(
                    "ANDA MENANG\n\n" + getStatusText()
                );

                tvInfo.announceForAccessibility("Anda menang");

                btnRestart.setVisibility(View.VISIBLE);

                return;
            }

             tvInfo.setText(getStatusText());

            handler.postDelayed(() -> botAttack(), 700);

        }, 250);
    }

    private void botAttack() {

        if (gameOver || playerHp <= 0 || botHp <= 0) {
            return;
        }

        playPunch();

        handler.postDelayed(() -> {

            if (gameOver) return;

            int missChance;

            if (botHp <= 20) {
                missChance = 10;
            } else if (botHp <= 40) {
                missChance = 15;
            } else {
                missChance = 30;
            }

            boolean botMiss = random.nextInt(100) < missChance;

            if (!botMiss) {

                playerHp -= 10;

                if (playerHp < 0) {
                    playerHp = 0;
                }

                playHit();
                vibrateHit();
            }

            if (playerHp <= 0) {

                gameOver = true;

                playKo();

                tvInfo.setText(
                    "BOT MENANG\n\n" + getStatusText()
                );

                tvInfo.announceForAccessibility("Bot menang");

                btnRestart.setVisibility(View.VISIBLE);

                return;
            }

            tvInfo.setText(getStatusText());

        }, 250);
    }

    private void restartGame() {

        handler.removeCallbacksAndMessages(null);

        playerHp = 100;
        botHp = 100;

        gameOver = false;

        tvInfo.setText(getStatusText());

        btnRestart.setVisibility(View.GONE);
    }

    private String getStatusText() {
        return "HP PLAYER : " + playerHp +
               "\nHP BOT : " + botHp;
    }

    private void playPunch() {
        try {
            if (punchSound != null) {
                punchSound.seekTo(0);
                punchSound.start();
            }
        } catch (Exception ignored) {
        }
    }

    private void playHit() {
        try {
            if (hitSound != null) {
                hitSound.seekTo(0);
                hitSound.start();
            }
        } catch (Exception ignored) {
        }
    }

    private void playKo() {
        try {
            if (koSound != null) {
                koSound.seekTo(0);
                koSound.start();
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        handler.removeCallbacksAndMessages(null);

        if (punchSound != null) {
            punchSound.release();
            punchSound = null;
        }

        if (hitSound != null) {
            hitSound.release();
            hitSound = null;
        }

        if (koSound != null) {
            koSound.release();
            koSound = null;
        }
     }
}
