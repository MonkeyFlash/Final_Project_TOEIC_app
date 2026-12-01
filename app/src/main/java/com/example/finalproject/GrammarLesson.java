package com.example.finalproject;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;

public class GrammarLesson extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        int layoutDanhSach = getIntent().getIntExtra("FILE_XML_DANH_SACH", 0);
        if (layoutDanhSach == 0) {
            finish();
            return;
        }

        setContentView(layoutDanhSach);

        View btnBack = findViewById(R.id.btnBack);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        // Khớp với id mới trên grammar_list_tenses.xml
        ganSuKienTenBai(R.id.tensePresentSimple, R.layout.grammar_activity_lesson); // Thì hiện tại đơn
        ganSuKienTenBai(R.id.tensePresentContinuous, R.layout.grammar_httd);
        ganSuKienTenBai(R.id.tensePresentPerfect, R.layout.grammar_htht);
        ganSuKienTenBai(R.id.tensePresentPerfectContinuous, R.layout.grammar_htht_td);
        ganSuKienTenBai(R.id.tensePastSimple, R.layout.grammar_qkd);
        ganSuKienTenBai(R.id.tensePastContinuous, R.layout.grammar_qktd);
        ganSuKienTenBai(R.id.tensePastPerfect, R.layout.grammar_qkht);
        ganSuKienTenBai(R.id.tensePastPerfectContinuous, R.layout.grammar_qkhttd);
        ganSuKienTenBai(R.id.tenseFutureSimple, R.layout.grammar_tld);
        ganSuKienTenBai(R.id.tenseNearFuture, R.layout.grammar_tlg);
        ganSuKienTenBai(R.id.tenseFutureContinuous, R.layout.grammar_tltd);
        ganSuKienTenBai(R.id.tenseFuturePerfect, R.layout.grammar_tlht);
        ganSuKienTenBai(R.id.tenseFuturePerfectContinuous, R.layout.grammar_tlhttd);

        // Khớp với id mới trên grammar_list_word_forms.xml
        ganSuKienTenBai(R.id.Noun, R.layout.grammar_danh_tu); // Thì hiện tại đơn
        ganSuKienTenBai(R.id.Verb, R.layout.grammar_dong_tu);
        ganSuKienTenBai(R.id.ModalVerbs, R.layout.grammar_dong_tu_khuyet_thieu);
        ganSuKienTenBai(R.id.Adjective, R.layout.grammar_tinh_tu);
        ganSuKienTenBai(R.id.tensePastSimple, R.layout.grammar_trang_tu);

    }

    private void ganSuKienTenBai(int idTenBai, int layoutNoiDung) {
        View viewTenBai = findViewById(idTenBai);
        if (viewTenBai != null) {
            viewTenBai.setOnClickListener(v -> {
                Intent intent = new Intent(GrammarLesson.this, GrammarLessonDetailActivity.class);
                intent.putExtra("FILE_XML_NOI_DUNG", layoutNoiDung);
                startActivity(intent);
            });
        }
    }
}