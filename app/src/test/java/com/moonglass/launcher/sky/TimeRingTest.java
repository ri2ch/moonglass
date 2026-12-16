package com.moonglass.launcher.sky;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TimeRingTest {
    private static final float E = 0.001f;

    @Test public void hourIndexWrapsAtNoonAndMidnight() {
        assertEquals(0, TimeRing.hourIndex(0));
        assertEquals(0, TimeRing.hourIndex(12));
        assertEquals(11, TimeRing.hourIndex(23));
        assertEquals(0, TimeRing.hourIndex(-12));
    }

    @Test public void minuteSweepIncludesSeconds() {
        assertEquals(0f, TimeRing.minuteSweep(0, 0, 0), E);
        assertEquals(180f, TimeRing.minuteSweep(30, 0, 0), E);
        assertEquals(183f, TimeRing.minuteSweep(30, 30, 0), E);
        assertEquals(359.95f, TimeRing.minuteSweep(59, 59, 500), E);
    }

    @Test public void tickAlphaBrightensPassedMinutes() {
        assertEquals(190, TimeRing.tickAlpha(0, 0, 1f));
        assertEquals(52, TimeRing.tickAlpha(1, 0, 1f));
        assertEquals(95, TimeRing.tickAlpha(0, 0, 0.5f));
        assertEquals(26, TimeRing.tickAlpha(1, 0, 0.5f));
    }

    @Test public void rotatingArcsWrapEveryMinute() {
        assertEquals(0f, TimeRing.outerArcRotation(0f), E);
        assertEquals(60f, TimeRing.outerArcRotation(10f), E);
        assertEquals(0f, TimeRing.outerArcRotation(60f), E);
        assertEquals(6f, TimeRing.outerArcRotation(61f), E);
        assertEquals(-30f, TimeRing.dotRingAngle(10f), E);
    }

    @Test public void hourRunesSitOnThirtyDegreeSteps() {
        assertEquals(-90f, TimeRing.hourRuneAngle(0), E);
        assertEquals(0f, TimeRing.hourRuneAngle(3), E);
        assertEquals(90f, TimeRing.hourRuneAngle(6), E);
        assertEquals(240f, TimeRing.hourRuneAngle(11), E);
        assertEquals(17f, TimeRing.hourRuneSize(100f, true), E);
        assertEquals(10.5f, TimeRing.hourRuneSize(100f, false), E);
    }

    @Test public void batteryArcClampsAndInverts() {
        assertEquals(150f, TimeRing.batteryStart(100), E);
        assertEquals(210f, TimeRing.batteryStart(50), E);
        assertEquals(270f, TimeRing.batteryStart(0), E);
        assertEquals(150f, TimeRing.batteryStart(150), E);
        assertEquals(270f, TimeRing.batteryStart(-5), E);
        assertEquals(120f, TimeRing.batterySweep(100), E);
        assertEquals(60f, TimeRing.batterySweep(50), E);
        assertEquals(0f, TimeRing.batterySweep(0), E);
        assertEquals(120f, TimeRing.batterySweep(150), E);
    }
}
