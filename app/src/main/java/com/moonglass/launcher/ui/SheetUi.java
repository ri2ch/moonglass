package com.moonglass.launcher.ui;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared visual pieces for the launcher's bottom sheets. */
public final class SheetUi {
    private SheetUi() {}

    public static int dp(Activity a, float v) { return Ui.dp(a, v); }

    public static LinearLayout panel(Activity a) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Ui.panel(a, 30));
        box.setPadding(0, dp(a, 8), 0, dp(a, 8));
        return box;
    }

    public static TextView title(Activity a, String text) {
        TextView t = new TextView(a);
        t.setText(text);
        t.setTextColor(Ui.ACCENT);
        t.setTypeface(Ui.mono());
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        t.setPadding(dp(a, 18), dp(a, 10), dp(a, 18), dp(a, 8));
        return t;
    }

    public static View row(Activity a, String label, String value, int runeSeed,
                           View.OnClickListener click) {
        LinearLayout r = new LinearLayout(a);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(a, 18), dp(a, 14), dp(a, 18), dp(a, 14));
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30FFFFFF), null, null));
        ImageView icon = new ImageView(a);
        icon.setImageDrawable(new RuneDrawable(runeSeed, Ui.ACCENT, dp(a, 22)));
        r.addView(icon, new LinearLayout.LayoutParams(dp(a, 22), dp(a, 22)));
        TextView t = new TextView(a);
        t.setText(label);
        t.setTextColor(Ui.TEXT);
        t.setTypeface(Ui.light());
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
        tlp.leftMargin = dp(a, 16);
        r.addView(t, tlp);
        if (value != null) {
            TextView v = new TextView(a);
            v.setText(value);
            v.setTextColor(Ui.ACCENT);
            v.setTypeface(Ui.mono());
            v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            r.addView(v, new LinearLayout.LayoutParams(-2, -2));
        }
        r.setOnClickListener(click);
        return r;
    }
}
