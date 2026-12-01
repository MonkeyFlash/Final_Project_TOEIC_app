package com.example.finalproject;

import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;

public class GrammarLessonDetailActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        int layoutNoiDung = getIntent().getIntExtra("FILE_XML_NOI_DUNG", 0);
        if (layoutNoiDung != 0) {
            setContentView(layoutNoiDung);

            View btnBack = findViewById(R.id.btnBack);
            if (btnBack != null) {
                btnBack.setOnClickListener(v -> finish());
            }
        } else {
            finish();
        }
    }
}