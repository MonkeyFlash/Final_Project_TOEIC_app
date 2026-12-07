package com.example.finalproject;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class VocabAdapter extends RecyclerView.Adapter<VocabAdapter.VocabViewHolder> {

    // Giao diện (Interface) để bắt sự kiện khi người dùng bấm nút Loa phát âm
    public interface OnSoundClickListener {
        void onSoundClick(String word);
    }

    private Context context;
    private List<VocabularyItem> listWords;
    private OnSoundClickListener soundListener;

    public VocabAdapter(Context context, List<VocabularyItem> listWords, OnSoundClickListener soundListener) {
        this.context = context;
        this.listWords = listWords;
        this.soundListener = soundListener;
    }

    @NonNull
    @Override
    public VocabViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        // Nạp file giao diện item_vocabulary.xml cho từng dòng
        View view = LayoutInflater.from(context).inflate(R.layout.item_vocabulary, parent, false);
        return new VocabViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VocabViewHolder holder, int position) {
        // Lấy từ vựng ở vị trí position
        VocabularyItem item = listWords.get(position);

        // Đổ dữ liệu vào các TextView
        holder.tvWord.setText(item.getWord());
        holder.tvPos.setText(item.getPOS());
        holder.tvPronunciation.setText(item.getPronunciation());
        holder.tvMeaning.setText(item.getMeaning());

        // Bắt sự kiện bấm nút phát âm
        holder.btnSound.setOnClickListener(v -> {
            if (soundListener != null) {
                soundListener.onSoundClick(item.getWord());
            }
        });
    }

    @Override
    public int getItemCount() {
        // Trả về tổng số từ vựng trong danh sách
        return listWords != null ? listWords.size() : 0;
    }

    // Lớp ViewHolder giữ các View của từng dòng
    public static class VocabViewHolder extends RecyclerView.ViewHolder {
        TextView tvWord, tvPos, tvPronunciation, tvMeaning, btnSound;

        public VocabViewHolder(@NonNull View itemView) {
            super(itemView);
            tvWord = itemView.findViewById(R.id.tvWord);
            tvPos = itemView.findViewById(R.id.tvPos);
            tvPronunciation = itemView.findViewById(R.id.tvPronunciation);
            tvMeaning = itemView.findViewById(R.id.tvMeaning);
            btnSound = itemView.findViewById(R.id.btnSound);
        }
    }
}
