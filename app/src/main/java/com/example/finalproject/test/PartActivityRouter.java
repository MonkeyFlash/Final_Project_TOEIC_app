package com.example.finalproject.test;

/** Activity mapping for the seven sections shown by the mock test hub. */
final class PartActivityRouter {
    private PartActivityRouter() { }

    static Class<?> activityFor(int part) {
        switch (part) {
            case 1: return TestPart1.class;
            case 2: return TestPart2.class;
            case 3: return TestPart3.class;
            case 4: return TestPart4.class;
            case 5: return TestPart5.class;
            case 6: return TestPart6.class;
            case 7: return TestPart7.class;
            default: return null;
        }
    }
}
