package com.example.finalproject.listening;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;

import com.example.finalproject.R;

public class ListeningParts extends AppCompatActivity {
    private static final int[] PART_ITEMS = {R.id.itemPart1, R.id.itemPart2, R.id.itemPart3, R.id.itemPart4};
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
            row.setOnClickListener(v -> startActivity(new Intent(this, ListeningIntro.class).putExtra("part", part)));
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.bottomMargin = ui.dp(8);
            rows.addView(row, rowParams);
        }
    }
}
