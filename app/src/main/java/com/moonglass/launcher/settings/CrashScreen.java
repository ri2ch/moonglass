package com.moonglass.launcher.settings;

import com.moonglass.launcher.data.CrashLog;
import com.moonglass.launcher.reactor.ReactorLog;
import com.moonglass.launcher.ui.SheetUi;
import com.moonglass.launcher.ui.Ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Shows the saved stack trace from the last uncaught crash, with copy and clear actions. */
public final class CrashScreen {
    public interface Host {
        void backToSettings();
        void openCrash();
        void toast(String message);
    }

    private final Activity activity;
    private final Host host;

    public CrashScreen(Activity activity, Host host) {
        this.activity = activity;
        this.host = host;
    }

    public View build() {
        String trace = CrashLog.read(activity);

        LinearLayout box = SheetUi.panel(activity);
        box.setPadding(0, SheetUi.dp(activity, 10), 0, SheetUi.dp(activity, 12));

        TextView back = new TextView(activity);
        back.setText("‹ settings");
        back.setTextColor(Ui.DIM);
        back.setTypeface(Ui.mono());
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        back.setPadding(SheetUi.dp(activity, 18), SheetUi.dp(activity, 10),
                SheetUi.dp(activity, 18), 0);
        back.setOnClickListener(v -> host.backToSettings());
        box.addView(back);
        box.addView(SheetUi.title(activity, "L A S T  C R A S H"));

        TextView body = new TextView(activity);
        body.setText(trace.isEmpty() ? "no crash recorded." : trace);
        body.setTextColor(trace.isEmpty() ? Ui.DIM : Ui.TEXT);
        body.setTypeface(Ui.mono());
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        body.setTextIsSelectable(true);
        body.setPadding(SheetUi.dp(activity, 18), SheetUi.dp(activity, 4),
                SheetUi.dp(activity, 18), SheetUi.dp(activity, 8));
        box.addView(body);

        if (!trace.isEmpty()) {
            LinearLayout actions = new LinearLayout(activity);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setPadding(SheetUi.dp(activity, 18), SheetUi.dp(activity, 4),
                    SheetUi.dp(activity, 18), SheetUi.dp(activity, 4));
            actions.addView(action("copy", v -> {
                copy(trace, "Moonglass last crash");
                host.toast("crash trace copied");
            }));
            actions.addView(action("clear", v -> confirmClear()));
            box.addView(actions);
        }

        box.addView(SheetUi.title(activity, "R E A C T O R"));
        final String reactorReport = ReactorLog.report();
        TextView reactorBody = new TextView(activity);
        reactorBody.setText(reactorReport);
        reactorBody.setTextColor(Ui.TEXT);
        reactorBody.setTypeface(Ui.mono());
        reactorBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        reactorBody.setTextIsSelectable(true);
        reactorBody.setPadding(SheetUi.dp(activity, 18), SheetUi.dp(activity, 4),
                SheetUi.dp(activity, 18), SheetUi.dp(activity, 8));
        box.addView(reactorBody);

        LinearLayout reactorActions = new LinearLayout(activity);
        reactorActions.setOrientation(LinearLayout.HORIZONTAL);
        reactorActions.setPadding(SheetUi.dp(activity, 18), SheetUi.dp(activity, 4),
                SheetUi.dp(activity, 18), SheetUi.dp(activity, 4));
        reactorActions.addView(action("copy reactor", v -> {
            copy(reactorReport, "Moonglass reactor log");
            host.toast("reactor log copied");
        }));
        box.addView(reactorActions);

        ScrollView scroll = new ScrollView(activity);
        scroll.setBackground(null);
        scroll.addView(box);
        FrameLayout wrap = new FrameLayout(activity);
        wrap.addView(scroll);
        return wrap;
    }

    private TextView action(String label, View.OnClickListener click) {
        TextView t = new TextView(activity);
        t.setText(label);
        t.setTextColor(Ui.ACCENT);
        t.setTypeface(Typeface.create("monospace", Typeface.NORMAL));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        t.setPadding(0, SheetUi.dp(activity, 10), SheetUi.dp(activity, 28), SheetUi.dp(activity, 10));
        t.setOnClickListener(click);
        return t;
    }

    private void copy(String text, String label) {
        ClipboardManager clipboard =
                (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text));
        }
    }

    private void confirmClear() {
        new AlertDialog.Builder(activity, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("clear last crash")
                .setMessage("The saved stack trace will be deleted. Nothing was uploaded.")
                .setNegativeButton("cancel", null)
                .setPositiveButton("clear", (d, w) -> {
                    CrashLog.clear(activity);
                    host.openCrash();
                })
                .show();
    }
}
