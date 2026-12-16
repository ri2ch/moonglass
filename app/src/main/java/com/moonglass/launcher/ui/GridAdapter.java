package com.moonglass.launcher.ui;

import com.moonglass.launcher.data.AppInfo;
import com.moonglass.launcher.data.IconProvider;

import android.app.Activity;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import static com.moonglass.launcher.ui.SheetUi.dp;

/** Drawer grid adapter. Holds child views in a tag so binds never call findViewById. */
public final class GridAdapter extends BaseAdapter {
    private static final class Holder {
        ImageView icon;
        TextView label;
    }

    private final Activity activity;
    private final List<AppInfo> apps;
    private final IconProvider icons;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable refresh = () -> {
        refreshScheduled = false;
        notifyDataSetChanged();
    };
    private final Runnable onIconReady = this::requestRefresh;
    private boolean refreshScheduled;

    public GridAdapter(Activity activity, List<AppInfo> apps, IconProvider icons) {
        this.activity = activity;
        this.apps = apps;
        this.icons = icons;
    }

    @Override public int getCount() { return apps.size(); }
    @Override public Object getItem(int position) { return apps.get(position); }
    @Override public long getItemId(int position) { return position; }

    @Override public View getView(int position, View convertView, ViewGroup parent) {
        Holder h;
        if (convertView == null) {
            LinearLayout cell = new LinearLayout(activity);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);

            h = new Holder();
            h.icon = new ImageView(activity);
            cell.addView(h.icon, new LinearLayout.LayoutParams(dp(activity, 54), dp(activity, 54)));

            h.label = new TextView(activity);
            h.label.setTextColor(0xE6E9ECF4);
            h.label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            h.label.setTypeface(Ui.light());
            h.label.setSingleLine(true);
            h.label.setEllipsize(TextUtils.TruncateAt.END);
            h.label.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(activity, 6);
            lp.leftMargin = dp(activity, 2);
            lp.rightMargin = dp(activity, 2);
            cell.addView(h.label, lp);

            cell.setTag(h);
            convertView = cell;
        } else {
            h = (Holder) convertView.getTag();
        }

        AppInfo app = apps.get(position);
        Bitmap icon = icons.cachedIcon(app);
        if (icon != null) {
            h.icon.setImageBitmap(icon);
            h.icon.setBackground(null);
        } else {
            h.icon.setImageDrawable(null);
            h.icon.setBackgroundColor(0x14FFFFFF);
            icons.requestIcon(app, onIconReady);
        }
        h.icon.setContentDescription(app.label);
        h.label.setText(app.label);
        return convertView;
    }

    /** Coalesces icon arrivals into one rebind instead of one per decoded icon. */
    private void requestRefresh() {
        if (refreshScheduled) return;
        refreshScheduled = true;
        main.post(refresh);
    }
}
