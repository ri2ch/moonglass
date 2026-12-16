package com.moonglass.launcher.data;

import android.graphics.Bitmap;

/** Supplies styled icons; misses may draw a placeholder and arrive asynchronously. */
public interface IconProvider {
    /** Cached icon, or a synchronous decode for the small fixed surfaces (dock, radial). */
    Bitmap icon(AppInfo app);

    /** Asks for a background decode and calls back on the main thread. */
    void requestIcon(AppInfo app, Runnable onReady);
}
