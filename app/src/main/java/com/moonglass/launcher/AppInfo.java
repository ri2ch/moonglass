package com.moonglass.launcher;

import android.content.ComponentName;
import android.graphics.Bitmap;

final class AppInfo {
    String label, lower, pkg, cls, key;
    Bitmap raw, styled;

    ComponentName component() { return new ComponentName(pkg, cls); }

    /** 0 = '#', 1..26 = A..Z */
    int group() {
        if (label == null || label.isEmpty()) return 0;
        char ch = Character.toUpperCase(label.charAt(0));
        return (ch >= 'A' && ch <= 'Z') ? (ch - 'A' + 1) : 0;
    }
}
