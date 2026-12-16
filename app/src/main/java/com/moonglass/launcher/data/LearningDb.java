package com.moonglass.launcher.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.HashMap;
import java.util.Map;

/**
 * Local learning database. Launch counts live here now; the sessions table is ready for
 * future on-device session signals (package, start_ms, duration_ms). Nothing leaves the device.
 */
public final class LearningDb extends SQLiteOpenHelper {
    private static final String NAME = "learning.db";
    private static final int VERSION = 1;

    public LearningDb(Context context) {
        super(context, NAME, null, VERSION);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE launches ("
                + "component TEXT PRIMARY KEY, "
                + "count INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE sessions ("
                + "package TEXT NOT NULL, "
                + "start_ms INTEGER NOT NULL, "
                + "duration_ms INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX sessions_start ON sessions(start_ms)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 1 is the first schema. Future versions add migrations here; never drop data.
    }

    public Map<String, Integer> readLaunchCounts() {
        Map<String, Integer> counts = new HashMap<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT component, count FROM launches", null)) {
            while (c.moveToNext()) counts.put(c.getString(0), c.getInt(1));
        }
        return counts;
    }

    /** Imports legacy SharedPreferences counts in one transaction, keeping the larger value. */
    public void importCounts(Map<String, Integer> imported) {
        if (imported.isEmpty()) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (Map.Entry<String, Integer> e : imported.entrySet()) {
                int existing = 0;
                try (Cursor c = db.rawQuery(
                        "SELECT count FROM launches WHERE component = ?",
                        new String[]{e.getKey()})) {
                    if (c.moveToFirst()) existing = c.getInt(0);
                }
                int value = Math.max(existing, e.getValue());
                ContentValues values = new ContentValues();
                values.put("component", e.getKey());
                values.put("count", value);
                db.insertWithOnConflict("launches", null, values,
                        SQLiteDatabase.CONFLICT_REPLACE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void putCount(String component, int count) {
        ContentValues values = new ContentValues();
        values.put("component", component);
        values.put("count", count);
        getWritableDatabase().insertWithOnConflict("launches", null, values,
                SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void recordSession(String pkg, long startMs, long durationMs) {
        ContentValues values = new ContentValues();
        values.put("package", pkg);
        values.put("start_ms", startMs);
        values.put("duration_ms", durationMs);
        getWritableDatabase().insert("sessions", null, values);
    }

    public void clearAll() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("launches", null, null);
            db.delete("sessions", null, null);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
}
