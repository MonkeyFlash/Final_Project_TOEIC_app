package com.example.finalproject.ui;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.finalproject.R;
import com.example.finalproject.auth.AuthSession;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class ProfileFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View viewProfile = inflater.inflate(R.layout.fragment_profile, container, false);

        TextView tvFullName = viewProfile.findViewById(R.id.tvFullName);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            tvFullName.setText(user.getEmail());
        }

        TextView menuLogout = viewProfile.findViewById(R.id.menuLogout);

        // Logout event
        menuLogout.setOnClickListener(v -> {
            // Hiệu ứng nhấn
            v.animate()
                    .scaleX(0.95f)
                    .scaleY(0.95f)
                    .alpha(0.7f)
                    .setDuration(100)
                    .withEndAction(() -> {
                        v.animate()
                                .scaleX(1f)
                                .scaleY(1f)
                                .alpha(1f)
                                .setDuration(150)
                                .start();

                        // Dialog xác nhận
                        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
                        builder.setTitle("Logout")
                                .setMessage("Do you want to logout?")
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Logout", (dialog, which) ->
                                        AuthSession.logout(requireActivity()))
                                .show();
                    })
                    .start();
        });

        return viewProfile;
    }
}
