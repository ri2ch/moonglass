package com.moonglass.launcher.data;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * In-memory launch counts backed by {@link LearningDb}. Reads are instant so search sorting
 * never touches disk; writes are handed to a single background thread. Legacy
 * SharedPreferences counts ("n" + component) are imported once inside a transaction and only
 * removed after the import succeeds.
 */
public final class LaunchStore {
    private static final String PREFS = "moonglass";
    private static final String MIGRATED = "learning_migrated";
    private static final String LEGACY_PREFIX = "n";

    private final LearningDb db;
    private final SharedPreferences prefs;
    private final Map<String, Integer> counts = new HashMap<>();
    private final ExecutorService writer = Executors.newSingleThreadExecutor();
    private boolean loaded;

    public LaunchStore(Context context) {
        Context app = context.getApplicationContext();
        db = new LearningDb(app);
        prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public synchronized int count(String component) {
        load();
        Integer value = counts.get(component);
        return value == null ? 0 : value;
    }

    public void bump(String component) {
        final int next;
        synchronized (this) {
            load();
            next = count(component) + 1;
            counts.put(component, next);
        }
        writer.execute(() -> {
            try {
                db.putCount(component, next);
            } catch (Throwable ignored) { }
        });
    }

    /** Future session signal; safe to call before any UI consumes it. */
    public void recordSession(String pkg, long startMs, long durationMs) {
        writer.execute(() -> {
            try {
                db.recordSession(pkg, startMs, durationMs);
            } catch (Throwable ignored) { }
        });
    }

    /** Erases every launch count and session row. Used by the Privacy screen. */
    public synchronized void clear() {
        load();
        counts.clear();
        // Queued bumps run first on the single writer, then the wipe; no count can come back.
        writer.execute(() -> {
            try {
                db.clearAll();
            } catch (Throwable ignored) { }
        });
    }

    private void load() {
        if (loaded) return;
        loaded = true;
        try {
            counts.putAll(db.readLaunchCounts());
        } catch (Throwable ignored) { }
        migrateLegacyPrefs();
    }

    private void migrateLegacyPrefs() {
        if (prefs.getBoolean(MIGRATED, false)) return;
        Map<String, ?> all = prefs.getAll();
        Map<String, Integer> legacy = new HashMap<>();
        for (Map.Entry<String, ?> e : all.entrySet()) {
            if (!e.getKey().startsWith(LEGACY_PREFIX) || e.getKey().length() <= LEGACY_PREFIX.length()) {
                continue;
            }
            if (e.getValue() instanceof Integer) {
                legacy.put(e.getKey().substring(LEGACY_PREFIX.length()), (Integer) e.getValue());
            }
        }
        boolean imported = true;
        if (!legacy.isEmpty()) {
            try {
                db.importCounts(legacy);
            } catch (Throwable t) {
                imported = false;
            }
            for (Map.Entry<String, Integer> e : legacy.entrySet()) {
                Integer current = counts.get(e.getKey());
                if (current == null || current < e.getValue()) counts.put(e.getKey(), e.getValue());
            }
        }
        if (!imported) return;
        SharedPreferences.Editor editor = prefs.edit();
        for (String key : legacy.keySet()) editor.remove(LEGACY_PREFIX + key);
        editor.putBoolean(MIGRATED, true).apply();
    }
}
