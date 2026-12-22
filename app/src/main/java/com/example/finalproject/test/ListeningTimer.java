package com.example.finalproject.test;

import android.content.Context;
import android.content.SharedPreferences;

public class ListeningTimer {
    private static final long TOTAL_TIME = 45 * 60 * 1000L;

    private static SharedPreferences storage(Context context) {
        return context.getSharedPreferences("ListeningTimer", Context.MODE_PRIVATE);
    }

    public static void startTimer(Context context, int testId) {
        SharedPreferences pref = storage(context);
        String key = "endTime_" + testId;
        if (!pref.contains(key)) {
            pref.edit().putLong(key, System.currentTimeMillis() + TOTAL_TIME).apply();
        }
    }

    public static long getTimeLeft(Context context, int testId) {
        long endTime = storage(context).getLong("endTime_" + testId, 0);
        if (endTime == 0) return TOTAL_TIME;
        return Math.max(0, endTime - System.currentTimeMillis());
    }

    public static void resetTimer(Context context, int testId) {
        storage(context).edit().remove("endTime_" + testId).apply();
    }
}
