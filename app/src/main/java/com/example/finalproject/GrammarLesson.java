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
        ganSuKienTenBai(R.id.tensePresentSimple, R.layout.grammar_activity_lesson, "present_simple"); // Thì hiện tại đơn
        ganSuKienTenBai(R.id.tensePresentContinuous, R.layout.grammar_httd, "present_continuous");
        ganSuKienTenBai(R.id.tensePresentPerfect, R.layout.grammar_htht, "present_perfect");
        ganSuKienTenBai(R.id.tensePresentPerfectContinuous, R.layout.grammar_htht_td, "present_perfect_continuous");
        ganSuKienTenBai(R.id.tensePastSimple, R.layout.grammar_qkd, "past_simple");
        ganSuKienTenBai(R.id.tensePastContinuous, R.layout.grammar_qktd, "past_continuous");
        ganSuKienTenBai(R.id.tensePastPerfect, R.layout.grammar_qkht, "past_perfect");
        ganSuKienTenBai(R.id.tensePastPerfectContinuous, R.layout.grammar_qkhttd, "past_perfect_continuous");
        ganSuKienTenBai(R.id.tenseFutureSimple, R.layout.grammar_tld, "future_simple");
        ganSuKienTenBai(R.id.tenseNearFuture, R.layout.grammar_tlg, "near_future");
        ganSuKienTenBai(R.id.tenseFutureContinuous, R.layout.grammar_tltd, "future_continuous");
        ganSuKienTenBai(R.id.tenseFuturePerfect, R.layout.grammar_tlht, "future_perfect");
        ganSuKienTenBai(R.id.tenseFuturePerfectContinuous, R.layout.grammar_tlhttd, "future_perfect_continuous");

        // Khớp với id mới trên grammar_list_word_forms.xml
        ganSuKienTenBai(R.id.Noun, R.layout.grammar_danh_tu, "noun"); // Thì hiện tại đơn
        ganSuKienTenBai(R.id.Verb, R.layout.grammar_dong_tu, "verb_forms");
        ganSuKienTenBai(R.id.ModalVerbs, R.layout.grammar_dong_tu_khuyet_thieu, "modal_verbs");
        ganSuKienTenBai(R.id.Adjective, R.layout.grammar_tinh_tu, "adjectives");
        ganSuKienTenBai(R.id.Adverb, R.layout.grammar_trang_tu, "adverb");

    }

    private void ganSuKienTenBai(int idTenBai, int layoutNoiDung, String lessonId) {
        View viewTenBai = findViewById(idTenBai);
        if (viewTenBai != null) {
            viewTenBai.setOnClickListener(v -> {
                Intent intent = new Intent(GrammarLesson.this, GrammarLessonDetailActivity.class);
                intent.putExtra("FILE_XML_NOI_DUNG", layoutNoiDung);
                intent.putExtra("lessonId", lessonId);
                startActivity(intent);
            });
        }
    }
}