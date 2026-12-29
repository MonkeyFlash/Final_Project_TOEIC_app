package com.example.finalproject.test;

import com.example.finalproject.R;

/** Entry Part 3: mỗi unit là một conversation với ba câu con dùng chung audio.
 * TestPart chọn lớp này; hai override chỉ chọn part=3 và layout, luồng còn lại ở Activity cha.
 */
public class TestPart3 extends ListeningPartActivity {
    @Override
    protected int partNumber() {
        return 3;
    }

    @Override
    protected int layout() {
        return R.layout.activity_test_part3;
    }
}
