package com.example.finalproject.reading;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.content.SharedPreferences;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.finalproject.R;

public class ReadingList extends AppCompatActivity {
    TextView btnBack,tvTotalQuestions,tvAccuracy ;
    LinearLayout itemPart5, itemPart6, itemPart7;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.list_activity_reading);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        initViews();
        goLearn();
        loadReadingStats();
    }
    private void loadReadingStats() {
        SharedPreferences pref = getSharedPreferences("ReadingStats", MODE_PRIVATE);
        int total = pref.getInt("total_questions", 0);
        int correct = pref.getInt("total_correct", 0);

        if (total > 0) {
            int accuracy = (correct * 100) / total;
            tvTotalQuestions.setText(correct + "/" + total);
            tvAccuracy.setText(accuracy + "%");
        } else {
            // Mặc định khi chưa làm bài nào
            tvTotalQuestions.setText("0/0");
            tvAccuracy.setText("0%");
        }
    }

    private void goLearn() {
        itemPart5.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(ReadingList.this, Part5.class );
                startActivity(intent);
            }
        });
        itemPart6.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(ReadingList.this, Part6.class );
                startActivity(intent);
            }
        });
        itemPart7.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(ReadingList.this, Part7.class );
                startActivity(intent);
            }
        });
    }


    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        itemPart5 = findViewById(R.id.itemPart5);
        itemPart6 = findViewById(R.id.itemPart6);
        itemPart7 = findViewById(R.id.itemPart7);
        tvTotalQuestions = findViewById(R.id.tvTotalQuestions);
        tvAccuracy = findViewById(R.id.tvAccuracy);

    }
}