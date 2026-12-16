package com.moonglass.launcher.data;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.List;

/** Pins the obvious first apps once, only if the device actually resolves them. */
public final class FirstRunPins {
    private FirstRunPins() {}

    public static void ensure(PackageManager pm, Store store, List<AppInfo> apps) {
        if (store.initialized() || apps.isEmpty()) return;
        List<Intent> probes = new ArrayList<>();
        probes.add(new Intent(Intent.ACTION_DIAL));
        probes.add(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING));
        probes.add(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER));
        probes.add(new Intent(MediaStore.ACTION_IMAGE_CAPTURE));
        List<String> pins = new ArrayList<>();
        for (Intent i : probes) {
            String p = resolvePkg(pm, i);
            if (p == null) continue;
            for (AppInfo a : apps) {
                if (a.pkg.equals(p) && !pins.contains(a.key)) { pins.add(a.key); break; }
            }
        }
        store.setPinned(pins);
        store.setInitialized();
    }

    private static String resolvePkg(PackageManager pm, Intent i) {
        try {
            ResolveInfo ri = pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null
                    && !"android".equals(ri.activityInfo.packageName)) {
                return ri.activityInfo.packageName;
            }
        } catch (Throwable ignored) { }
        return null;
    }
}
