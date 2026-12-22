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

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.example.finalproject.R;
import com.example.finalproject.grammar.GrammarTopic;
import com.example.finalproject.listening.ListeningList;
import com.example.finalproject.reading.ReadingList;
import com.example.finalproject.test.TestList;
import com.example.finalproject.vocab.VocabTopic;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.util.HashMap;

public class HomeFragment extends Fragment {
    FirebaseAuth auth;
    FirebaseFirestore db;
    FirebaseStorage storage;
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

        if (auth.getCurrentUser() != null && auth.getCurrentUser().getEmail() != null) {
            tvUserName.setText(auth.getCurrentUser().getEmail());
        }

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
            startActivity(new Intent(requireActivity(), ListeningList.class));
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
    public void onDestroyView() {
        super.onDestroyView();
        if (avatarListener != null) {
            avatarListener.remove();
        }
    }
}
