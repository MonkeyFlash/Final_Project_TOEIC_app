package com.example.finalproject.test;

import android.content.Context;
import android.content.SharedPreferences;

public class ReadingTimer {

    // Tổng thời gian 75 phút
    private static final long TOTAL_TIME = 75 * 60 * 1000L;

    // Bắt đầu tính giờ
    public static void startTimer(Context context, int testId) {

        SharedPreferences pref = context.getSharedPreferences(
                "ReadingTimer", Context.MODE_PRIVATE);

        long endTime = pref.getLong("endTime_" + testId, 0);

        // Chỉ bắt đầu lượt mới khi chọn Part lần đầu hoặc lượt trước đã hết giờ.
        long now = System.currentTimeMillis();
        if (endTime <= now) {
            endTime = now + TOTAL_TIME;

            pref.edit()
                    .putLong("endTime_" + testId, endTime)
                    .apply();
        }
    }

    // Lấy thời gian còn lại
    public static long getTimeLeft(Context context, int testId) {

        SharedPreferences pref = context.getSharedPreferences(
                "ReadingTimer", Context.MODE_PRIVATE);

        long endTime = pref.getLong("endTime_" + testId, 0);

        if (endTime == 0) {
            return TOTAL_TIME;
        }

        long timeLeft = endTime - System.currentTimeMillis();

        return Math.max(0, timeLeft);
    }

    // Reset khi làm lại đề
    public static void resetTimer(Context context, int testId) {

        SharedPreferences pref = context.getSharedPreferences(
                "ReadingTimer", Context.MODE_PRIVATE);

        pref.edit().remove("endTime_" + testId).apply();
    }
}
