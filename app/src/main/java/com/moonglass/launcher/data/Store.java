package com.moonglass.launcher.data;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class Store {
    public static final int STYLE_ORIGINAL = 0, STYLE_RELIC = 1, STYLE_ORB = 2;
    public static final int MAX_PINS = 5;

    private final SharedPreferences sp;

    public Store(Context c) { sp = c.getSharedPreferences("moonglass", Context.MODE_PRIVATE); }

    public boolean initialized() { return sp.getBoolean("init", false); }
    public void setInitialized() { sp.edit().putBoolean("init", true).apply(); }

    public List<String> pinned() {
        String s = sp.getString("pinned", "");
        List<String> out = new ArrayList<>();
        if (!s.isEmpty()) for (String k : s.split("\\|")) if (!k.isEmpty()) out.add(k);
        return out;
    }

    public void setPinned(List<String> l) {
        StringBuilder sb = new StringBuilder();
        for (String k : l) { if (sb.length() > 0) sb.append('|'); sb.append(k); }
        sp.edit().putString("pinned", sb.toString()).apply();
    }

    public Set<String> hidden() { return new HashSet<>(sp.getStringSet("hidden", new HashSet<String>())); }
    public boolean isHidden(String key) { return sp.getStringSet("hidden", new HashSet<String>()).contains(key); }
    public void setHidden(Set<String> s) { sp.edit().putStringSet("hidden", new HashSet<>(s)).apply(); }

    public int style() { return sp.getInt("style", STYLE_RELIC); }
    public void setStyle(int v) { sp.edit().putInt("style", v).apply(); }

    public int columns() { return sp.getInt("cols", 4); }
    public void setColumns(int v) { sp.edit().putInt("cols", v).apply(); }

    public boolean wallpaper() { return sp.getBoolean("wall", false); }
    public void setWallpaper(boolean v) { sp.edit().putBoolean("wall", v).apply(); }

    public boolean tilt() { return sp.getBoolean("tilt", true); }
    public void setTilt(boolean v) { sp.edit().putBoolean("tilt", v).apply(); }

    public boolean keyboard() { return sp.getBoolean("kb", false); }
    public void setKeyboard(boolean v) { sp.edit().putBoolean("kb", v).apply(); }

    public boolean reactor() { return sp.getBoolean("reactor_on", true); }
    public void setReactor(boolean v) { sp.edit().putBoolean("reactor_on", v).apply(); }

    public String reactorQuality() { return sp.getString("reactor_q", "lite"); }
    public void setReactorQuality(String v) { sp.edit().putString("reactor_q", v).apply(); }

    public boolean classicMoon() { return sp.getBoolean("classic_moon", false); }
    public void setClassicMoon(boolean v) { sp.edit().putBoolean("classic_moon", v).apply(); }

    public int launches(String key) { return sp.getInt("n" + key, 0); }
    public void bump(String key) { sp.edit().putInt("n" + key, launches(key) + 1).apply(); }
}
