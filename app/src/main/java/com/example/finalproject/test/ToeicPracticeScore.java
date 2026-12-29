package com.example.finalproject.test;

/** Practice estimates using published anchors from https://www.toeicmaster.com.vn/thang-diem-toeic.
 * Intermediate raw scores are interpolated and rounded to the nearest five points.
 */
final class ToeicPracticeScore {
    static final String SCALE_VERSION = "practice-anchors-v1";
    private static final int[] RAW = {0,10,20,30,40,45,50,55,60,65,70,75,80,85,90,95,100};
    private static final int[] LISTENING = {5,25,75,130,185,215,240,270,300,330,360,390,420,445,470,495,495};
    private static final int[] READING = {5,15,65,115,165,190,215,240,265,290,315,340,365,390,420,470,495};

    final int listening;
    final int reading;
    final int total;

    ToeicPracticeScore(int listeningCorrect, int readingCorrect) {
        listening = convert(listeningCorrect, LISTENING);
        reading = convert(readingCorrect, READING);
        total = listening + reading;
    }

    private static int convert(int correct, int[] scale) {
        if (correct < 0 || correct > 100) {
            throw new IllegalArgumentException("Số câu đúng phải nằm trong khoảng 0–100.");
        }
        int upper = 1;
        while (RAW[upper] < correct) upper++;
        int lower = upper - 1;
        double fraction = (double) (correct - RAW[lower]) / (RAW[upper] - RAW[lower]);
        double points = scale[lower] + fraction * (scale[upper] - scale[lower]);
        return 5 * (int) Math.round(points / 5);
    }
}
