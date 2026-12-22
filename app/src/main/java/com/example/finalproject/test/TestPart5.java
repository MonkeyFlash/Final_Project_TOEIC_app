package com.example.finalproject.test;

import android.os.CountDownTimer;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.finalproject.R;

import java.util.Locale;

public class TestPart5 extends AppCompatActivity {
    private CountDownTimer countdown;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_test_part5);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
    }

    @Override
    protected void onStart() {
        super.onStart();
        int testId = getIntent().getIntExtra("testId", -1);
        if (testId <= 0) {
            finish();
            return;
        }

        TextView timer = findViewById(R.id.tvTimer);
        long remaining = ReadingTimer.getTimeLeft(this, testId);
        countdown = new CountDownTimer(remaining, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                long seconds = (millisUntilFinished + 999) / 1000;
                timer.setText(String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60));
            }

            @Override
            public void onFinish() {
                timer.setText("00:00");
                Toast.makeText(TestPart5.this,
                        R.string.reading_time_up, Toast.LENGTH_SHORT).show();
                finish();
            }
        }.start();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (countdown != null) {
            countdown.cancel();
        }
    }
}
