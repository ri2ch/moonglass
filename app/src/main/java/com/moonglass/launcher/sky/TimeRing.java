package com.moonglass.launcher.sky;

/**
 * Pure geometry for the lunar time ring. No Android types: every value the ring draws is
 * computed here so the maths can be unit-tested.
 */
public final class TimeRing {
    public static final float BATTERY_ARC_START = 150f;
    public static final float BATTERY_ARC_SWEEP = 120f;

    private TimeRing() {}

    /** Calendar.HOUR style hour: 0 at midnight/noon, 11 at 11 AM/PM. */
    public static int hourIndex(int hour24) {
        return Math.floorMod(hour24, 12);
    }

    /** Degrees swept by the minute arc, including the fraction of the current minute. */
    public static float minuteSweep(int minute, int second, int millis) {
        float secF = second + millis / 1000f;
        return (minute + secF / 60f) * 6f;
    }

    /** Alpha for a minute tick: passed ticks are bright, future ticks are dim. */
    public static int tickAlpha(int tick, int minute, float ringAlpha) {
        int base = tick <= minute ? 190 : 52;
        return (int) (base * ringAlpha);
    }

    /** Outer instrument arcs, one revolution every 60 seconds. */
    public static float outerArcRotation(float seconds) {
        return (seconds * 6f) % 360f;
    }

    /** Counter-rotating dot ring, in degrees. */
    public static float dotRingAngle(float seconds) {
        return -seconds * 3f;
    }

    /** Screen-space angle of hour rune {@code index} (0 = 12 o'clock). */
    public static float hourRuneAngle(int index) {
        return index * 30f - 90f;
    }

    public static float hourRuneSize(float radius, boolean current) {
        return radius * (current ? 0.17f : 0.105f);
    }

    public static int clampBattery(int battery) {
        return Math.max(0, Math.min(100, battery));
    }

    /** Start angle of the battery arc's filled segment. */
    public static float batteryStart(int battery) {
        return BATTERY_ARC_START + BATTERY_ARC_SWEEP * (1f - clampBattery(battery) / 100f);
    }

    /** Sweep of the battery arc's filled segment. */
    public static float batterySweep(int battery) {
        return BATTERY_ARC_SWEEP * clampBattery(battery) / 100f;
    }
}
