package com.example.finalproject.grammar;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;

import com.example.finalproject.R;

public class GrammarLessonDetailActivity extends AppCompatActivity {
    private String lessonId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        int layoutNoiDung = getIntent().getIntExtra("FILE_XML_NOI_DUNG", 0);
        lessonId = getIntent().getStringExtra("lessonId");
        if (layoutNoiDung != 0) {
            setContentView(layoutNoiDung);

            View btnBack = findViewById(R.id.btnBack);
            if (btnBack != null) {
                btnBack.setOnClickListener(v -> finish());

            }

            View btnPractice = findViewById(R.id.btnPractice);
            if (btnPractice != null) {
                btnPractice.setOnClickListener(v -> {
                    Intent intent = new Intent(
                            GrammarLessonDetailActivity.this,
                            Grammar_Question.class
                    );

                    intent.putExtra("lessonId", lessonId);
                    startActivity(intent);
                });
            }

        } else {
            finish();
        }
    }
}