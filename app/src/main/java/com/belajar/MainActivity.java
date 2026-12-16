package com.belajar;

import android.graphics.Color;
 import android.os.Bundle;
 import android.text.InputType;
 import android.view.Gravity;
 import android.widget.Button;
 import android.widget.EditText;
 import android.widget.LinearLayout;
 import android.widget.TextView;
 import androidx.appcompat.app.AppCompatActivity;
 import java.util.Random;
 
 public class MainActivity extends AppCompatActivity {
 
     private int targetNumber;
     private int attempts;
     private TextView tvStatus;
     private TextView tvAttempts;
     private EditText etGuess;
 
     @Override
     protected void onCreate(Bundle savedInstanceState) {
         super.onCreate(savedInstanceState);
 
         LinearLayout root = new LinearLayout(this);
         root.setOrientation(LinearLayout.VERTICAL);
         root.setGravity( Gravity.CENTER, );
         root.setPadding(48, 48, 48, 48);
         root.setBackgroundColor(Color.parseColor("#121212"));
 
         TextView tvTitle = new TextView(this);
         tvTitle.setText("TEBAK ANGKA (1 - 100)");
         tvTitle.setTextSize(24f);
         tvTitle.setTextColor(Color.WHITE);
         tvTitle.setGravity( Gravity.CENTER, );
         tvTitle.setPadding(0, 0, 0, 24);
 
         tvStatus = new TextView(this);
         tvStatus.setText("Masukkan tebakan pertamamu!");
         tvStatus.setTextSize(18f);
         tvStatus.setTextColor(Color.parseColor("#90CAF9"));
         tvStatus.setGravity( Gravity.CENTER, );
         tvStatus.setPadding(0, 0, 0, 16);
 
         tvAttempts = new TextView(this);
         tvAttempts.setTextSize(14f);
         tvAttempts.setTextColor(Color.LTGRAY);
         tvAttempts.setGravity( Gravity.CENTER, );
         tvAttempts.setPadding(0, 0, 0, 24);
 
         etGuess = new EditText(this);
         etGuess.setHint("Contoh: 42");
         etGuess.setHintTextColor(Color.GRAY);
         etGuess.setTextColor(Color.WHITE);
         etGuess.setInputType(InputType.TYPE_CLASS_NUMBER);
         etGuess.setGravity( Gravity.CENTER, );
         etGuess.setTextSize(20f);
         etGuess.setPadding(24, 24, 24, 24);
 
         LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                 LinearLayout.LayoutParams.MATCH_PARENT,
                 LinearLayout.LayoutParams.WRAP_CONTENT
         );
         inputParams.setMargins(0, 0, 0, 24);
         etGuess.setLayoutParams(inputParams);
 
         Button btnGuess = new Button(this);
         btnGuess.setText("TEBAK");
         btnGuess.setTextSize(16f);
         btnGuess.setBackgroundColor(Color.parseColor("#1E88E5"));
         btnGuess.setTextColor(Color.WHITE);
         btnGuess.setPadding(24, 24, 24, 24);
 
         Button btnReset = new Button(this);
         btnReset.setText("MAIN LAGI");
         btnReset.setTextSize(14f);
         btnReset.setBackgroundColor(Color.parseColor("#424242"));
         btnReset.setTextColor(Color.WHITE);
         btnReset.setPadding(24, 20, 24, 20);