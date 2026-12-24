package com.example.finalproject.listening;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.finalproject.R;

public class ListeningList extends AppCompatActivity {

    private static final int[] PART_ITEMS = {R.id.itemPart1, R.id.itemPart2, R.id.itemPart3, R.id.itemPart4};
    private boolean partsExpanded;
    TextView tvTotalQuestions, tvAccuracy;
    private ListeningStats stats;
    private final ListeningStats.Observer renderStats = (correct, total) -> {
        tvTotalQuestions.setText(correct + "/" + total);
        tvAccuracy.setText((total > 0 ? (long) (100.0 * correct / total) : 0) + "%");
    };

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

        partsExpanded = savedInstanceState != null && savedInstanceState.getBoolean("partsExpanded");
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
        findViewById(R.id.listeningCombined).setOnClickListener(v -> openMulti(false));
        findViewById(R.id.listeningFull).setOnClickListener(v -> openMulti(true));
        findViewById(R.id.listeningByPart).setOnClickListener(v -> {
            partsExpanded = !partsExpanded;
            renderParts();
        });
        for (int i = 0; i < PART_ITEMS.length; i++) {
            final int part = i + 1;
            findViewById(PART_ITEMS[i]).setOnClickListener(v -> startActivity(
                    new Intent(this, ListeningIntro.class).putExtra("part", part)));
        }
        renderParts();
    }

    private void openMulti(boolean full) {
        startActivity(new Intent(this, ListeningMultiIntro.class).putExtra(ListeningMultiIntro.EXTRA_FULL, full));
    }

    private void renderParts() {
        for (int id : PART_ITEMS) findViewById(id).setVisibility(partsExpanded ? View.VISIBLE : View.GONE);
        ((TextView) findViewById(R.id.listeningByPart)).setText(
                partsExpanded ? "Luyện từng Part ▴" : "Luyện từng Part ▾");
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("partsExpanded", partsExpanded);
        super.onSaveInstanceState(out);
    }

    @Override
    protected void onStart() {
        super.onStart();
        stats = ListeningStats.get(this);
        stats.observe(renderStats);
    }

    @Override
    protected void onStop() {
        stats.remove(renderStats);
        super.onStop();
    }
}
