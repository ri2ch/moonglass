package com.moonglass.launcher.gestures;

import android.content.Context;
import android.os.Build;

/**
 * Best-effort notification shade gesture. The hidden status-bar API has been blocked since
 * Android 12, so newer versions skip the call entirely. Every failure is swallowed: the
 * swipe must never crash or leave a dead-looking UI state.
 *
 * TODO(phase 4): replace this with a documented AccessibilityService action, requested
 * lazily with a one-line explanation like every other permission.
 */
public final class NotificationShade {
    private NotificationShade() {}

    public static void open(Context context) {
        if (Build.VERSION.SDK_INT >= 31) return;
        try {
            Object statusBar = context.getSystemService("statusbar");
            if (statusBar == null) return;
            Class.forName("android.app.StatusBarManager")
                    .getMethod("expandNotificationsPanel")
                    .invoke(statusBar);
        } catch (Throwable ignored) { }
    }
}
