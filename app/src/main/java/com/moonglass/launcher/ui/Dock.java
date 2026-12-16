package com.moonglass.launcher.ui;

import com.moonglass.launcher.data.AppInfo;
import com.moonglass.launcher.data.IconProvider;
import com.moonglass.launcher.data.Store;

import android.app.Activity;
import android.graphics.Bitmap;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Builds the glass dock from the pinned apps. Pins and order are user-controlled. */
public final class Dock {
    public interface Host {
        void launch(AppInfo app);
        void longPress(AppInfo app);
    }

    private final Activity activity;
    private final LinearLayout dock;
    private final IconProvider icons;
    private final Host host;

    public Dock(Activity activity, LinearLayout dock, IconProvider icons, Host host) {
        this.activity = activity;
        this.dock = dock;
        this.icons = icons;
        this.host = host;
    }

    public void rebuild(List<AppInfo> pins) {
        dock.removeAllViews();
        if (pins.isEmpty()) {
            TextView hint = new TextView(activity);
            hint.setText("hold an app in the drawer to pin it");
            hint.setTextColor(Ui.DIM);
            hint.setTypeface(Ui.mono());
            hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            hint.setPadding(dp(12), dp(14), dp(12), dp(14));
            dock.addView(hint);
            return;
        }
        for (final AppInfo app : pins) {
            ImageView icon = new ImageView(activity);
            Bitmap bitmap = icons.icon(app);
            icon.setImageBitmap(bitmap);
            if (bitmap == null) icon.setBackgroundColor(0x14FFFFFF);
            icon.setContentDescription(app.label);
            int size = dp(54);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.leftMargin = dp(5);
            lp.rightMargin = dp(5);
            icon.setLayoutParams(lp);
            icon.setOnClickListener(v -> host.launch(app));
            icon.setOnLongClickListener(v -> {
                host.longPress(app);
                return true;
            });
            pressable(icon);
            dock.addView(icon);
        }
    }

    private void pressable(final View view) {
        view.setOnTouchListener((v, e) -> {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.88f).scaleY(0.88f).setDuration(80).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            }
            return false;
        });
    }

    private int dp(float value) { return Ui.dp(activity, value); }
}
