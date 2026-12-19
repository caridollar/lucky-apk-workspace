package com.belajar;

import android.app.Activity;
 import android.graphics.Color;
 import android.graphics.drawable.GradientDrawable;
 import android.media.MediaPlayer;
 import android.os.Bundle;
 import android.view.Gravity;
 import android.view.View;
 import android.view.ViewGroup;
 import android.widget.Button;
 import android.widget.LinearLayout;
 import android.widget.Toast;
 
 public class MainActivity extends Activity {
 
     private MediaPlayer mediaPlayer;
     private int currentPlayingIndex = -1;
     private final int[] audioResIds = {R.raw.v1, R.raw.v2, R.raw.v3, R.raw.v4};
     private final String[] audioLabels = {"v1", "v2", "v3", "v4"};
 
     @Override
     protected void onCreate(Bundle savedInstanceState) {
         super.onCreate(savedInstanceState);
         LinearLayout rootLayout = new LinearLayout(this);
         rootLayout.setOrientation(LinearLayout.VERTICAL);
         rootLayout.setGravity(Gravity.CENTER);
         rootLayout.setBackgroundColor(Color.parseColor("#121212"));
         rootLayout.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));
 
         for (int i = 0; i < audioResIds.length; i++) {
             final int index = i;
             Button btn = new Button(this);
             btn.setText("Play " + audioLabels[i]);
             btn.setTextColor(Color.WHITE);
             btn.setTextSize(16f);
             btn.setAllCaps(false);
             btn.setBackground(createButtonBackground(Color.parseColor("#1E88E5"3 Kurung tutup﻿;
             LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dpToPx(220), dpToPx(56));
             if (i < audioResIds.length - 1) {
                 params.bottomMargin = dpToPx(16);
             }
             btn.setLayoutParams(params);
             btn.setOnClickListener(new View.OnClickListener() {
                 @Override
                 public void onClick(View v) {
                     toggleAudio(index);
                 }
             });
             rootLayout.addView(btn);
         }
 
         setContentView(rootLayout);
     }
 
     private void toggleAudio(int index) {
         if (currentPlayingIndex == index && mediaPlayer != null && mediaPlayer.isPlaying()) {
             stopAudio();
             return;
         }
         stopAudio();
         MediaPlayer mp = MediaPlayer.create(this, audioResIds[index]);
         if (mp == null) {
             Toast.makeText(this, "Gagal memuat res/raw/" + audioLabels[index], Toast.LENGTH_SHORT).show();
             return;
         }
         mediaPlayer = mp;
         currentPlayingIndex = index;
         refreshButtonStates();
         mediaPlayer.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
             @Override
             public void onCompletion(MediaPlayer completedMp) {
                 stopAudio();
             }
         });
         mediaPlayer.setOnErrorListener(new MediaPlayer.OnErrorListener() {
             @Override
             public boolean onError(MediaPlayer errMp, int what, int extra) {
                 Toast.makeText(MainActivity.this, "Gagal memutar " + audioLabels[index], Toast.LENGTH_SHORT).show();
                 stopAudio();
                 return true;
             }
         });
         mediaPlayer.start();
     }
 
     private void stopAudio() {
         if (mediaPlayer != null) {
             try {
                 if (mediaPlayer.isPlaying()) {
                     mediaPlayer.stop();
                 }
             } catch (IllegalStateException ignored) {
             }
             mediaPlayer.release();
             mediaPlayer = null;
         }
         currentPlayingIndex = -1;
         refreshButtonStates();
     }
 
     private void refreshButtonStates() {
         View content = findViewById(android.R.id.content);
         if (!(content instanceof ViewGroup)) {
             return;
         }
         ViewGroup contentGroup = (ViewGroup) content;
         if (contentGroup.getChildCount() == 0) {
             return;
         }
         View root = contentGroup.getChildAt(0);
         if (!(root instanceof LinearLayout)) {
             return;
         }
         LinearLayout container = (LinearLayout) root;
         for (int i = 0; i < container.getChildCount(); i++) {
             View child = container.getChildAt(i);
             if (child instanceof Button) {
                 Button btn = (Button) child;
                 if (i == currentPlayingIndex) {
                     btn.setText("Stop " + audioLabels[i]);
                     btn.setBackground(createButtonBackground(Color.parseColor("#E53935"3 Kurung tutup﻿;
                 } else {
                     btn.setText("Play " + audioLabels[i]);
                     btn.setBackground(createButtonBackground(Color.parseColor("#1E88E5"3 Kurung tutup﻿;
                 }
             }
         }
     }
 
     private GradientDrawable createButtonBackground(int color) {
         GradientDrawable drawable = new GradientDrawable();
         drawable.setColor(color);
         drawable.setCornerRadius(dpToPx(12));
         return drawable;
     }
 
     private int dpToPx(int dp) {
         float density = getResources().getDisplayMetrics().density;
         return Math.round(dp * density);
     }
 
     @Override
     protected void onDestroy() {
         super.onDestroy();
         stopAudio();
     }
 }
