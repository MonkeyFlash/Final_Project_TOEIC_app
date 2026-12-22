package com.example.finalproject.listening;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.finalproject.R;

public class ListeningList extends AppCompatActivity {

    TextView tvTotalQuestions, tvAccuracy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.list_listening_activity);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initViews();
        setupEvents();
    }

    private void initViews() {
        if (findViewById(R.id.btnBack) != null) {
            findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        }
        tvTotalQuestions = findViewById(R.id.tvTotalQuestions);
        tvAccuracy = findViewById(R.id.tvAccuracy);
    }

    private void setupEvents() {
        int[] ids = {R.id.itemPart1, R.id.itemPart2, R.id.itemPart3, R.id.itemPart4};
        for (int i = 0; i < ids.length; i++) {
            final int part = i + 1;
            if (findViewById(ids[i]) != null) {
                findViewById(ids[i]).setOnClickListener(v -> startActivity(
                        new Intent(this, ListeningIntro.class).putExtra("part", part)));
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadListeningStats();
    }

    private void loadListeningStats() {
        SharedPreferences pref = getSharedPreferences("ListeningStats", MODE_PRIVATE);
        int total = pref.getInt("total_questions", 0);
        int correct = pref.getInt("total_correct", 0);

        if (tvTotalQuestions != null && tvAccuracy != null) {
            if (total > 0) {
                int accuracy = (correct * 100) / total;
                tvTotalQuestions.setText(correct + "/" + total);
                tvAccuracy.setText(accuracy + "%");
            } else {
                tvTotalQuestions.setText("0/0");
                tvAccuracy.setText("0%");
            }
        }
    }
}
