package com.example.finalproject.listening;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;

import com.example.finalproject.R;

/**
 * Chọn Part 1–4 của Luyện Listening. Mỗi dòng bấm vào mở {@link ListeningIntro}
 * với tham số Intent "part" (giá trị 1..4); không có Part trộn trong luồng này.
 */
public class ListeningParts extends AppCompatActivity {
    private static final int[] PART_ITEMS = {R.id.itemPart1, R.id.itemPart2, R.id.itemPart3, R.id.itemPart4};
    private ListeningStats stats;
    private final ListeningStats.Observer statsObserver = (correct, total) -> {
        ((android.widget.TextView) findViewById(R.id.tvTotalQuestions)).setText(correct + "/" + total);
        long accuracy = total == 0 ? 0 : (100L * correct / total);
        ((android.widget.TextView) findViewById(R.id.tvAccuracy)).setText(accuracy + "%");
    };
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ListeningSetupUi ui = new ListeningSetupUi(this, R.layout.activity_listening_parts);
        ui.setHeader(getString(R.string.listening_practice_title), R.string.listening_practice_subtitle);
        LinearLayout rows = findViewById(R.id.b5PartRows);
        for (int i = 0; i < PART_ITEMS.length; i++) {
            int part = i + 1;
            LinearLayout row = ui.partCard(part, 140);
            row.setPadding(row.getPaddingLeft(), ui.dp(6), row.getPaddingRight(), ui.dp(6));
            row.setId(PART_ITEMS[i]);
            row.setBackgroundResource(R.drawable.bg_white_card);
            ui.arrow(row);
            ui.interaction(row);
            // Row được tạo động từ PART_ITEMS; listener mở Intro và chỉ gửi part (1..4).
            // Intro tải catalog theo số này; snapshot/replay chưa được tạo ở màn chọn Part.
            row.setOnClickListener(v -> startActivity(new Intent(this, ListeningIntro.class).putExtra("part", part)));
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.bottomMargin = ui.dp(8);
            rows.addView(row, rowParams);
        }
    }

    @Override protected void onStart() {
        super.onStart();
        stats = ListeningStats.get(this);
        stats.observe(statsObserver);
    }

    @Override protected void onStop() {
        if (stats != null) stats.remove(statsObserver);
        super.onStop();
    }
}
