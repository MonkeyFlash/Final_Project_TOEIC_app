package com.example.finalproject.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.EditText;
import android.text.InputType;

import androidx.appcompat.app.AlertDialog;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.example.finalproject.R;
import com.example.finalproject.grammar.GrammarTopic;
import com.example.finalproject.listening.ListeningParts;
import com.example.finalproject.reading.ReadingList;
import com.example.finalproject.test.TestList;
import com.example.finalproject.vocab.VocabTopic;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.util.HashMap;

public class HomeFragment extends Fragment {
    FirebaseAuth auth;
    FirebaseFirestore db;
    FirebaseStorage storage;
    private TextView tvTargetScore;
    private Long targetScore = null;
    private Long currentScore = null;
    private ListenerRegistration avatarListener;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);

        initViews(view);
        setupCardClicks(view);

        return view;
    }

    private void initViews(View view) {
        TextView tvUserName = view.findViewById(R.id.tvUserName);


        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        storage = FirebaseStorage.getInstance();
        tvTargetScore = view.findViewById(R.id.tvTargetScore);

        tvTargetScore.setOnClickListener(v -> showTargetDialog());

        if (auth.getCurrentUser() != null && auth.getCurrentUser().getEmail() != null) {
            tvUserName.setText(auth.getCurrentUser().getEmail());
        }

    }
    private void showTargetDialog() {

        EditText input = new EditText(requireContext());

        input.setHint("Ví dụ: 750");
        input.setInputType(InputType.TYPE_CLASS_NUMBER);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Điểm mục tiêu TOEIC")
                .setMessage("Nhập điểm mục tiêu từ 10 đến 990")
                .setView(input)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Lưu", null)
                .create();

        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {

                    String value = input.getText().toString().trim();

                    if (value.isEmpty()) {
                        input.setError("Vui lòng nhập điểm mục tiêu");
                        return;
                    }

                    int target;

                    try {
                        target = Integer.parseInt(value);
                    } catch (NumberFormatException e) {
                        input.setError("Điểm không hợp lệ");
                        return;
                    }

                    if (target < 10 || target > 990) {
                        input.setError("Điểm phải từ 10 đến 990");
                        return;
                    }

                    saveTargetScore(target);
                    dialog.dismiss();
                });
    }
    private void saveTargetScore(int target) {

        if (auth.getCurrentUser() == null) return;

        String uid = auth.getCurrentUser().getUid();

        HashMap<String, Object> data = new HashMap<>();
        data.put("targetScore", target);

        db.collection("users")
                .document(uid)
                .set(data, SetOptions.merge())
                .addOnSuccessListener(unused -> {

                    if (getView() == null) return;

                    targetScore = (long) target;
                    updateScoreDisplay();

                    Toast.makeText(requireContext(),
                            "Đã lưu điểm mục tiêu",
                            Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {

                    if (getView() == null) return;

                    Toast.makeText(requireContext(),
                            "Lỗi lưu điểm: " + e.getMessage(),
                            Toast.LENGTH_SHORT).show();
                });
    }
    private void loadTargetScore() {

        if (auth.getCurrentUser() == null) return;

        String uid = auth.getCurrentUser().getUid();

        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {

                    if (getView() == null) return;

                    targetScore = document.getLong("targetScore");
                    updateScoreDisplay();
                })
                .addOnFailureListener(e -> {

                    if (getView() == null) return;

                    Toast.makeText(requireContext(),
                            "Lỗi tải điểm mục tiêu: " + e.getMessage(),
                            Toast.LENGTH_SHORT).show();
                });
    }
    private void loadCurrentScore() {
        currentScore = null;
        updateScoreDisplay();
        String uid = auth.getUid();
        if (uid == null) return;

        Query results = db.collection("users")
                .document(uid)
                .collection("mock_test_results")
                .orderBy("submittedAt", Query.Direction.DESCENDING);

        loadScorePage(results, uid, requireView());
    }

    private void loadScorePage(Query results, String uid, View homeView) {
        // Lọc trạng thái theo từng trang để không cần index ghép trên Firestore.
        final int pageSize = 5;
        results.limit(pageSize).get()
                .addOnSuccessListener(snapshot -> {
                    if (getView() != homeView || !uid.equals(auth.getUid())) return;

                    for (DocumentSnapshot attempt : snapshot) {
                        // Các lượt chưa nộp có submittedAt = null và nằm cuối danh sách.
                        if (attempt.get("submittedAt") == null) return;
                        if (!"completed".equals(attempt.get("status"))) continue;

                        Object score = attempt.get("totalScore");
                        if (score instanceof Number) {
                            currentScore = ((Number) score).longValue();
                            updateScoreDisplay();
                            return;
                        }
                    }

                    if (snapshot.size() == pageSize) {
                        DocumentSnapshot last = snapshot.getDocuments().get(pageSize - 1);
                        loadScorePage(results.startAfter(last), uid, homeView);
                    }
                })
                .addOnFailureListener(e -> {
                    if (getView() != homeView || !uid.equals(auth.getUid())) return;
                    Toast.makeText(requireContext(), "Lỗi tải điểm thi gần nhất: "
                            + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void updateScoreDisplay() {

        String target = targetScore != null
                ? String.valueOf(targetScore)
                : "--";

        String current = currentScore != null
                ? String.valueOf(currentScore)
                : "--";

        tvTargetScore.setText(
                "Target " + target + " · Current " + current + " ✎"
        );
    }



    private void setupCardClicks(View view) {
        LinearLayout cardVocabulary = view.findViewById(R.id.cardVocabulary);
        LinearLayout cardGrammar = view.findViewById(R.id.cardGrammar);
        LinearLayout cardListening = view.findViewById(R.id.cardListening);
        LinearLayout cardReading = view.findViewById(R.id.cardReading);
        Button btnStartMockTest = view.findViewById(R.id.btnStartMockTest);

        cardVocabulary.setOnClickListener(v -> animateClick(v, () -> {
            startActivity(new Intent(requireActivity(), VocabTopic.class));
        }));

        cardGrammar.setOnClickListener(v -> animateClick(v, () -> {
            startActivity(new Intent(requireActivity(), GrammarTopic.class));
        }));

        cardListening.setOnClickListener(v -> animateClick(v, () -> {
            startActivity(new Intent(requireActivity(), ListeningParts.class));
        }));

        cardReading.setOnClickListener(v -> animateClick(v, () -> {
            startActivity(new Intent(requireActivity(), ReadingList.class));
        }));

        btnStartMockTest.setOnClickListener(v -> animateClick(v, () -> {
            startActivity(new Intent(requireActivity(), TestList.class));
        }));
    }

    private void animateClick(View view, Runnable action) {
        view.animate()
                .scaleX(0.96f)
                .scaleY(0.96f)
                .setDuration(100)
                .withEndAction(() -> view.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(100)
                        .withEndAction(action)
                        .start())
                .start();
    }
    @Override
    public void onResume() {
        super.onResume();

        loadTargetScore();
        loadCurrentScore();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (avatarListener != null) {
            avatarListener.remove();
        }
    }
}
