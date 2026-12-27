package com.example.finalproject.listening;

import android.content.Context;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.StringJoiner;

/** Local Vietnamese transcripts for the reviewed YBM TOEIC LC 1000 Vol. 2 (2026) edition. */
final class ListeningTranslations {
    private static JSONObject index;

    private ListeningTranslations() {}

    static JSONObject lookup(Context context, ListeningSession session) {
        int test = ListeningYbm.number(session.documentId, null);
        if (session.draft || test == 0 || session.ybmNumber != test || session.audioText == null
                || session.audioText.trim().isEmpty()) return null;
        JSONObject row = index(context).optJSONObject(
                session.part + "/" + ListeningYbm.canonicalId(session.documentId));
        if (row == null) return null;

        StringJoiner signature = new StringJoiner(",");
        for (ListeningSubQuestion question : session.questions) {
            signature.add(question.questionNumber + ":" + question.correctAnswer);
        }
        String input = signature + "\n" + session.audioText.trim();
        return row.optString("match").equals(sha256(input)) ? row : null;
    }

    private static JSONObject index(Context context) {
        if (index == null) {
            try (InputStream input = context.getAssets().open("listening_ybm_vol2_2026_vi.json");
                 ByteArrayOutputStream content = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) content.write(buffer, 0, count);
                index = new JSONObject(new String(content.toByteArray(), StandardCharsets.UTF_8));
            } catch (IOException | JSONException error) {
                Log.w("ListeningTranslations", "Local YBM lookup unavailable", error);
                index = new JSONObject();
            }
        }
        return index;
    }

    private static String sha256(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(64);
            for (byte value : digest) {
                hex.append(Character.forDigit((value >>> 4) & 15, 16));
                hex.append(Character.forDigit(value & 15, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }
}
