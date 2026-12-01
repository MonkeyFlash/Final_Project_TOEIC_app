package com.example.finalproject;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;

public class GrammarTopic extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.grammar_activity_topic);

        View btnBack = findViewById(R.id.btnBack);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        // Bấm chủ đề Các thì trong Tiếng Anh -> mở danh sách các thì (grammar_list_tenses.xml)
        ganSuKienChuDe(R.id.topicTenses, R.layout.grammar_list_tenses);
        // Bấm chủ đề Các loại từ trong Tiếng Anh -> mở danh sách các loại  từ (grammar_list_word_forms.xml)
        ganSuKienChuDe(R.id.topicWordForms, R.layout.grammar_list_word_forms);
        // Bấm chủ đề  -> mở danh sách các bài tương ứng
        ganSuKienChuDe1(R.id.topicPassive, R.layout.grammar_cau_bi_dong);
        ganSuKienChuDe1(R.id.topicConditionals, R.layout.grammar_cau_dieu_kien);
        ganSuKienChuDe1(R.id.topicRelative, R.layout.grammar_menh_de_quan_he);
        ganSuKienChuDe1(R.id.topicPrepositions, R.layout.grammar_gioi_tu);
        ganSuKienChuDe1(R.id.topicArticles, R.layout.grammar_mao_tu);
        ganSuKienChuDe1(R.id.topicPronouns, R.layout.grammar_dai_tu);
        ganSuKienChuDe1(R.id.topicTypesOfQuestion, R.layout.grammar_cac_cau_hoi);
        ganSuKienChuDe1(R.id.topicWordForms, R.layout.grammar_list_word_forms);
        ganSuKienChuDe1(R.id.topicComparisons, R.layout.grammar_so_sanh);
        ganSuKienChuDe1(R.id.topicSubjectVerbAgreement, R.layout.grammar_hoa_hop_chu_ngu_va_dong_tu);
        ganSuKienChuDe1(R.id.topicNounClauses, R.layout.grammar_menh_de_danh_ngu);
        ganSuKienChuDe1(R.id.topicAdverbialClauses, R.layout.grammar_menh_de_trang_ngu);
        ganSuKienChuDe1(R.id.topicConjunctions, R.layout.grammar_lien_tu);
        ganSuKienChuDe1(R.id.topicPastParticiplesPresentParticiples, R.layout.grammar_qua_khu_phan_tu_va_hien_tai_phan_tu);
        ganSuKienChuDe1(R.id.topicsubjunctiveMood, R.layout.grammar_cau_gia_dinh);

    }

    private void ganSuKienChuDe(int idViewChuDe, int layoutDanhSach) {
        View viewChuDe = findViewById(idViewChuDe);
        if (viewChuDe != null) {
            viewChuDe.setOnClickListener(v -> {
                Intent intent = new Intent(GrammarTopic.this, GrammarLesson.class);
                intent.putExtra("FILE_XML_DANH_SACH", layoutDanhSach);
                startActivity(intent);
            });
        }
    }

    private void ganSuKienChuDe1(int idViewChuDe, int layoutNoiDung) {
        View viewChuDe = findViewById(idViewChuDe);
        if (viewChuDe != null) {
            viewChuDe.setOnClickListener(v -> {
                Intent intent = new Intent(GrammarTopic.this, GrammarLessonDetailActivity.class);
                intent.putExtra("FILE_XML_NOI_DUNG", layoutNoiDung);
                startActivity(intent);
            });
        }
    }
}