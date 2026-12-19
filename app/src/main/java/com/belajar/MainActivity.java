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
         super.onCreate(savedInstanceStat3 Titik﻿ Baca selengkapnya, 16.02, Terkirim