package com.moonglass.launcher.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;

public final class Ui {
    public static final int ACCENT = 0xFF8FF5E4;   // lunar aqua
    public static final int AMBER = 0xFFFFC27A;
    public static final int VOID = 0xFF05060B;
    public static final int TEXT = 0xFFE9ECF4;
    public static final int DIM = 0x99C9CCD6;

    private Ui() {}

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable glass(Context c, float radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0x38FFFFFF, 0x10FFFFFF});
        g.setCornerRadius(dp(c, radiusDp));
        g.setStroke(Math.max(1, dp(c, 1)), 0x40FFFFFF);
        return g;
    }

    public static GradientDrawable panel(Context c, float radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xF21C1E2A, 0xF20A0B12});
        g.setCornerRadius(dp(c, radiusDp));
        g.setStroke(Math.max(1, dp(c, 1)), 0x38FFFFFF);
        return g;
    }

    public static Typeface mono() { return Typeface.create("monospace", Typeface.NORMAL); }
    public static Typeface thin() { return Typeface.create("sans-serif-thin", Typeface.NORMAL); }
    public static Typeface light() { return Typeface.create("sans-serif-light", Typeface.NORMAL); }
}
