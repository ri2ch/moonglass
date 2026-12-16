package com.moonglass.launcher.data;

import android.graphics.Bitmap;

/** Supplies styled icons; misses may draw a placeholder and arrive asynchronously. */
public interface IconProvider {
    /** Cached icon only, or null. Safe for scroll and bind paths. */
    Bitmap cachedIcon(AppInfo app);

    /** Cached icon, or a synchronous decode for the small fixed surfaces (dock, radial). */
    Bitmap icon(AppInfo app);

    /** Asks for a background decode and calls back on the main thread when it succeeds. */
    void requestIcon(AppInfo app, Runnable onReady);
}
