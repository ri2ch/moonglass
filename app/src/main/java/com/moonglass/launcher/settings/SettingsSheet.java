package com.moonglass.launcher.settings;

import com.moonglass.launcher.data.AppInfo;
import com.moonglass.launcher.data.CrashLog;
import com.moonglass.launcher.data.Store;
import com.moonglass.launcher.reactor.ReactorConfig;
import com.moonglass.launcher.ui.SheetUi;
import com.moonglass.launcher.ui.Ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** The launcher settings sheet: look, layout toggles, hidden apps and system shortcuts. */
public final class SettingsSheet {
    public interface Host {
        List<AppInfo> allApps();
        void showSettings();
        void restyleIcons();
        void applyBackground();
        void onColumnsChanged(int columns);
        void onTiltChanged();
        void onHiddenChanged();
        void onReactorChanged();
        void openPrivacy();
        void openCrash();
        void closeSheet();
        void toast(String message);
    }

    private static final String[] STYLE_NAMES = {"original", "moonstone", "orb"};

    private final Activity activity;
    private final Store store;
    private final Host host;

    public SettingsSheet(Activity activity, Store store, Host host) {
        this.activity = activity;
        this.store = store;
        this.host = host;
    }

    public View build() {
        LinearLayout box = SheetUi.panel(activity);
        box.setPadding(0, SheetUi.dp(activity, 10), 0, SheetUi.dp(activity, 10));
        box.addView(SheetUi.title(activity, "M O O N G L A S S"));

        box.addView(SheetUi.row(activity, "Icon style", STYLE_NAMES[store.style()], 11, v -> {
            store.setStyle((store.style() + 1) % 3);
            host.restyleIcons();
            host.showSettings();
        }));
        box.addView(SheetUi.row(activity, "Grid columns", String.valueOf(store.columns()), 12, v -> {
            store.setColumns(store.columns() == 4 ? 5 : 4);
            host.onColumnsChanged(store.columns());
            host.showSettings();
        }));
        box.addView(SheetUi.row(activity, "Background",
                store.wallpaper() ? "wallpaper" : "void", 13, v -> {
            store.setWallpaper(!store.wallpaper());
            host.applyBackground();
            host.showSettings();
        }));
        box.addView(SheetUi.row(activity, "Reactor",
                store.reactor() ? "on" : "off", 21, v -> {
            store.setReactor(!store.reactor());
            host.onReactorChanged();
            host.showSettings();
        }));
        box.addView(SheetUi.row(activity, "Reactor quality",
                ReactorConfig.normalize(store.reactorQuality()), 22, v -> {
            store.setReactorQuality(ReactorConfig.next(store.reactorQuality()));
            host.onReactorChanged();
            host.showSettings();
        }));
        box.addView(SheetUi.row(activity, "Classic moon",
                store.classicMoon() ? "on" : "off", 23, v -> {
            store.setClassicMoon(!store.classicMoon());
            host.onReactorChanged();
            host.showSettings();
        }));
        box.addView(SheetUi.row(activity, "Tilt parallax", store.tilt() ? "on" : "off", 14, v -> {
            store.setTilt(!store.tilt());
            host.onTiltChanged();
            host.showSettings();
        }));
        box.addView(SheetUi.row(activity, "Keyboard on open",
                store.keyboard() ? "on" : "off", 15, v -> {
            store.setKeyboard(!store.keyboard());
            host.showSettings();
        }));
        box.addView(SheetUi.row(activity, "Hidden apps",
                String.valueOf(store.hidden().size()), 16, v -> showHiddenDialog()));
        box.addView(SheetUi.row(activity, "Wallpaper", null, 17, v -> {
            try {
                activity.startActivity(Intent.createChooser(
                        new Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper"));
            } catch (Exception e) {
                host.toast("Unavailable");
            }
            host.closeSheet();
        }));
        box.addView(SheetUi.row(activity, "Default launcher",
                isDefaultHome() ? "active" : "set", 18, v -> {
            try {
                activity.startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
            } catch (Exception e) {
                try {
                    activity.startActivity(new Intent(Intent.ACTION_MAIN)
                            .addCategory(Intent.CATEGORY_HOME));
                } catch (Exception e2) {
                    host.toast("Unavailable");
                }
            }
            host.closeSheet();
        }));
        box.addView(SheetUi.row(activity, "Privacy", "audit", 19,
                v -> host.openPrivacy()));
        box.addView(SheetUi.row(activity, "Last crash",
                CrashLog.has(activity) ? "saved" : "none", 20, v -> host.openCrash()));

        ScrollView scroll = new ScrollView(activity);
        scroll.setBackground(null);
        scroll.addView(box);
        FrameLayout wrap = new FrameLayout(activity);
        wrap.addView(scroll);
        return wrap;
    }

    private void showHiddenDialog() {
        final List<AppInfo> hidden = new ArrayList<>();
        Set<String> keys = store.hidden();
        for (AppInfo a : host.allApps()) if (keys.contains(a.key)) hidden.add(a);
        if (hidden.isEmpty()) {
            host.toast("No hidden apps");
            return;
        }
        String[] labels = new String[hidden.size()];
        final boolean[] checked = new boolean[hidden.size()];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = hidden.get(i).label;
            checked[i] = true;
        }
        new AlertDialog.Builder(activity, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Untick to restore")
                .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("Done", (d, w) -> {
                    Set<String> s = store.hidden();
                    for (int i = 0; i < checked.length; i++) if (!checked[i]) s.remove(hidden.get(i).key);
                    store.setHidden(s);
                    host.onHiddenChanged();
                    host.showSettings();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private boolean isDefaultHome() {
        try {
            ResolveInfo ri = activity.getPackageManager().resolveActivity(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                    PackageManager.MATCH_DEFAULT_ONLY);
            return ri != null && activity.getPackageName().equals(ri.activityInfo.packageName);
        } catch (Throwable t) {
            return false;
        }
    }
}
