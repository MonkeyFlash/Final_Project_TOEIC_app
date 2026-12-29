package com.example.finalproject.test;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.finalproject.R;

public class TestList extends AppCompatActivity {
    
    LinearLayout itemTest1, itemTest2, itemTest3, itemTest4, itemTest5;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.list_test);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        if (findViewById(R.id.btnBack) != null) {
            findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        }
        initViews();
        goTest();
    }

    private void goTest() {
        // Chọn bộ đề chỉ gửi testId tới màn danh sách Part; lượt thi và deadline chưa được
        // tạo ở đây mà chỉ khởi tạo khi người học vào một Part trong TestPart.
        // Năm row dùng cùng một đích; chỉ giá trị testId thay đổi (1..5).
        itemTest1.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(TestList.this, TestPart.class);
                intent.putExtra("testId", 1);
                startActivity(intent);
            }
        });
        itemTest2.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(TestList.this, TestPart.class);
                intent.putExtra("testId", 2);
                startActivity(intent);
            }
        });
        itemTest3.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(TestList.this, TestPart.class);
                intent.putExtra("testId", 3);
                startActivity(intent);
            }
        });
        itemTest4.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(TestList.this, TestPart.class);
                intent.putExtra("testId", 4);
                startActivity(intent);
            }
        });
        itemTest5.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(TestList.this, TestPart.class);
                intent.putExtra("testId", 5);
                startActivity(intent);
            }
        });
    }

    private void initViews() {
        itemTest1 = findViewById(R.id.itemTest1);
        itemTest2 = findViewById(R.id.itemTest2);
        itemTest3 = findViewById(R.id.itemTest3);
        itemTest4 = findViewById(R.id.itemTest4);
        itemTest5 = findViewById(R.id.itemTest5);
        
    }


}
