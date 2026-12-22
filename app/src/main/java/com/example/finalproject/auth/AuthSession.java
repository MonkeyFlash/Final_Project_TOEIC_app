package com.example.finalproject.auth;

import android.app.Activity;
import android.content.Intent;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;

public final class AuthSession {

    private AuthSession() {
    }

    public static void logout(Activity activity) {
        FirebaseAuth.getInstance().signOut();
        Toast.makeText(activity, "Logout successful", Toast.LENGTH_SHORT).show();

        Intent intent = new Intent(activity, Login.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
    }
}
