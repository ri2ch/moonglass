package com.moonglass.launcher.settings;

import com.moonglass.launcher.data.CrashLog;
import com.moonglass.launcher.data.LaunchStore;
import com.moonglass.launcher.ui.SheetUi;
import com.moonglass.launcher.ui.Ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Live privacy audit. Permissions are read from the installed manifest and checked against
 * the runtime grant state; the data list names every local store and offers local erasure.
 */
public final class PrivacyScreen {
    public interface Host {
        void backToSettings();
        void toast(String message);
        void clearReactorStorage();
    }

    private final Activity activity;
    private final LaunchStore launches;
    private final Host host;

    public PrivacyScreen(Activity activity, LaunchStore launches, Host host) {
        this.activity = activity;
        this.launches = launches;
        this.host = host;
    }

    public View build() {
        LinearLayout box = SheetUi.panel(activity);
        box.setPadding(0, SheetUi.dp(activity, 10), 0, SheetUi.dp(activity, 12));

        box.addView(backRow());
        box.addView(SheetUi.title(activity, "P R I V A C Y"));

        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(SheetUi.dp(activity, 18), 0, SheetUi.dp(activity, 18), 0);
        box.addView(body);

        body.addView(section("network"));
        body.addView(line(internetStatement()));
        body.addView(line("no analytics, no trackers, no crash uploads."));

        body.addView(section("manifest permissions"));
        String[] declared = declaredPermissions();
        if (declared.length == 0) {
            body.addView(line("none declared."));
        } else {
            for (String permission : declared) {
                body.addView(line(permission + "\n" + status(permission)));
            }
        }

        body.addView(section("local data"));
        body.addView(line("shared preferences · moonglass\npins, hidden apps, look settings"));
        body.addView(line("sqlite · " + activity.getDatabasePath("learning.db").getName()
                + "\nlaunch counts and session rows"));
        body.addView(line("files · last-crash.txt\nmost recent uncaught stack trace"));
        body.addView(line("assets · reactor/index.html\nbundled three.js, runs offline"));
        body.addView(line("memory · reactor log\nlast 30 page messages, cleared on reload"));
        body.addView(line("webview storage · reactor saves\nlocal counters and agent state"));

        body.addView(section("erase"));
        body.addView(line("removes launch counts, session rows, the last crash trace and reactor\n"
                + "web storage. pins, hidden apps and look settings stay."));
        TextView erase = new TextView(activity);
        erase.setText("erase my data");
        erase.setTextColor(Ui.AMBER);
        erase.setTypeface(Ui.mono());
        erase.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        erase.setPadding(0, SheetUi.dp(activity, 14), 0, SheetUi.dp(activity, 6));
        erase.setOnClickListener(v -> confirmErase());
        body.addView(erase);

        ScrollView scroll = new ScrollView(activity);
        scroll.setBackground(null);
        scroll.addView(box);
        FrameLayout wrap = new FrameLayout(activity);
        wrap.addView(scroll);
        return wrap;
    }

    private View backRow() {
        TextView back = new TextView(activity);
        back.setText("‹ settings");
        back.setTextColor(Ui.DIM);
        back.setTypeface(Ui.mono());
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        back.setPadding(SheetUi.dp(activity, 18), SheetUi.dp(activity, 10),
                SheetUi.dp(activity, 18), 0);
        back.setOnClickListener(v -> host.backToSettings());
        return back;
    }

    private TextView section(String text) {
        TextView t = new TextView(activity);
        t.setText(text.toUpperCase());
        t.setTextColor(Ui.ACCENT);
        t.setTypeface(Ui.mono());
        t.setLetterSpacing(0.18f);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        t.setPadding(0, SheetUi.dp(activity, 18), 0, SheetUi.dp(activity, 4));
        return t;
    }

    private TextView line(String text) {
        TextView t = new TextView(activity);
        t.setText(text);
        t.setTextColor(Ui.TEXT);
        t.setTypeface(Typeface.create("monospace", Typeface.NORMAL));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        t.setLineSpacing(SheetUi.dp(activity, 2), 1f);
        t.setGravity(Gravity.START);
        t.setPadding(0, SheetUi.dp(activity, 4), 0, SheetUi.dp(activity, 4));
        return t;
    }

    private String internetStatement() {
        for (String permission : declaredPermissions()) {
            if ("android.permission.INTERNET".equals(permission)) {
                return "internet: declared (unexpected — report this build).";
            }
        }
        return "internet: not declared.\nthis launcher cannot make network requests.";
    }

    private String[] declaredPermissions() {
        try {
            PackageInfo info = activity.getPackageManager().getPackageInfo(
                    activity.getPackageName(), PackageManager.GET_PERMISSIONS);
            return info.requestedPermissions == null ? new String[0] : info.requestedPermissions;
        } catch (Throwable t) {
            return new String[0];
        }
    }

    private String status(String permission) {
        try {
            boolean granted = activity.checkSelfPermission(permission)
                    == PackageManager.PERMISSION_GRANTED;
            return granted ? "granted" : "not granted";
        } catch (Throwable t) {
            return "state unavailable";
        }
    }

    private void confirmErase() {
        new AlertDialog.Builder(activity, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("erase my data")
                .setMessage("Local launch counts, session rows, the last crash trace and "
                        + "reactor web storage will be deleted. Pins, hidden apps and look "
                        + "settings are kept.")
                .setNegativeButton("cancel", null)
                .setPositiveButton("erase", (d, w) -> {
                    launches.clear();
                    CrashLog.clear(activity);
                    host.clearReactorStorage();
                    host.toast("local data erased");
                })
                .show();
    }
}
