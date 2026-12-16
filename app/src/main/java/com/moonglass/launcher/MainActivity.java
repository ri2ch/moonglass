package com.moonglass.launcher;

import com.moonglass.launcher.data.AppInfo;
import com.moonglass.launcher.data.IconProvider;
import com.moonglass.launcher.data.IconStyler;
import com.moonglass.launcher.data.Store;
import com.moonglass.launcher.gestures.HomeLayer;
import com.moonglass.launcher.gestures.RadialController;
import com.moonglass.launcher.gestures.TiltController;
import com.moonglass.launcher.search.AppLauncher;
import com.moonglass.launcher.settings.SettingsSheet;
import com.moonglass.launcher.ui.AppSheet;
import com.moonglass.launcher.ui.BackgroundView;
import com.moonglass.launcher.ui.Dock;
import com.moonglass.launcher.ui.DrawerController;
import com.moonglass.launcher.ui.MoonView;
import com.moonglass.launcher.ui.SheetHost;
import com.moonglass.launcher.ui.Ui;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.os.UserHandle;
import android.provider.MediaStore;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity implements IconProvider, AppLauncher.Host,
        SettingsSheet.Host, AppSheet.Host {

    private Store store;
    private LauncherApps la;
    private PackageManager pm;
    private final List<AppInfo> all = new ArrayList<>();
    private final List<AppInfo> shown = new ArrayList<>();
    private final Map<String, AppInfo> byKey = new HashMap<>();
    private final AtomicBoolean loading = new AtomicBoolean(false);

    private FrameLayout root;
    private BackgroundView bg;
    private MoonView moon;
    private HomeLayer home;
    private LinearLayout clockBox, dock;
    private DrawerController drawer;
    private Dock dockBuilder;
    private AppLauncher launcher;
    private RadialController radial;
    private SheetHost sheets;
    private SettingsSheet settingsSheet;
    private AppSheet appSheet;

    private int insTop, insBottom;
    private TiltController tilt;

    private int dp(float v) { return Ui.dp(this, v); }

    // =========================================================================================
    // lifecycle
    // =========================================================================================

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        launcher = new AppLauncher(this, this);
        la = (LauncherApps) getSystemService(Context.LAUNCHER_APPS_SERVICE);
        pm = getPackageManager();

        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
        if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);

        root = new FrameLayout(this);
        bg = new BackgroundView(this);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        buildHome();
        tilt = new TiltController(this, store, moon, bg);
        buildDrawer();

        FrameLayout sheetLayer = new FrameLayout(this);
        sheetLayer.setVisibility(View.GONE);
        sheetLayer.setBackgroundColor(0xB3000006);
        root.addView(sheetLayer, new FrameLayout.LayoutParams(-1, -1));
        sheets = new SheetHost(this, sheetLayer);
        settingsSheet = new SettingsSheet(this, store, this);
        appSheet = new AppSheet(this, la, pm, store, this, this);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                android.graphics.Insets sb = insets.getInsets(WindowInsets.Type.systemBars());
                insTop = sb.top;
                insBottom = i.bottom;
            } else {
                insTop = insets.getSystemWindowInsetTop();
                insBottom = insets.getSystemWindowInsetBottom();
            }
            applyInsets();
            return insets;
        });
        setContentView(root);
        root.requestApplyInsets();

        applyBackground();
        la.registerCallback(pkgCallback);
        drawer.refilter();
    }

    @Override protected void onResume() {
        super.onResume();
        loadApps();
        moon.setRunning(!drawer.isOpen());
        tilt.refresh();
    }

    @Override protected void onPause() {
        super.onPause();
        moon.setRunning(false);
        tilt.stop();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        try { la.unregisterCallback(pkgCallback); } catch (Throwable ignored) { }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        sheets.hide();
        drawer.close(true);
    }

    @Override public void onBackPressed() {
        if (sheets.isOpen()) sheets.hide();
        else drawer.close(true);
    }

    private final LauncherApps.Callback pkgCallback = new LauncherApps.Callback() {
        @Override public void onPackageRemoved(String p, UserHandle u) { loadApps(); }
        @Override public void onPackageAdded(String p, UserHandle u) { loadApps(); }
        @Override public void onPackageChanged(String p, UserHandle u) { loadApps(); }
        @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { loadApps(); }
        @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { loadApps(); }
    };

    // building the UI
    // =========================================================================================

    private void buildHome() {
        moon = new MoonView(this);
        home = new HomeLayer(this, moon);
        radial = new RadialController(moon, this);

        clockBox = new LinearLayout(this);
        clockBox.setOrientation(LinearLayout.VERTICAL);
        clockBox.setGravity(Gravity.CENTER_HORIZONTAL);

        TextClock clock = new TextClock(this);
        clock.setFormat24Hour("HH:mm");
        clock.setFormat12Hour("h:mm");
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 58);
        clock.setTextColor(Ui.TEXT);
        clock.setTypeface(Ui.thin());
        clock.setGravity(Gravity.CENTER);
        clock.setIncludeFontPadding(false);
        clockBox.addView(clock, new LinearLayout.LayoutParams(-2, -2));

        TextClock date = new TextClock(this);
        date.setFormat24Hour("EEE · d MMM");
        date.setFormat12Hour("EEE · d MMM");
        date.setAllCaps(true);
        date.setLetterSpacing(0.3f);
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        date.setTextColor(0xB38FF5E4);
        date.setTypeface(Ui.mono());
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
        dlp.topMargin = dp(4);
        clockBox.addView(date, dlp);

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(-1, -2);
        clp.gravity = Gravity.TOP;
        home.addView(clockBox, clp);

        dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER);
        dock.setBackground(Ui.glass(this, 34));
        dock.setPadding(dp(10), dp(8), dp(10), dp(8));
        FrameLayout.LayoutParams dlp2 = new FrameLayout.LayoutParams(-2, -2);
        dlp2.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        home.addView(dock, dlp2);

        dockBuilder = new Dock(this, dock, this, new Dock.Host() {
            @Override public void launch(AppInfo app) { MainActivity.this.launch(app); }
            @Override public void longPress(AppInfo app) { showAppSheet(app); }
        });

        home.setNoLongPressView(dock);
        home.setListener(new HomeLayer.Listener() {
            @Override public void onOpenDrawer() { drawer.open(); }
            @Override public void onOpenShade() { openShade(); }
            @Override public void onSettings() { showSettings(); }
            @Override public boolean onRadialStart() { return startRadial(); }
            @Override public void onRadialRelease(int index) {
                moon.endRadial();
                List<AppInfo> pins = pinnedApps();
                if (index >= 0 && index < pins.size()) launch(pins.get(index));
            }
        });
        root.addView(home, new FrameLayout.LayoutParams(-1, -1));
    }

    private void buildDrawer() {
        drawer = new DrawerController(this, store, all, shown, this,
                new DrawerController.Listener() {
            @Override public void onLaunch(AppInfo app) { launch(app); }
            @Override public void onLongPress(AppInfo app) { showAppSheet(app); }
            @Override public void onWebSearch(String query) { webSearch(query); }
            @Override public void onOpenChanged(boolean open) {
                moon.setRunning(!open);
                tilt.setDrawerOpen(open);
            }
        });
        root.addView(drawer.view(), new FrameLayout.LayoutParams(-1, -1));
    }

    private void applyInsets() {
        ((FrameLayout.LayoutParams) clockBox.getLayoutParams()).topMargin = insTop + dp(26);
        ((FrameLayout.LayoutParams) dock.getLayoutParams()).bottomMargin = insBottom + dp(22);
        clockBox.requestLayout();
        dock.requestLayout();
        drawer.view().setPadding(0, insTop, 0, insBottom);
        if (sheets != null) {
            sheets.layer().setPadding(dp(12), 0, dp(12), insBottom + dp(12));
        }
    }

    // =========================================================================================
    // apps
    // =========================================================================================

    private void loadApps() {
        if (!loading.compareAndSet(false, true)) return;
        final int style = store.style();
        final int px = dp(60);
        new Thread(() -> {
            List<AppInfo> list = new ArrayList<>();
            try {
                List<LauncherActivityInfo> infos = la.getActivityList(null, Process.myUserHandle());
                for (LauncherActivityInfo li : infos) {
                    ComponentName cn = li.getComponentName();
                    if (cn.getPackageName().equals(getPackageName())) continue;
                    AppInfo a = new AppInfo();
                    a.pkg = cn.getPackageName();
                    a.cls = cn.getClassName();
                    a.key = cn.flattenToString();
                    CharSequence l = li.getLabel();
                    a.label = l == null ? a.pkg : l.toString();
                    a.lower = a.label.toLowerCase(Locale.getDefault());
                    try {
                        a.raw = IconStyler.raw(li.getIcon(0), px);
                        a.styled = IconStyler.style(a.raw, style);
                    } catch (Throwable t) {
                        a.raw = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
                        a.styled = a.raw;
                    }
                    list.add(a);
                }
            } catch (Throwable ignored) { }
            Collections.sort(list, (x, y) -> {
                int g = x.group() - y.group();
                return g != 0 ? g : x.label.compareToIgnoreCase(y.label);
            });
            runOnUiThread(() -> {
                all.clear();
                all.addAll(list);
                byKey.clear();
                for (AppInfo a : all) byKey.put(a.key, a);
                loading.set(false);
                firstRunPins();
                refilter();
                rebuildDock();
            });
        }).start();
    }

    @Override public void restyleIcons() {
        final int style = store.style();
        new Thread(() -> {
            for (AppInfo a : new ArrayList<>(all)) a.styled = IconStyler.style(a.raw, style);
            runOnUiThread(() -> { drawer.refilter(); rebuildDock(); });
        }).start();
    }

    private String resolvePkg(Intent i) {
        try {
            ResolveInfo ri = pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null && !"android".equals(ri.activityInfo.packageName)) {
                return ri.activityInfo.packageName;
            }
        } catch (Throwable ignored) { }
        return null;
    }

    private void firstRunPins() {
        if (store.initialized() || all.isEmpty()) return;
        List<Intent> probes = new ArrayList<>();
        probes.add(new Intent(Intent.ACTION_DIAL));
        probes.add(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING));
        probes.add(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER));
        probes.add(new Intent(MediaStore.ACTION_IMAGE_CAPTURE));
        List<String> pins = new ArrayList<>();
        for (Intent i : probes) {
            String p = resolvePkg(i);
            if (p == null) continue;
            for (AppInfo a : all) {
                if (a.pkg.equals(p) && !pins.contains(a.key)) { pins.add(a.key); break; }
            }
        }
        store.setPinned(pins);
        store.setInitialized();
    }

    private List<AppInfo> pinnedApps() {
        List<AppInfo> out = new ArrayList<>();
        for (String k : store.pinned()) {
            AppInfo a = byKey.get(k);
            if (a != null && !store.isHidden(k)) out.add(a);
        }
        return out;
    }

    private void refilter() { drawer.refilter(); }

    private void launch(AppInfo app) {
        launcher.launch(app, () -> store.bump(app.key));
    }

    private void webSearch(String query) { launcher.webSearch(query); }

    @Override public void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    // =========================================================================================
    // dock + radial
    // =========================================================================================

    private void rebuildDock() {
        dockBuilder.rebuild(pinnedApps());
    }

    private boolean startRadial() {
        return radial.open(pinnedApps());
    }

    // =========================================================================================
    // drawer
    // =========================================================================================

    private void openShade() {
        try {
            Object sbm = getSystemService("statusbar");
            Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(sbm);
        } catch (Throwable ignored) { }
    }

    // =========================================================================================
    // sheets (long-press menu + settings)
    // =========================================================================================

    private void showAppSheet(AppInfo a) {
        sheets.show(appSheet.build(a));
    }

    @Override public void showSettings() {
        sheets.show(settingsSheet.build());
    }

    // ---- sheet hosts -----------------------------------------------------------------------

    @Override public void afterLaunch() {
        sheets.hide();
        drawer.close(false);
    }

    @Override public List<AppInfo> allApps() { return all; }

    @Override public void onColumnsChanged(int columns) { drawer.setColumns(columns); }

    @Override public void onTiltChanged() {
        tilt.refresh();
    }

    @Override public void onHiddenChanged() { refilter(); rebuildDock(); }

    @Override public void pinnedChanged() { rebuildDock(); }

    @Override public void hiddenChanged() { refilter(); rebuildDock(); }

    @Override public void closeSheet() { sheets.hide(); }

    @Override public void closeDrawer() { drawer.close(false); }

    @Override public Bitmap icon(AppInfo app) { return app.styled; }

    @Override public void applyBackground() {
        boolean wp = store.wallpaper();
        bg.setWallpaperMode(wp);
        if (wp) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        if (Build.VERSION.SDK_INT >= 31) getWindow().setBackgroundBlurRadius(wp ? 80 : 0);
    }
}
