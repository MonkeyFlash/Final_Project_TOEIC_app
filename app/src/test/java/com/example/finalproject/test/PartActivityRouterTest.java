package com.example.finalproject.test;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class PartActivityRouterTest {
    @Test public void routesAllListeningPartsToTheirDeclaredActivities() {
        assertEquals(TestPart1.class, PartActivityRouter.activityFor(1));
        assertEquals(TestPart2.class, PartActivityRouter.activityFor(2));
        assertEquals(TestPart3.class, PartActivityRouter.activityFor(3));
        assertEquals(TestPart4.class, PartActivityRouter.activityFor(4));
    }

    @Test public void preservesReadingPartRoutesAndRejectsUnknownParts() {
        assertEquals(TestPart5.class, PartActivityRouter.activityFor(5));
        assertEquals(TestPart6.class, PartActivityRouter.activityFor(6));
        assertEquals(TestPart7.class, PartActivityRouter.activityFor(7));
        assertNull(PartActivityRouter.activityFor(0));
        assertNull(PartActivityRouter.activityFor(8));
    }
}
