package com.moonglass.launcher.data;

import android.content.ComponentName;
import android.graphics.Bitmap;

public final class AppInfo {
    public String label, lower, pkg, cls, key;
    public Bitmap raw, styled;

    public ComponentName component() { return new ComponentName(pkg, cls); }

    /** 0 = '#', 1..26 = A..Z */
    public int group() {
        if (label == null || label.isEmpty()) return 0;
        char ch = Character.toUpperCase(label.charAt(0));
        return (ch >= 'A' && ch <= 'Z') ? (ch - 'A' + 1) : 0;
    }
}
