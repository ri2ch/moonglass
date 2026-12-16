package com.moonglass.launcher.data;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Loads the launchable app list and owns the styled-icon cache. Decoding happens on one
 * worker thread; the UI can ask for a cached icon, request a miss, or accept a null and
 * draw a placeholder until the callback arrives.
 */
public final class AppRepository implements IconProvider {
    public interface Listener {
        void onApps(List<AppInfo> apps);
    }

    private final Context context;
    private final LauncherApps launcherApps;
    private final IconCache cache = new IconCache();
    private final Map<String, LauncherActivityInfo> sources = new HashMap<>();
    private final Set<String> pending = Collections.synchronizedSet(new HashSet<String>());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final int iconPx;

    private volatile int style;

    public AppRepository(Context context) {
        this.context = context.getApplicationContext();
        launcherApps = (LauncherApps) this.context.getSystemService(Context.LAUNCHER_APPS_SERVICE);
        float density = context.getResources().getDisplayMetrics().density;
        iconPx = Math.round(60f * density);
    }

    /** Background load; the callback runs on the main thread. */
    public void load(final int style, final Listener listener) {
        this.style = style;
        worker.execute(() -> {
            final List<AppInfo> apps = readApps();
            for (AppInfo app : apps) cacheIcon(app);
            main.post(() -> listener.onApps(apps));
        });
    }

    /** Re-renders every icon in a new style, then reports on the main thread. */
    public void restyle(final int style, final Runnable onDone) {
        this.style = style;
        cache.evictAll();
        worker.execute(() -> {
            for (AppInfo app : snapshot()) cacheIcon(app);
            main.post(onDone);
        });
    }

    @Override public Bitmap cachedIcon(AppInfo app) {
        return cache.get(app.key);
    }

    @Override public Bitmap icon(AppInfo app) {
        Bitmap cached = cache.get(app.key);
        return cached != null ? cached : decode(app);
    }

    @Override public void requestIcon(final AppInfo app, final Runnable onReady) {
        if (cache.get(app.key) != null) {
            main.post(onReady);
            return;
        }
        if (!pending.add(app.key)) return;
        worker.execute(() -> {
            Bitmap bitmap = decode(app);
            pending.remove(app.key);
            // A failed decode stays a placeholder; never callback or the grid would retry forever.
            if (bitmap == null) return;
            cache.put(app.key, bitmap);
            main.post(onReady);
        });
    }

    public void trim(int level) {
        cache.trim(level);
    }

    private List<AppInfo> readApps() {
        List<AppInfo> list = new ArrayList<>();
        try {
            if (launcherApps == null) return list;
            List<LauncherActivityInfo> infos =
                    launcherApps.getActivityList(null, Process.myUserHandle());
            for (LauncherActivityInfo info : infos) {
                ComponentName component = info.getComponentName();
                if (component.getPackageName().equals(context.getPackageName())) continue;
                AppInfo app = new AppInfo();
                app.pkg = component.getPackageName();
                app.cls = component.getClassName();
                app.key = component.flattenToString();
                CharSequence label = info.getLabel();
                app.label = label == null ? app.pkg : label.toString();
                app.lower = app.label.toLowerCase(Locale.getDefault());
                list.add(app);
            }
        } catch (Throwable ignored) { }
        Collections.sort(list, (x, y) -> {
            int group = x.group() - y.group();
            return group != 0 ? group : x.label.compareToIgnoreCase(y.label);
        });
        synchronized (sources) {
            sources.clear();
            try {
                if (launcherApps != null) {
                    for (LauncherActivityInfo info : launcherApps.getActivityList(
                            null, Process.myUserHandle())) {
                        sources.put(info.getComponentName().flattenToString(), info);
                    }
                }
            } catch (Throwable ignored) { }
        }
        return list;
    }

    private List<AppInfo> snapshot() {
        List<AppInfo> list = new ArrayList<>();
        synchronized (sources) {
            for (String key : sources.keySet()) {
                AppInfo app = new AppInfo();
                app.key = key;
                list.add(app);
            }
        }
        return list;
    }

    private void cacheIcon(AppInfo app) {
        if (cache.get(app.key) != null) return;
        Bitmap bitmap = decode(app);
        if (bitmap != null) cache.put(app.key, bitmap);
    }

    private Bitmap decode(AppInfo app) {
        LauncherActivityInfo info;
        synchronized (sources) {
            info = sources.get(app.key);
        }
        try {
            Drawable drawable = info != null ? info.getIcon(0) : null;
            if (drawable == null) drawable = context.getPackageManager().getApplicationIcon(app.pkg);
            return IconStyler.style(IconStyler.raw(drawable, iconPx), style);
        } catch (Throwable t) {
            return null;
        }
    }
}
