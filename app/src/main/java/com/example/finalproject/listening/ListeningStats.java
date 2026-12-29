package com.example.finalproject.listening;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;

/**
 * Hai bộ đếm Luyện Listening trên thiết bị: tổng câu đúng và tổng câu đã nộp.
 * Preference riêng giúp Practice không trộn số liệu với Mock/Thi thử.
 */
public final class ListeningStats {
    private static final String TOTAL = "total_questions";
    private static final String CORRECT = "total_correct";
    private static ListeningStats instance;

    interface Observer {
        void updated(long correct, long total);
    }

    private final SharedPreferences preferences;
    private final ArrayList<Observer> observers = new ArrayList<>();

    private ListeningStats(Context context) {
        preferences = context.getSharedPreferences("ListeningStats", Context.MODE_PRIVATE);
    }

    public static ListeningStats get(Context context) {
        if (instance == null) instance = new ListeningStats(context.getApplicationContext());
        return instance;
    }

    void observe(Observer observer) {
        observers.add(observer);
        publish();
    }

    void remove(Observer observer) {
        observers.remove(observer);
    }

    boolean record(int correct, int total) {
        // Được ListeningLearn.submit gọi sau xác nhận: correct là số đúng của lượt, total là
        // số câu trong lượt (kể cả sai/trống). Cộng vào đúng hai khóa trên thiết bị để hub
        // hiển thị tổng tích lũy; Mock/Thi thử không gọi hàm này.
        if (total <= 0 || correct < 0 || correct > total) return false;
        boolean written = preferences.edit()
                .putInt(CORRECT, preferences.getInt(CORRECT, 0) + correct)
                .putInt(TOTAL, preferences.getInt(TOTAL, 0) + total)
                .commit();
        if (written) publish();
        return written;
    }

    private void publish() {
        long correct = preferences.getInt(CORRECT, 0);
        long total = preferences.getInt(TOTAL, 0);
        for (Observer observer : observers) observer.updated(correct, total);
    }
}
