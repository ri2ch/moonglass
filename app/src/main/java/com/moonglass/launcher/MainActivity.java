package com.moonglass.launcher;

import com.moonglass.launcher.data.AppInfo;
import com.moonglass.launcher.data.IconStyler;
import com.moonglass.launcher.data.Store;
import com.moonglass.launcher.gestures.HomeLayer;
import com.moonglass.launcher.gestures.PullDownLayout;
import com.moonglass.launcher.ui.BackgroundView;
import com.moonglass.launcher.ui.GlyphRail;
import com.moonglass.launcher.ui.MoonView;
import com.moonglass.launcher.ui.RuneDrawable;
import com.moonglass.launcher.ui.Ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ShortcutInfo;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.os.UserHandle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity implements SensorEventListener {

    private Store store;
    private LauncherApps la;
    private PackageManager pm;
    private final List<AppInfo> all = new ArrayList<>();
    private final List<AppInfo> shown = new ArrayList<>();
    private final Map<String, AppInfo> byKey = new HashMap<>();
    private final int[] letterFirst = new int[27];
    private final AtomicBoolean loading = new AtomicBoolean(false);

    private FrameLayout root;
    private BackgroundView bg;
    private MoonView moon;
    private HomeLayer home;
    private LinearLayout clockBox, dock;
    private PullDownLayout drawer;
    private GridView grid;
    private EditText search;
    private TextView webRow, bubble;
    private GlyphRail rail;
    private GridAdapter adapter;
    private FrameLayout sheetLayer;

    private boolean drawerOpen, sheetOpen;
    private int insTop, insBottom;
    private SensorManager sm;
    private Sensor accel;
    private float tiltX, tiltY;

    private int dp(float v) { return Ui.dp(this, v); }

    // =========================================================================================
    // lifecycle
    // =========================================================================================

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        la = (LauncherApps) getSystemService(Context.LAUNCHER_APPS_SERVICE);
        pm = getPackageManager();
        sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        accel = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);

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
        buildDrawer();

        sheetLayer = new FrameLayout(this);
        sheetLayer.setVisibility(View.GONE);
        sheetLayer.setBackgroundColor(0xB3000006);
        sheetLayer.setOnClickListener(v -> hideSheet());
        root.addView(sheetLayer, new FrameLayout.LayoutParams(-1, -1));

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
        adapter.notifyDataSetChanged();
    }

    @Override protected void onResume() {
        super.onResume();
        loadApps();
        moon.setRunning(!drawerOpen);
        if (store.tilt() && accel != null) sm.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI);
    }

    @Override protected void onPause() {
        super.onPause();
        moon.setRunning(false);
        if (sm != null) sm.unregisterListener(this);
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        try { la.unregisterCallback(pkgCallback); } catch (Throwable ignored) { }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (sheetOpen) hideSheet();
        if (drawerOpen) closeDrawer(true);
    }

    @Override public void onBackPressed() {
        if (sheetOpen) hideSheet();
        else if (drawerOpen) closeDrawer(true);
    }

    private final LauncherApps.Callback pkgCallback = new LauncherApps.Callback() {
        @Override public void onPackageRemoved(String p, UserHandle u) { loadApps(); }
        @Override public void onPackageAdded(String p, UserHandle u) { loadApps(); }
        @Override public void onPackageChanged(String p, UserHandle u) { loadApps(); }
        @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { loadApps(); }
        @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { loadApps(); }
    };

    // sensors -> parallax
    @Override public void onSensorChanged(SensorEvent e) {
        float targetX = Math.max(-1f, Math.min(1f, -e.values[0] / 5f));
        float targetY = Math.max(-1f, Math.min(1f, (7.5f - e.values[1]) / 4f));
        tiltX += (targetX - tiltX) * 0.12f;
        tiltY += (targetY - tiltY) * 0.12f;
        moon.setTilt(tiltX, tiltY);
        if (!drawerOpen) bg.setTilt(tiltX, tiltY);
    }

    @Override public void onAccuracyChanged(Sensor s, int a) { }

    // =========================================================================================
    // building the UI
    // =========================================================================================

    private void buildHome() {
        moon = new MoonView(this);
        home = new HomeLayer(this, moon);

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

        home.setNoLongPressView(dock);
        home.setListener(new HomeLayer.Listener() {
            @Override public void onOpenDrawer() { openDrawer(); }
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
        drawer = new PullDownLayout(this);
        drawer.setBackgroundColor(0xF2060710);
        drawer.setVisibility(View.GONE);
        drawer.setClickable(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        // handle
        FrameLayout handleBox = new FrameLayout(this);
        View pill = new View(this);
        GradientDrawable pg = new GradientDrawable();
        pg.setColor(0x55FFFFFF);
        pg.setCornerRadius(dp(3));
        pill.setBackground(pg);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(dp(38), dp(4));
        plp.gravity = Gravity.CENTER;
        handleBox.addView(pill, plp);
        col.addView(handleBox, new LinearLayout.LayoutParams(-1, dp(26)));

        // search
        search = new EditText(this);
        search.setHint("search the index");
        search.setHintTextColor(0x80C9CCD6);
        search.setTextColor(Ui.TEXT);
        search.setTypeface(Ui.mono());
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_GO);
        search.setBackground(Ui.glass(this, 28));
        search.setPadding(dp(52), dp(13), dp(20), dp(13));
        FrameLayout searchBox = new FrameLayout(this);
        searchBox.addView(search, new FrameLayout.LayoutParams(-1, -2));
        ImageView rune = new ImageView(this);
        rune.setImageDrawable(new RuneDrawable(7, Ui.ACCENT, dp(22)));
        FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(dp(24), dp(24));
        rlp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        rlp.leftMargin = dp(18);
        searchBox.addView(rune, rlp);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.leftMargin = dp(16);
        slp.rightMargin = dp(16);
        col.addView(searchBox, slp);

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            public void onTextChanged(CharSequence s, int a, int c, int d) { }
            public void afterTextChanged(Editable e) { refilter(); }
        });
        search.setOnEditorActionListener((v, id, ev) -> {
            String q = search.getText().toString().trim();
            if (!shown.isEmpty()) launch(shown.get(0));
            else if (!q.isEmpty()) webSearch(q);
            return true;
        });

        webRow = new TextView(this);
        webRow.setTextColor(Ui.ACCENT);
        webRow.setTypeface(Ui.mono());
        webRow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        webRow.setSingleLine(true);
        webRow.setEllipsize(TextUtils.TruncateAt.END);
        webRow.setPadding(dp(32), dp(14), dp(32), dp(6));
        webRow.setVisibility(View.GONE);
        webRow.setOnClickListener(v -> webSearch(search.getText().toString().trim()));
        col.addView(webRow, new LinearLayout.LayoutParams(-1, -2));

        // grid + rail
        FrameLayout gridBox = new FrameLayout(this);
        grid = new GridView(this);
        grid.setNumColumns(store.columns());
        grid.setVerticalSpacing(dp(18));
        grid.setSelector(new ColorDrawable(Color.TRANSPARENT));
        grid.setVerticalScrollBarEnabled(false);
        grid.setClipToPadding(false);
        grid.setPadding(dp(12), dp(18), dp(50), dp(24));
        adapter = new GridAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, pos, id) -> { if (pos < shown.size()) launch(shown.get(pos)); });
        grid.setOnItemLongClickListener((p, v, pos, id) -> {
            if (pos < shown.size()) showAppSheet(shown.get(pos));
            return true;
        });
        gridBox.addView(grid, new FrameLayout.LayoutParams(-1, -1));

        rail = new GlyphRail(this);
        rail.setListener((letter, active) -> {
            if (!active) { bubble.setVisibility(View.GONE); return; }
            int pos = -1;
            for (int i = letter; i < 27 && pos < 0; i++) pos = letterFirst[i];
            for (int i = letter - 1; i >= 0 && pos < 0; i--) pos = letterFirst[i];
            if (pos >= 0) grid.setSelection(pos);
            bubble.setText(String.valueOf(GlyphRail.LETTERS.charAt(letter)));
            bubble.setVisibility(View.VISIBLE);
        });
        FrameLayout.LayoutParams rl = new FrameLayout.LayoutParams(dp(56), -1);
        rl.gravity = Gravity.END;
        rl.topMargin = dp(10);
        rl.bottomMargin = dp(10);
        gridBox.addView(rail, rl);

        bubble = new TextView(this);
        bubble.setTextColor(Ui.ACCENT);
        bubble.setTypeface(Ui.thin());
        bubble.setTextSize(TypedValue.COMPLEX_UNIT_SP, 64);
        bubble.setGravity(Gravity.CENTER);
        bubble.setBackground(Ui.glass(this, 40));
        bubble.setVisibility(View.GONE);
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(dp(96), dp(96));
        bl.gravity = Gravity.CENTER;
        gridBox.addView(bubble, bl);

        col.addView(gridBox, new LinearLayout.LayoutParams(-1, 0, 1f));
        drawer.addView(col, new FrameLayout.LayoutParams(-1, -1));
        drawer.setScrollTarget(grid);
        drawer.setCallback(() -> closeDrawer(true));
        root.addView(drawer, new FrameLayout.LayoutParams(-1, -1));
    }

    private void applyInsets() {
        ((FrameLayout.LayoutParams) clockBox.getLayoutParams()).topMargin = insTop + dp(26);
        ((FrameLayout.LayoutParams) dock.getLayoutParams()).bottomMargin = insBottom + dp(22);
        clockBox.requestLayout();
        dock.requestLayout();
        drawer.setPadding(0, insTop, 0, insBottom);
        if (sheetLayer != null) sheetLayer.setPadding(dp(12), 0, dp(12), insBottom + dp(12));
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

    private void restyleIcons() {
        final int style = store.style();
        new Thread(() -> {
            for (AppInfo a : new ArrayList<>(all)) a.styled = IconStyler.style(a.raw, style);
            runOnUiThread(() -> { adapter.notifyDataSetChanged(); rebuildDock(); });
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

    private void refilter() {
        if (search == null) return;
        final String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        shown.clear();
        for (AppInfo a : all) {
            if (store.isHidden(a.key)) continue;
            if (q.isEmpty() || a.lower.contains(q)) shown.add(a);
        }
        if (!q.isEmpty()) {
            Collections.sort(shown, new Comparator<AppInfo>() {
                @Override public int compare(AppInfo x, AppInfo y) {
                    boolean px = x.lower.startsWith(q), py = y.lower.startsWith(q);
                    if (px != py) return px ? -1 : 1;
                    int c = store.launches(y.key) - store.launches(x.key);
                    return c != 0 ? c : x.label.compareToIgnoreCase(y.label);
                }
            });
        }
        adapter.notifyDataSetChanged();
        rail.setVisibility(q.isEmpty() ? View.VISIBLE : View.INVISIBLE);
        webRow.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
        webRow.setText("› search the web for \"" + search.getText().toString().trim() + "\"");

        for (int i = 0; i < 27; i++) letterFirst[i] = -1;
        for (int i = 0; i < shown.size(); i++) {
            int g = shown.get(i).group();
            if (letterFirst[g] < 0) letterFirst[g] = i;
        }
        boolean[] has = new boolean[27];
        for (int i = 0; i < 27; i++) has[i] = letterFirst[i] >= 0;
        rail.setAvailable(has);
    }

    private void launch(AppInfo a) {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(a.component())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            startActivity(i);
            store.bump(a.key);
        } catch (Exception e) {
            toast("Can't open " + a.label);
        }
        if (sheetOpen) hideSheet();
        if (drawerOpen) closeDrawer(false);
    }

    private void webSearch(String q) {
        if (q.isEmpty()) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=" + Uri.encode(q))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            toast("No browser found");
        }
        if (drawerOpen) closeDrawer(false);
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    // =========================================================================================
    // dock + radial
    // =========================================================================================

    private void rebuildDock() {
        dock.removeAllViews();
        List<AppInfo> pins = pinnedApps();
        if (pins.isEmpty()) {
            TextView t = new TextView(this);
            t.setText("hold an app in the drawer to pin it");
            t.setTextColor(Ui.DIM);
            t.setTypeface(Ui.mono());
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            t.setPadding(dp(12), dp(14), dp(12), dp(14));
            dock.addView(t);
            return;
        }
        for (final AppInfo a : pins) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(a.styled);
            iv.setContentDescription(a.label);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(54), dp(54));
            lp.leftMargin = dp(5);
            lp.rightMargin = dp(5);
            iv.setLayoutParams(lp);
            iv.setOnClickListener(v -> launch(a));
            iv.setOnLongClickListener(v -> { showAppSheet(a); return true; });
            pressable(iv);
            dock.addView(iv);
        }
    }

    private void pressable(final View v) {
        v.setOnTouchListener((view, e) -> {
            int act = e.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) view.animate().scaleX(0.88f).scaleY(0.88f).setDuration(80).start();
            else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL)
                view.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            return false;
        });
    }

    private boolean startRadial() {
        List<AppInfo> pins = pinnedApps();
        if (pins.isEmpty()) return false;
        List<Bitmap> icons = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (AppInfo a : pins) { icons.add(a.styled); names.add(a.label); }
        moon.beginRadial(icons, names);
        return true;
    }

    // =========================================================================================
    // drawer
    // =========================================================================================

    private void openDrawer() {
        if (drawerOpen) return;
        drawerOpen = true;
        moon.setRunning(false);
        drawer.animate().cancel();
        drawer.setVisibility(View.VISIBLE);
        drawer.setAlpha(0f);
        drawer.setTranslationY(dp(90));
        drawer.animate().translationY(0f).alpha(1f).setDuration(260)
                .setInterpolator(new DecelerateInterpolator(1.6f)).start();
        grid.setSelection(0);
        if (store.keyboard()) {
            search.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(search, 0);
        }
    }

    private void closeDrawer(boolean animate) {
        if (!drawerOpen) return;
        drawerOpen = false;
        hideKeyboard();
        search.setText("");
        search.clearFocus();
        moon.setRunning(true);
        drawer.animate().cancel();
        if (animate) {
            drawer.animate().translationY(drawer.getHeight() * 0.35f).alpha(0f).setDuration(200)
                    .setInterpolator(new AccelerateInterpolator())
                    .withEndAction(() -> { drawer.setVisibility(View.GONE); drawer.setTranslationY(0f); })
                    .start();
        } else {
            drawer.setVisibility(View.GONE);
            drawer.setTranslationY(0f);
        }
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    private class GridAdapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int p) { return shown.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override public View getView(int p, View v, ViewGroup parent) {
            if (v == null) {
                LinearLayout cell = new LinearLayout(MainActivity.this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                ImageView iv = new ImageView(MainActivity.this);
                iv.setId(1);
                cell.addView(iv, new LinearLayout.LayoutParams(dp(54), dp(54)));
                TextView tv = new TextView(MainActivity.this);
                tv.setId(2);
                tv.setTextColor(0xE6E9ECF4);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                tv.setTypeface(Ui.light());
                tv.setSingleLine(true);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
                tp.topMargin = dp(6);
                tp.leftMargin = dp(2);
                tp.rightMargin = dp(2);
                cell.addView(tv, tp);
                v = cell;
            }
            AppInfo a = shown.get(p);
            ((ImageView) v.findViewById(1)).setImageBitmap(a.styled);
            ((TextView) v.findViewById(2)).setText(a.label);
            return v;
        }
    }

    private void openShade() {
        try {
            Object sbm = getSystemService("statusbar");
            Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(sbm);
        } catch (Throwable ignored) { }
    }

    // =========================================================================================
    // sheets (long-press menu + settings)
    // =========================================================================================

    private void showSheet(View content, boolean animate) {
        sheetLayer.removeAllViews();
        sheetLayer.setVisibility(View.VISIBLE);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2);
        lp.gravity = Gravity.BOTTOM;
        content.setClickable(true);
        sheetLayer.addView(content, lp);
        if (animate && !sheetOpen) {
            sheetLayer.setAlpha(0f);
            content.setTranslationY(dp(50));
            sheetLayer.animate().alpha(1f).setDuration(160).start();
            content.animate().translationY(0f).setDuration(220).setInterpolator(new DecelerateInterpolator(1.5f)).start();
        } else {
            sheetLayer.setAlpha(1f);
        }
        sheetOpen = true;
    }

    private void hideSheet() {
        if (!sheetOpen) return;
        sheetOpen = false;
        sheetLayer.animate().cancel();
        sheetLayer.animate().alpha(0f).setDuration(140)
                .withEndAction(() -> { sheetLayer.setVisibility(View.GONE); sheetLayer.removeAllViews(); }).start();
    }

    private View sheetRow(String label, String value, int runeSeed, View.OnClickListener click) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(18), dp(14), dp(18), dp(14));
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30FFFFFF), null, null));
        ImageView ic = new ImageView(this);
        ic.setImageDrawable(new RuneDrawable(runeSeed, Ui.ACCENT, dp(22)));
        r.addView(ic, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(Ui.TEXT);
        t.setTypeface(Ui.light());
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
        tlp.leftMargin = dp(16);
        r.addView(t, tlp);
        if (value != null) {
            TextView vv = new TextView(this);
            vv.setText(value);
            vv.setTextColor(Ui.ACCENT);
            vv.setTypeface(Ui.mono());
            vv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            r.addView(vv, new LinearLayout.LayoutParams(-2, -2));
        }
        r.setOnClickListener(click);
        return r;
    }

    private void showAppSheet(final AppInfo a) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Ui.panel(this, 30));
        box.setPadding(0, dp(8), 0, dp(8));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(18), dp(12), dp(18), dp(10));
        ImageView icon = new ImageView(this);
        icon.setImageBitmap(a.styled);
        head.addView(icon, new LinearLayout.LayoutParams(dp(46), dp(46)));
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        TextView n1 = new TextView(this);
        n1.setText(a.label);
        n1.setTextColor(Ui.TEXT);
        n1.setTypeface(Ui.light());
        n1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        n1.setSingleLine(true);
        TextView n2 = new TextView(this);
        n2.setText(a.pkg);
        n2.setTextColor(Ui.DIM);
        n2.setTypeface(Ui.mono());
        n2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        n2.setSingleLine(true);
        n2.setEllipsize(TextUtils.TruncateAt.END);
        names.addView(n1);
        names.addView(n2);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, -2, 1f);
        nlp.leftMargin = dp(14);
        head.addView(names, nlp);
        box.addView(head);

        // app shortcuts (only available when we are the default launcher)
        try {
            if (la.hasShortcutHostPermission()) {
                LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery()
                        .setPackage(a.pkg)
                        .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
                                | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                                | LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
                List<ShortcutInfo> list = la.getShortcuts(q, Process.myUserHandle());
                int shownCount = 0;
                if (list != null) {
                    for (final ShortcutInfo si : list) {
                        if (!si.isEnabled() || shownCount >= 4) continue;
                        CharSequence lab = si.getShortLabel();
                        if (lab == null) continue;
                        shownCount++;
                        box.addView(sheetRow(lab.toString(), null, 30 + shownCount, v -> {
                            try { la.startShortcut(si, null, null); } catch (Throwable t) { toast("Shortcut unavailable"); }
                            hideSheet();
                            if (drawerOpen) closeDrawer(false);
                        }));
                    }
                }
            }
        } catch (Throwable ignored) { }

        final List<String> pins = store.pinned();
        final boolean pinned = pins.contains(a.key);
        box.addView(sheetRow(pinned ? "Remove from dock" : "Pin to dock", null, 2, v -> {
            List<String> p = store.pinned();
            if (pinned) p.remove(a.key);
            else if (p.size() >= Store.MAX_PINS) { toast("Dock is full (" + Store.MAX_PINS + ")"); return; }
            else p.add(a.key);
            store.setPinned(p);
            rebuildDock();
            hideSheet();
        }));
        box.addView(sheetRow("Hide", null, 3, v -> {
            Set<String> h = store.hidden();
            h.add(a.key);
            store.setHidden(h);
            List<String> p = store.pinned();
            if (p.remove(a.key)) store.setPinned(p);
            refilter();
            rebuildDock();
            hideSheet();
            toast("Hidden · restore it in Settings");
        }));
        box.addView(sheetRow("App info", null, 4, v -> {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + a.pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception e) { toast("Unavailable"); }
            hideSheet();
        }));
        boolean system = false;
        try {
            ApplicationInfo ai = pm.getApplicationInfo(a.pkg, 0);
            system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0 && (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0;
        } catch (Exception ignored) { }
        if (!system) {
            box.addView(sheetRow("Uninstall", null, 5, v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.pkg))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Exception e) { toast("Unavailable"); }
                hideSheet();
            }));
        }
        showSheet(box, true);
    }

    private static final String[] STYLE_NAMES = {"original", "moonstone", "orb"};

    private boolean isDefaultHome() {
        try {
            ResolveInfo ri = pm.resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                    PackageManager.MATCH_DEFAULT_ONLY);
            return ri != null && getPackageName().equals(ri.activityInfo.packageName);
        } catch (Throwable t) { return false; }
    }

    private void showSettings() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Ui.panel(this, 30));
        box.setPadding(0, dp(10), 0, dp(10));

        TextView title = new TextView(this);
        title.setText("M O O N G L A S S");
        title.setTextColor(Ui.ACCENT);
        title.setTypeface(Ui.mono());
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        title.setPadding(dp(18), dp(10), dp(18), dp(8));
        box.addView(title);

        box.addView(sheetRow("Icon style", STYLE_NAMES[store.style()], 11, v -> {
            store.setStyle((store.style() + 1) % 3);
            restyleIcons();
            showSettings();
        }));
        box.addView(sheetRow("Grid columns", String.valueOf(store.columns()), 12, v -> {
            store.setColumns(store.columns() == 4 ? 5 : 4);
            grid.setNumColumns(store.columns());
            showSettings();
        }));
        box.addView(sheetRow("Background", store.wallpaper() ? "wallpaper" : "void", 13, v -> {
            store.setWallpaper(!store.wallpaper());
            applyBackground();
            showSettings();
        }));
        box.addView(sheetRow("Tilt parallax", store.tilt() ? "on" : "off", 14, v -> {
            store.setTilt(!store.tilt());
            if (store.tilt() && accel != null) sm.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI);
            else { sm.unregisterListener(this); moon.setTilt(0, 0); bg.setTilt(0, 0); }
            showSettings();
        }));
        box.addView(sheetRow("Keyboard on open", store.keyboard() ? "on" : "off", 15, v -> {
            store.setKeyboard(!store.keyboard());
            showSettings();
        }));
        int hc = store.hidden().size();
        box.addView(sheetRow("Hidden apps", String.valueOf(hc), 16, v -> showHiddenDialog()));
        box.addView(sheetRow("Wallpaper", null, 17, v -> {
            try { startActivity(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")); }
            catch (Exception e) { toast("Unavailable"); }
            hideSheet();
        }));
        box.addView(sheetRow("Default launcher", isDefaultHome() ? "active" : "set", 18, v -> {
            try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); }
            catch (Exception e) {
                try { startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)); }
                catch (Exception e2) { toast("Unavailable"); }
            }
            hideSheet();
        }));

        ScrollView sv = new ScrollView(this);
        sv.setBackground(null);
        sv.addView(box);
        FrameLayout wrap = new FrameLayout(this);
        wrap.addView(sv);
        showSheet(wrap, true);
    }

    private void showHiddenDialog() {
        final List<AppInfo> hiddenApps = new ArrayList<>();
        Set<String> h = store.hidden();
        for (AppInfo a : all) if (h.contains(a.key)) hiddenApps.add(a);
        if (hiddenApps.isEmpty()) { toast("No hidden apps"); return; }
        String[] labels = new String[hiddenApps.size()];
        final boolean[] checked = new boolean[hiddenApps.size()];
        for (int i = 0; i < labels.length; i++) { labels[i] = hiddenApps.get(i).label; checked[i] = true; }
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Untick to restore")
                .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("Done", (d, w) -> {
                    Set<String> s = store.hidden();
                    for (int i = 0; i < checked.length; i++) if (!checked[i]) s.remove(hiddenApps.get(i).key);
                    store.setHidden(s);
                    refilter();
                    showSettings();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void applyBackground() {
        boolean wp = store.wallpaper();
        bg.setWallpaperMode(wp);
        if (wp) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        if (Build.VERSION.SDK_INT >= 31) getWindow().setBackgroundBlurRadius(wp ? 80 : 0);
    }
}
