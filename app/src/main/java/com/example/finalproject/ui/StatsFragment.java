package com.example.finalproject.ui;

import android.view.View;
import android.widget.TextView;
import androidx.fragment.app.Fragment;
import com.example.finalproject.R;
import com.example.finalproject.vocab.VocabProgressHelper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class StatsFragment extends Fragment {
    public StatsFragment() {
        super(R.layout.fragment_stats);
    }

    @Override
    public void onResume() {
        super.onResume();
        View view = requireView();
        TextView words = view.findViewById(R.id.statsWordCount);
        TextView score = view.findViewById(R.id.statsToeicScore);
        FirebaseAuth auth = FirebaseAuth.getInstance();
        String uid = auth.getUid();
        score.setText("—");
        words.setText("—");
        if (uid == null) return;

        FirebaseFirestore.getInstance().collection("users").document(uid).get()
                .addOnSuccessListener(profile -> {
                    if (getView() == view && uid.equals(auth.getUid())) {
                        words.setText(String.valueOf(VocabProgressHelper.learnedIds(profile).size()));
                    }
                })
                .addOnFailureListener(error -> {
                    if (getView() == view && uid.equals(auth.getUid())) words.setText("Chưa tải được");
                });

        LatestMockScore.load(uid).addOnSuccessListener(value -> {
            if (getView() != view || !uid.equals(auth.getUid())) return;
            score.setText(value == null ? getString(R.string.stats_no_score)
                    : getString(R.string.stats_score_value, value));
        }).addOnFailureListener(error -> {
            if (getView() == view && uid.equals(auth.getUid())) score.setText(R.string.stats_score_error);
        });
    }
}
