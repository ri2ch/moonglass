package com.moonglass.launcher;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;

final class Ui {
    static final int ACCENT = 0xFF8FF5E4;   // lunar aqua
    static final int AMBER = 0xFFFFC27A;
    static final int VOID = 0xFF05060B;
    static final int TEXT = 0xFFE9ECF4;
    static final int DIM = 0x99C9CCD6;

    private Ui() {}

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics()));
    }

    static GradientDrawable glass(Context c, float radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0x38FFFFFF, 0x10FFFFFF});
        g.setCornerRadius(dp(c, radiusDp));
        g.setStroke(Math.max(1, dp(c, 1)), 0x40FFFFFF);
        return g;
    }

    static GradientDrawable panel(Context c, float radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xF21C1E2A, 0xF20A0B12});
        g.setCornerRadius(dp(c, radiusDp));
        g.setStroke(Math.max(1, dp(c, 1)), 0x38FFFFFF);
        return g;
    }

    static Typeface mono() { return Typeface.create("monospace", Typeface.NORMAL); }
    static Typeface thin() { return Typeface.create("sans-serif-thin", Typeface.NORMAL); }
    static Typeface light() { return Typeface.create("sans-serif-light", Typeface.NORMAL); }
}
