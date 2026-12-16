package com.moonglass.launcher.ui;

import com.moonglass.launcher.data.AppInfo;
import com.moonglass.launcher.data.IconProvider;
import com.moonglass.launcher.data.Store;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.net.Uri;
import android.os.Process;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Set;

/** Long-press sheet for one app: shortcuts, dock pin, hide, info, uninstall. */
public final class AppSheet {
    public interface Host {
        void pinnedChanged();
        void hiddenChanged();
        void closeSheet();
        void closeDrawer();
        void toast(String message);
    }

    private final Activity activity;
    private final LauncherApps launcherApps;
    private final PackageManager pm;
    private final Store store;
    private final Host host;
    private final IconProvider icons;

    public AppSheet(Activity activity, LauncherApps launcherApps, PackageManager pm,
                    Store store, IconProvider icons, Host host) {
        this.activity = activity;
        this.launcherApps = launcherApps;
        this.pm = pm;
        this.store = store;
        this.icons = icons;
        this.host = host;
    }

    public View build(final AppInfo app) {
        LinearLayout box = SheetUi.panel(activity);
        box.addView(header(app));
        addShortcuts(box, app);

        final List<String> pins = store.pinned();
        final boolean pinned = pins.contains(app.key);
        box.addView(SheetUi.row(activity,
                pinned ? "Remove from dock" : "Pin to dock", null, 2, v -> {
                    List<String> p = store.pinned();
                    if (pinned) {
                        p.remove(app.key);
                    } else if (p.size() >= Store.MAX_PINS) {
                        host.toast("Dock is full (" + Store.MAX_PINS + ")");
                        return;
                    } else {
                        p.add(app.key);
                    }
                    store.setPinned(p);
                    host.pinnedChanged();
                    host.closeSheet();
                }));
        box.addView(SheetUi.row(activity, "Hide", null, 3, v -> {
            Set<String> h = store.hidden();
            h.add(app.key);
            store.setHidden(h);
            List<String> p = store.pinned();
            if (p.remove(app.key)) store.setPinned(p);
            host.hiddenChanged();
            host.closeSheet();
            host.toast("Hidden · restore it in Settings");
        }));
        box.addView(SheetUi.row(activity, "App info", null, 4, v -> {
            try {
                activity.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + app.pkg))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception e) {
                host.toast("Unavailable");
            }
            host.closeSheet();
        }));

        boolean system = false;
        try {
            ApplicationInfo ai = pm.getApplicationInfo(app.pkg, 0);
            system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                    && (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0;
        } catch (Exception ignored) { }
        if (!system) {
            box.addView(SheetUi.row(activity, "Uninstall", null, 5, v -> {
                try {
                    activity.startActivity(new Intent(Intent.ACTION_DELETE,
                            Uri.parse("package:" + app.pkg))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Exception e) {
                    host.toast("Unavailable");
                }
                host.closeSheet();
            }));
        }
        return box;
    }

    private View header(AppInfo app) {
        LinearLayout head = new LinearLayout(activity);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(SheetUi.dp(activity, 18), SheetUi.dp(activity, 12),
                SheetUi.dp(activity, 18), SheetUi.dp(activity, 10));

        ImageView icon = new ImageView(activity);
        icon.setImageBitmap(icons.icon(app));
        head.addView(icon, new LinearLayout.LayoutParams(
                SheetUi.dp(activity, 46), SheetUi.dp(activity, 46)));

        LinearLayout names = new LinearLayout(activity);
        names.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(activity);
        name.setText(app.label);
        name.setTextColor(Ui.TEXT);
        name.setTypeface(Ui.light());
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        name.setSingleLine(true);
        TextView pkg = new TextView(activity);
        pkg.setText(app.pkg);
        pkg.setTextColor(Ui.DIM);
        pkg.setTypeface(Ui.mono());
        pkg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        pkg.setSingleLine(true);
        pkg.setEllipsize(android.text.TextUtils.TruncateAt.END);
        names.addView(name);
        names.addView(pkg);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, -2, 1f);
        nlp.leftMargin = SheetUi.dp(activity, 14);
        head.addView(names, nlp);
        return head;
    }

    private void addShortcuts(LinearLayout box, AppInfo app) {
        try {
            if (!launcherApps.hasShortcutHostPermission()) return;
            LauncherApps.ShortcutQuery query = new LauncherApps.ShortcutQuery()
                    .setPackage(app.pkg)
                    .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
                            | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                            | LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
            List<ShortcutInfo> shortcuts = launcherApps.getShortcuts(query, Process.myUserHandle());
            if (shortcuts == null) return;
            int count = 0;
            for (final ShortcutInfo si : shortcuts) {
                if (!si.isEnabled() || count >= 4) continue;
                CharSequence label = si.getShortLabel();
                if (label == null) continue;
                count++;
                box.addView(SheetUi.row(activity, label.toString(), null, 30 + count, v -> {
                    try {
                        launcherApps.startShortcut(si, null, null);
                    } catch (Throwable t) {
                        host.toast("Shortcut unavailable");
                    }
                    host.closeSheet();
                    host.closeDrawer();
                }));
            }
        } catch (Throwable ignored) { }
    }
}
