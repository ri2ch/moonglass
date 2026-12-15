package com.moonglass.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class Store {
    static final int STYLE_ORIGINAL = 0, STYLE_RELIC = 1, STYLE_ORB = 2;
    static final int MAX_PINS = 5;

    private final SharedPreferences sp;

    Store(Context c) { sp = c.getSharedPreferences("moonglass", Context.MODE_PRIVATE); }

    boolean initialized() { return sp.getBoolean("init", false); }
    void setInitialized() { sp.edit().putBoolean("init", true).apply(); }

    List<String> pinned() {
        String s = sp.getString("pinned", "");
        List<String> out = new ArrayList<>();
        if (!s.isEmpty()) for (String k : s.split("\\|")) if (!k.isEmpty()) out.add(k);
        return out;
    }

    void setPinned(List<String> l) {
        StringBuilder sb = new StringBuilder();
        for (String k : l) { if (sb.length() > 0) sb.append('|'); sb.append(k); }
        sp.edit().putString("pinned", sb.toString()).apply();
    }

    Set<String> hidden() { return new HashSet<>(sp.getStringSet("hidden", new HashSet<String>())); }
    boolean isHidden(String key) { return sp.getStringSet("hidden", new HashSet<String>()).contains(key); }
    void setHidden(Set<String> s) { sp.edit().putStringSet("hidden", new HashSet<>(s)).apply(); }

    int style() { return sp.getInt("style", STYLE_RELIC); }
    void setStyle(int v) { sp.edit().putInt("style", v).apply(); }

    int columns() { return sp.getInt("cols", 4); }
    void setColumns(int v) { sp.edit().putInt("cols", v).apply(); }

    boolean wallpaper() { return sp.getBoolean("wall", false); }
    void setWallpaper(boolean v) { sp.edit().putBoolean("wall", v).apply(); }

    boolean tilt() { return sp.getBoolean("tilt", true); }
    void setTilt(boolean v) { sp.edit().putBoolean("tilt", v).apply(); }

    boolean keyboard() { return sp.getBoolean("kb", false); }
    void setKeyboard(boolean v) { sp.edit().putBoolean("kb", v).apply(); }

    int launches(String key) { return sp.getInt("n" + key, 0); }
    void bump(String key) { sp.edit().putInt("n" + key, launches(key) + 1).apply(); }
}
