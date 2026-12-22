package com.example.finalproject.test;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.finalproject.R;

import java.util.Locale;
import android.content.SharedPreferences;
import android.graphics.Color;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class TestPart extends AppCompatActivity {
    private TextView tvListeningTimer, tvReadingTimer;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable updateTimers = this::showTimers;
    LinearLayout itemPart1,itemPart2,itemPart3,itemPart4,itemPart5,itemPart6,itemPart7;
    TextView tvStatusPart1,tvStatusPart2,tvStatusPart3,tvStatusPart4,tvStatusPart5,tvStatusPart6,tvStatusPart7;
    int testId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_test_part);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        if (findViewById(R.id.btnBack) != null) {
            findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        }
        testId = getIntent().getIntExtra("testId", -1);
        if (testId <= 0) {
            finish();
            return;
        }
        initViews();
        goTest();
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (testId > 0) {
            showTimers();
            updateStatus();
        }
    }

    private void showTimers() {
        tvListeningTimer.setText(formatTime(ListeningTimer.getTimeLeft(this, testId)));
        tvReadingTimer.setText(formatTime(ReadingTimer.getTimeLeft(this, testId)));
        handler.postDelayed(updateTimers, 1000);
    }

    private String formatTime(long millis) {
        long seconds = (millis + 999) / 1000;
        return String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60);
    }

    @Override
    protected void onStop() {
        handler.removeCallbacks(updateTimers);
        super.onStop();
    }

    private void goTest() {
        View.OnClickListener listening = v -> ListeningTimer.startTimer(this, testId);
        itemPart1.setOnClickListener(listening);
        itemPart2.setOnClickListener(listening);
        itemPart3.setOnClickListener(listening);
        itemPart4.setOnClickListener(listening);

        itemPart5.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ReadingTimer.startTimer(TestPart.this, testId);

                Intent intent = new Intent(TestPart.this, TestPart5.class);
                intent.putExtra("testId", testId);
                startActivity(intent);
            }
        });

        itemPart6.setOnClickListener(v -> ReadingTimer.startTimer(this, testId));
        itemPart7.setOnClickListener(v -> ReadingTimer.startTimer(this, testId));
    }
    private void updateStatus() {

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        String uid = user == null ? "guest" : user.getUid();

        String key = "MockTest_" + uid + "_" + testId + "_part5";

        SharedPreferences pref = getSharedPreferences(key, MODE_PRIVATE);

        if (pref.contains("totalCount")) {

            tvStatusPart5.setText("✓");
            tvStatusPart5.setTextColor(Color.parseColor("#16A34A"));
            tvStatusPart5.setTextSize(24);

        } else {

            tvStatusPart5.setText("Chưa làm");
            tvStatusPart5.setTextColor(Color.parseColor("#757575"));
            tvStatusPart5.setTextSize(13);
        }
    }

    private void initViews() {
        tvListeningTimer = findViewById(R.id.tvListeningTimer);
        tvReadingTimer = findViewById(R.id.tvReadingTimer);
        itemPart1 = findViewById(R.id.itemPart1);
        itemPart2 = findViewById(R.id.itemPart2);
        itemPart3 = findViewById(R.id.itemPart3);
        itemPart4 = findViewById(R.id.itemPart4);
        itemPart5 = findViewById(R.id.itemPart5);
        itemPart6 = findViewById(R.id.itemPart6);
        itemPart7 = findViewById(R.id.itemPart7);
        tvStatusPart1 = findViewById(R.id.tvStatusPart1);
        tvStatusPart2 = findViewById(R.id.tvStatusPart2);
        tvStatusPart3 = findViewById(R.id.tvStatusPart3);
        tvStatusPart4 = findViewById(R.id.tvStatusPart4);
        tvStatusPart5 = findViewById(R.id.tvStatusPart5);
        tvStatusPart6 = findViewById(R.id.tvStatusPart6);
        tvStatusPart7 = findViewById(R.id.tvStatusPart7);


    }


}
