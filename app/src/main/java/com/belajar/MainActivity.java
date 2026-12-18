package com.belajar;

import android.app.Activity;
 import android.content.res.AssetFileDescriptor;
 import android.graphics.Color;
 import android.graphics.drawable.GradientDrawable;
 import android.media.MediaPlayer;
 import android.os.Bundle;
 import android.view.Gravity;
 import android.view.View;
 import android.widget.Button;
 import android.widget.LinearLayout;
 import android.widget.Toast;
 
 import java.io.IOException;
 
 public class MainActivity extends Activity {
 
     private MediaPlayer mediaPlayer;
     private int currentPlayingIndex = -1;
     private final String[] audioFiles = {"v1.mp3", "v2.mp3", "v3.mp3", "v4.mp3"};
 
     @Override
     protected void onCreate(Bundle savedInstanceState) {
         super.onCreate(savedInstanceState);
 
         LinearLayout rootLayout = new LinearLayout(this);
         rootLayout.setOrientation(LinearLayout.VERTICAL);
         rootLayout.setGravity(Gravity.CENTER);
         rootLayout.setBackgroundColor(Color.parseColor("#121212"));
         rootLayout.setLayoutParams(new LinearLayout.LayoutParams(
                 LinearLayout.LayoutParams.MATCH_PARENT,
                 LinearLayout.LayoutParams.MATCH_PARENT
         ));
 
         for (int i = 0; i < audioFiles.length; i++) {
             final int index = i;
             Button btn = new Button(this);
             btn.setText("Play " + audioFiles[i]);
             btn.setTextColor(Color.WHITE);
             btn.setTextSize(16f);
             btn.setAllCaps(false);
             btn.setBackground(createButtonBackground(Color.parseColor("#1E88E5"3 Kurung tutup﻿;
 
             LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                     dpToPx(220),
                     dpToPx(56)
             );
             if (i < audioFiles.length - 1) {
                 params.bottomMargin = dpToPx(16);
             }
             btn.setLayoutParams(params);
 
             btn.setOnClickListener(new View.OnClickListener() {
                 @Override
                 public void onClick(View v) {
                     toggleAudio(index, btn);
                 }
             });
 
             rootLayout.addView(btn);
         }
 
         setContentView(rootLayout);
     }
 
     private void toggleAudio(int index, Button clickedButton) {
         if (currentPlayingIndex == index && mediaPlayer != null && mediaPlayer.isPlaying()) {
             stopAudio();
             return;
         }
 
         stopAudio();
 
         try {
             AssetFileDescriptor afd = getAssets().openFd(audioFiles[index]);
             mediaPlayer = new MediaPlayer();
             mediaPlayer.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
             afd.close();
 
             mediaPlayer.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                 @Override
                 public void onPrepared(MediaPlayer mp) {
                     mp.start();
                     currentPlayingIndex = index;
                     refreshButtonStates();
                 }
             });
 
             mediaPlayer.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                 @Override
                 public void onCompletion(MediaPlayer mp) {
                     stopAudio();
                 }
             });
 
             mediaPlayer.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                 @Override
                 public boolean onError(MediaPlayer mp, int what, int extra) {
                     Toast.makeText(MainActivity.this, "Gagal memutar " + audioFiles[index], Toast.LENGTH_SHORT).show();
                     stopAudio();
                     return true;
                 }
             });
 
             mediaPlayer.prepareAsync();
         } catch (IOException e) {
             Toast.makeText(this, "File tidak ditemukan di assets: " + audioFiles[index], Toast.LENGTH_SHORT).show();
             stopAudio();
         }
     }
 
     private void stopAudio() {
         if (mediaPlayer != null) {
             try {
                 if (mediaPlayer.isPlaying()) {
                     mediaPlayer.stop();
                 }
             } catch (IllegalStateException ignored) {
             }
             mediaPlayer.reset();
             mediaPlayer.release();
             mediaPlayer = null;
         }
         currentPlayingIndex = -1;
         refreshButtonStates();
     }
 
     private void refreshButtonStates() {
         View root = ((LinearLayout) ((android.view.ViewGroup) findViewById(android.R.id.content)).getChildAt(0));
         if (!(root instanceof LinearLayout)) {
             return;
         }
         LinearLayout container = (LinearLayout) root;
         for (int i = 0; i < container.getChildCount(); i++) {
             View child = container.getChildAt(i);
             if (child instanceof Button) {
                 Button btn = (Button) child;
                 if (i == currentPlayingIndex) {
                     btn.setText("Stop " + audioFiles[i]);
                     btn.setBackground(createButtonBackground(Color.parseColor("#E53935"3 Kurung tutup﻿;
                 } else {
                     btn.setText("Play " + audioFiles[i]);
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